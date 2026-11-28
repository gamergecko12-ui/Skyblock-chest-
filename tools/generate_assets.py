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
def lerp(a, b, t): return tuple(a[i] + (b[i] - a[i]) * t for i in range(len(a)))
def mul(c, k): return tuple(clamp(v * k) for v in c)

def tex(name, fn, size=32):
    im = Image.new("RGBA", (size, size)); px = im.load()
    for y in range(size):
        for x in range(size):
            px[x, y] = fn(x, y)
    p = os.path.join(AS, "textures", "block", name + ".png")
    os.makedirs(os.path.dirname(p), exist_ok=True); im.save(p)

# ------------------------------------------------------------ 32px textures (tileable, UVs are in 16-unit space)
def wood(base, seed, mossy=False):
    rnd = random.Random(seed)
    streak = [[rnd.uniform(-1, 1) for _ in range(8)] for _ in range(4)]
    offs = [rnd.randint(0, 31) for _ in range(4)]
    knots = [(rnd.randint(2, 29), rnd.randint(0, 3) * 8 + 4) for _ in range(2)]
    def f(x, y):
        board, row = y // 8, y % 8
        if row == 7: return (*mul(base, .45), 255)
        if row == 0: return (*mul(base, 1.12), 255)
        xx = (x + offs[board]) % 32
        if xx in (0, 1) and row not in (0, 7): return (*mul(base, .6), 255)   # butt joint
        k = 1 + streak[board][row] * .09 + math.sin((x + board * 7) * .45 + row) * .035
        for (kx, ky) in knots:
            if (x - kx) ** 2 + ((y - ky) * 1.6) ** 2 < 5: k *= .62
        if xx in (6, 25) and row in (3, 4): return (150, 150, 158, 255)      # nail heads
        c = mul(base, k)
        if mossy and rnd.random() < .035: c = (60, 96, 58)
        return (*c, 255)
    return f

def steel(c1, c2, seed, rivets=True):
    rnd = random.Random(seed)
    def f(x, y):
        t = y / 31
        v = lerp(c1, c2, t)
        n = rnd.randint(-5, 5) + math.sin(x * 2.2) * 2
        c = [clamp(v[i] + n) for i in range(3)]
        if x in (0, 31) or y in (0, 31): c = [clamp(q * .7) for q in c]
        if rivets:
            for (rx, ry) in ((8, 8), (24, 8), (8, 24), (24, 24)):
                d = (x - rx) ** 2 + (y - ry) ** 2
                if d <= 5: c = [min(255, int(q * 1.35 + 20)) if (x - rx) + (y - ry) < 0 else int(q * .62) for q in c]
        return (c[0], c[1], c[2], 255)
    return f

def iron(seed):
    rnd = random.Random(seed)
    def f(x, y):
        hi = max(0, 1 - ((x - 6) ** 2 + (y - 5) ** 2) ** .5 / 26)
        v = 150 + 95 * hi - 30 * (y / 31) + rnd.randint(-4, 4)
        if x in (0, 31) or y in (0, 31): v *= .65
        return (clamp(v), clamp(v + 4), clamp(v + 14), 255)
    return f

def lockface(led):
    base = iron(21)
    def f(x, y):
        if 22 <= x <= 25 and 5 <= y <= 8:
            return (*led, 255) if (x, y) not in ((22, 5),) else (255, 255, 255, 255)
        cx, cy = 16, 17
        if (x - cx) ** 2 + (y - 15) ** 2 <= 14: return (12, 10, 10, 255)
        if abs(x - cx) <= 1 and 15 <= y <= 24: return (12, 10, 10, 255)
        if (x - cx) ** 2 + (y - 15) ** 2 <= 22: return (70, 72, 80, 255)
        return base(x, y)
    return f

def gem(c):
    def f(x, y):
        d = max(abs(x - 15.5), abs(y - 15.5)); k = 1.25 - d / 16 + (.18 if x < 16 and y < 16 else 0) + (.1 if (x + y) % 9 == 0 else 0)
        return (clamp(c[0] * k), clamp(c[1] * k), clamp(c[2] * k), 255)
    return f

def coins(seed):
    rnd = random.Random(seed)
    def f(x, y):
        v = rnd.random()
        return (255, 250, 170, 255) if v > .88 else (244, 196, 56, 255) if v > .5 else (176, 114, 22, 255)
    return f

tex("mc_wood", wood((168, 112, 56), 1))
tex("mc_wood_dark", wood((92, 56, 28), 2))
tex("mc_steel", steel((120, 124, 136), (84, 88, 100), 3))
tex("mc_iron", iron(4))
tex("mc_brass", steel((236, 192, 84), (168, 116, 32), 5))
tex("mc_lock_red", lockface((240, 60, 60)))
tex("mc_lock_green", lockface((80, 240, 120)))
tex("mc_inside_gold", coins(7))
tex("ec_wood", wood((76, 54, 38), 11, mossy=True))
tex("ec_wood_dark", wood((40, 28, 18), 12))
tex("ec_metal", steel((70, 170, 150), (38, 110, 98), 13))
tex("ec_gem", gem((70, 230, 255)))

