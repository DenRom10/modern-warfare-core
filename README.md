# Modern Warfare Core (v7.1.0)

Minecraft Forge mod for **1.20.1** (Forge `47.2.0+`, Java 17, Official Mojang Mappings).

## What's New in v7.1.0 — Countermeasures, Passive Acoustics & Field Systems

- **26 Studio-Synthesized 44.1 kHz Mono Vorbis (`.ogg`) Sound Events:** Completely rebuilt all 18 core combat & flight sounds and added 8 new realistic battlefield audio events:
  - **Launch & Propellant Signatures:** `sam_launch` (Patriot/IRIS-T/NASAMS/Avenger), `catapult_launch` (Pneumatic UAV catapult release), `heavy_missile_launch` (Ballistic & HIMARS deep booster), `missile_launch`, `stinger_launch`, `howitzer_fire`.
  - **Flyby, Sonic & Propulsion Audio:** `missile_flyby` (Doppler pitch-drop cruise & reentry pass), `pulsejet_engine` (Trembita V1 staccato pulsejet), `sonic_boom` (supersonic N-wave shock crack replacing vanilla Warden boom), `shell_whistle` (incoming 155mm & KAB descending whistle), `stage_separation` (2-stage ballistic decoupler).
  - **Hit & Damage Feedback:** `bullet_impact_metal` (metallic airframe strike + pressurized fuel/air hiss for Ballistic Hit Engine), `flak_fire` (twin 35mm / 20mm Vulcan burst), `flak_airburst`, `explosion_heavy`, `explosion_distant`.
- **Countermeasures & Threat Awareness:** Flare countermeasures, passive acoustic detection, and a dedicated missile-threat HUD.
- **Personal EW & Relay:** Portable EW rifle/backpack systems plus airborne relay drone support for remote vehicles.
- **Field Engineering:** Repair kits and expanded tactical network support for frontline maintenance.

## Previous Highlights (v6.0.0 – v6.2.0)

- **v6.2.0 Volumetric 3D Arsenal:** Rebuilt 47 `.obj`/`.mtl` models with chamfered fuselages, swept wings, conformal tactical bands, titanium nozzles, and articulated defense turrets.
- **v6.1.0 Ballistic Hit Engine:** Component-level hit detection causing fuel leaks, engine fires, wing severance, flat-spin crashes, and tactical shooter hitmarkers.
- **v6.0.0 Layered Air Defense & Specialization:** Patriot PAC-3, IRIS-T SLM, NASAMS-3, Phalanx CIWS, Gepard 35mm, M142 HIMARS, Tactical UAV Catapult, Vampire Hexa-Bomber, Magura V5 USV, Termit UGV, and M777A2 155mm Howitzer.

## Build (Java 17 required)

Linux / macOS:
```bash
./gradlew build
```

Windows:
```bat
gradlew.bat build
```

The compiled mod `.jar` is generated in `build/libs/modern_warfare_core-7.1.0.jar`.
