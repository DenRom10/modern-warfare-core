"""Smooth polygonal Wavefront .OBJ builders for all 18 distinct real-world missiles, glide bombs, and artillery shells."""

from __future__ import annotations

import math
from typing import Dict

from generate_obj_models import MaterialDef, ObjBuilder, hex_rgb


def _missile_mats(prefix: str, body_hex: str = "#dde2e7", band_hex: str = "#dfa11f", dark_hex: str = "#22272d", flame_hex: str = "#ffb43a") -> list[MaterialDef]:
    return [
        MaterialDef(f"{prefix}_body", hex_rgb(body_hex), roughness=0.38, metalness=0.18),
        MaterialDef(f"{prefix}_nose", hex_rgb("#2c333b"), roughness=0.28, metalness=0.45),
        MaterialDef(f"{prefix}_dark", hex_rgb(dark_hex), roughness=0.46, metalness=0.62),
        MaterialDef(f"{prefix}_steel", hex_rgb("#687482"), roughness=0.30, metalness=0.86),
        MaterialDef(f"{prefix}_band", hex_rgb(band_hex), roughness=0.42, metalness=0.22),
        MaterialDef(f"{prefix}_ua_blue", hex_rgb("#1f64c8"), roughness=0.38, metalness=0.12),
        MaterialDef(f"{prefix}_brass", hex_rgb("#c89e3c"), roughness=0.32, metalness=0.84),
        MaterialDef(f"{prefix}_optic", hex_rgb("#0b304d"), roughness=0.06, metalness=0.38),
        MaterialDef(f"{prefix}_flash", hex_rgb(flame_hex), roughness=0.10, metalness=0.00, emissive=hex_rgb(flame_hex), opacity=0.92),
    ]


# ==============================================================================
# 1. FGM-148 JAVELIN / STUGNA-P ATGM (Blunt IIR Seeker + Mid Cruciform Wings)
# ==============================================================================
def build_guided_missile() -> ObjBuilder:
    mats = _missile_mats("atgm", "#4f5b43", "#dfa11f")
    b = ObjBuilder("FGM-148 Javelin / Stugna-P ATGM", "guided_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.52, 0.056), (-0.42, 0.068), (0.34, 0.068), (0.44, 0.058), (0.50, 0.036)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=16, mat="atgm_body", smooth=True)
    b.add_sphere((0, 0, 0.49), 0.044, segs=14, rings=8, mat="atgm_optic")
    b.add_cylinder((0, 0, 0.24), (0, 0, 0.30), 0.070, 0.070, segs=16, mat="atgm_band", cap0=False, cap1=False)
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.04), 0.145, 0.20, 0.09, 0.011, sweep_z=-0.05, tilt_x_deg=ang - 90.0, mat="atgm_steel")
        b.add_fin((0, 0, -0.40), 0.125, 0.12, 0.06, 0.010, sweep_z=-0.03, tilt_x_deg=ang - 90.0, mat="atgm_dark")
    b.set_group("afterburner", (0, 0, -0.52))
    b.add_cylinder((0, 0, -0.52), (0, 0, -0.84), 0.048, 0.008, segs=12, mat="atgm_flash")
    return b


