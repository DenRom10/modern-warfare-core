"""High-detail realistic Wavefront .OBJ builders for all 18 real-world missiles, glide bombs, and artillery shells."""

from __future__ import annotations

from typing import Dict

from generate_obj_models import MaterialDef, ObjBuilder, hex_rgb


def _missile_mats(prefix: str, body_hex: str = "#9ea6ad", band_hex: str = "#9b7b38", dark_hex: str = "#1f2429", flame_hex: str = "#ffb43a") -> list[MaterialDef]:
    return [
        MaterialDef(f"{prefix}_body", hex_rgb(body_hex), roughness=0.62, metalness=0.16),
        MaterialDef(f"{prefix}_nose", hex_rgb("#262c33"), roughness=0.44, metalness=0.42),
        MaterialDef(f"{prefix}_dark", hex_rgb(dark_hex), roughness=0.64, metalness=0.58),
        MaterialDef(f"{prefix}_steel", hex_rgb("#525c66"), roughness=0.40, metalness=0.84),
        MaterialDef(f"{prefix}_band", hex_rgb(band_hex), roughness=0.66, metalness=0.14),
        MaterialDef(f"{prefix}_ua_blue", hex_rgb("#294c7a"), roughness=0.62, metalness=0.10),
        MaterialDef(f"{prefix}_brass", hex_rgb("#967938"), roughness=0.42, metalness=0.78),
        MaterialDef(f"{prefix}_optic", hex_rgb("#092236"), roughness=0.08, metalness=0.40),
        MaterialDef(f"{prefix}_flash", hex_rgb(flame_hex), roughness=0.10, metalness=0.00, emissive=hex_rgb(flame_hex), opacity=0.92),
    ]


# ==============================================================================
# 1. FGM-148 JAVELIN / STUGNA-P ATGM (Hemispherical IIR Seeker + Folding Mid Wings)
# ==============================================================================
def build_guided_missile() -> ObjBuilder:
    mats = _missile_mats("atgm", "#4f5b43", "#9b7b38")
    b = ObjBuilder("FGM-148 Javelin / Stugna-P ATGM", "guided_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.52, 0.056), (-0.46, 0.068), (0.34, 0.068), (0.44, 0.056), (0.49, 0.044)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=20, mat="atgm_body", smooth=True)
    # Recessed sapphire IIR seeker dome with metallic bezel
    b.add_tube((0, 0, 0.46), (0, 0, 0.505), 0.047, 0.039, segs=18, mat="atgm_steel", inner_mat="atgm_dark")
    b.add_sphere((0, 0, 0.49), 0.042, segs=18, rings=10, mat="atgm_optic")
    b.add_cylinder((0, 0, 0.24), (0, 0, 0.30), 0.070, 0.070, segs=20, mat="atgm_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, -0.08), (0, 0, -0.05), 0.070, 0.070, segs=20, mat="atgm_dark", cap0=False, cap1=False)
    b.add_exhaust_nozzle((0, 0, -0.54), (0, 0, 1), 0.054, 0.036, 0.06, segs=18, mat_outer="atgm_steel", mat_inner="atgm_dark")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.04), 0.145, 0.20, 0.09, 0.011, sweep_z=-0.05, tilt_x_deg=ang - 90.0, mat="atgm_steel")
        b.add_fin((0, 0, -0.40), 0.125, 0.12, 0.06, 0.010, sweep_z=-0.03, tilt_x_deg=ang - 90.0, mat="atgm_dark")
    b.set_group("afterburner", (0, 0, -0.52))
    b.add_cylinder((0, 0, -0.52), (0, 0, -0.84), 0.046, 0.008, segs=14, mat="atgm_flash")
    return b


