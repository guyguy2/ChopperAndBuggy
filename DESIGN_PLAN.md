# Chopper & Jeep - 16-Bit Silkworm Spiritual Successor Design & Implementation Plan

## 1. Silkworm Research Summary (1988 Arcade & 1989 Amiga)

### 1.1 1988 Arcade Original (Tecmo)
*Silkworm* is a horizontal side-scrolling military shoot-'em-up released by Tecmo in 1988. Players pilot combat hardware deployed against the rogue supercomputer **MH-C2**, battling across deserts, night ruins, snow mountain passes, and oceanside military strongholds before facing massive multi-part bosses.

Its defining historical innovation is **asymmetrical dual-vehicle combat**:
- **Player 1 - The Attack Helicopter:** Moves freely across the sky in 8 directions, armed with a forward horizontal autocannon and a downward-angled ground cannon. Agile for dodging aerial waves, though exposed to anti-air flak and homing missiles.
- **Player 2 - The Armored Jeep (ATV):** Travels strictly along the ground roadbed, equipped with a **jump** ability to vault over rolling mines, digger trucks, and low shells, plus a **pivoting roof turret** operated by a gunner that angles forward, upward, and backward to cover rear threats.
- **The "Goose" Mini-Boss & Weapon Upgrades:** Reaching kill-count thresholds triggers a warning and brings in modular segments of the heavy twin-rotor **Goose** mini-boss, which lock together mid-air. Destroying the Goose drops a vital **weapon power-up** (twin/upgraded firepower).
- **Orange Ground Trigger Pods & Shield / Shrapnel Smart-Bomb Risk-Reward:** Shooting orange ground buttons/pods releases a floating **Energy Shield Orb**. Players face an immediate tactical choice:
  - **Touch it** to wrap the vehicle in a temporary invulnerability shield.
  - **Shoot the floating orb repeatedly** to shatter it into a screen-clearing burst of lethal shrapnel that wipes out regular enemies and active projectiles onscreen.
- **Armored Clamshell AA & Ground Obstacles:** Stationary anti-aircraft emplacements close their armored shields between volleys and deflect shots until they reopen; rolling mines, digger trucks, rocket launchers, tanks, and scout copter squadrons force constant vertical and horizontal awareness.
- **Stage Structure & Loop:** Multi-biome horizontal combat zones end in large multi-part bosses (armored gunships, siege trains, carriers, citadel cores) and loop at escalated difficulty after completion.

### 1.2 1989 Amiga Port (The Sales Curve / Random Access, Published by Virgin Mastertronic)
Coded by Ronald Pieket Weeserik with pixel art by Ned Langman and audio by **Barry Leitch**, the 1989 Amiga conversion is celebrated (earning ~92-94% scores in *Zzap!64* and *CU Amiga*) as one of the finest coin-op home conversions of the 16-bit era. Key Amiga characteristics:
- **Barry Leitch Audio Philosophy:** The arcade original played a repetitive in-game music loop continuously behind sound effects. The Amiga version replaced constant in-game music with an iconic, driving Barry Leitch synth-rock title theme while dedicating all 4 channels of the Amiga Paula chip during gameplay to crisp, punchy explosions, gunfire, and engine/rotor feedback.
- **Tactile Home Controls:** Translated both vehicles cleanly onto home joysticks, keeping Jeep jumping and turret angling responsive alongside smooth Helicopter flight.
- **Smooth Parallax & Multiplexed Action:** Delivered fluid horizontal scrolling across rich 16-bit vistas with dense enemy waves and clear sprite silhouettes.

### 1.3 How Chopper & Jeep Honors Both Versions
**Chopper & Jeep** combines the tight, authentic mechanics of Tecmo's 1988 arcade design with the crisp 16-bit presentation and audio discipline of the 1989 Amiga classic, adapted natively for modern Android landscape touch play:
1. **Full Player Choice of Helicopter or Jeep:** Players pick either the **Wasp-9 Gunship (Helicopter)** or the **Duster-4 ATV (Armored Jeep)** right from the Title screen, with distinct physics, weapons, secondary action (`FOCUS` vs `JUMP`), and per-vehicle personal bests.
2. **Optional AI Wingman (`SOLO CLASSIC` vs `+ AI WINGMAN`):** Brings Silkworm's signature 2-vehicle cooperation to solo mobile sessions by pairing the player with a deterministic AI partner driving the complementary vehicle.
3. **Authentic Risk/Reward Systems:** Includes the modular assembling **Goose** mini-boss for weapon upgrades, **Orange Trigger Pods** that pop Shield Orbs (touch for shield vs shoot 4 times for shrapnel nuke), **Clamshell AA** invulnerability windows, and **Gold Flashing Squadrons** for formation bonuses.
4. **Selectable Audio Experience (`Amiga Classic` vs `Full Arcade` vs `Off`):** Defaults to **Full Arcade** (title theme + combat/boss loops) with a one-tap **Amiga Classic** mode in Settings that plays the gritty synth-rock Title theme and switches combat to pure punchy SFX just like the 1989 Amiga release.

---

## 2. Project Identity, Recommended Decisions & Toolchain

