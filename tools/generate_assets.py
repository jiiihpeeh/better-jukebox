#!/usr/bin/env python3
"""Generate all repetitive resources for Better Jukeboxes.

The textures are deliberately generated from simple palettes so the mod does not
ship modified vanilla or third-party art.
"""

from __future__ import annotations

import json
import struct
import zlib
from pathlib import Path

ROOT = Path(__file__).resolve().parent.parent
ASSETS = ROOT / "src/main/resources/assets/better_jukebox"
DATA = ROOT / "src/main/resources/data"
MOD_ID = "better_jukebox"

WOODS = [
    ("oak", "Oak", "#b8945f", "#6b4f2a", "#d7b77a"),
    ("spruce", "Spruce", "#7a5a35", "#4a3520", "#a88455"),
    ("birch", "Birch", "#d7c38f", "#8f7a4e", "#f0e0b0"),
    ("jungle", "Jungle", "#a87a4f", "#6b4a2a", "#c9a06a"),
    ("acacia", "Acacia", "#b8642f", "#6e3a1a", "#d88a4f"),
    ("dark_oak", "Dark Oak", "#4f3a22", "#2d2114", "#6e5232"),
    ("mangrove", "Mangrove", "#7a3f2f", "#4a2418", "#a05a42"),
    ("cherry", "Cherry", "#d9a6a0", "#8f5f5a", "#f0c4bd"),
    ("pale_oak", "Pale Oak", "#d8d2c0", "#8f8a7a", "#efeadd"),
    ("poplar", "Poplar", "#a9a58a", "#6d6b55", "#c9c5a8"),
    ("bamboo", "Bamboo", "#c7a94e", "#7a6225", "#e0c96a"),
    ("crimson", "Crimson", "#7a3a4a", "#4a2030", "#a05a6a"),
    ("warped", "Warped", "#3a7a7a", "#1f4a4a", "#5aa0a0"),
]

FAMILIES = [
    ("jukebox", "jukebox"),
    ("looping_jukebox", "looping_jukebox"),
    ("jukebox_with_rack", "jukebox_with_rack"),
]

DARK = "#2b2118"
PANEL = "#221a14"
FRAME_HI = "#5a4a3a"
ICON = "#e8d8b0"
REDSTONE = "#c94a3a"
DISC = "#242424"
DISC_HI = "#f0e0b0"
DISC_CENTER = "#c0703a"


def rgb(hex_color: str) -> tuple[int, int, int, int]:
    hex_color = hex_color.lstrip("#")
    return (int(hex_color[0:2], 16), int(hex_color[2:4], 16), int(hex_color[4:6], 16), 255)


def write_png(path: Path, pixels: list[list[tuple[int, int, int, int]]]) -> None:
    height = len(pixels)
    width = len(pixels[0])
    raw = b"".join(b"\x00" + bytes(channel for pixel in row for channel in pixel) for row in pixels)

    def chunk(kind: bytes, data: bytes) -> bytes:
        return struct.pack(">I", len(data)) + kind + data + struct.pack(">I", zlib.crc32(kind + data) & 0xFFFFFFFF)

    png = b"\x89PNG\r\n\x1a\n"
    png += chunk(b"IHDR", struct.pack(">IIBBBBB", width, height, 8, 6, 0, 0, 0))
    png += chunk(b"IDAT", zlib.compress(raw, 9))
    png += chunk(b"IEND", b"")
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def blank(fill: tuple[int, int, int, int]) -> list[list[tuple[int, int, int, int]]]:
    return [[fill for _ in range(16)] for _ in range(16)]


def set_px(img, x, y, color):
    if 0 <= x < 16 and 0 <= y < 16:
        img[y][x] = color


def rect(img, x0, y0, x1, y1, color):
    for y in range(y0, y1 + 1):
        for x in range(x0, x1 + 1):
            set_px(img, x, y, color)


def make_side(base: str, dark: str, light: str):
    img = blank(rgb(base))
    dark_c = rgb(dark)
    light_c = rgb(light)

    # Horizontal plank seams and grain.
    for x in range(16):
        set_px(img, x, 0, dark_c)
        set_px(img, x, 5, dark_c)
        set_px(img, x, 10, dark_c)
        set_px(img, x, 15, dark_c)

    for y in range(1, 15):
        if y % 5 == 0:
            continue
        for x in range(1, 15):
            if (x * 3 + y * 5) % 11 == 0:
                set_px(img, x, y, light_c)
            elif (x * 7 + y * 2) % 17 == 0:
                set_px(img, x, y, dark_c)

    # Vertical board offsets.
    for y in range(1, 5):
        set_px(img, 4, y, dark_c)
    for y in range(6, 10):
        set_px(img, 11, y, dark_c)
    for y in range(11, 15):
        set_px(img, 6, y, dark_c)

    # Dark border.
    for i in range(16):
        set_px(img, i, 0, dark_c)
        set_px(img, i, 15, dark_c)
        set_px(img, 0, i, dark_c)
        set_px(img, 15, i, dark_c)
    return img


