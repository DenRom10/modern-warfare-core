# Modern Warfare Core (v6.0.0)

Minecraft Forge mod for **1.20.1** (Forge `47.2.0+`, Java 17, Official Mojang Mappings).

## What's New in v6.0.0 — Layered Air Defense & Combat Systems

- **Layered Air Defense:** Radar, flak, SAM and MANPADS systems, anti-drone defenses, and interceptor FPV drones.
- **Expanded Arsenal:** Vampire bomber, Magura V5 naval drone, Termit UGV, 155mm howitzer with synchronized TOT swarms and RAAM mines, and AGM-88 HARM.
- **Tactical Equipment & Flight Physics:** Three-mode FLIR/NVG helmet and second-order flight physics.

## v5.0.0 — Launcher-Only Realism, Realistic 3D Models & Real-World Arsenal

- **Launcher-Only Realism:** Hand-launching has been removed from **all** missiles, OWA drones, FPV quadcopters, and the Recon UAV — only **KAB / JDAM-ER (`glide_bomb`)** and **Airstrike Marker (`airstrike_marker`)** remain hand-deployed (`MissileLauncherItem` ATGM tube still fires ATGMs). All other munitions load straight into their matching **Cruise Missile TEL**, **Ballistic Missile TEL**, or **4-Rail UAV Catapult** via right-click (`DroneControllerItem` now links/detonates already-airborne catapult-launched FPV & Recon drones; FPV and Recon drones can launch from the catapult even without a GPS target and auto-link the pilot's camera).
- **Full Manual Recon UAV Flight (`PILOT` / `ORBIT`):** Take direct manual flight control of the orbiting Recon UAV («Шарк» / «Лелека-100») using `WASD`, `Space` (climb), `Shift` (descend), `Ctrl` (boost), and toggle `PILOT` / `ORBIT` with `C` while retaining stabilized `1×–10×` optical zoom (`Z`), FLIR thermal vision (`R`), 240m laser designator (`LMB`), orbit recenter (`RMB`), auto-broadcast (`G`), and safe camera exit (`V`).
- **27 High-Detail 3D Models & `128×128` Shaded Textures:** Rebuilt all 16 existing flying entity models and created 11 new realistic military models with `128×128` riveted/weathered PBR-style pixel textures, smooth aerodynamic yaw-rate banking, and refreshed `32×32` angled item icons.
- **Real-World Names + 11 Brand-New Weapons (47 total items & blocks):**
  - Renamed existing missiles: **Storm Shadow / SCALP-EG** (`cruise_missile`), **MGM-140 ATACMS** (`ballistic_missile`), **Kh-47M2 Kinzhal / Х-47М2 «Кинджал»** (`hypersonic_missile`).
  - **Cruise TEL:** `R-360 Neptune` (sea-skimming `+13.5m`), `TAURUS KEPD 350` (`+44m` bunt, tandem `SHAPED_CHARGE`), `BGM-109 Tomahawk Block V` (`-72%` EW drift), `Palianytsia` (supersonic rocket-drone, dual launcher), `Trembita` (pulsejet swarm, dual launcher, crafts `×3`).
  - **Ballistic TEL:** `9M723 Iskander-M` (depressed quasi-ballistic weave), `M31 / M30A1 GMLRS (HIMARS)` (`FRAGMENTATION`, crafts `×2`), `PrSM Increment 1` (Mach 4+, `-95%` EW drift), `Sapsan / Hrim-2` (23 HP heavy armored airframe, `13.8` blast).
  - **UAV Catapult:** `Switchblade 600` (52m True PN auto-lock dive, crafts `×2`), `Bayraktar TB2` (drops 2 aimed MAM-L smart bombs before terminal dive), plus Radio & Fiber-Optic FPV, Recon UAV, Palianytsia, and Trembita.
- **Full v4.0.0 Physics Engine Retained:** Altitude air density `ρ(y)`, wind shear & storm gusts, True 3D Proportional Navigation (`N = 4.2`), 3-ray cover occlusion, kinetic impact scaling, 6 modular warheads (`HE`, `FRAG`, `AP`, `THERMOBARIC`, `CLUSTER`, `SMOKE_SCREEN`), and SIGINT direction-finding.

## Build (Java 17 required)

Linux / macOS:
```bash
./gradlew build
```

Windows:
```bat
gradlew.bat build
```

The compiled mod `.jar` is generated in `build/libs/modern_warfare_core-6.0.0.jar`.
