"""Smooth polygonal Wavefront .OBJ builders for all 16 real-world UAVs, FPVs, USVs, UGVs, and loitering munitions."""

from __future__ import annotations

import math
from typing import Dict

from generate_obj_models import MaterialDef, ObjBuilder, hex_rgb


def _drone_mats(prefix: str, skin_hex: str = "#9aa2aa", dark_hex: str = "#1c2025", accent_hex: str = "#9c7c38") -> list[MaterialDef]:
    return [
        MaterialDef(f"{prefix}_skin", hex_rgb(skin_hex), roughness=0.70, metalness=0.08),
        MaterialDef(f"{prefix}_carbon", hex_rgb("#171a1e"), roughness=0.48, metalness=0.25),
        MaterialDef(f"{prefix}_dark", hex_rgb(dark_hex), roughness=0.62, metalness=0.48),
        MaterialDef(f"{prefix}_metal", hex_rgb("#515b65"), roughness=0.42, metalness=0.80),
        MaterialDef(f"{prefix}_olive", hex_rgb("#3b4631"), roughness=0.72, metalness=0.12),
        MaterialDef(f"{prefix}_accent", hex_rgb(accent_hex), roughness=0.66, metalness=0.12),
        MaterialDef(f"{prefix}_ua_blue", hex_rgb("#294c7a"), roughness=0.62, metalness=0.10),
        MaterialDef(f"{prefix}_optic", hex_rgb("#082033"), roughness=0.08, metalness=0.40),
        MaterialDef(f"{prefix}_brass", hex_rgb("#947738"), roughness=0.42, metalness=0.76),
        MaterialDef(f"{prefix}_beacon", hex_rgb("#26b862"), roughness=0.25, metalness=0.05, emissive=hex_rgb("#1aa352")),
        MaterialDef(f"{prefix}_flash", hex_rgb("#ffae33"), roughness=0.12, metalness=0.00, emissive=hex_rgb("#ff7b14"), opacity=0.92),
    ]


# ==============================================================================
# 12. 7-INCH MARK4 / APEX FPV KAMIKAZE DRONE + UNDERSLUNG PG-7VR WARHEAD
# ==============================================================================
def build_fpv_drone() -> ObjBuilder:
    mats = _drone_mats("fpv", "#2a2f36", "#181b1f", "#9c7c38")
    b = ObjBuilder("7-inch Mark4 Carbon FPV + PG-7VR", "fpv_drone.mtl", mats)

    b.set_group("body", (0.0, 0.0, 0.0))
    # CNC Carbon top & bottom deck plates + 6 aluminum hex standoffs + 6S LiPo battery + Velcro strap
    b.add_beveled_box((0, 0.018, 0), (0.16, 0.016, 0.26), 0.004, mat="fpv_carbon")
    b.add_beveled_box((0, -0.022, 0), (0.15, 0.018, 0.24), 0.004, mat="fpv_carbon")
    for sx in (-0.055, 0.055):
        for sz in (-0.09, 0.0, 0.09):
            b.add_cylinder((sx, -0.015, sz), (sx, 0.015, sz), 0.007, 0.007, segs=6, mat="fpv_metal")
    b.add_beveled_box((0, 0.060, -0.02), (0.115, 0.068, 0.165), 0.012, mat="fpv_dark")
    b.add_box((0, 0.060, 0.042), (0.122, 0.072, 0.022), mat="fpv_accent")
    # Forward slotted aluminum FPV cam plates + Caddx/Rat-style lens + rear RHCP VTX lollipop & ELRS T-antenna
    for sx in (-0.038, 0.038):
        b.add_beveled_box((sx, 0.012, 0.135), (0.014, 0.062, 0.055), 0.004, mat="fpv_metal")
    b.add_beveled_box((0, 0.012, 0.138), (0.060, 0.054, 0.044), 0.008, mat="fpv_dark")
    b.add_tube((0, 0.012, 0.156), (0, 0.012, 0.186), 0.026, 0.019, segs=12, mat="fpv_dark", inner_mat="fpv_optic")
    b.add_cylinder((0, 0.012, 0.168), (0, 0.012, 0.180), 0.019, 0.019, segs=12, mat="fpv_optic")
    b.add_cylinder((0, 0.028, -0.11), (0, 0.145, -0.155), 0.008, 0.006, segs=8, mat="fpv_metal")
    b.add_sphere((0, 0.155, -0.16), 0.021, segs=10, rings=6, mat="fpv_accent")
    b.add_cylinder((-0.07, 0.01, -0.13), (0.07, 0.01, -0.13), 0.005, 0.005, segs=6, mat="fpv_carbon")

    # Authentic PG-7VR tandem shaped-charge RPG grenade strapped underneath (+Z conical impact fuse probe)
    pg7_prof = [
        (-0.22, 0.024), (-0.16, 0.024), (-0.08, 0.036), (0.04, 0.038),
        (0.14, 0.066), (0.23, 0.066), (0.31, 0.038), (0.37, 0.015), (0.41, 0.0),
    ]
    b.add_lathe((0, -0.092, 0.0), (0, 0, 1), pg7_prof, segs=18, mat="fpv_olive", smooth=True)
    b.add_cylinder((0, -0.092, 0.39), (0, -0.092, 0.45), 0.011, 0.005, segs=8, mat="fpv_brass")
    b.add_cylinder((0, -0.092, 0.21), (0, -0.092, 0.24), 0.067, 0.067, segs=18, mat="fpv_accent", cap0=False, cap1=False)
    for sgn in (-1.0, 1.0):
        b.add_cylinder((sgn * 0.042, -0.092, -0.02), (sgn * 0.042, -0.02, -0.02), 0.007, 0.007, segs=6, mat="fpv_accent")
        b.add_cylinder((sgn * 0.042, -0.092, 0.14), (sgn * 0.042, -0.02, 0.14), 0.007, 0.007, segs=6, mat="fpv_accent")

    # 4 flat-section carbon X-arms + brushless 2807 stator motors
    arm_coords = [
        ("rotor_fl", ( 0.25, 0.022,  0.24)),
        ("rotor_fr", (-0.25, 0.022,  0.24)),
        ("rotor_bl", ( 0.25, 0.022, -0.24)),
        ("rotor_br", (-0.25, 0.022, -0.24)),
    ]
    for _, (ax, ay, az) in arm_coords:
        ang = math.degrees(math.atan2(ax, az))
        b.add_beveled_box((ax * 0.5, ay - 0.012, az * 0.5), (0.028, 0.012, math.hypot(ax, az)), 0.003, mat="fpv_carbon", ry=ang)
        b.add_cylinder((ax, ay - 0.02, az), (ax, ay + 0.032, az), 0.040, 0.038, segs=12, mat="fpv_metal")
        b.add_cylinder((ax, ay + 0.020, az), (ax, ay + 0.034, az), 0.042, 0.042, segs=12, mat="fpv_accent", cap0=False, cap1=False)

    for rname, (ax, ay, az) in arm_coords:
        piv = (ax, ay + 0.044, az)
        b.set_group(rname, piv)
        b.add_rotor(piv, 0.19, blades=3, mat_hub="fpv_metal", mat_blade="fpv_dark")

    b.set_group("beacon", (0.0, 0.0, 0.0))
    b.add_sphere((0, 0.032, -0.115), 0.016, segs=8, rings=5, mat="fpv_beacon")
    return b