# ------------------------------------------------------------ model helpers
ALLF = ["north", "south", "east", "west", "up", "down"]
SIDES = ["north", "south", "east", "west"]
def box(a, b, tex_name, skip=(), rot=None, over=None):
    faces = {}
    for f in ALLF:
        if f in skip: continue
        faces[f] = {"texture": "#" + tex_name}
    for f, spec in (over or {}).items():
        faces[f] = spec if isinstance(spec, dict) else {"texture": "#" + spec}
    el = {"from": list(a), "to": list(b), "faces": faces}
    if rot: el["rotation"] = rot
    return el

HINGE = [8, 10, 15]
def lid_rot(): return {"origin": HINGE, "axis": "x", "angle": 45}

def base_elements(corner="steel", trim="brass", pile=False):
    els = [box([1, 0, 1], [15, 10, 15], "wood", skip=("up", "down")),
           box([1, 0, 1], [15, 0.01, 15], "dark", skip=("up", "north", "south", "east", "west")),
           {"from": [1, 9.7, 1], "to": [15, 9.7, 15], "faces": {"up": {"texture": "#top_in"}}},
           box([0.5, 0, 0.5], [15.5, 1.6, 15.5], "dark"),
           box([0.3, 1.6, 0.3], [15.7, 2.2, 15.7], trim, skip=("down",)),
           box([0.8, 8.9, 0.8], [15.2, 10, 15.2], trim, skip=("up", "down"))]
    for x in (0.6, 13.4):
        for z in (0.6, 13.4):
            els.append(box([x, 2.2, z], [x + 2, 8.9, z + 2], corner, skip=("up", "down")))
    for x in (4, 10):
        els.append(box([x, 2.2, 0.7], [x + 2, 8.9, 15.3], corner, skip=("up", "down")))
        for y in (3.4, 6.6):
            els.append(box([x + 0.5, y, 0.5], [x + 1.5, y + 1, 0.7], trim, skip=("south", "down")))
    if pile:
        els.append(box([2, 9.7, 2], [14, 10.4, 14], "top_in", skip=("down",)))
        els.append(box([3.5, 10.4, 3.5], [12.5, 10.9, 12.5], "top_in", skip=("down",)))
    return els

DOME = [([1, 10, 1], [15, 11.8, 15]), ([1.5, 11.8, 1.3], [14.5, 12.8, 14.7]),
        ([2.4, 12.8, 1.8], [13.6, 13.6, 14.2]), ([3.6, 13.6, 2.6], [12.4, 14.2, 13.4])]

def lid_elements(rot=None, corner="steel", trim="brass"):
    els = []
    for i, (a_, b_) in enumerate(DOME):
        els.append(box(a_, b_, "wood", skip=("down",), rot=rot, over={"down": "dark"} if i == 0 else None))
    els.append(box([0.8, 10, 0.8], [15.2, 10.9, 15.2], trim, skip=("up", "down"), rot=rot))
    for x in (4, 10):
        for (a_, b_) in DOME:
            els.append(box([x, a_[1], a_[2] - 0.3], [x + 2, b_[1] + 0.05, b_[2] + 0.3], corner, skip=("down",), rot=rot))
        els.append(box([x + 0.5, 11.0, 0.5], [x + 1.5, 11.8, 0.7], trim, skip=("south", "down"), rot=rot))
    return els

def hasp(rot=None):
    return [box([6.3, 8.8, 0.55], [9.7, 12.2, 1.0], "steel", rot=rot),
            box([7.0, 10.2, 0.45], [9.0, 11.4, 0.55], "brass", rot=rot)]

def padlock():
    front = {"north": {"texture": "#lockface", "uv": [0, 0, 16, 16]}}
    return [box([6.3, 5.4, -0.6], [9.7, 8.6, 1.0], "iron", over=front),
            box([6.7, 8.6, -0.4], [9.3, 8.9, 0.8], "iron"),
            box([6.7, 5.1, -0.4], [9.3, 5.4, 0.8], "iron")]

def shackle(lift=0, rot=None):
    y = lift
    return [box([7.0, 8.9 + y, 0.0], [7.55, 11.0 + y, 0.55], "iron", rot=rot),
            box([8.45, 8.9 + y, 0.0], [9.0, 11.0 + y, 0.55], "iron", rot=rot),
            box([7.0, 11.0 + y, 0.0], [9.0, 11.55 + y, 0.55], "iron", rot=rot),
            box([7.2, 11.55 + y, 0.1], [8.8, 11.75 + y, 0.45], "iron", rot=rot)]

