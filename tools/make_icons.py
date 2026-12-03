#!/usr/bin/env python3
"""Gera os ícones do BeamTube, um por cor, para o seletor "App icon" das Configurações.

O desenho é a marca aprovada pelo Johan em 2026-11-13: a fresta de luz e o facho que sai dela para
a direita, com a poeira passando na frente da luz ("como a poeirinha na frente do brilho da TV de
noite"). No ícone, o facho vai até a borda (a opção C dos estudos). Desde a 1.0.24 o ícone do celular
e do tablet tem o nome, "beam" em cima de "tube", no facho ao lado da fresta (Mark, a opção B3); o
monocromático e o da notificação continuam só com a marca, na posição de ICON_ZOOM. No banner da TV, o facho
atravessa o nome, "beamtube" em dois pesos da Outfit, com as letras acesas do lado da luz. Só as cores mudam de um ícone para o outro. A poeira sai de uma semente fixa: o
desenho é sempre o mesmo.

Para cada cor de PALETTE saem:
  - values/launcher.xml (as cores de todas);
  - drawable/ic_launcher_<cor>_background.xml (o fundo, em degradê);
  - drawable-xxxhdpi/ic_launcher_<cor>_foreground.webp (a marca, imagem de 432 px sem perda);
  - mipmap-anydpi-v26/ic_launcher_<cor>.xml (ícone adaptativo) e mipmap-anydpi/ic_launcher_<cor>.xml (Android 6 e 7);
  - drawable-xhdpi/tv_banner_<cor>.webp (banner da TV, 320x180dp, imagem de 640x360 sem perda).
E também drawable-v26/ic_launcher_monochrome.xml (ícones temáticos do Android 13+) e
drawable/ic_notification.xml (o ícone pequeno da notificação do player com a tela desligada), que
continuam vetores: são de uma cor só, sem a borda suave.

Cada cor tem um activity-alias no AndroidManifest.xml e uma entrada em ytslim.data.AppIcon.

Uso: python3 tools/make_icons.py [--preview PASTA]
Requer fonttools e uharfbuzz (o nome do banner), numpy, Pillow (com WebP) e cairosvg.
"""
import argparse
import io
import math
import random
from pathlib import Path

import uharfbuzz as hb
from fontTools.pens.svgPathPen import SVGPathPen
from fontTools.pens.transformPen import TransformPen
from fontTools.ttLib import TTFont

ROOT = Path(__file__).resolve().parent.parent
RES = ROOT / "app/src/main/res"
# O nome, em dois pesos da fonte do app: "beam" em bold e "tube" em light.
NAME = (("beam", RES / "font/outfit_bold.ttf"), ("tube", RES / "font/outfit_light.ttf"))

# cor: (fundo em cima, fundo embaixo, degradê na diagonal, luz, brilho, letras)
# letras: o degradê do nome no banner, do lado da luz ao fim da palavra (começo, meio, fim).
PALETTE = {
    # As sete das cores de destaque, na mesma ordem (1.0.22, pedido do Johan)...
    "night": ("#1B1F3B", "#2A3060", False, "#FFE3A3", "#FFC861", ("#FFEFC2", "#FBF2DC", "#BFC3E4")),  # âmbar no azul-noite, o padrão
    "green": ("#0E3B29", "#15603F", False, "#DCFBE8", "#5FD38D", ("#E8FFF1", "#F2FFF7", "#A6D6BA")),  # verde (1.0.22)
    "teal": ("#0B3D44", "#11606A", False, "#CFFFF0", "#7FF0CF", ("#E9FFF9", "#F2FFFB", "#A9D6D2")),  # verde-azulado
    "blue": ("#10285A", "#1B4594", False, "#E2EBFF", "#7EA8FF", ("#EDF3FF", "#F5F8FF", "#B2C3E8")),  # azul (1.0.22)
    "violet": ("#231647", "#3D2878", False, "#ECE5FF", "#B69CFF", ("#F2EDFF", "#F8F5FF", "#C8BCE6")),  # violeta (1.0.22)
    "red": ("#E53935", "#E53935", False, "#FFFFFF", "#FFFFFF", ("#FFFFFF", "#FFFFFF", "#FFDEDB")),  # vermelho (pedido em 2026-11-02)
    "black": ("#050506", "#050506", False, "#F5F7FA", "#A9C1FF", ("#FFFFFF", "#F5F7FA", "#AEB4C6")),  # prata no preto, para telas OLED
    # ...e as antigas, que continuam à escolha (pedido do Johan, 2026-12-02: "as antigas e as novas").
    "plum": ("#2B1638", "#4A2350", False, "#FFE0CC", "#FF9E7A", ("#FFE6D6", "#FFF1E8", "#CDB6D6")),  # ameixa
    "mustard": ("#B7791F", "#8A5A12", False, "#FFF6DF", "#FFF6DF", ("#FFFFFF", "#FFF9E8", "#FFE9B8")),  # mostarda
    "vivid": ("#FF6A5C", "#7B3FE4", True, "#FFFFFF", "#FFE6F0", ("#FFFFFF", "#FFFFFF", "#F3DDFF")),  # vivo
    # Prateadas com vermelho (1.0.23, pedido do Johan, 2026-12-02; ele ficou com as quatro):
    # "beam" e "tube" em cores diferentes, com o "tube" no vermelho do YouTube.
    "silver": ("#BCC2CC", "#8E97A6", False, "#FFFFFF", "#FFFFFF", ("#FFFFFF", "#FFFFFF", "#E3170E", "#C4120A")),  # prata, luz branca
    "silver_red": ("#BCC2CC", "#8E97A6", False, "#FFFFFF", "#FFFFFF", ("#FFFFFF", "#FFFFFF", "#E3170E", "#C4120A")),  # prata, fresta vermelha
    "white": ("#F8F9FB", "#DEE2E8", False, "#9AA3B3", "#7C8596", ("#3A3F49", "#2B2F36", "#E62117", "#D3190F")),  # quase branco, fresta vermelha e facho prata
    "graphite": ("#121316", "#22252B", False, "#F5F7FA", "#BDC7DB", ("#FFFFFF", "#F5F7FA", "#FF1F1F", "#E0140C")),  # grafite, luz prata
}

# A fresta numa cor diferente da luz que sai dela (o padrão é a própria luz).
SLIT_COLOR = {"silver_red": "#E62117", "white": "#E62117"}

