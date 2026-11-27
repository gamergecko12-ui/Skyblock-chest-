#!/usr/bin/env python3
"""Generates all textures, models, blockstates, fonts and data JSON of Skyblock Odyssey (needs Pillow)."""
import json, os, random, math
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
AS = os.path.join(ROOT, "assets", "skyodyssey")
NS = "skyodyssey"

def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)

def clamp(v): return max(0, min(255, int(v)))

# ---------------------------------------------------------------- block textures (16x16)
def tex(name, fn, size=16):
    im = Image.new("RGBA", (size, size))
    px = im.load()
    for y in range(size):
        for x in range(size):
            px[x, y] = fn(x, y)
    p = os.path.join(AS, "textures", "block", name + ".png")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    im.save(p)

def wood(base, dark, seed):
    rnd = random.Random(seed)
    plank = [rnd.randint(-10, 10) for _ in range(4)]
    grain = [[rnd.randint(-8, 8) for _ in range(16)] for _ in range(16)]
    def f(x, y):
        row = y // 4
        if y % 4 == 3: return (*dark, 255)
        k = plank[row] + grain[y][(x + row * 5) % 16] // 2
        if (x + row * 7) % 16 == 0: return (*dark, 255)
        return (clamp(base[0] + k), clamp(base[1] + k * 0.8), clamp(base[2] + k * 0.6), 255)
    return f

def metal(c1, c2, seed, rivets=True):
    rnd = random.Random(seed)
    def f(x, y):
        t = y / 15.0
        n = rnd.randint(-6, 6)
        r = c1[0] + (c2[0] - c1[0]) * t + n
        g = c1[1] + (c2[1] - c1[1]) * t + n
        b = c1[2] + (c2[2] - c1[2]) * t + n
        if x in (0, 15) or y in (0, 15): r, g, b = r * .7, g * .7, b * .7
        if rivets and (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)): r, g, b = 255, 245, 200
        return (clamp(r), clamp(g), clamp(b), 255)
    return f

def gem(c, seed):
    def f(x, y):
        d = max(abs(x - 7.5), abs(y - 7.5))
        k = 1.25 - d / 8.0
        if (x + y) % 5 == 0: k += .12
        if x < 8 and y < 8: k += .18
        return (clamp(c[0] * k), clamp(c[1] * k), clamp(c[2] * k), 255)
    return f

def coins(seed):
    rnd = random.Random(seed)
    def f(x, y):
        v = rnd.random()
        if v > .85: return (255, 250, 170, 255)
        if v > .45: return (240, 190, 50, 255)
        return (170, 110, 20, 255)
    return f

def dark(seed):
    rnd = random.Random(seed)
    return lambda x, y: (clamp(40 + rnd.randint(-6, 6)), clamp(28 + rnd.randint(-5, 5)), clamp(18 + rnd.randint(-4, 4)), 255)

def teal_metal(seed):
    rnd = random.Random(seed)
    def f(x, y):
        n = rnd.randint(-10, 10)
        base = (52, 140, 128)
        if rnd.random() > .85: base = (120, 200, 170)
        c = (clamp(base[0] + n), clamp(base[1] + n), clamp(base[2] + n))
        if x in (0, 15) or y in (0, 15): c = tuple(int(v * .65) for v in c)
        if (x, y) in ((3, 3), (12, 3), (3, 12), (12, 12)): c = (210, 245, 230)
        return (*c, 255)
    return f

tex("mc_wood", wood((156, 104, 52), (86, 52, 24), 1))
tex("mc_wood_dark", wood((98, 62, 32), (52, 30, 14), 2))
tex("mc_band", metal((255, 214, 92), (186, 128, 28), 3))
tex("mc_gold", metal((255, 226, 110), (214, 156, 40), 4, False))
tex("mc_keyhole", lambda x, y: (12, 10, 10, 255) if 6 <= x <= 9 else (40, 30, 20, 255))
tex("mc_gem", gem((60, 255, 120), 5))
tex("mc_gem_red", gem((235, 50, 50), 6))
tex("mc_inside_gold", coins(7))
tex("ec_wood", wood((70, 50, 34), (34, 22, 12), 11))
tex("ec_band", teal_metal(12))
tex("ec_gem", gem((70, 230, 255), 13))
tex("ec_inside", dark(14))

# ---------------------------------------------------------------- model helpers
def cube(a, b, faces, rot=None):
    el = {"from": list(a), "to": list(b), "faces": {}}
    for face, t in faces.items():
        if t: el["faces"][face] = {"texture": "#" + t}
    if rot: el["rotation"] = rot
    return el

