"""Smooth polygonal Wavefront .OBJ builders for real-world turrets, radar stations, artillery, and missile/drone launchers."""

from __future__ import annotations

import math
from typing import Dict

from generate_obj_models import MaterialDef, ObjBuilder, hex_rgb


def _military_mats(prefix: str, primary_hex: str = "#4b5a3c", dark_hex: str = "#22292d") -> list[MaterialDef]:
    return [
        MaterialDef(f"{prefix}_armor", hex_rgb(primary_hex), roughness=0.58, metalness=0.18),
        MaterialDef(f"{prefix}_armor_dark", hex_rgb("#35402b"), roughness=0.62, metalness=0.20),
        MaterialDef(f"{prefix}_steel", hex_rgb("#4d5964"), roughness=0.45, metalness=0.65),
        MaterialDef(f"{prefix}_dark", hex_rgb(dark_hex), roughness=0.48, metalness=0.68),
        MaterialDef(f"{prefix}_gunmetal", hex_rgb("#1c2227"), roughness=0.28, metalness=0.88),
        MaterialDef(f"{prefix}_chrome", hex_rgb("#cfd8e0"), roughness=0.16, metalness=0.95),
        MaterialDef(f"{prefix}_brass", hex_rgb("#c49d45"), roughness=0.34, metalness=0.82),
        MaterialDef(f"{prefix}_white", hex_rgb("#e2e7ec"), roughness=0.40, metalness=0.08),
        MaterialDef(f"{prefix}_tan", hex_rgb("#bfa982"), roughness=0.68, metalness=0.08),
        MaterialDef(f"{prefix}_hazard", hex_rgb("#dfa11f"), roughness=0.44, metalness=0.12),
        MaterialDef(f"{prefix}_optic", hex_rgb("#0d2c44"), roughness=0.06, metalness=0.35),
        MaterialDef(f"{prefix}_beacon", hex_rgb("#2ee87a"), roughness=0.20, metalness=0.05, emissive=hex_rgb("#1fc964")),
        MaterialDef(f"{prefix}_flash", hex_rgb("#ffd15c"), roughness=0.10, metalness=0.00, emissive=hex_rgb("#ff9820"), opacity=0.92),
    ]


