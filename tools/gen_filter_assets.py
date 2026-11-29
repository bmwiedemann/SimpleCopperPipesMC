#!/usr/bin/env python3
"""Generates the hand-maintained assets and data for joined fittings and copper filters.

Run from the repository root:  python3 tools/gen_filter_assets.py
Needs Pillow for the filter textures (derived from the fitting textures).
"""
import json
import os

from PIL import Image

NS = "simple_copper_pipes"
ASSETS = f"src/main/resources/assets/{NS}"
DATA = f"src/main/generated/data/{NS}"
STAGES = ["", "exposed_", "weathered_", "oxidized_"]
WAX = ["", "waxed_"]

# model rotation that turns a north pointing part towards each side
ROTATIONS = {
    "north": {},
    "east": {"y": 90},
    "south": {"y": 180},
    "west": {"y": 270},
    "up": {"x": 270},
    "down": {"x": 90},
}


def write_json(path, data):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, "w") as f:
        json.dump(data, f, indent=2)
        f.write("\n")


def block(path):
    return f"{NS}:block/{path}"


def blockstate(body_model, connector_model):
    parts = [{"apply": {"model": block(body_model)}}]
    for side, rotation in ROTATIONS.items():
        parts.append({"when": {side: "true"}, "apply": {"model": block(connector_model), **rotation}})
    return {"multipart": parts}


def models():
    # The flange that joins a fitting to its neighbour, pointing north.
    write_json(f"{ASSETS}/models/block/template_fitting_connector.json", {
        "parent": "block/block",
        "elements": [{
            "name": "flange",
            "from": [3, 3, 0],
            "to": [13, 13, 2.5],
            "faces": {
                "north": {"uv": [2, 0, 12, 10], "texture": "#front", "cullface": "north"},
                "east": {"uv": [0, 0, 2.5, 10], "texture": "#front"},
                "west": {"uv": [2.5, 0, 0, 10], "texture": "#front"},
                "up": {"uv": [2.5, 0, 0, 10], "rotation": 90, "texture": "#front"},
                "down": {"uv": [0, 0, 2.5, 10], "rotation": 90, "texture": "#front"},
            },
        }],
    })
    for stage in STAGES:
        write_json(f"{ASSETS}/models/block/{stage}copper_fitting_connector.json", {
            "parent": block("template_fitting_connector"),
            "textures": {
                "particle": block(f"{stage}copper_fitting"),
                "front": block(f"{stage}copper_pipe_front"),
            },
        })
        write_json(f"{ASSETS}/models/block/{stage}copper_filter.json", {
            "parent": block("template_fitting"),
            "textures": {
                "particle": block(f"{stage}copper_filter"),
                "texture": block(f"{stage}copper_filter"),
            },
        })
        for wax in WAX:
            write_json(f"{ASSETS}/blockstates/{wax}{stage}copper_fitting.json",
                       blockstate(f"{stage}copper_fitting", f"{stage}copper_fitting_connector"))
            write_json(f"{ASSETS}/blockstates/{wax}{stage}copper_filter.json",
                       blockstate(f"{stage}copper_filter", f"{stage}copper_fitting_connector"))
            write_json(f"{ASSETS}/models/item/{wax}{stage}copper_filter.json",
                       {"parent": block(f"{stage}copper_filter")})


def shade(pixel, factor):
    r, g, b, a = pixel
    return (min(255, int(r * factor)), min(255, int(g * factor)), min(255, int(b * factor)), a)


def textures():
    # A filter is a fitting with a grille: three slits across the plate.
    for stage in STAGES:
        image = Image.open(f"{ASSETS}/textures/block/{stage}copper_fitting.png").convert("RGBA")
        source = image.copy()
        for y in (5, 7, 9):
            for x in range(5, 11):
                image.putpixel((x, y), shade(source.getpixel((x, y)), 0.45))
                image.putpixel((x, y + 1), shade(source.getpixel((x, y + 1)), 1.12))
        image.save(f"{ASSETS}/textures/block/{stage}copper_filter.png")


def recipe_advancement(recipe, item):
    name = item.split(":")[1]
    return {
        "parent": "minecraft:recipes/root",
        "criteria": {
            f"has_{name}": {
                "conditions": {"items": [{"items": [item]}]},
                "trigger": "minecraft:inventory_changed",
            },
            "has_the_recipe": {
                "conditions": {"recipe": f"{NS}:{recipe}"},
                "trigger": "minecraft:recipe_unlocked",
            },
        },
        "requirements": [[f"has_{name}", "has_the_recipe"]],
        "rewards": {"recipes": [f"{NS}:{recipe}"]},
        "sends_telemetry_event": False,
    }


def data():
    filters = [f"{wax}{stage}copper_filter" for wax in WAX for stage in STAGES]
    for name in filters:
        write_json(f"{DATA}/loot_tables/blocks/{name}.json", {
            "type": "minecraft:block",
            "pools": [{
                "bonus_rolls": 0.0,
                "conditions": [{"condition": "minecraft:survives_explosion"}],
                "entries": [{"type": "minecraft:item", "name": f"{NS}:{name}"}],
                "rolls": 1.0,
            }],
        })

    write_json(f"{DATA}/recipes/copper_filter.json", {
        "type": "minecraft:crafting_shapeless",
        "category": "redstone",
        "ingredients": [{"item": f"{NS}:copper_fitting"}, {"item": "minecraft:iron_bars"}],
        "result": {"item": f"{NS}:copper_filter"},
    })
    write_json(f"{DATA}/advancements/recipes/redstone/copper_filter.json",
               recipe_advancement("copper_filter", f"{NS}:copper_fitting"))
    for stage in STAGES:
        write_json(f"{DATA}/recipes/waxed_{stage}copper_filter.json", {
            "type": "minecraft:crafting_shapeless",
            "category": "redstone",
            "ingredients": [{"item": f"{NS}:{stage}copper_filter"}, {"item": "minecraft:honeycomb"}],
            "result": {"item": f"{NS}:waxed_{stage}copper_filter"},
        })
        write_json(f"{DATA}/advancements/recipes/redstone/waxed_{stage}copper_filter.json",
                   recipe_advancement(f"waxed_{stage}copper_filter", f"{NS}:{stage}copper_filter"))

    # Filters are fittings: mined, wrenched and waxed alike.
    ids = [f"{NS}:{name}" for name in filters]
    for path in (f"{DATA}/tags/blocks/copper_fittings.json", f"{DATA}/tags/items/copper_fittings.json"):
        add_to_tag(path, ids)
    add_to_tag(f"{DATA}/tags/blocks/waxed.json", [i for i in ids if ":waxed_" in i])


def add_to_tag(path, ids):
    with open(path) as f:
        tag = json.load(f)
    for value in ids:
        if value not in tag["values"]:
            tag["values"].append(value)
    write_json(path, tag)


if __name__ == "__main__":
    textures()
    models()
    data()
