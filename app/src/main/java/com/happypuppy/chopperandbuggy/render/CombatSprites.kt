package com.happypuppy.chopperandbuggy.render

import com.badlogic.gdx.Gdx
import com.badlogic.gdx.graphics.Texture
import com.badlogic.gdx.graphics.Texture.TextureFilter
import com.badlogic.gdx.graphics.g2d.BitmapFont

/**
 * Centralized Texture & BitmapFont loader and disposer for Chopper & Buggy.
 * Disposes every GPU texture and font on ApplicationAdapter.dispose().
 */
class CombatSprites {
    private val textures = mutableListOf<Texture>()

    val bgDesert: Texture = load("sprites/bg_desert.png")
    val bgCity: Texture = load("sprites/bg_city.png")
    val bgSnow: Texture = load("sprites/bg_snow.png")
    val bgFortress: Texture = load("sprites/bg_fortress.png")

    val roadDesert: Texture = load("sprites/road_desert.png")
    val roadCity: Texture = load("sprites/road_city.png")
    val roadSnow: Texture = load("sprites/road_snow.png")
    val roadFortress: Texture = load("sprites/road_fortress.png")

    val heli1: Texture = load("sprites/heli_body_1.png")
    val heli2: Texture = load("sprites/heli_body_2.png")
    val buggy1: Texture = load("sprites/buggy_body_1.png")
    val buggy2: Texture = load("sprites/buggy_body_2.png")
    val buggyTurret: Texture = load("sprites/buggy_turret.png")
    val shieldBubble: Texture = load("sprites/shield_bubble.png")

    val enemyCopterGreen1: Texture = load("sprites/enemy_copter_green_1.png")
    val enemyCopterGreen2: Texture = load("sprites/enemy_copter_green_2.png")
    val enemyCopterGold1: Texture = load("sprites/enemy_copter_gold_1.png")
    val enemyCopterGold2: Texture = load("sprites/enemy_copter_gold_2.png")
    val enemyClamshellClosed: Texture = load("sprites/enemy_clamshell_closed.png")
    val enemyClamshellOpen: Texture = load("sprites/enemy_clamshell_open.png")
    val enemyTank: Texture = load("sprites/enemy_tank.png")
    val enemyRocketTruck: Texture = load("sprites/enemy_rocket_truck.png")
    val enemyDiggerTruck: Texture = load("sprites/enemy_digger_truck.png")
    val enemyRollingMine: Texture = load("sprites/enemy_rolling_mine.png")
    val enemyMissile: Texture = load("sprites/enemy_missile.png")

    val gooseFront: Texture = load("sprites/goose_front.png")
    val gooseMid: Texture = load("sprites/goose_mid.png")
    val gooseTail: Texture = load("sprites/goose_tail.png")

    val bossGunship: Texture = load("sprites/boss_gunship.png")
    val bossTrainCar: Texture = load("sprites/boss_train_car.png")
    val bossTrainEngine: Texture = load("sprites/boss_train_engine.png")
    val bossCarrier: Texture = load("sprites/boss_carrier.png")
    val bossCitadel: Texture = load("sprites/boss_citadel.png")

    val podOrangeIntact: Texture = load("sprites/pod_orange_intact.png")
    val podOrangeCracked: Texture = load("sprites/pod_orange_cracked.png")
    val orbShield: Texture = load("sprites/orb_shield.png")
    val pickupWeaponCore: Texture = load("sprites/pickup_weapon_core.png")

    val bulletPlayer: Texture = load("sprites/bullet_player.png")
    val bulletEnemy: Texture = load("sprites/bullet_enemy.png")
    val shrapnelBolt: Texture = load("sprites/shrapnel_bolt.png")

    val fxExplosion1: Texture = load("sprites/fx_explosion_1.png")
    val fxExplosion2: Texture = load("sprites/fx_explosion_2.png")
    val fxExplosion3: Texture = load("sprites/fx_explosion_3.png")

    val happyPuppyLogo: Texture = load("images/happy_puppy_logo.png")
    val uiFont: BitmapFont = BitmapFont(Gdx.files.internal("fonts/arcade_ui.fnt")).apply {
        region.texture.setFilter(TextureFilter.Linear, TextureFilter.Linear)
        setUseIntegerPositions(false)
    }

    private fun load(path: String): Texture = Texture(Gdx.files.internal(path)).apply {
        setFilter(TextureFilter.Linear, TextureFilter.Linear)
        textures.add(this)
    }

    fun dispose() {
        for (tex in textures) {
            tex.dispose()
        }
        textures.clear()
        uiFont.dispose()
    }
}
