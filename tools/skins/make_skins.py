#!/usr/bin/env python3
"""Dessine les 16 champions (skins Minecraft 64x64) et leurs fiches Cobblemon. Dessins originaux, aucun fichier repris.

Usage : python3 tools/skins/make_skins.py   (Pillow requis)
"""
import json
import pathlib
import zlib

from PIL import Image

ROOT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/cobblemonsoullink"
LIGHT, TAN, DARK = "#f2c7a0", "#d99a6c", "#8a5638"

# coiffure : court, pics, long, couettes, chauve, casquette | tenue : veste, robe, torse, manteau, gilet
CHAMPIONS = {
    "pierre": dict(skin=TAN, hair="#4a2f1d", style="pics", eyes="ferme", outfit="gilet", top="#c8743a", under="#3f7d45", legs="#6b5a45", shoes="#3a3f4a"),
    "pierrick": dict(skin=LIGHT, hair="#8c2f3c", style="court", eyes="#8c2f3c", glasses=True, outfit="veste", top="#4a4a55", under="#d8d4c8", legs="#6b6470", shoes="#b04040"),
    "erika": dict(skin=LIGHT, hair="#23283a", style="long", band="#d8433f", eyes="#3a5a40", outfit="robe", top="#f0c34e", under="#ffffff", legs="#c0453f", shoes="#6d3b2a"),
    "flo": dict(skin=LIGHT, hair="#e58a4a", style="long", band="#4fa35a", eyes="#8a4a2a", outfit="manteau", top="#4f9a58", under="#2f2f33", legs="#c98a4a", shoes="#e0d8c8"),
    "mortimer": dict(skin=LIGHT, hair="#e8cf7a", style="court", band="#5b3f86", eyes="#6a4a8f", outfit="veste", top="#33304a", under="#c23b46", legs="#e6e2ee", shoes="#33304a"),
    "kimera": dict(skin=LIGHT, hair="#7d5fb0", style="long", band="#f0d35a", eyes="#7d3f8f", outfit="robe", top="#7a55a8", under="#c9a7e6", legs="#57397d", shoes="#2f2342"),
    "ondine": dict(skin=LIGHT, hair="#ef8636", style="couettes", band="#4aa7d8", eyes="#2f8f8f", outfit="gilet", top="#f6d24a", under="#f6d24a", legs="#3f78c4", shoes="#e24d4d"),
    "lovis": dict(skin=TAN, hair="#3f86c9", style="pics", mask="#2f62b5", eyes="#1f3f7a", outfit="torse", top="#2f62b5", under="#f0e6d0", legs="#3a4660", shoes="#2b3040"),
    "jasmine": dict(skin=LIGHT, hair="#b8794a", style="couettes", band="#e8a13c", eyes="#8a5a34", outfit="robe", top="#a9d6cf", under="#ffffff", legs="#8fc0ba", shoes="#e0744a"),
    "charles": dict(skin=TAN, hair="#7a3f35", style="court", beard=True, eyes="#4a3a30", outfit="manteau", top="#8a8f9a", under="#c2c8d2", legs="#5a5f6a", shoes="#7a4a2f"),
    "fredo": dict(skin=LIGHT, hair="#e9f1f6", style="court", beard=True, glasses=True, eyes="#5a8fb0", outfit="manteau", top="#dfeef6", under="#6fa9cc", legs="#5c86a5", shoes="#8a6a4a"),
    "gladys": dict(skin=LIGHT, hair="#24242e", style="couettes", band="#ffffff", eyes="#5a4a8f", outfit="veste", top="#7fb7e0", under="#ffffff", legs="#2f3a5a", shoes="#ffffff"),
    "major_bob": dict(skin=LIGHT, hair="#f0d264", style="pics", glasses="#2b2b33", eyes="#3f6fb0", outfit="veste", top="#5f7a3f", under="#3f5230", legs="#5f7a3f", shoes="#2f2f2a"),
    "tanguy": dict(skin=LIGHT, hair="#f2cf4a", style="pics", eyes="#3f8fd0", outfit="veste", top="#3560b0", under="#f4c63a", legs="#33363f", shoes="#f4c63a"),
    "sacha": dict(skin=LIGHT, hair="#22222a", style="casquette", cap="#d83a3a", eyes="#5a3a24", outfit="gilet", top="#3f6fc4", under="#f2f2f2", legs="#7f9cc0", shoes="#2f2f38"),
    "barry": dict(skin=LIGHT, hair="#f0b84a", style="pics", eyes="#d08a34", outfit="veste", top="#ee8a3c", under="#f4f4f4", legs="#4a4f5a", shoes="#e8e8e8"),
}


def rgb(color):
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5))


def shade(color, factor):
    return tuple(max(0, min(255, round(c * factor))) for c in color)