- **Title:** Chopper & Jeep
- **Repository Directory:** `/Users/guy/dev/android/games/chopper-and-jeep/`
- **Package ID:** `com.happypuppy.chopperandjeep`
- **Engine & Language:** libGDX `1.14.2` (Kotlin, JVM `17` target)
- **Recommended Design & UX Decisions:**
  1. **Play-Safe Original IP Naming:** Uses `Chopper & Jeep`, `Wasp-9` Helicopter, `Duster-4` Jeep, `Goose` Twin-Rotor Mini-Boss, and `MH-C2 Citadel` inspired homage without infringing Tecmo trademarks.
  2. **16-Bit Neo-Geo / Amiga Pixel Art Style:** Custom cohesive sprites generated on flat `#FF00FF` magenta and alpha-cut via `scripts/process_sprites.py`, paired with 4 parallax widescreen biomes and seamless ground roadbeds.
  3. **Controls:** Landscape dual-thumb layout (`sensorLandscape`) with pointer-isolated left virtual analog stick (`12%` deadzone) + right `FIRE` and contextual `JUMP`/`FOCUS` buttons, plus optional Auto-Fire toggle and full hardware keyboard support.
  4. **Audio Mode Toggle:** Supports `Full Arcade`, `Amiga Classic` (Title synth-rock + combat SFX only), and `Off`, all built on peak-normalized 16-bit mono PCM `.wav` assets.
  5. **Co-op Support:** `SOLO CLASSIC` (default) + optional `+ AI WINGMAN` mode spawning the opposite vehicle as a non-life-draining ally.
- **Build & Google Play Compliance:**
  - Android Gradle Plugin `9.5.2` (built-in Kotlin; do not apply `org.jetbrains.kotlin.android`), Gradle `9.9.2`, Gradle daemon pinned to JDK 21 via `gradle/gradle-daemon-jvm.properties` and test tasks configured with Java 21 toolchain.
  - `minSdk = 26`, `compileSdk = 36`, `targetSdk = 36` (enforced via `androidComponents` release variant policy gate).
  - `abiFilters += listOf("arm64-v8a", "x86_64")`.
  - Extract `natives-arm64-v8a` and `natives-x86_64` `.so` files into git-ignored `app/src/main/jniLibs/` via `:app:copyAndroidNatives`, with `packaging.jniLibs.useLegacyPackaging = false` for 16 KB ELF page alignment.
  - Release build: `isMinifyEnabled = true`, `isShrinkResources = true`, explicit `app/proguard-rules.pro` keeping `com.badlogic.gdx.**` and native methods, `ndk.debugSymbolLevel = "SYMBOL_TABLE"`.
  - Zero `INTERNET` permission in `AndroidManifest.xml` (100% offline-first, no ads, no analytics, no telemetry).
  - Dependencies: `androidx.core:core-splashscreen:1.2.0`, `com.badlogicgames.gdx:gdx:1.14.2`, `com.badlogicgames.gdx:gdx-backend-android:1.14.2`, `junit:junit:4.13.2`.
  - Workspace compliance: MIT `LICENSE` (`Copyright (c) 2026 guyguy2`), `AGENTS.md` + `CLAUDE.md -> AGENTS.md` symlink, and shared skills synced via:
    ```bash
    bash /Users/guy/dev/android/android-hub/scripts/sync-skills.sh --repo /Users/guy/dev/android/games/chopper-and-jeep
    ```
- **Orientation, Viewport & Playfield Geometry:**
  - Orientation: `sensorLandscape`
  - Viewport: `ExtendViewport(960f, 540f)` (Y-up virtual world coordinates; cover-aspect parallax backdrops ensure 20:9 displays like `Pixel_10` have zero black pillarboxes).
  - Top HUD Bar: `y = 488..540` (`52` virtual units tall, inset clear of top display cutout/status bar), tabular figures (`SCORE`, `HI`, `STAGE`, `WEP`, `SHIELD`, `LIVES`) + `>= 48` unit `PAUSE` button in top-right.
  - Active Combat Arena: `y = 74..488` (`414` units of vertical airspace).
  - Scrolling Ground Roadbed: `y = 0..74` (`GROUND_Y = 74f`), where the Jeep drives, mines roll, AA guns anchor, and Orange Trigger Pods sit.
- **Reference Templates:**
  - `/Users/guy/dev/android/games/simple-dig/` (16-bit sprite/SFX scripts, Option A modals, R8 rules, `proguard-rules.pro`)
  - `/Users/guy/dev/android/games/meadow-sweep/` (Gradle 9.9.2 / AGP 9.5.2 / `gradle-daemon-jvm.properties` / JDK 21 test toolchain / splash wiring)
  - `/Users/guy/dev/android/games/root-beer-rush/` (16-bit sprite pipeline, normalized `.wav` SFX/BGM)
  - `/Users/guy/dev/android/games/common_ui/STANDARDS.md`, `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md`, `/Users/guy/dev/android/games/common_ui/libgdx/LIBGDX_GUIDE.md`
- **Canonical Emulator:** `Pixel_10` on `emulator-5564` (always pass `-s emulator-5564`, use `-read-only` for parallel instances, never use bare `adb`, never install test builds on physical phones).

---

## 3. Gameplay Mechanics & Pure-Kotlin Simulation (`sim/`)

All simulation rules, vehicle physics, enemy/boss state machines, AI wingman logic, scoring, and save codecs live in 100% pure Kotlin under `app/src/main/java/com/happypuppy/chopperandjeep/sim/` with zero `android.*` or `com.badlogic.gdx.*` imports so `./gradlew :app:testDebugUnitTest` executes deterministically on the JVM in under a second.

### 3.1 Fixed-Timestep Engine & Determinism
- **Fixed Step:** `STEP = 1f / 60f` (`60 Hz`), `dt` clamped at `<= 0.05f`, maximum `4` substeps per render frame.
- **Deterministic PRNG:** Pure-Kotlin `SplitMix64` seeded per stage/run so unit tests can reproduce exact wave spawns, Goose assemblies, and shrapnel bursts deterministically.
- **World Scroll:** Ground roadbed and ground-anchored enemies scroll leftward at `SCROLL_SPEED` (`115f` world units/sec in desert/city/snow, `130f` in fortress; slows smoothly to `0f` during Boss lock-on).