# A marca, na grade de 108 do ícone adaptativo. O launcher mostra os 72 do meio e corta com a
# máscara (círculo, gota, quadrado arredondado). A fresta é desenhada no centro, e o facho passa da
# borda direita da área visível (até o fim da grade), para chegar à borda em qualquer recorte. O ícone
# depois aumenta a marca e a leva para a esquerda (ICON_ZOOM, logo abaixo).
SLIT = (51.0, 32.0, 57.0, 76.0, 1.0)  # a fresta: x0, y0, x1, y1, raio
CORE = (53.4, 35.0, 54.6, 73.0, 0.6)  # o miolo, mais claro
BLOOM = (54.0, 54.0, 15.6, 27.3)  # o brilho em volta: centro x, y, raio x, y
BEAM_END = 108.0  # até onde o facho vai
BEAM_SPREAD = 0.2  # quanto ele abre, para cima e para baixo, a cada unidade para a direita
BEAM_NEAR, BEAM_FAR = 0.42, 0.20  # a força da luz junto da fresta e na borda visível (x = 90)
# Onde a marca fica no ícone. Desde 2026-11-29 (pedido do Johan) ela fica maior e mais para a
# esquerda, como ele viu no celular com o Kiri Launcher dando 82% de "Zoom do desenho" ao BeamTube e
# achou mais bonito: o Kiri leva ao centro do ícone o centro da parte visível da marca (x 42,75 a 90 e
# y 27 a 81 na grade de 108: o brilho à esquerda e o facho até a borda) e faz essa parte, que ocupava
# 75% do ícone, ocupar 82%. Vendo as fotos, ele pediu a fresta "bem pouca coisa" mais à esquerda: mais
# 2 unidades (ICON_NUDGE). A fresta sai do centro para x 38,5 (28% da largura visível) e tudo cresce
# 9,3%. A marca continua desenhada nas medidas acima e o ícone aplica a conta num grupo; o banner da
# TV e o ícone da notificação ficam como eram.
ICON_ZOOM = 82 / 75
ICON_ART_CENTER = (66.375, 54.0)
ICON_NUDGE = -2.0
ICON_EDGE = ICON_ART_CENTER[0] + (36 - ICON_NUDGE) / ICON_ZOOM  # o x da marca que cai na borda direita visível
# A borda suave do facho. O vetor do Android não tem desfoque: até 2026-11-29 o ícone e o banner eram
# vetores com o facho desenhado em cinco camadas, cada uma um pouco mais estreita, e cada camada
# deixava um degrau de 2 ou 3 pixels na borda, que o Johan via no ícone e no banner da TV. Mais
# camadas trocavam o degrau por um granulado (o Android pontilha cada degradê, e os pontilhados das
# camadas se somam). Desde então o ícone colorido e o banner são imagens desenhadas aqui (Beam e
# os *_bitmap): a borda é uma curva suave de verdade e as cores ganham um pontilhado leve ao virar
# 8 bits (to_8bit), para os degradês escuros não aparecerem em faixas. A largura da borda do facho do ícone,
# junto da fresta e no fim (cresce com a distância, como uma penumbra):
ICON_BEAM_SOFT = (2.6, 5.6)
ICON_PX = 432  # a imagem do ícone: os 108dp em xxxhdpi
BANNER_PX = (640, 360)  # a do banner: os 320x180dp em xhdpi, a densidade das TVs em 1080p

HEADER = '<?xml version="1.0" encoding="utf-8"?>\n<!-- Gerado por tools/make_icons.py; não editar à mão. -->\n'


# ---- cores ------------------------------------------------------------------------------------

def rgb(hex_color):
    h = hex_color.lstrip("#")
    return tuple(int(h[i:i + 2], 16) for i in (0, 2, 4))


def hexrgb(c):
    return "#" + "".join(f"{round(v):02X}" for v in c)


def mix(a, b, t):
    return hexrgb(tuple(x + (y - x) * t for x, y in zip(rgb(a), rgb(b))))


def argb(hex_color, alpha=1.0):
    return f"#{round(alpha * 255):02X}" + hex_color.lstrip("#").upper()


# ---- o desenho, como formas que viram vetor do Android ou SVG ------------------------------------

def num(v):
    """Um número para o vetor, como o {:g}, mas nunca em notação científica nem "-0". O Android recusa
    o desenho inteiro por um número só: o "--1.15463e-14" que a conta da largura da fresta dava (1.0.1)
    deixou o banner da TV e o ícone sem abrir fora do app, e o launcher ficava sem o cartão."""
    text = f"{v:g}"
    if "e" in text:
        text = f"{v:.6f}".rstrip("0").rstrip(".")
    return "0" if text in ("-0", "") else text


def rounded(x0, y0, x1, y1, r):
    f = num
    # A fresta tem a largura do dobro do raio: a conta dá um resto como -1e-14, que vira 0.
    w, h = max(0.0, x1 - x0 - 2 * r), max(0.0, y1 - y0 - 2 * r)
    return (f"M{f(x0 + r)},{f(y0)}h{f(w)}a{f(r)},{f(r)} 0,0 1,{f(r)} {f(r)}v{f(h)}a{f(r)},{f(r)} 0,0 1,{f(-r)} {f(r)}"
            f"h{f(-w)}a{f(r)},{f(r)} 0,0 1,{f(-r)} {f(-r)}v{f(-h)}a{f(r)},{f(r)} 0,0 1,{f(r)} {f(-r)}z")


def polygon(points):
    return "M" + "L".join(f"{num(x)},{num(y)}" for x, y in points) + "Z"


def circle(cx, cy, r):
    return f"M{num(cx - r)},{num(cy)}a{num(r)},{num(r)} 0,1 0,{num(2 * r)},0a{num(r)},{num(r)} 0,1 0,{num(-2 * r)},0z"


class Shape:
    """Um caminho com preenchimento: ("solid", cor, alfa), ("linear", x1, y1, x2, y2, paradas) ou
    ("radial", cx, cy, r, paradas), em que paradas = [(posição, cor, alfa)]. [squash] achata o
    caminho na vertical em volta de (cx, cy), para o brilho redondo virar elipse."""

    def __init__(self, d, fill, squash=None):
        self.d, self.fill, self.squash = d, fill, squash


def ellipse(cx, cy, rx, ry, stops):
    return Shape(circle(cx, cy, rx), ("radial", cx, cy, rx, stops), squash=(cx, cy, ry / rx))


def smoothstep(e0, e1, x):
    import numpy as np
    t = np.clip((x - e0) / (e1 - e0), 0.0, 1.0)
    return t * t * (3 - 2 * t)