class Skin:
    """Une boîte du modèle se peint face par face, en coordonnées locales."""

    def __init__(self, seed):
        self.img = Image.new("RGBA", (64, 64), (0, 0, 0, 0))
        self.seed = zlib.crc32(seed.encode())

    def grain(self, x, y):
        self.seed = (self.seed * 1103515245 + 12345 + x * 31 + y * 17) & 0x7FFFFFFF
        return (0.94, 1.0, 1.0, 1.05)[(self.seed >> 16) & 3]

    @staticmethod
    def face(uv, size, name):
        (u, v), (w, h, d) = uv, size
        return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h),
                "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}[name]

    def fill(self, uv, size, name, color, y0=0, y1=None, x0=0, x1=None):
        fx, fy, fw, fh = self.face(uv, size, name)
        color = rgb(color)
        for y in range(y0, fh if y1 is None else y1):
            for x in range(x0, fw if x1 is None else x1):
                light = self.grain(x, y) * (0.93 if name in ("right", "left") else 1) * (1.04 - 0.1 * y / max(fh, 1))
                self.img.putpixel((fx + x, fy + y), shade(color, light) + (255,))

    def around(self, uv, size, color, y0=0, y1=None):
        for name in ("right", "front", "left", "back"):
            self.fill(uv, size, name, color, y0, y1)

    def box(self, uv, size, color):
        for name in ("top", "bottom", "right", "front", "left", "back"):
            self.fill(uv, size, name, color)

    def dot(self, uv, size, name, x, y, color):
        fx, fy, _, _ = self.face(uv, size, name)
        self.img.putpixel((fx + x, fy + y), rgb(color) + (255,))


HEAD, HEAD_UV, HAT_UV = (8, 8, 8), (0, 0), (32, 0)
BODY, BODY_UV, COAT_UV = (8, 12, 4), (16, 16), (16, 32)
LIMB = (4, 12, 4)
ARMS, SLEEVES = ((40, 16), (32, 48)), ((40, 32), (48, 48))
LEGS = ((0, 16), (16, 48))
PANTS = ((0, 32), (0, 48))


def head(s, c):
    s.box(HEAD_UV, HEAD, c["skin"])
    hair, style = c["hair"], c["style"]
    # Yeux : blanc, iris, sourcil
    for x_white, x_iris in ((1, 2), (6, 5)):
        if c["eyes"] == "ferme":
            for x in (x_white, x_iris):
                s.dot(HEAD_UV, HEAD, "front", x, 4, "#3a2618")
        else:
            s.dot(HEAD_UV, HEAD, "front", x_white, 4, "#ffffff")
            s.dot(HEAD_UV, HEAD, "front", x_iris, 4, c["eyes"])
    mouth = "#%02x%02x%02x" % shade(rgb(c["skin"]), 0.72)
    for x in (3, 4):
        s.dot(HEAD_UV, HEAD, "front", x, 6, mouth)
    # Paupières et bouche animées de Cobblemon, dans le coin libre de la texture
    for y in range(4):
        for x in range(6):
            s.img.putpixel((x, y), shade(rgb(c["skin"]), 0.93) + (255,))
    for y in range(4, 6):
        for x in range(6):
            s.img.putpixel((x, y), rgb(mouth) + (255,))
    # Cheveux sur la tête, puis relief sur la couche du dessus
    s.fill(HEAD_UV, HEAD, "top", hair)
    s.fill(HEAD_UV, HEAD, "front", hair, 0, 2)
    for side in ("right", "left"):
        s.fill(HEAD_UV, HEAD, side, hair, 0, 4)
    back = 8 if style in ("long", "couettes") else 5
    s.fill(HEAD_UV, HEAD, "back", hair, 0, back)
    s.fill(HAT_UV, HEAD, "top", hair)
    s.fill(HAT_UV, HEAD, "back", hair, 0, back)
    for side in ("right", "left"):
        s.fill(HAT_UV, HEAD, side, hair, 0, 3)
    s.fill(HAT_UV, HEAD, "front", hair, 0, 1)
    if style == "pics":
        for x, depth in enumerate((3, 1, 2, 3, 1, 2, 1, 3)):
            s.fill(HAT_UV, HEAD, "front", hair, 0, depth, x, x + 1)
            for side in ("right", "left"):
                s.fill(HAT_UV, HEAD, side, hair, 3, 3 + depth, x, x + 1)
    elif style == "court":
        s.fill(HAT_UV, HEAD, "front", hair, 0, 3, 0, 3)
        s.fill(HAT_UV, HEAD, "front", hair, 0, 2, 3, 5)
    elif style in ("long", "couettes"):
        s.fill(HAT_UV, HEAD, "front", hair, 0, 2)
        for x in (0, 7):
            s.fill(HAT_UV, HEAD, "front", hair, 0, 7 if style == "long" else 4, x, x + 1)
        length = 8 if style == "long" else 4
        s.fill(HAT_UV, HEAD, "right", hair, 0, length, 0, 8)
        s.fill(HAT_UV, HEAD, "left", hair, 0, length, 0, 8)
        if style == "couettes":
            for side in ("right", "left"):
                s.fill(HAT_UV, HEAD, side, hair, 0, 8, 3, 6)
                s.fill(HAT_UV, HEAD, side, c["band"], 3, 4, 3, 6)
    elif style == "casquette":
        s.fill(HAT_UV, HEAD, "top", c["cap"])
        s.around(HAT_UV, HEAD, c["cap"], 0, 2)
        s.fill(HAT_UV, HEAD, "front", "#f4f4f4", 0, 2, 2, 6)
        s.fill(HAT_UV, HEAD, "front", c["cap"], 2, 3)
        s.dot(HAT_UV, HEAD, "front", 3, 1, "#3f8f58")
        s.dot(HAT_UV, HEAD, "front", 4, 1, "#3f8f58")
    if c.get("band") and style != "couettes":
        s.around(HAT_UV, HEAD, c["band"], 1, 2)
    if c.get("mask"):
        for x in (0, 1, 2, 5, 6, 7):
            s.dot(HAT_UV, HEAD, "front", x, 3, c["mask"])
        for x in (0, 7):
            s.dot(HAT_UV, HEAD, "front", x, 4, c["mask"])
    if c.get("glasses"):
        frame = c["glasses"] if isinstance(c["glasses"], str) else "#2b2b33"
        if isinstance(c["glasses"], str):
            for x in (1, 2, 5, 6):
                s.dot(HAT_UV, HEAD, "front", x, 4, frame)
        for x in (0, 3, 4, 7):
            s.dot(HAT_UV, HEAD, "front", x, 4, frame)
    if c.get("beard"):
        s.fill(HEAD_UV, HEAD, "front", hair, 7, 8, 1, 7)
        s.fill(HEAD_UV, HEAD, "front", hair, 5, 6, 2, 6)
        for side, x in (("right", 6), ("left", 0)):
            s.fill(HEAD_UV, HEAD, side, hair, 4, 8, x, x + 2)


