# Entity's Dash & Dodge

[![Minecraft](https://img.shields.io/badge/Minecraft-1.21.1-62B47A?style=flat-square)](https://minecraft.net)
[![NeoForge](https://img.shields.io/badge/NeoForge-21.1.0+-F97316?style=flat-square)](https://neoforged.net)
[![License: All Rights Reserved](https://img.shields.io/badge/License-All%20Rights%20Reserved-red?style=flat-square)](LICENSE)

**Entity's Dash & Dodge** is a server-authoritative, highly customizable combat mobility mod for Minecraft **1.21.1 (NeoForge)** featuring hybrid client prediction, directional dashes, forward combat rolls, dolphin-leap underwater swim dashes, invincibility frames (i-frames), a Perfect Dodge reward system, smooth animations powered by **Player Animation Library (PAL)**, RPG player attributes, and a clean public developer API.

---

## Features

- **8-Directional Dashing, Forward Roll & Dolphin Leap**
  - Press **`R`** *(rebindable in Key Binds)* with `W / A / S / D` to dash in any of 8 movement directions, or stand still to backstep. Includes optional **double-tap `W/A/S/D`** triggering *(note: double-tapping `W` also triggers vanilla sprint)* and **input buffering** (`3 ticks` default).
  - Moving forward performs an acrobatic **Forward Roll**; moving backward or sideways performs a quick **Dash**.
  - Works on the ground *(with `2`-tick coyote time when stepping off ledges/stairs without jumping)*, mid-air *(with configurable downward fall dampening and server-side fall distance reduction, default `3.0` blocks)*, and in water *(3D directional swim dashes)*. Launching out of water mid-swim performs a smooth **Dolphin Leap** arc with reduced gravity, splash-down blend, automatic swimming resumption, and multiplayer sync to other players.
  - Sensible movement restrictions *(configurable)*: blocked while sneaking (`Shift`), using items (eating, bow, shield — or interrupts item use if allowed), spinning with a Riptide trident, or crawling inside `1×1` tunnels, while remaining usable under `1.5`-block ceilings.
- **Stamina System**
  - Default **3 stamina charges** (`2.05 s` per charge, `1.25 s` dodge cooldown) with a short pause after dodging (`0.55 s`) and a longer pause when fully depleted to `0` (`2.35 s`).
  - Persistent stamina state (including the depleted regen pause) across relogs and End portal return, with real-time synchronization between server and client (including live `max_stamina` changes and `/dodge refill` cooldown sync).
- **i-Frames & Perfect Dodge**
  - Brief invincibility window (`0.35 s` default) during a dodge against incoming hits, controlled via datapack `damage_type` tags (`unavoidable` and `prevents_perfect_dodge`).
  - Evading an enemy attack, projectile (including Ghast and Blaze fireballs), or non-self explosion during i-frames triggers a **Perfect Dodge**: refunds `1` stamina charge, grants a brief **Speed I** boost, and triggers customizable spark particles, sound, and HUD flash. Self-inflicted damage and hits during vanilla post-hit cooldown (`invulnerableTime > 10`) do not grant Perfect Dodge rewards.
- **Survival Balance**
  - **Armor Weight:** Both armor points and **armor toughness** reduce dash speed and slow stamina recovery *(default `armorToughnessWeight = 0.50`, `armorPowerPenaltyMax = 0.25`, `armorRegenPenaltyMax = 0.40` — full penalty reached on full Netherite)*. Note: existing `v1.1.0` config files keep their saved `0.20` / `0.30` values until reset with `R`.
  - **Hunger & Exhaustion:** Adds light survival food exhaustion (`0.25` per dodge; `4.0 = half-drumstick`), weakens dashes and slows regen when hungry (`<= 3` drumsticks), and blocks dodging at `0` food points.
- **Camera Modes & First-Person Animation Control**
  - Choose between **`STABLE`**, **`SUBTLE`**, or **`FULL_ROLL`** *(full 360-degree camera roll on forward rolls — including shallow water — plus underwater barrel roll)*, with smooth angle freezing when paused.
  - Select **`First-Person Forward Roll Anim`** (`AUTO`, `DASH`, or `ROLL`) to switch forward rolls to a non-flipping dash animation in first person — `AUTO` detects both **First-person Model** presence and its live toggle state (`F6`), and keeps the full flip when `cameraMode` is set to `FULL_ROLL`.
- **Custom Tabbed Config Screen & Per-World Overrides**
  - Built-in responsive NeoForge mod config GUI with **Gameplay & Balance** and **HUD & Visuals** tabs, per-option reset (`R`), exact 1-step keyboard slider control (`←`/`→`), HEX color validation with live color swatch, live **Seconds / Ticks** toggle, localized tooltips, and thread-safe singleplayer saving.
  - Uses global `entitys_dodge-common.toml` by default, with an optional per-world `entitys_dodge-server.toml` override toggle in singleplayer.
  - Multiplayer-safe: all gameplay values are synced from the server and shown accurately (read-only) for non-host clients.
  - Includes **English (`en_us`)** and **Polish (`pl_pl`)** translations.

---

## Requirements & Compatibility

| Component | Side | Requirement |
| --- | --- | --- |
| **Minecraft** | Both | `1.21.1` |
| **NeoForge** | Both | `21.1.0` – `21.1.x` |
| **Player Animation Library (PAL)** | **Client** | `1.1.6+mc.1.21.1` *(not required on dedicated servers)* |
| **First-person Model** | Client | Optional — live toggle (`F6`) supported seamlessly |

> **Network Protocol Notice:** `v1.1.1` and `v1.1.2` use network protocol version **`2`** (compatible with each other, not multiplayer-compatible with `v1.1.0`). Both client and server must update from `v1.1.0` together.

---

## Commands

Root command: `/dodge` *(alias: `/entitysdodge`)*

| Command | Permission | Description |
| --- | --- | --- |
| `/dodge info [target]` | All players *(OP 2 for others)* | Displays current/max stamina and effective regen, cooldown, i-frame, and base ground dash power stats. |
| `/dodge refill [target]` | OP level 2 | Refills stamina to max and clears cooldown and regen delay (synced immediately to client controls). |
| `/dodge stamina set <amount> [target]` | OP level 2 | Sets current stamina charges within current max capacity. |
| `/dodge stamina add <delta> [target]` | OP level 2 | Adds or subtracts current stamina charges. |
| `/dodge max set <amount> [target]` | OP level 2 | Modifies max stamina capacity (`1–20`) via attribute modifier, compensating external modifiers and keeping current charges clamped to the new max (does not refill). |
| `/dodge max add <delta> [target]` | OP level 2 | Adjusts max stamina capacity relatively. |
| `/dodge max reset [target]` | OP level 2 | Resets command max stamina modifier back to config default. |

---

## Custom Stamina HUD, Sounds & Datapacks

### Stamina HUD & Resource Packs

If no custom textures are provided, the mod renders crisp pixel-bordered fallback indicators that can be placed **Right of Hotbar** *(auto-shifts for left-handed offhand and wraps vertically on narrow screens)*, **Above Food**, **Above Health** *(wraps cleanly at 6 icons per row and reserves stable stack space via `Gui#leftHeight` / `rightHeight`)*, or **Below Crosshair** *(centered rows of 10)* with built-in or custom `#RRGGBB` color themes, a subtle cooldown progress bar, Perfect Dodge flash, and red flash when attempting to dodge with empty stamina or while blocked by hunger.

Resource pack creators can drop custom `.png` icons into `assets/entitys_dodge/textures/gui/` *(or specify any `modid:name` namespace in `textureName`)*, reloadable in-game with **`F3 + T`**:

- **Layered directional pair (recommended):** `<name>_up_bg.png` + `<name>_up_fill.png` (vertical HUD) and `<name>_right_bg.png` + `<name>_right_fill.png` (horizontal HUD) — `_fill` is automatically tinted to the active HUD color theme.
- **Layered generic pair:** `<name>_bg.png` + `<name>_fill.png`.
- **Single texture:** `<name>_up.png`, `<name>_right.png`, or `<name>.png`.

### Custom Sounds (`sounds.json`)

All mod sounds are registered `SoundEvent`s mapped in `assets/entitys_dodge/sounds.json`:

- `entitys_dodge:dodge_roll`
- `entitys_dodge:dodge_dash`
- `entitys_dodge:dodge_air`
- `entitys_dodge:dodge_water`
- `entitys_dodge:perfect_dodge`

### Datapack Damage Tags

Customize i-frame bypasses and Perfect Dodge eligibility via `damage_type` tags:

- `data/entitys_dodge/tags/damage_type/unavoidable.json` — damage types that bypass dodge i-frames (explicit environmental fire types such as `in_fire`, `on_fire`, `campfire`, `lava`, and `hot_floor`, as well as direct `magic`, are unavoidable; Ghast/Blaze fireballs and `indirect_magic` remain dodgeable).
- `data/entitys_dodge/tags/damage_type/prevents_perfect_dodge.json` — damage types that can be evaded without triggering Perfect Dodge rewards (`cactus`, `sweet_berry_bush`, `thorns`, `bad_respawn_point`).

### Syncable Player Attributes (`/attribute` & Gear/Enchantments)

Manual `/attribute ... base set` changes persist across dodges, relogs, dimension transfers, and End portal returns as long as the corresponding config value itself has not changed.

- `entitys_dodge:max_stamina` *(default `3.0`, range `1.0–20.0`)*
- `entitys_dodge:stamina_regen_speed` *(percentage multiplier, default `1.0`, range `0.1–10.0`)*
- `entitys_dodge:dodge_power` *(default `1.15`, range `0.1–5.0`)*
- `entitys_dodge:iframe_duration` *(seconds, default `0.35`, range `0.0–5.0`)*
- `entitys_dodge:cooldown_multiplier` *(percentage multiplier, default `1.0`, range `0.1–5.0`)*

---

## Developer API

Package: `com.entityexep.entitys_dodge.api`

- **`DodgeAPI`:** Static helpers to query/modify `DodgeAttributes`, `getEffectiveServerConfig()` *(returns the synced server snapshot on multiplayer clients)*, stamina (`getStaminaCharges`, `getMaxStaminaCharges`, `setStaminaCharges`, `addStaminaCharges`), timers (`getRemainingCooldownTicks`, `setCooldownTicks` — synced to client, `getRemainingIFrameTicks`, `setIFrameTicks`), and server-authoritative state checks (`isDodgeInvulnerable`, `isActivelyDodging`, `isDolphinLeaping`, `getLastDodgeType`, `canPlayerDodgeInState`).
- **Events (fired on `NeoForge.EVENT_BUS`):**
  - `DodgeEvent.CanDodge` *(client & server, cancellable)* — prevent a dodge early and optionally provide an action-bar `setDenyMessage(Component)`.
  - `DodgeEvent.Pre` *(server, cancellable)* — inspect or adjust `direction`, `power`, `upwardLift`, `staminaCost`, `iFrameTicks`, and `cooldownTicks` (non-finite values are safely ignored/sanitized).
  - `DodgeEvent.Post` *(server)* — fired after a dodge is accepted and executed.
  - `DodgeEvent.Perfect` *(server, cancellable)* — customize `staminaRefund`, `speedBoostTicks`, `grantSpeedBoost`, `spawnParticles`, and `playSound` when an attack is evaded during i-frames.

---

## Building from Source

Requires **Java 21**.

```bash
# Linux / macOS
./gradlew build

# Windows (PowerShell)
.\gradlew.bat build
```

The compiled mod JAR (`entitys_dodge-<version>.jar`) and sources JAR (`entitys_dodge-<version>-sources.jar`) will be output to `build/libs/`.

---

## License & Official Downloads

Starting with **v1.1.1**, **Entity's Dash & Dodge** is licensed under **[All Rights Reserved](LICENSE)** *(earlier releases, including v1.0.0 and v1.1.0, remain under the MIT License)*.

- **Modpacks & Servers:** Allowed in **CurseForge** and **Modrinth** modpacks via their official platforms (with credit and a link to the official project page), and on private or public Minecraft servers (players obtain the mod from official sources).
- **Content creation:** Free to use in videos, streams, screenshots, and reviews (monetization allowed).
- **Addons / Resource Packs / Datapacks / Translations:** Allowed without copying or redistributing the mod's code or JAR (`com.entityexep.entitys_dodge.api` may be used as a dependency).
- **Forks & Unofficial Ports:** Require explicit written permission — open an issue on [GitHub Issues](https://github.com/EntityEXEp/Entity-s-dash-and-dodge/issues) for non-commercial port/fork requests.
- **Not Allowed:** Re-uploading or mirroring the `.jar` on third-party sites (such as 9Minecraft), selling the mod, paywalls/early access, or ad-shortener links (such as Linkvertise/AdFly).

### Official Downloads Only

Download only from official sources — bug reports from unofficial mirrors or unsupported Minecraft versions (only `1.21.1` is supported) are not supported:

- **CurseForge:** [Entity's Dash & Dodge on CurseForge](https://www.curseforge.com/minecraft/mc-mods/entitys-dash-dodge)
- **Modrinth:** [Entity's Dash & Dodge on Modrinth](https://modrinth.com/mod/entitys-dash-and-dodge)
- **GitHub Releases:** [Entity-s-dash-and-dodge Releases](https://github.com/EntityEXEp/Entity-s-dash-and-dodge/releases)