class Beam:
    """O facho: um trapézio de x0 a x1, com a borda de cima indo de top[0] (em x0) a top[1] (em x1)
    e a de baixo de bottom[0] a bottom[1]. Cada borda é suave numa faixa que vai de soft_out para
    fora a soft_in para dentro da linha (os dois pares: em x0 e em x1), numa curva em S. A luz cai
    ao longo dele pelas paradas fade, [(x, opacidade)]. Os dois lados do trapézio ficam escondidos:
    o da esquerda atrás da fresta, o da direita depois da borda."""

    def __init__(self, color, x0, x1, top, bottom, soft_out, soft_in, fade):
        self.color, self.x0, self.x1 = color, x0, x1
        self.top, self.bottom, self.soft_out, self.soft_in, self.fade = top, bottom, soft_out, soft_in, fade

    def alpha(self, X, Y):
        """A opacidade em cada ponto (X, Y: matrizes do numpy, nas medidas do desenho)."""
        import numpy as np
        s = np.clip((X - self.x0) / (self.x1 - self.x0), 0.0, 1.0)

        def lerp(pair):
            return pair[0] + (pair[1] - pair[0]) * s

        def side(line, sign):
            slope = (line[1] - line[0]) / (self.x1 - self.x0)
            inside = sign * (Y - lerp(line)) / math.hypot(1.0, slope)
            return smoothstep(-lerp(self.soft_out), lerp(self.soft_in), inside)

        xs, alphas = zip(*self.fade)
        light = np.interp(X, xs, alphas)
        return light * side(self.top, 1) * side(self.bottom, -1) * ((X >= self.x0) & (X <= self.x1))

    def svg(self, defs, gid):
        """Para o navegador (o site): o trapézio na linha do meio da borda, desfocado pelo navegador."""
        mid0 = (self.soft_in[0] - self.soft_out[0]) / 2
        mid1 = (self.soft_in[1] - self.soft_out[1]) / 2
        blur = ((self.soft_in[0] + self.soft_out[0]) + (self.soft_in[1] + self.soft_out[1])) / 2 / 4.5
        d = polygon([(self.x0, self.top[0] + mid0), (self.x1, self.top[1] + mid1),
                     (self.x1, self.bottom[1] - mid1), (self.x0, self.bottom[0] - mid0)])
        span = self.x1 - self.x0
        stops = "".join(f'<stop offset="{(x - self.x0) / span:.4f}" stop-color="{self.color}" stop-opacity="{a:g}"/>'
                        for x, a in self.fade)
        defs.append(f'<linearGradient id="{gid}g" gradientUnits="userSpaceOnUse" x1="{num(self.x0)}" y1="0" '
                    f'x2="{num(self.x1)}" y2="0">{stops}</linearGradient>')
        defs.append(f'<filter id="{gid}f" x="-5%" y="-20%" width="110%" height="140%">'
                    f'<feGaussianBlur stdDeviation="{blur:.3f}"/></filter>')
        return f'<path d="{d}" fill="url(#{gid}g)" filter="url(#{gid}f)"/>'


def speck_shapes(items, dust):
    """Os grãos de poeira: (tipo, x, y, raio, opacidade). "dot" é nítido; "soft", fora de foco."""
    shapes = []
    for kind, x, y, r, o in items:
        if kind == "dot":
            shapes.append(Shape(circle(x, y, r), ("solid", dust, o)))
        else:
            shapes.append(Shape(circle(x, y, r), ("radial", x, y, r, [(0, dust, o), (0.35, dust, o * 0.6), (1, dust, 0.0)])))
    return shapes


def icon_specks():
    """A poeira do ícone: poucos grãos, dentro do facho, em grupinhos e sem encostar um no outro."""
    rng = random.Random(13)
    count, unit = 14, 0.8
    x0, x1 = SLIT[2] + 0.5, 91.0
    cy = (SLIT[1] + SLIT[3]) / 2
    half0 = (SLIT[3] - SLIT[1]) / 2 - 1.0
    top = lambda x: cy - (half0 + (x - SLIT[2]) * BEAM_SPREAD) + 1.0
    bottom = lambda x: cy + (half0 + (x - SLIT[2]) * BEAM_SPREAD) - 1.0
    out = []
    span = x1 - x0
    centers = [(x0 + span * rng.uniform(0.1, 0.8), rng.uniform(0.25, 0.75)) for _ in range(3)]
    tries = 0
    while len(out) < count and tries < count * 60:
        tries += 1
        if rng.random() < 0.5:
            cx, cv = rng.choice(centers)
            x = rng.gauss(cx, span * 0.07)
            v = cv + rng.gauss(0, 0.16)
        else:
            x = x0 + span * rng.random() ** 1.15
            v = rng.random()
        if not (x0 + 2 * unit <= x <= x1) or not (0.06 <= v <= 0.94):
            continue
        y = top(x) + (bottom(x) - top(x)) * v
        if any((x - px) ** 2 + (y - py) ** 2 < (2.2 * unit) ** 2 for _, px, py, _, _ in out):
            continue
        t = (x - x0) / span
        fall = max(0.35, 1 - 0.6 * t)
        fall *= min(1.0, 0.5 + min(v, 1 - v) * 4)
        k = rng.random()
        if k < 0.5:
            o = rng.choice([0.45, 0.6, 0.8, 1.0]) * rng.uniform(0.85, 1.0)
            out.append(("dot", x, y, rng.uniform(0.55, 1.25) * unit, min(1, o * fall * 1.1)))
        elif k < 0.86:
            out.append(("soft", x, y, rng.uniform(2.0, 3.8) * unit, rng.uniform(0.45, 0.8) * fall))
        else:
            out.append(("soft", x, y, rng.uniform(5, 8.5) * unit, rng.uniform(0.18, 0.3) * fall))
    return out


# O ícone com o nome (1.0.24, a opção B3 escolhida pelo Johan em 2026-12-03: "uma palavra em cima da
# outra, na parte da faixa de luz"): "beam" em cima de "tube" ao lado da fresta, que fica da altura
# das duas linhas, como o banner da TV dobrado em dois. Tudo centrado no ícone, com a mesma margem da
# borda à fresta e do fim do nome à borda. Medidas na grade de 108 do ícone adaptativo, já na posição
# final (sem ICON_ZOOM). "tube" vai na Medium, e não na Light do banner: no tamanho real a letra fina
# sumia no facho. O facho fica mais fraco que o da marca sozinha, e a poeira mais apagada, para o
# nome ler bem pequeno.
ICON_NAME_SIZE = 17.0  # a altura da letra do nome
ICON_NAME_LEADING = 0.88  # da linha de base de "beam" à de "tube", na altura da letra
ICON_NAME_GAP = 0.5  # da fresta ao nome, na altura da letra
ICON_SLIT_PAD = 0.16  # quanto a fresta passa do nome em cima e embaixo, na altura da letra
ICON_TUBE_FONT = RES / "font/outfit_medium.ttf"
ICON_LIGHT = 0.75  # a força do facho, perto da marca sozinha (BEAM_NEAR, BEAM_FAR)
ICON_DUST = (24, 0.8, 0.65)  # quantos grãos, o tamanho e a força deles
# O miolo da fresta vermelha (prata com vermelho, quase branco): mais perto do vermelho e mais fraco
# que o das frestas claras, que ficava claro demais ("muito claro ali", 2026-12-03). Mistura com o
# branco e opacidade; vale também para o banner da TV.
RED_CORE = (0.3, 0.55)
LIGHT_CORE = (0.6, 0.8)


def core_of(slit, light):
    """O miolo da fresta: (cor, opacidade)."""
    mix_white, alpha = RED_CORE if slit != light else LIGHT_CORE
    return mix(slit, "#FFFFFF", mix_white), alpha


def text_bounds(text, font_path, size, spacing):
    """A tinta de um trecho do nome com a linha de base em 0: (x0, topo, x1, base), com o y para baixo."""
    from fontTools.pens.boundsPen import BoundsPen
    font = TTFont(font_path)
    face = hb.Face(Path(font_path).read_bytes())
    buf = hb.Buffer()
    buf.add_str(text)
    buf.guess_segment_properties()
    hb.shape(hb.Font(face), buf, {"kern": True, "liga": True})
    glyphs, order, scale = font.getGlyphSet(), font.getGlyphOrder(), size / font["head"].unitsPerEm
    pen = BoundsPen(glyphs)
    pen_x = 0.0
    for info, pos in zip(buf.glyph_infos, buf.glyph_positions):
        glyphs[order[info.codepoint]].draw(TransformPen(pen, (scale, 0, 0, -scale, pen_x, 0)))
        pen_x += pos.x_advance * scale + spacing
    return pen.bounds