# ==============================================================================
# 13. UKRSPECSYSTEMS SHARK RECON UAV (High-Aspect Wing + Shark Winglets + T-Tail)
# ==============================================================================
def build_recon_drone() -> ObjBuilder:
    mats = _drone_mats("rec", "#dce2e8", "#222930", "#f2b824")
    b = ObjBuilder("Ukrspecsystems Shark Recon UAV", "recon_drone.mtl", mats)

    b.set_group("body", (0.0, 0.0, 0.0))
    # Contoured Shark monocoque pod fuselage with slim pitot probe
    fuse_prof = [
        (-0.34, 0.0), (-0.30, 0.036), (-0.16, 0.064), (0.12, 0.070),
        (0.38, 0.056), (0.56, 0.032), (0.68, 0.0),
    ]
    b.add_lathe((0, 0.0, 0.0), (0, 0, 1), fuse_prof, segs=20, mat="rec_skin", smooth=True)
    b.add_cylinder((0, 0.0, 0.66), (0, 0.0, 0.82), 0.007, 0.004, segs=8, mat="rec_metal")
    # UA air-recognition bands
    b.add_cylinder((0, 0.0, 0.24), (0, 0.0, 0.31), 0.068, 0.065, segs=20, mat="rec_accent", cap0=False, cap1=False)
    b.add_cylinder((0, 0.0, 0.17), (0, 0.0, 0.24), 0.070, 0.068, segs=20, mat="rec_ua_blue", cap0=False, cap1=False)
    # Long raised carbon tail boom with tall swept dorsal T-tail stabilizer (Shark signature!)
    b.add_cylinder((0, 0.03, -0.26), (0, 0.06, -0.88), 0.025, 0.017, segs=10, mat="rec_carbon")
    b.add_fin((0.0, 0.06, -0.80), 0.22, 0.15, 0.08, 0.014, sweep_z=-0.06, mat="rec_skin")
    b.add_wing((0.01, 0.27, -0.85), 0.24, 0.10, 0.065, 0.012, 0.008, sweep_z=-0.03, dihedral_y=0.0, side=1, mat="rec_skin")
    b.add_wing((-0.01, 0.27, -0.85), 0.24, 0.10, 0.065, 0.012, 0.008, sweep_z=-0.03, dihedral_y=0.0, side=-1, mat="rec_skin")

    # High-aspect double-tapered Shark composite wings + tall swept Shark-style upturned wingtip cuffs
    wing_st = [
        (0.05, 0.04, 0.12, -0.10, 0.028),
        (0.45, 0.06, 0.10, -0.09, 0.022),
        (0.98, 0.09, 0.01, -0.09, 0.011),
    ]
    b.add_lofted_wing(wing_st, side=1, mat="rec_skin")
    b.add_lofted_wing(wing_st, side=-1, mat="rec_skin")
    b.add_fin((0.98, 0.09, -0.04), 0.12, 0.095, 0.045, 0.010, sweep_z=-0.045, tilt_x_deg=-18.0, mat="rec_accent")
    b.add_fin((-0.98, 0.09, -0.04), 0.12, 0.095, 0.045, 0.010, sweep_z=-0.045, tilt_x_deg=18.0, mat="rec_accent")

    # Under-nose rotating USG-201 gyro-stabilized EO/IR optical gimbal turret
    gpiv = (0.0, -0.075, 0.34)
    b.set_group("gimbal", gpiv)
    b.add_cylinder((0, -0.04, 0.34), (0, -0.075, 0.34), 0.038, 0.034, segs=12, mat="rec_dark")
    b.add_sphere((0, -0.105, 0.34), 0.056, segs=14, rings=8, mat="rec_dark")
    b.add_tube((0, -0.105, 0.375), (0, -0.105, 0.402), 0.033, 0.023, segs=12, mat="rec_metal", inner_mat="rec_optic")
    b.add_cylinder((0, -0.105, 0.384), (0, -0.105, 0.396), 0.023, 0.023, segs=12, mat="rec_optic")

    ppiv = (0.0, 0.0, -0.355)
    b.set_group("propeller", ppiv)
    b.add_propeller(ppiv, 0.21, blades=2, axis_dir=-1.0, mat_hub="rec_metal", mat_blade="rec_carbon")
    return b


# ==============================================================================
# 14. MATKA HEAVY TACTICAL MIMO RELAY QUADCOPTER (VHF/UHF Repeater UAV)
# ==============================================================================
def build_relay_drone() -> ObjBuilder:
    mats = _drone_mats("rly", "#3f4c39", "#1d2226", "#38bdf8")
    b = ObjBuilder("Matka Tactical Signal Repeater Quad", "relay_drone.mtl", mats)

    b.set_group("body", (0.0, 0.0, 0.0))
    # Carbon frame + dual underslung high-capacity 12S Li-Ion battery blocks
    b.add_beveled_box((0, 0.0, 0), (0.36, 0.09, 0.44), 0.025, mat="rly_carbon")
    b.add_beveled_box((0, -0.09, 0), (0.24, 0.095, 0.32), 0.02, mat="rly_dark")
    # Ruggedized IP67 olive MIMO mesh transceiver radio box on upper deck
    b.add_beveled_box((0, 0.09, 0), (0.24, 0.085, 0.26), 0.02, mat="rly_olive")
    # Dual tall vertical VHF/UHF collinear relay whip antennas (authentic Silvus MIMO spacing)
    for sx in (-0.11, 0.11):
        b.add_cylinder((sx, 0.13, -0.09), (sx, 0.44, -0.09), 0.011, 0.008, segs=8, mat="rly_dark")
        b.add_cylinder((sx, 0.42, -0.09), (sx, 0.46, -0.09), 0.014, 0.010, segs=8, mat="rly_accent")
    # Angled forward flat-panel directional sector repeater antenna + rear GNSS puck
    b.add_beveled_box((0, 0.11, 0.18), (0.19, 0.13, 0.032), 0.008, mat="rly_skin", rx=-22.0)
    b.add_cylinder((0, 0.14, 0.02), (0, 0.175, 0.02), 0.045, 0.040, segs=12, mat="rly_skin")
    # Tall carbon landing skids
    for sx in (-0.22, 0.22):
        b.add_cylinder((sx, -0.22, -0.26), (sx, -0.22, 0.26), 0.015, 0.015, segs=8, mat="rly_carbon")
        b.add_cylinder((sx * 0.75, -0.02, -0.14), (sx, -0.22, -0.14), 0.012, 0.012, segs=8, mat="rly_metal")
        b.add_cylinder((sx * 0.75, -0.02,  0.14), (sx, -0.22,  0.14), 0.012, 0.012, segs=8, mat="rly_metal")

    arm_coords = [
        ("rotor_fl", ( 0.44, 0.03,  0.42)),
        ("rotor_fr", (-0.44, 0.03,  0.42)),
        ("rotor_bl", ( 0.44, 0.03, -0.42)),
        ("rotor_br", (-0.44, 0.03, -0.42)),
    ]
    for _, (ax, ay, az) in arm_coords:
        b.add_cylinder((0, 0.01, 0), (ax, ay, az), 0.024, 0.018, segs=10, mat="rly_carbon")
        b.add_cylinder((ax, ay - 0.03, az), (ax, ay + 0.035, az), 0.050, 0.046, segs=18, mat="rly_dark")
    for rname, (ax, ay, az) in arm_coords:
        piv = (ax, ay + 0.048, az)
        b.set_group(rname, piv)
        b.add_rotor(piv, 0.25, blades=2, mat_hub="rly_metal", mat_blade="rly_carbon")

    b.set_group("beacon", (0.0, 0.0, 0.0))
    b.add_sphere((0, 0.19, 0.02), 0.024, segs=8, rings=5, mat="rly_beacon")
    return b


