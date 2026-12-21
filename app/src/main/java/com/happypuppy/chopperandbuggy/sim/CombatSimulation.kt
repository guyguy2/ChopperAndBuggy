package com.happypuppy.chopperandbuggy.sim

import kotlin.math.abs
import kotlin.math.cos
import kotlin.math.sin
import kotlin.math.sqrt

/**
 * Pure-Kotlin 60 Hz gameplay simulation: stage progression, waves, Orange Trigger Pods
 * (Shield Orb collect vs 4-shot Shrapnel Smart-Bomb), Goose mini-boss, 4 bosses,
 * AI Wingman, scoring, extra lives, and hit/respawn rules.
 */
class CombatSimulation(seed: Long = 1988L) {
    private var rng = SplitMix64(seed)
    private var nextEntityId = 1

    var phase: GamePhase = GamePhase.INTRO
    var playMode: PlayMode = PlayMode.SOLO
    var stageConfig: StageConfig = StageCatalog.stageFor(1)
        private set

    val player = PlayerState()
    val wingman = WingmanState()
    val goose = GooseState()
    val boss = BossState()

    val enemies = mutableListOf<EnemyEntity>()
    val orangePods = mutableListOf<OrangePodEntity>()
    val shieldOrbs = mutableListOf<ShieldOrbEntity>()
    val weaponCores = mutableListOf<WeaponCoreEntity>()
    val projectiles = mutableListOf<ProjectileEntity>()
    val explosions = mutableListOf<ExplosionFx>()
    val scorePopups = mutableListOf<FloatingScorePopup>()

    private val goldFormations = HashMap<Int, GoldFormationTracker>()
    private var nextFormationId = 1
    private val pendingRocketMissileCoords = mutableListOf<Float>()
    private val onRocketTruckMissile: (Float, Float) -> Unit = { mx, my ->
        pendingRocketMissileCoords.add(mx)
        pendingRocketMissileCoords.add(my)
    }
    private val pendingProjectiles = mutableListOf<ProjectileEntity>()
    private var clearEnemyProjectilesRequested = false
    private var respawnClearOriginX = 0f
    private var respawnClearOriginY = 0f
    private var respawnClearRadiusSq = -1f

    var score: Int = 0
        private set
    var highScore: Int = 0
        private set
    var isNewBest: Boolean = false
        private set
    var lives: Int = CombatConstants.INITIAL_LIVES
        private set
    var stageClock: Float = 0f
        private set
    var scrollOffset: Float = 0f
        private set
    var currentScrollSpeed: Float = 115f
        private set
    var killsSinceGoose: Int = 0
        private set
    var stageClearBonus: Int = 0
        private set
    var shrapnelFlashTimer: Float = 0f
        private set

    private var nextWaveIndex = 0
    private var nextGooseCheckpointIdx = 0
    private var nextExtraLifeScore = 20_000
    private var bossDefeatTimer = -1f
    private var gooseCheckpointsTriggered = 0

    val events = mutableListOf<CombatEvent>()

    fun startMission(
        vehicle: VehicleType,
        mode: PlayMode,
        existingHighScore: Int = 0,
        seed: Long = 1988L,
        startStage: Int = 1,
    ) {
        rng = SplitMix64(seed)
        nextEntityId = 1
        playMode = mode
        score = 0
        highScore = existingHighScore.coerceAtLeast(0)
        isNewBest = false
        lives = CombatConstants.INITIAL_LIVES
        nextExtraLifeScore = 20_000
        killsSinceGoose = 0
        stageClearBonus = 0

        player.vehicle = vehicle
        player.weaponLevel = 1
        player.shieldTimer = 0f
        player.respawnInvulnTimer = 1.5f
        player.animClock = 0f
        resetPlayerPosition()

        wingman.active = (mode == PlayMode.WINGMAN)
        wingman.vehicle = if (vehicle == VehicleType.HELICOPTER) VehicleType.BUGGY else VehicleType.HELICOPTER
        wingman.x = 120f
        wingman.y = if (wingman.vehicle == VehicleType.HELICOPTER) 320f else CombatConstants.GROUND_Y
        wingman.vx = 0f
        wingman.vy = 0f
        wingman.grounded = wingman.vehicle == VehicleType.BUGGY
        wingman.turretAngleDeg = CombatConstants.BUGGY_TURRET_ANGLE_DEG
        wingman.repairTimer = 0f
        wingman.fireCooldown = 0f
        wingman.animClock = 0f

        loadStage(startStage)
        phase = GamePhase.PLAYING
    }

