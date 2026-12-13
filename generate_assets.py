import os

os.makedirs("src/main/resources/assets/modern_warfare_core/models/item", exist_ok=True)
os.makedirs("src/main/resources/assets/modern_warfare_core/models/block", exist_ok=True)
os.makedirs("src/main/resources/assets/modern_warfare_core/blockstates", exist_ok=True)
os.makedirs("src/main/resources/assets/modern_warfare_core/textures/item", exist_ok=True)
os.makedirs("src/main/resources/assets/modern_warfare_core/textures/block", exist_ok=True)
os.makedirs("src/main/resources/assets/modern_warfare_core/textures/entity", exist_ok=True)

# Item models
item_models = {
    "cruise_missile": "item/generated",
    "ballistic_missile": "item/generated",
    "shahed_drone": "item/generated",
    "target_designator": "item/generated",
    "cruise_launcher": "modern_warfare_core:block/cruise_missile_launcher",
    "shahed_launcher": "modern_warfare_core:block/shahed_launcher",
    "ballistic_launcher": "modern_warfare_core:block/ballistic_missile_launcher"
}

for name, parent in item_models.items():
    path = f"src/main/resources/assets/modern_warfare_core/models/item/{name}.json"
    if not os.path.exists(path):
        if "launcher" in name:
            content = f"{{\n  \"parent\": \"{parent}\"\n}}"
        else:
            content = f"{{\n  \"parent\": \"{parent}\",\n  \"textures\": {{\n    \"layer0\": \"modern_warfare_core:item/{name}\"\n  }}\n}}"
        with open(path, "w", encoding="utf-8") as f:
            f.write(content)

# Block models
block_models = ["cruise_missile_launcher", "shahed_launcher", "ballistic_missile_launcher"]
for name in block_models:
    path = f"src/main/resources/assets/modern_warfare_core/models/block/{name}.json"
    if not os.path.exists(path):
        content = f"{{\n  \"parent\": \"block/cube_all\",\n  \"textures\": {{\n    \"all\": \"modern_warfare_core:block/{name}\"\n  }}\n}}"
        with open(path, "w", encoding="utf-8") as f:
            f.write(content)

# Blockstates (matched to registered block IDs)
blockstate_to_model = {
    "cruise_launcher": "cruise_missile_launcher",
    "shahed_launcher": "shahed_launcher",
    "ballistic_launcher": "ballistic_missile_launcher"
}
for block_id, model_name in blockstate_to_model.items():
    path = f"src/main/resources/assets/modern_warfare_core/blockstates/{block_id}.json"
    if not os.path.exists(path):
        content = f"{{\n  \"variants\": {{\n    \"\": {{\n      \"model\": \"modern_warfare_core:block/{model_name}\"\n    }}\n  }}\n}}"
        with open(path, "w", encoding="utf-8") as f:
            f.write(content)

# 16x16 PNG placeholder generator (using tiny base64 1x1 or 16x16 transparent/colored PNG)
# A valid minimal 16x16 PNG in base64 (solid gray pixel)
import base64
minimal_png_b64 = b"iVBORw0KGgoAAAANSUhEUgAAABAAAAAQCAYAAAAf8/9hAAAALUlEQVQ4T2NkoBAwUqifYRjP8J9hDMPEo4EwGqYTRgZGBgYGBpANwAihCQAALo8D/3Z8/k8AAAAASUVORK5CYII="

textures = [
    "src/main/resources/assets/modern_warfare_core/textures/item/cruise_missile.png",
    "src/main/resources/assets/modern_warfare_core/textures/item/ballistic_missile.png",
    "src/main/resources/assets/modern_warfare_core/textures/item/shahed_drone.png",
    "src/main/resources/assets/modern_warfare_core/textures/item/target_designator.png",
    "src/main/resources/assets/modern_warfare_core/textures/item/cruise_missile_launcher.png",
    "src/main/resources/assets/modern_warfare_core/textures/item/cruise_launcher.png",
    "src/main/resources/assets/modern_warfare_core/textures/item/shahed_launcher.png",
    "src/main/resources/assets/modern_warfare_core/textures/item/ballistic_missile_launcher.png",
    "src/main/resources/assets/modern_warfare_core/textures/item/ballistic_launcher.png",
    "src/main/resources/assets/modern_warfare_core/textures/block/cruise_missile_launcher.png",
    "src/main/resources/assets/modern_warfare_core/textures/block/shahed_launcher.png",
    "src/main/resources/assets/modern_warfare_core/textures/block/ballistic_missile_launcher.png",
    "src/main/resources/assets/modern_warfare_core/textures/entity/shahed.png"
]

for tpath in textures:
    if not os.path.exists(tpath):
        os.makedirs(os.path.dirname(tpath), exist_ok=True)
        with open(tpath, "wb") as f:
            f.write(base64.b64decode(minimal_png_b64))

print("Assets and models generated successfully!")

# Sci-fi Blockbench source assets. These files can be opened directly in Blockbench.
import json
import uuid