def shackle_open():
    return shackle(2, {"origin": [7.275, 8.9, 0.275], "axis": "y", "angle": 45})

def model(path, textures, elements):
    w(os.path.join(AS, "models", path + ".json"), {"textures": textures, "elements": elements})

def mtex(lock, top_in):
    return {"wood": f"{NS}:block/mc_wood", "dark": f"{NS}:block/mc_wood_dark", "steel": f"{NS}:block/mc_steel", "iron": f"{NS}:block/mc_iron", "brass": f"{NS}:block/mc_brass",
            "lockface": f"{NS}:block/{lock}", "top_in": f"{NS}:block/{top_in}", "particle": f"{NS}:block/mc_wood"}

# Mystery chest
model("block/mystery_chest_locked", mtex("mc_lock_red", "mc_wood_dark"), base_elements() + padlock() + lid_elements() + hasp() + shackle())
model("block/mystery_chest_ready", mtex("mc_lock_green", "mc_wood_dark"), base_elements() + padlock() + lid_elements() + hasp() + shackle_open())
model("block/mystery_chest_anim", mtex("mc_lock_green", "mc_inside_gold"), base_elements(pile=True) + padlock())
model("block/mystery_chest_open", mtex("mc_lock_green", "mc_inside_gold"), base_elements(pile=True) + padlock() + lid_elements(lid_rot()) + hasp(lid_rot()) + shackle_open())
model("item/mystery_lid", mtex("mc_lock_red", "mc_wood_dark"), lid_elements() + hasp())
model("item/mystery_shackle", mtex("mc_lock_red", "mc_wood_dark"), shackle())

# Exploration chest: dark mossy wood, oxidised copper fittings, gem clasp
def etex(top_in):
    return {"wood": f"{NS}:block/ec_wood", "dark": f"{NS}:block/ec_wood_dark", "steel": f"{NS}:block/ec_metal", "iron": f"{NS}:block/ec_metal", "brass": f"{NS}:block/ec_metal",
            "lockface": f"{NS}:block/ec_gem", "gem": f"{NS}:block/ec_gem", "top_in": f"{NS}:block/{top_in}", "particle": f"{NS}:block/ec_wood"}
def eclasp():
    return [box([6.8, 5.8, -0.2], [9.2, 8.8, 1.0], "gem"), box([6.4, 5.4, 0.3], [9.6, 9.2, 0.6], "steel", skip=("north",))]
def eplate(rot=None):
    return [box([6.3, 8.8, 0.55], [9.7, 12.2, 1.0], "steel", rot=rot), box([7.2, 10.2, 0.45], [8.8, 11.4, 0.6], "gem", rot=rot)]
model("block/exploration_chest_closed", etex("ec_wood_dark"), base_elements() + eclasp() + lid_elements() + eplate())
model("block/exploration_chest_anim", etex("ec_wood_dark"), base_elements() + eclasp())
model("block/exploration_chest_opened", etex("ec_wood_dark"), base_elements() + eclasp() + lid_elements(lid_rot()) + eplate(lid_rot()))
model("item/explore_lid", etex("ec_wood_dark"), lid_elements() + eplate())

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

# translucent white square marking the slot that is being revealed in the chest menu
hl = Image.new("RGBA", (16, 16), (255, 255, 255, 120))
os.makedirs(os.path.join(AS, "textures", "item"), exist_ok=True)
hl.save(os.path.join(AS, "textures", "item", "slot_highlight.png"))
w(os.path.join(AS, "models", "item", "slot_highlight.json"), {"parent": "minecraft:item/generated", "textures": {"layer0": f"{NS}:item/slot_highlight"}})
w(os.path.join(AS, "items", "slot_highlight.json"), {"model": {"type": "minecraft:model", "model": f"{NS}:item/slot_highlight"}})

# ------------------------------------------------------------ world preset: void overworld, nether and end
def flat(biome):
    return {"type": "minecraft:flat", "settings": {"biome": biome, "features": False, "lakes": False, "layers": [], "structure_overrides": []}}
w(os.path.join(ROOT, "data", "minecraft", "worldgen", "world_preset", "normal.json"), {"dimensions": {
    "minecraft:overworld": {"type": "minecraft:overworld", "generator": flat("minecraft:plains")},
    "minecraft:the_nether": {"type": "minecraft:the_nether", "generator": flat("minecraft:nether_wastes")},
    "minecraft:the_end": {"type": "minecraft:the_end", "generator": flat("minecraft:the_end")}}})