ALL = ["north", "south", "east", "west", "up", "down"]
def f_all(t, skip=(), **over):
    d = {f: t for f in ALL if f not in skip}
    d.update(over)
    return d

HINGE = [8, 10, 15]
def lid_rot(): return {"origin": HINGE, "axis": "x", "angle": 45}

def base_elements(top_tex):
    return [
        cube([1, 0, 1], [15, 10, 15], f_all("wood", skip=("up",))),
        cube([1, 9.7, 1], [15, 9.7, 15], {"up": top_tex}),
        cube([0.5, 0, 0.5], [15.5, 2, 15.5], f_all("dark")),
        cube([2, 2, 0.9], [4, 10, 15.1], f_all("band", skip=("up", "down"))),
        cube([12, 2, 0.9], [14, 10, 15.1], f_all("band", skip=("up", "down"))),
        cube([0.9, 2, 2], [15.1, 10, 4], f_all("band", skip=("up", "down"))),
        cube([0.9, 2, 12], [15.1, 10, 14], f_all("band", skip=("up", "down"))),
    ]

def lid_elements(rot=None):
    return [
        cube([1, 10, 1], [15, 13, 15], f_all("wood", down="dark"), rot),
        cube([2, 13, 2], [14, 14.5, 14], f_all("wood", down=None), rot),
        cube([2, 10, 0.9], [4, 13.2, 15.1], f_all("band", skip=("down",)), rot),
        cube([12, 10, 0.9], [14, 13.2, 15.1], f_all("band", skip=("down",)), rot),
        cube([0.9, 10, 2], [15.1, 13.2, 4], f_all("band", skip=("down",)), rot),
        cube([0.9, 10, 12], [15.1, 13.2, 14], f_all("band", skip=("down",)), rot),
    ]

def mystery_latch(rot=None):
    return [cube([6, 9.8, 0.3], [10, 12.5, 1.0], f_all("gold"), rot)]

def lock_body():
    return [
        cube([6, 3.5, -0.8], [10, 8.5, 1], f_all("gold")),
        cube([7.5, 4.8, -0.85], [8.5, 6.8, -0.8], {"north": "key"}),
        cube([7.2, 7.1, -0.9], [8.8, 8.1, -0.8], {"north": "gem"}),
    ]

def shackle(lift=0, rot=None):
    y = lift
    return [
        cube([6.8, 8.5 + y, -0.4], [7.8, 12.5 + y, 0.3], f_all("gold"), rot),
        cube([8.2, 8.5 + y, -0.4], [9.2, 12.5 + y, 0.3], f_all("gold"), rot),
        cube([6.8, 12.5 + y, -0.4], [9.2, 13.5 + y, 0.3], f_all("gold"), rot),
    ]

def shackle_open():
    return shackle(3, {"origin": [7.3, 8.5, -0.05], "axis": "y", "angle": 45})

M_TEX = {"wood": f"{NS}:block/mc_wood", "dark": f"{NS}:block/mc_wood_dark", "band": f"{NS}:block/mc_band",
         "gold": f"{NS}:block/mc_gold", "key": f"{NS}:block/mc_keyhole", "particle": f"{NS}:block/mc_wood"}
E_TEX = {"wood": f"{NS}:block/ec_wood", "dark": f"{NS}:block/ec_wood", "band": f"{NS}:block/ec_band",
         "gold": f"{NS}:block/ec_band", "key": f"{NS}:block/ec_band", "gem": f"{NS}:block/ec_gem", "particle": f"{NS}:block/ec_wood"}

def model(path, textures, elements):
    w(os.path.join(AS, "models", path + ".json"), {"textures": textures, "elements": elements})

def mt(**extra):
    t = dict(M_TEX); t.update(extra); return t

# ---------------------------------------------------------------- Mystery chest models
model("block/mystery_chest_locked", mt(gem=f"{NS}:block/mc_gem_red", top=f"{NS}:block/mc_wood"),
      base_elements("top") + lock_body() + lid_elements() + mystery_latch() + shackle())
model("block/mystery_chest_ready", mt(gem=f"{NS}:block/mc_gem", top=f"{NS}:block/mc_wood"),
      base_elements("top") + lock_body() + lid_elements() + mystery_latch() + shackle_open())
model("block/mystery_chest_anim", mt(gem=f"{NS}:block/mc_gem", top=f"{NS}:block/mc_inside_gold"),
      base_elements("top") + lock_body())