### 3.2 Playable Vehicles & Asymmetrical Combat

| Attribute | Helicopter (`Wasp-9` Gunship) | Armored Jeep (`Duster-4` ATV) |
|---|---|---|
| Movement Domain | Free 8-way flight (`x in [44..916]`, `y in [104..466]`) | Ground-bound on `GROUND_Y = 74f` (`x in [44..916]`) |
| Speed | `260 u/s` horizontal, `230 u/s` vertical | `245 u/s` horizontal |
| Secondary Action | **FOCUS** (holds both barrels forward in tight high-DPS stream) | **JUMP** (variable height to clear mines, diggers, low shells) |
| Primary Fire | Simultaneous forward stream + `-40 deg` downward ground stream | Pivoting 5-angle roof turret (`0, 35, 80, 145, 180 deg`) |
| Defensive Edge | Soars freely above ground mines & digger trucks | Can fire backward (`145 / 180 deg`) to clear rear ambushers |
| Core Hitbox | `26 x 16` forgiving core inside hull | `24 x 18` compact chassis hitbox |

#### Helicopter Mechanics (`VehicleController.kt`)
- Smooth acceleration/clamped 8-way motion inside `[44..916] x [104..466]`; nose pitches visually (`-10 deg` to `+10 deg`) with horizontal velocity without shifting hitbox fairness.
- **Normal Fire:** Fires alternating/paired forward horizontal rounds (`vx = +680 u/s`) and downward-angled ground cannon rounds (`vx = +490 u/s, vy = -410 u/s`).
- **Focus Fire (`FOCUS` held):** Tightens horizontal speed slightly (`0.82x`) and merges the downward barrel forward so all firepower concentrates directly ahead for rapid air-wave and boss destruction.

#### Armored Jeep Mechanics (`VehicleController.kt`)
- **Jump Physics:** `JUMP_IMPULSE = 430 u/s`, `GRAVITY = 1150 u/s^2`. Releasing `JUMP` while ascending multiplies upward `vy` by `0.55f` for crisp short-hop vs full-arc control. Includes `80 ms` jump input buffer and `60 ms` coyote grace if leaving a ramp/bump.
- **5-Zone Turret Aiming:** Driven intuitively from the virtual stick `(aimX, aimY)` so players never wrestle awkward buttons:
  - Default / Stick Forward or Neutral (`aimX >= -0.25 && aimY < 0.30`): `0 deg` (straight forward)
  - Stick Forward-Up (`aimX >= 0.15 && aimY >= 0.30`): `35 deg` (diagonal air-ground)
  - Stick Straight Up (`|aimX| < 0.35 && aimY >= 0.55`): `80 deg` (overhead anti-air)
  - Stick Back-Up (`aimX <= -0.25 && aimY >= 0.30`): `145 deg` (rear-upper intercept)
  - Stick Back (`aimX < -0.35 && aimY < 0.30`): `180 deg` (rear horizontal defense while reversing or holding ground)
- Turret angle persists cleanly when releasing the stick to neutral unless moving forward (`0 deg` quick-snap option or smooth sticky last-aimed direction when reversing). Visual aiming reticle pip (`22 u` ahead of muzzle) makes the active turret angle unmistakable.

### 3.3 Optional Twin Mode (`+ AI Wingman`)
- Toggled on the Title / Mission Launch card (`SOLO CLASSIC` vs `+ AI WINGMAN`).
- **AI Helicopter Wingman** (when player picks Jeep): Orbits upper-mid left/center airspace (`y ~ 260..390`), dodges nearby bullets/missiles via simple repulsion vector, intercepts incoming `SCOUT_COPTER` waves and drops ground fire on `CLAMSHELL_AA`.
- **AI Jeep Wingman** (when player picks Helicopter): Patrols lower-left highway (`x ~ 110..340`), automatically jumps incoming `ROLLING_MINE` and `DIGGER_TRUCK` hazards using lookahead ray checks, and rotates turret toward nearby threats.
- **Balance Rules:** Wingman deals `45%` of player projectile damage, cannot steal player power-up triggers accidentally (passes safely over Orange Pods without popping unless player shoots, collects nothing), and never deducts player lives: if struck, the Wingman enters a `6.0 s` smoke-out repair retreat offscreen and flies/drives back in. High scores tag runs clearly (`SOLO` vs `TWIN`).

### 3.4 Power-Up Economy, Weapon Tiers & Signature Shield / Shrapnel Nuke
- **Weapon Tiers (`LVL 1 -> LVL 2 -> LVL 3`):**
  - Granted by picking up the glowing **Weapon Core** dropped by destroying **The Goose** (or mid-stage boss).
  - **LVL 1:** Standard single forward + angled/turret stream (`10` dmg/shot, `0.15 s` fire interval).
  - **LVL 2:** Twin heavy barrels (`12` dmg/shot x 2, `0.12 s` interval, faster projectile velocity).
  - **LVL 3:** Overdrive spread (`12` dmg/shot x 3 tight fan with slight armor-pierce pulse against bosses, `0.11 s` interval).
  - Picking up a Weapon Core while already at `LVL 3` awards `+2,000` Overdrive Bonus points.
  - Losing a life steps Weapon Tier down by `1` (minimum `LVL 1`).
