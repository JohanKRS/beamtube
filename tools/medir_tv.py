"""Mede navegação pelo controle em uma TV já conectada ao ADB, sem alterar o aparelho."""

import argparse
import json
import re
import statistics
import subprocess
import sys
import time
from typing import NamedTuple


CENARIOS = {
    "abas": "Comece no menu. Avance uma aba por toque e volte pelo mesmo caminho.",
    "listas": "Comece no primeiro vídeo. Desça uma fileira por toque e volte pelo mesmo caminho.",
    "teclado": "Na busca, comece no A. Percorra as letras com as setas, sem confirmar.",
    "ajustes": "Comece na primeira opção das configurações. Use Baixo para avançar e Cima para voltar.",
    "player": "Pause o mesmo vídeo e abra as sugestões. Avance e volte pelos cartões sem confirmar.",
}


class Amostra(NamedTuple):
    inicio: int
    quadros: int
    atrasos: int
    histograma: tuple = ()


def amostra(gfx):
    # No Android TV 9 o bloco do processo é seguido por um bloco para cada janela.
    # Somá-los conta os mesmos quadros duas vezes. Não misture processos distintos.
    if len(re.findall(r"Graphics info for pid \d+", gfx)) > 1:
        raise ValueError("Mais de um processo. Especifique o pacote da interface.")
    gfx = re.split(r"^\s*(?:Profile data in ms|Window):", gfx, maxsplit=1, flags=re.MULTILINE)[0]

    def contador(nome):
        valores = re.findall(r"^\s*" + nome + r":\s*(\d+)", gfx, re.MULTILINE)
        if len(valores) != 1:
            raise ValueError(f"Contador ausente ou ambíguo ({nome}). Confira o pacote e o suporte ao gfxinfo.")
        return int(valores[0])

    linhas = re.findall(r"^\s*HISTOGRAM:([^\n]+)", gfx, re.MULTILINE)
    histograma = ()
    if len(linhas) == 1:
        histograma = tuple((int(ms), int(n)) for ms, n in re.findall(r"(\d+)ms=(\d+)", linhas[0]))
    return Amostra(contador("Stats since"), contador("Total frames rendered"), contador("Janky frames"), histograma)


def diferenca(antes, depois):
    quadros = depois.quadros - antes.quadros
    atrasos = depois.atrasos - antes.atrasos
    if antes.inicio != depois.inicio or not 0 <= atrasos <= quadros:
        raise ValueError("Os contadores foram reiniciados durante a medição. Repita a rodada.")
    if quadros < 30:
        raise ValueError("Menos de 30 quadros registrados. Não use esta rodada para comparar os apps.")
    return quadros, atrasos


def faixa_p95(antes, depois):
    """Faixa do percentil 95 apenas desta rodada. O p95 do dumpsys inclui a sessão anterior."""
    quadros, _ = diferenca(antes, depois)
    if not antes.histograma or len(antes.histograma) != len(depois.histograma):
        return None
    acumulado = 0
    p95 = None
    for (ms, n), (fim_ms, fim_n) in zip(antes.histograma, depois.histograma):
        if ms != fim_ms or fim_n < n:
            return None
        acumulado += fim_n - n
        if p95 is None and acumulado * 100 >= quadros * 95:
            p95 = ms
    return p95 if acumulado == quadros else None


def memoria_mb(dados):
    # Android recente e formato anterior. Não misturar dados de vários processos.
    totais = re.findall(r"^\s*TOTAL PSS:\s*(\d+)", dados, re.MULTILINE)
    if not totais:
        totais = re.findall(r"^\s*TOTAL\s+(\d+)", dados, re.MULTILINE)
    return int(totais[0]) / 1024 if len(totais) == 1 else None


def medir(dados):
    input("Quando estiver pronto, pressione Enter no computador. Aguarde o aviso para começar. ")
    antes = amostra(dados("gfxinfo"))
    print("Já! Use as setas por 15 segundos, mantendo o mesmo ritmo nas rodadas.", flush=True)
    time.sleep(15)
    print("Pare.", flush=True)
    depois = amostra(dados("gfxinfo"))
    quadros, atrasos = diferenca(antes, depois)
    p95 = faixa_p95(antes, depois)
    pss = memoria_mb(dados("meminfo"))
    print(f"{atrasos} de {quadros} quadros atrasados ({atrasos / quadros:.1%})")
    if p95 is not None:
        print(f"Faixa aproximada do p95 de renderização em {p95} ms")
    if pss is not None:
        print(f"Memória PSS do processo no fim da rodada em {pss:.1f} MiB")
    else:
        print("Memória PSS indisponível ou com vários processos.")
    return dict(quadros=quadros, atrasos=atrasos, atraso_pct=100 * atrasos / quadros,
                faixa_p95_ms=p95, pss_mib=pss)