def body(s, c):
    outfit, top, under = c["outfit"], c["top"], c["under"]
    trim = "#%02x%02x%02x" % shade(rgb(top), 0.72)
    bare = outfit == "torse"
    s.box(BODY_UV, BODY, c["skin"] if bare else under)
    s.around(BODY_UV, BODY, trim, 10, 11)
    s.around(BODY_UV, BODY, c["legs"], 11, 12)
    s.dot(BODY_UV, BODY, "front", 3, 10, "#f0d35a")
    s.dot(BODY_UV, BODY, "front", 4, 10, "#f0d35a")
    for arm in ARMS:
        s.box(arm, LIMB, c["skin"])
    if bare:
        for x in range(8):  # sangle en travers
            s.dot(BODY_UV, BODY, "front", x, 1 + x, top)
            s.dot(BODY_UV, BODY, "back", 7 - x, 1 + x, top)
    elif outfit == "robe":
        s.around(BODY_UV, BODY, top, 0, 9)
        s.fill(BODY_UV, BODY, "front", under, 0, 3, 3, 5)
        s.around(BODY_UV, BODY, trim, 7, 8)
    else:
        # Vêtement ouvert, en relief
        s.fill(COAT_UV, BODY, "top", top)
        for name in ("right", "left", "back"):
            s.fill(COAT_UV, BODY, name, top, 0, 12 if outfit == "manteau" else 10)
        for x0, x1 in ((0, 2), (6, 8)):
            s.fill(COAT_UV, BODY, "front", top, 0, 12 if outfit == "manteau" else 10, x0, x1)
        for y in range(10):
            s.dot(COAT_UV, BODY, "front", 1, y, trim)
            s.dot(COAT_UV, BODY, "front", 6, y, trim)
    # Manches et mains
    long_sleeve = {"veste": 9, "manteau": 10, "robe": 8, "gilet": 4, "torse": 0}[outfit]
    for arm, sleeve in zip(ARMS, SLEEVES):
        if long_sleeve:
            s.fill(arm, LIMB, "top", top)
            s.around(arm, LIMB, top, 0, long_sleeve)
            s.around(sleeve, LIMB, trim, long_sleeve - 1, long_sleeve)
        else:
            s.around(sleeve, LIMB, top, 8, 10)


def legs(s, c):
    for i, (leg, pant) in enumerate(zip(LEGS, PANTS)):
        s.box(leg, LIMB, c["legs"])
        s.around(leg, LIMB, c["shoes"], 9, 12)
        s.fill(leg, LIMB, "bottom", c["shoes"])
        if c["outfit"] in ("robe", "manteau"):  # bas du vêtement
            s.around(pant, LIMB, c["top"], 0, 6 if c["outfit"] == "robe" else 4)


def main():
    textures, sheets = ROOT / "textures/npcs", ROOT / "bedrock/npcs/variations"
    textures.mkdir(parents=True, exist_ok=True)
    sheets.mkdir(parents=True, exist_ok=True)
    for name, look in CHAMPIONS.items():
        skin = Skin(name)
        head(skin, look)
        body(skin, look)
        legs(skin, look)
        skin.img.save(textures / f"{name}.png")
        sheet = {"name": f"cobblemonsoullink:{name}", "order": 0, "variations": [{
            "aspects": [], "layers": [], "model": "cobblemon:steve.geo", "poser": "cobblemon:standard",
            "texture": f"cobblemonsoullink:textures/npcs/{name}.png"}]}
        (sheets / f"{name}.json").write_text(json.dumps(sheet, indent=2) + "\n", encoding="utf-8")


if __name__ == "__main__":
    main()
