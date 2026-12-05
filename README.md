# Modern Warfare Core (v3.4.0)

Minecraft Forge mod for **1.20.1** (Forge `47.2.0+`, Java 17, Official Mojang Mappings).

## Features

- **FPV Drones (Radio & Fiber-Optic):** First-person piloting with stabilization/acro modes, 2.5× optic zoom, FLIR-style thermal target highlights (`R`), offhand warhead attachment, signal repeaters (+180m relay), and EW-immune fiber-optic spool variants (`380m`).
- **Guided ATGM Launcher:** Infrared lock-on with configurable range, Top-Attack & Direct modes (`Shift+RMB` or `M`), custom seeker lock tones.
- **Strategic Weapons & Chunk Loading:** Cruise Missiles, Ballistic Missiles, and Shahed-136 drones with multi-waypoint route support (up to 8 waypoints), redstone launch, and safe temporary chunk loading.
- **Modular Warheads:** High-Explosive (heavy blast), Fragmentation (low block damage + arrow shrapnel burst), and Shaped-Charge (armor-piercing + reinforced block breach, never bedrock).
- **Air Defense (SAM) & IFF:** Automatic multi-threat interceptors with full owner/team IFF across missiles and drones (`IFF Anti-Air`, `Intercept All Air`, `Total Air Defense`, `Standby`).
- **Electronic Warfare (EW):** EW Jammer disrupts hostile radio FPV feeds & applies GPS drift to incoming strategic munitions; redstone-controllable and team-aware.
- **Command Center & Missile Depot:** Interactive `128m` Command Center GUI (salvo fire, GPS broadcast, SAM mode sync, depot resupply, EW toggle) and 9-slot hopper-compatible Missile Depot with real ammo consumption.
- **Tactical Map & Air-Raid Radar:** Live terrain map with synced launcher/SAM/EW/repeater markers, toggleable coverage rings (`T`), predicted route lines, and hostile strategic air-raid siren alerts.
- **Custom Sound Events (`sounds.json`):** Mapped to tuned vanilla event aliases out of the box and overridable with custom `.ogg` files via resource packs.
- **Weak-PC Friendly:** `lowPowerMode` throttles particles, HUD raycasts, radar polling, and thermal scan range.

## Build (Java 17 required)

Linux / macOS:
```bash
./gradlew build
```

Windows:
```bat
gradlew.bat build
```

The compiled mod `.jar` is generated in `build/libs/`.