def beam_specks(x0, x1, top, bottom, count, unit, seed=13):
    """A poeira dentro de um facho de x0 a x1 (top e bottom: as bordas em cada x), como a de
    icon_specks: em grupinhos, sem encostar um no outro e mais fraca longe da fresta e nas bordas."""
    rng = random.Random(seed)
    out, span = [], x1 - x0
    centers = [(x0 + span * rng.uniform(0.1, 0.8), rng.uniform(0.25, 0.75)) for _ in range(3)]
    tries = 0
    while len(out) < count and tries < count * 60:
        tries += 1
        if rng.random() < 0.5:
            cx, cv = rng.choice(centers)
            x = rng.gauss(cx, span * 0.07)
            v = cv + rng.gauss(0, 0.16)
        else:
            x = x0 + span * rng.random() ** 1.15
            v = rng.random()
        if not (x0 + 2 * unit <= x <= x1) or not (0.06 <= v <= 0.94):
            continue
        y = top(x) + (bottom(x) - top(x)) * v
        if any((x - px) ** 2 + (y - py) ** 2 < (2.2 * unit) ** 2 for _, px, py, _, _ in out):
            continue
        t = (x - x0) / span
        fall = max(0.35, 1 - 0.6 * t) * min(1.0, 0.5 + min(v, 1 - v) * 4)
        k = rng.random()
        if k < 0.5:
            o = rng.choice([0.45, 0.6, 0.8, 1.0]) * rng.uniform(0.85, 1.0)
            out.append(("dot", x, y, rng.uniform(0.55, 1.25) * unit, min(1, o * fall * 1.1)))
        elif k < 0.86:
            out.append(("soft", x, y, rng.uniform(2.0, 3.8) * unit, rng.uniform(0.45, 0.8) * fall))
        else:
            out.append(("soft", x, y, rng.uniform(5, 8.5) * unit, rng.uniform(0.18, 0.3) * fall))
    return out


def word_parts(letters):
    """As cores de "beam" e de "tube" (começo e fim de cada uma) a partir das letras da PALETTE."""
    if len(letters) == 4:
        return (letters[0], letters[1]), (letters[2], letters[3])
    first, middle, last = letters
    return (first, middle), (middle, last)


class Mark:
    """O desenho do ícone, na grade de 108 e já na posição final: o brilho, o facho, e por cima a
    poeira, a fresta com o miolo e o nome (top)."""

    def __init__(self, light, glow, letters, slit=None):
        slit = slit or light
        size, spacing = ICON_NAME_SIZE, -0.02 * ICON_NAME_SIZE
        beam_ink = text_bounds("beam", NAME[0][1], size, spacing)
        tube_ink = text_bounds("tube", ICON_TUBE_FONT, size, spacing)
        line = ICON_NAME_LEADING * size
        rise = -beam_ink[1]  # do topo do "b" à linha de base
        block = rise + line + max(tube_ink[3], 0)
        text_w = max(beam_ink[2] - beam_ink[0], tube_ink[2] - tube_ink[0])
        slit_h = block + 2 * ICON_SLIT_PAD * size
        slit_w = 6.0 * slit_h / 44  # a proporção da fresta da marca
        gap = ICON_NAME_GAP * size
        sx0 = 54 - (slit_w + gap + text_w) / 2
        sx1, sy0, sy1 = sx0 + slit_w, 54 - slit_h / 2, 54 + slit_h / 2
        tx = sx1 + gap
        base1 = 54 - block / 2 + rise
        self.name_box = (tx, base1 - rise, tx + text_w, base1 + line)
        k = slit_h / 44  # a escala da marca sozinha, com a fresta de 44
        cy = 54.0
        cone = mix(light, glow, 0.5)
        dust = mix(light, "#FFFFFF", 0.5)
        rx, ry = BLOOM[2:]
        self.bloom = ellipse((sx0 + sx1) / 2, cy, rx * k, ry * k, [(0, glow, 0.55), (0.45, glow, 0.18), (1, glow, 0.0)])
        half0 = slit_h / 2 - k
        end, edge = 110.0, 90.0
        half1 = half0 + (end - sx1) * BEAM_SPREAD
        w0, w1 = ICON_BEAM_SOFT
        w0, w1 = w0 * k, w1 * max(k, 0.8)
        near, far = BEAM_NEAR * ICON_LIGHT, BEAM_FAR * ICON_LIGHT
        self.beam = Beam(cone, sx1 - 0.5 * k, end,
                         (cy - half0 - 1.4 * k, cy - half1 - 2.5 * k), (cy + half0 + 1.4 * k, cy + half1 + 2.5 * k),
                         (0.15 * w0, 0.15 * w1), (1.15 * w0, 1.15 * w1),
                         [(sx1, near), (sx1 + (edge - sx1) * 0.45, (near + far) / 2 * 0.92), (edge, far), (end, far * 0.45)])
        # A poeira: atrás do nome só os grãos pequenos (as letras ficam por cima), os discos grandes
        # ficam fora dele.
        count, unit, strength = ICON_DUST
        top = lambda x: cy - (half0 + (x - sx1) * BEAM_SPREAD) + k
        bottom = lambda x: cy + (half0 + (x - sx1) * BEAM_SPREAD) - k
        ax0, ay0, ax1, ay1 = self.name_box
        specks = [s for s in beam_specks(sx1 + 0.5, edge, top, bottom, count * 6, unit)
                  if s[3] <= 2.6 or not (ax0 - s[3] - 1 <= s[1] <= ax1 + s[3] + 1 and ay0 - s[3] - 1 <= s[2] <= ay1 + s[3] + 1)]
        specks = [(kind, x, y, r, o * strength) for kind, x, y, r, o in specks[:count]]
        core, core_alpha = core_of(slit, light)
        cw, inset = slit_w * 0.2, slit_h * 3 / 44
        ccx = (sx0 + sx1) / 2
        self.top = [
            *speck_shapes(specks, dust),
            Shape(rounded(sx0, sy0, sx1, sy1, slit_w / 6), ("solid", slit, 1.0)),
            Shape(rounded(ccx - cw / 2, sy0 + inset, ccx + cw / 2, sy1 - inset, 0.6 * k),
                  ("linear", ccx, sy0 + inset, ccx, sy1 - inset, [(0, core, 0.0), (0.25, core, core_alpha), (0.75, core, core_alpha), (1, core, 0.0)])),
        ]
        for (text, font, baseline, ink), (start, stop) in zip(
                (("beam", NAME[0][1], base1, beam_ink), ("tube", ICON_TUBE_FONT, base1 + line, tube_ink)), word_parts(letters)):
            x = tx - ink[0]
            d, width = text_run(text, font, size, x, baseline, spacing)
            self.top.append(Shape(d, ("linear", x, 0, x + width, 0, [(0, start, 1.0), (1, stop, 1.0)])))