    fun loadStage(absoluteStageNumber: Int) {
        stageConfig = StageCatalog.stageFor(absoluteStageNumber)
        stageClock = 0f
        scrollOffset = 0f
        nextFormationId = 1
        nextWaveIndex = 0
        nextGooseCheckpointIdx = 0
        gooseCheckpointsTriggered = 0
        currentScrollSpeed = stageConfig.scrollSpeed
        bossDefeatTimer = -1f
        shrapnelFlashTimer = 0f
        clearEnemyProjectilesRequested = false
        respawnClearRadiusSq = -1f

        enemies.clear()
        orangePods.clear()
        shieldOrbs.clear()
        weaponCores.clear()
        projectiles.clear()
        pendingProjectiles.clear()
        pendingRocketMissileCoords.clear()
        explosions.clear()
        scorePopups.clear()
        goldFormations.clear()
        events.clear()
        goose.active = false
        goose.segments.clear()
        boss.active = false
        boss.parts.clear()

        player.animClock = 0f
        resetPlayerPosition()
        player.respawnInvulnTimer = 1.6f

        wingman.x = 120f
        wingman.y = if (wingman.vehicle == VehicleType.HELICOPTER) 320f else CombatConstants.GROUND_Y
        wingman.vx = 0f
        wingman.vy = 0f
        wingman.grounded = wingman.vehicle == VehicleType.BUGGY
        wingman.turretAngleDeg = CombatConstants.BUGGY_TURRET_ANGLE_DEG
        wingman.repairTimer = 0f
        wingman.fireCooldown = 0f
        wingman.animClock = 0f
    }

    fun resetForReady() {
        score = 0
        highScore = 0
        isNewBest = false
        stageClearBonus = 0
        phase = GamePhase.READY
    }

    fun advanceToNextStage() {
        val nextStage = stageConfig.stageNumber + 1
        loadStage(nextStage)
        phase = GamePhase.PLAYING
    }

    fun stepFixed(input: InputFrame, dt: Float) {
        if (phase != GamePhase.PLAYING) return

        stageClock += dt
        if (shrapnelFlashTimer > 0f) {
            shrapnelFlashTimer = (shrapnelFlashTimer - dt).coerceAtLeast(0f)
        }

        // Smooth scroll slowdown during Boss lock-on
        val targetScroll = if (boss.active) 0f else stageConfig.scrollSpeed
        currentScrollSpeed += (targetScroll - currentScrollSpeed) * (dt * 3.5f).coerceAtMost(1f)
        scrollOffset += currentScrollSpeed * dt

        // 1. Player & Wingman
        VehicleController.stepPlayer(player, input, dt, projectiles, events)
        WingmanAi.stepWingman(wingman, player, enemies, goose, boss, projectiles, events, dt)

        // 2. Scripted Waves, Goose checkpoints & Boss trigger
        stepStageDirector(dt)

        // 3. Orange Pods & Pickups
        stepPodsAndPickups(dt)

        // 4. Enemies, Goose & Boss AI
        EnemyAndBossAi.stepEnemies(
            enemies = enemies,
            player = player,
            scrollSpeed = currentScrollSpeed,
            projSpeedMult = stageConfig.enemyProjectileSpeedMult,
            dt = dt,
            projectiles = projectiles,
            events = events,
            onEnemyEscaped = { escaped ->
                if (escaped.type == EnemyType.SCOUT_COPTER_GOLD && escaped.formationId > 0) {
                    goldFormations[escaped.formationId]?.escaped = true
                }
            },
            onSpawnHomingMissile = onRocketTruckMissile,
        )
        var rIdx = 0
        while (rIdx + 1 < pendingRocketMissileCoords.size) {
            spawnEnemy(
                EnemyType.HOMING_MISSILE,
                pendingRocketMissileCoords[rIdx],
                pendingRocketMissileCoords[rIdx + 1],
            )
            rIdx += 2
        }
        pendingRocketMissileCoords.clear()

        EnemyAndBossAi.stepGoose(
            goose = goose,
            player = player,
            projSpeedMult = stageConfig.enemyProjectileSpeedMult,
            dt = dt,
            projectiles = projectiles,
            spawnHomingMissile = { mx, my -> spawnEnemy(EnemyType.HOMING_MISSILE, mx, my) },
            events = events,
        )

        EnemyAndBossAi.stepBoss(
            boss = boss,
            player = player,
            projSpeedMult = stageConfig.enemyProjectileSpeedMult,
            dt = dt,
            projectiles = projectiles,
            spawnDrone = { dx, dy -> spawnEnemy(EnemyType.SCOUT_COPTER, dx, dy) },
            spawnMissile = { mx, my -> spawnEnemy(EnemyType.HOMING_MISSILE, mx, my) },
            events = events,
        )

        // 5. Projectiles & Collisions
        stepProjectilesAndCollisions(dt)

        // 6. Visual FX aging
        stepFx(dt)

        // 7. Boss defeat countdown -> Stage Clear
        if (phase == GamePhase.PLAYING && bossDefeatTimer > 0f) {
            bossDefeatTimer -= dt
            if (bossDefeatTimer <= 0f) {
                completeStage()
            }
        }
    }