# ==============================================================================
# 15. SKYFALL VAMPIRE ("BABA YAGA") HEAVY 6-ROTOR NIGHT BOMBER HEXACOPTER
# ==============================================================================
def build_vampire_bomber() -> ObjBuilder:
    mats = _drone_mats("vam", "#2a3035", "#161a1d", "#f59e0b")
    b = ObjBuilder("SkyFall Vampire Heavy Bomber Hexacopter", "vampire_bomber.mtl", mats)

    b.set_group("body", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.0, 0), (0.44, 0.12, 0.48), 0.04, mat="vam_carbon")
    b.add_beveled_box((0, 0.10, 0), (0.34, 0.10, 0.36), 0.03, mat="vam_dark")
    # Authentic rectangular Gen-3 Starlink Flat High Performance dish mounted slightly tilted atop mast
    b.add_cylinder((0, 0.15, -0.02), (0, 0.25, -0.02), 0.026, 0.022, segs=10, mat="vam_metal")
    b.add_beveled_box((0, 0.27, -0.02), (0.28, 0.030, 0.22), 0.010, mat="vam_skin", rx=-8.0)
    # Forward low-light thermal gimbal turret
    b.add_sphere((0, -0.10, 0.21), 0.064, segs=12, rings=8, mat="vam_dark")
    b.add_cylinder((0, -0.10, 0.25), (0, -0.10, 0.29), 0.032, 0.032, segs=10, mat="vam_optic")
    # Heavy industrial X6 landing gear skids
    for sx in (-0.30, 0.30):
        b.add_cylinder((sx, -0.28, -0.38), (sx, -0.28, 0.38), 0.020, 0.020, segs=10, mat="vam_metal")
        b.add_cylinder((sx * 0.72, -0.04, -0.19), (sx, -0.28, -0.19), 0.016, 0.016, segs=8, mat="vam_carbon")
        b.add_cylinder((sx * 0.72, -0.04,  0.19), (sx, -0.28,  0.19), 0.016, 0.016, segs=8, mat="vam_carbon")

    # 6 radial heavy carbon motor booms
    for i in range(6):
        ang = math.radians(30.0 + i * 60.0)
        ax = math.cos(ang) * 0.64
        az = math.sin(ang) * 0.64
        b.add_cylinder((0, 0.03, 0), (ax, 0.06, az), 0.024, 0.018, segs=8, mat="vam_carbon")
        b.add_cylinder((ax, 0.01, az), (ax, 0.11, az), 0.056, 0.052, segs=12, mat="vam_metal")
        piv = (ax, 0.125, az)
        b.set_group(f"rotor_{i}", piv)
        b.add_rotor(piv, 0.31, blades=2, mat_hub="vam_metal", mat_blade="vam_dark")

    # 4 detailed belly payloads (bomb_0..3: alternating TM-62 round anti-tank mines & finned 82mm mortar bombs!)
    bomb_coords = [(-0.115, -0.14, 0.08), (0.115, -0.14, 0.08), (-0.115, -0.14, -0.12), (0.115, -0.14, -0.12)]
    for idx, (bx, by, bz) in enumerate(bomb_coords):
        b.set_group(f"bomb_{idx}", (bx, by, bz))
        if idx < 2:
            # Round olive TM-62M landmine hung flat under drop servo
            b.add_cylinder((bx, by - 0.035, bz), (bx, by + 0.035, bz), 0.088, 0.084, segs=20, mat="vam_olive")
            b.add_cylinder((bx, by + 0.035, bz), (bx, by + 0.055, bz), 0.036, 0.032, segs=12, mat="vam_accent")
        else:
            # Finned 120mm/82mm mortar bomb pointed down/forward
            b.add_cylinder((bx, by, bz - 0.10), (bx, by, bz + 0.08), 0.044, 0.044, segs=12, mat="vam_olive")
            b.add_cylinder((bx, by, bz + 0.08), (bx, by, bz + 0.15), 0.044, 0.0, segs=12, mat="vam_accent", cap1=False)
            b.add_fin((bx, by, bz - 0.09), 0.055, 0.05, 0.03, 0.008, mat="vam_metal")

    b.set_group("beacon", (0.0, 0.0, 0.0))
    b.add_sphere((0, 0.16, -0.17), 0.026, segs=8, rings=5, mat="vam_beacon")
    return b


