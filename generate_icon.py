#!/usr/bin/env python3
"""Generate Shulker Browser's mod menu icon: a shulker box opened where it sits.

A purple shulker box standing in an inventory slot, its lid risen off it the
way a shulker's does, and what was packed inside coming up into the gap: a
diamond, a golden apple, an ender pearl. The box is drawn in the same
isometric view the game draws block items in a slot, from the shulker entity
texture's own lid and base faces, so it is the shulker box a player knows; the
slot is vanilla's slot sprite, the items vanilla's item sprites at x2. Source
pixels are read straight out of the vanilla Minecraft jar and mapped nearest
neighbour, never smoothed.

Pure stdlib PNG reader and writer (zlib + struct) so it runs without Pillow, the
same script generated art approach as the rest of the suite. Deterministic:
re-running produces identical bytes.

Usage: python3 generate_icon.py [path/to/minecraft.jar]
"""

import glob
import os
import struct
import sys
import zipfile
import zlib

HERE = os.path.dirname(os.path.abspath(__file__))
OUT = os.path.join(HERE, "src/main/resources/assets/shulker-browser-justfatlard/icon.png")

CLEAR = (0, 0, 0, 0)
_JAR = None


def minecraft_version():
    """The version this mod targets, so the sprite is cut from the same jar the
    mod is built against rather than whatever happens to be cached."""
    path = os.path.join(HERE, "gradle.properties")
    if not os.path.exists(path):
        return None
    for line in open(path):
        key, sep, value = line.partition("=")
        if sep and key.strip() == "minecraft_version":
            return value.strip()
    return None


def find_jar():
    """Loom caches the remapped Minecraft jars after a build; that is where the
    vanilla art comes from. Override with an argument or $MINECRAFT_JAR."""
    global _JAR
    if _JAR:
        return _JAR
    if len(sys.argv) > 1:
        _JAR = sys.argv[1]
        return _JAR
    if os.environ.get("MINECRAFT_JAR"):
        _JAR = os.environ["MINECRAFT_JAR"]
        return _JAR
    cache = os.path.expanduser("~/.gradle/caches/fabric-loom")
    names = ("minecraft-merged.jar", "minecraft-client.jar")
    found = []
    version = minecraft_version()
    if version:
        for name in names:
            found += glob.glob(os.path.join(cache, version, name))
    if not found:
        for name in names:
            found += glob.glob(os.path.join(cache, "*", name))
    if not found:
        sys.exit("no cached Minecraft jar found: build the mod once, "
                 "or pass a jar path as the first argument")
    _JAR = max(found, key=os.path.getmtime)
    return _JAR


def vanilla(name):
    """Read assets/minecraft/textures/<name> out of the vanilla jar."""
    with zipfile.ZipFile(find_jar()) as jar:
        return decode_png(jar.read("assets/minecraft/textures/" + name))


