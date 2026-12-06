# Modern Warfare Core (v4.0.0)

Minecraft Forge mod for **1.20.1** (Forge `47.2.0+`, Java 17, Official Mojang Mappings).

## What's New in v4.0.0 — Full Overhaul & Physics Engine

- **Unified Aerodynamics & Atmosphere Engine (`physics/`):** Altitude-dependent air density `ρ(y)`, dynamic rotating world wind with altitude shear, rain/thunderstorm gusts, quadratic drag, angle-of-attack wing lift, real gravity energy exchange (climbs slow down, dives accelerate), and dynamic-pressure-scaled G-load turn ceilings.
- **True 3D Proportional Navigation (PN):** SAM interceptors (boost-sustain-coast solid-rocket motor), ATGM missiles (with cold-launch gravity drop before ignition), Lancet-3, and Harop SEAD seekers now steer via real LOS-rate Proportional Navigation (`N = 4.2` configurable).
- **Terminal Ballistics & Cover Occlusion:** 3-ray line-of-sight cover occlusion shields infantry behind concrete/obsidian walls from HE & Frag blasts (while Thermobaric fuel-air waves wrap around corners and amplify inside caves/bunkers). Terminal damage & penetration scale with actual impact velocity (kinetic energy bonus), shaped charges punch a directional spalling cone along impact direction, and underwater blasts muffle shrapnel with hydrostatic shock + bubble plumes.
- **Unified OWA Strike Drone Architecture (`AbstractOwaDroneEntity`):** All 7 Shahed-class drones (`Shahed-136`, `Shahed-131` S-weave, `Jet Shahed-238` turbojet, `Bober` CRPA, `Lyutyi` AN-196 heavy, `Harop` SEAD anti-radiation, `Gerbera` Luneburg decoy) now share a clean refactored base with distinct `AeroProfile` configs, 3-point TERCOM radar lookahead, and damaged-airframe smoke/sputter/wobble physics below 35% HP.
- **6-DOF FPV Quadrotor Physics:** Payload mass inertia (warhead + fiber-optic spool), crosswind/storm drift, quadratic drag, rotor-downwash ground-effect cushion & swirling dust within 2.5m of ground, power-dive gravity boost, and water short-circuit crash.
- **Unpowered KAB/JDAM-ER Glide & Strategic Overhaul:** Glide bombs fly on true unpowered lift-to-drag (`L/D`) trading altitude for speed with unfolding wing kit transition; Ballistic missiles feature Stage-1 gravity turn & booster separation burst; Cruise missiles add 3-point TERCOM + pop-up terminal maneuver; Hypersonic missiles fly Mach 5+ skip-glide waverider oscillations with sonic boom shock rings; Thermal smoke plumes drift downwind.
- **Reconnaissance, SIGINT & 6 Warheads:** High-altitude Recon UAV («Шарк» / «Лелека-100» with 10× zoom & laser auto-broadcast), Pocket Drone Detector («Цукорок»), SIGINT direction-finding station, plus `HE`, `Fragmentation`, `Shaped-Charge`, `Thermobaric`, `Cluster` (22 wind-drifted bomblets), and `Thermal Smoke Screen`.
- **Expanded `[physics]` Config (`32` parameters total):** Toggle/tune wind, air density, cover occlusion, kinetic damage scaling, damaged spiral, PN gain, ground effect, and sonic booms in `modern_warfare_core-common.toml`.

## Build (Java 17 required)

Linux / macOS:
```bash
./gradlew build
```

Windows:
```bat
gradlew.bat build
```

The compiled mod `.jar` is generated in `build/libs/modern_warfare_core-4.0.0.jar`.