    private fun stepStageDirector(dt: Float) {
        if (boss.active || bossDefeatTimer > 0f) return

        // Scripted waves scaled by waveCadenceMult
        val effectiveClock = stageClock * stageConfig.waveCadenceMult
        while (nextWaveIndex < stageConfig.scriptedWaves.size) {
            val wave = stageConfig.scriptedWaves[nextWaveIndex]
            if (effectiveClock < wave.triggerTime) break
            spawnWave(wave)
            nextWaveIndex++
        }

        // Guaranteed mid-stage Goose checkpoint(s)
        while (nextGooseCheckpointIdx < stageConfig.gooseCheckpointTimes.size) {
            val cpTime = stageConfig.gooseCheckpointTimes[nextGooseCheckpointIdx]
            if (stageClock < cpTime) break
            nextGooseCheckpointIdx++
            if (!goose.active) {
                gooseCheckpointsTriggered++
                EnemyAndBossAi.triggerGoose(goose, stageConfig.stageNumber, events)
                killsSinceGoose = 0
            }
        }

        // Kill-count Goose trigger (every 30 kills)
        if (!goose.active && killsSinceGoose >= CombatConstants.GOOSE_KILL_THRESHOLD) {
            killsSinceGoose = 0
            EnemyAndBossAi.triggerGoose(goose, stageConfig.stageNumber, events)
        }

        // Boss lock-on after stage duration completes and Goose is cleared
        if (stageClock >= stageConfig.durationSec && !goose.active) {
            EnemyAndBossAi.spawnBoss(boss, stageConfig)
        }
    }

    private fun spawnWave(wave: WaveEvent) {
        when (wave.enemyType) {
            EnemyType.SCOUT_COPTER,
            EnemyType.SCOUT_COPTER_GOLD -> {
                val formId = if (wave.enemyType == EnemyType.SCOUT_COPTER_GOLD) nextFormationId++ else 0
                if (formId > 0) {
                    goldFormations[formId] = GoldFormationTracker(formId, spawned = wave.count)
                }
                val baseY = rng.nextRange(180f, 400f)
                for (i in 0 until wave.count) {
                    val e = spawnEnemy(
                        type = wave.enemyType,
                        x = CombatConstants.OFFSCREEN_RIGHT_SPAWN_X + i * 54f,
                        y = baseY,
                        formationId = formId,
                    )
                    e.vx = -155f
                    e.fireTimer = 1.2f + i * 0.35f
                }
            }
            EnemyType.ROLLING_MINE -> {
                for (i in 0 until wave.count) {
                    spawnEnemy(EnemyType.ROLLING_MINE, CombatConstants.OFFSCREEN_RIGHT_SPAWN_X + i * 110f, CombatConstants.GROUND_Y)
                }
            }
            else -> {
                spawnEnemy(wave.enemyType, CombatConstants.OFFSCREEN_RIGHT_SPAWN_X + 5f, CombatConstants.GROUND_Y)
            }
        }
        if (wave.spawnPodAfter) {
            spawnOrangePod(CombatConstants.OFFSCREEN_RIGHT_SPAWN_X + 50f)
        }
    }

    fun spawnEnemy(
        type: EnemyType,
        x: Float,
        y: Float,
        formationId: Int = 0,
    ): EnemyEntity {
        val hpScale = 1f + 0.10f * (stageConfig.loopNumber - 1)
        val hp = type.baseHp * hpScale
        val entity = EnemyEntity(
            id = nextEntityId++,
            type = type,
            x = x,
            y = y,
            vx = if (type == EnemyType.HOMING_MISSILE) -180f else -140f,
            vy = 0f,
            hp = hp,
            maxHp = hp,
            baseY = y,
            formationId = formationId,
        )
        enemies.add(entity)
        return entity
    }

    fun spawnOrangePod(x: Float): OrangePodEntity {
        val pod = OrangePodEntity(id = nextEntityId++, x = x, y = CombatConstants.GROUND_Y)
        orangePods.add(pod)
        return pod
    }

    fun crackPodIntoShieldOrb(pod: OrangePodEntity): ShieldOrbEntity {
        pod.cracked = true
        val orb = ShieldOrbEntity(
            id = nextEntityId++,
            x = pod.x,
            y = CombatConstants.GROUND_Y + 90f,
            baseY = rng.nextRange(165f, 270f),
        )
        shieldOrbs.add(orb)
        events.add(CombatEvent.PlaySfx(SoundCue.POD_POP))
        return orb
    }