# ==============================================================================
# 16. MAGURA V5 MARITIME KAMIKAZE USV (Deep-V Chined Stealth Boat)
# ==============================================================================
def build_sea_drone() -> ObjBuilder:
    mats = _drone_mats("sea", "#2a3138", "#161b20", "#38bdf8")
    b = ObjBuilder("Magura V5 Unmanned Surface Vessel", "sea_drone.mtl", mats)

    b.set_group("body", (0.0, 0.0, 0.0))
    # True Magura V5 deep-V chined fiberglass stealth hull using multi-station lofted hull!
    hull_st = [
        (-0.82, 0.25, 0.10, -0.11, 0.02, 0.86),   # square transom
        (-0.20, 0.30, 0.12, -0.13, 0.03, 0.84),   # wide planing beam
        ( 0.55, 0.24, 0.13, -0.12, 0.04, 0.78),   # forward shoulder taper
        ( 1.04, 0.08, 0.12, -0.07, 0.05, 0.55),   # sharp bow taper
        ( 1.24, 0.015, 0.10, -0.02, 0.04, 0.40),  # raked bow stem
    ]
    b.add_lofted_hull(hull_st, mat="sea_dark")
    # Faceted stealth upper deck coaming + recessed engine hatch + flush Starlink radome
    b.add_beveled_box((0, 0.15, 0.08), (0.38, 0.075, 1.18), 0.03, mat="sea_skin")
    b.add_beveled_box((0, 0.195, -0.34), (0.28, 0.035, 0.34), 0.010, mat="sea_metal")
    # Raised masthead stabilized EO/IR camera turret + rear RF datalink whip
    b.add_cylinder((0, 0.18, 0.26), (0, 0.42, 0.24), 0.030, 0.024, segs=12, mat="sea_metal")
    b.add_sphere((0, 0.46, 0.24), 0.068, segs=12, rings=8, mat="sea_dark")
    b.add_cylinder((0, 0.46, 0.27), (0, 0.46, 0.315), 0.034, 0.034, segs=10, mat="sea_optic")
    b.add_cylinder((-0.14, 0.18, -0.68), (-0.14, 0.52, -0.72), 0.008, 0.005, segs=8, mat="sea_metal")
    # Twin signature Magura V5 bow contact detonator impact fuses
    for sx in (-0.075, 0.075):
        b.add_cylinder((sx, 0.05, 1.08), (sx, 0.05, 1.32), 0.015, 0.011, segs=8, mat="sea_metal")
        b.add_sphere((sx, 0.05, 1.33), 0.020, segs=8, rings=5, mat="sea_brass")
    # Rear shrouded waterjet pump nozzle
    b.add_tube((0, -0.04, -0.80), (0, -0.04, -1.00), 0.11, 0.075, segs=20, mat="sea_metal", inner_mat="sea_dark")

    b.set_group("afterburner", (0, -0.04, -1.00))
    b.add_cylinder((0, -0.04, -1.00), (0, -0.04, -1.46), 0.078, 0.01, segs=18, mat="sea_accent")

    b.set_group("beacon", (0.0, 0.0, 0.0))
    b.add_sphere((0, 0.54, 0.24), 0.022, segs=8, rings=5, mat="sea_beacon")
    return b


# ==============================================================================
# 17. TERMIT 6x6 COMBAT GROUND ROBOT (UGV + Twin TM-62 Mines)
# ==============================================================================
def build_ugv_robot() -> ObjBuilder:
    mats = _drone_mats("ugv", "#4c5a3f", "#1e2328", "#9c7c38")
    b = ObjBuilder("Termit 6x6 Combat UGV", "ugv_robot.mtl", mats)

    b.set_group("body", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.21, 0.0), (0.56, 0.20, 0.96), 0.04, mat="ugv_skin")
    b.add_tapered_prism((0, 0.21, 0.46), (0.52, 0.18), (0, 0.19, 0.66), (0.44, 0.10), mat="ugv_dark", bevel=0.02)
    # Cargo bay holding 2 authentic round TM-62 anti-tank landmines + tubular steel crash cage
    b.add_beveled_box((0, 0.34, -0.10), (0.48, 0.06, 0.62), 0.018, mat="ugv_dark")
    for mz in (-0.26, 0.04):
        b.add_cylinder((0, 0.37, mz), (0, 0.445, mz), 0.135, 0.128, segs=18, mat="ugv_olive")
        b.add_cylinder((0, 0.445, mz), (0, 0.465, mz), 0.048, 0.042, segs=12, mat="ugv_accent")
    for sx in (-0.24, 0.24):
        b.add_cylinder((sx, 0.48, -0.40), (sx, 0.48, 0.20), 0.014, 0.014, segs=8, mat="ugv_metal")
        b.add_cylinder((sx, 0.34, -0.38), (sx, 0.48, -0.38), 0.014, 0.014, segs=8, mat="ugv_metal")
        b.add_cylinder((sx, 0.34,  0.18), (sx, 0.48,  0.18), 0.014, 0.014, segs=8, mat="ugv_metal")
    # Forward armored drive camera & thermal optics pod + whip antenna
    b.add_beveled_box((0, 0.36, 0.35), (0.18, 0.11, 0.14), 0.02, mat="ugv_dark")
    for lx in (-0.042, 0.042):
        b.add_cylinder((lx, 0.37, 0.40), (lx, 0.37, 0.435), 0.024, 0.024, segs=10, mat="ugv_optic")
    b.add_cylinder((0.20, 0.32, -0.38), (0.20, 0.78, -0.40), 0.012, 0.006, segs=8, mat="ugv_metal")
    for sx in (-0.35, 0.35):
        b.add_beveled_box((sx, 0.18, 0.0), (0.14, 0.15, 1.02), 0.028, mat="ugv_dark")

    # 6 independent lugged off-road wheels (wheel_0..5) resting flush on y = 0!
    wheel_zs = (0.38, 0.0, -0.38)
    idx = 0
    for wz in wheel_zs:
        for sx in (0.37, -0.37):
            piv = (sx, 0.14, wz)
            b.set_group(f"wheel_{idx}", piv)
            x0, x1 = (sx - 0.065, sx + 0.065)
            b.add_tube((x0, 0.14, wz), (x1, 0.14, wz), 0.14, 0.075, segs=20, mat="ugv_carbon", inner_mat="ugv_metal")
            b.add_cylinder((x0 + 0.01, 0.14, wz), (x1 - 0.01, 0.14, wz), 0.075, 0.075, segs=12, mat="ugv_metal")
            b.add_bolt_ring((sx + (0.055 if sx > 0 else -0.055), 0.14, wz), (1 if sx > 0 else -1, 0, 0), 0.05, 5, 0.008, 0.008, "ugv_dark")
            idx += 1

    b.set_group("beacon", (0.0, 0.0, 0.0))
    b.add_sphere((-0.20, 0.34, -0.38), 0.026, segs=8, rings=5, mat="ugv_beacon")
    return b