model("block/mystery_chest_open", mt(gem=f"{NS}:block/mc_gem", top=f"{NS}:block/mc_inside_gold"),
      base_elements("top") + lock_body() + lid_elements(lid_rot()) + mystery_latch(lid_rot()) + shackle_open())
# display parts (closed pose, animated by item_display transformations)
model("item/mystery_lid", mt(), lid_elements() + mystery_latch())
model("item/mystery_shackle", mt(), shackle())

# ---------------------------------------------------------------- Exploration chest models
def e_clasp_base():
    return [cube([7, 4.5, -0.3], [9, 8, 1], f_all("gem"))]

def e_latch(rot=None):
    return [cube([6.5, 9.8, 0.5], [9.5, 12.3, 1.0], f_all("band"), rot)]

def e_studs():
    return [cube([x, y, 0.9 - 0.4], [x + 1, y + 1, 1.0], f_all("band")) for x in (3.5, 11.5) for y in (3, 7)]

E_DARK = dict(E_TEX)
model("block/exploration_chest_closed", dict(E_TEX, top=f"{NS}:block/ec_inside"),
      base_elements("top") + e_clasp_base() + e_studs() + lid_elements() + e_latch())
model("block/exploration_chest_anim", dict(E_TEX, top=f"{NS}:block/ec_inside"),
      base_elements("top") + e_clasp_base() + e_studs())
model("block/exploration_chest_opened", dict(E_TEX, top=f"{NS}:block/ec_inside"),
      base_elements("top") + e_clasp_base() + e_studs() + lid_elements(lid_rot()) + e_latch(lid_rot()))
model("item/explore_lid", dict(E_TEX), lid_elements() + e_latch())

# ---------------------------------------------------------------- blockstates + item definitions
YROT = {"north": 0, "east": 90, "south": 180, "west": 270}
def blockstate(name, model_prefix, states):
    variants = {}
    for st in states:
        for face, y in YROT.items():
            v = {"model": f"{NS}:block/{model_prefix}_{st}"}
            if y: v["y"] = y
            variants[f"facing={face},state={st}"] = v
    w(os.path.join(AS, "blockstates", name + ".json"), {"variants": variants})

blockstate("mystery_chest", "mystery_chest", ["locked", "ready", "anim", "open"])
blockstate("exploration_chest", "exploration_chest", ["closed", "anim", "opened"])
for n, m in (("mystery_lid", "mystery_lid"), ("mystery_shackle", "mystery_shackle"), ("explore_lid", "explore_lid")):
    w(os.path.join(AS, "items", n + ".json"), {"model": {"type": "minecraft:model", "model": f"{NS}:item/{m}"}})

w(os.path.join(AS, "lang", "en_us.json"), {"block.skyodyssey.mystery_chest": "Mystery Chest", "block.skyodyssey.exploration_chest": "Treasure Chest"})
w(os.path.join(AS, "lang", "de_de.json"), {"block.skyodyssey.mystery_chest": "Mysterienkiste", "block.skyodyssey.exploration_chest": "Schatztruhe"})

# ---------------------------------------------------------------- world preset (void skyblock)
def flat(biome):
    return {"type": "minecraft:flat", "settings": {"biome": biome, "features": False, "lakes": False, "layers": [], "structure_overrides": []}}
preset = {"dimensions": {
    "minecraft:overworld": {"type": "minecraft:overworld", "generator": flat("minecraft:plains")},
    "minecraft:the_nether": {"type": "minecraft:the_nether", "generator": flat("minecraft:nether_wastes")},
    "minecraft:the_end": {"type": "minecraft:the_end", "generator": {"type": "minecraft:noise", "settings": "minecraft:end", "biome_source": {"type": "minecraft:the_end"}}},
}}
w(os.path.join(ROOT, "data", "minecraft", "worldgen", "world_preset", "normal.json"), preset)