os.makedirs("military_models", exist_ok=True)

def cube(name, from_pos, to_pos, texture=0, color=0):
    return {
        "name": name,
        "box_uv": True,
        "render_order": "default",
        "export": True,
        "from": list(from_pos),
        "to": list(to_pos),
        "origin": [0, 8, 0],
        "faces": {
            "north": {"uv": [0, 0, 0, 0], "texture": texture},
            "east": {"uv": [0, 0, 0, 0], "texture": texture},
            "south": {"uv": [0, 0, 0, 0], "texture": texture},
            "west": {"uv": [0, 0, 0, 0], "texture": texture},
            "up": {"uv": [0, 0, 0, 0], "texture": texture},
            "down": {"uv": [0, 0, 0, 0], "texture": texture},
        },
        "type": "cube",
        "uuid": str(uuid.uuid4()),
    }

def write_bbmodel(filename, name, elements, resolution=(64, 64)):
    model = {
        "meta": {"format_version": "5.0", "model_format": "bedrock"},
        "name": name,
        "model_identifier": "geometry." + name,
        "visible_box": [3, 3, 1],
        "resolution": {"width": resolution[0], "height": resolution[1]},
        "elements": elements,
        "groups": [],
        "outliner": [element["uuid"] for element in elements],
        "textures": [{
            "name": name + "_texture.png",
            "path": "",
            "namespace": "",
            "id": "0",
            "width": resolution[0],
            "height": resolution[1],
            "uv_width": resolution[0],
            "uv_height": resolution[1],
            "file_format": "png",
            "render_mode": "default",
            "visible": True,
            "internal": True,
            "saved": False,
            "uuid": str(uuid.uuid4()),
            "source": ""
        }],
    }
    with open(filename, "w", encoding="utf-8") as f:
        json.dump(model, f, ensure_ascii=False, separators=(",", ":"))

write_bbmodel("military_models/fpv_drone.bbmodel", "fpv_drone_sci_fi", [
    cube("carbon_center", (-3, 7, -5), (3, 9, 5), 0),
    cube("battery_pack", (-2.5, 9, -3), (2.5, 12, 3), 0),
    cube("battery_strap", (-2.7, 10.2, -0.5), (2.7, 10.7, 0.5), 0),
    cube("antenna", (-0.25, 12, 1), (0.25, 15, 1.5), 0),
    cube("camera_housing", (-1.5, 8, -7), (1.5, 11, -5), 0),
    cube("camera_lens", (-0.6, 9, -7.6), (0.6, 10.2, -7), 0),
    cube("warhead", (-1.5, 4.5, -6), (1.5, 7.5, 4), 0),
    cube("warhead_nose", (-1, 5.1, -9), (1, 6.9, -6), 0),
    cube("arm_fl", (2, 7.5, -5), (7, 8.5, -4), 0),
    cube("arm_fr", (-7, 7.5, -5), (-2, 8.5, -4), 0),
    cube("arm_rl", (2, 7.5, 4), (7, 8.5, 5), 0),
    cube("arm_rr", (-7, 7.5, 4), (-2, 8.5, 5), 0),
    cube("motor_fl", (5, 8, -6), (9, 11, -2), 0),
    cube("motor_fr", (-9, 8, -6), (-5, 11, -2), 0),
    cube("motor_rl", (5, 8, 2), (9, 11, 6), 0),
    cube("motor_rr", (-9, 8, 2), (-5, 11, 6), 0),
])

write_bbmodel("military_models/cruise_missile.bbmodel", "cruise_missile_sci_fi", [
    cube("fuselage", (-2.5, 5.5, -14), (2.5, 10.5, 14), 0),
    cube("nose", (-1.8, 6.2, -18), (1.8, 9.8, -14), 0),
    cube("sensor_dome", (-0.8, 10.2, -10), (0.8, 11, -7.5), 0),
    cube("ramjet_intake", (-1.4, 3.8, -3), (1.4, 5.5, 5), 0),
    cube("wing_left", (2.2, 7.2, -3), (10.5, 8.2, 4), 0),
    cube("wing_right", (-10.5, 7.2, -3), (-2.2, 8.2, 4), 0),
    cube("tail_top", (-0.6, 10.5, 8), (0.6, 14, 13), 0),
    cube("tail_left", (2.2, 7.2, 8), (6, 8.2, 13), 0),
    cube("tail_right", (-6, 7.2, 8), (-2.2, 8.2, 13), 0),
    cube("exhaust", (-1.8, 6.2, 14), (1.8, 9.8, 16), 0),
])

