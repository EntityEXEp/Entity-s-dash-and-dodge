# Entity's Dash & Dodge

[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=flat-square)](https://minecraft.net)
[![NeoForge](https://img.shields.io/badge/NeoForge-21.1.0+-F97316?style=flat-square)](https://neoforged.net)
[![License: MIT](https://img.shields.io/badge/License-MIT-blue?style=flat-square)](LICENSE)

**Entity's Dash & Dodge** is a clean, server-authoritative combat mobility mod for Minecraft **1.21.1 (NeoForge)** featuring responsive directional dashes, forward combat rolls, underwater 3D swim dashes, invincibility frames (i-frames), a Perfect Dodge reward system, smooth third-person animations powered by **Player Animation Library (PAL)**, and a customizable stamina HUD.

---

## Features

- **8-Directional Dashing & Forward Roll**
  - Press **`R`** *(rebindable in Key Binds)* with `W / A / S / D` to dash in any of 8 movement directions, or stand still to backstep.
  - Moving forward performs an acrobatic **Forward Roll**; moving backward or sideways performs a quick **Dash**.
  - Works on the ground, mid-air *(configurable)*, and in water *(3D directional dash when actively swimming, with water splash and bubble particles)*.
  - Features a responsive 5-tick (`250 ms`) input buffer and configurable item-use blocking *(disabled while eating, drawing a bow, or blocking with a shield by default)*.
- **Stamina System**
  - Default **3 stamina charges** (`1.75 s` recharge per charge after a `0.60 s` delay, or a `1.50 s` exhaustion pause when all charges are spent).
  - Persistent stamina state across relogs, denied HUD flash & optional click feedback, and real-time server synchronization.
- **i-Frames & Perfect Dodge**
  - Brief invincibility window (`0.35 s` default) during a dodge against melee hits, projectiles, and explosions *(environmental hazards bypass i-frames via the `bypasses_dodge_iframes` datapack tag)*.
  - Evading an enemy attack during i-frames triggers a **Perfect Dodge**: refunds `1` stamina charge, clears the exhaustion delay, and grants a brief **Speed I** boost with spark particles and audio feedback.
- **Survival Balance**
  - **Armor Weight:** Heavy armor slightly reduces dash speed and slows stamina recovery *(configurable)*.
  - **Hunger Penalty:** Low hunger weakens dashes (`<= 3` drumsticks) and slows stamina regeneration (`1.75x`), while starving (`0` food points) blocks dodging.
- **Camera Modes & First-person Model Support**
  - Choose between **`STABLE`**, **`SUBTLE`**, or **`FULL_ROLL`** *(full 360-degree camera roll on forward rolls, plus underwater barrel roll)*.
  - Automatically switches first-person forward rolls to a non-flipping dash animation when **First-person Model** is installed in `STABLE` or `SUBTLE` camera modes, while keeping full rolls in third person and for other players.
- **Custom Tabbed Config Screen, Stats & Accessibility**
  - Built-in NeoForge mod config GUI with **Gameplay & Balance** and **HUD & Visuals** tabs, per-option reset (`R`), and a live **Seconds / Ticks** toggle.
  - Multiplayer-safe: gameplay rules are synced from the server and locked for non-host clients.
  - Includes **English (`en_us`)** and **Polish (`pl_pl`)** translations, custom vanilla Statistics counters, and sound subtitles.

---

## Requirements & Compatibility

| Component | Side | Requirement |
| --- | --- | --- |
| **Minecraft** | Both | `1.21.1` |
| **NeoForge** | Both | `21.1.0` or newer |
| **Player Animation Library (PAL)** | **Client** | `1.1.6+mc.1.21.1` *(not required on dedicated servers)* |
| **First-person Model** | Client | Optional — supported seamlessly |

---

## Custom Stamina HUD & Resource Packs

If no custom textures are provided, the mod renders a crisp pixel-bordered fallback indicator that can be placed **Right of Hotbar**, **Above Food**, **Above Health**, or **Below Crosshair** with built-in or custom `#RRGGBB` color themes.

Resource pack creators can drop custom `.png` icons into `assets/entitys_dodge/textures/gui/` using these supported naming conventions (reloadable in-game with **`F3 + T`**):

- **Layered directional pair (recommended):** `<name>_up_bg.png` + `<name>_up_fill.png` (vertical HUD) and `<name>_right_bg.png` + `<name>_right_fill.png` (horizontal HUD) — `_fill` is automatically tinted to the active HUD color theme.
- **Layered generic pair:** `<name>_bg.png` + `<name>_fill.png`.
- **Single texture:** `<name>_up.png`, `<name>_right.png`, or `<name>.png`.

---

## Developer API

Other mods can listen to server-side NeoForge events from `com.entityexep.entitys_dodge.api` or interact with player state via `DodgeApi` and `DodgeTags`:

- `DodgeApi` — read and modify server-authoritative stamina charges, remaining cooldowns, and active i-frames.
- `DodgeTags.DamageTypes.BYPASSES_DODGE_IFRAMES` — datapack tag (`data/entitys_dodge/tags/damage_type/bypasses_dodge_iframes.json`) controlling which damage types bypass dodge i-frames.
- `DodgeEvent.Pre` *(cancellable)* — inspect direction and movement state, adjust `power`, `upwardLift`, `staminaCost`, `iFrameTicks`, or `cooldownTicks`.
- `DodgeEvent.Post` — fired after a dodge executes with `appliedPower`, `staminaSpent`, `appliedIFrameTicks`, and `appliedCooldownTicks`.
- `DodgeEvent.Perfect` *(cancellable)* — fired when an attack is evaded during i-frames; adjust `staminaRefund`, `speedDurationTicks`, or `speedAmplifier`.

---

## Building from Source

Requires **Java 21**.

```bash
# Linux / macOS
./gradlew build

# Windows (PowerShell)
.\gradlew.bat build
```

The compiled mod JAR will be output to `build/libs/entitys_dodge-<version>.jar`.

---

## License

This project is licensed under the [MIT License](LICENSE).