# ---------------------------------------------------------------- HUD font
FONT5 = {
 "0": [".###.","#...#","#..##","#.#.#","##..#","#...#",".###."], "1": ["..#..",".##..","..#..","..#..","..#..","..#..",".###."],
 "2": [".###.","#...#","....#","...#.","..#..",".#...","#####"], "3": ["#####","...#.","..#..","...#.","....#","#...#",".###."],
 "4": ["...#.","..##.",".#.#.","#..#.","#####","...#.","...#."], "5": ["#####","#....","####.","....#","....#","#...#",".###."],
 "6": ["..##.",".#...","#....","####.","#...#","#...#",".###."], "7": ["#####","....#","...#.","..#..",".#...",".#...",".#..."],
 "8": [".###.","#...#","#...#",".###.","#...#","#...#",".###."], "9": [".###.","#...#","#...#",".####","....#","...#.",".##.."],
 "S": [".####","#....","#....",".###.","....#","....#","####."], "K": ["#...#","#..#.","#.#..","##...","#.#..","#..#.","#...#"],
 "Y": ["#...#","#...#",".#.#.","..#..","..#..","..#..","..#.."], "B": ["####.","#...#","#...#","####.","#...#","#...#","####."],
 "L": ["#....","#....","#....","#....","#....","#....","#####"], "O": [".###.","#...#","#...#","#...#","#...#","#...#",".###."],
 "C": [".###.","#...#","#....","#....","#....","#...#",".###."], "T": ["#####","..#..","..#..","..#..","..#..","..#..","..#.."],
 "I": [".###.","..#..","..#..","..#..","..#..","..#..",".###."], "M": ["#...#","##.##","#.#.#","#.#.#","#...#","#...#","#...#"],
 "E": ["#####","#....","#....","####.","#....","#....","#####"], "*": ["..#..",".###.","#####",".###.","..#.."],
 "|": ["#.#","#.#","#.#","#.#","#.#","...","..."],
}
def glyph_pixels(ch):
    rows = FONT5[ch]
    return [(x, y) for y, r in enumerate(rows) for x, c in enumerate(r) if c == "#"]

PW, PH = 111, 32
def lerp(a, b, t): return tuple(a[i] + (b[i] - a[i]) * t for i in range(len(a)))

def panel(running, shimmer=None):
    im = Image.new("RGBA", (PW, PH), (0, 0, 0, 0))
    px = im.load()
    border_a, border_b = ((255, 226, 128), (196, 134, 36)) if running else ((158, 180, 214), (88, 106, 140))
    bg_a, bg_b = ((26, 32, 62), (10, 13, 30)) if running else ((30, 36, 54), (14, 17, 28))
    r = 4
    def inside(x, y):
        cx = min(max(x, r), PW - 1 - r); cy = min(max(y, r), PH - 1 - r)
        return (x - cx) ** 2 + (y - cy) ** 2 <= r * r + 1
    for y in range(PH):
        for x in range(PW):
            if not inside(x, y): continue
            edge = not (inside(x - 1, y) and inside(x + 1, y) and inside(x, y - 1) and inside(x, y + 1)) or x in (0, PW - 1) or y in (0, PH - 1)
            t = y / (PH - 1)
            if edge:
                c = lerp(border_a, border_b, t); a = 255
            else:
                c = lerp(bg_a, bg_b, t); a = 238
                if y == 1: c = lerp(c, (255, 255, 255), .10)
                if y == 12 and 8 <= x <= PW - 9:
                    k = 1 - abs((x - PW / 2) / (PW / 2 - 8))
                    c = lerp(c, border_a, .55 * k)
            px[x, y] = (int(c[0]), int(c[1]), int(c[2]), a)
    # label
    label = "SKYBLOCK TIME"
    lc_a, lc_b = ((255, 244, 200), (255, 200, 90)) if running else ((222, 232, 248), (150, 170, 200))
    label_w = 5 + 4 + len(label) * 6 - 1
    x0 = (PW - label_w) // 2
    icon = "*" if running else "|"
    iw = 5 if running else 3
    for (gx, gy) in glyph_pixels(icon):
        px[x0 + gx + (0 if running else 1), 3 + gy + (1 if running else 0)] = (*(int(v) for v in lerp(lc_a, lc_b, .4)), 255)
    cx = x0 + 9
    for ch in label:
        if ch != " ":
            for (gx, gy) in glyph_pixels(ch):
                c = lerp(lc_a, lc_b, gy / 6)
                px[cx + gx + 1, 4 + gy + 1] = (0, 0, 0, 120)
                px[cx + gx, 4 + gy] = (int(c[0]), int(c[1]), int(c[2]), 255)
        cx += 6
    if shimmer is not None:
        cxp = -12 + shimmer * 16
        for y in range(PH):
            for x in range(PW):
                p = px[x, y]
                if p[3] == 0: continue
                d = abs((x + y * 0.7) - cxp)
                if d < 9:
                    k = 1 - d / 9
                    px[x, y] = (clamp(p[0] + 70 * k), clamp(p[1] + 62 * k), clamp(p[2] + 40 * k), p[3])
    return im

def blend(a, b, t):
    out = Image.new("RGBA", a.size)
    pa, pb, po = a.load(), b.load(), out.load()
    for y in range(a.size[1]):
        for x in range(a.size[0]):
            A, B = pa[x, y], pb[x, y]
            po[x, y] = tuple(int(A[i] + (B[i] - A[i]) * t) for i in range(4))
    return out