# ==============================================================================
# 18. HESA SHAHED-136 / GERAN-2 (Authentic Blended-Wing-Body + Dual Endplates)
# ==============================================================================
def build_shahed() -> ObjBuilder:
    mats = _drone_mats("shd", "#d4d6d0", "#222528", "#9c7c38")
    b = ObjBuilder("Shahed-136 / Geran-2 BWB Delta", "shahed.mtl", mats)

    b.set_group("body", (0.0, 0.0, 0.0))
    # Contoured central Blended-Wing-Body spine tapering continuously to pointed ogive nose
    fuse = [
        (-0.66, 0.0), (-0.56, 0.058), (-0.15, 0.072),
        ( 0.28, 0.062), (0.56, 0.036), (0.72, 0.0),
    ]
    b.add_lathe((0, 0.0, 0.0), (0, 0, 1), fuse, segs=20, mat="shd_skin", smooth=True)
    # Multi-station continuous Blended-Wing-Body delta (straight leading-edge sweep, cropped tips!)
    bwb = [
        (0.03, 0.0,  0.54, -0.60, 0.095),
        (0.16, 0.0,  0.34, -0.60, 0.062),
        (0.42, 0.0, -0.04, -0.60, 0.030),
        (0.72, 0.0, -0.44, -0.62, 0.014),
    ]
    b.add_lofted_wing(bwb, side=1, mat="shd_skin", cap_root=False)
    b.add_lofted_wing(bwb, side=-1, mat="shd_skin", cap_root=False)
    # Signature Shahed-136 symmetrical ABOVE-AND-BELOW wingtip vertical endplate rudders
    for tx in (0.72, -0.72):
        b.add_fin((tx, 0.0, -0.52),  0.14, 0.19, 0.09, 0.012, sweep_z=-0.04, mat="shd_dark")
        b.add_fin((tx, 0.0, -0.52), -0.10, 0.17, 0.08, 0.012, sweep_z=-0.03, mat="shd_dark")
    # Dorsal CRPA anti-jamming GPS puck + pitot tube + underside MD-550 boxer engine pod & twin exhausts
    b.add_cylinder((0, 0.068, 0.10), (0, 0.088, 0.10), 0.042, 0.036, segs=18, mat="shd_dark")
    b.add_cylinder((0, 0.0, 0.68), (0, 0.0, 0.80), 0.006, 0.004, segs=8, mat="shd_metal")
    b.add_beveled_box((0, -0.045, -0.46), (0.11, 0.055, 0.22), 0.014, mat="shd_dark")
    for sx in (-0.07, 0.07):
        b.add_cylinder((0, -0.04, -0.50), (sx, -0.04, -0.50), 0.022, 0.020, segs=10, mat="shd_metal")
        b.add_cylinder((sx * 0.75, -0.055, -0.52), (sx * 0.85, -0.085, -0.62), 0.011, 0.011, segs=8, mat="shd_dark")

    ppiv = (0.0, 0.0, -0.68)
    b.set_group("propeller", ppiv)
    b.add_propeller(ppiv, 0.20, blades=2, axis_dir=-1.0, mat_hub="shd_metal", mat_blade="shd_brass")
    return b


# ==============================================================================
# 19. SHAHED-131 / GERAN-1 (Compact Cropped Delta, Upward-Only Tip Fins)
# ==============================================================================
def build_shahed_131() -> ObjBuilder:
    mats = _drone_mats("s131", "#5b5f58", "#1f2226", "#dfa11f")
    b = ObjBuilder("Shahed-131 Compact Delta", "shahed_131.mtl", mats)

    b.set_group("body", (0.0, 0.0, 0.0))
    fuse = [(-0.52, 0.0), (-0.42, 0.052), (0.20, 0.058), (0.44, 0.032), (0.58, 0.0)]
    b.add_lathe((0, 0.0, 0.0), (0, 0, 1), fuse, segs=20, mat="s131_skin", smooth=True)
    bwb = [
        (0.03, 0.0,  0.42, -0.48, 0.080),
        (0.14, 0.0,  0.24, -0.48, 0.048),
        (0.34, 0.0, -0.04, -0.48, 0.024),
        (0.54, 0.0, -0.34, -0.50, 0.012),
    ]
    b.add_lofted_wing(bwb, side=1, mat="s131_skin", cap_root=False)
    b.add_lofted_wing(bwb, side=-1, mat="s131_skin", cap_root=False)
    # Shahed-131 signature: upward-ONLY trapezoidal wingtip rudders (flat bottom edge!)
    for tx in (0.54, -0.54):
        b.add_fin((tx, 0.0, -0.42), 0.145, 0.17, 0.08, 0.012, sweep_z=-0.045, mat="s131_dark")

    ppiv = (0.0, 0.0, -0.54)
    b.set_group("propeller", ppiv)
    b.add_propeller(ppiv, 0.16, blades=2, axis_dir=-1.0, mat_hub="s131_metal", mat_blade="s131_carbon")
    return b


# ==============================================================================
# 20. SHAHED-238 TURBOJET OWA (Stealth Matte Black + Flush Dorsal Jet Intake)
# ==============================================================================
def build_jet_shahed() -> ObjBuilder:
    mats = _drone_mats("jshd", "#24292e", "#121518", "#ffae33")
    b = ObjBuilder("Shahed-238 Stealth Turbojet Delta", "jet_shahed.mtl", mats)

    b.set_group("body", (0.0, 0.0, 0.0))
    fuse = [
        (-0.68, 0.042), (-0.56, 0.066), (0.28, 0.068), (0.58, 0.038), (0.74, 0.0),
    ]
    b.add_lathe((0, 0.0, 0.0), (0, 0, 1), fuse, segs=20, mat="jshd_skin", smooth=True)
    bwb = [
        (0.04, 0.0,  0.54, -0.62, 0.092),
        (0.18, 0.0,  0.32, -0.62, 0.058),
        (0.44, 0.0, -0.06, -0.62, 0.028),
        (0.70, 0.0, -0.45, -0.64, 0.014),
    ]
    b.add_lofted_wing(bwb, side=1, mat="jshd_skin", cap_root=False)
    b.add_lofted_wing(bwb, side=-1, mat="jshd_skin", cap_root=False)
    # Signature Shahed-238 flush dorsal turbojet air intake scoop fairing
    intake_st = [
        (-0.58, 0.056, 0.115, 0.045, 0.085, 0.85),
        (-0.18, 0.062, 0.128, 0.045, 0.095, 0.82),
        ( 0.08, 0.052, 0.115, 0.050, 0.090, 0.78),
    ]
    b.add_lofted_hull(intake_st, mat="jshd_dark")
    b.add_box((0, 0.082, 0.082), (0.088, 0.052, 0.02), mat="jshd_carbon")
    for tx in (0.70, -0.70):
        b.add_fin((tx, 0.0, -0.53),  0.14, 0.19, 0.09, 0.012, sweep_z=-0.04, mat="jshd_dark")
        b.add_fin((tx, 0.0, -0.53), -0.09, 0.16, 0.08, 0.012, sweep_z=-0.03, mat="jshd_dark")
    b.add_cylinder((0, 0.0, 0.70), (0, 0.0, 0.82), 0.006, 0.004, segs=8, mat="jshd_metal")
    b.add_exhaust_nozzle((0, 0.0, -0.82), (0, 0.0, 1), 0.058, 0.042, 0.18, segs=20, mat_outer="jshd_metal", mat_inner="jshd_dark")

    b.set_group("afterburner", (0, 0.0, -0.82))
    b.add_cylinder((0, 0.0, -0.82), (0, 0.0, -1.24), 0.044, 0.008, segs=12, mat="jshd_flash")
    return b