def text_run(text, font_path, size, x, baseline, spacing):
    """Um trecho do nome com as curvas da fonte e o kerning dela. [spacing] entra depois de cada
    letra (o nome é um pouco apertado, -0,02 da altura da letra). Devolve o caminho e a largura."""
    font = TTFont(font_path)
    upem = font["head"].unitsPerEm
    face = hb.Face(Path(font_path).read_bytes())
    hbfont = hb.Font(face)
    buf = hb.Buffer()
    buf.add_str(text)
    buf.guess_segment_properties()
    hb.shape(hbfont, buf, {"kern": True, "liga": True})
    glyphs = font.getGlyphSet()
    order = font.getGlyphOrder()
    scale = size / upem
    pen = SVGPathPen(glyphs, ntos=lambda v: f"{v:.2f}".rstrip("0").rstrip("."))
    pen_x = 0.0
    for info, pos in zip(buf.glyph_infos, buf.glyph_positions):
        name = order[info.codepoint]
        transform = (scale, 0, 0, -scale, x + pen_x + pos.x_offset * scale, baseline - pos.y_offset * scale)
        glyphs[name].draw(TransformPen(pen, transform))
        pen_x += pos.x_advance * scale + spacing
    return pen.getCommands(), pen_x


# ---- saída: vetor do Android -------------------------------------------------------------------

def vector_fill(fill, indent):
    kind = fill[0]
    if kind == "solid":
        _, color, alpha = fill
        return f'{indent}android:fillColor="{argb(color, alpha)}"', ""
    stops = fill[-1]
    items = "".join(f'{indent}        <item android:color="{argb(c, a)}" android:offset="{num(o)}" />\n' for o, c, a in stops)
    if kind == "linear":
        _, x1, y1, x2, y2, _ = fill
        geometry = (f'{indent}        android:startX="{num(x1)}"\n{indent}        android:startY="{num(y1)}"\n'
                    f'{indent}        android:endX="{num(x2)}"\n{indent}        android:endY="{num(y2)}"\n'
                    f'{indent}        android:type="linear"')
    else:
        _, cx, cy, r, _ = fill
        geometry = (f'{indent}        android:centerX="{num(cx)}"\n{indent}        android:centerY="{num(cy)}"\n'
                    f'{indent}        android:gradientRadius="{num(r)}"\n{indent}        android:type="radial"')
    body = (f'{indent}<aapt:attr name="android:fillColor">\n{indent}    <gradient\n{geometry}>\n'
            f"{items}{indent}    </gradient>\n{indent}</aapt:attr>\n")
    return None, body


def vector_shapes(shapes, indent="    "):
    out = ""
    for s in shapes:
        inner = indent
        if s.squash:
            cx, cy, k = s.squash
            out += f'{indent}<group\n{indent}    android:pivotX="{num(cx)}"\n{indent}    android:pivotY="{num(cy)}"\n{indent}    android:scaleY="{k:.4f}">\n'
            inner = indent + "    "
        attr, body = vector_fill(s.fill, inner + "    ")
        if body:
            out += f'{inner}<path android:pathData="{s.d}">\n{body}{inner}</path>\n'
        else:
            out += f'{inner}<path\n{attr}\n{inner}    android:pathData="{s.d}" />\n'
        if s.squash:
            out += f"{indent}</group>\n"
    return out


def vector(width, height, viewport_w, viewport_h, body, uses_gradient):
    ns = ' xmlns:aapt="http://schemas.android.com/aapt"' if uses_gradient else ""
    return (HEADER + f'<vector xmlns:android="http://schemas.android.com/apk/res/android"{ns}\n'
            f'    android:width="{width}dp"\n    android:height="{height}dp"\n'
            f'    android:viewportWidth="{num(viewport_w)}"\n    android:viewportHeight="{num(viewport_h)}">\n' + body + "</vector>\n")


def group(body, tx, ty, s):
    lines = body.splitlines(keepends=True)
    inner = "".join("    " + line for line in lines)
    return (f'    <group\n        android:translateX="{tx:.3f}"\n        android:translateY="{ty:.3f}"\n'
            f'        android:scaleX="{s:.4f}"\n        android:scaleY="{s:.4f}">\n{inner}    </group>\n')


def placement():
    """A conta de ICON_ZOOM como deslocamento e escala: x' = tx + ZOOM * x."""
    cx, cy = ICON_ART_CENTER
    return 54 + ICON_NUDGE - ICON_ZOOM * cx, 54 - ICON_ZOOM * cy, ICON_ZOOM


def placed(body):
    """O desenho da marca na posição do ícone (ver ICON_ZOOM)."""
    return group(body, *placement())


def svg_placed():
    """A mesma conta de placed(), como transform do SVG."""
    tx, ty, zoom = placement()
    return f"translate({tx:.3f} {ty:.3f}) scale({zoom:.4f})"


# ---- saída: SVG (só para conferir) ---------------------------------------------------------------

def svg_shapes(shapes, defs, prefix):
    out = ""
    for i, s in enumerate(shapes):
        kind = s.fill[0]
        if kind == "solid":
            _, color, alpha = s.fill
            paint = f'fill="{color}" fill-opacity="{alpha:g}"'
        else:
            gid = f"{prefix}{i}"
            stops = "".join(f'<stop offset="{o:g}" stop-color="{c}" stop-opacity="{a:g}"/>' for o, c, a in s.fill[-1])
            if kind == "linear":
                _, x1, y1, x2, y2, _ = s.fill
                defs.append(f'<linearGradient id="{gid}" gradientUnits="userSpaceOnUse" x1="{x1}" y1="{y1}" x2="{x2}" y2="{y2}">{stops}</linearGradient>')
            else:
                _, cx, cy, r, _ = s.fill
                defs.append(f'<radialGradient id="{gid}" gradientUnits="userSpaceOnUse" cx="{cx}" cy="{cy}" r="{r}">{stops}</radialGradient>')
            paint = f'fill="url(#{gid})"'
        transform = ""
        if s.squash:
            cx, cy, k = s.squash
            transform = f' transform="translate({cx} {cy}) scale(1 {k}) translate({-cx} {-cy})"'
        out += f'<path d="{s.d}" {paint}{transform}/>'
    return out


# ---- os arquivos -------------------------------------------------------------------------------

def write(path, text):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(text)


def colors():
    lines = [HEADER + "<resources>"]
    for key, (top, bottom, _, light, glow, _) in PALETTE.items():
        lines += [
            f'    <color name="launcher_{key}_top">{argb(top)}</color>',
            f'    <color name="launcher_{key}_bottom">{argb(bottom)}</color>',
            f'    <color name="launcher_{key}_light">{argb(light)}</color>',
            f'    <color name="launcher_{key}_glow">{argb(glow)}</color>',
        ]
    lines.append("</resources>\n")
    write(RES / "values/launcher.xml", "\n".join(lines))


