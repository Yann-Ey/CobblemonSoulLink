#!/usr/bin/env python3
"""Dessine les 8 badges du HUD (12x12), un par type d'arène. Usage : python3 tools/hud/make_badges.py (Pillow requis)"""
import pathlib

from PIL import Image

OUT = pathlib.Path(__file__).resolve().parents[2] / "src/main/resources/assets/cobblemonsoullink/textures/gui/badges"
OUTLINE = "#1e1512"
# Lettres : f foncé, m moyen, c clair, w éclat, o contour
BADGES = {
    "rock": (("#6f6a66", "#9a958f", "#c9c4bc"), [
        "............", "....oooo....", "...ocwcmo...", "..ocwcmmmo..", ".ocwcmmfmmo.", ".occmmfmmmo.",
        ".ommmmmmmfo.", ".omfmmmmffo.", "..offmmffo..", "...offffo...", "....oooo....", "............"]),
    "grass": (("#2f7a37", "#4fb04a", "#93e06a"), [
        "............", ".......oooo.", ".....oocwco.", "....occwmmo.", "...ocwmmfmo.", "..ocwmmfmmo.",
        "..ocmmfmmo..", "..ommfmmo...", "..omfmmo....", "..offoo.....", ".ofoo.......", ".oo........."]),
    "ghost": (("#4a2f78", "#7a53b8", "#b795ec"), [
        "............", "....oooo....", "...ocwcmo...", "..ocwcmmmo..", "..occmmmmo..", "..ocowmowo..",
        "..ocoomooo..", "..ocmmmmmo..", "..ommmmmfo..", "..omfmmffo..", "..ofofofoo..", "...o.o.o...."]),
    "water": (("#1f5fb0", "#3f94e6", "#9ad6ff"), [
        ".....oo.....", "....ocmo....", "....ocmo....", "...ocwmmo...", "...ocwmmo...", "..ocwmmmmo..",
        "..ocwmmmfo..", ".occmmmmmfo.", ".ocmmmmmffo.", "..ommmmffo..", "...offffo...", "....oooo...."]),
    "steel": (("#5d6775", "#94a2b3", "#dce6ef"), [
        "............", "...oooooo...", "..ocwwccmo..", ".ocwcmmmmmo.", ".owcmoommfo.", ".ocmoooomfo.",
        ".ocmoooomfo.", ".ommmoommfo.", ".ommmmmmffo.", "..omfffffo..", "...oooooo...", "............"]),
    "ice": (("#4f9ccc", "#8fdcf2", "#e6fbff"), [
        ".....oo.....", "..oooccooo..", ".ocoowcooco.", ".oocowcocoo.", "..ooccccoo..", "occcwwwwccco",
        "ommmccccmmmo", "..oomccmoo..", ".oomomcomoo.", ".omoomcoomo.", "..ooommooo..", ".....oo....."]),
    "electric": (("#d08a1a", "#f7c531", "#fff08a"), [
        "............", "......oooo..", ".....ocwmo..", "....ocwmo...", "...ocwmo....", "..ocwmmooo..",
        "..occcwmmo..", "...ooocmo...", "....ocmo....", "...ocmo.....", "...ofo......", "...oo......."]),
    "mixed": (("#b8322f", "#ea5a4a", "#ffd86a"), [
        ".....oo.....", "....occo....", "....owco....", ".ooocwcoooo.", ".ocwwwwcccmo", "..ocwwcccmo.",
        "...ocwccmo..", "...owccmmo..", "..occcmmmfo.", "..ocmoofmfo.", "..ooo..ooo..", "............"]),
}


def rgba(color):
    return tuple(int(color[i:i + 2], 16) for i in (1, 3, 5)) + (255,)


def main():
    OUT.mkdir(parents=True, exist_ok=True)
    for name, ((dark, mid, light), rows) in BADGES.items():
        colors = {"o": OUTLINE, "f": dark, "m": mid, "c": light, "w": "#ffffff"}
        img = Image.new("RGBA", (12, 12), (0, 0, 0, 0))
        assert len(rows) == 12 and all(len(r) == 12 for r in rows), name
        for y, row in enumerate(rows):
            for x, letter in enumerate(row):
                if letter != ".":
                    img.putpixel((x, y), rgba(colors[letter]))
        img.save(OUT / f"{name}.png")


if __name__ == "__main__":
    main()