# ==============================================================================
# 2. MIM-104F PAC-3 MSE HIT-TO-KILL INTERCEPTOR (ACM Belt + Long Aft Strakes)
# ==============================================================================
def build_interceptor_missile() -> ObjBuilder:
    mats = _missile_mats("pac3", "#b0b7bd", "#9b7b38")
    b = ObjBuilder("MIM-104F PAC-3 MSE Interceptor", "interceptor_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.62, 0.042), (-0.54, 0.052), (0.34, 0.052), (0.38, 0.046)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=20, mat="pac3_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.38), (0, 0, 1), 0.046, 0.24, segs=20, steps=8, mat="pac3_nose", power=0.62)
    b.add_cylinder((0, 0, 0.26), (0, 0, 0.35), 0.057, 0.057, segs=20, mat="pac3_steel")
    b.add_bolt_ring((0, 0, 0.30), (0, 0, 1), 0.056, 12, 0.004, 0.010, "pac3_dark")
    b.add_cylinder((0, 0, 0.18), (0, 0, 0.22), 0.054, 0.054, segs=20, mat="pac3_band", cap0=False, cap1=False)
    b.add_dorsal_raceway(-0.50, 0.24, 0.053, 0.018, 0.012, mat="pac3_steel")
    b.add_exhaust_nozzle((0, 0, -0.64), (0, 0, 1), 0.042, 0.028, 0.05, segs=18, mat_outer="pac3_steel", mat_inner="pac3_dark")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.10), 0.078, 0.64, 0.56, 0.010, sweep_z=-0.02, tilt_x_deg=ang - 90.0, mat="pac3_body")
        b.add_fin((0, 0, -0.52), 0.140, 0.15, 0.07, 0.011, sweep_z=-0.04, tilt_x_deg=ang - 90.0, mat="pac3_dark")
    b.set_group("afterburner", (0, 0, -0.62))
    b.add_cylinder((0, 0, -0.62), (0, 0, -0.98), 0.042, 0.006, segs=14, mat="pac3_flash")
    return b


# ==============================================================================
# 3. STORM SHADOW / SCALP-EG (Chined LO Trapezoid + Chisel IIR Nose + Flush Scoop)
# ==============================================================================
def build_cruise_missile() -> ObjBuilder:
    mats = _missile_mats("str", "#434950", "#d89a20")
    b = ObjBuilder("Storm Shadow / SCALP-EG Stealth Cruise Missile", "cruise_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    hull = [
        (-0.82, 0.068, 0.080, -0.070, 0.012, 1.12),
        (-0.62, 0.110, 0.100, -0.092, 0.020, 1.12),
        ( 0.42, 0.114, 0.100, -0.092, 0.020, 1.12),
        ( 0.66, 0.088, 0.078, -0.072, 0.012, 1.06),
        ( 0.80, 0.052, 0.044, -0.048, 0.002, 0.94),
        ( 0.90, 0.020, 0.016, -0.024, -0.006, 0.80),
    ]
    b.add_lofted_hull(hull, mat="str_body")
    # Recessed sapphire IIR seeker window under chisel nose + dorsal saddle lugs
    b.add_box((0, -0.042, 0.78), (0.068, 0.036, 0.095), mat="str_optic", rx=15.0)
    b.add_beveled_box((0, 0.102, 0.14), (0.036, 0.022, 0.34), 0.006, mat="str_steel")
    # Recessed conformal ventral engine inlet fairing + splitter + circular exhaust
    b.add_beveled_box((0, -0.106, -0.14), (0.112, 0.050, 0.56), 0.016, mat="str_dark")
    b.add_box((0, -0.106, 0.14), (0.086, 0.036, 0.022), mat="str_optic")
    b.add_exhaust_nozzle((0, 0, -0.88), (0, 0, 1), 0.064, 0.046, 0.10, segs=18, mat_outer="str_steel", mat_inner="str_dark")
    b.add_beveled_box((0, 0, 0.46), (0.232, 0.198, 0.055), 0.015, mat="str_band")
    b.add_fin((0, 0.08, -0.68), 0.24, 0.24, 0.10, 0.014, sweep_z=-0.07, mat="str_dark")
    b.add_wing((0.08, -0.01, -0.68), 0.24, 0.22, 0.10, 0.014, 0.008, sweep_z=-0.06, dihedral_y=-0.03, side=1, mat="str_dark")
    b.add_wing((-0.08, -0.01, -0.68), 0.24, 0.22, 0.10, 0.014, 0.008, sweep_z=-0.06, dihedral_y=-0.03, side=-1, mat="str_dark")

    b.set_group("wing_left", (0.08, 0.085, 0.08))
    b.add_wing((0.08, 0.085, 0.08), 0.74, 0.20, 0.09, 0.024, 0.010, sweep_z=-0.18, dihedral_y=-0.01, side=1, mat="str_body")
    b.set_group("wing_right", (-0.08, 0.085, 0.08))
    b.add_wing((-0.08, 0.085, 0.08), 0.74, 0.20, 0.09, 0.024, 0.010, sweep_z=-0.18, dihedral_y=-0.01, side=-1, mat="str_body")

    b.set_group("afterburner", (0, 0, -0.88))
    b.add_cylinder((0, 0, -0.88), (0, 0, -1.24), 0.054, 0.010, segs=14, mat="str_flash")
    return b