- **Orange Ground Trigger Pods & Floating Energy Shield Orb:**
  - `ORANGE_TRIGGER_POD` props scroll along `GROUND_Y`. Shooting a pod once cracks it open and launches a buoyant **Energy Shield Orb** (`SHIELD_ORB`) that bobs gently across `y ~ 150..280` with `4` visible shatter pips.
  - **Path A - Collect for Shield:** Flying/jumping into the orb grants `8.0 s` of full invulnerability (`shieldTimer = 8.0f`, blinking warning during final `2.0 s`), neutralizing projectiles on contact.
  - **Path B - Shoot 4 Times to Shatter (Shrapnel Smart-Bomb):** Hitting the floating orb with `4` player shots causes it to overload and detonate into `24` radial glowing shrapnel bolts that destroy all regular non-boss enemies and clear all enemy projectiles on screen, deal `120` burst damage to any active boss/Goose, and score **2x points** on every enemy destroyed by the blast!
- **Gold Flashing Squadrons:** Waves of `4` gold-tinted `SCOUT_COPTER` units enter in sine arcs. Destroying all `4` before any escapes triggers `+1,000` Formation Clear bonus and advances the Goose kill meter by `+6`.

### 3.5 Enemy Roster & Modular Behaviors (`EnemyAndBossAi.kt`)

| Enemy ID | Domain | Behavior & Counterplay | Base Score |
|---|---|---|---|
| `SCOUT_COPTER` | Air | Enters in 3-4 unit formations (Green standard or Gold bonus) along sine/swoop paths; fires aimed single plasma bolts. | `150` (`+1,000` full Gold wave) |
| `HOMING_MISSILE` | Air | Curving exhaust-trailed missiles fired by heavy copters or rocket trucks; destructible mid-air with player fire. | `100` |
| `CLAMSHELL_AA` | Ground | Armored gun turret anchored to roadbed. Cycles `1.6 s` CLOSED (invulnerable; player bullets spark/ricochet) -> `2.0 s` OPEN (vulnerable; fires 3-way flak spread). | `300` |
| `BATTLE_TANK` | Ground | Heavy tracked vehicle rolling left; absorbs multiple hits, fires horizontal shells (Jeep must jump) and high parabolic arcs. | `400` |
| `ROCKET_TRUCK` | Ground | Mobile SAM carrier launching vertical missiles that curve toward Helicopter altitude. | `350` |
| `DIGGER_TRUCK` | Ground | Low armored bulldozer charging rapidly along `GROUND_Y`. Impervious to horizontal Jeep fire from afar until hit by upward/downward angle or jumped cleanly by Jeep. | `250` |
| `ROLLING_MINE` | Ground | Spiked kinetic mine rolling left along `GROUND_Y`. Can be shot (`100` pts) or cleanly jumped over by the Jeep. | `100` |
| `THE_GOOSE` | Air Mini-Boss | Triggers every `30` enemy kills (and guaranteed mid-stage checkpoint). Warning klaxon sounds; 3 armored hull segments fly in from opposite edges and lock together. Fires twin cannon + homing missiles (`260` HP scaled by stage). Drops `WEAPON_CORE`. | `3,000` |

### 3.6 Biomes, 8 Handcrafted Stages & 4 Multi-Part Bosses (`StageCatalog.kt`)
Stages progress `1 -> 8` across 4 distinct visual biomes (stages `1..4` establish each biome; stages `5..8` escalate elite enemy mixes, faster Goose assembly, and aggressive boss phases), then enter endless **Veteran Loop 2+** (`+20%` enemy projectile speed, denser waves, `+50%` score multiplier).

1. **Stages 1 & 5 - Sunset Desert Highway:**
   - Warm amber canyon mesa parallax, dusty tarmac roadbed, heavy Scout Copters, Clamshell AA, Rolling Mines, Digger Trucks.
   - **Boss 1: Goliath Twin-Rotor Command Gunship** (`650` HP total across destructible Nose Cannon, Belly Rocket Bay, and Armored Core).
2. **Stages 2 & 6 - Midnight Ruined City:**
   - Searchlight-swept silhouette skyline, shattered highway overpass, Rear-ambush copters (showcasing Jeep rear-turret defense), Battle Tanks, Rocket Trucks.
   - **Boss 2: Iron Crawler Armored Siege Train** (`820` HP across 3 rolling armored cars with elevating flak turrets + rear locomotive reactor).
3. **Stages 3 & 7 - Alpine Snow Pass:**
   - Crisp twilight peaks, blizzard-dusted mountain road, high-speed dive squadrons, camouflaged Clamshell AAs, Homing Missile salvos.
   - **Boss 3: Valkyrie Sky-Carrier** (`960` HP; deploys mini-drones from ventral bay while sweeping twin missile pods).
4. **Stages 4 & 8 - Oceanside Fortress (MH-C2 Core):**
   - Steel seawall, searchlights, fortified sea-bridge deck, peak enemy combinations + double-Goose gauntlet in Stage 8.
   - **Boss 4: MH-C2 Rogue Supercomputer Citadel** (`1,200` HP; twin shielded power pylons must be cracked during open windows before the pulsing central AI core takes full damage).

### 3.7 Canonical `GamePhase` State Machine, Lives & Exact Scoring Table

```text
INTRO ---> READY (Vehicle + Mode Select) ---> PLAYING <---> PAUSED
                                                 |
                                                 +---> STAGE_CLEAR ---> PLAYING (next stage)
                                                 |
                                                 +---> GAME_OVER ---> (RETRY / VEHICLE SELECT)
```

- **Lives & Extra Lives:** Starts with `3` lives (cap `5` held in reserve). Extra `+1` life awarded at `20,000`, `60,000`, and every `+50,000` points thereafter.
- **Hit & Respawn Rule:** If `shieldTimer > 0`, hit is absorbed harmlessly with a blue shield ripple. Otherwise, player explodes with trauma shake, `lives--`, weapon tier steps down `1` (`min 1`), all enemy bullets within `140 u` of spawn clear out, and player respawns with `2.5 s` blink invulnerability (`respawnInvulnTimer = 2.5f`). At `0` lives -> `GAME_OVER`.
- **Stage Clear Bonus:** `2,000 * stageNumber` + `500 * remainingLives` bonus tallied cleanly on the Stage Clear card before launching the next biome.