    private fun stepPodsAndPickups(dt: Float) {
        val podIt = orangePods.iterator()
        while (podIt.hasNext()) {
            val pod = podIt.next()
            pod.x -= currentScrollSpeed * dt
            if (pod.x < CombatConstants.OFFSCREEN_LEFT_DESPAWN_X) podIt.remove()
        }

        val orbIt = shieldOrbs.iterator()
        while (orbIt.hasNext()) {
            val orb = orbIt.next()
            orb.age += dt
            orb.x += orb.vx * dt
            orb.y = orb.baseY + sin(orb.age * 3.0f) * 24f

            if (overlaps(player.x, player.centerY, player.halfW + 14f, player.halfH + 14f, orb.x, orb.y, 18f, 18f)) {
                player.shieldTimer = CombatConstants.SHIELD_DURATION_SEC
                events.add(CombatEvent.PlaySfx(SoundCue.SHIELD_PICKUP))
                events.add(CombatEvent.Haptic(25))
                awardScore(500, orb.x, orb.y, "SHIELD!", isBonus = true)
                orbIt.remove()
                continue
            }
            if (orb.x < CombatConstants.OFFSCREEN_LEFT_DESPAWN_X) orbIt.remove()
        }

        val coreIt = weaponCores.iterator()
        while (coreIt.hasNext()) {
            val core = coreIt.next()
            core.age += dt
            core.x += core.vx * dt
            core.y = core.baseY + sin(core.age * 3.2f) * 20f

            if (overlaps(player.x, player.centerY, player.halfW + 14f, player.halfH + 14f, core.x, core.y, 18f, 18f)) {
                if (player.weaponLevel < 3) {
                    player.weaponLevel++
                    awardScore(500, core.x, core.y, "WEP LVL ${player.weaponLevel}", isBonus = true)
                } else {
                    awardScore(CombatConstants.OVERDRIVE_CORE_BONUS, core.x, core.y, "+${CombatConstants.OVERDRIVE_CORE_BONUS} OVERDRIVE", isBonus = true)
                }
                events.add(CombatEvent.PlaySfx(SoundCue.WEAPON_UPGRADE))
                events.add(CombatEvent.Haptic(30))
                coreIt.remove()
                continue
            }
            if (core.x < CombatConstants.OFFSCREEN_LEFT_DESPAWN_X) coreIt.remove()
        }
    }

    private fun stepProjectilesAndCollisions(dt: Float) {
        clearEnemyProjectilesRequested = false
        respawnClearRadiusSq = -1f
        pendingProjectiles.clear()

        val initialCount = projectiles.size
        for (i in 0 until initialCount) {
            if (phase != GamePhase.PLAYING) break
            val p = projectiles[i]
            if (p.dead) continue
            p.age += dt
            p.x += p.vx * dt
            p.y += p.vy * dt

            if (p.x < CombatConstants.PROJECTILE_DESPAWN_LEFT_X ||
                p.x > CombatConstants.PROJECTILE_DESPAWN_RIGHT_X ||
                p.y < CombatConstants.GROUND_Y - 12f ||
                p.y > CombatConstants.WORLD_H + 50f
            ) {
                p.dead = true
                continue
            }

            if (p.fromPlayer) {
                if (handlePlayerProjectileHits(p)) {
                    p.dead = true
                    continue
                }
            } else {
                if (clearEnemyProjectilesRequested) {
                    p.dead = true
                    continue
                }
                if (respawnClearRadiusSq > 0f) {
                    val dx = p.x - respawnClearOriginX
                    val dy = p.y - respawnClearOriginY
                    if (dx * dx + dy * dy <= respawnClearRadiusSq) {
                        p.dead = true
                        continue
                    }
                }
                // Enemy projectile vs player (or shield) or wingman
                if (player.shieldTimer > 0f &&
                    overlaps(player.x, player.centerY, player.halfW + 16f, player.halfH + 16f, p.x, p.y, p.radius, p.radius)
                ) {
                    p.dead = true
                    continue
                }
                if (player.respawnInvulnTimer <= 0f && player.shieldTimer <= 0f &&
                    overlaps(player.x, player.centerY, player.halfW, player.halfH, p.x, p.y, p.radius, p.radius)
                ) {
                    p.dead = true
                    hitPlayer(deferProjectileCleanup = true)
                    continue
                }
                if (wingman.isOperational &&
                    overlaps(wingman.x, wingman.centerY, 13f, 10f, p.x, p.y, p.radius, p.radius)
                ) {
                    p.dead = true
                    WingmanAi.damageWingman(wingman, events)
                    continue
                }
            }
        }

        if (clearEnemyProjectilesRequested) {
            for (p in projectiles) {
                if (!p.fromPlayer) p.dead = true
            }
        } else if (respawnClearRadiusSq > 0f) {
            for (p in projectiles) {
                if (!p.fromPlayer) {
                    val dx = p.x - respawnClearOriginX
                    val dy = p.y - respawnClearOriginY
                    if (dx * dx + dy * dy <= respawnClearRadiusSq) p.dead = true
                }
            }
        }

        projectiles.removeAll { it.dead }
        if (pendingProjectiles.isNotEmpty()) {
            projectiles.addAll(pendingProjectiles)
            pendingProjectiles.clear()
        }

        // Enemy body collision vs player / wingman
        if (phase == GamePhase.PLAYING) {
            val enemyIt = enemies.iterator()
            while (enemyIt.hasNext()) {
                if (phase != GamePhase.PLAYING) break
                val e = enemyIt.next()
                if (overlaps(player.x, player.centerY, player.halfW, player.halfH, e.x, e.centerY, e.type.halfW * 0.8f, e.type.halfH * 0.8f)) {
                    if (player.shieldTimer > 0f) {
                        destroyEnemy(e, enemyIt, scoreMultiplier = 1)
                        continue
                    } else if (player.respawnInvulnTimer <= 0f) {
                        hitPlayer(deferProjectileCleanup = false)
                        if (phase != GamePhase.PLAYING) break
                    }
                }
                if (wingman.isOperational &&
                    overlaps(wingman.x, wingman.centerY, 13f, 10f, e.x, e.centerY, e.type.halfW * 0.75f, e.type.halfH * 0.75f)
                ) {
                    WingmanAi.damageWingman(wingman, events)
                }
            }
        }
    }

