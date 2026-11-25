"""Icona di Farmers' Exchange: covone di grano, moneta d'oro, freccia rossa in giu'.

Disegnata a 32x32 pixel e ingrandita senza sfocatura. Serve Pillow.

Uso: python tools/disegna_icona.py <cartella di uscita>
Poi: farmers_exchange.png (128x128) va in src/main/resources/ (logo della lista Mods),
anteprima_512.png in docs/icona-512.png (per Modrinth e CurseForge).
"""
import math
import os
import sys

from PIL import Image

N = 32
OUT = sys.argv[1]

PAL = {
    'sky1': (170, 216, 245, 255),
    'sky2': (198, 231, 250, 255),
    'field1': (100, 172, 66, 255),
    'field2': (80, 146, 52, 255),
    'frame': (44, 62, 30, 255),
    'grain_hi': (255, 232, 140, 255),
    'grain': (238, 186, 64, 255),
    'grain_dark': (186, 126, 30, 255),
    'straw': (226, 190, 92, 255),
    'straw_dark': (170, 128, 46, 255),
    'outline': (72, 44, 10, 255),
    'band': (150, 84, 30, 255),
    'band_dark': (96, 52, 16, 255),
    'coin_hi': (255, 246, 190, 255),
    'coin': (255, 208, 54, 255),
    'coin_mid': (236, 172, 30, 255),
    'coin_dark': (184, 122, 12, 255),
    'coin_line': (96, 60, 4, 255),
    'red': (226, 56, 52, 255),
    'red_hi': (252, 128, 116, 255),
    'red_line': (108, 16, 16, 255),
}

img = Image.new('RGBA', (N, N), (0, 0, 0, 0))
px = img.load()


def put(x, y, color):
    if 0 <= x < N and 0 <= y < N:
        px[x, y] = PAL[color]


def in_tile(x, y, r=4.0):
    if not (0 <= x < N and 0 <= y < N):
        return False
    cx = r - 0.5 if x < r else (N - r - 0.5 if x >= N - r else None)
    cy = r - 0.5 if y < r else (N - r - 0.5 if y >= N - r else None)
    if cx is None or cy is None:
        return True
    return math.hypot(x - cx, y - cy) <= r - 0.3


# ------------------------------------------------------------- background
HORIZON = 20
for y in range(N):
    for x in range(N):
        if not in_tile(x, y):
            continue
        if y < HORIZON:
            put(x, y, 'sky2' if y < 10 else 'sky1')
        else:
            put(x, y, 'field2' if (y - HORIZON) % 3 == 2 else 'field1')
for y in range(N):
    for x in range(N):
        if in_tile(x, y) and not all(in_tile(x + dx, y + dy) for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            put(x, y, 'frame')


def outline(pixels, color):
    for (x, y) in pixels:
        for dx, dy in ((1, 0), (-1, 0), (0, 1), (0, -1)):
            if (x + dx, y + dy) not in pixels:
                put(x + dx, y + dy, color)


def line(x0, y0, x1, y1):
    steps = max(abs(x1 - x0), abs(y1 - y0), 1)
    return [(round(x0 + (x1 - x0) * i / steps), round(y0 + (y1 - y0) * i / steps)) for i in range(steps + 1)]


# ------------------------------------------------------------- wheat sheaf
TIE = (10, 20)
# three ears: (tip, base of the grains); the stalk goes from the base down to the tie
EARS = [((4, 5), (6, 13)), ((10, 3), (10, 12)), ((16, 5), (14, 13))]
# stalk ends below the band, fanned out
FEET = [6, 8, 10, 12, 14]

straw = set()
grains = {}
for tip, base in EARS:
    for p in line(base[0], base[1], TIE[0], TIE[1]):
        straw.add(p)
    pts = line(tip[0], tip[1], base[0], base[1])
    for i, (x, y) in enumerate(pts):
        # braided look: two grains side by side, shifting every row
        left = (x - 1, y) if i % 2 == 0 else (x, y)
        right = (x, y) if i % 2 == 0 else (x + 1, y)
        grains[left] = 'grain_hi' if i % 2 == 0 else 'grain'
        grains[right] = 'grain' if i % 2 == 0 else 'grain_dark'
    # awns: a pixel above the tip
    grains[(tip[0], tip[1] - 1)] = 'grain_dark'
for fx in FEET:
    for p in line(TIE[0], TIE[1], fx, 28):
        straw.add(p)

shape = set(grains) | straw
outline(shape, 'outline')
for p in straw:
    put(*p, 'straw' if (p[0] + p[1]) % 2 else 'straw_dark')
for p, c in grains.items():
    put(*p, c)
# band tying the sheaf
band = {(x, y) for x in range(7, 14) for y in (20, 21)}
outline(band, 'outline')
for (x, y) in band:
    put(x, y, 'band' if y == 20 else 'band_dark')

# ------------------------------------------------------------- gold coin
CX, CY, R = 22.0, 23.0, 6.5
coin = set()
for y in range(N):
    for x in range(N):
        if math.hypot(x - CX, y - CY) <= R:
            coin.add((x, y))
outline(coin, 'coin_line')
for (x, y) in coin:
    d = math.hypot(x - CX, y - CY)
    light = (x - CX) + (y - CY)
    if d >= R - 1.2:
        put(x, y, 'coin_mid' if light < 2 else 'coin_dark')
    else:
        put(x, y, 'coin' if light < 4 else 'coin_mid')
for p in ((18, 20), (19, 19), (20, 18), (18, 21)):
    put(*p, 'coin_hi')
# a small wheat ear embossed on the coin
for p in ((22, 19), (21, 20), (23, 20), (22, 21), (21, 22), (23, 22), (22, 23), (22, 24), (22, 25), (22, 26)):
    put(*p, 'coin_dark')

# ------------------------------------------------------------- red arrow down
arrow = set()
for y in range(3, 10):
    for x in range(24, 27):
        arrow.add((x, y))
for i, y in enumerate(range(10, 15)):
    for x in range(21 + i, 30 - i):
        arrow.add((x, y))
outline(arrow, 'red_line')
for (x, y) in arrow:
    put(x, y, 'red_hi' if (x == 24 and y < 10) or (y == 10 and x < 25) else 'red')

os.makedirs(OUT, exist_ok=True)
img.save(os.path.join(OUT, 'icona_32.png'))
img.resize((128, 128), Image.NEAREST).save(os.path.join(OUT, 'farmers_exchange.png'))
img.resize((512, 512), Image.NEAREST).save(os.path.join(OUT, 'anteprima_512.png'))
# how it looks small, as in the mods list
img.resize((64, 64), Image.NEAREST).save(os.path.join(OUT, 'anteprima_64.png'))
print('ok')
