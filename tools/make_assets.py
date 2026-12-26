"""Generates textures, models and data files. Run from the project root: python tools/make_assets.py"""
import gzip, json, struct
from pathlib import Path
from PIL import Image, ImageDraw

RES = Path("src/main/resources")
A = RES / "assets/studentphone"
D = RES / "data/studentphone"


def save_json(path, obj):
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(obj, ensure_ascii=False, indent=2) + "\n", encoding="utf-8")


def tex(name, w=32, h=32, bg=(0, 0, 0, 0)):
    img = Image.new("RGBA", (w, h), bg)
    return img, ImageDraw.Draw(img), A / "textures" / f"{name}.png"


def save(img, path):
    path.parent.mkdir(parents=True, exist_ok=True)
    img.save(path)


WHITE, STEEL, DARK = (232, 236, 245, 255), (168, 178, 200, 255), (40, 48, 72, 255)
BLUE, RED, GOLD, SCREEN = (45, 98, 201, 255), (196, 58, 52, 255), (255, 201, 74, 255), (14, 24, 48, 255)

# ---- phone item (16x16) ----
img, d, p = tex("item/phone", 16, 16)
d.rounded_rectangle((4, 1, 11, 14), 1, fill=(24, 30, 48, 255), outline=(91, 102, 136, 255))
d.rectangle((5, 3, 10, 12), fill=(28, 52, 110, 255))
d.rectangle((5, 3, 10, 5), fill=(47, 123, 255, 255))
for x, y, c in [(6, 7, GOLD), (9, 7, (76, 215, 135, 255)), (6, 10, RED), (9, 10, WHITE)]:
    d.point((x, y), fill=c)
d.line((7, 2, 8, 2), fill=STEEL)
save(img, p)

# ---- admin tablet item ----
img, d, p = tex("item/admin_tablet", 16, 16)
d.rounded_rectangle((2, 1, 13, 14), 1, fill=(232, 236, 245, 255), outline=(120, 130, 160, 255))
d.rectangle((4, 3, 11, 11), fill=(20, 32, 64, 255))
d.rectangle((4, 3, 11, 4), fill=GOLD)
for y in (6, 8, 10):
    d.point((5, y), fill=RED); d.line((7, y, 10, y), fill=STEEL)
d.point((7, 13), fill=DARK); d.point((8, 13), fill=DARK)
save(img, p)

# ---- app icons ----
def icon(name, color):
    img, d, p = tex(f"gui/app_{name}")
    d.rounded_rectangle((0, 0, 31, 31), 6, fill=color)
    d.rounded_rectangle((1, 1, 30, 14), 5, fill=tuple(min(255, c + 18) for c in color[:3]) + (255,))
    d.rectangle((1, 9, 30, 15), fill=color)
    return img, d, p

img, d, p = icon("profile", (47, 123, 255, 255))
d.ellipse((11, 6, 20, 15), fill=WHITE); d.pieslice((6, 17, 25, 36), 180, 360, fill=WHITE); save(img, p)
img, d, p = icon("wallet", (31, 138, 91, 255))
d.rounded_rectangle((5, 9, 26, 24), 2, fill=WHITE); d.rectangle((5, 12, 26, 13), fill=(31, 138, 91, 255))
d.rounded_rectangle((18, 15, 27, 20), 2, fill=GOLD); d.rectangle((21, 17, 22, 18), fill=DARK); save(img, p)
img, d, p = icon("notes", (224, 132, 36, 255))
d.pieslice((9, 6, 22, 19), 180, 360, fill=WHITE); d.rectangle((9, 12, 22, 20), fill=WHITE)
d.rectangle((7, 20, 24, 22), fill=WHITE); d.rectangle((14, 24, 17, 25), fill=WHITE); d.rectangle((15, 4, 16, 6), fill=WHITE); save(img, p)
img, d, p = icon("duels", (178, 48, 62, 255))
for a, b in [((8, 7), (23, 22)), ((23, 7), (8, 22))]:
    d.line((a, b), fill=WHITE, width=3)
d.line((6, 19, 12, 25), fill=GOLD, width=2); d.line((25, 19, 19, 25), fill=GOLD, width=2); save(img, p)

