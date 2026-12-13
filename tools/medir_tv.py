"""Mede navegação pelo controle em uma TV já conectada ao ADB, sem alterar o aparelho."""

import argparse
import re
import subprocess
import sys
import time
from typing import NamedTuple


class Amostra(NamedTuple):
    inicio: int
    quadros: int
    atrasos: int


def amostra(gfx):
    def contador(nome):
        valores = re.findall(r"^\s*" + nome + r":\s*(\d+)", gfx, re.MULTILINE)
        if len(valores) != 1:
            raise ValueError(f"Contador ausente ou ambíguo ({nome}). Confira o pacote e o suporte ao gfxinfo.")
        return int(valores[0])

    return Amostra(contador("Stats since"), contador("Total frames rendered"), contador("Janky frames"))


def diferenca(antes, depois):
    quadros = depois.quadros - antes.quadros
    atrasos = depois.atrasos - antes.atrasos
    if antes.inicio != depois.inicio or not 0 <= atrasos <= quadros:
        raise ValueError("Os contadores foram reiniciados durante a medição. Repita a rodada.")
    if quadros < 30:
        raise ValueError("Menos de 30 quadros registrados. Não use esta rodada para comparar os apps.")
    return quadros, atrasos


def memoria_mb(dados):
    # Android recente e formato anterior. Não misturar dados de vários processos.
    totais = re.findall(r"^\s*TOTAL PSS:\s*(\d+)", dados, re.MULTILINE)
    if not totais:
        totais = re.findall(r"^\s*TOTAL\s+(\d+)", dados, re.MULTILINE)
    return int(totais[0]) / 1024 if len(totais) == 1 else None


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("cenario", choices=["abas", "listas"])
    parser.add_argument("--pacote", default="app.beamtube")
    parser.add_argument("--serial", help="Identificador da TV em adb devices")
    args = parser.parse_args()
    if not re.fullmatch(r"[a-zA-Z0-9_]+(?:\.[a-zA-Z0-9_]+)+", args.pacote):
        parser.error("Nome de pacote inválido.")
    adb = ["adb"] + (["-s", args.serial] if args.serial else [])

    def dados(servico):
        return subprocess.check_output(
            adb + ["shell", "dumpsys", servico, args.pacote], text=True, timeout=30,
        )

    print(f"Abra {args.pacote} e aguarde as primeiras imagens.")
    if args.cenario == "listas":
        print("Comece no primeiro vídeo. Desça uma fileira por toque e depois volte pelo mesmo caminho.")
    else:
        print("Comece no menu. Avance uma aba por toque e depois volte pelo mesmo caminho.")
    input("Quando estiver pronto, pressione Enter no computador. Aguarde o aviso para começar. ")
    antes = amostra(dados("gfxinfo"))
    print("Já! Use as setas por 15 segundos, mantendo o mesmo ritmo nas rodadas.", flush=True)
    time.sleep(15)
    print("Pare.", flush=True)
    quadros, atrasos = diferenca(antes, amostra(dados("gfxinfo")))
    print(f"{args.pacote} | {args.cenario} | {atrasos} de {quadros} quadros atrasados ({atrasos / quadros:.1%})")
    pss = memoria_mb(dados("meminfo"))
    if pss is not None:
        print(f"Memória PSS do processo medido no fim da rodada — {pss:.1f} MiB")
    else:
        print("Memória PSS indisponível ou com vários processos.")


if __name__ == "__main__":
    try:
        main()
    except (OSError, ValueError, subprocess.SubprocessError) as erro:
        sys.exit(str(erro))