# ==============================================================================
# 5. AN/TWQ-1 AVENGER SHORAD TURRET (Twin 4-Round Stinger SVML Pods + Cab)
# ==============================================================================
def build_air_defense_turret() -> ObjBuilder:
    mats = _military_mats("adt", "#48563c", "#1d2328")
    b = ObjBuilder("AN/TWQ-1 Avenger SHORAD System", "air_defense_turret.mtl", mats)

    # Pedestal ring + outrigger pad mounting base (flush at y = 0)
    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_cylinder((0, 0.0, 0), (0, 0.07, 0), 0.50, 0.47, segs=20, mat="adt_dark")
    b.add_cylinder((0, 0.07, 0), (0, 0.14, 0), 0.38, 0.38, segs=20, mat="adt_steel")
    b.add_bolt_ring((0, 0.07, 0), (0, 1, 0), 0.43, 10, 0.017, 0.018, "adt_chrome")
    b.add_cylinder((0, 0.14, 0), (0, 0.18, 0), 0.40, 0.40, segs=20, mat="adt_chrome")

    # Traversing Avenger gyro-stabilized turret pedestal + central armored gunner cabin
    b.set_group("turret", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.27, -0.02), (0.76, 0.18, 0.72), 0.04, mat="adt_armor_dark")
    # Central gunner turret cab with angled ballistic windshield & rear AC/avionics pack
    b.add_tapered_prism((0, 0.36, -0.02), (0.36, 0.56), (0, 0.74, -0.05), (0.30, 0.42), mat="adt_armor", bevel=0.025)
    # Tinted armored windshield panes on cab front
    b.add_box((0, 0.57, 0.215), (0.22, 0.16, 0.03), mat="adt_optic", rx=16.0)
    b.add_beveled_box((0, 0.48, -0.34), (0.44, 0.26, 0.18), 0.025, mat="adt_armor_dark")
    # Heavy horizontal yoke shaft carrying left & right SVML Stinger pods
    b.add_cylinder((-0.50, 0.58, 0.02), (0.50, 0.58, 0.02), 0.058, 0.058, segs=14, mat="adt_steel")
    for sx in (-0.23, 0.23):
        b.add_beveled_box((sx, 0.48, 0.02), (0.09, 0.28, 0.26), 0.02, mat="adt_armor")
        b.add_cylinder((sx - 0.06, 0.58, 0.02), (sx + 0.06, 0.58, 0.02), 0.072, 0.072, segs=12, mat="adt_chrome")
    # Avenger AN/VLR-1 FLIR + LRF optical ballpod mounted on left pod yoke arm (x = +0.26, y = 0.62, z = 0.24)
    b.add_beveled_box((0.26, 0.62, 0.20), (0.15, 0.15, 0.18), 0.025, mat="adt_dark")
    b.add_tube((0.29, 0.63, 0.27), (0.29, 0.63, 0.32), 0.042, 0.031, segs=12, mat="adt_gunmetal", inner_mat="adt_optic")
    b.add_cylinder((0.29, 0.63, 0.29), (0.29, 0.63, 0.308), 0.031, 0.031, segs=12, mat="adt_optic")
    b.add_tube((0.22, 0.63, 0.27), (0.22, 0.63, 0.31), 0.028, 0.019, segs=10, mat="adt_gunmetal", inner_mat="adt_optic")

    # Spinning IFF / Sentinel cueing radar crossbar atop rear turret mast
    radar_piv = (0.0, 0.74, -0.26)
    b.set_group("radar_dish", radar_piv)
    b.add_cylinder((0, 0.62, -0.26), (0, 0.92, -0.26), 0.036, 0.030, segs=12, mat="adt_steel")
    b.add_beveled_box((0, 0.96, -0.26), (0.64, 0.095, 0.08), 0.02, mat="adt_tan")
    b.add_box((0, 0.96, -0.215), (0.56, 0.055, 0.015), mat="adt_hazard")
    b.add_beveled_box((0, 0.95, -0.32), (0.16, 0.07, 0.08), 0.015, mat="adt_dark")

    # Elevating Twin Outer 4-Round Stinger SVML Pods (Split left & right of cab!)
    rack_piv = (0.0, 0.58, 0.02)
    b.set_group("rack", rack_piv)
    for sx in (-0.43, 0.43):
        # Armored box pod housing with longitudinal ribs & front/rear latches
        b.add_beveled_box((sx, 0.64, 0.04), (0.28, 0.27, 0.94), 0.025, mat="adt_armor")
        b.add_beveled_box((sx, 0.64, 0.04), (0.30, 0.055, 0.88), 0.012, mat="adt_armor_dark")
        b.add_box((sx, 0.64, 0.505), (0.23, 0.22, 0.022), mat="adt_dark")
        b.add_box((sx, 0.64, -0.425), (0.23, 0.22, 0.022), mat="adt_dark")
        # 2x2 cell bore rims per pod (4 cells left + 4 cells right)
        for ox in (-0.062, 0.062):
            for oy in (-0.058, 0.058):
                b.add_tube((sx + ox, 0.64 + oy, 0.49), (sx + ox, 0.64 + oy, 0.525), 0.048, 0.036, segs=12, mat="adt_steel", inner_mat="adt_gunmetal")
                b.add_tube((sx + ox, 0.64 + oy, -0.45), (sx + ox, 0.64 + oy, -0.415), 0.048, 0.035, segs=12, mat="adt_steel", inner_mat="adt_dark")

    # 4 primary animated FIM-92 Stinger missile noses in the upper/lower pod openings (missile_0..3)
    pod_coords = [(-0.492, 0.698), (0.492, 0.698), (-0.368, 0.582), (0.368, 0.582)]
    body_prof = [(0.0, 0.032), (0.18, 0.032), (0.24, 0.026), (0.28, 0.0)]
    for idx, (px, py) in enumerate(pod_coords):
        b.set_group(f"missile_{idx}", rack_piv)
        b.add_lathe((px, py, 0.34), (0, 0, 1), body_prof, segs=12, mat="adt_white", smooth=True)
        b.add_cylinder((px, py, 0.56), (px, py, 0.59), 0.028, 0.024, segs=10, mat="adt_optic")

    b.set_group("beacon", (0.0, 0.0, 0.0))
    b.add_sphere((0.14, 0.77, -0.18), 0.032, segs=10, rings=6, mat="adt_beacon")

    b.set_group("exhaust_flash", rack_piv)
    for sx in (-0.43, 0.43):
        b.add_cylinder((sx, 0.64, -0.45), (sx, 0.64, -1.02), 0.15, 0.02, segs=12, mat="adt_flash")
    return b