write_bbmodel("military_models/ballistic_missile.bbmodel", "ballistic_missile_sci_fi", [
    cube("booster", (-3.5, 4.5, -12), (3.5, 11.5, 11), 0),
    cube("second_stage", (-3, 5, 11), (3, 11, 17), 0),
    cube("warhead", (-2.2, 6, 17), (2.2, 10, 21), 0),
    cube("nose", (-1.1, 7, 21), (1.1, 9, 24), 0),
    cube("sensor_band", (-3.8, 4.2, -9), (3.8, 11.8, -8), 0),
    cube("stage_ring", (-3.8, 4.2, 9), (3.8, 11.8, 10.5), 0),
    cube("fin_top", (-0.7, 11.5, 7), (0.7, 16, 13), 0),
    cube("fin_bottom", (-0.7, 0, 7), (0.7, 4.5, 13), 0),
    cube("fin_left", (3.5, 7.2, 7), (8, 8.8, 13), 0),
    cube("fin_right", (-8, 7.2, 7), (-3.5, 8.8, 13), 0),
    cube("nozzle", (-2.8, 5.2, -15), (2.8, 10.8, -12), 0),
])

write_bbmodel("military_models/shahed.bbmodel", "shahed_sci_fi", [
    cube("fuselage", (-2.2, 6, -12), (2.2, 10, 10), 0),
    cube("nose", (-1.5, 6.5, -16), (1.5, 9.5, -12), 0),
    cube("camera", (-0.8, 5.2, -13), (0.8, 6.4, -10), 0),
    cube("delta_left", (2, 7.2, -3), (11, 8.2, 8), 0),
    cube("delta_right", (-11, 7.2, -3), (-2, 8.2, 8), 0),
    cube("winglet_left", (10.5, 5.5, 2), (11.5, 9.5, 7), 0),
    cube("winglet_right", (-11.5, 5.5, 2), (-10.5, 9.5, 7), 0),
    cube("engine", (-2, 6, 10), (2, 10, 14), 0),
    cube("engine_cowl", (-2.5, 5.5, 13), (2.5, 10.5, 14.5), 0),
    cube("propeller_horizontal", (-5.5, 7.5, 14.3), (5.5, 8.5, 15.3), 0),
    cube("propeller_vertical", (-0.5, 3.5, 14.3), (0.5, 12.5, 15.3), 0),
])

write_bbmodel("military_models/launcher_truck.bbmodel", "launcher_truck_sci_fi", [
    cube("chassis", (-8, 3, -16), (8, 9, 12), 0),
    cube("armored_cabin", (-7.5, 9, 5), (7.5, 17, 16), 0),
    cube("windshield", (-5.5, 12, 16.1), (5.5, 15.5, 16.6), 0),
    cube("launch_frame", (-6, 9, -15), (6, 13, 7), 0),
    cube("missile_container_left", (-5.5, 13, -13), (-0.5, 17.5, 7), 0),
    cube("missile_container_right", (0.5, 13, -13), (5.5, 17.5, 7), 0),
    cube("sensor_mast", (-0.5, 17, 8), (0.5, 21, 9), 0),
    cube("sensor_head", (-2, 20, 7), (2, 22, 11), 0),
    cube("wheel_fl", (-9, 0, 8), (-7, 7, 14), 0),
    cube("wheel_fr", (7, 0, 8), (9, 7, 14), 0),
    cube("wheel_rl", (-9, 0, -11), (-7, 7, -5), 0),
    cube("wheel_rr", (7, 0, -11), (9, 7, -5), 0),
])

# High-resolution sci-fi texture sheets for custom Java entity models.
try:
    from PIL import Image, ImageDraw

    texture_dir = "src/main/resources/assets/modern_warfare_core/textures/entity"
    os.makedirs(texture_dir, exist_ok=True)

    entity_colors = {
        "fpv_drone": ((42, 47, 50), (95, 112, 118), (36, 214, 190)),
        "ballistic_missile": ((62, 67, 72), (172, 178, 181), (235, 76, 44)),
        "cruise_missile": ((46, 58, 64), (126, 145, 150), (74, 210, 180)),
        "shahed": ((82, 85, 71), (178, 180, 150), (45, 205, 178)),
        "guided_missile": ((54, 62, 66), (155, 166, 168), (255, 145, 54)),
        "interceptor_missile": ((47, 53, 58), (205, 211, 212), (82, 196, 255)),
        "air_defense_turret": ((52, 59, 62), (125, 137, 137), (67, 231, 193)),
    }

    for name, palette in entity_colors.items():
        image = Image.new("RGBA", (64, 64), palette[0] + (255,))
        draw = ImageDraw.Draw(image)
        for y in range(0, 64, 8):
            draw.rectangle((0, y, 63, y + 3), fill=palette[1] + (255,))
            draw.line((0, y + 4, 63, y + 4), fill=(20, 25, 28, 255), width=1)
        for x in range(4, 64, 16):
            draw.rectangle((x, 4, x + 5, 59), fill=palette[1] + (255,))
            draw.rectangle((x + 1, 8, x + 3, 55), fill=palette[0] + (255,))
        draw.rectangle((2, 2, 61, 61), outline=palette[2] + (255,), width=2)
        for cx, cy in ((12, 12), (52, 12), (12, 52), (52, 52)):
            draw.ellipse((cx - 2, cy - 2, cx + 2, cy + 2), fill=palette[2] + (255,))
        image.save(os.path.join(texture_dir, name + ".png"))
except ImportError:
    pass