---

## 4. 16-Bit Art Direction, Asset Manifest & Audio Pipeline

Follow `/Users/guy/dev/android/games/common_ui/ASSET_PIPELINE.md` strictly so all art and sound are 100% original, cohesive, license-safe, and verified before integration.

### 4.1 Visual Asset Direction & Processing (`scripts/process_sprites.py`)
- **Unified Style Prefix (`image-generator` subagents):**
  > `1990s 16-bit SNES/Neo-Geo/Amiga arcade pixel art, crisp dark outlines, bold military sci-fi shading, high-contrast silhouettes, strictly NO text, NO letters, NO numbers, NO watermarks, NO UI chrome.`
- **Chroma-Key Rules:** All foreground sprites generated `1:1` on flat solid `#FF00FF` magenta with generous margins, zero floor shadow, explicit facing direction (`facing RIGHT` for player vehicles/shots; `facing LEFT` for opposing enemies/bosses), and **strictly no pink or magenta colors anywhere on subjects** (use ember-orange, cobalt-cyan, gold, olive-drab, crimson-red, and gunmetal grey).
- **Post-Processing & QA:**
  - `scripts/process_sprites.py` runs via `uv run --no-project --with pillow --with numpy` to perform corner-seeded 4-neighbor BFS flood-fill alpha-cut, enclosed interior cutout pass, 2px magenta edge despill, tight-crop + resize, and dark checkerboard (`#1C1412` / `#2C201C`) contact-sheet rendering.
  - Visually inspect the contact sheet before Phase 3 to guarantee zero uncut magenta pockets (between helicopter skids, rotor masts, jeep roll-cage, or turret spokes) and zero clipped outlines.

### 4.2 Complete Visual Asset Manifest (`app/src/main/assets/`)

- **4 Widescreen Parallax Backdrops (`sprites/bg_*.png`, `1024 x 576`, `0.74x` attenuated brightness + edge vignette, scaled with cover aspect):**
  - `bg_desert.png` (Sunset canyon mesas & distant radar towers)
  - `bg_city.png` (Midnight ruined city skyline & searchlights)
  - `bg_snow.png` (Alpine twilight peaks & pine ridges)
  - `bg_fortress.png` (Oceanside steel fortress & stormy horizon)
- **4 Seamless Ground Roadbed Strips (`sprites/road_*.png`, `512 x 96`, horizontally tileable):**
  - `road_desert.png`, `road_city.png`, `road_snow.png`, `road_fortress.png`
- **Player Vehicles & Props (`sprites/`):**
  - `heli_body_1.png`, `heli_body_2.png` (Wasp-9 gunship, 2 rotor-blur / exhaust frames, `96` w)
  - `jeep_body_1.png`, `jeep_body_2.png` (Duster-4 armored jeep wheel-spin frames, `76` w)
  - `jeep_turret.png` (isolated pivoting roof gunner/barrel sprite rotated smoothly to `0/35/80/145/180 deg`)
  - `shield_bubble.png` (translucent cyan hexagonal energy aura)
- **Enemies, Goose & Bosses (`sprites/`):**
  - `enemy_copter_green_1.png`, `enemy_copter_green_2.png`
  - `enemy_copter_gold_1.png`, `enemy_copter_gold_2.png`
  - `enemy_clamshell_closed.png`, `enemy_clamshell_open.png`
  - `enemy_tank.png`, `enemy_rocket_truck.png`, `enemy_digger_truck.png`, `enemy_rolling_mine.png`
  - `enemy_missile.png`
  - `goose_front.png`, `goose_mid.png`, `goose_tail.png` (3 modular heavy twin-rotor segments)
  - `boss_gunship.png` (Goliath Command Gunship)
  - `boss_train_car.png`, `boss_train_engine.png` (Iron Crawler Siege Train)
  - `boss_carrier.png` (Valkyrie Sky-Carrier)
  - `boss_citadel.png` (MH-C2 Supercomputer Citadel)
- **Pickups, Projectiles & VFX (`sprites/`):**
  - `pod_orange_intact.png`, `pod_orange_cracked.png`
  - `orb_shield.png`, `pickup_weapon_core.png`
  - `bullet_player.png`, `bullet_enemy.png`, `shrapnel_bolt.png`
  - `fx_explosion_1.png`, `fx_explosion_2.png`, `fx_explosion_3.png`
- **Branding, Fonts & System Splash:**
  - `fonts/arcade_ui.fnt` + `fonts/arcade_ui.png` (crisp tabular monospace numerals + UI glyph set copied/verified from `simple-dig` / `meadow-sweep`)
  - `images/happy_puppy_logo.png` (copied from `/Users/guy/dev/android/common/puppy_logo_w_word.png` for `INTRO` & `ABOUT`)
  - `res/drawable-xxxhdpi/splash_branding_happy_puppy.webp` (`800x320`) + `values/styles.xml` `#0B1020` Android 12+ system splash + adaptive vector launcher icon (`res/mipmap-anydpi-v26/`).