# ==============================================================================
# 6. FLAKPANZER GEPARD 1A2 (Twin 35mm Oerlikon KDA + Ku/S-Band Radars)
# ==============================================================================
def build_flak_turret() -> ObjBuilder:
    mats = _military_mats("flak", "#4f5b41", "#20252a")
    b = ObjBuilder("Flakpanzer Gepard 1A2 Dual 35mm", "flak_turret.mtl", mats)

    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_cylinder((0, 0.0, 0), (0, 0.06, 0), 0.54, 0.50, segs=24, mat="flak_dark")
    b.add_cylinder((0, 0.06, 0), (0, 0.13, 0), 0.44, 0.42, segs=24, mat="flak_steel")
    b.add_bolt_ring((0, 0.06, 0), (0, 1, 0), 0.48, 12, 0.018, 0.018, "flak_chrome")

    b.set_group("turret", (0.0, 0.0, 0.0))
    # Angular Leopard-derived Gepard turret hull using contoured lofted armor section
    b.add_tapered_prism((0, 0.14, 0.02), (0.76, 0.92), (0, 0.54, -0.02), (0.62, 0.74), mat="flak_armor", bevel=0.05)
    # Commander & gunner roof hatches + periscope optic blocks
    for hx in (-0.17, 0.17):
        b.add_cylinder((hx, 0.54, 0.10), (hx, 0.58, 0.10), 0.105, 0.10, segs=14, mat="flak_armor_dark")
        b.add_beveled_box((hx, 0.58, 0.24), (0.08, 0.06, 0.08), 0.01, mat="flak_optic")
    # 4-tube Wegmann smoke grenade dischargers on forward turret cheeks
    for sx in (-1.0, 1.0):
        for gi in range(2):
            b.add_cylinder((sx * 0.36, 0.32 + gi * 0.055, 0.28), (sx * 0.43, 0.35 + gi * 0.055, 0.38), 0.022, 0.022, segs=8, mat="flak_steel")
    # Rear generator/avionics turret bustle box
    b.add_beveled_box((0, 0.39, -0.49), (0.58, 0.33, 0.28), 0.035, mat="flak_armor_dark")
    # Heavy out-slung side gun-mount housings
    for sx in (-0.43, 0.43):
        b.add_beveled_box((sx, 0.40, 0.02), (0.16, 0.32, 0.36), 0.03, mat="flak_armor")
        b.add_cylinder((sx - 0.09, 0.42, 0.02), (sx + 0.09, 0.42, 0.02), 0.075, 0.075, segs=14, mat="flak_steel")
    # Front articulating Ku-band tracking radar arm + concave dish & nose radome
    b.add_beveled_box((0, 0.42, 0.40), (0.14, 0.16, 0.18), 0.02, mat="flak_steel")
    b.add_parabolic_dish((0, 0.42, 0.50), (0, 0, -1), 0.14, 0.06, 0.022, segs=16, front_mat="flak_white", back_mat="flak_dark")
    b.add_sphere((0, 0.42, 0.55), 0.055, segs=12, rings=8, mat="flak_white")

    # Elevating transverse trunnion cross-shaft
    gun_piv = (0.0, 0.42, 0.02)
    b.set_group("gun_cradle", gun_piv)
    b.add_cylinder((-0.55, 0.42, 0.02), (0.55, 0.42, 0.02), 0.062, 0.062, segs=14, mat="flak_steel")
    b.add_beveled_box((0, 0.42, 0.02), (0.98, 0.11, 0.15), 0.02, mat="flak_dark")

    # Separate external armored Oerlikon 35mm KDA cannon assemblies (left_barrel & right_barrel)
    for group_name, bx in (("left_barrel", 0.54), ("right_barrel", -0.54)):
        b.set_group(group_name, gun_piv)
        # Signature Gepard rectangular external cannon cradle & ammunition belt feed housing
        b.add_beveled_box((bx, 0.42, 0.06), (0.17, 0.19, 0.40), 0.025, mat="flak_armor")
        b.add_beveled_box((bx, 0.30, 0.02), (0.12, 0.14, 0.24), 0.015, mat="flak_armor_dark")
        # Ejection chute louver
        b.add_box((bx + (0.09 if bx > 0 else -0.09), 0.42, -0.04), (0.02, 0.09, 0.16), mat="flak_brass")
        # Fluted cooling jacket + tapered 90-caliber 35mm barrel
        b.add_cylinder((bx, 0.42, 0.26), (bx, 0.42, 0.68), 0.058, 0.049, segs=14, mat="flak_gunmetal")
        b.add_cylinder((bx, 0.42, 0.68), (bx, 0.42, 1.32), 0.042, 0.036, segs=14, mat="flak_gunmetal")
        # Dual Oerlikon barrel clamping rings
        for cz in (0.72, 1.24):
            b.add_cylinder((bx, 0.42, cz), (bx, 0.42, cz + 0.055), 0.050, 0.050, segs=14, mat="flak_steel")
        # Gepard 1A2 AHEAD muzzle velocity measuring coil unit + flash hider
        b.add_beveled_box((bx, 0.47, 1.36), (0.062, 0.055, 0.13), 0.01, mat="flak_steel")
        b.add_tube((bx, 0.42, 1.30), (bx, 0.42, 1.48), 0.052, 0.026, segs=14, mat="flak_chrome", inner_mat="flak_gunmetal")

    # Rotating rear S-band parabolic search radar bar (curved trough mesh bar!)
    radar_piv = (0.0, 0.56, -0.48)
    b.set_group("radar_dish", radar_piv)
    b.add_cylinder((0, 0.54, -0.48), (0, 0.80, -0.48), 0.046, 0.038, segs=12, mat="flak_steel")
    # Curved concave reflector wings
    b.add_beveled_box((0, 0.85, -0.48), (0.34, 0.13, 0.07), 0.02, mat="flak_white")
    b.add_beveled_box((0.25, 0.85, -0.45), (0.24, 0.12, 0.055), 0.015, mat="flak_white", ry=-18.0)
    b.add_beveled_box((-0.25, 0.85, -0.45), (0.24, 0.12, 0.055), 0.015, mat="flak_white", ry=18.0)
    b.add_box((0, 0.93, -0.48), (0.58, 0.026, 0.03), mat="flak_hazard")
    b.add_beveled_box((0, 0.84, -0.54), (0.18, 0.09, 0.09), 0.015, mat="flak_dark")

    b.set_group("beacon", (0.0, 0.0, 0.0))
    b.add_sphere((-0.24, 0.60, -0.22), 0.035, segs=10, rings=6, mat="flak_beacon")

    b.set_group("muzzle_flash", (0.0, 0.42, 1.48))
    for bx in (-0.54, 0.54):
        b.add_cylinder((bx, 0.42, 1.48), (bx, 0.42, 1.92), 0.11, 0.01, segs=10, mat="flak_flash")
    return b