FDIR = os.path.join(AS, "textures", "font")
os.makedirs(FDIR, exist_ok=True)
providers = []
def add_panel(idx, im):
    name = f"panel_{idx:02d}.png"
    im.save(os.path.join(FDIR, name))
    providers.append({"type": "bitmap", "file": f"{NS}:font/{name}", "ascent": PH, "height": PH, "chars": [chr(0xE000 + idx)]})

run_base = panel(True)
pause_base = panel(False)
for f in range(12):
    add_panel(f, panel(True, shimmer=f if f < 8 else None))
add_panel(12, pause_base)
for i, t in enumerate((0.2, 0.4, 0.6, 0.8)):
    add_panel(13 + i, blend(pause_base, run_base, t))

DW, DH = 12, 19
def digit_cell(ch, top, bottom):
    cw = DW if ch != ":" else 6
    im = Image.new("RGBA", (cw, DH), (0, 0, 0, 0))
    px = im.load()
    pts = glyph_pixels(ch) if ch != ":" else [(0, 2), (0, 4)]
    for (gx, gy) in pts:
        for dx in range(2):
            for dy in range(2):
                X, Y = gx * 2 + dx, gy * 2 + dy
                if ch == ":": X += 1
                if X + 1 < cw and Y + 1 < DH:
                    px[X + 1, Y + 1] = (0, 0, 0, 150)
    for (gx, gy) in pts:
        for dx in range(2):
            for dy in range(2):
                X, Y = gx * 2 + dx, gy * 2 + dy
                if ch == ":": X += 1
                c = lerp(top, bottom, (gy * 2 + dy) / 13)
                px[X, Y] = (int(c[0]), int(c[1]), int(c[2]), 255)
    px[cw - 1, 0] = (255, 255, 255, 1)  # invisible marker -> constant glyph advance
    return im

def digit_set(prefix, base_char, top, bottom):
    atlas = Image.new("RGBA", (DW * 10, DH), (0, 0, 0, 0))
    for d in range(10):
        atlas.paste(digit_cell(str(d), top, bottom), (d * DW, 0))
    atlas.save(os.path.join(FDIR, f"digits_{prefix}.png"))
    providers.append({"type": "bitmap", "file": f"{NS}:font/digits_{prefix}.png", "ascent": DH, "height": DH,
                      "chars": ["".join(chr(base_char + d) for d in range(10))]})
    digit_cell(":", top, bottom).save(os.path.join(FDIR, f"colon_{prefix}.png"))
    providers.append({"type": "bitmap", "file": f"{NS}:font/colon_{prefix}.png", "ascent": DH, "height": DH, "chars": [chr(base_char + 10)]})

digit_set("run", 0xE020, (255, 244, 186), (255, 192, 70))
digit_set("pause", 0xE040, (226, 235, 250), (136, 156, 190))

panel_adv = PW + 1
def spaces(n_digits, n_colons):
    total = n_digits * 13 + n_colons * 7
    pad = (panel_adv - total) // 2
    return -(panel_adv - pad), panel_adv - pad - total
b8, f8 = spaces(6, 2)
b9, f9 = spaces(7, 2)
providers.append({"type": "space", "advances": {chr(0xE100): float(b8), chr(0xE101): float(f8), chr(0xE102): float(b9), chr(0xE103): float(f9)}})
w(os.path.join(AS, "font", "hud.json"), {"providers": providers})

# ---------------------------------------------------------------- icon
icon = Image.new("RGBA", (128, 128), (20, 28, 58, 255))
for y in range(128):
    for x in range(128):
        t = y / 127
        icon.putpixel((x, y), (int(24 + 30 * (1 - t)), int(40 + 70 * (1 - t)), int(90 + 110 * (1 - t)), 255))
chest = Image.open(os.path.join(AS, "textures", "block", "mc_wood.png")).resize((72, 56), Image.NEAREST)
band = Image.open(os.path.join(AS, "textures", "block", "mc_band.png")).resize((12, 56), Image.NEAREST)
icon.paste(chest, (28, 52))
icon.paste(band, (40, 52)); icon.paste(band, (76, 52))
gold = Image.open(os.path.join(AS, "textures", "block", "mc_gold.png")).resize((16, 20), Image.NEAREST)
icon.paste(gold, (56, 68))
icon.save(os.path.join(AS, "icon.png"))
print("assets generated; advances:", (b8, f8, b9, f9))
