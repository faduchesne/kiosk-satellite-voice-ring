#!/usr/bin/env python3
"""Draws assets/icon.png (256x256): an LED ring around a microphone. Original artwork, no third-party logo."""
import math
import pathlib
from PIL import Image, ImageDraw, ImageFilter

S = 4                      # supersampling
N = 256 * S
img = Image.new("RGBA", (N, N), (0, 0, 0, 0))
d = ImageDraw.Draw(img)

# Rounded dark tile
d.rounded_rectangle((0, 0, N - 1, N - 1), radius=56 * S, fill=(18, 24, 38, 255))

cx = cy = N / 2
ring_r = 82 * S
dot_r = 11 * S
count = 12
# Blue to green around the ring, the colors the plugin uses by default
def mix(t):
    a, b = (0, 128, 255), (0, 192, 112)
    return tuple(int(a[i] + (b[i] - a[i]) * t) for i in range(3))

glow = Image.new("RGBA", (N, N), (0, 0, 0, 0))
g = ImageDraw.Draw(glow)
for i in range(count):
    ang = -math.pi / 2 + 2 * math.pi * i / count
    x, y = cx + ring_r * math.cos(ang), cy + ring_r * math.sin(ang)
    t = i / (count - 1)
    lit = i < 9                                   # the ring is partly lit, like a state in progress
    col = mix(t) if lit else (52, 62, 84)
    if lit:
        g.ellipse((x - dot_r * 1.9, y - dot_r * 1.9, x + dot_r * 1.9, y + dot_r * 1.9), fill=col + (90,))
glow = glow.filter(ImageFilter.GaussianBlur(10 * S))
img = Image.alpha_composite(img, glow)
d = ImageDraw.Draw(img)
for i in range(count):
    ang = -math.pi / 2 + 2 * math.pi * i / count
    x, y = cx + ring_r * math.cos(ang), cy + ring_r * math.sin(ang)
    t = i / (count - 1)
    col = mix(t) if i < 9 else (52, 62, 84)
    d.ellipse((x - dot_r, y - dot_r, x + dot_r, y + dot_r), fill=col + (255,))

# Microphone: capsule, cradle, stand
body = (225, 232, 245, 255)
d.rounded_rectangle((cx - 17 * S, cy - 40 * S, cx + 17 * S, cy + 12 * S), radius=17 * S, fill=body)
d.arc((cx - 30 * S, cy - 22 * S, cx + 30 * S, cy + 34 * S), 0, 180, fill=body, width=6 * S)
d.rectangle((cx - 3 * S, cy + 33 * S, cx + 3 * S, cy + 46 * S), fill=body)
d.rounded_rectangle((cx - 17 * S, cy + 44 * S, cx + 17 * S, cy + 50 * S), radius=3 * S, fill=body)
# Grille lines
for k in (-22, -12, -2):
    d.line((cx - 12 * S, cy + k * S, cx + 12 * S, cy + k * S), fill=(18, 24, 38, 255), width=2 * S)

out = img.resize((256, 256), Image.LANCZOS)
path = pathlib.Path(__file__).resolve().parent.parent / "assets" / "icon.png"
path.parent.mkdir(exist_ok=True)
out.save(path)
print(path, path.stat().st_size, "octets", out.size)