# ==============================================================================
# 7. HENSOLDT TRML-4D AESA SURVEILLANCE RADAR STATION
# ==============================================================================
def build_radar_station() -> ObjBuilder:
    mats = _military_mats("rad", "#4d5a42", "#1e252a")
    b = ObjBuilder("Hensoldt TRML-4D AESA Radar", "radar_station.mtl", mats)

    # Armored diesel generator shelter & cooling manifold pedestal
    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.08, 0), (0.98, 0.16, 0.98), 0.04, mat="rad_dark")
    b.add_beveled_box((0, 0.30, 0), (0.78, 0.30, 0.82), 0.04, mat="rad_armor")
    for sx in (-0.405, 0.405):
        for kz in (-0.18, 0.0, 0.18):
            b.add_box((sx, 0.31, kz), (0.03, 0.18, 0.075), mat="rad_dark")
    # 4 heavy corner leveling outrigger pads
    for sx in (-0.45, 0.45):
        for sz in (-0.45, 0.45):
            b.add_cylinder((sx, 0.0, sz), (sx, 0.14, sz), 0.065, 0.052, segs=10, mat="rad_steel")
    b.add_cylinder((0, 0.45, 0), (0, 0.58, 0), 0.25, 0.23, segs=20, mat="rad_steel")
    b.add_cylinder((0, 0.58, 0), (0, 0.64, 0), 0.27, 0.27, segs=20, mat="rad_chrome")

    # Rotating TRML-4D AESA lattice masthead + canted GaN planar phased-array panel
    b.set_group("radar_dish", (0.0, 0.64, 0.0))
    b.add_beveled_box((0, 0.74, -0.02), (0.38, 0.20, 0.44), 0.03, mat="rad_armor")
    # 4-strut open steel elevation lattice mast supporting the AESA head
    for lx in (-0.11, 0.11):
        for lz in (-0.13, -0.01):
            b.add_cylinder((lx, 0.82, lz), (lx * 0.85, 1.18, lz - 0.02), 0.019, 0.016, segs=8, mat="rad_steel")
    b.add_cylinder((-0.11, 0.84, -0.13), (0.11, 1.16, -0.03), 0.014, 0.014, segs=6, mat="rad_dark")
    b.add_cylinder((0.11, 0.84, -0.13), (-0.11, 1.16, -0.03), 0.014, 0.014, segs=6, mat="rad_dark")

    # Signature wide rectangular C-band GaN planar array (canted 18 deg upward)
    b.add_beveled_box((0, 1.32, 0.04), (0.94, 0.56, 0.14), 0.028, mat="rad_armor", rx=-18.0)
    # Tan/white active radome aperture face with subtle gridded sub-module divisions
    b.add_box((0, 1.33, 0.11), (0.84, 0.45, 0.026), mat="rad_tan", rx=-18.0)
    for gx in (-0.28, 0.0, 0.28):
        b.add_box((gx, 1.33, 0.125), (0.014, 0.44, 0.012), mat="rad_dark", rx=-18.0)
    b.add_box((0, 1.33, 0.125), (0.83, 0.014, 0.012), mat="rad_dark", rx=-18.0)
    # Upper horizontal IFF interrogation antenna array bar
    b.add_beveled_box((0, 1.62, -0.06), (0.76, 0.075, 0.065), 0.015, mat="rad_white", rx=-18.0)
    b.add_box((0, 1.62, -0.025), (0.68, 0.04, 0.014), mat="rad_hazard", rx=-18.0)
    # Rear liquid-cooling heat-exchanger louvers & coolant hoses
    for kx in (-0.26, 0.0, 0.26):
        b.add_beveled_box((kx, 1.28, -0.09), (0.14, 0.36, 0.12), 0.016, mat="rad_dark", rx=-18.0)
    b.add_cylinder((-0.14, 0.84, -0.12), (-0.18, 1.16, -0.10), 0.020, 0.020, segs=8, mat="rad_chrome")
    b.add_cylinder((0.14, 0.84, -0.12), (0.18, 1.16, -0.10), 0.020, 0.020, segs=8, mat="rad_chrome")

    b.set_group("beacon", (0.0, 0.64, 0.0))
    b.add_sphere((0.0, 1.71, -0.08), 0.038, segs=10, rings=6, mat="rad_beacon")
    return b