# ==============================================================================
# 4. TAURUS KEPD 350 (Box-Stealth Cross-Section + Blunt IIR Radome + Twin V-Tail)
# ==============================================================================
def build_taurus_missile() -> ObjBuilder:
    mats = _missile_mats("tau", "#535b63", "#9b7b38")
    b = ObjBuilder("TAURUS KEPD 350 Cruise Missile", "taurus_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    hull = [
        (-0.78, 0.082, 0.085, -0.082, 0.0, 0.88),
        (-0.54, 0.118, 0.105, -0.098, 0.0, 0.88),
        ( 0.48, 0.118, 0.105, -0.098, 0.0, 0.88),
        ( 0.72, 0.092, 0.082, -0.078, 0.0, 0.80),
        ( 0.83, 0.048, 0.044, -0.044, 0.0, 0.70),
    ]
    b.add_lofted_hull(hull, mat="tau_body")
    b.add_sphere((0, 0.0, 0.81), 0.052, segs=18, rings=10, mat="tau_dark", scale=(1.0, 0.9, 1.15))
    b.add_beveled_box((0, -0.11, 0.08), (0.11, 0.052, 0.46), 0.014, mat="tau_dark")
    b.add_box((0, -0.11, 0.31), (0.084, 0.036, 0.020), mat="tau_optic")
    b.add_exhaust_nozzle((0, 0, -0.84), (0, 0, 1), 0.064, 0.046, 0.10, segs=18, mat_outer="tau_steel", mat_inner="tau_dark")
    b.add_beveled_box((0, 0, 0.42), (0.242, 0.210, 0.055), 0.015, mat="tau_band")
    for sx in (-1.0, 1.0):
        b.add_fin((sx * 0.06, 0.08, -0.66), 0.22, 0.21, 0.095, 0.014, sweep_z=-0.06, tilt_x_deg=-sx * 32.0, mat="tau_dark")
        b.add_wing((sx * 0.08, -0.01, -0.66), 0.22, 0.21, 0.095, 0.014, 0.008, sweep_z=-0.05, dihedral_y=0.0, side=int(sx), mat="tau_dark")

    b.set_group("wing_left", (0.08, 0.095, 0.06))
    b.add_wing((0.08, 0.095, 0.06), 0.70, 0.20, 0.09, 0.024, 0.010, sweep_z=-0.16, dihedral_y=-0.01, side=1, mat="tau_body")
    b.set_group("wing_right", (-0.08, 0.095, 0.06))
    b.add_wing((-0.08, 0.095, 0.06), 0.70, 0.20, 0.09, 0.024, 0.010, sweep_z=-0.16, dihedral_y=-0.01, side=-1, mat="tau_body")

    b.set_group("afterburner", (0, 0, -0.84))
    b.add_cylinder((0, 0, -0.84), (0, 0, -1.20), 0.056, 0.010, segs=14, mat="tau_flash")
    return b