    private fun handlePlayerProjectileHits(p: ProjectileEntity): Boolean {
        // 1. Orange Trigger Pods (only player shots crack them, never AI wingman)
        if (!p.isWingman && !p.isShrapnel) {
            for (pod in orangePods) {
                if (!pod.cracked && overlaps(p.x, p.y, p.radius, p.radius, pod.x, pod.y + 12f, 18f, 14f)) {
                    crackPodIntoShieldOrb(pod)
                    return true
                }
            }
        }

        // 2. Floating Shield Orb (4 player hits shatter it into Shrapnel Smart-Bomb!)
        if (!p.isWingman && !p.isShrapnel) {
            val orbIt = shieldOrbs.iterator()
            while (orbIt.hasNext()) {
                val orb = orbIt.next()
                if (overlaps(p.x, p.y, p.radius, p.radius, orb.x, orb.y, 18f, 18f)) {
                    orb.hitsRemaining--
                    events.add(CombatEvent.PlaySfx(SoundCue.ENEMY_HIT))
                    if (orb.hitsRemaining <= 0) {
                        val ox = orb.x
                        val oy = orb.y
                        orbIt.remove()
                        detonateShrapnelSmartBomb(ox, oy)
                    }
                    return true
                }
            }
        }

        // 3. Standard Enemies
        val enemyIt = enemies.iterator()
        while (enemyIt.hasNext()) {
            val e = enemyIt.next()
            if (overlaps(p.x, p.y, p.radius, p.radius, e.x, e.centerY, e.type.halfW, e.type.halfH)) {
                if (e.type == EnemyType.CLAMSHELL_AA && !e.clamshellOpen && !p.isShrapnel) {
                    events.add(CombatEvent.PlaySfx(SoundCue.RICOCHET_METAL))
                    return true
                }
                if (e.type == EnemyType.DIGGER_TRUCK && !p.isAngledShot && !p.isShrapnel && p.vx > 0f && abs(p.vy) < 40f && (e.x - p.x) > 12f) {
                    // Front plow deflects flat horizontal Buggy fire from afar
                    events.add(CombatEvent.PlaySfx(SoundCue.RICOCHET_METAL))
                    return true
                }
                e.hp -= p.damage
                e.hitFlashTimer = 0.08f
                if (e.hp <= 0f) {
                    destroyEnemy(e, enemyIt, scoreMultiplier = if (p.isShrapnel) 2 else 1)
                } else {
                    events.add(CombatEvent.PlaySfx(SoundCue.ENEMY_HIT))
                }
                return !p.isShrapnel
            }
        }

        // 4. Goose segments
        if (!p.isShrapnel && goose.active && goose.warningTimer <= 0f) {
            for (seg in goose.segments) {
                if (seg.hp <= 0f) continue
                if (overlaps(p.x, p.y, p.radius, p.radius, seg.x, seg.y, 28f, 24f)) {
                    seg.hp -= p.damage * p.bossBonusMult
                    seg.hitFlashTimer = 0.08f
                    events.add(CombatEvent.PlaySfx(SoundCue.ENEMY_HIT))
                    if (seg.hp <= 0f) {
                        spawnExplosion(seg.x, seg.y, 1.35f)
                        events.add(CombatEvent.PlaySfx(SoundCue.EXPLOSION_LARGE))
                        events.add(CombatEvent.ScreenShake(0.32f))
                    }
                    checkGooseDefeated()
                    return true
                }
            }
        }

        // 5. Boss parts
        if (!p.isShrapnel && boss.active) {
            val pylonsAlive = boss.parts.any { it.isShieldPylon && it.alive }
            for (part in boss.parts) {
                if (!part.alive) continue
                val px = boss.x + part.offsetX
                val py = boss.y + part.offsetY
                if (overlaps(p.x, p.y, p.radius, p.radius, px, py, part.halfW, part.halfH)) {
                    if (part.isShieldPylon && !part.openWindow) {
                        events.add(CombatEvent.PlaySfx(SoundCue.RICOCHET_METAL))
                        return true
                    }
                    val citadelMult = if (part.isCore && pylonsAlive && boss.type == BossType.MHC2_CITADEL) 0.25f else 1f
                    part.hp -= p.damage * p.bossBonusMult * citadelMult
                    part.hitFlashTimer = 0.08f
                    events.add(CombatEvent.PlaySfx(SoundCue.ENEMY_HIT))
                    if (part.hp <= 0f) {
                        spawnExplosion(px, py, 1.45f)
                        events.add(CombatEvent.PlaySfx(SoundCue.EXPLOSION_LARGE))
                        events.add(CombatEvent.ScreenShake(0.35f))
                    }
                    checkBossDefeated()
                    return true
                }
            }
        }

        return false
    }