# ==============================================================================
# 8. BAE SYSTEMS M777A2 155MM TITANIUM LIGHTWEIGHT HOWITZER
# ==============================================================================
def build_howitzer() -> ObjBuilder:
    mats = _military_mats("how", "#556146", "#23282c")
    b = ObjBuilder("BAE Systems 155mm M777A2 Howitzer", "howitzer.mtl", mats)

    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_cylinder((0, 0.0, 0), (0, 0.055, 0), 0.44, 0.40, segs=20, mat="how_dark")
    b.add_cylinder((0, 0.055, 0), (0, 0.095, 0), 0.34, 0.34, segs=20, mat="how_steel")

    b.set_group("turret", (0.0, 0.0, 0.0))
    # Lower cast-titanium firing pedestal + wheel axle beam
    b.add_cylinder((0, 0.095, 0), (0, 0.26, 0), 0.27, 0.24, segs=16, mat="how_armor")
    b.add_cylinder((-0.64, 0.28, 0.12), (0.64, 0.28, 0.12), 0.048, 0.048, segs=12, mat="how_steel")
    for wx in (-0.64, 0.64):
        b.add_tube((wx - 0.075, 0.28, 0.12), (wx + 0.075, 0.28, 0.12), 0.28, 0.15, segs=20, mat="how_dark", inner_mat="how_gunmetal")
        b.add_cylinder((wx - 0.06, 0.28, 0.12), (wx + 0.06, 0.28, 0.12), 0.15, 0.15, segs=14, mat="how_armor")
        # Lug bolts around wheel hubs
        b.add_bolt_ring((wx + (0.065 if wx > 0 else -0.065), 0.28, 0.12), (1 if wx > 0 else -1, 0, 0), 0.11, 6, 0.012, 0.012, "how_chrome")
    # Tall contoured titanium trunnion cheeks
    for sx in (-0.26, 0.26):
        b.add_tapered_prism((sx, 0.24, 0.02), (0.14, 0.34), (sx, 0.72, 0.0), (0.11, 0.22), mat="how_armor", bevel=0.02)
        b.add_cylinder((sx - 0.08, 0.66, 0.0), (sx + 0.08, 0.66, 0.0), 0.065, 0.065, segs=12, mat="how_chrome")
    # Characteristic M777 split rear titanium trails + broad spade earth-anchor blades resting on y = 0
    for sgn in (-1.0, 1.0):
        b.add_cylinder((sgn * 0.22, 0.26, -0.10), (sgn * 0.58, 0.10, -1.16), 0.062, 0.048, segs=10, mat="how_armor_dark")
        b.add_beveled_box((sgn * 0.60, 0.08, -1.20), (0.20, 0.16, 0.22), 0.02, mat="how_steel", ry=sgn * 14.0)
    # Forward twin hydraulic stabilizer outrigger arms + tow eye ring
    for sgn in (-1.0, 1.0):
        b.add_cylinder((sgn * 0.20, 0.22, 0.14), (sgn * 0.45, 0.075, 0.68), 0.046, 0.038, segs=10, mat="how_armor")
        b.add_beveled_box((sgn * 0.47, 0.05, 0.70), (0.14, 0.10, 0.14), 0.015, mat="how_steel")

    # Elevating cradle + nitrogen recuperators + DFCS digital gunner sight
    piv = (0.0, 0.66, 0.0)
    b.set_group("cradle", piv)
    b.add_cylinder((-0.24, 0.66, 0.0), (0.24, 0.66, 0.0), 0.06, 0.06, segs=12, mat="how_chrome")
    b.add_beveled_box((0, 0.66, -0.22), (0.28, 0.28, 0.48), 0.04, mat="how_armor")
    # Interrupted-screw breechblock rear lock
    b.add_beveled_box((0, 0.66, -0.49), (0.22, 0.22, 0.14), 0.025, mat="how_gunmetal")
    for rx in (-0.088, 0.088):
        b.add_cylinder((rx, 0.83, -0.28), (rx, 0.83, 0.48), 0.046, 0.042, segs=12, mat="how_chrome")
    # DFCS computer display unit + elbow sight on left/right of cradle
    b.add_beveled_box((0.24, 0.72, 0.04), (0.12, 0.16, 0.17), 0.02, mat="how_dark")
    b.add_box((0.24, 0.74, 0.125), (0.075, 0.085, 0.016), mat="how_optic")
    b.add_cylinder((-0.24, 0.74, 0.04), (-0.24, 0.90, 0.04), 0.028, 0.024, segs=10, mat="how_steel")

    # Sliding 155mm 39-caliber stepped barrel + bore collar + double-baffle M777 slotted muzzle brake
    b.set_group("barrel", piv)
    b.add_cylinder((0, 0.66, 0.0), (0, 0.66, 0.56), 0.098, 0.085, segs=18, mat="how_armor_dark")
    b.add_cylinder((0, 0.66, 0.56), (0, 0.66, 2.08), 0.074, 0.062, segs=18, mat="how_gunmetal")
    b.add_cylinder((0, 0.66, 1.48), (0, 0.66, 1.57), 0.084, 0.084, segs=16, mat="how_steel")
    # Characteristic M777 double-baffle muzzle brake plates (front & back baffles with open center vent!)
    b.add_tube((0, 0.66, 2.06), (0, 0.66, 2.38), 0.078, 0.046, segs=16, mat="how_gunmetal", inner_mat="how_dark")
    b.add_beveled_box((0, 0.66, 2.13), (0.24, 0.17, 0.06), 0.015, mat="how_gunmetal")
    b.add_beveled_box((0, 0.66, 2.24), (0.24, 0.17, 0.055), 0.015, mat="how_gunmetal")
    b.add_beveled_box((0, 0.66, 2.34), (0.22, 0.16, 0.05), 0.015, mat="how_steel")

    b.set_group("muzzle_flash", piv)
    b.add_cylinder((0, 0.66, 2.37), (0, 0.66, 3.08), 0.24, 0.03, segs=14, mat="how_flash")
    return b