# ==============================================================================
# 5. BGM-109 TOMAHAWK BLOCK V (Tubular Body + Proud Belly Inlet + Straight Wings)
# ==============================================================================
def build_tomahawk_missile() -> ObjBuilder:
    mats = _missile_mats("tlm", "#d4dae0", "#d44628")
    b = ObjBuilder("BGM-109 Tomahawk Block V", "tomahawk_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.78, 0.058), (-0.64, 0.082), (0.60, 0.082)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=22, mat="tlm_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.60), (0, 0, 1), 0.082, 0.25, segs=22, steps=8, mat="tlm_body", power=0.58)
    b.add_cylinder((0, 0, 0.42), (0, 0, 0.48), 0.084, 0.084, segs=22, mat="tlm_band", cap0=False, cap1=False)
    b.add_dorsal_raceway(-0.56, 0.42, 0.084, 0.024, 0.014, mat="tlm_steel")
    b.add_beveled_box((0, -0.10, -0.34), (0.092, 0.065, 0.42), 0.018, mat="tlm_dark")
    b.add_tube((0, -0.10, -0.16), (0, -0.10, -0.11), 0.044, 0.036, segs=14, mat="tlm_steel", inner_mat="tlm_optic")
    b.add_exhaust_nozzle((0, 0, -0.82), (0, 0, 1), 0.058, 0.042, 0.08, segs=18, mat_outer="tlm_steel", mat_inner="tlm_dark")
    for ang in (0.0, 90.0, 180.0, 270.0):
        b.add_fin((0, 0, -0.68), 0.21, 0.17, 0.08, 0.012, sweep_z=-0.04, tilt_x_deg=ang, mat="tlm_dark")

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
    prof = [(-0.78, 0.068), (-0.64, 0.088), (0.48, 0.088)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=22, mat="nep_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.48), (0, 0, 1), 0.088, 0.34, segs=22, steps=8, mat="nep_body", power=0.62)
    b.add_cylinder((0, 0, 0.36), (0, 0, 0.42), 0.090, 0.090, segs=22, mat="nep_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.30), (0, 0, 0.36), 0.090, 0.090, segs=22, mat="nep_ua_blue", cap0=False, cap1=False)
    b.add_cylinder((0, -0.095, -0.22), (0, -0.095, 0.22), 0.044, 0.048, segs=16, mat="nep_dark")
    b.add_tube((0, -0.095, 0.19), (0, -0.095, 0.24), 0.046, 0.036, segs=14, mat="nep_steel", inner_mat="nep_optic")
    b.add_cylinder((0, 0, -0.58), (0, 0, -0.54), 0.093, 0.093, segs=20, mat="nep_steel", cap0=False, cap1=False)
    b.add_exhaust_nozzle((0, 0, -0.80), (0, 0, 1), 0.066, 0.046, 0.07, segs=18, mat_outer="nep_steel", mat_inner="nep_dark")
    for ang in (0.0, 90.0, 180.0, 270.0):
        b.add_fin((0, 0, -0.66), 0.21, 0.16, 0.08, 0.012, sweep_z=-0.04, tilt_x_deg=ang, mat="nep_dark")
    for ang in (0.0, 180.0):
        b.add_fin((0, 0, 0.04), 0.26, 0.18, 0.09, 0.013, sweep_z=-0.06, tilt_x_deg=ang, mat="nep_body")
    b.set_group("wing_left", (0.08, 0.0, 0.04))
    b.add_wing((0.08, 0.0, 0.04), 0.60, 0.19, 0.09, 0.022, 0.010, sweep_z=-0.12, dihedral_y=0.0, side=1, mat="nep_body")
    b.set_group("wing_right", (-0.08, 0.0, 0.04))
    b.add_wing((-0.08, 0.0, 0.04), 0.60, 0.19, 0.09, 0.022, 0.010, sweep_z=-0.12, dihedral_y=0.0, side=-1, mat="nep_body")

    b.set_group("afterburner", (0, 0, -0.80))
    b.add_cylinder((0, 0, -0.80), (0, 0, -1.18), 0.056, 0.008, segs=14, mat="nep_flash")
    return b


# ==============================================================================
# 7. PALIANYTSIA ROCKET-DRONE (Twin Flush Side Intakes + V-Tail + Swept Wing)
# ==============================================================================
def build_palianytsia_missile() -> ObjBuilder:
    mats = _missile_mats("pal", "#e1e6ea", "#f0b422")
    b = ObjBuilder("Palianytsia Jet Drone-Missile", "palianytsia_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.70, 0.052), (-0.56, 0.076), (0.36, 0.076)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=20, mat="pal_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.36), (0, 0, 1), 0.076, 0.34, segs=20, steps=8, mat="pal_body", power=0.64)
    b.add_cylinder((0, 0, 0.28), (0, 0, 0.34), 0.078, 0.078, segs=20, mat="pal_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.22), (0, 0, 0.28), 0.078, 0.078, segs=20, mat="pal_ua_blue", cap0=False, cap1=False)
    for sx in (-0.078, 0.078):
        b.add_beveled_box((sx, 0.0, -0.24), (0.042, 0.056, 0.26), 0.010, mat="pal_dark")
        b.add_box((sx, 0.0, -0.105), (0.030, 0.042, 0.018), mat="pal_optic")
    b.add_exhaust_nozzle((0, 0, -0.72), (0, 0, 1), 0.052, 0.036, 0.07, segs=18, mat_outer="pal_steel", mat_inner="pal_dark")
    b.add_fin((0.02, 0.05, -0.60), 0.22, 0.16, 0.08, 0.012, sweep_z=-0.05, tilt_x_deg=-38.0, mat="pal_dark")
    b.add_fin((-0.02, 0.05, -0.60), 0.22, 0.16, 0.08, 0.012, sweep_z=-0.05, tilt_x_deg=38.0, mat="pal_dark")

    b.set_group("wing_left", (0.07, 0.02, 0.04))
    b.add_wing((0.07, 0.02, 0.04), 0.56, 0.17, 0.08, 0.020, 0.009, sweep_z=-0.10, dihedral_y=0.01, side=1, mat="pal_body")
    b.set_group("wing_right", (-0.07, 0.02, 0.04))
    b.add_wing((-0.07, 0.02, 0.04), 0.56, 0.17, 0.08, 0.020, 0.009, sweep_z=-0.10, dihedral_y=0.01, side=-1, mat="pal_body")

    b.set_group("afterburner", (0, 0, -0.72))
    b.add_cylinder((0, 0, -0.72), (0, 0, -1.06), 0.046, 0.008, segs=14, mat="pal_flash")
    return b


# ==============================================================================
# 8. TREMBITA PULSEJET CRUISE MISSILE (Dorsal Stainless Argus Pipe + Faceted Hull)
# ==============================================================================
def build_trembita_missile() -> ObjBuilder:
    mats = _missile_mats("trm", "#6e776c", "#e5a620")
    b = ObjBuilder("Trembita Pulsejet Cruise Missile", "trembita_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    hull = [
        (-0.46, 0.068, 0.055, -0.075, -0.01, 0.86),
        ( 0.28, 0.076, 0.056, -0.080, -0.01, 0.86),
        ( 0.48, 0.050, 0.040, -0.052, -0.005, 0.80),
        ( 0.64, 0.016, 0.014, -0.018,  0.00, 0.70),
    ]
    b.add_lofted_hull(hull, mat="trm_body")
    pulse_prof = [(-0.72, 0.046), (-0.18, 0.054), (0.04, 0.078), (0.28, 0.078), (0.36, 0.058)]
    b.add_lathe((0, 0.145, 0.0), (0, 0, 1), pulse_prof, segs=20, mat="trm_steel", smooth=True)
    b.add_tube((0, 0.145, 0.33), (0, 0.145, 0.39), 0.060, 0.045, segs=18, mat="trm_steel", inner_mat="trm_dark")
    b.add_exhaust_nozzle((0, 0.145, -0.74), (0, 0, 1), 0.046, 0.036, 0.06, segs=16, mat_outer="trm_steel", mat_inner="trm_dark")
    b.add_cylinder((0, 0.05, 0.14), (0, 0.12, 0.14), 0.016, 0.016, segs=10, mat="trm_dark")
    b.add_cylinder((0, 0.05, -0.26), (0, 0.12, -0.26), 0.016, 0.016, segs=10, mat="trm_dark")
    b.add_fin((0, 0.04, -0.36), 0.16, 0.15, 0.07, 0.012, sweep_z=-0.04, mat="trm_band")

    b.set_group("wing_left", (0.07, -0.01, 0.02))
    b.add_wing((0.07, -0.01, 0.02), 0.56, 0.18, 0.08, 0.020, 0.010, sweep_z=-0.12, dihedral_y=0.02, side=1, mat="trm_body")
    b.set_group("wing_right", (-0.07, -0.01, 0.02))
    b.add_wing((-0.07, -0.01, 0.02), 0.56, 0.18, 0.08, 0.020, 0.010, sweep_z=-0.12, dihedral_y=0.02, side=-1, mat="trm_body")

    b.set_group("afterburner", (0, 0.145, -0.74))
    b.add_cylinder((0, 0.145, -0.74), (0, 0.145, -1.12), 0.052, 0.008, segs=14, mat="trm_flash")
    return b


# ==============================================================================
# 9. FAB-500 M-62 + UMPK / JDAM-ER (Blunt Drum Nose + Box-Ring Tail + Pop-Out Glider)
# ==============================================================================
def build_glide_bomb() -> ObjBuilder:
    mats = _missile_mats("glb", "#5a6354", "#9b7b38")
    b = ObjBuilder("FAB-500 + UMPK / JDAM-ER Glide Bomb", "glide_bomb.mtl", mats)
    b.set_group("body", (0, 0, 0))
    bomb_prof = [(-0.52, 0.056), (-0.34, 0.106), (0.28, 0.108), (0.38, 0.102)]
    b.add_lathe((0, 0, 0), (0, 0, 1), bomb_prof, segs=22, mat="glb_body", smooth=True, close_bottom=True)
    b.add_ogive_nose((0, 0, 0.38), (0, 0, 1), 0.102, 0.17, segs=22, steps=7, mat="glb_body", power=0.52)
    b.add_cylinder((0, 0, 0.51), (0, 0, 0.575), 0.024, 0.018, segs=12, mat="glb_brass")
    b.add_cylinder((0, 0, 0.24), (0, 0, 0.30), 0.110, 0.110, segs=22, mat="glb_band", cap0=False, cap1=False)
    # UMPK dorsal wing-pack carrier spine + 2 circumferential saddle straps + box-ring tail
    b.add_beveled_box((0, 0.115, 0.02), (0.092, 0.055, 0.74), 0.014, mat="glb_steel")
    for sz in (-0.18, 0.18):
        b.add_cylinder((0, 0, sz), (0, 0, sz + 0.028), 0.111, 0.111, segs=22, mat="glb_dark", cap0=False, cap1=False)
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
    prof = [(-0.92, 0.120), (-0.78, 0.148), (0.50, 0.148)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=22, mat="atac_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.50), (0, 0, 1), 0.148, 0.43, segs=22, steps=8, mat="atac_body", power=0.66)
    b.add_dorsal_raceway(-0.74, 0.48, 0.151, 0.048, 0.034, mat="atac_steel")
    b.add_cylinder((0, 0, 0.42), (0, 0, 0.48), 0.151, 0.151, segs=22, mat="atac_band", cap0=False, cap1=False)
    b.add_exhaust_nozzle((0, 0, -0.96), (0, 0, 1), 0.116, 0.082, 0.12, segs=20, mat_outer="atac_steel", mat_inner="atac_dark")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.78), 0.25, 0.24, 0.11, 0.014, sweep_z=-0.05, tilt_x_deg=ang - 90.0, mat="atac_dark")
    b.set_group("afterburner", (0, 0, -0.96))
    b.add_cylinder((0, 0, -0.96), (0, 0, -1.52), 0.115, 0.016, segs=14, mat="atac_flash")
    return b


# ==============================================================================
# 11. 9M723 ISKANDER-M (Smooth Quasi-Ballistic Biconic + Twin Conduits)
# ==============================================================================
def build_iskander_missile() -> ObjBuilder:
    mats = _missile_mats("isk", "#3e4836", "#d44628")
    b = ObjBuilder("9M723 Iskander-M Quasi-Ballistic", "iskander_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.98, 0.125), (-0.84, 0.152), (0.30, 0.152)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=22, mat="isk_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.30), (0, 0, 1), 0.152, 0.48, segs=22, steps=7, mat="isk_body", power=0.72, tip_r=0.055)
    b.add_ogive_nose((0, 0, 0.78), (0, 0, 1), 0.055, 0.22, segs=18, steps=6, mat="isk_nose", power=0.78)
    b.add_cylinder((0, 0, 0.24), (0, 0, 0.30), 0.155, 0.155, segs=22, mat="isk_band", cap0=False, cap1=False)
    for sx in (-0.152, 0.152):
        b.add_beveled_box((sx, 0, -0.22), (0.032, 0.038, 1.10), 0.008, mat="isk_steel")
    b.add_exhaust_nozzle((0, 0, -1.02), (0, 0, 1), 0.122, 0.086, 0.12, segs=20, mat_outer="isk_steel", mat_inner="isk_dark")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.80), 0.24, 0.28, 0.14, 0.014, sweep_z=-0.06, tilt_x_deg=ang - 90.0, mat="isk_dark")
    b.set_group("afterburner", (0, 0, -1.02))
    b.add_cylinder((0, 0, -1.02), (0, 0, -1.58), 0.118, 0.016, segs=14, mat="isk_flash")
    return b