def draw_disc(img, cx=8, cy=8, radius=3, playing=False):
    disc = rgb(DISC)
    hi = rgb(DISC_HI)
    center = rgb(DISC_CENTER if playing else "#77705f")
    for y in range(-radius, radius + 1):
        for x in range(-radius, radius + 1):
            if x * x + y * y <= radius * radius:
                set_px(img, cx + x, cy + y, disc)
    set_px(img, cx - 1, cy - 1, hi)
    set_px(img, cx, cy, center)
    set_px(img, cx + 1, cy + 1, center)


def draw_loop(img):
    c = rgb(ICON)
    r = rgb(REDSTONE)
    # Circular arrow, one-pixel ring with a gap and arrowhead.
    points = [
        (8, 4), (9, 4), (10, 5), (11, 6), (11, 7), (11, 8),
        (10, 9), (9, 10), (8, 10), (7, 10), (6, 9), (5, 8),
        (5, 7), (5, 6), (6, 5), (7, 4),
    ]
    for x, y in points:
        set_px(img, x, y, c)
    # Arrowhead.
    for x, y in [(8, 2), (9, 3), (10, 4), (8, 3), (8, 4)]:
        set_px(img, x, y, r)


def draw_rack(img):
    c = rgb(ICON)
    r = rgb(REDSTONE)
    for i, y in enumerate((5, 8, 11)):
        rect(img, 5, y, 10, y, c)
        set_px(img, 8, y, r if i == 0 else rgb(DISC_CENTER))
    # Small chest lid at the bottom.
    rect(img, 6, 12, 9, 12, r)


def make_rack_side(base: str, dark: str, light: str, disc_count: int):
    img = make_side(base, dark, light)
    dark_c = rgb(dark)
    light_c = rgb(light)
    wood_c = rgb(base)

    # A small disc rack attached to the right-hand side of the jukebox.
    rect(img, 9, 3, 14, 12, dark_c)
    rect(img, 10, 4, 13, 11, wood_c)
    rect(img, 10, 4, 13, 4, light_c)
    for shelf_y in (4, 7, 10):
        rect(img, 10, shelf_y, 13, shelf_y, dark_c)
        if disc_count > (shelf_y - 4) // 3:
            # A single record sitting on the shelf.
            rect(img, 11, shelf_y + 1, 12, shelf_y + 2, rgb(DISC))
            set_px(img, 11, shelf_y + 1, rgb(DISC_HI))
            set_px(img, 12, shelf_y + 2, rgb(DISC_CENTER))
    rect(img, 9, 12, 14, 12, dark_c)
    return img


def make_top(base: str, dark: str, light: str, family: str, playing: bool):
    img = blank(rgb(base))
    dark_c = rgb(dark)
    light_c = rgb(light)

    # Wooden frame.
    rect(img, 0, 0, 15, 15, dark_c)
    rect(img, 1, 1, 14, 14, rgb(base))
    for i in range(1, 15):
        set_px(img, i, 1, light_c)
        set_px(img, 1, i, light_c)
        set_px(img, i, 14, dark_c)
        set_px(img, 14, i, dark_c)

    # Inset mechanism panel.
    rect(img, 3, 3, 12, 12, rgb(PANEL))
    rect(img, 3, 3, 12, 3, rgb(FRAME_HI))
    rect(img, 3, 3, 3, 12, rgb(FRAME_HI))
    rect(img, 3, 12, 12, 12, rgb(DARK))
    rect(img, 12, 3, 12, 12, rgb(DARK))

    if playing:
        draw_disc(img, playing=True)
    elif family == "looping_jukebox":
        draw_loop(img)
    elif family == "jukebox_with_rack":
        draw_rack(img)
    else:
        draw_disc(img, playing=False)

    # A few wood grain pixels on the outer frame.
    for x, y in [(2, 6), (13, 9), (6, 2), (9, 13)]:
        set_px(img, x, y, dark_c)
    return img


def write_json(path: Path, value) -> None:
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_text(json.dumps(value, indent=2) + "\n", encoding="utf-8")