# ---- vending machine: white/blue/red body with a yellow accent ----
def body(name, stripe=False):
    img, d, p = tex(f"block/{name}", bg=WHITE)
    d.rectangle((0, 0, 31, 31), outline=STEEL)
    if stripe:
        d.rectangle((0, 12, 31, 17), fill=BLUE); d.rectangle((0, 18, 31, 19), fill=RED)
    for x, y in [(3, 3), (28, 3), (3, 28), (28, 28)]:
        d.point((x, y), fill=DARK)
    return img, d, p

img, d, p = body("vending_side", True); save(img, p)
img, d, p = body("vending_top"); d.rectangle((8, 8, 23, 23), fill=STEEL)
for y in range(10, 23, 3): d.line((10, y, 21, y), fill=DARK)
save(img, p)

img, d, p = tex("block/vending_front_upper", bg=BLUE)
d.rectangle((0, 0, 31, 31), outline=(28, 62, 140, 255))
d.rectangle((2, 2, 29, 5), fill=GOLD); d.rectangle((13, 3, 18, 4), fill=RED)
d.rectangle((2, 8, 22, 31), fill=SCREEN)
goods = [RED, GOLD, (76, 215, 135, 255), (120, 180, 255, 255), WHITE, (226, 120, 200, 255)]
for r in range(3):
    for c in range(4):
        x, y = 4 + c * 5, 10 + r * 8
        d.rectangle((x, y, x + 2, y + 4), fill=goods[(r * 4 + c * 5 + r) % 6]); d.point((x, y), fill=WHITE)
    d.line((2, 16 + r * 8, 22, 16 + r * 8), fill=STEEL)
d.rectangle((24, 8, 29, 17), fill=SCREEN); d.rectangle((25, 9, 28, 12), fill=(76, 215, 135, 255)); d.line((25, 14, 28, 14), fill=WHITE)
d.rectangle((24, 20, 29, 26), fill=WHITE)
for x, y in [(25, 21), (28, 21), (25, 24), (27, 23), (28, 25), (26, 22)]: d.point((x, y), fill=DARK)
save(img, p)

img, d, p = tex("block/vending_front_lower", bg=BLUE)
d.rectangle((0, 0, 31, 31), outline=(28, 62, 140, 255))
d.rectangle((2, 0, 22, 5), fill=SCREEN); d.line((2, 6, 22, 6), fill=STEEL)
d.rectangle((4, 14, 20, 23), fill=DARK); d.rectangle((5, 15, 19, 19), fill=(20, 26, 44, 255)); d.line((5, 20, 19, 20), fill=STEEL)
d.rectangle((24, 2, 29, 4), fill=RED); d.rectangle((2, 27, 29, 29), fill=WHITE); d.rectangle((2, 27, 10, 29), fill=RED)
save(img, p)

# ---- duel hub ----
img, d, p = tex("block/hub_body", bg=(58, 66, 92, 255))
d.rectangle((0, 0, 31, 31), outline=DARK); d.rectangle((3, 3, 28, 28), outline=(82, 92, 124, 255))
d.rectangle((14, 5, 17, 26), fill=(47, 123, 255, 255)); d.rectangle((3, 24, 28, 25), fill=RED); save(img, p)
img, d, p = tex("block/hub_trim", bg=WHITE)
d.rectangle((0, 0, 31, 31), outline=STEEL); d.rectangle((0, 14, 31, 17), fill=GOLD); save(img, p)
img, d, p = tex("block/hub_screen", bg=SCREEN)
d.rectangle((0, 0, 31, 31), outline=STEEL)
d.rectangle((3, 5, 12, 19), fill=(36, 70, 140, 255)); d.rectangle((19, 5, 28, 19), fill=(150, 56, 46, 255))
for cx in (7, 23):
    d.rectangle((cx - 1, 7, cx + 2, 10), fill=WHITE); d.rectangle((cx - 2, 12, cx + 3, 17), fill=WHITE)
d.line((14, 9, 15, 14), fill=GOLD); d.line((17, 9, 16, 14), fill=GOLD)
d.rectangle((8, 23, 23, 27), fill=(76, 215, 135, 255)); d.line((11, 25, 20, 25), fill=DARK); save(img, p)

