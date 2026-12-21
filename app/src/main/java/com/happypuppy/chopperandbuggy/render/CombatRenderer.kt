package com.happypuppy.chopperandbuggy.render

import com.badlogic.gdx.graphics.Color
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.g2d.GlyphLayout
import com.badlogic.gdx.graphics.g2d.SpriteBatch
import com.badlogic.gdx.graphics.glutils.ShapeRenderer
import com.happypuppy.chopperandbuggy.sim.BossType
import com.happypuppy.chopperandbuggy.sim.CombatConstants
import com.happypuppy.chopperandbuggy.sim.CombatSimulation
import com.happypuppy.chopperandbuggy.sim.EnemyType
import com.happypuppy.chopperandbuggy.sim.GooseSlot
import com.happypuppy.chopperandbuggy.sim.PlayerState
import com.happypuppy.chopperandbuggy.sim.VehicleType
import com.happypuppy.chopperandbuggy.ui.GameUiPalette
import com.happypuppy.chopperandbuggy.ui.GameUiPrimitives
import kotlin.math.cos
import kotlin.math.sin

/**
 * Allocation-free painter's-order gameplay renderer.
 * Draws backdrop/roadbed -> ground shadow contrast -> game sprites -> vector FX -> popups.
 */
class CombatRenderer(
    private val sprites: CombatSprites,
    private val parallax: ParallaxRenderer,
) {
    private val scratchColor = Color()
    private val scratchLayout = GlyphLayout()

    // Fixed-size spark particle pool (zero per-frame allocations)
    private val sparkCount = 48
    private val sparkX = FloatArray(sparkCount)
    private val sparkY = FloatArray(sparkCount)
    private val sparkVx = FloatArray(sparkCount)
    private val sparkVy = FloatArray(sparkCount)
    private val sparkLife = FloatArray(sparkCount)
    private var sparkCursor = 0

    fun spawnBurstSparks(x: Float, y: Float, count: Int = 8) {
        for (i in 0 until count) {
            val idx = sparkCursor
            sparkCursor = (sparkCursor + 1) % sparkCount
            val angle = (i.toFloat() / count.coerceAtLeast(1)) * 6.283185f + (idx * 0.37f)
            val spd = 90f + (idx % 5) * 32f
            sparkX[idx] = x
            sparkY[idx] = y
            sparkVx[idx] = cos(angle) * spd
            sparkVy[idx] = sin(angle) * spd
            sparkLife[idx] = 0.28f
        }
    }

    fun stepParticles(dt: Float) {
        for (i in 0 until sparkCount) {
            if (sparkLife[i] > 0f) {
                sparkLife[i] -= dt
                sparkX[i] += sparkVx[i] * dt
                sparkY[i] += sparkVy[i] * dt
                sparkVy[i] -= 180f * dt
            }
        }
    }

    fun render(
        batch: SpriteBatch,
        shapes: ShapeRenderer,
        sim: CombatSimulation,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        reducedMotion: Boolean,
        drawEntities: Boolean = true,
    ) {
        // 1. Backdrop + seamless roadbed
        batch.begin()
        parallax.renderBackdropAndRoad(
            batch = batch,
            biome = sim.stageConfig.biome,
            scrollOffset = sim.scrollOffset,
            leftX = leftX,
            bottomY = bottomY,
            worldW = worldW,
            worldH = worldH,
        )
        batch.end()

        // 2. Arena contrast floor band & subtle ground shadow strips
        val overscan = ParallaxRenderer.SHAKE_OVERSCAN
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        scratchColor.set(GameUiPalette.SCRIM_MODAL.r, GameUiPalette.SCRIM_MODAL.g, GameUiPalette.SCRIM_MODAL.b, 0.36f)
        shapes.color = scratchColor
        shapes.rect(leftX - overscan, CombatConstants.GROUND_Y, worldW + overscan * 2f, 24f)
        shapes.end()

        if (!drawEntities) return

        // 3. Game Sprites Pass
        batch.begin()
        drawOrangePods(batch, sim)
        drawEnemies(batch, sim)
        drawGoose(batch, sim)
        drawBoss(batch, sim)
        drawPickups(batch, sim)
        drawWingman(batch, sim)
        drawPlayer(batch, sim, reducedMotion)
        drawProjectiles(batch, sim)
        drawExplosions(batch, sim)
        drawScorePopups(batch, sim)
        batch.end()

        // 4. Vector FX Pass (reticle pip, orb shatter pips, boss/goose HP bars, sparks, nuke flash)
        GameUiPrimitives.enableAlphaBlend()
        shapes.begin(ShapeRenderer.ShapeType.Filled)
        drawVectorOverlays(shapes, sim, leftX, bottomY, worldW, worldH, reducedMotion)
        shapes.end()
    }

    private fun drawOrangePods(batch: SpriteBatch, sim: CombatSimulation) {
        batch.setColor(1f, 1f, 1f, 1f)
        for (i in 0 until sim.orangePods.size) {
            val pod = sim.orangePods[i]
            val tex = if (pod.cracked) sprites.podOrangeCracked else sprites.podOrangeIntact
            drawAnchoredBottom(batch, tex, pod.x, pod.y, 38f)
        }
    }

    private fun drawEnemies(batch: SpriteBatch, sim: CombatSimulation) {
        for (i in 0 until sim.enemies.size) {
            val e = sim.enemies[i]
            if (e.hitFlashTimer > 0f) {
                batch.setColor(1f, 0.6f, 0.5f, 1f)
            } else {
                batch.setColor(1f, 1f, 1f, 1f)
            }
            val frame2 = ((e.age * 14f).toInt() % 2) == 1
            val tex = when (e.type) {
                EnemyType.SCOUT_COPTER -> if (frame2) sprites.enemyCopterGreen2 else sprites.enemyCopterGreen1
                EnemyType.SCOUT_COPTER_GOLD -> if (frame2) sprites.enemyCopterGold2 else sprites.enemyCopterGold1
                EnemyType.CLAMSHELL_AA -> if (e.clamshellOpen) sprites.enemyClamshellOpen else sprites.enemyClamshellClosed
                EnemyType.BATTLE_TANK -> sprites.enemyTank
                EnemyType.ROCKET_TRUCK -> sprites.enemyRocketTruck
                EnemyType.DIGGER_TRUCK -> sprites.enemyDiggerTruck
                EnemyType.ROLLING_MINE -> sprites.enemyRollingMine
                EnemyType.HOMING_MISSILE -> sprites.enemyMissile
            }
            val targetW = when (e.type) {
                EnemyType.SCOUT_COPTER, EnemyType.SCOUT_COPTER_GOLD -> 56f
                EnemyType.HOMING_MISSILE -> 34f
                EnemyType.ROLLING_MINE -> 30f
                EnemyType.CLAMSHELL_AA -> 46f
                EnemyType.DIGGER_TRUCK -> 60f
                EnemyType.BATTLE_TANK, EnemyType.ROCKET_TRUCK -> 68f
            }
            if (e.type.isGround) {
                drawAnchoredBottom(batch, tex, e.x, e.y, targetW)
            } else {
                drawCentered(batch, tex, e.x, e.y, targetW, 0f)
            }
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawGoose(batch: SpriteBatch, sim: CombatSimulation) {
        if (!sim.goose.active || sim.goose.warningTimer > 0f) return
        for (i in 0 until sim.goose.segments.size) {
            val seg = sim.goose.segments[i]
            if (seg.hp <= 0f) continue
            if (seg.hitFlashTimer > 0f) batch.setColor(1f, 0.55f, 0.45f, 1f) else batch.setColor(1f, 1f, 1f, 1f)
            val tex = when (seg.slot) {
                GooseSlot.FRONT -> sprites.gooseFront
                GooseSlot.MID -> sprites.gooseMid
                GooseSlot.TAIL -> sprites.gooseTail
            }
            drawCentered(batch, tex, seg.x, seg.y, 68f, 0f)
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawBoss(batch: SpriteBatch, sim: CombatSimulation) {
        val boss = sim.boss
        if (!boss.active) return

        if (boss.type == BossType.IRON_CRAWLER_TRAIN) {
            for (i in 0 until boss.parts.size) {
                val part = boss.parts[i]
                if (!part.alive) continue
                if (part.hitFlashTimer > 0f) {
                    batch.setColor(1f, 0.72f, 0.65f, 1f)
                } else {
                    batch.setColor(1f, 1f, 1f, 1f)
                }
                val tex = if (part.isCore) sprites.bossTrainEngine else sprites.bossTrainCar
                val w = if (part.isCore) 96f else 80f
                drawCentered(batch, tex, boss.x + part.offsetX, boss.y + part.offsetY, w, 0f)
            }
        } else {
            var anyFlash = false
            for (i in 0 until boss.parts.size) {
                if (boss.parts[i].hitFlashTimer > 0f) {
                    anyFlash = true
                    break
                }
            }
            if (anyFlash) batch.setColor(1f, 0.72f, 0.65f, 1f) else batch.setColor(1f, 1f, 1f, 1f)
            when (boss.type) {
                BossType.GOLIATH_GUNSHIP -> drawCentered(batch, sprites.bossGunship, boss.x, boss.y, 200f, 0f)
                BossType.VALKYRIE_CARRIER -> drawCentered(batch, sprites.bossCarrier, boss.x, boss.y, 220f, 0f)
                BossType.MHC2_CITADEL -> drawCentered(batch, sprites.bossCitadel, boss.x, boss.y, 200f, 0f)
                BossType.IRON_CRAWLER_TRAIN -> Unit
            }
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawPickups(batch: SpriteBatch, sim: CombatSimulation) {
        batch.setColor(1f, 1f, 1f, 1f)
        for (i in 0 until sim.shieldOrbs.size) {
            val orb = sim.shieldOrbs[i]
            drawCentered(batch, sprites.orbShield, orb.x, orb.y, 34f, 0f)
        }
        for (i in 0 until sim.weaponCores.size) {
            val core = sim.weaponCores[i]
            drawCentered(batch, sprites.pickupWeaponCore, core.x, core.y, 36f, 0f)
        }
    }

    private fun drawWingman(batch: SpriteBatch, sim: CombatSimulation) {
        val wm = sim.wingman
        if (!wm.active) return
        if (!wm.isOperational) {
            batch.setColor(0.6f, 0.6f, 0.65f, 0.5f)
        } else {
            batch.setColor(0.75f, 0.96f, 1f, 0.92f)
        }
        val frame2 = ((wm.animClock * 16f).toInt() % 2) == 1
        if (wm.vehicle == VehicleType.HELICOPTER) {
            val tex = if (frame2) sprites.heli2 else sprites.heli1
            drawCentered(batch, tex, wm.x, wm.y, 72f, 0f)
        } else {
            val tex = if (frame2) sprites.buggy2 else sprites.buggy1
            drawAnchoredBottom(batch, tex, wm.x, wm.y, 58f)
            drawCentered(batch, sprites.buggyTurret, wm.x + 12f, wm.y + 22f, 23f, 0f)
            drawCentered(batch, sprites.buggyTurret, wm.x - 2f, wm.y + 34f, 30f, wm.turretAngleDeg)
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawPlayer(batch: SpriteBatch, sim: CombatSimulation, reducedMotion: Boolean) {
        val p = sim.player
        // Steady translucency under reducedMotion; blink during respawn invulnerability otherwise
        if (p.respawnInvulnTimer > 0f) {
            if (reducedMotion) {
                batch.setColor(1f, 1f, 1f, 0.62f)
            } else if (((p.animClock * 18f).toInt() % 2) == 0) {
                batch.setColor(1f, 1f, 1f, 0.42f)
            } else {
                batch.setColor(1f, 1f, 1f, 1f)
            }
        } else {
            batch.setColor(1f, 1f, 1f, 1f)
        }
        val frame2 = ((p.animClock * 18f).toInt() % 2) == 1
        if (p.vehicle == VehicleType.HELICOPTER) {
            val tex = if (frame2) sprites.heli2 else sprites.heli1
            drawCentered(batch, tex, p.x, p.y, 82f, p.pitchDeg)
        } else {
            val tex = if (frame2) sprites.buggy2 else sprites.buggy1
            drawAnchoredBottom(batch, tex, p.x, p.y, 64f)
            drawCentered(batch, sprites.buggyTurret, p.x + 14f, p.y + 25f, 26f, 0f)
            drawCentered(batch, sprites.buggyTurret, p.x - 2f, p.y + 38f, 34f, p.turretAngleDeg)
        }

        // Active Energy Shield bubble (steady non-rotating visual under reducedMotion)
        if (p.shieldTimer > 0f) {
            if (reducedMotion) {
                val alpha = if (p.shieldTimer > 2.0f) 0.78f else 0.52f
                batch.setColor(GameUiPalette.ACCENT_PRIMARY_PRESSED.r, GameUiPalette.ACCENT_PRIMARY_PRESSED.g, GameUiPalette.ACCENT_PRIMARY_PRESSED.b, alpha)
                drawCentered(batch, sprites.shieldBubble, p.x, p.centerY, 88f, 0f)
            } else {
                val showShield = p.shieldTimer > 2.0f || ((p.animClock * 14f).toInt() % 2) == 0
                if (showShield) {
                    batch.setColor(GameUiPalette.ACCENT_PRIMARY_PRESSED.r, GameUiPalette.ACCENT_PRIMARY_PRESSED.g, GameUiPalette.ACCENT_PRIMARY_PRESSED.b, 0.78f)
                    drawCentered(batch, sprites.shieldBubble, p.x, p.centerY, 88f, (p.animClock * 35f) % 360f)
                }
            }
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawProjectiles(batch: SpriteBatch, sim: CombatSimulation) {
        batch.setColor(1f, 1f, 1f, 1f)
        for (i in 0 until sim.projectiles.size) {
            val p = sim.projectiles[i]
            val tex = when {
                p.isShrapnel -> sprites.shrapnelBolt
                p.fromPlayer -> sprites.bulletPlayer
                else -> sprites.bulletEnemy
            }
            val w = when {
                p.isShrapnel -> 22f
                p.fromPlayer -> 18f
                else -> 13f
            }
            if (p.isWingman) batch.setColor(0.75f, 0.95f, 1f, 0.85f) else batch.setColor(1f, 1f, 1f, 1f)
            val angle = if (p.fromPlayer && !p.isShrapnel) {
                (kotlin.math.atan2(p.vy, p.vx) * 180.0 / Math.PI).toFloat()
            } else 0f
            drawCentered(batch, tex, p.x, p.y, w, angle)
        }
        batch.setColor(1f, 1f, 1f, 1f)
    }

    private fun drawExplosions(batch: SpriteBatch, sim: CombatSimulation) {
        batch.setColor(1f, 1f, 1f, 1f)
        for (i in 0 until sim.explosions.size) {
            val fx = sim.explosions[i]
            val u = (fx.age / fx.duration).coerceIn(0f, 1f)
            val tex = when {
                u < 0.33f -> sprites.fxExplosion1
                u < 0.68f -> sprites.fxExplosion2
                else -> sprites.fxExplosion3
            }
            drawCentered(batch, tex, fx.x, fx.y, 64f * fx.scale, 0f)
        }
    }

    private fun drawScorePopups(batch: SpriteBatch, sim: CombatSimulation) {
        val font = sprites.uiFont
        for (i in 0 until sim.scorePopups.size) {
            val pop = sim.scorePopups[i]
            val alpha = (1f - pop.age / pop.duration).coerceIn(0f, 1f)
            scratchColor.set(if (pop.isBonus) GameUiPalette.ACCENT_WARN else GameUiPalette.TEXT_PRIMARY)
            scratchColor.a = alpha
            GameUiPrimitives.drawCenteredText(
                batch = batch,
                font = font,
                layout = scratchLayout,
                text = pop.text,
                centerX = pop.x,
                centerY = pop.y,
                scale = if (pop.isBonus) 0.56f else 0.48f,
                color = scratchColor,
            )
        }
        font.data.setScale(1f)
    }

    private fun drawVectorOverlays(
        shapes: ShapeRenderer,
        sim: CombatSimulation,
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        reducedMotion: Boolean,
    ) {
        // 1. Helicopter Focus sightline overlay
        if (sim.player.vehicle == VehicleType.HELICOPTER && sim.player.focusing) {
            val nx = sim.player.x + 36f
            val ny = sim.player.y + 2f
            val pulse = if (reducedMotion) 0.72f else (0.62f + 0.18f * sin(sim.player.animClock * 10f))
            scratchColor.set(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, pulse * 0.65f)
            shapes.color = scratchColor
            shapes.rect(nx + 4f, ny - 1f, 68f, 2f)
            scratchColor.set(GameUiPalette.ACCENT_PRIMARY.r, GameUiPalette.ACCENT_PRIMARY.g, GameUiPalette.ACCENT_PRIMARY.b, pulse)
            shapes.color = scratchColor
            // Converging nose lock bracket pips + forward reticle dot
            shapes.circle(nx + 4f, ny + 7f, 2.4f, 8)
            shapes.circle(nx + 4f, ny - 7f, 2.4f, 8)
            shapes.rect(nx + 66f, ny + 5f, 8f, 1.8f)
            shapes.rect(nx + 66f, ny - 6.8f, 8f, 1.8f)
            shapes.rect(nx + 72.2f, ny - 6.8f, 1.8f, 13.6f)
            scratchColor.set(GameUiPalette.TEXT_PRIMARY.r, GameUiPalette.TEXT_PRIMARY.g, GameUiPalette.TEXT_PRIMARY.b, pulse)
            shapes.color = scratchColor
            shapes.circle(nx + 72f, ny, 2.8f, 10)
        }

        // 2. Floating Shield Orb 4 shatter-pip indicators
        for (i in 0 until sim.shieldOrbs.size) {
            val orb = sim.shieldOrbs[i]
            for (pip in 0 until CombatConstants.SHIELD_ORB_HITS_TO_SHATTER) {
                val px = orb.x - 12f + pip * 8f
                val py = orb.y + 24f
                shapes.color = if (pip < orb.hitsRemaining) GameUiPalette.ACCENT_PRIMARY else GameUiPalette.BORDER_SUBTLE
                shapes.circle(px, py, 2.8f, 8)
            }
        }

        // 3. Pooled spark particles
        for (i in 0 until sparkCount) {
            if (sparkLife[i] > 0f) {
                val a = (sparkLife[i] / 0.28f).coerceIn(0f, 1f)
                scratchColor.set(GameUiPalette.ACCENT_WARN.r, GameUiPalette.ACCENT_WARN.g, GameUiPalette.ACCENT_WARN.b, a)
                shapes.color = scratchColor
                shapes.circle(sparkX[i], sparkY[i], 2.5f, 6)
            }
        }

        // 4. Shrapnel Nuke brief screen flash
        if (sim.shrapnelFlashTimer > 0f) {
            val overscan = ParallaxRenderer.SHAKE_OVERSCAN
            val maxAlpha = if (reducedMotion) 0.15f else 0.45f
            val a = (sim.shrapnelFlashTimer / 0.28f).coerceIn(0f, 1f) * maxAlpha
            scratchColor.set(GameUiPalette.ACCENT_PRIMARY_PRESSED.r, GameUiPalette.ACCENT_PRIMARY_PRESSED.g, GameUiPalette.ACCENT_PRIMARY_PRESSED.b, a)
            shapes.color = scratchColor
            shapes.rect(leftX - overscan, bottomY - overscan, worldW + overscan * 2f, worldH + overscan * 2f)
        }
    }

    private fun drawCentered(batch: SpriteBatch, tex: Texture, cx: Float, cy: Float, targetW: Float, rotationDeg: Float) {
        val aspect = tex.height.toFloat() / tex.width.toFloat().coerceAtLeast(1f)
        val w = targetW
        val h = targetW * aspect
        batch.draw(
            tex,
            cx - w * 0.5f,
            cy - h * 0.5f,
            w * 0.5f,
            h * 0.5f,
            w,
            h,
            1f,
            1f,
            rotationDeg,
            0,
            0,
            tex.width,
            tex.height,
            false,
            false,
        )
    }

    private fun drawAnchoredBottom(batch: SpriteBatch, tex: Texture, cx: Float, bottomY: Float, targetW: Float) {
        val aspect = tex.height.toFloat() / tex.width.toFloat().coerceAtLeast(1f)
        val w = targetW
        val h = targetW * aspect
        batch.draw(tex, cx - w * 0.5f, bottomY, w, h)
    }
}