def gradient_xml(key, diagonal, indent="    "):
    # 270 = de cima para baixo; 315 = do canto de cima à esquerda para o de baixo à direita.
    angle = 315 if diagonal else 270
    i = indent
    return (f'{i}<gradient\n{i}    android:angle="{angle}"\n'
            f'{i}    android:endColor="@color/launcher_{key}_bottom"\n'
            f'{i}    android:startColor="@color/launcher_{key}_top" />\n')


def background(top, bottom, diagonal, w, h):
    if diagonal:
        fill = ("linear", 0, 0, w, h, [(0, top, 1), (1, bottom, 1)])
    else:
        fill = ("linear", 0, 0, 0, h, [(0, top, 1), (1, bottom, 1)])
    return Shape(f"M0,0h{num(w)}v{num(h)}h{num(-w)}z", fill)


def icon(key, top, bottom, diagonal, light, glow):
    write(RES / f"drawable/ic_launcher_{key}_background.xml",
          HEADER + '<shape xmlns:android="http://schemas.android.com/apk/res/android" android:shape="rectangle">\n'
          + gradient_xml(key, diagonal) + "</shape>\n")
    path = RES / f"drawable-xxxhdpi/ic_launcher_{key}_foreground.webp"
    path.parent.mkdir(parents=True, exist_ok=True)
    icon_bitmap(key).save(path, lossless=True, quality=100, method=6)

    write(RES / f"mipmap-anydpi-v26/ic_launcher_{key}.xml",
          HEADER + '<adaptive-icon xmlns:android="http://schemas.android.com/apk/res/android">\n'
          f'    <background android:drawable="@drawable/ic_launcher_{key}_background" />\n'
          f'    <foreground android:drawable="@drawable/ic_launcher_{key}_foreground" />\n'
          '    <monochrome android:drawable="@drawable/ic_launcher_monochrome" />\n</adaptive-icon>\n')

    write(RES / f"mipmap-anydpi/ic_launcher_{key}.xml",
          HEADER + "<!-- Android 6 e 7 (sem ícone adaptativo): o mesmo desenho num quadrado arredondado. -->\n"
          '<layer-list xmlns:android="http://schemas.android.com/apk/res/android">\n    <item>\n'
          '        <shape android:shape="rectangle">\n'
          + gradient_xml(key, diagonal, indent="            ")
          + '            <corners android:radius="12dp" />\n        </shape>\n    </item>\n'
          f'    <item android:drawable="@drawable/ic_launcher_{key}_foreground" />\n</layer-list>\n')


def one_color_mark(flat=False, end=90.0):
    """Uma cor só (o sistema pinta, e só a opacidade conta): a fresta inteira e o facho mais fraco,
    sumindo até [end] (a borda visível), com os grãos de poeira mais fortes do ícone. [flat]: o
    facho chapado, sem a poeira (Android 6, e o tamanho pequeno da notificação)."""
    x0 = SLIT[2]
    cy = (SLIT[1] + SLIT[3]) / 2
    half0 = (SLIT[3] - SLIT[1]) / 2 - 1.0
    half1 = half0 + (end - x0) * BEAM_SPREAD
    beam = polygon([(x0, cy - half0), (end, cy - half1), (end, cy + half1), (x0, cy + half0)])
    slit = Shape(rounded(*SLIT), ("solid", "#FFFFFF", 1.0))
    if flat:
        return [Shape(beam, ("solid", "#FFFFFF", 0.4)), slit]
    fade = ("linear", x0, cy, end, cy, [(0, "#FFFFFF", 0.62), (0.5, "#FFFFFF", 0.34), (1, "#FFFFFF", 0.1)])
    dots = [Shape(circle(x, y, max(r, 0.9)), ("solid", "#FFFFFF", 0.9)) for kind, x, y, r, o in icon_specks() if kind == "dot" and o >= 0.45]
    return [Shape(beam, fade), *dots, slit]


def monochrome():
    # O ícone temático só existe do Android 13 em diante, que desenha degradê: o arquivo fica na
    # pasta dos ícones adaptativos (v26), fora do alcance do Android 6. Na mesma posição do ícone
    # colorido, com o facho indo até a borda visível depois da conta.
    write(RES / "drawable-v26/ic_launcher_monochrome.xml",
          vector(108, 108, 108, 108, placed(vector_shapes(one_color_mark(end=ICON_EDGE))), True))


def notification_icon():
    # O mesmo desenho do monocromático, recortado em volta da marca: o ícone pequeno da barra de
    # status tem 24dp, e na grade de 108 a marca ficaria minúscula. A fresta começa em 51 e o facho
    # vai até 90: o quadrado de 48 em volta deles começa em (46, 30). Sem a poeira, que não aparece
    # nesse tamanho; o facho some em degradê do Android 7 em diante.
    faded = [s for s in one_color_mark() if s.fill[0] != "solid" or s.d == rounded(*SLIT)]
    for folder, shapes, gradient in (("drawable-v24", faded, True), ("drawable", one_color_mark(flat=True), False)):
        write(RES / f"{folder}/ic_notification.xml", vector(24, 24, 48, 48, group(vector_shapes(shapes), -46, -30, 1), gradient))


# O banner da TV: 320x180dp. O logotipo aprovado, desenhado nas medidas do estudo (um bloco de
# 760x300 com a letra em 88) e reduzido: a fresta, o facho com a poeira atravessando o nome e o
# nome. A fresta e o fim da palavra ficam à mesma distância das bordas. Desde a 1.0.4 (pedido do
# Johan, vendo o cartão no launcher) o logotipo todo ocupa mais do banner: com a letra em 37dp, ele
# ficava pequeno no meio do cartão. O fim do facho passa da borda direita, já quase apagado.
BANNER_W, BANNER_H = 320, 180
LOCKUP_SCALE = 48 / 88  # a letra do nome fica com 48dp (era 37dp até a 1.0.3)
LOCKUP_SLIT = (149.7, 88.3, 166.3, 210.6, 2.8)
LOCKUP_CORE = (156.4, 96.0, 159.6, 203.0, 1.6)
LOCKUP_BLOOM = (158.0, 149.4, 50.0, 75.0)
LOCKUP_BEAM = (160.0, 700.0, 89.4, 210.0, 39.0, 261.0)  # x0, x1, em cima e embaixo na fresta, em cima e embaixo no fim
LOCKUP_BEAM_SOFT = 5.0  # a borda suave do facho, para cada lado
# A luz do facho do banner: junto da fresta, no meio do caminho e na borda direita do banner. Até
# 2026-11-29 ela sumia logo antes da borda, e o Johan via o facho quase não chegar ao fim do cartão:
# agora ela ainda tem um pouco de luz na borda e passa dela.
LOCKUP_BEAM_LIGHT = (0.38, 0.17, 0.1)
LOCKUP_TEXT_X, LOCKUP_TEXT_SIZE, LOCKUP_BASELINE = 210.0, 88.0, 182.56
LOCKUP_MIDDLE = 150.0  # a altura que fica no meio do banner