# ==============================================================================
# 12. KH-47M2 KINZHAL HYPERSONIC (Slender High-Fineness + Plasma Blue Wake)
# ==============================================================================
def build_hypersonic_missile() -> ObjBuilder:
    mats = _missile_mats("kinz", "#20242a", "#dc3c28", flame_hex="#5cb8ff")
    b = ObjBuilder("Kh-47M2 Kinzhal Hypersonic", "hypersonic_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-1.02, 0.098), (-0.88, 0.118), (0.34, 0.118)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=22, mat="kinz_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.34), (0, 0, 1), 0.118, 0.38, segs=22, steps=6, mat="kinz_body", power=0.72, tip_r=0.062)
    b.add_ogive_nose((0, 0, 0.72), (0, 0, 1), 0.062, 0.34, segs=18, steps=7, mat="kinz_nose", power=0.78)
    b.add_dorsal_raceway(-0.72, 0.26, 0.120, 0.042, 0.024, mat="kinz_steel")
    b.add_cylinder((0, 0, 0.22), (0, 0, 0.28), 0.121, 0.121, segs=22, mat="kinz_band", cap0=False, cap1=False)
    b.add_exhaust_nozzle((0, 0, -1.06), (0, 0, 1), 0.096, 0.068, 0.12, segs=18, mat_outer="kinz_steel", mat_inner="kinz_dark")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.82), 0.26, 0.34, 0.10, 0.012, sweep_z=-0.10, tilt_x_deg=ang - 90.0, mat="kinz_steel")
    b.set_group("afterburner", (0, 0, -1.06))
    b.add_cylinder((0, 0, -1.06), (0, 0, -1.72), 0.095, 0.010, segs=14, mat="kinz_flash")
    return b