# ==============================================================================
# 21. IAI HAROP SEAD LOITERING MUNITION (Tubular Nose + Canards + Down-Fins + Ducted Prop)
# ==============================================================================
def build_harop() -> ObjBuilder:
    mats = _drone_mats("hrp", "#8f969e", "#262b31", "#f0b422")
    b = ObjBuilder("IAI Harop Anti-Radiation Munition", "harop.mtl", mats)

    b.set_group("body", (0.0, 0.0, 0.0))
    # Characteristic long slender cylindrical fuselage with stepped hemispherical radome nose
    fuse = [(-0.48, 0.048), (-0.42, 0.062), (0.58, 0.062), (0.68, 0.044), (0.72, 0.0)]
    b.add_lathe((0, 0.0, 0.0), (0, 0, 1), fuse, segs=20, mat="hrp_skin", smooth=True)
    # Front protruding low-mounted canard control foreplanes
    b.add_wing((0.05, 0.0, 0.44), 0.24, 0.14, 0.07, 0.016, 0.008, sweep_z=-0.05, dihedral_y=0.0, side=1, mat="hrp_accent")
    b.add_wing((-0.05, 0.0, 0.44), 0.24, 0.14, 0.07, 0.016, 0.008, sweep_z=-0.05, dihedral_y=0.0, side=-1, mat="hrp_accent")
    # Swept blended mid-wing tapering into downward-folded vertical wingtip stabilizers (Harop signature!)
    bwb = [
        (0.05, 0.0,  0.14, -0.44, 0.042),
        (0.28, 0.0, -0.02, -0.44, 0.026),
        (0.68, 0.0, -0.26, -0.48, 0.014),
    ]
    b.add_lofted_wing(bwb, side=1, mat="hrp_skin", cap_root=False)
    b.add_lofted_wing(bwb, side=-1, mat="hrp_skin", cap_root=False)
    for tx in (0.68, -0.68):
        # Signature Harop wingtip vertical fins folded DOWNWARD (-Y)!
        b.add_fin((tx, 0.0, -0.37), -0.17, 0.21, 0.10, 0.012, sweep_z=-0.04, mat="hrp_dark")
    # Signature annular ducted propeller shroud around tail prop
    b.add_tube((0, 0.0, -0.58), (0, 0.0, -0.48), 0.165, 0.145, segs=20, mat="hrp_dark", inner_mat="hrp_metal")
    for ang in (0.0, 120.0, 240.0):
        rx = math.cos(math.radians(ang)) * 0.10
        ry = math.sin(math.radians(ang)) * 0.10
        b.add_cylinder((0, 0.0, -0.50), (rx * 1.5, ry * 1.5, -0.52), 0.010, 0.010, segs=6, mat="hrp_metal")

    gpiv = (0.0, -0.048, 0.62)
    b.set_group("gimbal", gpiv)
    b.add_gimbal_turret(gpiv, 0.048, "hrp_dark", "hrp_metal", "hrp_optic")

    ppiv = (0.0, 0.0, -0.54)
    b.set_group("propeller", ppiv)
    b.add_propeller(ppiv, 0.14, blades=2, axis_dir=-1.0, mat_hub="hrp_metal", mat_blade="hrp_carbon")
    return b


# ==============================================================================
# 22. UJ-26 BOBER LONG-RANGE CANARD OWA (Underslung Single Ventral Tail Only!)
# ==============================================================================
def build_bober() -> ObjBuilder:
    mats = _drone_mats("bob", "#dce0e4", "#22272c", "#2d6ad0")
    b = ObjBuilder("UJ-26 Bober Canard OWA UAV", "bober.mtl", mats)

    b.set_group("body", (0, 0, 0))
    fuse = [(-0.56, 0.0), (-0.48, 0.046), (0.34, 0.056), (0.60, 0.034), (0.72, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), fuse, segs=20, mat="bob_skin", smooth=True)
    # Forward trapezoidal canard foreplanes
    b.add_wing((0.04, 0.01, 0.42), 0.25, 0.11, 0.055, 0.015, 0.008, sweep_z=-0.04, dihedral_y=0.015, side=1, mat="bob_skin")
    b.add_wing((-0.04, 0.01, 0.42), 0.25, 0.11, 0.055, 0.015, 0.008, sweep_z=-0.04, dihedral_y=0.015, side=-1, mat="bob_skin")
    # Unmistakable Bober main wing: forward trailing-edge taper / straight quarter-chord near tail
    main_w = [
        (0.05, 0.0,  0.04, -0.22, 0.028),
        (0.78, 0.04, -0.02, -0.14, 0.012),
    ]
    b.add_lofted_wing(main_w, side=1, mat="bob_skin")
    b.add_lofted_wing(main_w, side=-1, mat="bob_skin")
    # Unmistakable Bober tail: SINGLE TALL UNDERSLUNG VENTRAL STABILIZER FIN ONLY (zero dorsal fin!)
    b.add_fin((0, -0.02, -0.38), -0.24, 0.24, 0.11, 0.014, sweep_z=-0.06, mat="bob_ua_blue")
    b.add_box((0, -0.24, -0.44), (0.016, 0.022, 0.12), mat="bob_accent")

    ppiv = (0.0, 0.0, -0.58)
    b.set_group("propeller", ppiv)
    b.add_propeller(ppiv, 0.19, blades=2, axis_dir=-1.0, mat_hub="bob_metal", mat_blade="bob_carbon")
    return b