def lockup_specks():
    """A poeira do logotipo: grãos pequenos e nítidos de brilho variado, médios fora de foco e
    alguns discos grandes, em grupinhos, mais fracos longe da fresta e perto das bordas do facho."""
    rng = random.Random(41)
    count, unit, clusters = 120, 1.0, 7
    x0, x1 = 170.0, 700.0
    top = lambda x: 89.4 - (x - 160) * 0.0933 + 3
    bottom = lambda x: 210.0 + (x - 160) * 0.0943 - 3
    out = []
    span = x1 - x0
    centers = [(x0 + span * rng.uniform(0.05, 0.85) ** 1.15, rng.uniform(0.2, 0.8)) for _ in range(clusters)]
    tries = 0
    while len(out) < count and tries < count * 40:
        tries += 1
        if rng.random() < 0.4:
            cx, cv = rng.choice(centers)
            x = rng.gauss(cx, span * 0.05)
            v = cv + rng.gauss(0, 0.16)
        else:
            x = x0 + span * rng.random() ** 1.35
            v = rng.random()
        if not (x0 + 2 * unit <= x <= x1) or not (0.04 <= v <= 0.96):
            continue
        y = top(x) + (bottom(x) - top(x)) * v
        t = (x - x0) / span
        fall = max(0.16, (1 - t) ** 1.05)
        fall *= min(1.0, 0.5 + min(v, 1 - v) * 4)
        k = rng.random()
        if k < 0.50:
            o = rng.choice([0.3, 0.45, 0.6, 0.8, 1.0]) * rng.uniform(0.8, 1.0)
            out.append(("dot", x, y, rng.uniform(0.55, 1.5) * unit, min(1, o * fall * 1.15)))
        elif k < 0.54:  # um grão alongado, de passagem: aqui, um grão nítido um pouco maior
            out.append(("dot", x, y, rng.uniform(1.4, 2.4) * unit * 0.62, rng.uniform(0.4, 0.7) * fall))
            rng.uniform(-25, 25)
        elif k < 0.86:
            out.append(("soft", x, y, rng.uniform(2.2, 4.6) * unit, rng.uniform(0.4, 0.8) * fall))
        else:
            out.append(("soft", x, y, rng.uniform(6, 13) * unit, rng.uniform(0.16, 0.3) * fall))
    # Os que mal apareceriam no tamanho do banner ficam de fora.
    return [s for s in out if s[4] >= 0.06]


def lockup_edge(text_end):
    """O x do logotipo que cai na borda direita do banner."""
    width = (text_end - LOCKUP_SLIT[0]) * LOCKUP_SCALE
    tx = (BANNER_W - width) / 2 - LOCKUP_SLIT[0] * LOCKUP_SCALE
    return (BANNER_W - tx) / LOCKUP_SCALE


class Lockup:
    """O logotipo, nas medidas do estudo: o brilho, o facho, a poeira, a fresta com o miolo (slit) e
    o nome (word, "beam" e "tube"), e onde o nome termina (text_end)."""

    def __init__(self, light, glow, letters, slit=None):
        core, core_alpha = core_of(slit or light, light)
        cone = mix(light, glow, 0.5)
        dust = mix(light, "#FFFFFF", 0.5)
        # Três cores: um degradê só, do começo de "beam" ao fim de "tube". Quatro: cada parte com o
        # seu (o começo e o fim de "beam", depois os de "tube"), para as duas partes em cores diferentes.
        parts = word_parts(letters)
        spacing = -0.02 * LOCKUP_TEXT_SIZE
        self.word, x = [], LOCKUP_TEXT_X
        for (text, font), (start, end) in zip(NAME, parts):
            d, width = text_run(text, font, LOCKUP_TEXT_SIZE, x, LOCKUP_BASELINE, spacing)
            self.word.append(Shape(d, ("linear", x, 0, x + width, 0, [(0, start, 1.0), (1, end, 1.0)])))
            x += width
        self.text_end = x - spacing
        cx, cy, rx, ry = LOCKUP_BLOOM
        self.bloom = ellipse(cx, cy, rx, ry, [(0, glow, 0.55), (0.45, glow, 0.18), (1, glow, 0.0)])
        bx0, bx1, top0, bottom0, top1, bottom1 = LOCKUP_BEAM
        near, middle_light, far = LOCKUP_BEAM_LIGHT
        soft = LOCKUP_BEAM_SOFT * 1.2
        self.beam = Beam(cone, bx0, bx1, (top0, top1), (bottom0, bottom1), (soft, soft), (soft, soft),
                         [(bx0, near), (bx0 + (bx1 - bx0) * 0.45, middle_light),
                          (lockup_edge(self.text_end), far), (bx1, far * 0.6)])
        self.specks = speck_shapes(lockup_specks(), dust)
        self.slit = [
            Shape(rounded(*LOCKUP_SLIT), ("solid", slit or light, 1.0)),
            Shape(rounded(*LOCKUP_CORE), ("linear", 158, LOCKUP_CORE[1], 158, LOCKUP_CORE[3], [(0, core, 0.0), (0.25, core, core_alpha), (0.75, core, core_alpha), (1, core, 0.0)])),
        ]


def banner_offset(text_end):
    """Onde o logotipo fica no banner: a fresta de um lado e o fim da palavra do outro, à mesma
    distância das bordas."""
    width = (text_end - LOCKUP_SLIT[0]) * LOCKUP_SCALE
    tx = (BANNER_W - width) / 2 - LOCKUP_SLIT[0] * LOCKUP_SCALE
    ty = BANNER_H / 2 - LOCKUP_MIDDLE * LOCKUP_SCALE
    return tx, ty


# ---- saída: imagem (o ícone colorido e o banner da TV) ------------------------------------------

def hexf(hex_color):
    import numpy as np
    return np.array(rgb(hex_color), dtype=np.float64) / 255.0


def paint(img, color, alpha):
    """Pinta [color] com a opacidade [alpha] por cima de [img] (RGBA pré-multiplicado, de 0 a 1)."""
    a = alpha[..., None]
    img[..., :3] = hexf(color) * a + img[..., :3] * (1 - a)
    img[..., 3:] = a + img[..., 3:] * (1 - a)


def radial(img, shape, X, Y):
    """O brilho (uma elipse com degradê radial), calculado ponto a ponto."""
    _, cx, cy, r, stops = shape.fill
    k = shape.squash[2] if shape.squash else 1.0
    t = ((X - cx) / r) ** 2 + ((Y - cy) / (r * k)) ** 2
    import numpy as np
    t = np.sqrt(t)
    positions, colors, alphas = zip(*stops)
    alpha = np.interp(t, positions, alphas) * (t <= 1)
    paint(img, colors[0], alpha)


def cairo_layer(img, body, defs, view):
    """Desenha formas SVG pelo cairo (a poeira, a fresta e o nome: nítidos, sem borda suave) e põe
    por cima de [img]."""
    import cairosvg
    import numpy as np
    from PIL import Image
    h, w = img.shape[:2]
    x, y, vw, vh = view
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="{num(x)} {num(y)} {num(vw)} {num(vh)}" width="{w}" height="{h}">'
           f'<defs>{"".join(defs)}</defs>{body}</svg>')
    layer = np.asarray(Image.open(io.BytesIO(cairosvg.svg2png(bytestring=svg.encode()))).convert("RGBA")) / 255.0
    layer = np.concatenate([layer[..., :3] * layer[..., 3:], layer[..., 3:]], axis=2)
    img[...] = layer + img * (1 - layer[..., 3:])