    /**
     * Signature Silkworm Shrapnel Smart-Bomb:
     * 24 radial shrapnel bolts, clears all enemy bullets and destroys all regular
     * non-boss enemies onscreen at 2x score, plus 120 burst damage to Goose or Boss.
     */
    fun detonateShrapnelSmartBomb(originX: Float, originY: Float) {
        shrapnelFlashTimer = 0.28f
        events.add(CombatEvent.ShrapnelNukeFlash)
        events.add(CombatEvent.PlaySfx(SoundCue.SHRAPNEL_NUKE))
        events.add(CombatEvent.ScreenShake(0.65f))
        events.add(CombatEvent.Haptic(60))

        // Spawn 24 radial visual & kinetic shrapnel bolts
        for (i in 0 until CombatConstants.SHRAPNEL_BOLT_COUNT) {
            val angle = (i.toFloat() / CombatConstants.SHRAPNEL_BOLT_COUNT) * (2f * Math.PI.toFloat())
            pendingProjectiles.add(
                ProjectileEntity(
                    fromPlayer = true,
                    isShrapnel = true,
                    x = originX,
                    y = originY,
                    vx = cos(angle) * 620f,
                    vy = sin(angle) * 620f,
                    damage = 250f,
                    radius = 8f,
                ),
            )
        }

        // Mark all enemy projectiles onscreen for removal
        clearEnemyProjectilesRequested = true
        for (p in projectiles) {
            if (!p.fromPlayer) p.dead = true
        }

        // Wipe out all regular non-boss enemies at 2x score
        val it = enemies.iterator()
        while (it.hasNext()) {
            val e = it.next()
            destroyEnemy(e, it, scoreMultiplier = 2)
        }

        // 120 burst damage to active Goose or Boss
        if (goose.active && goose.warningTimer <= 0f) {
            val aliveSegs = goose.segments.filter { it.hp > 0f }
            if (aliveSegs.isNotEmpty()) {
                val split = CombatConstants.SHRAPNEL_BOSS_DAMAGE / aliveSegs.size
                for (seg in aliveSegs) {
                    seg.hp -= split
                    seg.hitFlashTimer = 0.14f
                }
                checkGooseDefeated()
            }
        }
        if (boss.active) {
            val aliveParts = boss.parts.filter { it.alive }
            if (aliveParts.isNotEmpty()) {
                val split = CombatConstants.SHRAPNEL_BOSS_DAMAGE / aliveParts.size
                for (part in aliveParts) {
                    part.hp -= split
                    part.hitFlashTimer = 0.14f
                }
                checkBossDefeated()
            }
        }
    }

    private fun destroyEnemy(
        e: EnemyEntity,
        it: MutableIterator<EnemyEntity>,
        scoreMultiplier: Int,
    ) {
        it.remove()
        val pts = (e.type.baseScore * scoreMultiplier * stageConfig.scoreMultiplier).toInt()
        val label = if (scoreMultiplier > 1) "+$pts x2!" else "+$pts"
        awardScore(pts, e.x, e.centerY, label, isBonus = scoreMultiplier > 1)
        spawnExplosion(e.x, e.centerY, if (e.type == EnemyType.BATTLE_TANK) 1.25f else 0.9f)
        events.add(CombatEvent.PlaySfx(SoundCue.EXPLOSION_SMALL))

        if (e.type != EnemyType.HOMING_MISSILE) {
            killsSinceGoose++
            if (!goose.active && !boss.active && bossDefeatTimer <= 0f && killsSinceGoose >= CombatConstants.GOOSE_KILL_THRESHOLD) {
                killsSinceGoose = 0
                EnemyAndBossAi.triggerGoose(goose, stageConfig.stageNumber, events)
            }
        }
        if (e.type == EnemyType.SCOUT_COPTER_GOLD && e.formationId > 0) {
            val tracker = goldFormations[e.formationId]
            if (tracker != null) {
                tracker.killed++
                if (!tracker.escaped && tracker.killed >= tracker.spawned) {
                    goldFormations.remove(e.formationId)
                    val bonus = (CombatConstants.GOLD_SQUAD_BONUS * stageConfig.scoreMultiplier).toInt()
                    awardScore(bonus, e.x, e.centerY + 20f, "+$bonus GOLD SQUAD!", isBonus = true)
                    killsSinceGoose += CombatConstants.GOLD_SQUAD_GOOSE_METER_BOOST
                    events.add(CombatEvent.PlaySfx(SoundCue.FORMATION_BONUS))
                }
            }
        }
    }