### 4.3 Audio Manifest (`scripts/generate_sfx.py`)
Synthesize all audio as `22050 Hz` 16-bit mono PCM `.wav` files (zero external licensing risk, instant `SoundPool` load, verified with `ffmpeg -af volumedetect`):
- **22 Peak-Normalized SFX (`-0.7 dB` peak):**
  - `heli_gun.wav` (punchy rapid autocannon burst)
  - `jeep_gun.wav` (crisp heavy rifle/turret snap)
  - `jeep_jump.wav` (hydraulic spring + boost whoosh)
  - `jeep_land.wav` (suspension thud)
  - `rotor_loop.wav` (subtle low-pass helicopter chop loop, silenced cleanly on `PAUSED` / `onPause()`)
  - `ricochet_metal.wav` (high-pitched metallic ping when shooting closed Clamshell AA)
  - `goose_klaxon.wav` (urgent 2-tone military alert before Goose enters)
  - `goose_assemble.wav` (heavy hydraulic lock clank)
  - `enemy_hit.wav` (armor crunch)
  - `explosion_small.wav`, `explosion_large.wav`, `boss_explode.wav` (multi-layered retro noise + sub-bass boom)
  - `missile_launch.wav` (short rocket hiss)
  - `pod_pop.wav` (hollow launch pop when orange pod spawns shield orb)
  - `shield_pickup.wav` (ascending shimmering barrier chord)
  - `shrapnel_nuke.wav` (glass shatter + massive screen-clearing detonation)
  - `weapon_upgrade.wav` (triumphant 3-note arpeggio chime)
  - `formation_bonus.wav` (bright gold squadron fanfare)
  - `extra_life.wav` (classic arcade 1-UP jingle)
  - `player_die.wav` (descending explosion crunch)
  - `stage_clear.wav` (heroic stage victory fanfare)
  - `ui_click.wav` (crisp tactile UI tap)