# ---- school doors ----
for name, main, accent in (("gym_door", BLUE, WHITE), ("vip_door", (112, 82, 22, 255), GOLD)):
    for half in ("top", "bottom"):
        img, d, p = tex(f"block/{name}_{half}", bg=main)
        d.rectangle((0, 0, 31, 31), outline=DARK); d.rectangle((3, 0 if half == "bottom" else 3, 28, 31 if half == "top" else 28), outline=accent)
        if half == "top":
            d.rectangle((8, 8, 23, 19), fill=SCREEN); d.line((10, 11, 21, 11), fill=accent); d.line((10, 15, 17, 15), fill=accent)
        else:
            d.rectangle((23, 2, 26, 8), fill=accent); d.rectangle((24, 3, 25, 5), fill=RED)
        save(img, p)
    img, d, p = tex(f"item/{name}", 16, 16)
    d.rectangle((4, 0, 11, 15), fill=main, outline=DARK); d.rectangle((6, 2, 9, 6), fill=SCREEN); d.point((9, 9), fill=accent)
    save(img, p)

# ---- models ----
T = "studentphone:block/"
FACINGS = {"north": 0, "east": 90, "south": 180, "west": 270}


def rotated(model, y):
    return {"model": T + model, **({"y": y} if y else {})}


for half in ("lower", "upper"):
    save_json(A / f"models/block/vending_machine_{half}.json", {
        "parent": "minecraft:block/orientable",
        "textures": {"front": T + f"vending_front_{half}", "side": T + "vending_side", "top": T + "vending_top"}})
save_json(A / "blockstates/vending_machine.json", {"variants": {
    f"facing={f},half={h}": rotated(f"vending_machine_{h}", y) for f, y in FACINGS.items() for h in ("lower", "upper")}})


def box(a, b, faces):
    return {"from": a, "to": b, "faces": faces}


def sides(t, uv=None, skip=()):
    return {f: {"texture": t, **({"uv": uv} if uv else {})} for f in ("north", "south", "east", "west", "up", "down") if f not in skip}


FULL = [0, 0, 16, 16]
lower = sides("#side", FULL); lower["north"]["texture"] = "#lower"
upper = sides("#side", FULL); upper["north"]["texture"] = "#upper"; upper["up"]["texture"] = "#top"
save_json(A / "models/item/vending_machine.json", {
    "parent": "minecraft:block/block",
    "textures": {"side": T + "vending_side", "top": T + "vending_top", "lower": T + "vending_front_lower",
                 "upper": T + "vending_front_upper", "particle": T + "vending_side"},
    "elements": [box([0, 0, 0], [16, 16, 16], lower), box([0, 16, 0], [16, 32, 16], upper)],
    "display": {
        "gui": {"rotation": [30, 225, 0], "translation": [0, -2.6, 0], "scale": [0.4, 0.4, 0.4]},
        "ground": {"translation": [0, 1, 0], "scale": [0.2, 0.2, 0.2]},
        "fixed": {"translation": [0, -2, 0], "scale": [0.35, 0.35, 0.35]},
        "thirdperson_righthand": {"rotation": [75, 45, 0], "translation": [0, 1, 0], "scale": [0.25, 0.25, 0.25]},
        "firstperson_righthand": {"rotation": [0, 45, 0], "translation": [0, -1, 0], "scale": [0.28, 0.28, 0.28]},
        "firstperson_lefthand": {"rotation": [0, 225, 0], "translation": [0, -1, 0], "scale": [0.28, 0.28, 0.28]}}})

screen = sides("#trim", FULL)
screen["up"] = {"texture": "#screen", "uv": FULL, "rotation": 180}
tilted = box([1, 11, 2], [15, 13, 14], screen)
tilted["rotation"] = {"origin": [8, 12, 8], "axis": "x", "angle": -22.5}
save_json(A / "models/block/duel_hub.json", {
    "parent": "minecraft:block/block",
    "textures": {"body": T + "hub_body", "trim": T + "hub_trim", "screen": T + "hub_screen", "particle": T + "hub_body"},
    "elements": [box([2, 0, 2], [14, 2, 14], sides("#trim")), box([4, 2, 4], [12, 11, 12], sides("#body", FULL)), tilted]})