# ------------------------------------------------------------ compact HUD font (sits on the XP bar)
FONT5 = {
 "0": [".###.","#...#","#..##","#.#.#","##..#","#...#",".###."], "1": ["..#..",".##..","..#..","..#..","..#..","..#..",".###."],
 "2": [".###.","#...#","....#","...#.","..#..",".#...","#####"], "3": ["#####","...#.","..#..","...#.","....#","#...#",".###."],
 "4": ["...#.","..##.",".#.#.","#..#.","#####","...#.","...#."], "5": ["#####","#....","####.","....#","....#","#...#",".###."],
 "6": ["..##.",".#...","#....","####.","#...#","#...#",".###."], "7": ["#####","....#","...#.","..#..",".#...",".#...",".#..."],
 "8": [".###.","#...#","#...#",".###.","#...#","#...#",".###."], "9": [".###.","#...#","#...#",".####","....#","...#.",".##.."],
}
def glyph(ch): return [(x, y) for y, r in enumerate(FONT5[ch]) for x, c in enumerate(r) if c == "#"]

# The action bar baseline is ~65 GUI px above the bottom; the XP bar spans 29..24 px above the bottom.
# ascent is negative so the glyphs hang below the baseline (panel top = 33 px above the bottom).
PW, PH = 60, 9
P_ASCENT = -30
D_ASCENT = P_ASCENT - 1
def panel(running, pulse=0.0):
    im = Image.new("RGBA", (PW, PH), (0, 0, 0, 0)); px = im.load()
    border = (214, 172, 78) if running else (112, 128, 152)
    border = tuple(int(c * (0.85 + 0.15 * pulse)) for c in border)
    r = 2
    def inside(x, y):
        cx = min(max(x, r), PW - 1 - r); cy = min(max(y, r), PH - 1 - r)
        return (x - cx) ** 2 + (y - cy) ** 2 <= r * r
    for y in range(PH):
        for x in range(PW):
            if not inside(x, y): continue
            edge = not (inside(x - 1, y) and inside(x + 1, y) and inside(x, y - 1) and inside(x, y + 1)) or x in (0, PW - 1) or y in (0, PH - 1)
            px[x, y] = (*border, 190) if edge else (12, 15, 30, 130)
    dot = (110, 230, 130) if running else (235, 170, 70)
    for (x, y) in ((2, 3), (3, 3), (2, 4), (3, 4)): px[x, y] = (*dot, 255)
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
    providers.append({"type": "bitmap", "file": f"{NS}:font/{name}", "ascent": P_ASCENT, "height": PH, "chars": [chr(0xE000 + idx)]})
run0, pause0 = panel(True, 0), panel(False)
for f in range(12): add_panel(f, panel(True, math.sin(f / 12 * 2 * math.pi) * .5 + .5))
add_panel(12, pause0)
for i, t in enumerate((0.2, 0.4, 0.6, 0.8)): add_panel(13 + i, blend(pause0, run0, t))

DW, DH = 6, 8
def cell(ch, top, bottom):
    cw = DW if ch != ":" else 3
    im = Image.new("RGBA", (cw, DH), (0, 0, 0, 0)); px = im.load()
    pts = glyph(ch) if ch != ":" else [(1, 2), (1, 4)]
    for (x, y) in pts:
        if x + 1 < cw and y + 1 < DH: px[x + 1, y + 1] = (0, 0, 0, 130)
    for (x, y) in pts:
        c = lerp(top, bottom, y / 6); px[x, y] = (int(c[0]), int(c[1]), int(c[2]), 255)
    px[cw - 1, 0] = (255, 255, 255, 1)
    return im

def digit_set(prefix, base, top, bottom):
    atlas = Image.new("RGBA", (DW * 10, DH), (0, 0, 0, 0))
    for d in range(10): atlas.paste(cell(str(d), top, bottom), (d * DW, 0))
    atlas.save(os.path.join(FDIR, f"digits_{prefix}.png"))
    providers.append({"type": "bitmap", "file": f"{NS}:font/digits_{prefix}.png", "ascent": D_ASCENT, "height": DH, "chars": ["".join(chr(base + d) for d in range(10))]})
    cell(":", top, bottom).save(os.path.join(FDIR, f"colon_{prefix}.png"))
    providers.append({"type": "bitmap", "file": f"{NS}:font/colon_{prefix}.png", "ascent": D_ASCENT, "height": DH, "chars": [chr(base + 10)]})
digit_set("run", 0xE020, (255, 247, 222), (240, 212, 150))
digit_set("pause", 0xE040, (206, 216, 232), (150, 162, 186))

adv = PW + 1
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
icon.alpha_composite(Image.open(os.path.join(AS, "textures", "block", "mc_wood.png")).resize((80, 80), Image.NEAREST), (24, 30))
icon.alpha_composite(Image.open(os.path.join(AS, "textures", "block", "mc_iron.png")).resize((26, 26), Image.NEAREST), (51, 62))
icon.save(os.path.join(AS, "icon.png"))
print("ok", (b8, f8, b9, f9))