    private fun checkGooseDefeated() {
        if (!goose.active || goose.segments.any { it.hp > 0f }) return
        goose.active = false
        val pts = (3000 * stageConfig.scoreMultiplier).toInt()
        awardScore(pts, goose.anchorX, goose.anchorY, "+$pts GOOSE!", isBonus = true)
        spawnExplosion(goose.anchorX, goose.anchorY, 2.0f)
        events.add(CombatEvent.PlaySfx(SoundCue.EXPLOSION_LARGE))
        events.add(CombatEvent.ScreenShake(0.55f))
        events.add(CombatEvent.Haptic(45))

        // Drop glowing Weapon Core
        weaponCores.add(
            WeaponCoreEntity(
                id = nextEntityId++,
                x = goose.anchorX.coerceIn(240f, 820f),
                y = goose.anchorY.coerceIn(160f, 380f),
                baseY = goose.anchorY.coerceIn(160f, 380f),
            ),
        )
    }

    private fun checkBossDefeated() {
        if (!boss.active) return
        val coreDead = boss.parts.firstOrNull { it.isCore }?.alive == false
        val allDead = boss.parts.none { it.alive }
        if (!coreDead && !allDead) return

        boss.active = false
        clearEnemyProjectilesRequested = true
        for (p in projectiles) {
            if (!p.fromPlayer) p.dead = true
        }
        val pts = ((5000 + stageConfig.stageNumber * 1000) * stageConfig.scoreMultiplier).toInt()
        awardScore(pts, boss.x, boss.y, "+$pts BOSS!", isBonus = true)
        spawnExplosion(boss.x, boss.y, 2.4f)
        spawnExplosion(boss.x - 42f, boss.y + 18f, 1.8f)
        spawnExplosion(boss.x + 36f, boss.y - 16f, 1.8f)
        events.add(CombatEvent.PlaySfx(SoundCue.BOSS_EXPLODE))
        events.add(CombatEvent.ScreenShake(0.85f))
        events.add(CombatEvent.Haptic(80))
        bossDefeatTimer = 1.25f
    }

    private fun completeStage() {
        bossDefeatTimer = -1f
        stageClearBonus = 2000 * stageConfig.stageNumber + 500 * lives
        awardScore(stageClearBonus, CombatConstants.WORLD_W * 0.5f, CombatConstants.WORLD_H * 0.55f, "+$stageClearBonus CLEAR", isBonus = true)
        phase = GamePhase.STAGE_CLEAR
        events.add(CombatEvent.PlaySfx(SoundCue.STAGE_CLEAR))
        events.add(CombatEvent.StageCleared(stageConfig.stageNumber, stageClearBonus))
    }

    fun hitPlayer(deferProjectileCleanup: Boolean = false) {
        if (player.shieldTimer > 0f || player.respawnInvulnTimer > 0f || phase != GamePhase.PLAYING) return
        spawnExplosion(player.x, player.centerY, 1.4f)
        events.add(CombatEvent.PlaySfx(SoundCue.PLAYER_DIE))
        events.add(CombatEvent.ScreenShake(0.6f))
        events.add(CombatEvent.Haptic(75))

        lives--
        if (player.weaponLevel > 1) {
            player.weaponLevel--
        }

        if (lives <= 0) {
            lives = 0
            phase = GamePhase.GAME_OVER
            events.add(CombatEvent.GameOver(score, stageConfig.stageNumber))
            return
        }

        resetPlayerPosition()
        player.respawnInvulnTimer = CombatConstants.RESPAWN_INVULN_SEC

        // Clear enemy bullets within 140 u safety radius of spawn
        val radiusSq = CombatConstants.RESPAWN_BULLET_CLEAR_RADIUS * CombatConstants.RESPAWN_BULLET_CLEAR_RADIUS
        if (deferProjectileCleanup) {
            respawnClearOriginX = player.x
            respawnClearOriginY = player.centerY
            respawnClearRadiusSq = radiusSq
        } else {
            projectiles.removeAll { p ->
                !p.fromPlayer && ((p.x - player.x) * (p.x - player.x) + (p.y - player.centerY) * (p.y - player.centerY)) <= radiusSq
            }
        }
    }

    private fun resetPlayerPosition() {
        player.x = 150f
        player.vx = 0f
        player.vy = 0f
        player.pitchDeg = 0f
        player.turretAngleDeg = CombatConstants.BUGGY_TURRET_ANGLE_DEG
        player.focusing = false
        player.fireCooldown = 0f
        player.jumpBufferTimer = 0f
        player.coyoteTimer = 0f
        player.jumpCutApplied = false
        if (player.vehicle == VehicleType.HELICOPTER) {
            player.y = 260f
            player.grounded = false
        } else {
            player.y = CombatConstants.GROUND_Y
            player.grounded = true
        }
    }