# ==============================================================================
# 23. AN-196 LYUTYI DEEP-STRIKE TWIN-BOOM UAV (Tricycle Gear + Inverted V-Tail)
# ==============================================================================
def build_lyutyi() -> ObjBuilder:
    mats = _drone_mats("lyu", "#6d7570", "#22272c", "#f0b422")
    b = ObjBuilder("AN-196 Lyutyi Heavy Strike UAV", "lyutyi.mtl", mats)

    b.set_group("body", (0, 0, 0))
    # Chunky oval composite pod fuselage with nose EO camera cutout
    fuse = [(-0.42, 0.0), (-0.36, 0.062), (0.28, 0.072), (0.56, 0.048), (0.72, 0.0)]
    b.add_lathe((0, 0.02, 0), (0, 0, 1), fuse, segs=20, mat="lyu_skin", smooth=True)
    b.add_cylinder((0, 0.02, 0.65), (0, 0.02, 0.725), 0.024, 0.018, segs=10, mat="lyu_optic")
    # Signature AN-196 low-mounted long straight-leading/tapered wings
    lyu_w = [
        (0.05, -0.02,  0.16, -0.08, 0.028),
        (0.96,  0.03,  0.08, -0.03, 0.012),
    ]
    b.add_lofted_wing(lyu_w, side=1, mat="lyu_skin")
    b.add_lofted_wing(lyu_w, side=-1, mat="lyu_skin")
    # Twin booms terminating in AN-196 inverted-V / A-tail bridge stabilizer
    for sx in (-0.19, 0.19):
        b.add_cylinder((sx, 0.0, 0.02), (sx, 0.04, -0.80), 0.018, 0.014, segs=8, mat="lyu_carbon")
        b.add_fin((sx, 0.04, -0.76), 0.22, 0.14, 0.075, 0.012, sweep_z=-0.04, tilt_x_deg=(-40.0 if sx < 0 else 40.0), mat="lyu_dark")
    b.add_wing((0.0, 0.18, -0.80), 0.20, 0.11, 0.08, 0.014, 0.010, sweep_z=-0.02, dihedral_y=0.0, side=1, mat="lyu_dark")
    b.add_wing((0.0, 0.18, -0.80), 0.20, 0.11, 0.08, 0.014, 0.010, sweep_z=-0.02, dihedral_y=0.0, side=-1, mat="lyu_dark")
    # Fixed non-retractable tricycle landing gear struts + 3 rubber wheels (signature AN-196 feature!)
    b.add_cylinder((0, -0.04, 0.36), (0, -0.17, 0.42), 0.012, 0.010, segs=8, mat="lyu_metal")
    b.add_cylinder((-0.02, -0.18, 0.42), (0.02, -0.18, 0.42), 0.034, 0.034, segs=10, mat="lyu_carbon")
    for sx in (-1.0, 1.0):
        b.add_cylinder((sx * 0.10, -0.03, -0.06), (sx * 0.22, -0.17, -0.08), 0.012, 0.010, segs=8, mat="lyu_metal")
        b.add_cylinder((sx * 0.20, -0.18, -0.08), (sx * 0.24, -0.18, -0.08), 0.038, 0.038, segs=10, mat="lyu_carbon")

    ppiv = (0.0, 0.02, -0.44)
    b.set_group("propeller", ppiv)
    b.add_propeller(ppiv, 0.20, blades=3, axis_dir=-1.0, mat_hub="lyu_metal", mat_blade="lyu_carbon")
    return b


# ==============================================================================
# 24. GERBERA FOAM/PLYWOOD DECOY UAV (Faceted Boxy Nose + Thin Delta Wing)
# ==============================================================================
def build_gerbera() -> ObjBuilder:
    mats = _drone_mats("ger", "#e2dfd3", "#2a2d32", "#c84030")
    b = ObjBuilder("Gerbera EPO-Foam Decoy UAV", "gerbera.mtl", mats)

    b.set_group("body", (0, 0, 0))
    # Angular laser-cut plywood/foam boxy center fuselage with stepped forward optic window
    hull_st = [
        (-0.48, 0.05, 0.055, -0.045, 0.01, 0.90),
        ( 0.24, 0.065, 0.065, -0.055, 0.01, 0.90),
        ( 0.48, 0.050, 0.040, -0.045, 0.0, 0.85),
        ( 0.60, 0.022, 0.015, -0.025, 0.0, 0.70),
    ]
    b.add_lofted_hull(hull_st, mat="ger_skin")
    b.add_box((0, -0.005, 0.56), (0.038, 0.024, 0.04), mat="ger_optic")
    # Flat thin triangular foam-and-carbon flying wing (Gerbera signature!)
    wing_st = [
        (0.05, 0.0,  0.22, -0.42, 0.026),
        (0.66, 0.02, -0.26, -0.44, 0.012),
    ]
    b.add_lofted_wing(wing_st, side=1, mat="ger_skin")
    b.add_lofted_wing(wing_st, side=-1, mat="ger_skin")
    b.add_fin((0, 0.04, -0.36), 0.18, 0.18, 0.08, 0.014, sweep_z=-0.05, mat="ger_accent")

    ppiv = (0.0, 0.0, -0.50)
    b.set_group("propeller", ppiv)
    b.add_propeller(ppiv, 0.16, blades=2, axis_dir=-1.0, mat_hub="ger_metal", mat_blade="ger_carbon")
    return b


# ==============================================================================
# 25. ZALA LANCET-3 (Double Tandem X-Wing Loitering Munition)
# ==============================================================================
def build_lancet() -> ObjBuilder:
    mats = _drone_mats("lan", "#5b646d", "#1d2227", "#dfa11f")
    b = ObjBuilder("ZALA Lancet-3 Izdeliye 51/52", "lancet.mtl", mats)

    b.set_group("body", (0, 0, 0))
    # Hexagonal/beveled pencil fuselage + recessed optical glass nose cone
    fuse = [(-0.56, 0.0), (-0.50, 0.038), (0.36, 0.048), (0.50, 0.040), (0.59, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), fuse, segs=16, mat="lan_skin", smooth=True)
    b.add_tube((0, 0.0, 0.51), (0, 0.0, 0.55), 0.039, 0.031, segs=20, mat="lan_metal", inner_mat="lan_dark")
    b.add_sphere((0, 0.0, 0.54), 0.035, segs=16, rings=8, mat="lan_optic")
    b.add_cylinder((0, 0.048, 0.04), (0, 0.064, 0.04), 0.026, 0.022, segs=12, mat="lan_dark")
    # Equal/staggered tandem 45 deg cruciform X-wings (unmistakable Lancet silhouette!)
    for ang in (42.0, 138.0, 222.0, 318.0):
        b.add_fin((0.0, 0.0, 0.12), 0.37, 0.16, 0.075, 0.014, sweep_z=-0.04, tilt_x_deg=ang - 90.0, mat="lan_skin")
        b.add_fin((0.0, 0.0, -0.35), 0.27, 0.12, 0.055, 0.012, sweep_z=-0.03, tilt_x_deg=ang - 90.0, mat="lan_dark")

    ppiv = (0.0, 0.0, -0.58)
    b.set_group("propeller", ppiv)
    b.add_propeller(ppiv, 0.15, blades=2, axis_dir=-1.0, mat_hub="lan_metal", mat_blade="lan_carbon")
    return b