# ==============================================================================
# 13. OTRK SAPSAN / HRIM-2 (Heavy Stepped RV Stage + Wide Fin Cluster)
# ==============================================================================
def build_sapsan_missile() -> ObjBuilder:
    mats = _missile_mats("sap", "#4c5942", "#f0b422")
    b = ObjBuilder("OTRK Sapsan / Hrim-2 Ballistic", "sapsan_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-1.04, 0.135), (-0.88, 0.165), (0.34, 0.165), (0.42, 0.145)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=22, mat="sap_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.42), (0, 0, 1), 0.145, 0.62, segs=22, steps=9, mat="sap_body", power=0.68)
    b.add_cylinder((0, 0, 0.30), (0, 0, 0.36), 0.168, 0.168, segs=22, mat="sap_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.24), (0, 0, 0.30), 0.168, 0.168, segs=22, mat="sap_ua_blue", cap0=False, cap1=False)
    b.add_dorsal_raceway(-0.80, 0.28, 0.166, 0.046, 0.034, mat="sap_steel")
    b.add_exhaust_nozzle((0, 0, -1.08), (0, 0, 1), 0.132, 0.092, 0.12, segs=20, mat_outer="sap_steel", mat_inner="sap_dark")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.84), 0.28, 0.28, 0.12, 0.015, sweep_z=-0.06, tilt_x_deg=ang - 90.0, mat="sap_dark")
    b.set_group("afterburner", (0, 0, -1.08))
    b.add_cylinder((0, 0, -1.08), (0, 0, -1.68), 0.128, 0.018, segs=14, mat="sap_flash")
    return b


