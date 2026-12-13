# Modern Warfare Core (v7.3.0)

Minecraft Forge mod for **1.20.1** (Forge `47.2.0+`, Java 17, Official Mojang Mappings).

## What's New in v7.3.0 — Cluster Munitions, Thermal FPV HUD, Counter-Battery Radar, Debris Physics & Salvo Sim

- **Airburst Cluster Warheads:** Mid-air tactical dispersion (30–60m altitude) of fragmentation submunitions and tungsten pellets for HIMARS M30A1 and ATACMS.
- **FLIR Thermal & Night Vision FPV HUD:** Multi-spectrum electro-optical viewfinder (Normal, Green NVG, White-Hot Thermal) with target bracket telemetry and EW electronic interference.
- **Counter-Battery Radar Tracking:** Automatic back-calculation of artillery/rocket launch points from initial flight trajectories with coordinates broadcast to tactical tablets.
- **Physical Airframe Debris Physics:** Intercepted or damaged missiles and UAVs shed tumbling burning wreckage with heavy smoke plumes before impacting the terrain.
- **Overpressure Shockwave & Glass Shattering:** Heavy warheads unleash an expanded shockwave that shatters fragile structures (glass panes, lanterns) in a wide lethal radius.
- **Camouflage Variants & Salvo vs SAM Duel Simulator:** Procedural camouflage finishes (UA MM-14 Pixel, Desert, Stealth, Arctic) and real-time interactive air-raid defense simulator in the Tactical Sandbox.

## Previous Highlights (v6.0.0 – v7.2.0)

- **v7.2.0 Real-World Proportions & VFX Parity:** Rescaled all 47 3D models to balanced proportions, heatmap overlays, and long-range particle parity.
- **v6.3.0 Tactical Acoustic Engine:** 26 studio-synthesized 44.1 kHz Mono Vorbis (`.ogg`) sound events with Doppler missile flyby, Trembita pulsejet, SAM/catapult launches, N-wave sonic boom, and clickable web companion previews.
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

The compiled mod `.jar` is generated in `build/libs/modern_warfare_core-7.3.0.jar`.