- **4 Peak-Normalized Music Tracks (`-6.0 dB` peak):**
  1. `music/title_theme.wav` - 100% original driving Amiga-style synth-rock anthem (homage to Barry Leitch's gritty bassline & lead energy)
  2. `music/combat_theme.wav` - tight, energetic 16-bit side-scrolling action loop
  3. `music/boss_theme.wav` - urgent high-tempo boss encounter loop
  4. `music/victory_fanfare.wav` - triumphant mission-complete stinger
- **Music Mode Selector in Settings:**
  - `Full Arcade` (Default): Plays `title_theme`, `combat_theme`, `boss_theme`, and `victory_fanfare`.
  - `Amiga Classic`: Plays `title_theme` on Title/Menu, and switches to **SFX-only** during active combat (honoring the authentic 1989 Amiga Paula-chip experience).
  - `Off`: Mutes all music while keeping SFX configurable independently.

---

## 5. Controls, Option A Dark-First UI & Accessibility

### 5.1 Multi-Touch Landscape Controls (`CombatInputController.kt`)
- **Pointer Isolation:** Every active finger is tracked strictly by `pointer` index (`stickPointerId`, `firePointerId`, `secondaryPointerId`). A thumb holding `FIRE` or tapping `JUMP`/`FOCUS` never hijacks or resets the left analog stick.
- **Left Virtual Analog Stick:** Anchored in lower-left safe zone (`center ~ (118, 118)`, `maxRadius = 62f`, `12%` deadzone, smooth clamped output `[-1, 1]`).
  - For Helicopter: steers smooth 8-way flight.
  - For Jeep: X-axis drives left/right along roadbed; `(X, Y)` vector drives the 5-angle pivoting turret seamlessly.
- **Right Action Cluster:** Anchored in lower-right safe zone, inset `>= 20` units clear of edges and Android gesture bars:
  - Primary `FIRE` button (`radius = 44f`, `>= 88` u diameter >= `48dp` touch floor), shows glow ring when Auto-Fire is active.
  - Secondary contextual button (`radius = 36f`, `>= 72` u diameter): labeled **`JUMP`** (emerald/amber highlight) when piloting Jeep; labeled **`FOCUS`** (cyan lock icon) when piloting Helicopter.
- **Hardware Keyboard Support:** Arrow keys / `WASD` move/aim, `Space` / `Z` fire, `X` / `Shift` jump or focus, `P` / `Esc` / Android `BACK` pause/resume cleanly.

### 5.2 HappyPuppyApps Option A Dark-First UI & Modals (`CombatHudAndModals.kt`)
Follow `/Users/guy/dev/android/games/common_ui/STANDARDS.md`:
- **Shared Palette Tokens:**
  - `bg_canvas = #0B1020`, `surface_hud = #11182C` (95% alpha), `surface_card_elevated = #18223D`, `border_subtle = #2B3A5C`, `scrim_modal = #070B16` (72% alpha), `text_primary = #F8FAFC`, `text_secondary = #94A3B8`, `accent_primary = #22D3EE`, `accent_warn = #F59E0B`, `accent_danger = #FB7185`, `accent_success = #34D399`.
- **Automated WCAG Contrast Verification:** Add a JVM unit test (`ThemeContrastTest.kt`) asserting `>= 4.5:1` contrast for all text/background pairs and `>= 3.0:1` for UI accents.
- **Top HUD Bar (`52` u height):** Tabular numerals for `SCORE`, `HI`, `STG`, Weapon Tier badge (`W1/W2/W3`), Shield countdown bar when active, Goose warning banner/gauge, Lives icons (`<= 5`), and `>= 48` u `PAUSE` button.
- **Title / Mission Launch Card (`READY`):**
  - Compact 2-column vehicle selector cards (**Wasp-9 Helicopter** vs **Duster-4 Jeep**) showing mini vehicle sprite, weapon summary, and per-vehicle High Score.
  - Mode pill toggle: **`SOLO CLASSIC`** vs **`+ AI WINGMAN`**.
  - Primary **`LAUNCH MISSION`** CTA + **`SETTINGS`** and **`HOW TO PLAY`** (concise 1-card tip showing Shield Orb touch vs shoot-to-nuke mechanic).
- **Pause, Stage Clear & Game Over Modals:**
  - All modals (`maxWidth = 420`, `radius_lg = 16`, `24` inner padding) consume 100% of pointer events so touch controls underneath cannot receive stray taps.
  - Auto-pause on Android `onPause()` / `ApplicationAdapter.pause()` and `BACK` key, immediately silencing `rotor_loop.wav` and BGM.
- **Settings Screen (Option A Grouped Cards - Every Toggle Wired):**
  1. **Audio & Feedback:** Sound Effects (`On/Off`), Music Mode (`Full Arcade` / `Amiga Classic` / `Off`), Haptics (`On/Off`).
  2. **Gameplay & Controls:** Auto-Fire (`Off` / `On`), Default Mode (`Solo` / `Wingman`).
  3. **Accessibility:** Reduced Motion / Screen Shake (`Off` / `On`, OR'd with system `ANIMATOR_DURATION_SCALE == 0`).
  4. **Data & About:** Reset High Scores (guarded by confirmation dialog with **`Cancel`** safe default) and **About Chopper & Jeep** (`versionName (versionCode)`, Happy Puppy badge, `"Offline-first - No data collected"`, Privacy Policy link placeholder / MIT License info).
- **Splash & Studio Intro (`StartupSplashController.kt`):**
  - Android 12+ system splash (`#0B1020`, vector icon, `splash_branding_happy_puppy.webp`), seamlessly transitioning into the `~1.1 s` tap-to-skip Happy Puppy Presents + game emblem intro.

---

## 6. Kotlin + libGDX Architecture & Exact File Layout

```text
/Users/guy/dev/android/games/chopper-and-jeep/
├── AGENTS.md
├── CLAUDE.md -> AGENTS.md
├── LICENSE                                  # MIT License (Copyright (c) 2026 guyguy2)
├── README.md
├── build.gradle.kts
├── settings.gradle.kts
├── gradle.properties
├── gradle/
│   ├── libs.versions.toml
│   └── gradle-daemon-jvm.properties         # Toolchain pinned to JDK 21
├── screenshots/                             # Verified Pixel_10 emulator captures
├── scripts/
│   ├── process_sprites.py                   # Alpha-cut, interior cutout, 2px despill, contact sheet
│   └── generate_sfx.py                      # 22 SFX + 4 music WAV synthesis + volumedetect audit
└── app/
    ├── build.gradle.kts                     # libGDX 1.14.2, targetSdk = 36, copyAndroidNatives, R8
    ├── proguard-rules.pro
    └── src/
        ├── main/
        │   ├── AndroidManifest.xml          # sensorLandscape, exported launcher, zero INTERNET perm
        │   ├── assets/
        │   │   ├── fonts/                   # arcade_ui.fnt + arcade_ui.png
        │   │   ├── images/                  # happy_puppy_logo.png
        │   │   ├── music/                   # title_theme, combat_theme, boss_theme, victory_fanfare
        │   │   ├── sfx/                     # 22 peak-normalized WAV SFX
        │   │   └── sprites/                 # Backdrops, roads, vehicles, enemies, Goose, bosses, VFX
        │   ├── res/                         # Adaptive launcher icon + #0B1020 splash theme + strings.xml
        │   └── java/com/happypuppy/chopperandjeep/
        │       ├── AndroidLauncher.kt       # Splash hold, edge-to-edge dark bars, ANIMATOR_DURATION_SCALE
        │       ├── ChopperAndJeepGdxGame.kt # Thin ApplicationAdapter, ExtendViewport(960, 540), lifecycle
        │       ├── sim/                     # 100% PURE KOTLIN (zero android.* / com.badlogic.gdx.* imports)
        │       │   ├── CombatModels.kt      # VehicleType, PlayMode, GamePhase, EnemyType, Event, HudState
        │       │   ├── StageCatalog.kt      # 4 biomes, 8 scripted/wave stages, Loop 2+ scaling, boss configs
        │       │   ├── VehicleController.kt # Heli 8-way/Focus & Jeep Jump/5-angle turret physics
        │       │   ├── EnemyAndBossAi.kt    # Scout waves, Clamshell AA, Tanks, Goose 3-part assembly, 4 Bosses
        │       │   ├── WingmanAi.kt         # Deterministic AI Helicopter / AI Jeep partner behaviors
        │       │   ├── CombatSimulation.kt  # Core 60 Hz collision, Orange Pod Shield/Shrapnel Nuke, scoring
        │       │   ├── CombatEngine.kt      # Fixed-timestep accumulator + event buffer + snapshot builder
        │       │   └── CombatSaveCodec.kt   # Corruption-safe high score & mid-run settings codec
        │       ├── render/
        │       │   ├── CombatSprites.kt     # Texture loader & centralized dispose()
        │       │   ├── ParallaxRenderer.kt  # Cover-aspect backdrop + scrolling roadbed layers
        │       │   └── CombatRenderer.kt    # Painter's order, pooled explosions/sparks, GL_BLEND hygiene
        │       ├── input/
        │       │   └── CombatInputController.kt # Pointer-isolated virtual stick + Fire + Jump/Focus + keys
        │       ├── audio/
        │       │   └── CombatAudioController.kt # Cooldown SFX pool, rotor loop, 3 music modes, haptics, shake
        │       ├── ui/
        │       │   ├── GameUiPrimitives.kt  # Option A dark-first HUD bar, modal cards, buttons, hit-testing
        │       │   ├── StartupSplashController.kt # Tap-to-skip Happy Puppy intro controller
        │       │   └── CombatHudAndModals.kt # HUD, Vehicle Select Title, Pause, Stage Clear, Game Over, Settings, About
        │       └── data/
        │           └── GameRepository.kt    # Local Preferences (per-vehicle/mode scores, music mode, toggles)
        └── test/java/com/happypuppy/chopperandjeep/sim/
            ├── VehicleMechanicsTest.kt      # Heli Focus, Jeep Jump buffer/coyote/cut, 5-angle turret aiming
            ├── ShieldAndGooseTest.kt        # Orange Pod -> Shield collect vs 4-hit Shrapnel Nuke, Goose assembly
            ├── EnemyAndBossTest.kt          # Clamshell AA armor window, rolling mines, all 4 bosses, Loop 2+
            ├── WingmanAndScoringTest.kt     # AI Wingman non-life-loss repair retreat, Gold wave bonus, 1-UPs
            ├── CombatSimulationTest.kt      # Fixed-timestep determinism, hit/respawn safety radius, stage clear
            └── ThemeContrastTest.kt         # WCAG >= 4.5:1 text & >= 3.0:1 UI accent contrast assertions
```

---

## 7. Phased Implementation & Verification Plan

### Phase 1: Repository Scaffold, Pure-Kotlin Simulation & JVM Tests
1. Create `/Users/guy/dev/android/games/chopper-and-jeep/` with Gradle `9.9.2` / AGP `9.5.2` / libGDX `1.14.2` config (`targetSdk = 36`, `copyAndroidNatives`, `useLegacyPackaging = false`, `proguard-rules.pro`, `gradle-daemon-jvm.properties` JDK 21), `AGENTS.md`, `CLAUDE.md -> AGENTS.md`, MIT `LICENSE`, and sync shared skills.
2. Implement all `sim/` modules (`CombatModels.kt`, `StageCatalog.kt`, `VehicleController.kt`, `EnemyAndBossAi.kt`, `WingmanAi.kt`, `CombatSimulation.kt`, `CombatEngine.kt`, `CombatSaveCodec.kt`) with zero Android/libGDX imports.
3. Write `>= 30` deterministic JVM unit tests verifying Helicopter Focus fire, Jeep variable jump + 5-angle turret aiming, Orange Trigger Pod -> Shield Orb touch vs 4-hit Shrapnel Smart-Bomb, Clamshell AA invulnerability window, Goose 3-segment assembly & Weapon Core drops, Gold Squadron bonus, AI Wingman non-life-loss repair behavior, 4-boss progression + Loop 2+, extra lives, and WCAG contrast ratios.

### Phase 2: Custom 16-Bit Art, Contact-Sheet QA & Normalized Audio
1. Launch parallel `image-generator` subagents using the unified 16-bit SNES/Neo-Geo/Amiga arcade prefix to generate the 4 biome backdrops, 4 seamless roadbed tiles, Helicopter/Jeep/turret sprites, all enemy units, 3-part Goose, 4 bosses, Orange Pod/Shield Orb/Weapon Core, projectiles, and explosion frames.
2. Run `scripts/process_sprites.py` for BFS alpha-cut, interior cutout, 2px magenta despill, tight-crop/resize, and dark checkerboard contact-sheet generation; visually inspect the contact sheet and regenerate any sprite with artifacts or clipped edges.
3. Copy `/Users/guy/dev/android/common/puppy_logo_w_word.png` to `assets/images/happy_puppy_logo.png` and wire `arcade_ui.fnt/.png` plus adaptive launcher and `#0B1020` splash resources.
4. Run `scripts/generate_sfx.py` to synthesize all `22` SFX (`-0.7 dB` peak) and `4` music tracks (`-6.0 dB` peak) and verify loudness on every file via `ffmpeg -af volumedetect`.

### Phase 3: Rendering, Multi-Touch Controls, Audio & Option A UI
1. Implement `CombatSprites.kt`, `ParallaxRenderer.kt` (cover-aspect scaling + scrolling roadbeds), and `CombatRenderer.kt` (strict painter's order, pooled particles/projectiles, `GL_BLEND` hygiene, zero per-frame allocations).
2. Implement `CombatInputController.kt` (pointer-isolated virtual analog stick + `FIRE` + `JUMP`/`FOCUS` + hardware keyboard) and `CombatAudioController.kt` (cooldown-throttled SFX, `rotor_loop` lifecycle, `Full Arcade` / `Amiga Classic` / `Off` music modes, haptics, `reducedMotion` screen shake).
3. Implement `GameUiPrimitives.kt`, `StartupSplashController.kt`, `CombatHudAndModals.kt`, `GameRepository.kt`, `ChopperAndJeepGdxGame.kt`, and `AndroidLauncher.kt`.

### Phase 4: Full Verification Gate, `Pixel_10` Smoke Test & Local Commit
1. Run full Gradle verification:
   ```bash
   JAVA_HOME="/Applications/Android Studio.app/Contents/jbr/Contents/Home" \
     ./gradlew :app:testDebugUnitTest :app:lintDebug :app:assembleRelease
   ```
2. Verify `16 KB` ELF page alignment (`align 2**14` or `2**16`) on all `lib/arm64-v8a/*.so` and `x86_64` entries inside `app-release.apk` via `llvm-objdump -p`.
3. Install and smoke-test `app-release.apk` on `Pixel_10` (`-s emulator-5564`):
   - Measure cold start via `am start -W`.
   - Exercise Title (Helicopter vs Jeep + AI Wingman toggle), live Helicopter combat, live Jeep combat (jump + turret aim), Boss/Goose encounter, Pause/Resume + `HOME` auto-pause, Settings (`Amiga Classic` music mode toggle, Auto-Fire, Reduced Motion), and About screen.
   - Confirm clean `logcat` (zero crashes/ANRs/OpenGL errors) and capture verified screenshots into `screenshots/`.
4. Write `README.md` with screenshot gallery, Silkworm heritage & mechanics overview, architecture tree, and `[MIT](LICENSE)` link, then initialize local git and commit verified changes cleanly on `main` (never push to remote or publish to Google Play without explicit approval).