# ==============================================================================
# 14. LOCKHEED MARTIN PrSM (Precision Strike Missile — Sleek Modern LO Body)
# ==============================================================================
def build_prsm_missile() -> ObjBuilder:
    mats = _missile_mats("prsm", "#4d5648", "#e5a620")
    b = ObjBuilder("Lockheed Martin PrSM Increment 1", "prsm_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.88, 0.095), (-0.74, 0.115), (0.42, 0.115)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=20, mat="prsm_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.42), (0, 0, 1), 0.115, 0.46, segs=20, steps=8, mat="prsm_body", power=0.66)
    b.add_cylinder((0, 0, 0.32), (0, 0, 0.37), 0.117, 0.117, segs=20, mat="prsm_band", cap0=False, cap1=False)
    for sx in (-0.114, 0.114):
        b.add_beveled_box((sx, 0, -0.15), (0.024, 0.032, 0.96), 0.008, mat="prsm_dark")
    b.add_exhaust_nozzle((0, 0, -0.92), (0, 0, 1), 0.092, 0.064, 0.09, segs=18, mat_outer="prsm_steel", mat_inner="prsm_dark")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.74), 0.18, 0.22, 0.09, 0.012, sweep_z=-0.05, tilt_x_deg=ang - 90.0, mat="prsm_dark")
    b.set_group("afterburner", (0, 0, -0.92))
    b.add_cylinder((0, 0, -0.92), (0, 0, -1.38), 0.090, 0.012, segs=14, mat="prsm_flash")
    return b


# ==============================================================================
# 15. M31 GMLRS 227MM (Long Tube + 4 Nose GPS Canards + 4 Compact Tail Fins)
# ==============================================================================
def build_gmlrs_missile() -> ObjBuilder:
    mats = _missile_mats("gml", "#565f50", "#9b7b38")
    b = ObjBuilder("M31 GMLRS 227mm Precision Rocket", "gmlrs_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.74, 0.068), (-0.64, 0.082), (0.48, 0.082)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=20, mat="gml_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.48), (0, 0, 1), 0.082, 0.26, segs=20, steps=7, mat="gml_body", power=0.65)
    b.add_cylinder((0, 0, 0.36), (0, 0, 0.41), 0.084, 0.084, segs=20, mat="gml_band", cap0=False, cap1=False)
    b.add_exhaust_nozzle((0, 0, -0.76), (0, 0, 1), 0.066, 0.046, 0.07, segs=18, mat_outer="gml_steel", mat_inner="gml_dark")
    for ang in (0.0, 90.0, 180.0, 270.0):
        b.add_fin((0, 0, 0.44), 0.125, 0.095, 0.040, 0.010, sweep_z=-0.02, tilt_x_deg=ang, mat="gml_steel")
        b.add_fin((0, 0, -0.62), 0.135, 0.16, 0.08, 0.011, sweep_z=-0.03, tilt_x_deg=ang, mat="gml_dark")
    b.set_group("afterburner", (0, 0, -0.76))
    b.add_cylinder((0, 0, -0.76), (0, 0, -1.16), 0.066, 0.008, segs=14, mat="gml_flash")
    return b