def block_id(wood: str, family: str) -> str:
    return f"{wood}_{family}"


def generate_textures() -> None:
    for wood, _, base, dark, light in WOODS:
        write_png(ASSETS / "textures/block" / f"{wood}_jukebox_side.png", make_side(base, dark, light))
        for rack in range(4):
            write_png(ASSETS / "textures/block" / f"{wood}_jukebox_with_rack_side_rack{rack}.png",
                      make_rack_side(base, dark, light, rack))
        for family, _ in FAMILIES:
            ident = block_id(wood, family)
            write_png(ASSETS / "textures/block" / f"{ident}_top.png",
                      make_top(base, dark, light, family, False))
            write_png(ASSETS / "textures/block" / f"{ident}_top_playing.png",
                      make_top(base, dark, light, family, True))

    # Mod icon: nearest-neighbour upscale of a playing looping jukebox top.
    src = make_top("#b8945f", "#6b4f2a", "#d7b77a", "looping_jukebox", True)
    icon = [[src[y // 8][x // 8] for x in range(128)] for y in range(128)]
    write_png(ASSETS / "icon.png", icon)


def generate_models() -> None:
    for wood, _, _, _, _ in WOODS:
        for family, _ in FAMILIES:
            ident = block_id(wood, family)
            if family == "jukebox_with_rack":
                variants = {}
                for rack in range(4):
                    side = f"{MOD_ID}:block/{wood}_jukebox_with_rack_side_rack{rack}"
                    for playing, suffix, top in (
                            (False, f"_rack{rack}", f"{ident}_top"),
                            (True, f"_rack{rack}_playing", f"{ident}_top_playing"),
                    ):
                        write_json(ASSETS / "models/block" / f"{ident}{suffix}.json", {
                            "parent": "minecraft:block/cube_top",
                            "textures": {
                                "side": side,
                                "top": f"{MOD_ID}:block/{top}",
                            },
                        })
                    variants[f"has_record=false,rack={rack}"] = {
                        "model": f"{MOD_ID}:block/{ident}_rack{rack}"}
                    variants[f"has_record=true,rack={rack}"] = {
                        "model": f"{MOD_ID}:block/{ident}_rack{rack}_playing"}
                write_json(ASSETS / "blockstates" / f"{ident}.json", {"variants": variants})
                write_json(ASSETS / "items" / f"{ident}.json", {
                    "model": {
                        "type": "minecraft:model",
                        "model": f"{MOD_ID}:block/{ident}_rack0",
                    },
                })
                continue

            for suffix, top in (("", f"{ident}_top"), ("_playing", f"{ident}_top_playing")):
                write_json(ASSETS / "models/block" / f"{ident}{suffix}.json", {
                    "parent": "minecraft:block/cube_top",
                    "textures": {
                        "side": f"{MOD_ID}:block/{wood}_jukebox_side",
                        "top": f"{MOD_ID}:block/{top}",
                    },
                })
            write_json(ASSETS / "blockstates" / f"{ident}.json", {
                "variants": {
                    "has_record=false": {"model": f"{MOD_ID}:block/{ident}"},
                    "has_record=true": {"model": f"{MOD_ID}:block/{ident}_playing"},
                },
            })
            write_json(ASSETS / "items" / f"{ident}.json", {
                "model": {
                    "type": "minecraft:model",
                    "model": f"{MOD_ID}:block/{ident}",
                },
            })


def generate_recipes() -> None:
    recipe_dir = DATA / MOD_ID / "recipe"
    advancement_dir = DATA / MOD_ID / "advancement/recipes/misc"

    def advancement(name: str, recipe: str, ingredient: str) -> None:
        write_json(advancement_dir / f"{name}.json", {
            "parent": "minecraft:recipes/root",
            "criteria": {
                "has_ingredient": {
                    "conditions": {"items": [{"items": ingredient}]},
                    "trigger": "minecraft:inventory_changed",
                },
                "has_the_recipe": {
                    "conditions": {"recipes": recipe},
                    "trigger": "minecraft:recipe_unlocked",
                },
            },
            "requirements": [["has_the_recipe", "has_ingredient"]],
            "rewards": {"recipes": [recipe]},
        })

    for wood, _, _, _, _ in WOODS:
        plain = f"{MOD_ID}:{wood}_jukebox"
        looping = f"{MOD_ID}:{wood}_looping_jukebox"
        with_rack = f"{MOD_ID}:{wood}_jukebox_with_rack"

        # Re-case a vanilla jukebox in this wood type.
        plain_name = f"{wood}_jukebox"
        write_json(recipe_dir / f"{plain_name}.json", {
            "type": "minecraft:crafting_shapeless",
            "category": "misc",
            "ingredients": ["minecraft:jukebox"] + [f"minecraft:{wood}_planks"] * 8,
            "result": {"count": 1, "id": plain},
        })
        advancement(plain_name, plain, f"minecraft:{wood}_planks")

        # Add the redstone loop.
        looping_name = f"{wood}_looping_jukebox"
        write_json(recipe_dir / f"{looping_name}.json", {
            "type": "minecraft:crafting_shaped",
            "category": "misc",
            "key": {
                "R": "minecraft:redstone",
                "J": plain,
            },
            "pattern": ["RRR", "RJR", "RRR"],
            "result": {"count": 1, "id": looping},
        })
        advancement(looping_name, looping, "minecraft:redstone")

        # Add the 54-slot rack to the looping jukebox.
        with_rack_name = f"{wood}_jukebox_with_rack"
        write_json(recipe_dir / f"{with_rack_name}.json", {
            "type": "minecraft:crafting_shaped",
            "category": "misc",
            "key": {
                "H": "minecraft:hopper",
                "C": "minecraft:chest",
                "D": "minecraft:dropper",
                "J": looping,
            },
            "pattern": ["HDH", "CJC"],
            "result": {"count": 1, "id": with_rack},
        })
        advancement(with_rack_name, with_rack, "minecraft:dropper")

    # A vanilla jukebox can be looped directly into the oak variant.
    write_json(recipe_dir / "oak_looping_jukebox_from_vanilla.json", {
        "type": "minecraft:crafting_shaped",
        "category": "misc",
        "key": {
            "R": "minecraft:redstone",
            "J": "minecraft:jukebox",
        },
        "pattern": ["RRR", "RJR", "RRR"],
        "result": {"count": 1, "id": f"{MOD_ID}:oak_looping_jukebox"},
    })
    advancement("oak_looping_jukebox_from_vanilla", f"{MOD_ID}:oak_looping_jukebox", "minecraft:jukebox")


def generate_tags() -> None:
    all_blocks = [f"{MOD_ID}:{wood}_{family}" for wood, _, _, _, _ in WOODS for family, _ in FAMILIES]
    write_json(DATA / MOD_ID / "tags/block/jukeboxes.json", {"values": all_blocks})
    write_json(DATA / MOD_ID / "tags/item/jukeboxes.json", {"values": all_blocks})
    write_json(DATA / "minecraft/tags/block/mineable/axe.json", {"values": all_blocks})


def generate_loot_tables() -> None:
    loot_dir = DATA / MOD_ID / "loot_table/blocks"
    for wood, _, _, _, _ in WOODS:
        for family, _ in FAMILIES:
            ident = block_id(wood, family)
            write_json(loot_dir / f"{ident}.json", {
                "type": "minecraft:block",
                "pools": [
                    {
                        "condition": {"type": "minecraft:survives_explosion"},
                        "entries": [
                            {
                                "type": "minecraft:item",
                                "name": f"{MOD_ID}:{ident}",
                            }
                        ],
                        "rolls": 1,
                    }
                ],
                "random_sequence": f"{MOD_ID}:blocks/{ident}",
            })


def generate_lang() -> None:
    lang = {
        "container.better_jukebox.jukebox_with_rack": "Jukebox with a Rack",
        "tooltip.better_jukebox.looping": "Repeats the current music disc",
        "tooltip.better_jukebox.rack": "Holds up to 54 music discs",
        "tooltip.better_jukebox.rack_open": "Use to open the rack; sneak-use to skip",
        "tooltip.better_jukebox.redstone_stop": "A redstone signal stops playback",
        "tag.item.better_jukebox.jukeboxes": "Jukeboxes",
        "tag.block.better_jukebox.jukeboxes": "Jukeboxes",
    }
    for wood, display, _, _, _ in WOODS:
        lang[f"block.{MOD_ID}.{wood}_jukebox"] = f"{display} Jukebox"
        lang[f"block.{MOD_ID}.{wood}_looping_jukebox"] = f"{display} Looping Jukebox"
        lang[f"block.{MOD_ID}.{wood}_jukebox_with_rack"] = f"{display} Jukebox with a Rack"
    write_json(ASSETS / "lang/en_us.json", lang)


def main() -> None:
    generate_textures()
    generate_models()
    generate_recipes()
    generate_tags()
    generate_loot_tables()
    generate_lang()
    print("Generated Better Jukeboxes assets.")


if __name__ == "__main__":
    main()