save_json(A / "blockstates/duel_hub.json", {"variants": {f"facing={f}": rotated("duel_hub", y) for f, y in FACINGS.items()}})
save_json(A / "models/item/duel_hub.json", {"parent": T + "duel_hub"})
save_json(A / "models/item/admin_tablet.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "studentphone:item/admin_tablet"}})
save_json(A / "models/item/phone.json", {"parent": "minecraft:item/generated", "textures": {"layer0": "studentphone:item/phone"}})

for name in ("gym_door", "vip_door"):
    variants = {}
    for facing, base in (("east", 0), ("south", 90), ("west", 180), ("north", 270)):
        for half, part in (("lower", "bottom"), ("upper", "top")):
            for hinge in ("left", "right"):
                for open_ in (False, True):
                    model = f"{name}_{part}_{hinge}" + ("_open" if open_ else "")
                    y = (base + ((90 if hinge == "left" else -90) if open_ else 0)) % 360
                    variants[f"facing={facing},half={half},hinge={hinge},open={str(open_).lower()}"] = rotated(model, y)
    save_json(A / f"blockstates/{name}.json", {"variants": variants})
    for part in ("bottom", "top"):
        for hinge in ("left", "right"):
            for suffix in ("", "_open"):
                save_json(A / f"models/block/{name}_{part}_{hinge}{suffix}.json", {
                    "parent": f"minecraft:block/door_{part}_{hinge}{suffix}", "render_type": "minecraft:cutout",
                    "textures": {"top": T + f"{name}_top", "bottom": T + f"{name}_bottom"}})
    save_json(A / f"models/item/{name}.json", {"parent": "minecraft:item/generated", "textures": {"layer0": f"studentphone:item/{name}"}})

# ---- data ----
def loot(name, conditions=()):
    save_json(D / f"loot_table/blocks/{name}.json", {"type": "minecraft:block", "pools": [{
        "rolls": 1, "entries": [{"type": "minecraft:item", "name": f"studentphone:{name}"}],
        "conditions": [{"condition": "minecraft:survives_explosion"}, *conditions]}]})


loot("duel_hub")
for door in ("gym_door", "vip_door"):
    loot(door, [{"condition": "minecraft:block_state_property", "block": f"studentphone:{door}", "properties": {"half": "lower"}}])
loot("vending_machine", [{"condition": "minecraft:block_state_property", "block": "studentphone:vending_machine", "properties": {"half": "lower"}}])
save_json(D / "recipe/phone.json", {
    "type": "minecraft:crafting_shaped", "category": "misc", "pattern": ["III", "GRG", "III"],
    "key": {"I": {"item": "minecraft:iron_nugget"}, "G": {"item": "minecraft:glass_pane"}, "R": {"item": "minecraft:redstone"}},
    "result": {"id": "studentphone:phone", "count": 1}})
for tag in ("dragon_immune", "wither_immune"):
    save_json(RES / f"data/minecraft/tags/block/{tag}.json", {"values": ["studentphone:vending_machine", "studentphone:duel_hub", "studentphone:gym_door", "studentphone:vip_door"]})
save_json(RES / "pack.mcmeta", {"pack": {"pack_format": 34, "description": "Student Phone"}})


# ---- empty 5x5x5 structure for the game tests ----
def s(t): b = t.encode(); return struct.pack(">H", len(b)) + b
def ints(name, v): return b"\x09" + s(name) + b"\x03" + struct.pack(">i", len(v)) + b"".join(struct.pack(">i", x) for x in v)
def empty(name): return b"\x09" + s(name) + b"\x00" + struct.pack(">i", 0)
nbt = (b"\x0a" + s("") + b"\x03" + s("DataVersion") + struct.pack(">i", 3955) + ints("size", [5, 5, 5])
       + empty("entities") + empty("blocks") + empty("palette") + b"\x00")
out = Path("src/test/resources/data/studentphone/structure/empty.nbt")
out.parent.mkdir(parents=True, exist_ok=True)
out.write_bytes(gzip.compress(nbt, mtime=0))