def bayer(n=8):
    """A matriz de Bayer n x n, com os valores entre -0,5 e 0,5."""
    import numpy as np
    b = np.zeros((1, 1))
    while b.shape[0] < n:
        b = np.block([[4 * b, 4 * b + 2], [4 * b + 3, 4 * b + 1]])
    return (b + 0.5) / b.size - 0.5


def to_8bit(img, alpha=True):
    """De volta a 8 bits, com um pontilhado ordenado (Bayer 8x8, meio passo para cada lado), para
    os degradês escuros e longos não aparecerem em faixas. Ordenado, e não sorteado, para a imagem
    sem perda ficar pequena (o padrão se repete) e sair sempre igual; e onde é transparente continua
    transparente."""
    import numpy as np
    from PIL import Image
    h, w = img.shape[:2]
    pattern = np.tile(bayer(), (h // 8 + 1, w // 8 + 1))[:h, :w][..., None]
    a = img[..., 3:]
    color = np.where(a > 1e-6, img[..., :3] / np.maximum(a, 1e-6), 0.0)

    def quantize(v):
        return np.clip(np.round(v * 255 + pattern), 0, 255).astype(np.uint8)

    if not alpha:
        return Image.fromarray(quantize(color), "RGB")
    return Image.fromarray(np.concatenate([quantize(color), quantize(a)], axis=2), "RGBA")


def icon_float(key, size=ICON_PX):
    """A marca do ícone, na posição dele, numa imagem de [size] pixels para os 108dp (pré-multiplicada)."""
    import numpy as np
    top, bottom, diagonal, light, glow, letters = PALETTE[key]
    units = (np.arange(size) + 0.5) * 108.0 / size
    X, Y = np.meshgrid(units, units)
    img = np.zeros((size, size, 4))
    mark = Mark(light, glow, letters, SLIT_COLOR.get(key))
    radial(img, mark.bloom, X, Y)
    paint(img, mark.beam.color, mark.beam.alpha(X, Y))
    defs = []
    cairo_layer(img, svg_shapes(mark.top, defs, "t"), defs, (0, 0, 108, 108))
    return img


def icon_bitmap(key, size=ICON_PX):
    return to_8bit(icon_float(key, size))


def background_float(key, w, h):
    """O fundo do ícone ou do banner: de cima para baixo, ou na diagonal (o vivo)."""
    import numpy as np
    top, bottom, diagonal = PALETTE[key][:3]
    xs, ys = (np.arange(w) + 0.5) / w, (np.arange(h) + 0.5) / h
    X, Y = np.meshgrid(xs, ys)
    if diagonal:
        # O degradê vai do canto de cima à esquerda ao de baixo à direita, como no vetor (x1=0,y1=0 a x2=w,y2=h).
        t = (X * w * w + Y * h * h) / (w * w + h * h)
    else:
        t = Y
    img = np.ones((h, w, 4))
    img[..., :3] = hexf(top) + (hexf(bottom) - hexf(top)) * t[..., None]
    return img


def banner_float(key, size=BANNER_PX):
    import numpy as np
    top, bottom, diagonal, light, glow, letters = PALETTE[key]
    w, h = size
    img = background_float(key, w, h)
    lockup = Lockup(light, glow, letters, SLIT_COLOR.get(key))
    tx, ty = banner_offset(lockup.text_end)
    X, Y = np.meshgrid((np.arange(w) + 0.5) * BANNER_W / w, (np.arange(h) + 0.5) * BANNER_H / h)
    LX, LY = (X - tx) / LOCKUP_SCALE, (Y - ty) / LOCKUP_SCALE
    radial(img, lockup.bloom, LX, LY)
    paint(img, lockup.beam.color, lockup.beam.alpha(LX, LY))
    defs = []
    body = (f'<g transform="translate({tx:.4f} {ty:.4f}) scale({LOCKUP_SCALE:.6f})">'
            + svg_shapes(lockup.specks + lockup.slit + lockup.word, defs, "t") + "</g>")
    cairo_layer(img, body, defs, (0, 0, BANNER_W, BANNER_H))
    return img


def banner_bitmap(key, size=BANNER_PX):
    return to_8bit(banner_float(key, size), alpha=False)


def tv_banner(key):
    path = RES / f"drawable-xhdpi/tv_banner_{key}.webp"
    path.parent.mkdir(parents=True, exist_ok=True)
    banner_bitmap(key).save(path, lossless=True, quality=100, method=6)


def remove_old_vectors():
    """Os vetores do ícone colorido e do banner, de antes das imagens (até 2026-11-29)."""
    for key in PALETTE:
        for folder in ("drawable", "drawable-v24"):
            for name in (f"ic_launcher_{key}_foreground.xml", f"tv_banner_{key}.xml"):
                (RES / folder / name).unlink(missing_ok=True)


def preview(folder):
    """Desenha o ícone (com as máscaras, em 432 px para os 72dp visíveis), o banner (em 1280x720) e
    o monocromático em PNG, para conferir."""
    import cairosvg
    import numpy as np

    folder.mkdir(parents=True, exist_ok=True)
    for key in PALETTE:
        n = 648
        img = background_float(key, n, n)
        mark = icon_float(key, n)
        img = mark + img * (1 - mark[..., 3:])
        units = (np.arange(n) + 0.5) * 108.0 / n
        X, Y = np.meshgrid(units, units)
        masks = {
            "circle": np.clip(36 - np.hypot(X - 54, Y - 54), 0, 1 / 6) * 6,
            "squircle": np.clip(20 - np.hypot(np.maximum(np.abs(X - 54) - 16, 0), np.maximum(np.abs(Y - 54) - 16, 0)), 0, 1 / 6) * 6,
        }
        for name, mask in masks.items():
            shown = img * mask[..., None]
            to_8bit(shown).crop((108, 108, 540, 540)).save(folder / f"icon_{key}_{name}.png")
        to_8bit(banner_float(key, (1280, 720)), alpha=False).save(folder / f"banner_{key}.png")
    defs = []
    svg = (f'<svg xmlns="http://www.w3.org/2000/svg" viewBox="18 18 72 72" width="432" height="432"><rect x="18" y="18" width="72" height="72" fill="#333"/>'
           f'<g transform="{svg_placed()}">{svg_shapes(one_color_mark(end=ICON_EDGE), defs, "m")}</g></svg>')
    cairosvg.svg2png(bytestring=svg.encode(), write_to=str(folder / "monochrome.png"))


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--preview", type=Path, help="só desenha PNGs nesta pasta, sem mexer no app")
    args = parser.parse_args()
    if args.preview:
        preview(args.preview)
        return
    colors()
    monochrome()
    notification_icon()
    remove_old_vectors()
    for key, (top, bottom, diagonal, light, glow, letters) in PALETTE.items():
        icon(key, top, bottom, diagonal, light, glow)
        tv_banner(key)
        print(key)


if __name__ == "__main__":
    main()