def resumir(pacote, cenario, rodadas):
    medianas = {}
    for campo in ("atraso_pct", "faixa_p95_ms", "pss_mib"):
        valores = [r[campo] for r in rodadas]
        medianas[campo] = statistics.median(valores) if None not in valores else None
    return dict(pacote=pacote, cenario=cenario, segundos=15, rodadas=rodadas, medianas=medianas)


def comparar(base, teste):
    """Variação entre medianas. Atrasos em pontos percentuais, sem dividir por uma base que pode ser zero."""
    variacao = {}
    for campo, nome, unidade in (
        ("atraso_pct", "Quadros atrasados", "p.p."),
        ("faixa_p95_ms", "Faixa do p95", "ms"),
        ("pss_mib", "Memória PSS", "MiB"),
    ):
        a, b = base["medianas"][campo], teste["medianas"][campo]
        chave = "atraso_pp" if campo == "atraso_pct" else campo
        if a is None or b is None:
            variacao[chave] = None
            print(f"{nome} sem dados comparáveis em todas as rodadas.")
            continue
        variacao[chave] = b - a
        medida = "%" if campo == "atraso_pct" else " " + unidade
        print(f"{nome} de {a:.1f}{medida} para {b:.1f}{medida} ({b - a:+.1f} {unidade})")
    return dict(base=base, teste=teste, variacao=variacao)


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("cenario", choices=CENARIOS)
    parser.add_argument("--pacote", default="app.beamtube")
    parser.add_argument("--comparar", help="Pacote de teste instalado na mesma TV. Alterna a ordem dos dois apps.")
    parser.add_argument("--serial", help="Identificador da TV em adb devices")
    parser.add_argument("--rodadas", default=1, type=int, help="Rodadas por cenário (recomendado 3 ou mais)")
    parser.add_argument("--saida", help="Salvar as medições em JSON sem o identificador da TV")
    args = parser.parse_args()
    if args.rodadas < 1:
        parser.error("Informe pelo menos uma rodada.")
    pacotes = [args.pacote] if args.comparar is None else [args.pacote, args.comparar]
    if args.comparar == args.pacote:
        parser.error("Para comparar, informe dois pacotes diferentes.")
    for pacote in pacotes:
        if not re.fullmatch(r"[a-zA-Z0-9_]+(?:\.[a-zA-Z0-9_]+)+", pacote):
            parser.error("Nome de pacote inválido.")
    adb = ["adb"] + (["-s", args.serial] if args.serial else [])

    def dados(pacote, servico):
        return subprocess.check_output(
            adb + ["shell", "dumpsys", servico, pacote], text=True, timeout=30,
        )

    rodadas = {pacote: [] for pacote in pacotes}
    ordem = []
    if args.comparar:
        print("Aqueça as duas versões antes de começar. Use a mesma TV e o mesmo conteúdo.")
    for i in range(args.rodadas):
        for pacote in (pacotes if i % 2 == 0 else reversed(pacotes)):
            print(f"{args.cenario} | rodada {i + 1}/{args.rodadas} | abra {pacote} e aguarde as imagens.")
            print(CENARIOS[args.cenario])
            while True:
                try:
                    rodada = medir(lambda servico: dados(pacote, servico))
                except (ValueError, subprocess.SubprocessError) as erro:
                    print(f"Rodada descartada. {erro}")
                    if input("Repetir só esta rodada? [s/N] ").strip().lower() in ("s", "sim"):
                        continue
                    raise
                rodadas[pacote].append(rodada)
                ordem.append(pacote)
                break

    resultado = resumir(args.pacote, args.cenario, rodadas[args.pacote])
    if args.comparar:
        teste = resumir(args.comparar, args.cenario, rodadas[args.comparar])
        print("Medianas e variação do teste em relação à base")
        resultado = comparar(resultado, teste)
        resultado["ordem"] = ordem
    else:
        print(f"Mediana de quadros atrasados em {resultado['medianas']['atraso_pct']:.1f}%")
    if args.saida:
        with open(args.saida, "w", encoding="utf-8") as arquivo:
            json.dump(resultado, arquivo, indent=2)
            arquivo.write("\n")


if __name__ == "__main__":
    try:
        main()
    except (EOFError, OSError, ValueError, subprocess.SubprocessError) as erro:
        sys.exit(str(erro))
