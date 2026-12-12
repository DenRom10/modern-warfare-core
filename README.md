# Modern Warfare Core (v7.2.0)

Minecraft Forge mod for **1.20.1** (Forge `47.2.0+`, Java 17, Official Mojang Mappings).

## What's New in v7.2.0 — Real-World Proportions, Tactical Heatmap & VFX Parity

- **Proportional 3D Arsenal Rescaling:** Refined silhouettes and real-world dimensions across all 47 `.obj`/`.mtl` drones, missiles, and air-defense systems (compact PG-7VR warhead on Mark4 7" FPV, sleek X-wing span on ZALA Lancet-3, rounded UAV noses, and balanced turntable/entity scaling).
- **Minecraft VFX Parity:** Synchronized afterburner plumes, SAM launch flare smoke trails, pulsejet/booster sparks, and warhead detonation effects between the Forge mod and the Tactical Sandbox.
- **Tactical Sandbox Heatmap Overlay:** Interactive CEP dispersion, EW jammer degradation, wind drift, and lethal blast-radius heatmap visualization.

## Previous Highlights (v6.0.0 – v6.3.0)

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

The compiled mod `.jar` is generated in `build/libs/modern_warfare_core-7.2.0.jar`.
