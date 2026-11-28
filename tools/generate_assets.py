#!/usr/bin/env python3
"""Generates textures, models, blockstates, HUD font and world preset of Skyblock Odyssey (needs Pillow)."""
import json, os, random, math, shutil
from PIL import Image

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), "..", "src", "main", "resources")
AS = os.path.join(ROOT, "assets", "skyodyssey")
NS = "skyodyssey"
for d in ("textures", "models", "blockstates", "items", "font"):
    shutil.rmtree(os.path.join(AS, d), ignore_errors=True)

def w(path, obj):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w", encoding="utf-8") as f:
        json.dump(obj, f, indent=2)

def clamp(v): return max(0, min(255, int(v)))

def tex(name, fn):
    im = Image.new("RGBA", (16, 16))
    px = im.load()
    for y in range(16):
        for x in range(16):
            px[x, y] = fn(x, y)
    p = os.path.join(AS, "textures", "block", name + ".png")
    os.makedirs(os.path.dirname(p), exist_ok=True)
    im.save(p)

# ------------------------------------------------------------ textures
def side(base, dark, border, strap, seed):
    """Chest side: rows 0-4 lid, rows 5-14 body; border lines + vertical iron straps painted in."""
    rnd = random.Random(seed)
    jitter = [[rnd.randint(-7, 7) for _ in range(16)] for _ in range(16)]
    def f(x, y):
        if x in (0, 15) or y == 15: return (*dark, 255)
        edge = x in (1, 14) or y in (0, 4, 5, 14)
        if edge: return (*border, 255)
        k = jitter[y][x]
        if (x in (3, 4, 11, 12)) and y not in (0, 4, 5, 14):
            s = 1.1 if x in (3, 11) else 0.85
            return (clamp(strap[0] * s + k * .5), clamp(strap[1] * s + k * .5), clamp(strap[2] * s + k * .5), 255)
        seam = (y == 9) or (x == 7 + (y // 4) * 2 and y > 5)
        c = [v * (0.82 if seam else 1) for v in base]
        return (clamp(c[0] + k), clamp(c[1] + k * .8), clamp(c[2] + k * .6), 255)
    return f

def topface(base, border, seed):
    rnd = random.Random(seed)
    def f(x, y):
        if x in (0, 15) or y in (0, 15): return (*border, 255)
        if x in (1, 14) or y in (1, 14): return (*border, 255)
        k = rnd.randint(-6, 6)
        seam = x in (5, 10)
        c = [v * (0.82 if seam else 1) for v in base]
        return (clamp(c[0] + k), clamp(c[1] + k * .8), clamp(c[2] + k * .6), 255)
    return f

def iron(seed):
    rnd = random.Random(seed)
    def f(x, y):
        t = y / 15
        n = rnd.randint(-5, 5)
        v = 205 - 80 * t + n
        if x in (0, 15) or y in (0, 15): v *= .72
        return (clamp(v), clamp(v + 3), clamp(v + 10), 255)
    return f

def lockface(led):
    base = iron(21)
    def f(x, y):
        if (x, y) in ((11, 3), (12, 3), (11, 4), (12, 4)): return (*led, 255)
        if 6 <= x <= 9 and 6 <= y <= 8: return (14, 12, 12, 255)
        if 7 <= x <= 8 and 9 <= y <= 12: return (14, 12, 12, 255)
        return base(x, y)
    return f

def gem(c):
    def f(x, y):
        d = max(abs(x - 7.5), abs(y - 7.5))
        k = 1.25 - d / 8.0 + (.15 if x < 8 and y < 8 else 0) + (.1 if (x + y) % 5 == 0 else 0)
        return (clamp(c[0] * k), clamp(c[1] * k), clamp(c[2] * k), 255)
    return f

def coins(seed):
    rnd = random.Random(seed)
    def f(x, y):
        v = rnd.random()
        return (255, 250, 170, 255) if v > .85 else (240, 190, 50, 255) if v > .45 else (170, 110, 20, 255)
    return f

def dark(seed):
    rnd = random.Random(seed)
    return lambda x, y: (clamp(36 + rnd.randint(-5, 5)), clamp(26 + rnd.randint(-4, 4)), clamp(18 + rnd.randint(-3, 3)), 255)

tex("mc_side", side((158, 106, 54), (60, 36, 18), (96, 58, 28), (150, 152, 162), 1))
tex("mc_top", topface((166, 112, 58), (96, 58, 28), 2))
tex("mc_dark", dark(3))
tex("mc_iron", iron(4))
tex("mc_lock_red", lockface((235, 55, 55)))
tex("mc_lock_green", lockface((70, 240, 110)))
tex("mc_inside_gold", coins(7))
tex("ec_side", side((74, 54, 38), (28, 18, 10), (40, 27, 16), (56, 150, 136), 11))
tex("ec_top", topface((80, 58, 40), (40, 27, 16), 12))
tex("ec_dark", dark(13))
tex("ec_metal", side((56, 150, 136), (20, 60, 55), (30, 90, 82), (120, 210, 190), 14))
tex("ec_gem", gem((70, 230, 255)))

# ------------------------------------------------------------ model helpers
def cube(a, b, faces, rot=None):
    el = {"from": list(a), "to": list(b), "faces": {}}
    for face, spec in faces.items():
        if not spec: continue
        if isinstance(spec, str): spec = {"texture": "#" + spec}
        else: spec = {"texture": "#" + spec[0], **({"uv": spec[1]} if len(spec) > 1 else {})}
        el["faces"][face] = spec
    if rot: el["rotation"] = rot
    return el

SIDES = ["north", "south", "east", "west"]
HINGE = [8, 10, 15]
def lid_rot(): return {"origin": HINGE, "axis": "x", "angle": 45}

def base_elements():
    f = {s: ("side", [1, 5, 15, 15]) for s in SIDES}
    f["down"] = "dark"
    return [cube([1, 0, 1], [15, 10, 15], f), cube([1, 9.7, 1], [15, 9.7, 15], {"up": "top_in"})]

def lid_elements(rot=None):
    f = {s: ("side", [1, 0, 15, 5]) for s in SIDES}
    f["up"] = ("top", [1, 1, 15, 15]); f["down"] = "dark"
    return [cube([1, 10, 1], [15, 15, 15], f, rot)]

def hasp(rot=None):
    return [cube([6.75, 8.8, 0.55], [9.25, 12.2, 1.0], {s: "iron" for s in SIDES + ["up", "down"]}, rot)]

def padlock():
    f = {s: "iron" for s in ["south", "east", "west", "up", "down"]}
    f["north"] = ("lockface", [0, 0, 16, 16])
    return [cube([6.5, 5.6, -0.4], [9.5, 8.6, 1.0], f)]

def shackle(lift=0, rot=None):
    y = lift
    ff = {s: "iron" for s in SIDES + ["up", "down"]}
    return [cube([7.0, 8.6 + y, 0.0], [7.6, 10.9 + y, 0.5], ff, rot),
            cube([8.4, 8.6 + y, 0.0], [9.0, 10.9 + y, 0.5], ff, rot),
            cube([7.0, 10.9 + y, 0.0], [9.0, 11.5 + y, 0.5], ff, rot)]

def shackle_open():
    return shackle(2, {"origin": [7.3, 8.6, 0.25], "axis": "y", "angle": 45})

def model(path, textures, elements):
    w(os.path.join(AS, "models", path + ".json"), {"textures": textures, "elements": elements})

def mtex(lock):
    return {"side": f"{NS}:block/mc_side", "top": f"{NS}:block/mc_top", "dark": f"{NS}:block/mc_dark", "iron": f"{NS}:block/mc_iron",
            "lockface": f"{NS}:block/{lock}", "top_in": f"{NS}:block/mc_top", "particle": f"{NS}:block/mc_side"}

def mt(lock, top_in): 
    t = mtex(lock); t["top_in"] = f"{NS}:block/{top_in}"; return t

# Mystery chest
model("block/mystery_chest_locked", mt("mc_lock_red", "mc_top"), base_elements() + padlock() + lid_elements() + hasp() + shackle())
model("block/mystery_chest_ready", mt("mc_lock_green", "mc_top"), base_elements() + padlock() + lid_elements() + hasp() + shackle_open())
model("block/mystery_chest_anim", mt("mc_lock_green", "mc_inside_gold"), base_elements() + padlock())
model("block/mystery_chest_open", mt("mc_lock_green", "mc_inside_gold"), base_elements() + padlock() + lid_elements(lid_rot()) + hasp(lid_rot()) + shackle_open())
model("item/mystery_lid", mt("mc_lock_red", "mc_top"), lid_elements() + hasp())
model("item/mystery_shackle", mt("mc_lock_red", "mc_top"), shackle())

# Exploration chest (same proportions, teal/dark style, gem clasp instead of padlock)
def etex(top_in):
    return {"side": f"{NS}:block/ec_side", "top": f"{NS}:block/ec_top", "dark": f"{NS}:block/ec_dark", "iron": f"{NS}:block/ec_metal",
            "lockface": f"{NS}:block/ec_gem", "top_in": f"{NS}:block/{top_in}", "particle": f"{NS}:block/ec_side"}
def eclasp():
    return [cube([7, 6.2, 0.3], [9, 8.8, 1.0], {s: "lockface" for s in SIDES + ["up", "down"]})]
def eplate(rot=None):
    return [cube([6.5, 9.2, 0.6], [9.5, 12.2, 1.0], {s: "iron" for s in SIDES + ["up", "down"]}, rot)]
model("block/exploration_chest_closed", etex("ec_top"), base_elements() + eclasp() + lid_elements() + eplate())
model("block/exploration_chest_anim", etex("ec_dark"), base_elements() + eclasp())
model("block/exploration_chest_opened", etex("ec_dark"), base_elements() + eclasp() + lid_elements(lid_rot()) + eplate(lid_rot()))
model("item/explore_lid", etex("ec_top"), lid_elements() + eplate())

YROT = {"north": 0, "east": 90, "south": 180, "west": 270}
def blockstate(name, prefix, states):
    variants = {}
    for st in states:
        for face, y in YROT.items():
            v = {"model": f"{NS}:block/{prefix}_{st}"}
            if y: v["y"] = y
            variants[f"facing={face},state={st}"] = v
    w(os.path.join(AS, "blockstates", name + ".json"), {"variants": variants})
blockstate("mystery_chest", "mystery_chest", ["locked", "ready", "anim", "open"])
blockstate("exploration_chest", "exploration_chest", ["closed", "anim", "opened"])
for n in ("mystery_lid", "mystery_shackle", "explore_lid"):
    w(os.path.join(AS, "items", n + ".json"), {"model": {"type": "minecraft:model", "model": f"{NS}:item/{n}"}})
w(os.path.join(AS, "lang", "en_us.json"), {"block.skyodyssey.mystery_chest": "Mystery Chest", "block.skyodyssey.exploration_chest": "Treasure Chest"})
w(os.path.join(AS, "lang", "de_de.json"), {"block.skyodyssey.mystery_chest": "Mysterienkiste", "block.skyodyssey.exploration_chest": "Schatztruhe"})

# ------------------------------------------------------------ world preset: void overworld, nether and end
def flat(biome):
    return {"type": "minecraft:flat", "settings": {"biome": biome, "features": False, "lakes": False, "layers": [], "structure_overrides": []}}
preset = {"dimensions": {
    "minecraft:overworld": {"type": "minecraft:overworld", "generator": flat("minecraft:plains")},
    "minecraft:the_nether": {"type": "minecraft:the_nether", "generator": flat("minecraft:nether_wastes")},
    "minecraft:the_end": {"type": "minecraft:the_end", "generator": flat("minecraft:the_end")},
}}
w(os.path.join(ROOT, "data", "minecraft", "worldgen", "world_preset", "normal.json"), preset)

# ------------------------------------------------------------ compact HUD font
FONT5 = {
 "0": [".###.","#...#","#..##","#.#.#","##..#","#...#",".###."], "1": ["..#..",".##..","..#..","..#..","..#..","..#..",".###."],
 "2": [".###.","#...#","....#","...#.","..#..",".#...","#####"], "3": ["#####","...#.","..#..","...#.","....#","#...#",".###."],
 "4": ["...#.","..##.",".#.#.","#..#.","#####","...#.","...#."], "5": ["#####","#....","####.","....#","....#","#...#",".###."],
 "6": ["..##.",".#...","#....","####.","#...#","#...#",".###."], "7": ["#####","....#","...#.","..#..",".#...",".#...",".#..."],
 "8": [".###.","#...#","#...#",".###.","#...#","#...#",".###."], "9": [".###.","#...#","#...#",".####","....#","...#.",".##.."],
}
def glyph(ch): return [(x, y) for y, r in enumerate(FONT5[ch]) for x, c in enumerate(r) if c == "#"]
def lerp(a, b, t): return tuple(a[i] + (b[i] - a[i]) * t for i in range(len(a)))

PW, PH = 60, 13
def panel(running, pulse=0.0):
    im = Image.new("RGBA", (PW, PH), (0, 0, 0, 0)); px = im.load()
    border = (214, 172, 78) if running else (112, 128, 152)
    k = 0.85 + 0.15 * pulse
    border = tuple(int(c * k) for c in border)
    r = 2
    def inside(x, y):
        cx = min(max(x, r), PW - 1 - r); cy = min(max(y, r), PH - 1 - r)
        return (x - cx) ** 2 + (y - cy) ** 2 <= r * r
    for y in range(PH):
        for x in range(PW):
            if not inside(x, y): continue
            edge = not (inside(x - 1, y) and inside(x + 1, y) and inside(x, y - 1) and inside(x, y + 1)) or x in (0, PW - 1) or y in (0, PH - 1)
            if edge: px[x, y] = (*border, 205)
            else:
                c = lerp((16, 20, 38), (8, 10, 22), y / (PH - 1)); px[x, y] = (int(c[0]), int(c[1]), int(c[2]), 185)
    dot = (110, 230, 130) if running else (235, 170, 70)
    for (x, y) in ((2, 5), (3, 5), (2, 6), (3, 6)): px[x, y] = (*dot, 255)
    return im

def blend(a, b, t):
    out = Image.new("RGBA", a.size); pa, pb, po = a.load(), b.load(), out.load()
    for y in range(a.size[1]):
        for x in range(a.size[0]):
            po[x, y] = tuple(int(pa[x, y][i] + (pb[x, y][i] - pa[x, y][i]) * t) for i in range(4))
    return out

FDIR = os.path.join(AS, "textures", "font"); os.makedirs(FDIR, exist_ok=True)
providers = []
def add_panel(idx, im):
    name = f"panel_{idx:02d}.png"; im.save(os.path.join(FDIR, name))
    providers.append({"type": "bitmap", "file": f"{NS}:font/{name}", "ascent": PH, "height": PH, "chars": [chr(0xE000 + idx)]})
run0, pause0 = panel(True, 0), panel(False)
for f in range(12): add_panel(f, panel(True, math.sin(f / 12 * 2 * math.pi) * .5 + .5))
add_panel(12, pause0)
for i, t in enumerate((0.2, 0.4, 0.6, 0.8)): add_panel(13 + i, blend(pause0, run0, t))

DW, DH = 6, 10
def cell(ch, top, bottom):
    cw = DW if ch != ":" else 3
    im = Image.new("RGBA", (cw, DH), (0, 0, 0, 0)); px = im.load()
    pts = glyph(ch) if ch != ":" else [(1, 2), (1, 4)]
    for (x, y) in pts:
        if x + 1 < cw and y + 1 < DH: px[x + 1, y + 1] = (0, 0, 0, 130)
    for (x, y) in pts:
        c = lerp(top, bottom, y / 6); px[x, y] = (int(c[0]), int(c[1]), int(c[2]), 255)
    px[cw - 1, 0] = (255, 255, 255, 1)  # invisible marker -> constant advance
    return im

def digit_set(prefix, base, top, bottom):
    atlas = Image.new("RGBA", (DW * 10, DH), (0, 0, 0, 0))
    for d in range(10): atlas.paste(cell(str(d), top, bottom), (d * DW, 0))
    atlas.save(os.path.join(FDIR, f"digits_{prefix}.png"))
    providers.append({"type": "bitmap", "file": f"{NS}:font/digits_{prefix}.png", "ascent": DH, "height": DH, "chars": ["".join(chr(base + d) for d in range(10))]})
    cell(":", top, bottom).save(os.path.join(FDIR, f"colon_{prefix}.png"))
    providers.append({"type": "bitmap", "file": f"{NS}:font/colon_{prefix}.png", "ascent": DH, "height": DH, "chars": [chr(base + 10)]})
digit_set("run", 0xE020, (255, 247, 222), (240, 212, 150))
digit_set("pause", 0xE040, (206, 216, 232), (150, 162, 186))

adv = PW + 1  # panel advance
def spaces(nd, nc):
    total = nd * 7 + nc * 4; pad = (adv - total) // 2
    return -(adv - pad), adv - pad - total
b8, f8 = spaces(6, 2); b9, f9 = spaces(7, 2)
providers.append({"type": "space", "advances": {chr(0xE100): float(b8), chr(0xE101): float(f8), chr(0xE102): float(b9), chr(0xE103): float(f9)}})
w(os.path.join(AS, "font", "hud.json"), {"providers": providers})

# ------------------------------------------------------------ icon
icon = Image.new("RGBA", (128, 128))
for y in range(128):
    for x in range(128):
        t = y / 127; icon.putpixel((x, y), (int(24 + 30 * (1 - t)), int(40 + 70 * (1 - t)), int(90 + 110 * (1 - t)), 255))
side_im = Image.open(os.path.join(AS, "textures", "block", "mc_side.png")).resize((96, 96), Image.NEAREST)
icon.alpha_composite(side_im.crop((8, 0, 88, 80)), (24, 36))
icon.save(os.path.join(AS, "icon.png"))
print("ok", (b8, f8, b9, f9))