# ==============================================================================
# 16. AGM-88 HARM ANTI-RADIATION MISSILE (White Hull + 4 Mid Delta Wings)
# ==============================================================================
def build_harm_missile() -> ObjBuilder:
    mats = _missile_mats("harm", "#e6eaee", "#9b7b38")
    b = ObjBuilder("AGM-88 HARM Anti-Radiation Missile", "harm_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.71, 0.072), (-0.58, 0.088), (0.46, 0.088)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=20, mat="harm_body", smooth=True)
    b.add_ogive_nose((0, 0, 0.46), (0, 0, 1), 0.088, 0.27, segs=20, steps=8, mat="harm_body", power=0.60)
    b.add_cylinder((0, 0, 0.34), (0, 0, 0.39), 0.090, 0.090, segs=20, mat="harm_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.28), (0, 0, 0.32), 0.090, 0.090, segs=20, mat="harm_dark", cap0=False, cap1=False)
    b.add_exhaust_nozzle((0, 0, -0.74), (0, 0, 1), 0.068, 0.048, 0.07, segs=18, mat_outer="harm_steel", mat_inner="harm_dark")
    for ang in (45.0, 135.0, 225.0, 315.0):
        b.add_fin((0, 0, -0.02), 0.24, 0.32, 0.11, 0.012, sweep_z=-0.08, tilt_x_deg=ang - 90.0, mat="harm_steel")
        b.add_fin((0, 0, -0.58), 0.145, 0.14, 0.07, 0.011, sweep_z=-0.04, tilt_x_deg=ang - 90.0, mat="harm_dark")
    b.set_group("afterburner", (0, 0, -0.74))
    b.add_cylinder((0, 0, -0.74), (0, 0, -1.14), 0.066, 0.008, segs=14, mat="harm_flash")
    return b


# ==============================================================================
# 17. FIM-92 STINGER MANPADS (Slender Tube + IR/UV Rosette Nose + Canards)
# ==============================================================================
def build_manpads_missile() -> ObjBuilder:
    mats = _missile_mats("stng", "#49563e", "#9b7b38")
    b = ObjBuilder("FIM-92 Stinger MANPADS Missile", "manpads_missile.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.46, 0.038), (-0.38, 0.044), (0.34, 0.044), (0.41, 0.035)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=18, mat="stng_body", smooth=True)
    b.add_tube((0, 0, 0.39), (0, 0, 0.425), 0.037, 0.030, segs=16, mat="stng_steel", inner_mat="stng_dark")
    b.add_sphere((0, 0, 0.42), 0.033, segs=16, rings=8, mat="stng_optic")
    b.add_cylinder((0, 0, 0.22), (0, 0, 0.26), 0.046, 0.046, segs=18, mat="stng_band", cap0=False, cap1=False)
    b.add_exhaust_nozzle((0, 0, -0.48), (0, 0, 1), 0.036, 0.025, 0.05, segs=14, mat_outer="stng_steel", mat_inner="stng_dark")
    for ang in (0.0, 90.0, 180.0, 270.0):
        b.add_fin((0, 0, 0.30), 0.088, 0.065, 0.048, 0.008, sweep_z=0.0, tilt_x_deg=ang, mat="stng_steel")
        b.add_fin((0, 0, -0.36), 0.095, 0.11, 0.06, 0.009, sweep_z=-0.02, tilt_x_deg=ang, mat="stng_dark")
    b.set_group("afterburner", (0, 0, -0.48))
    b.add_cylinder((0, 0, -0.48), (0, 0, -0.74), 0.036, 0.005, segs=12, mat="stng_flash")
    return b


# ==============================================================================
# 18. 155MM M795 ARTILLERY SHELL (Secant Ogive + Brass Fuze + Copper Driving Band)
# ==============================================================================
def build_artillery_shell() -> ObjBuilder:
    mats = _missile_mats("art", "#546243", "#c8a03c")
    b = ObjBuilder("155mm M795 / Excalibur HE-BB Projectile", "artillery_shell.mtl", mats)
    b.set_group("body", (0, 0, 0))
    prof = [(-0.34, 0.068), (-0.24, 0.086), (0.08, 0.086)]
    b.add_lathe((0, 0, 0), (0, 0, 1), prof, segs=22, mat="art_body", smooth=True, close_bottom=True)
    b.add_ogive_nose((0, 0, 0.08), (0, 0, 1), 0.086, 0.25, segs=22, steps=8, mat="art_body", power=0.64, tip_r=0.036)
    b.add_cylinder((0, 0, -0.22), (0, 0, -0.17), 0.090, 0.090, segs=22, mat="art_brass", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.03), (0, 0, 0.07), 0.088, 0.088, segs=22, mat="art_band", cap0=False, cap1=False)
    b.add_cylinder((0, 0, 0.32), (0, 0, 0.37), 0.037, 0.026, segs=18, mat="art_steel")
    b.add_ogive_nose((0, 0, 0.37), (0, 0, 1), 0.026, 0.085, segs=16, steps=5, mat="art_brass", power=0.72)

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
