"""Rode com python3 -m unittest discover -s tools."""

import json
import tempfile
import unittest
from pathlib import Path
from unittest.mock import patch

import medir_tv as tv


def gfx(quadros, atrasos, histograma="", inicio=10):
    return f"""** Graphics info for pid 123 [app.beamtube] **
Stats since: {inicio}ns
Total frames rendered: {quadros}
Janky frames: {atrasos} (0.00%)
Janky frames (legacy): 3
95th percentile: 120ms
HISTOGRAM: {histograma}
GPU HISTOGRAM: 1ms=9
"""


class MedirTvTest(unittest.TestCase):
    def test_tv9_distingue_processo_e_janela(self):
        processo = gfx(55, 3)
        janela = "Profile data in ms:\nWindow: app.beamtube/ytslim.MainActivity\n"
        janela += gfx(25, 1).split("\n", 1)[1]
        self.assertEqual(tv.amostra(processo + janela), tv.Amostra(10, 55, 3))

    def test_rejeita_contadores_ambiguos(self):
        with self.assertRaises(ValueError):
            tv.amostra(gfx(55, 3) + "Profile data in ms:\n" + gfx(77, 4))
        with self.assertRaises(ValueError):
            tv.amostra(gfx(55, 3) + "Total frames rendered: 10")
        with self.assertRaises(ValueError):
            tv.amostra("No process found")

    def test_medicao_parcial_e_reinicio(self):
        antes = tv.Amostra(10, 50, 12)
        for depois in (tv.Amostra(10, 79, 12), tv.Amostra(11, 120, 12),
                       tv.Amostra(10, 80, 11), tv.Amostra(10, 80, 43)):
            with self.assertRaises(ValueError):
                tv.diferenca(antes, depois)

    def test_p95_apenas_da_rodada(self):
        antes = tv.amostra(gfx(1000, 1000, "8ms=0 16ms=0 120ms=1000"))
        depois = tv.amostra(gfx(1100, 1005, "8ms=94 16ms=1 120ms=1005"))
        self.assertEqual(tv.diferenca(antes, depois), (100, 5))
        self.assertEqual(tv.faixa_p95(antes, depois), 16)

    def test_ignora_histograma_ausente_incompleto_ou_incompativel(self):
        antes = tv.amostra(gfx(10, 1, "8ms=9 32ms=1"))
        for h in ("", "8ms=100", "8ms=109 31ms=1", "8ms=8 32ms=102", "8ms=9 32ms=2"):
            self.assertIsNone(tv.faixa_p95(antes, tv.amostra(gfx(110, 3, h))))

    def test_pss_variantes(self):
        self.assertEqual(tv.memoria_mb("  TOTAL  2048 33 1050\n  TOTAL: 2048"), 2)
        self.assertEqual(tv.memoria_mb("  TOTAL PSS: 3072 TOTAL RSS: 4000"), 3)
        self.assertIsNone(tv.memoria_mb("TOTAL PSS: 3072\nTOTAL PSS: 300"))
        self.assertIsNone(tv.memoria_mb(""))

    def test_tres_rodadas_com_json_sem_serial(self):
        with tempfile.TemporaryDirectory() as caminho:
            saida = Path(caminho) / "medidas.json"
            dados = []
            for atrasos in (2, 11, 4):
                dados += [gfx(1, 0), gfx(101, atrasos), "TOTAL PSS: 4096"]
            args = ["medir_tv.py", "listas", "--rodadas", "3", "--saida", str(saida), "--serial", "privado"]
            with patch("sys.argv", args), patch("builtins.print"), patch("builtins.input"), \
                    patch("time.sleep"), patch("subprocess.check_output", side_effect=dados) as adb:
                tv.main()
            self.assertEqual(adb.call_count, 9)
            self.assertNotIn("privado", saida.read_text())
            resultado = json.loads(saida.read_text())
            self.assertEqual(len(resultado["rodadas"]), 3)
            self.assertEqual(resultado["medianas"], dict(atraso_pct=4, faixa_p95_ms=None, pss_mib=4))

    def test_comparacao_alterna_ordem_e_calcula_pontos_percentuais(self):
        with tempfile.TemporaryDirectory() as caminho:
            saida = Path(caminho) / "pares.json"
            base, teste = "app.beamtube", "app.beamtube.teste"
            ordem = [base, teste, teste, base, base, teste]
            dados = []
            for atrasos, memoria in [(10, 200), (2, 201), (3, 202), (33, 50), (12, 201), (9, 205)]:
                dados += [gfx(0, 0, "16ms=0 32ms=0"), gfx(100, atrasos, f"16ms={100-atrasos} 32ms={atrasos}"),
                          f"TOTAL PSS: {memoria * 1024}"]
            args = ["medir_tv.py", "abas", "--comparar", teste, "--rodadas", "3",
                    "--saida", str(saida), "--serial", "privado"]
            with patch("sys.argv", args), patch("builtins.print"), patch("builtins.input"), \
                    patch("time.sleep"), patch("subprocess.check_output", side_effect=dados) as adb:
                tv.main()
            self.assertEqual([c.args[0][-1] for c in adb.call_args_list], [p for p in ordem for _ in range(3)])
            self.assertNotIn("privado", saida.read_text())
            r = json.loads(saida.read_text())
            self.assertEqual(r["ordem"], ordem)
            self.assertEqual(r["base"]["medianas"]["atraso_pct"], 12)
            self.assertEqual(r["teste"]["medianas"]["atraso_pct"], 3)
            self.assertEqual(r["variacao"], dict(atraso_pp=-9, faixa_p95_ms=-16, pss_mib=2))

    def test_zero_e_ausencia_de_dados_nao_viram_economia(self):
        original = dict(medianas=dict(atraso_pct=0, faixa_p95_ms=16, pss_mib=None))
        teste = dict(medianas=dict(atraso_pct=0, faixa_p95_ms=None, pss_mib=90))
        with patch("builtins.print"):
            r = tv.comparar(original, teste)
        self.assertEqual(r["variacao"], dict(atraso_pp=0, faixa_p95_ms=None, pss_mib=None))

    def test_repete_so_a_rodada_incompleta_e_mantem_as_validas(self):
        with tempfile.TemporaryDirectory() as caminho:
            saida = Path(caminho) / "repetir.json"
            dados = [gfx(0, 0), gfx(100, 4), "TOTAL 2048", gfx(10, 1), gfx(14, 3),
                     gfx(20, 5), gfx(120, 11), "TOTAL 4096"]
            args = ["medir_tv.py", "player", "--rodadas", "2", "--saida", str(saida)]
            with patch("sys.argv", args), patch("builtins.print"), \
                    patch("builtins.input", side_effect=["", "", "Sim", ""]), patch("time.sleep"), \
                    patch("subprocess.check_output", side_effect=dados):
                tv.main()
            r = json.loads(saida.read_text())
            self.assertEqual([amostra["atraso_pct"] for amostra in r["rodadas"]], [4, 6])
            self.assertEqual(r["medianas"]["atraso_pct"], 5)

    def test_comparacao_rejeita_mesmo_pacote_e_nomes_invalidos_antes_do_adb(self):
        for nome in ("app.beamtube", "", "teste", "app.teste com espacos", "app..nome"):
            with self.subTest(nome=nome), patch("sys.argv", ["medir_tv.py", "listas", "--comparar", nome]), \
                    patch("sys.stderr"), patch("subprocess.check_output") as adb, self.assertRaises(SystemExit):
                tv.main()
            adb.assert_not_called()
