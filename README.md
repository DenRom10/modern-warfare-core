# Modern Warfare Core (v10.0.0)

Minecraft Forge mod for **1.20.1** (Forge `47.2.0+`, Java 17, Official Mojang Mappings).

## What's New in v10.0.0 — Attack Helicopter, Laser CIWS, Auto-Raids & Enemy Outposts

- **Pilotable Attack Helicopter (`attack_helicopter`):** AH-64/Mi-24 gunship with hover stabilization, spinning main/tail rotors, 30mm autocannon tracers, Hydra rockets, ATGM Hellfire, thermal flares, and custom HUD.
- **Mobile Anti-Drone AA Technical (`mobile_aa`):** Driveable pickup armed with a sweeping searchlight cone and autonomous dual anti-drone AA turret.
- **Iron Beam Laser CIWS (`laser_ciws`):** High-energy cyan-white laser turret intercepting drones and shells instantaneously with thermal heat/overheat cooldown.
- **Airfield / Helipad Service Pad (`airfield_pad`):** Repairs and reloads nearby Strike Jets and Attack Helicopters (weapons + flares).
- **Strike Jet RWR & Camera Shake:** Directional Radar Warning Receiver ring with lock warnings and distance-scaled camera trauma/shockwave flash for explosions, launches, and sonic booms.
- **Automatic Singleplayer Raids & Procedural Enemy Outposts:** Autonomous periodic air raids in Survival (`/mwc autoraid <on|off|status|now>`) with early-warning sirens, plus fortified hostile radar/SAM/EW outposts (`/mwc outpost`) and coordinated Ops jet passes.

## Previous Highlights (v6.0.0 – v9.0.0)

- **v9.0.0 Strike Jet & AA Overhaul:** Pilotable multi-weapon Strike Jet, overhauled AA animations, crimson SAM flames, Phalanx/Gepard tracers, Doppler flyby audio, and 3D handheld OBJ models.

- **v8.0.0 Theater Defense Ops & Weather Pk:** Escalating 4-wave `/mwc ops` scenarios, CEC radar bonus (+8% Pk), EW burn-through (<24m), dynamic weather Pk/turbulence, long-range acoustics (140–420m), and S–D Defense Ratings.

- **v7.3.0 Probabilistic Air Defense & Jet Flybys:** Non-100% Pk with subsystem damage & spinning crash dives, carrier jet standoff launches, active SEAD S-weave/orbit hunting, `/mwc raid|bda|ally`, and concrete repair.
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

The compiled mod `.jar` is generated in `build/libs/modern_warfare_core-10.0.0.jar`.