# ==============================================================================
# 9. RK-360MC NEPTUNE USPU-360 / MRC TYPHON 4-CELL CRUISE TEL
# ==============================================================================
def build_cruise_launcher() -> ObjBuilder:
    mats = _military_mats("crl", "#42533e", "#1b2226")
    b = ObjBuilder("USPU-360 Neptune / Typhon 4-Cell TEL", "cruise_launcher.mtl", mats)

    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.09, 0), (1.42, 0.18, 1.42), 0.05, mat="crl_dark")
    b.add_cylinder((0, 0.18, 0), (0, 0.26, 0), 0.54, 0.54, segs=24, mat="crl_steel")
    for sx, sz in [(-0.62, -0.62), (0.62, -0.62), (-0.62, 0.62), (0.62, 0.62)]:
        b.add_cylinder((sx, 0.0, sz), (sx, 0.16, sz), 0.095, 0.072, segs=12, mat="crl_steel")
        b.add_cylinder((sx, 0.0, sz), (sx, 0.035, sz), 0.125, 0.105, segs=12, mat="crl_dark")

    b.set_group("turret", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.36, -0.06), (1.08, 0.20, 1.16), 0.04, mat="crl_armor")
    b.add_beveled_box((0, 0.42, -0.52), (0.86, 0.30, 0.24), 0.03, mat="crl_armor_dark")
    for sx in (-0.52, 0.52):
        b.add_tapered_prism((sx, 0.36, -0.26), (0.12, 0.32), (sx, 0.64, -0.30), (0.10, 0.22), mat="crl_steel", bevel=0.015)

    # Spinning enclosed SATCOM dome on rear right mast
    sat_piv = (0.48, 0.58, -0.50)
    b.set_group("satcom_dish", sat_piv)
    b.add_cylinder((0.48, 0.55, -0.50), (0.48, 0.72, -0.50), 0.035, 0.028, segs=10, mat="crl_steel")
    b.add_parabolic_dish((0.48, 0.80, -0.47), (0, 0.28, 0.96), 0.17, 0.065, 0.02, segs=16, front_mat="crl_white", back_mat="crl_armor")

    # Telescoping elevation hydraulics
    b.set_group("hydraulic_sleeve", (0.0, 0.44, 0.22))
    for sx in (-0.28, 0.28):
        b.add_cylinder((sx, 0.44, 0.22), (sx, 0.62, 0.22), 0.045, 0.042, segs=12, mat="crl_dark")
    b.set_group("hydraulic_piston", (0.0, 0.44, 0.22))
    for sx in (-0.28, 0.28):
        b.add_cylinder((sx, 0.52, 0.22), (sx, 0.76, 0.22), 0.028, 0.028, segs=12, mat="crl_chrome")

    # Elevating 2x2 ribbed TPK-360 Transport-Launch Container bank
    rack_piv = (0.0, 0.60, -0.32)
    b.set_group("rack", rack_piv)
    b.add_beveled_box((0, 0.56, 0.02), (0.90, 0.08, 1.30), 0.02, mat="crl_steel")
    cell_coords = [(-0.24, 0.98), (0.24, 0.98), (-0.24, 0.68), (0.24, 0.68)]
    front_z, rear_z = 0.78, -0.78
    for px, py in cell_coords:
        b.add_beveled_box((px, py, 0.0), (0.36, 0.26, 1.56), 0.026, mat="crl_armor")
        # Longitudinal stiffening flutes along TPK-360 canister walls
        b.add_box((px, py + 0.132, 0.0), (0.14, 0.015, 1.44), mat="crl_armor_dark")
        b.add_box((px, py, front_z - 0.015), (0.28, 0.18, 0.03), mat="crl_dark")
        b.add_tube((px, py, rear_z - 0.055), (px, py, rear_z + 0.01), 0.105, 0.075, segs=14, mat="crl_steel", inner_mat="crl_dark")
    # Heavy welded structural clamp frames tying the 4 canisters together
    for cz in (-0.42, 0.02, 0.46):
        b.add_beveled_box((0, 0.83, cz), (0.96, 0.60, 0.10), 0.02, mat="crl_steel")

    # 4 top-hinged blast hatches (hatch_0..3) & RK-360 cruise missile noses (missile_0..3)
    cone = [(0.0, 0.075), (0.14, 0.075), (0.26, 0.052), (0.36, 0.0)]
    for i, (px, py) in enumerate(cell_coords):
        b.set_group(f"hatch_{i}", (px, py + 0.12, front_z + 0.02))
        b.add_beveled_box((px, py, front_z + 0.028), (0.32, 0.22, 0.032), 0.01, mat="crl_armor_dark")
        b.set_group(f"missile_{i}", rack_piv)
        b.add_lathe((px, py, front_z - 0.24), (0, 0, 1), cone, segs=14, mat="crl_white", smooth=True)
        b.add_cylinder((px, py, front_z - 0.06), (px, py, front_z - 0.03), 0.078, 0.078, segs=14, mat="crl_hazard", cap0=False, cap1=False)

    b.set_group("beacon", (0.0, 0.0, 0.0))
    b.add_sphere((-0.48, 0.58, -0.46), 0.036, segs=10, rings=6, mat="crl_beacon")

    b.set_group("exhaust_flash", rack_piv)
    b.add_cylinder((0, 0.83, rear_z - 0.05), (0, 0.83, rear_z - 0.95), 0.30, 0.04, segs=16, mat="crl_flash")
    return b