def decode_png(data):
    """Minimal PNG reader: no interlacing, every colour type and bit depth
    vanilla actually ships. Returns rows of RGBA tuples."""
    pos = 8
    idat = b""
    width = height = depth = ctype = None
    palette = trns = None
    while pos < len(data):
        (length,) = struct.unpack(">I", data[pos:pos + 4])
        tag = data[pos + 4:pos + 8]
        body = data[pos + 8:pos + 8 + length]
        pos += 12 + length
        if tag == b"IHDR":
            width, height, depth, ctype, _, _, interlace = struct.unpack(">IIBBBBB", body)
            assert interlace == 0, "interlaced PNG not supported"
        elif tag == b"PLTE":
            palette = body
        elif tag == b"tRNS":
            trns = body
        elif tag == b"IDAT":
            idat += body
        elif tag == b"IEND":
            break

    channels = {0: 1, 2: 3, 3: 1, 4: 2, 6: 4}[ctype]
    stride = (width * channels * depth + 7) // 8
    step = max(1, (channels * depth) // 8)
    raw = zlib.decompress(idat)
    out = bytearray(stride * height)
    prev = bytearray(stride)
    p = 0
    for y in range(height):
        filt = raw[p]
        p += 1
        line = bytearray(raw[p:p + stride])
        p += stride
        if filt == 1:
            for i in range(step, stride):
                line[i] = (line[i] + line[i - step]) & 0xFF
        elif filt == 2:
            for i in range(stride):
                line[i] = (line[i] + prev[i]) & 0xFF
        elif filt == 3:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                line[i] = (line[i] + ((a + prev[i]) >> 1)) & 0xFF
        elif filt == 4:
            for i in range(stride):
                a = line[i - step] if i >= step else 0
                b = prev[i]
                c = prev[i - step] if i >= step else 0
                pa, pb, pc = abs(b - c), abs(a - c), abs(a + b - 2 * c)
                pr = a if (pa <= pb and pa <= pc) else (b if pb <= pc else c)
                line[i] = (line[i] + pr) & 0xFF
        out[y * stride:(y + 1) * stride] = line
        prev = line

    pixels = []
    if depth < 8:
        per = 8 // depth
        mask = (1 << depth) - 1
        for y in range(height):
            base = y * stride
            row = []
            for x in range(width):
                i = x * channels
                value = (out[base + i // per] >> (8 - depth * (i % per + 1))) & mask
                if ctype == 3:
                    r, g, b = palette[value * 3:value * 3 + 3]
                    a = trns[value] if trns and value < len(trns) else 255
                    row.append((r, g, b, a))
                else:
                    v = value * 255 // mask
                    row.append((v, v, v, 255))
            pixels.append(row)
        return pixels

    for y in range(height):
        base = y * stride
        row = []
        for x in range(width):
            i = base + x * channels
            if ctype == 6:
                row.append(tuple(out[i:i + 4]))
            elif ctype == 2:
                row.append((out[i], out[i + 1], out[i + 2], 255))
            elif ctype == 4:
                row.append((out[i], out[i], out[i], out[i + 1]))
            elif ctype == 0:
                row.append((out[i], out[i], out[i], 255))
            else:
                r, g, b = palette[out[i] * 3:out[i] * 3 + 3]
                a = trns[out[i]] if trns and out[i] < len(trns) else 255
                row.append((r, g, b, a))
        pixels.append(row)
    return pixels


def write_png(path, pixels):
    """pixels: rows of RGBA tuples."""
    height = len(pixels)
    width = len(pixels[0])
    raw = b"".join(b"\x00" + b"".join(bytes(px) for px in row) for row in pixels)

    def chunk(tag, body):
        c = tag + body
        return struct.pack(">I", len(body)) + c + struct.pack(">I", zlib.crc32(c))

    ihdr = struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0)
    png = (b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr)
           + chunk(b"IDAT", zlib.compress(raw, 9)) + chunk(b"IEND", b""))
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "wb") as f:
        f.write(png)
    print("wrote %s (%dx%d)" % (path, width, height))


def shade(px, factor):
    """Darken (or brighten) a pixel, alpha untouched."""
    return tuple(min(255, int(c * factor)) for c in px[:3]) + (px[3],)


SIZE = 128
PANEL = (198, 198, 198, 255)      # the container screen's grey
OUTLINE = (24, 8, 36, 255)        # a deep purple-black ring around the box
ENTITY = "entity/shulker/shulker_purple.png"

# The isometric view: one texel along X or Z steps 2px across and 1px down,
# one texel up is 2.5px; the same 2:1 a block item has in a slot.
ISO_H = 2.0
ISO_V = 2.5
CX, CY = 64, 88                   # where the box's ground corner (0, 0, 0) lands

TOP, LEFT, RIGHT = 1.0, 0.82, 0.62   # face shading, as the game lights a block item
INSIDE = 0.42                        # the inside of the box
LID_INSIDE = 0.30                    # the inside of the lid, seen through its notches
LID_LIFT = (-4, 13, -4)              # how far the lid has risen (and drifted back)

SLOT = (28, 52, 4)                   # left, top, scale of the slot the box sits in
ITEMS = [("diamond", 30, 57), ("golden_apple", 48, 47), ("ender_pearl", 66, 57)]

_TEXTURES = {}


def tex(name):
    if name not in _TEXTURES:
        _TEXTURES[name] = vanilla(name)
    return _TEXTURES[name]


def canvas(fill):
    return [[fill] * SIZE for _ in range(SIZE)]