# ==============================================================================
# 2. MIM-104F PAC-3 MSE HIT-TO-KILL INTERCEPTOR (ACM Belt + Long Aft Strakes)
# ==============================================================================
def build_interceptor_missile() -> ObjBuilder:
    mats = _missile_mats("pac3", "#ebeff3", "#dfa11f")
    b = ObjBuilder("MIM-104F PAC-3 MSE Interceptor", "interceptor_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    # Slender hit-to-kill tube + raised 180-nozzle ACM attitude-control belt + sharp carbon tip
    prof = [(-0.62, 0.042), (-0.54, 0.052), (0.34, 0.052), (0.40, 0.044), (0.54, 0.018), (0.62, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=16, mat="pac3_body", smooth=True)
    # Raised metallic 180-nozzle ACM thruster collar near nose (PAC-3 signature!)
    b.add_cylinder((0, 0, 0.26), (0, 0, 0.35), 0.057, 0.057, segs=18, mat="pac3_steel")
    b.add_cylinder((0, 0, 0.18), (0, 0, 0.22), 0.054, 0.054, segs=16, mat="pac3_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.48), (0, 0, 0.62), 0.025, 0.0, segs=14, mat="pac3_nose", cap1=False)
    # 4 iconic long full-aft axial aerodynamic strake rails + 4 larger cropped aft MSE fins
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.10), 0.078, 0.64, 0.56, 0.010, sweep_z=-0.02, tilt_x_deg=ang - 90.0, mat="pac3_body")
        b.add_fin((0, 0, -0.52), 0.140, 0.15, 0.07, 0.011, sweep_z=-0.04, tilt_x_deg=ang - 90.0, mat="pac3_dark")
    b.set_group("afterburner", (0, 0, -0.62))
    b.add_cylinder((0, 0, -0.62), (0, 0, -0.98), 0.042, 0.006, segs=12, mat="pac3_flash")
    return b


# ==============================================================================
# 3. STORM SHADOW / SCALP-EG (Chined LO Trapezoid + Chisel IIR Nose + Flush Belly Scoop)
# ==============================================================================
def build_cruise_missile() -> ObjBuilder:
    mats = _missile_mats("str", "#636b73", "#d89a20")
    b = ObjBuilder("Storm Shadow / SCALP-EG Stealth Cruise Missile", "cruise_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    # Inverted trapezoid chined stealth body tapering cleanly to offset chisel nose
    hull = [
        (-0.80, 0.075, 0.085, -0.075, 0.015, 1.15),
        (-0.56, 0.112, 0.100, -0.092, 0.020, 1.12),
        ( 0.42, 0.114, 0.100, -0.092, 0.020, 1.12),
        ( 0.68, 0.085, 0.075, -0.070, 0.010, 1.05),
        ( 0.88, 0.026, 0.022, -0.032, -0.005, 0.85),
    ]
    b.add_lofted_hull(hull, mat="str_body")
    # Signature downward sapphire IIR seeker window tucked under chisel nose
    b.add_box((0, -0.042, 0.78), (0.068, 0.038, 0.09), mat="str_optic", rx=14.0)
    # Recessed conformal ventral engine inlet fairing + circular exhaust ring
    b.add_beveled_box((0, -0.105, -0.12), (0.11, 0.048, 0.54), 0.014, mat="str_dark")
    b.add_tube((0, 0, -0.86), (0, 0, -0.78), 0.062, 0.046, segs=14, mat="str_steel", inner_mat="str_dark")
    b.add_beveled_box((0, 0, 0.46), (0.232, 0.198, 0.055), 0.015, mat="str_band")
    # Vertical fin + downward canted horizontal tailplanes
    b.add_fin((0, 0.08, -0.68), 0.24, 0.24, 0.10, 0.014, sweep_z=-0.07, mat="str_dark")
    b.add_wing((0.08, -0.01, -0.68), 0.24, 0.22, 0.10, 0.014, 0.008, sweep_z=-0.06, dihedral_y=-0.03, side=1, mat="str_dark")
    b.add_wing((-0.08, -0.01, -0.68), 0.24, 0.22, 0.10, 0.014, 0.008, sweep_z=-0.06, dihedral_y=-0.03, side=-1, mat="str_dark")

    # High-shoulder swept unfolding stealth wings (wing_left / wing_right)
    b.set_group("wing_left", (0.08, 0.085, 0.08))
    b.add_wing((0.08, 0.085, 0.08), 0.74, 0.20, 0.09, 0.024, 0.010, sweep_z=-0.18, dihedral_y=-0.01, side=1, mat="str_body")
    b.set_group("wing_right", (-0.08, 0.085, 0.08))
    b.add_wing((-0.08, 0.085, 0.08), 0.74, 0.20, 0.09, 0.024, 0.010, sweep_z=-0.18, dihedral_y=-0.01, side=-1, mat="str_body")

    b.set_group("afterburner", (0, 0, -0.86))
    b.add_cylinder((0, 0, -0.86), (0, 0, -1.24), 0.056, 0.010, segs=14, mat="str_flash")
    return b


# ==============================================================================
# 4. TAURUS KEPD 350 (Chunky Box-Stealth Cross-Section + Blunt Nose + Twin V-Tail)
# ==============================================================================
def build_taurus_missile() -> ObjBuilder:
    mats = _missile_mats("tau", "#535b63", "#dfa11f")
    b = ObjBuilder("TAURUS KEPD 350 Cruise Missile", "taurus_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    # Rectangular rounded stealth fuselage + distinct blunt IIR radome nose (NOT a wedge!)
    hull = [
        (-0.76, 0.088, 0.090, -0.086, 0.0, 0.88),
        (-0.50, 0.118, 0.105, -0.098, 0.0, 0.88),
        ( 0.48, 0.118, 0.105, -0.098, 0.0, 0.88),
        ( 0.72, 0.092, 0.082, -0.078, 0.0, 0.80),
        ( 0.83, 0.048, 0.044, -0.044, 0.0, 0.70),
    ]
    b.add_lofted_hull(hull, mat="tau_body")
    b.add_sphere((0, 0.0, 0.81), 0.052, segs=14, rings=8, mat="tau_dark", scale=(1.0, 0.9, 1.15))
    b.add_beveled_box((0, -0.11, 0.08), (0.11, 0.052, 0.46), 0.014, mat="tau_dark")
    b.add_tube((0, 0, -0.82), (0, 0, -0.74), 0.064, 0.046, segs=14, mat="tau_steel", inner_mat="tau_dark")
    b.add_beveled_box((0, 0, 0.42), (0.242, 0.210, 0.055), 0.015, mat="tau_band")
    # Signature TAURUS swept outward twin canted tail fins + horizontal tailplanes
    for sx in (-1.0, 1.0):
        b.add_fin((sx * 0.06, 0.08, -0.66), 0.22, 0.21, 0.095, 0.014, sweep_z=-0.06, tilt_x_deg=-sx * 32.0, mat="tau_dark")
        b.add_wing((sx * 0.08, -0.01, -0.66), 0.22, 0.21, 0.095, 0.014, 0.008, sweep_z=-0.05, dihedral_y=0.0, side=int(sx), mat="tau_dark")

    b.set_group("wing_left", (0.08, 0.095, 0.06))
    b.add_wing((0.08, 0.095, 0.06), 0.70, 0.20, 0.09, 0.024, 0.010, sweep_z=-0.16, dihedral_y=-0.01, side=1, mat="tau_body")
    b.set_group("wing_right", (-0.08, 0.095, 0.06))
    b.add_wing((-0.08, 0.095, 0.06), 0.70, 0.20, 0.09, 0.024, 0.010, sweep_z=-0.16, dihedral_y=-0.01, side=-1, mat="tau_body")

    b.set_group("afterburner", (0, 0, -0.82))
    b.add_cylinder((0, 0, -0.82), (0, 0, -1.20), 0.058, 0.010, segs=14, mat="tau_flash")
    return b


# ==============================================================================
# 5. BGM-109 TOMAHAWK BLOCK V (Tubular Body + Proud Belly Inlet + Straight Wings)
# ==============================================================================
def build_tomahawk_missile() -> ObjBuilder:
    mats = _missile_mats("tlm", "#d4dae0", "#d44628")
    b = ObjBuilder("BGM-109 Tomahawk Block V", "tomahawk_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    # Smooth circular fuselage + DSMAC nose dome + proud aft ventral F107 turbofan scoop
    prof = [(-0.78, 0.058), (-0.64, 0.082), (0.60, 0.082), (0.72, 0.072), (0.80, 0.044), (0.84, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=18, mat="tlm_body", smooth=True)
    b.add_cylinder((0, 0, 0.42), (0, 0, 0.48), 0.084, 0.084, segs=18, mat="tlm_band", cap0=False, cap1=False)
    # Proud rear belly Williams F107 inlet nacelle
    b.add_beveled_box((0, -0.10, -0.34), (0.092, 0.065, 0.42), 0.018, mat="tlm_dark")
    b.add_cylinder((0, -0.10, -0.16), (0, -0.10, -0.12), 0.040, 0.040, segs=12, mat="tlm_optic")
    b.add_tube((0, 0, -0.82), (0, 0, -0.76), 0.058, 0.042, segs=14, mat="tlm_steel", inner_mat="tlm_dark")
    # 4 symmetric + cruciform aft tail stabilizers
    for ang in (0.0, 90.0, 180.0, 270.0):
        b.add_fin((0, 0, -0.68), 0.21, 0.17, 0.08, 0.012, sweep_z=-0.04, tilt_x_deg=ang, mat="tlm_dark")

    # Signature BGM-109 STRAIGHT unswept high-aspect wings!
    b.set_group("wing_left", (0.07, 0.0, 0.04))
    b.add_wing((0.07, 0.0, 0.04), 0.66, 0.15, 0.10, 0.020, 0.010, sweep_z=-0.02, dihedral_y=0.0, side=1, mat="tlm_body")
    b.set_group("wing_right", (-0.07, 0.0, 0.04))
    b.add_wing((-0.07, 0.0, 0.04), 0.66, 0.15, 0.10, 0.020, 0.010, sweep_z=-0.02, dihedral_y=0.0, side=-1, mat="tlm_body")

    b.set_group("afterburner", (0, 0, -0.82))
    b.add_cylinder((0, 0, -0.82), (0, 0, -1.20), 0.050, 0.008, segs=14, mat="tlm_flash")
    return b


# ==============================================================================
# 6. RK-360MC NEPTUNE (Circular Hull + Hooded Belly Jet Pod + Booster Ring)
# ==============================================================================
def build_neptune_missile() -> ObjBuilder:
    mats = _missile_mats("nep", "#7a8288", "#f0b422")
    b = ObjBuilder("R-360 Neptune Anti-Ship Missile", "neptune_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.78, 0.068), (-0.64, 0.088), (0.48, 0.088), (0.64, 0.068), (0.76, 0.030), (0.82, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=18, mat="nep_body", smooth=True)
    # Ukrainian tactical markings
    b.add_cylinder((0, 0, 0.36), (0, 0, 0.42), 0.090, 0.090, segs=18, mat="nep_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.30), (0, 0, 0.36), 0.090, 0.090, segs=18, mat="nep_ua_blue", cap0=False, cap1=False)
    # Prominent hooded ventral MS-400 turbofan intake pod + separation booster collar
    b.add_cylinder((0, -0.095, -0.22), (0, -0.095, 0.22), 0.044, 0.048, segs=14, mat="nep_dark")
    b.add_cylinder((0, -0.095, 0.19), (0, -0.095, 0.24), 0.042, 0.042, segs=12, mat="nep_optic")
    b.add_cylinder((0, 0, -0.58), (0, 0, -0.54), 0.093, 0.093, segs=16, mat="nep_steel", cap0=False, cap1=False)
    for ang in (0.0, 90.0, 180.0, 270.0):
        b.add_fin((0, 0, -0.66), 0.21, 0.16, 0.08, 0.012, sweep_z=-0.04, tilt_x_deg=ang, mat="nep_dark")

    # Cruciform vertical fins + articulated folding horizontal mid-wings
    for ang in (0.0, 180.0):
        b.add_fin((0, 0, 0.04), 0.26, 0.18, 0.09, 0.013, sweep_z=-0.06, tilt_x_deg=ang, mat="nep_body")
    b.set_group("wing_left", (0.08, 0.0, 0.04))
    b.add_wing((0.08, 0.0, 0.04), 0.60, 0.19, 0.09, 0.022, 0.010, sweep_z=-0.12, dihedral_y=0.0, side=1, mat="nep_body")
    b.set_group("wing_right", (-0.08, 0.0, 0.04))
    b.add_wing((-0.08, 0.0, 0.04), 0.60, 0.19, 0.09, 0.022, 0.010, sweep_z=-0.12, dihedral_y=0.0, side=-1, mat="nep_body")

    b.set_group("afterburner", (0, 0, -0.78))
    b.add_cylinder((0, 0, -0.78), (0, 0, -1.18), 0.056, 0.008, segs=14, mat="nep_flash")
    return b


# ==============================================================================
# 7. PALIANYTSIA ROCKET-DRONE (Twin Flush Side Intakes + V-Tail + Straight Swept Wing)
# ==============================================================================
def build_palianytsia_missile() -> ObjBuilder:
    mats = _missile_mats("pal", "#e1e6ea", "#f0b422")
    b = ObjBuilder("Palianytsia Jet Drone-Missile", "palianytsia_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.70, 0.052), (-0.56, 0.076), (0.36, 0.076), (0.56, 0.052), (0.70, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=16, mat="pal_body", smooth=True)
    b.add_cylinder((0, 0, 0.28), (0, 0, 0.34), 0.078, 0.078, segs=16, mat="pal_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.22), (0, 0, 0.28), 0.078, 0.078, segs=16, mat="pal_ua_blue", cap0=False, cap1=False)
    # Flush side cheek NACA turbojet air intakes + signature V-tail!
    for sx in (-0.078, 0.078):
        b.add_beveled_box((sx, 0.0, -0.24), (0.042, 0.056, 0.26), 0.010, mat="pal_dark")
        b.add_box((sx, 0.0, -0.105), (0.030, 0.042, 0.018), mat="pal_optic")
    b.add_fin((0.02, 0.05, -0.60), 0.22, 0.16, 0.08, 0.012, sweep_z=-0.05, tilt_x_deg=-38.0, mat="pal_dark")
    b.add_fin((-0.02, 0.05, -0.60), 0.22, 0.16, 0.08, 0.012, sweep_z=-0.05, tilt_x_deg=38.0, mat="pal_dark")

    b.set_group("wing_left", (0.07, 0.02, 0.04))
    b.add_wing((0.07, 0.02, 0.04), 0.56, 0.17, 0.08, 0.020, 0.009, sweep_z=-0.10, dihedral_y=0.01, side=1, mat="pal_body")
    b.set_group("wing_right", (-0.07, 0.02, 0.04))
    b.add_wing((-0.07, 0.02, 0.04), 0.56, 0.17, 0.08, 0.020, 0.009, sweep_z=-0.10, dihedral_y=0.01, side=-1, mat="pal_body")

    b.set_group("afterburner", (0, 0, -0.70))
    b.add_cylinder((0, 0, -0.70), (0, 0, -1.06), 0.046, 0.008, segs=12, mat="pal_flash")
    return b


# ==============================================================================
# 8. TREMBITA PULSEJET CRUISE MISSILE (Dorsal Stainless Argus Pipe + Faceted Hull)
# ==============================================================================
def build_trembita_missile() -> ObjBuilder:
    mats = _missile_mats("trm", "#6e776c", "#e5a620")
    b = ObjBuilder("Trembita Pulsejet Cruise Missile", "trembita_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    # Faceted compact fiberglass warhead hull underneath
    hull = [
        (-0.46, 0.068, 0.055, -0.075, -0.01, 0.86),
        ( 0.34, 0.074, 0.055, -0.080, -0.01, 0.86),
        ( 0.62, 0.020, 0.018, -0.022,  0.00, 0.70),
    ]
    b.add_lofted_hull(hull, mat="trm_body")
    # Iconic oversized top-mounted Argus-type pulsejet pipe (flared intake bell + combustion drum + long tailcone)
    pulse_prof = [
        (-0.72, 0.046), (-0.18, 0.054), (0.04, 0.078), (0.28, 0.078), (0.36, 0.058),
    ]
    b.add_lathe((0, 0.145, 0.0), (0, 0, 1), pulse_prof, segs=18, mat="trm_steel", smooth=True)
    b.add_tube((0, 0.145, 0.33), (0, 0.145, 0.39), 0.060, 0.045, segs=16, mat="trm_steel", inner_mat="trm_dark")
    b.add_cylinder((0, 0.05, 0.14), (0, 0.12, 0.14), 0.016, 0.016, segs=8, mat="trm_dark")
    b.add_cylinder((0, 0.05, -0.26), (0, 0.12, -0.26), 0.016, 0.016, segs=8, mat="trm_dark")
    b.add_fin((0, 0.04, -0.36), 0.16, 0.15, 0.07, 0.012, sweep_z=-0.04, mat="trm_band")

    b.set_group("wing_left", (0.07, -0.01, 0.02))
    b.add_wing((0.07, -0.01, 0.02), 0.56, 0.18, 0.08, 0.020, 0.010, sweep_z=-0.12, dihedral_y=0.02, side=1, mat="trm_body")
    b.set_group("wing_right", (-0.07, -0.01, 0.02))
    b.add_wing((-0.07, -0.01, 0.02), 0.56, 0.18, 0.08, 0.020, 0.010, sweep_z=-0.12, dihedral_y=0.02, side=-1, mat="trm_body")

    b.set_group("afterburner", (0, 0.145, -0.72))
    b.add_cylinder((0, 0.145, -0.72), (0, 0.145, -1.12), 0.052, 0.008, segs=12, mat="trm_flash")
    return b


# ==============================================================================
# 9. FAB-500 M-62 + UMPK / JDAM-ER (Blunt Drum Nose + Box-Ring Tail + Pop-Out Glider Wings)
# ==============================================================================
def build_glide_bomb() -> ObjBuilder:
    mats = _missile_mats("glb", "#5a6354", "#dfa11f")
    b = ObjBuilder("FAB-500 + UMPK / JDAM-ER Glide Bomb", "glide_bomb.mtl", mats)
    b.set_group("body", (0, 0, 0))
    # Authentic blunt FAB-500 ballistic drum + boat-tail + box-ring stabilizer!
    bomb_prof = [(-0.52, 0.056), (-0.34, 0.106), (0.28, 0.108), (0.42, 0.095), (0.50, 0.068), (0.53, 0.032), (0.54, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), bomb_prof, segs=18, mat="glb_body", smooth=True)
    b.add_cylinder((0, 0, 0.50), (0, 0, 0.57), 0.024, 0.018, segs=10, mat="glb_brass")
    b.add_cylinder((0, 0, 0.24), (0, 0, 0.30), 0.110, 0.110, segs=18, mat="glb_band", cap0=False, cap1=False)
    # UMPK dorsal wing-pack carrier spine + signature FAB-500 annular box-ring tail
    b.add_beveled_box((0, 0.115, 0.02), (0.092, 0.055, 0.74), 0.014, mat="glb_steel")
    b.add_box_tail((0, 0, -0.45), 0.115, 0.14, 0.012, mat="glb_dark")

    b.set_group("wing_left", (0.04, 0.13, 0.04))
    b.add_wing((0.04, 0.13, 0.04), 0.84, 0.16, 0.085, 0.020, 0.010, sweep_z=-0.10, dihedral_y=0.03, side=1, mat="glb_steel")
    b.set_group("wing_right", (-0.04, 0.13, 0.04))
    b.add_wing((-0.04, 0.13, 0.04), 0.84, 0.16, 0.085, 0.020, 0.010, sweep_z=-0.10, dihedral_y=0.03, side=-1, mat="glb_steel")
    return b


# ==============================================================================
# 10. MGM-140 ATACMS (Wide Booster + Dorsal Raceway Spine + Clipped Fins)
# ==============================================================================
def build_ballistic_missile() -> ObjBuilder:
    mats = _missile_mats("atac", "#4c5a43", "#e2a824")
    b = ObjBuilder("MGM-140 ATACMS Ballistic Missile", "ballistic_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.92, 0.120), (-0.78, 0.148), (0.50, 0.148), (0.72, 0.105), (0.86, 0.048), (0.93, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=18, mat="atac_body", smooth=True)
    # Full-length dorsal umbilical cable raceway spine (ATACMS signature!)
    b.add_beveled_box((0, 0.152, -0.10), (0.052, 0.038, 1.34), 0.010, mat="atac_steel")
    b.add_cylinder((0, 0, 0.42), (0, 0, 0.48), 0.151, 0.151, segs=18, mat="atac_band", cap0=False, cap1=False)
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.78), 0.25, 0.24, 0.11, 0.014, sweep_z=-0.05, tilt_x_deg=ang - 90.0, mat="atac_dark")
    b.set_group("afterburner", (0, 0, -0.92))
    b.add_cylinder((0, 0, -0.92), (0, 0, -1.52), 0.115, 0.016, segs=14, mat="atac_flash")
    return b


# ==============================================================================
# 11. 9M723 ISKANDER-M (Smooth Quasi-Ballistic Biconic + Twin Conduits)
# ==============================================================================
def build_iskander_missile() -> ObjBuilder:
    mats = _missile_mats("isk", "#3e4836", "#d44628")
    b = ObjBuilder("9M723 Iskander-M Quasi-Ballistic", "iskander_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    # Authentic smooth Iskander biconic taper + long sharp RF tip
    prof = [(-0.98, 0.125), (-0.84, 0.152), (0.28, 0.152), (0.62, 0.115), (0.86, 0.048), (1.00, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=18, mat="isk_body", smooth=True)
    b.add_cylinder((0, 0, 0.80), (0, 0, 1.00), 0.055, 0.0, segs=14, mat="isk_nose", cap1=False)
    b.add_cylinder((0, 0, 0.24), (0, 0, 0.30), 0.155, 0.155, segs=18, mat="isk_band", cap0=False, cap1=False)
    # Twin side telemetry cable raceway conduits
    for sx in (-0.152, 0.152):
        b.add_beveled_box((sx, 0, -0.22), (0.032, 0.038, 1.10), 0.008, mat="isk_steel")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.80), 0.24, 0.28, 0.14, 0.014, sweep_z=-0.06, tilt_x_deg=ang - 90.0, mat="isk_dark")
    b.set_group("afterburner", (0, 0, -0.98))
    b.add_cylinder((0, 0, -0.98), (0, 0, -1.58), 0.118, 0.016, segs=14, mat="isk_flash")
    return b


# ==============================================================================
# 12. KH-47M2 KINZHAL HYPERSONIC (Slender High-Fineness + Plasma Blue Wake)
# ==============================================================================
def build_hypersonic_missile() -> ObjBuilder:
    mats = _missile_mats("kinz", "#20242a", "#dc3c28", flame_hex="#5cb8ff")
    b = ObjBuilder("Kh-47M2 Kinzhal Hypersonic", "hypersonic_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-1.02, 0.098), (-0.88, 0.118), (0.30, 0.118), (0.72, 0.072), (1.04, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=18, mat="kinz_body", smooth=True)
    # Flush dorsal telemetry spine + sharp black C-C thermal-ablation nosecone
    b.add_beveled_box((0, 0.122, -0.22), (0.044, 0.028, 1.05), 0.008, mat="kinz_steel")
    b.add_cylinder((0, 0, 0.72), (0, 0, 1.04), 0.072, 0.0, segs=16, mat="kinz_nose", cap1=False)
    b.add_cylinder((0, 0, 0.22), (0, 0, 0.28), 0.121, 0.121, segs=18, mat="kinz_band", cap0=False, cap1=False)
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.82), 0.26, 0.34, 0.10, 0.012, sweep_z=-0.10, tilt_x_deg=ang - 90.0, mat="kinz_steel")
    b.set_group("afterburner", (0, 0, -1.02))
    b.add_cylinder((0, 0, -1.02), (0, 0, -1.72), 0.095, 0.010, segs=14, mat="kinz_flash")
    return b


# ==============================================================================
# 13. OTRK SAPSAN / HRIM-2 (Heavy Stepped RV Stage + Wide Fin Cluster)
# ==============================================================================
def build_sapsan_missile() -> ObjBuilder:
    mats = _missile_mats("sap", "#4c5942", "#f0b422")
    b = ObjBuilder("OTRK Sapsan / Hrim-2 Ballistic", "sapsan_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [
        (-1.04, 0.135), (-0.88, 0.165), (0.34, 0.165),
        (0.42, 0.145), (0.74, 0.098), (0.94, 0.042), (1.04, 0.0),
    ]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=18, mat="sap_body", smooth=True)
    b.add_cylinder((0, 0, 0.30), (0, 0, 0.36), 0.168, 0.168, segs=18, mat="sap_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.24), (0, 0, 0.30), 0.168, 0.168, segs=18, mat="sap_ua_blue", cap0=False, cap1=False)
    b.add_beveled_box((0, 0.168, -0.25), (0.048, 0.036, 1.15), 0.010, mat="sap_steel")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.84), 0.28, 0.28, 0.12, 0.015, sweep_z=-0.06, tilt_x_deg=ang - 90.0, mat="sap_dark")
    b.set_group("afterburner", (0, 0, -1.04))
    b.add_cylinder((0, 0, -1.04), (0, 0, -1.68), 0.128, 0.018, segs=14, mat="sap_flash")
    return b


# ==============================================================================
# 14. LOCKHEED MARTIN PrSM (Precision Strike Missile — Sleek Modern LO Body)
# ==============================================================================
def build_prsm_missile() -> ObjBuilder:
    mats = _missile_mats("prsm", "#4d5648", "#e5a620")
    b = ObjBuilder("Lockheed Martin PrSM Increment 1", "prsm_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    # Contoured stealth-tapered tactical missile body fitting twin MLRS pod cells
    prof = [(-0.88, 0.095), (-0.74, 0.115), (0.42, 0.115), (0.68, 0.072), (0.88, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=16, mat="prsm_body", smooth=True)
    b.add_cylinder((0, 0, 0.32), (0, 0, 0.37), 0.117, 0.117, segs=16, mat="prsm_band", cap0=False, cap1=False)
    for sx in (-0.114, 0.114):
        b.add_beveled_box((sx, 0, -0.15), (0.024, 0.032, 0.96), 0.008, mat="prsm_dark")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.74), 0.18, 0.22, 0.09, 0.012, sweep_z=-0.05, tilt_x_deg=ang - 90.0, mat="prsm_dark")
    b.set_group("afterburner", (0, 0, -0.88))
    b.add_cylinder((0, 0, -0.88), (0, 0, -1.38), 0.090, 0.012, segs=14, mat="prsm_flash")
    return b


# ==============================================================================
# 15. M31 GMLRS 227MM (Long Tube + 4 Nose GPS Canards + 4 Compact Tail Fins)
# ==============================================================================
def build_gmlrs_missile() -> ObjBuilder:
    mats = _missile_mats("gml", "#565f50", "#dfa11f")
    b = ObjBuilder("M31 GMLRS 227mm Precision Rocket", "gmlrs_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.74, 0.068), (-0.64, 0.082), (0.48, 0.082), (0.62, 0.054), (0.74, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=16, mat="gml_body", smooth=True)
    b.add_cylinder((0, 0, 0.36), (0, 0, 0.41), 0.084, 0.084, segs=16, mat="gml_band", cap0=False, cap1=False)
    # 4 iconic small GMLRS nose GPS guidance canards + 4 aft wrap-around curved tail fins
    for ang in (0.0, 90.0, 180.0, 270.0):
        b.add_fin((0, 0, 0.44), 0.125, 0.095, 0.040, 0.010, sweep_z=-0.02, tilt_x_deg=ang, mat="gml_steel")
        b.add_fin((0, 0, -0.62), 0.135, 0.16, 0.08, 0.011, sweep_z=-0.03, tilt_x_deg=ang, mat="gml_dark")
    b.set_group("afterburner", (0, 0, -0.74))
    b.add_cylinder((0, 0, -0.74), (0, 0, -1.16), 0.066, 0.008, segs=12, mat="gml_flash")
    return b


# ==============================================================================
# 16. AGM-88 HARM ANTI-RADIATION MISSILE (White Hull + 4 Mid Delta Wings + 4 Tail Fins)
# ==============================================================================
def build_harm_missile() -> ObjBuilder:
    mats = _missile_mats("harm", "#e6eaee", "#dfa11f")
    b = ObjBuilder("AGM-88 HARM Anti-Radiation Missile", "harm_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.71, 0.072), (-0.58, 0.088), (0.44, 0.088), (0.58, 0.064), (0.68, 0.026), (0.72, 0.0)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=16, mat="harm_body", smooth=True)
    # Blunt passive-RF dielectric radome + twin identification stripes
    b.add_cylinder((0, 0, 0.48), (0, 0, 0.72), 0.078, 0.0, segs=14, mat="harm_body", cap1=False)
    b.add_cylinder((0, 0, 0.34), (0, 0, 0.39), 0.090, 0.090, segs=16, mat="harm_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.28), (0, 0, 0.32), 0.090, 0.090, segs=16, mat="harm_dark", cap0=False, cap1=False)
    # Signature 4 large mid-body clipped-delta cruciform wings + 4 smaller rear control fins
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.02), 0.24, 0.32, 0.11, 0.012, sweep_z=-0.08, tilt_x_deg=ang - 90.0, mat="harm_steel")
        b.add_fin((0, 0, -0.58), 0.145, 0.14, 0.07, 0.011, sweep_z=-0.04, tilt_x_deg=ang - 90.0, mat="harm_dark")
    b.set_group("afterburner", (0, 0, -0.71))
    b.add_cylinder((0, 0, -0.71), (0, 0, -1.14), 0.066, 0.008, segs=12, mat="harm_flash")
    return b


# ==============================================================================
# 17. FIM-92 STINGER MANPADS (Slender Tube + IR/UV Rosette Nose + Rectangular Canards)
# ==============================================================================
def build_manpads_missile() -> ObjBuilder:
    mats = _missile_mats("stng", "#49563e", "#dfa11f")
    b = ObjBuilder("FIM-92 Stinger MANPADS Missile", "manpads_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.46, 0.038), (-0.38, 0.044), (0.34, 0.044), (0.42, 0.036)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=14, mat="stng_body", smooth=True)
    # Translucent dark-sapphire IR/UV rosette dome + brass collar
    b.add_sphere((0, 0, 0.42), 0.035, segs=12, rings=6, mat="stng_optic")
    b.add_cylinder((0, 0, 0.22), (0, 0, 0.26), 0.046, 0.046, segs=14, mat="stng_band", cap0=False, cap1=False)
    for ang in (0.0, 90.0, 180.0, 270.0):
        b.add_fin((0, 0, 0.30), 0.088, 0.065, 0.048, 0.008, sweep_z=0.0, tilt_x_deg=ang, mat="stng_steel")
        b.add_fin((0, 0, -0.36), 0.095, 0.11, 0.06, 0.009, sweep_z=-0.02, tilt_x_deg=ang, mat="stng_dark")
    b.set_group("afterburner", (0, 0, -0.46))
    b.add_cylinder((0, 0, -0.46), (0, 0, -0.74), 0.036, 0.005, segs=10, mat="stng_flash")
    return b


# ==============================================================================
# 18. 155MM M795 ARTILLERY SHELL (Secant Ogive + Brass Fuze + Copper Driving Band)
# ==============================================================================
def build_artillery_shell() -> ObjBuilder:
    mats = _missile_mats("art", "#546243", "#c8a03c")
    b = ObjBuilder("155mm M795 / Excalibur HE-BB Projectile", "artillery_shell.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [
        (-0.34, 0.068),
        (-0.24, 0.086),
        ( 0.06, 0.086),
        ( 0.24, 0.062),
        ( 0.36, 0.024),
        ( 0.42, 0.0),
    ]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=18, mat="art_body", smooth=True, close_bottom=True)
    b.add_cylinder((0, 0, -0.22), (0, 0, -0.17), 0.090, 0.090, segs=18, mat="art_brass", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.03), (0, 0, 0.07), 0.088, 0.088, segs=18, mat="art_band", cap0=False, cap1=False)
    # Stepped M739A1 brass/aluminum proximity nose fuze
    b.add_cylinder((0, 0, 0.31), (0, 0, 0.36), 0.036, 0.028, segs=14, mat="art_steel")
    b.add_cylinder((0, 0, 0.36), (0, 0, 0.44), 0.026, 0.0, segs=14, mat="art_brass", cap1=False)

    b.set_group("afterburner", (0, 0, -0.34))
    b.add_cylinder((0, 0, -0.34), (0, 0, -0.54), 0.052, 0.008, segs=12, mat="art_flash")
    return b


MISSILE_BUILDERS: Dict[str, callable] = {
    "guided_missile": build_guided_missile,
    "interceptor_missile": build_interceptor_missile,
    "cruise_missile": build_cruise_missile,
    "ballistic_missile": build_ballistic_missile,
    "hypersonic_missile": build_hypersonic_missile,
    "glide_bomb": build_glide_bomb,
    "neptune_missile": build_neptune_missile,
    "taurus_missile": build_taurus_missile,
    "tomahawk_missile": build_tomahawk_missile,
    "palianytsia_missile": build_palianytsia_missile,
    "trembita_missile": build_trembita_missile,
    "iskander_missile": build_iskander_missile,
    "gmlrs_missile": build_gmlrs_missile,
    "prsm_missile": build_prsm_missile,
    "sapsan_missile": build_sapsan_missile,
    "harm_missile": build_harm_missile,
    "manpads_missile": build_manpads_missile,
    "artillery_shell": build_artillery_shell,
}