# ==============================================================================
# 10. 9P78-1 ISKANDER-M / SAPSAN-2 TWIN BALLISTIC TEL
# ==============================================================================
def build_ballistic_launcher() -> ObjBuilder:
    mats = _military_mats("bal", "#49543e", "#191e23")
    b = ObjBuilder("9P78-1 Iskander / Sapsan-2 Twin TEL", "ballistic_launcher.mtl", mats)

    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.10, 0), (1.56, 0.20, 1.56), 0.055, mat="bal_dark")
    b.add_cylinder((0, 0.20, 0), (0, 0.28, 0), 0.62, 0.62, segs=24, mat="bal_steel")
    for sx, sz in [(-0.70, -0.70), (0.70, -0.70), (-0.70, 0.70), (0.70, 0.70)]:
        b.add_cylinder((sx, 0.0, sz), (sx, 0.20, sz), 0.10, 0.08, segs=10, mat="bal_chrome")

    b.set_group("turret", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.40, -0.06), (1.24, 0.24, 1.38), 0.045, mat="bal_armor")
    b.add_beveled_box((0, 0.50, -0.60), (1.02, 0.36, 0.30), 0.04, mat="bal_armor_dark")
    for sx in (-0.56, 0.56):
        b.add_tapered_prism((sx, 0.44, -0.44), (0.14, 0.36), (sx, 0.78, -0.48), (0.12, 0.24), mat="bal_steel", bevel=0.02)

    # Rear unfolding armored blast deflector apron
    def_piv = (0.0, 0.42, -0.76)
    b.set_group("blast_deflector", def_piv)
    b.add_beveled_box((0, 0.26, -0.80), (1.08, 0.28, 0.09), 0.02, mat="bal_steel", rx=14.0)

    b.set_group("hydraulic_sleeve", (0.0, 0.48, 0.24))
    for sx in (-0.34, 0.34):
        b.add_cylinder((sx, 0.48, 0.24), (sx, 0.72, 0.24), 0.058, 0.052, segs=12, mat="bal_dark")
    b.set_group("hydraulic_piston", (0.0, 0.48, 0.24))
    for sx in (-0.34, 0.34):
        b.add_cylinder((sx, 0.60, 0.24), (sx, 0.90, 0.24), 0.036, 0.036, segs=12, mat="bal_chrome")

    # Twin open-cradle & clamshell launch bays holding real tactical ballistic missiles
    erect_piv = (0.0, 0.68, -0.46)
    b.set_group("rack", erect_piv)
    b.add_beveled_box((0, 0.68, -0.10), (1.12, 0.14, 1.38), 0.025, mat="bal_steel")
    tube_xs = (-0.28, 0.28)
    tz0, tz1 = -0.74, 1.02
    for px in tube_xs:
        # Heavy open lower launch rail trough + half-shroud armor cradle
        b.add_beveled_box((px, 0.78, 0.12), (0.42, 0.12, 1.66), 0.02, mat="bal_armor_dark")
        # 3 heavy forged clamping collar saddles around the missile body
        for rz in (-0.40, 0.12, 0.64):
            b.add_tube((px, 0.94, rz), (px, 0.94, rz + 0.09), 0.245, 0.205, segs=18, mat="bal_steel", inner_mat="bal_dark")
        # Rear shrouded blast nozzle ring
        b.add_tube((px, 0.94, tz0 - 0.06), (px, 0.94, tz0 + 0.02), 0.22, 0.17, segs=18, mat="bal_steel", inner_mat="bal_dark")
        # Forward armored guide ring
        b.add_tube((px, 0.94, tz1 - 0.04), (px, 0.94, tz1 + 0.02), 0.235, 0.19, segs=18, mat="bal_armor_dark", inner_mat="bal_dark")

    # Exposed missile fuselages & alternate sleek warheads inside twin cradles (missile_0..1, sleek_0..1)
    bal_prof = [(0.0, 0.165), (1.18, 0.165), (1.36, 0.155), (1.56, 0.092), (1.72, 0.0)]
    sleek_prof = [(0.0, 0.135), (1.16, 0.135), (1.38, 0.115), (1.60, 0.048), (1.78, 0.0)]
    for i, px in enumerate(tube_xs):
        b.set_group(f"cap_{i}", (px, 1.16, tz1 + 0.03))
        b.add_cylinder((px, 0.94, tz1 + 0.015), (px, 0.94, tz1 + 0.055), 0.235, 0.195, segs=16, mat="bal_armor_dark")

        b.set_group(f"missile_{i}", erect_piv)
        b.add_lathe((px, 0.94, tz0 + 0.02), (0, 0, 1), bal_prof, segs=16, mat="bal_armor", smooth=True)
        # Dorsal umbilical cable raceway along missile spine
        b.add_box((px, 1.11, 0.0), (0.045, 0.03, 1.15), mat="bal_steel")
        b.add_cylinder((px, 0.94, tz1 - 0.22), (px, 0.94, tz1 - 0.16), 0.167, 0.167, segs=16, mat="bal_hazard", cap0=False, cap1=False)
        for ang in (45.0, 135.0, 225.0, 315.0):
            b.add_fin((px, 0.94, tz0 + 0.14), 0.21, 0.20, 0.09, 0.014, sweep_z=-0.05, tilt_x_deg=ang - 90.0, mat="bal_dark")

        b.set_group(f"sleek_{i}", erect_piv)
        b.add_lathe((px, 0.94, tz0 + 0.02), (0, 0, 1), sleek_prof, segs=16, mat="bal_dark", smooth=True)
        b.add_cylinder((px, 0.94, tz1 - 0.18), (px, 0.94, tz1 - 0.12), 0.122, 0.122, segs=16, mat="bal_chrome", cap0=False, cap1=False)
        for ang in (45.0, 135.0, 225.0, 315.0):
            b.add_fin((px, 0.94, tz0 + 0.14), 0.19, 0.18, 0.08, 0.012, sweep_z=-0.05, tilt_x_deg=ang - 90.0, mat="bal_steel")

    b.set_group("beacon", (0.0, 0.0, 0.0))
    for sx in (-0.50, 0.50):
        b.add_sphere((sx, 0.72, -0.60), 0.038, segs=10, rings=6, mat="bal_beacon")

    b.set_group("exhaust_flash", erect_piv)
    b.add_cylinder((0, 0.94, tz0 - 0.05), (0, 0.94, tz0 - 1.15), 0.38, 0.04, segs=16, mat="bal_flash")
    return b