# ==============================================================================
# 26. AEROVIRONMENT SWITCHBLADE 600 (Tube-Launched Tandem Spring-Wing)
# ==============================================================================
def build_switchblade() -> ObjBuilder:
    mats = _drone_mats("swb", "#4e5648", "#1e2226", "#9c7c38")
    b = ObjBuilder("AeroVironment Switchblade 600", "switchblade.mtl", mats)

    b.set_group("body", (0, 0, 0))
    # Contoured ovoid body + raised upper avionics spine + stubby dual-lens EO gimbal nose + tail prop shroud
    fuse = [(-0.48, 0.0), (-0.42, 0.042), (0.38, 0.050), (0.49, 0.038), (0.55, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), fuse, segs=18, mat="swb_skin", smooth=True)
    b.add_beveled_box((0, 0.052, 0.04), (0.068, 0.038, 0.44), 0.012, mat="swb_dark")
    b.add_sphere((0, -0.015, 0.48), 0.036, segs=10, rings=6, mat="swb_optic")
    b.add_tube((0, 0.0, -0.52), (0, 0.0, -0.45), 0.082, 0.072, segs=20, mat="swb_dark", inner_mat="swb_metal")

    # Articulated folding tandem high/low spring wings (wing_left, wing_right, aft_left, aft_right)
    b.set_group("wing_left", (0.04, -0.01, 0.18))
    b.add_wing((0.04, -0.01, 0.18), 0.46, 0.10, 0.06, 0.014, 0.008, sweep_z=-0.06, dihedral_y=0.02, side=1, mat="swb_dark")
    b.set_group("wing_right", (-0.04, -0.01, 0.18))
    b.add_wing((-0.04, -0.01, 0.18), 0.46, 0.10, 0.06, 0.014, 0.008, sweep_z=-0.06, dihedral_y=0.02, side=-1, mat="swb_dark")
    b.set_group("aft_left", (0.03, 0.025, -0.26))
    b.add_wing((0.03, 0.025, -0.26), 0.38, 0.085, 0.05, 0.012, 0.007, sweep_z=-0.05, dihedral_y=0.03, side=1, mat="swb_dark")
    b.set_group("aft_right", (-0.03, 0.025, -0.26))
    b.add_wing((-0.03, 0.025, -0.26), 0.38, 0.085, 0.05, 0.012, 0.007, sweep_z=-0.05, dihedral_y=0.03, side=-1, mat="swb_dark")

    ppiv = (0.0, 0.0, -0.50)
    b.set_group("propeller", ppiv)
    b.add_propeller(ppiv, 0.14, blades=2, axis_dir=-1.0, mat_hub="swb_metal", mat_blade="swb_carbon")
    return b


# ==============================================================================
# 27. BAYKAR BAYRAKTAR TB2 (Blended SATCOM Hump + 4x MAM-L + Wheel Pants + Inverted-V Tail)
# ==============================================================================
def build_bayraktar() -> ObjBuilder:
    mats = _drone_mats("tb2", "#9098a0", "#20252b", "#f0b422")
    b = ObjBuilder("Baykar Bayraktar TB2 Tactical UCAV", "bayraktar.mtl", mats)

    b.set_group("body", (0, 0, 0))
    fuse = [(-0.46, 0.0), (-0.40, 0.056), (0.36, 0.068), (0.64, 0.048), (0.78, 0.0)]
    b.add_lathe((0, 0.02, 0), (0, 0, 1), fuse, segs=20, mat="tb2_skin", smooth=True)
    # Signature TB2 blended bulbous SATCOM radome hump fairing
    b.add_sphere((0, 0.075, 0.38), 0.070, segs=14, rings=8, mat="tb2_skin", scale=(0.95, 0.72, 1.90))
    # Blended high-aspect wings tapering cleanly to tips
    tb2_w = [
        (0.05, 0.0, 0.14, -0.10, 0.028),
        (1.08, 0.04, 0.03, -0.07, 0.012),
    ]
    b.add_lofted_wing(tb2_w, side=1, mat="tb2_skin")
    b.add_lofted_wing(tb2_w, side=-1, mat="tb2_skin")
    # 4 underwing pylons with ROKETSAN MAM-L laser-guided smart glide bombs
    for px in (-0.54, -0.30, 0.30, 0.54):
        b.add_box((px, -0.02, 0.03), (0.016, 0.035, 0.10), mat="tb2_dark")
        b.add_cylinder((px, -0.052, -0.09), (px, -0.052, 0.10), 0.018, 0.018, segs=10, mat="tb2_olive")
        b.add_cylinder((px, -0.052, 0.10), (px, -0.052, 0.15), 0.018, 0.0, segs=10, mat="tb2_accent", cap1=False)
    # Fixed tricycle landing gear with aerodynamic wheel pants/spats (signature TB2 feature!)
    b.add_cylinder((0, -0.03, 0.24), (0, -0.15, 0.28), 0.012, 0.010, segs=8, mat="tb2_metal")
    b.add_sphere((0, -0.17, 0.28), 0.032, segs=10, rings=6, mat="tb2_skin", scale=(0.65, 1.0, 1.6))
    for sx in (-1.0, 1.0):
        b.add_cylinder((sx * 0.06, -0.02, -0.14), (sx * 0.19, -0.16, -0.16), 0.012, 0.010, segs=8, mat="tb2_metal")
        b.add_sphere((sx * 0.20, -0.17, -0.16), 0.036, segs=10, rings=6, mat="tb2_skin", scale=(0.65, 1.0, 1.65))
    # Twin booms + joined inverted-V tailplane
    for sx in (-0.21, 0.21):
        b.add_cylinder((sx, 0.01, 0.02), (sx, 0.03, -0.88), 0.018, 0.014, segs=8, mat="tb2_skin")
        b.add_fin((sx, 0.03, -0.82), 0.24, 0.14, 0.07, 0.012, sweep_z=-0.04, tilt_x_deg=(-42.0 if sx < 0 else 42.0), mat="tb2_dark")
    b.add_wing((0.0, 0.19, -0.86), 0.20, 0.11, 0.08, 0.014, 0.010, sweep_z=-0.02, dihedral_y=0.0, side=1, mat="tb2_skin")
    b.add_wing((0.0, 0.19, -0.86), 0.20, 0.11, 0.08, 0.014, 0.010, sweep_z=-0.02, dihedral_y=0.0, side=-1, mat="tb2_skin")

    gpiv = (0.0, -0.068, 0.44)
    b.set_group("gimbal", gpiv)
    b.add_gimbal_turret(gpiv, 0.056, "tb2_dark", "tb2_metal", "tb2_optic")

    ppiv = (0.0, 0.02, -0.48)
    b.set_group("propeller", ppiv)
    b.add_propeller(ppiv, 0.21, blades=3, axis_dir=-1.0, mat_hub="tb2_metal", mat_blade="tb2_carbon")
    return b


DRONE_BUILDERS: Dict[str, callable] = {
    "fpv_drone": build_fpv_drone,
    "recon_drone": build_recon_drone,
    "relay_drone": build_relay_drone,
    "vampire_bomber": build_vampire_bomber,
    "sea_drone": build_sea_drone,
    "ugv_robot": build_ugv_robot,
    "shahed": build_shahed,
    "shahed_131": build_shahed_131,
    "jet_shahed": build_jet_shahed,
    "bober": build_bober,
    "lyutyi": build_lyutyi,
    "harop": build_harop,
    "gerbera": build_gerbera,
    "lancet": build_lancet,
    "switchblade": build_switchblade,
    "bayraktar": build_bayraktar,
}
