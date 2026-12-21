# Chopper & Buggy

A 16-bit libGDX (Kotlin) horizontal arcade shoot-'em-up for Android, built as an original spiritual successor to Tecmo's 1988 coin-op and The Sales Curve's 1989 Amiga conversion of *Silkworm*.

- **Package ID:** `com.happypuppy.chopperandbuggy`
- **Engine:** libGDX `1.14.2` (Kotlin, JVM `17`), AGP `9.5.2`, Gradle `9.9.2`
- **Android Compliance:** `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36`, 16 KB ELF page alignment, R8 minified release, zero `INTERNET` permission (100% offline-first, no ads, no analytics)

---

## Screenshots

| Title & Unit Select | Wasp-9 Helicopter Combat |
|---|---|
| ![Title Ready](screenshots/01_title_ready.png) | ![Helicopter Gameplay](screenshots/02_helicopter_gameplay.png) |

| Duster-4 Buggy + AI Wingman | Mission Paused |
|---|---|
| ![Buggy and Wingman](screenshots/03_buggy_wingman_gameplay.png) | ![Mission Paused](screenshots/04_paused.png) |

| Settings (Amiga Classic Mode) | About |
|---|---|
| ![Settings](screenshots/05_settings.png) | ![About](screenshots/06_about.png) |

---

## Gameplay & Mechanics

### Asymmetrical Dual Vehicles
- **Wasp-9 Gunship (Helicopter):** Free 8-way aerial flight with simultaneous forward autocannon and `-40 deg` downward ground cannon. Toggle **`FOCUS`** to lock all barrels into a concentrated high-DPS forward stream.
- **Duster-4 ATV (Armored Buggy):** Drives along the highway roadbed with variable-height **`JUMP`** (`80 ms` input buffer, `60 ms` coyote grace, early-release hop cut) to vault mines, digger trucks, and low shells, firing a straight-forward (`0 deg`) hood cannon and a `45 deg` upward-facing roof turret simultaneously.

### Optional AI Wingman (`SOLO CLASSIC` vs `+ AI WINGMAN`)
Toggle cooperative play from the Title card to deploy an AI partner driving the complementary vehicle (`45%` damage, never consumes player lives or steals pickups, enters a `6.0 s` repair retreat if struck).

### Signature Risk/Reward Systems
- **Orange Trigger Pods -> Shield Orb / Shrapnel Smart-Bomb:** Shoot ground Orange Pods to launch a floating Energy Shield Orb (`4` shatter pips). Touch the orb for an `8.0 s` invulnerability shield, **or** shoot it `4` times to detonate a 24-bolt Shrapnel Smart-Bomb that clears regular enemies and projectiles at `2x` score and deals `120` burst damage to active bosses.
- **Clamshell AA:** Cycles between closed invulnerable armor (deflects shots with metallic ricochet) and open firing windows.
- **The Goose Mini-Boss:** Triggers every `30` enemy kills (and stage checkpoints), assembling from `3` modular hull segments mid-air and dropping a **Weapon Core** (`LVL 1 -> LVL 2 -> LVL 3`, or `+2,000` Overdrive Bonus).
- **4 Biomes, 8 Stages & Veteran Loop 2+:** Sunset Desert Highway (`Goliath Gunship`), Midnight Ruined City (`Iron Crawler Train`), Alpine Snow Pass (`Valkyrie Carrier`), and Oceanside Fortress (`MH-C2 Citadel`).
- **Audio Modes:** `Full Arcade` (title + combat/boss loops), `Amiga Classic` (synth-rock title theme + pure punchy combat SFX honoring the 1989 Amiga Paula-chip release), and `Off`.

---

## Architecture

- `app/src/main/java/com/happypuppy/chopperandbuggy/sim/`: 100% pure-Kotlin 60 Hz deterministic simulation (`CombatModels.kt`, `StageCatalog.kt`, `VehicleController.kt`, `EnemyAndBossAi.kt`, `WingmanAi.kt`, `CombatSimulation.kt`, `CombatEngine.kt`, `CombatSaveCodec.kt`, `UiControlSpecs.kt`) with zero `android.*` or `com.badlogic.gdx.*` imports.
- `render/`, `input/`, `audio/`, `ui/`, `data/`: Allocation-free painter's-order rendering with cover-aspect parallax backdrops, pointer-isolated multi-touch controls, cooldown-throttled 16-bit PCM `.wav` audio, HappyPuppyApps Option A dark-first HUD/modals, and local Preferences persistence.

---

## Build & Verification

```bash
JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
  ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
```

---

## License

Licensed under the [MIT](LICENSE) License.