# ==============================================================================
# 11. 4-RAIL SHAHED-136 CONTAINERIZED LAUNCH TRUSS
# ==============================================================================
def build_shahed_launcher() -> ObjBuilder:
    mats = _military_mats("shl", "#4e563f", "#1e2326")
    b = ObjBuilder("4-Rail Shahed-136 / OWA Launch Frame", "shahed_launcher.mtl", mats)

    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.08, 0), (1.36, 0.16, 1.36), 0.045, mat="shl_dark")
    b.add_cylinder((0, 0.16, 0), (0, 0.22, 0), 0.48, 0.48, segs=20, mat="shl_steel")

    b.set_group("turret", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.32, 0.0), (0.98, 0.18, 1.06), 0.035, mat="shl_armor")
    b.add_beveled_box((0, 0.44, -0.42), (0.64, 0.24, 0.26), 0.03, mat="shl_armor_dark")
    for sx in (-0.42, 0.42):
        b.add_tapered_prism((sx, 0.32, -0.26), (0.10, 0.26), (sx, 0.58, -0.30), (0.09, 0.18), mat="shl_steel", bevel=0.015)

    rack_piv = (0.0, 0.56, -0.30)
    b.set_group("rack", rack_piv)
    rail_coords = [(-0.34, 0.88), (0.34, 0.88), (-0.34, 0.58), (0.34, 0.58)]
    # Open tubular steel launch truss frame + corner posts + diagonal bracing
    for bz in (-0.56, 0.04, 0.64):
        b.add_beveled_box((0, 0.54, bz), (0.88, 0.055, 0.06), 0.012, mat="shl_steel")
        b.add_beveled_box((0, 0.86, bz), (0.88, 0.055, 0.06), 0.012, mat="shl_steel")
    for sx in (-0.43, 0.43):
        for sy in (0.54, 0.86):
            b.add_cylinder((sx, sy, -0.60), (sx, sy, 0.80), 0.022, 0.022, segs=8, mat="shl_steel")
    for px, py in rail_coords:
        b.add_box((px, py - 0.035, 0.12), (0.085, 0.035, 1.44), mat="shl_dark")
        b.add_cylinder((px, py - 0.035, -0.60), (px, py - 0.035, 0.84), 0.022, 0.022, segs=8, mat="shl_chrome")

    # 4 mini Blended-Wing-Body Shahed-136 drones + pusher props + slender X-wing loiterers
    for idx, (px, py) in enumerate(rail_coords):
        b.set_group(f"drone_{idx}", rack_piv)
        yc = py + 0.04
        b.add_cylinder((px, yc, -0.36), (px, yc, 0.44), 0.040, 0.032, segs=12, mat="shl_white")
        b.add_cylinder((px, yc, 0.44), (px, yc, 0.62), 0.032, 0.0, segs=12, mat="shl_dark", cap1=False)
        b.add_wing((px + 0.02, yc, -0.02), 0.25, 0.58, 0.14, 0.024, 0.010, sweep_z=-0.22, dihedral_y=0.0, side=1, mat="shl_white")
        b.add_wing((px - 0.02, yc, -0.02), 0.25, 0.58, 0.14, 0.024, 0.010, sweep_z=-0.22, dihedral_y=0.0, side=-1, mat="shl_white")
        # Characteristic Shahed-136 endplate rudders extending above & below wingtips
        for tx in (px + 0.27, px - 0.27):
            b.add_fin((tx, yc - 0.05, -0.24), 0.11, 0.13, 0.06, 0.010, sweep_z=-0.03, mat="shl_dark")

        b.set_group(f"prop_{idx}", (px, yc, -0.40))
        b.add_propeller((px, yc, -0.40), 0.13, blades=2, axis_dir=-1.0, mat_hub="shl_chrome", mat_blade="shl_dark")

        b.set_group(f"slender_{idx}", rack_piv)
        b.add_cylinder((px, py + 0.05, -0.34), (px, py + 0.05, 0.48), 0.036, 0.036, segs=12, mat="shl_armor")
        b.add_cylinder((px, py + 0.05, 0.48), (px, py + 0.05, 0.68), 0.036, 0.0, segs=12, mat="shl_optic", cap1=False)
        for ang in (45.0, 135.0):
            b.add_box((px, py + 0.05, 0.16), (0.36, 0.014, 0.09), mat="shl_steel", rz=ang)
            b.add_box((px, py + 0.05, -0.22), (0.28, 0.012, 0.07), mat="shl_steel", rz=ang)

    b.set_group("beacon", (0.0, 0.0, 0.0))
    b.add_sphere((-0.36, 0.56, -0.42), 0.035, segs=10, rings=6, mat="shl_beacon")

    b.set_group("exhaust_flash", rack_piv)
    b.add_cylinder((0, 0.72, -0.66), (0, 0.72, -1.40), 0.28, 0.03, segs=14, mat="shl_flash")
    return b


BLOCK_BUILDERS: Dict[str, callable] = {
    "air_defense_turret": build_air_defense_turret,
    "flak_turret": build_flak_turret,
    "radar_station": build_radar_station,
    "howitzer": build_howitzer,
    "cruise_launcher": build_cruise_launcher,
    "ballistic_launcher": build_ballistic_launcher,
    "shahed_launcher": build_shahed_launcher,
}