    private fun awardScore(points: Int, x: Float, y: Float, popupText: String, isBonus: Boolean) {
        score += points
        if (score > highScore) {
            highScore = score
            isNewBest = true
        }
        while (score >= nextExtraLifeScore) {
            if (lives < CombatConstants.MAX_LIVES) {
                lives++
                events.add(CombatEvent.PlaySfx(SoundCue.EXTRA_LIFE))
                events.add(CombatEvent.ExtraLifeAwarded(lives))
                scorePopups.add(FloatingScorePopup(player.x, player.centerY + 34f, "1-UP!", isBonus = true))
            }
            nextExtraLifeScore = if (nextExtraLifeScore == 20_000) 60_000 else nextExtraLifeScore + 50_000
        }
        scorePopups.add(FloatingScorePopup(x, y, popupText, isBonus = isBonus))
        events.add(CombatEvent.ScorePopup(x, y, popupText, isBonus))
    }

    private fun spawnExplosion(x: Float, y: Float, scale: Float) {
        explosions.add(ExplosionFx(x = x, y = y, scale = scale))
    }

    private fun stepFx(dt: Float) {
        val expIt = explosions.iterator()
        while (expIt.hasNext()) {
            val fx = expIt.next()
            fx.age += dt
            if (fx.age >= fx.duration) expIt.remove()
        }
        val popIt = scorePopups.iterator()
        while (popIt.hasNext()) {
            val pop = popIt.next()
            pop.age += dt
            pop.y += 28f * dt
            if (pop.age >= pop.duration) popIt.remove()
        }
    }

    fun matchesHudSnapshot(snapshot: HudSnapshot): Boolean {
        if (phase != snapshot.phase) return false
        if (player.vehicle != snapshot.vehicle) return false
        if (playMode != snapshot.playMode) return false
        if (stageConfig.biome != snapshot.biome) return false
        if (stageConfig.stageNumber != snapshot.stageNumber) return false
        if (stageConfig.loopNumber != snapshot.loopNumber) return false
        if (score != snapshot.score) return false
        if (highScore != snapshot.highScore) return false
        if (lives != snapshot.lives) return false
        if (player.weaponLevel != snapshot.weaponLevel) return false
        if (player.shieldTimer != snapshot.shieldTimer) return false
        val gooseWarning = goose.active && goose.warningTimer > 0f
        if (gooseWarning != snapshot.gooseWarning) return false
        val gooseActive = goose.active && goose.warningTimer <= 0f
        if (gooseActive != snapshot.gooseActive) return false
        val gooseHpRatio = if (goose.active) (goose.totalHp / goose.maxTotalHp).coerceIn(0f, 1f) else 0f
        if (gooseHpRatio != snapshot.gooseHpRatio) return false
        if (boss.active != snapshot.bossActive) return false
        val bossName = if (boss.active) boss.type.displayName else ""
        if (bossName != snapshot.bossName) return false
        val bossHpRatio = if (boss.active) (boss.totalHp / boss.maxTotalHp).coerceIn(0f, 1f) else 0f
        if (bossHpRatio != snapshot.bossHpRatio) return false
        if (stageClearBonus != snapshot.stageClearBonus) return false
        if (isNewBest != snapshot.isNewBest) return false
        return true
    }

    fun buildHudSnapshot(): HudSnapshot = HudSnapshot(
        phase = phase,
        vehicle = player.vehicle,
        playMode = playMode,
        biome = stageConfig.biome,
        stageNumber = stageConfig.stageNumber,
        loopNumber = stageConfig.loopNumber,
        score = score,
        highScore = highScore,
        lives = lives,
        weaponLevel = player.weaponLevel,
        shieldTimer = player.shieldTimer,
        gooseWarning = goose.active && goose.warningTimer > 0f,
        gooseActive = goose.active && goose.warningTimer <= 0f,
        gooseHpRatio = if (goose.active) (goose.totalHp / goose.maxTotalHp).coerceIn(0f, 1f) else 0f,
        bossActive = boss.active,
        bossName = if (boss.active) boss.type.displayName else "",
        bossHpRatio = if (boss.active) (boss.totalHp / boss.maxTotalHp).coerceIn(0f, 1f) else 0f,
        stageClearBonus = stageClearBonus,
        isNewBest = isNewBest,
    )

    private fun overlaps(
        ax: Float,
        ay: Float,
        ahw: Float,
        ahh: Float,
        bx: Float,
        by: Float,
        bhw: Float,
        bhh: Float,
    ): Boolean = abs(ax - bx) <= (ahw + bhw) && abs(ay - by) <= (ahh + bhh)
}