def blit(dst, src, sx, sy, sw, sh, dx, dy, scale):
    """Stamp a source rect at an integer scale; transparent pixels skipped."""
    for y in range(sh * scale):
        for x in range(sw * scale):
            px = src[sy + y // scale][sx + x // scale]
            if px[3] and 0 <= dy + y < SIZE and 0 <= dx + x < SIZE:
                dst[dy + y][dx + x] = px


def project(X, Y, Z):
    """World texel coordinates to screen pixels."""
    return (CX + (X - Z) * ISO_H, CY + (X + Z) * ISO_H / 2 - Y * ISO_V)


def axis(dX, dY, dZ):
    """A world step as a screen step."""
    return ((dX - dZ) * ISO_H, (dX + dZ) * ISO_H / 2 - dY * ISO_V)


def face(dst, sx, sy, sw, sh, origin, u, v, tint):
    """Map the sw x sh rect of the shulker texture onto the screen
    parallelogram origin + a*u + b*v (world coordinates), by sampling the
    texel under each pixel centre: nearest neighbour, never filtered."""
    src = tex(ENTITY)
    ox, oy = project(*origin)
    A, B = axis(*u), axis(*v)
    det = A[0] * B[1] - A[1] * B[0]
    xs = [ox + a * A[0] + b * B[0] for a in (0, sw) for b in (0, sh)]
    ys = [oy + a * A[1] + b * B[1] for a in (0, sw) for b in (0, sh)]
    for y in range(max(0, int(min(ys)) - 1), min(SIZE, int(max(ys)) + 2)):
        for x in range(max(0, int(min(xs)) - 1), min(SIZE, int(max(xs)) + 2)):
            px, py = x + 0.5 - ox, y + 0.5 - oy
            a = (px * B[1] - py * B[0]) / det
            b = (A[0] * py - A[1] * px) / det
            if 0 <= a < sw and 0 <= b < sh:
                c = src[sy + int(b)][sx + int(a)]
                if c[3]:
                    dst[y][x] = shade(c, tint)


# Shulker entity texture regions (64x64 sheet).
LID_TOP = (16, 0, 16, 16)
LID_SIDE = (0, 16, 16, 12)       # notched at the bottom middle, where the base's tab fits
BASE_SIDE = (0, 44, 16, 8)       # a tab at the top middle, the corners cut away
BASE_FLOOR = (32, 28, 16, 16)


def draw_lid(lay):
    """The lid, a 16x12x16 shell, raised off the base."""
    dx, dy, dz = LID_LIFT
    bottom = 4 + dy                  # closed, the lid's rim sits 4 texels up the base
    top = bottom + 12
    # the two far walls, from inside: what the front notches show
    face(lay, *LID_SIDE, (16 + dx, top, dz), (-1, 0, 0), (0, -1, 0), LID_INSIDE)
    face(lay, *LID_SIDE, (dx, top, dz), (0, 0, 1), (0, -1, 0), LID_INSIDE)
    # the near walls and the top
    face(lay, *LID_SIDE, (dx, top, 16 + dz), (1, 0, 0), (0, -1, 0), LEFT)
    face(lay, *LID_SIDE, (16 + dx, top, 16 + dz), (0, 0, -1), (0, -1, 0), RIGHT)
    face(lay, *LID_TOP, (dx, top, dz), (1, 0, 0), (0, 0, 1), TOP)


def draw_base(lay):
    """The base, open: its floor and far walls from inside, what it holds
    standing up out of it, then its near walls in front."""
    face(lay, *BASE_FLOOR, (0, 0, 0), (1, 0, 0), (0, 0, 1), INSIDE)
    face(lay, *BASE_SIDE, (16, 8, 0), (-1, 0, 0), (0, -1, 0), INSIDE * 1.15)
    face(lay, *BASE_SIDE, (0, 8, 0), (0, 0, 1), (0, -1, 0), INSIDE)
    for name, x, y in ITEMS:
        blit(lay, tex("item/%s.png" % name), 0, 0, 16, 16, x, y, 2)
    face(lay, *BASE_SIDE, (0, 8, 16), (1, 0, 0), (0, -1, 0), LEFT)
    face(lay, *BASE_SIDE, (16, 8, 16), (0, 0, -1), (0, -1, 0), RIGHT)


def outline(dst, lay, width):
    """Ring the layer's silhouette in OUTLINE, then lay it over dst."""
    solid = {(x, y) for y in range(SIZE) for x in range(SIZE) if lay[y][x][3]}
    for (x, y) in solid:
        for oy in range(-width, width + 1):
            for ox in range(-width, width + 1):
                p = (x + ox, y + oy)
                if p not in solid and 0 <= p[0] < SIZE and 0 <= p[1] < SIZE:
                    dst[p[1]][p[0]] = OUTLINE
    for (x, y) in solid:
        dst[y][x] = lay[y][x]


def build_icon():
    img = canvas(PANEL)
    left, top, scale = SLOT
    blit(img, tex("gui/sprites/container/slot.png"), 0, 0, 18, 18, left, top, scale)
    lay = canvas(CLEAR)
    draw_lid(lay)
    draw_base(lay)
    outline(img, lay, 2)
    return img


if __name__ == "__main__":
    icon = build_icon()
    assert len(icon) == SIZE and len(icon[0]) == SIZE, "mod menu icons are 128x128"
    write_png(OUT, icon)
