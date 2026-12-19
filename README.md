# Modern Warfare Core (v8.0.0)

Minecraft Forge mod for **1.20.1** (Forge `47.2.0+`, Java 17, Official Mojang Mappings).

## What's New in v8.0.0 — Theater Defense Ops, CEC Radar Bonus, EW Burn-Through & Dynamic Weather Pk

- **Theater Defense Operations (`/mwc ops start <easy|normal|hard>`):** Escalating 4-wave combined-arms defense scenarios (Decoy Probe → Shahed Swarm → SEAD HARM Jet Pass → Cruise + Iskander Saturation Strike) with live countdowns and sirens.
- **Tactical Strike & Weather Commands:** New `/mwc strike <cruise|harm|glidebomb|airstrike>`, `/mwc weather <clear|rain|storm>`, and `/mwc clear` commands for instant testing.
- **Smart IADS Threat Scoring & CEC Bonus:** Patriot, IRIS-T, NASAMS, and Phalanx rank targets by threat tier, closing speed, and proximity; active radar tracks grant `+8%` intercept Pk.
- **EW RF Burn-Through & Weather Turbulence:** High-power anti-radiation seekers punch through jamming curtains inside 24m; rain/storms degrade Pk and add realistic aerodynamic buffeting.
- **Long-Range Acoustic Overpressure & Defense Rating (`S–D`):** Sonic booms, distant thunder, and glass shatter now propagate across 140–420m; Command Center shows live Defense Rating and cleared Ops count.
- **2 New Advancements:** *Theater Commander* and *Electronic Supremacy* (both EN & UK localization).

## Previous Highlights (v6.0.0 – v7.3.0)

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

The compiled mod `.jar` is generated in `build/libs/modern_warfare_core-8.0.0.jar`.
