package com.happypuppy.chopperandbuggy.sim

/**
 * Pure-Kotlin UI icon catalog and touch-target layout specs (zero libGDX/Android imports)
 * so JVM unit tests verify >= 48-unit touch targets and complete icon coverage.
 */
enum class UiIconKind {
    PAUSE,
    PLAY,
    NEXT_STAGE,
    RETRY,
    HOME,
    SETTINGS,
    HELP,
    INFO,
    TRASH,
    CHECK,
    CLOSE,
    BACK,
    STAR,
    FIRE,
    AUTO_FIRE,
    JUMP,
    FOCUS,
    SFX,
    MUSIC,
    HAPTICS,
    MOTION,
    SOLO,
    WINGMAN,
    SWAP,
    SHIELD,
    WEAPON,
    WARNING,
}

data class ControlTargetSpec(
    val id: String,
    val icon: UiIconKind,
    val width: Float,
    val height: Float,
)

object UiControlSpecs {
    const val MIN_TOUCH_TARGET = 48f

    // Gameplay HUD & touch controls
    const val HUD_PAUSE_W = 56f
    const val HUD_PAUSE_H = 48f
    const val HUD_PAUSE_RIGHT_MARGIN = 12f
    const val HUD_PAUSE_BOTTOM_PADDING = 2f
    const val HUD_WEAPON_CHIP_X_OFFSET = 340f
    const val HUD_SHIELD_ICON_X_OFFSET = HUD_WEAPON_CHIP_X_OFFSET + 78f
    const val HUD_SHIELD_BAR_X_OFFSET = HUD_SHIELD_ICON_X_OFFSET + 12f
    const val HUD_SHIELD_BAR_W = 78f
    const val HUD_ALERT_BAR_X_OFFSET = 550f
    const val HUD_ALERT_BAR_W = 140f
    const val HUD_ALERT_ICON_X_OFFSET = HUD_ALERT_BAR_X_OFFSET - 14f
    const val HUD_WARNING_ICON_HALF_W = 7.6f
    const val TOUCH_FIRE_RADIUS = 46f
    const val TOUCH_SECONDARY_RADIUS = 38f
    const val TOUCH_STICK_RADIUS = 62f

    fun hudBarBottomY(topY: Float): Float = topY - CombatConstants.HUD_HEIGHT

    fun pauseButtonX(rightX: Float): Float = rightX - HUD_PAUSE_W - HUD_PAUSE_RIGHT_MARGIN

    fun pauseButtonY(topY: Float): Float = hudBarBottomY(topY) + HUD_PAUSE_BOTTOM_PADDING

    // Modal icon button dimensions (all >= 48 x 48)
    const val TITLE_ACTION_H = 52f
    const val TITLE_LAUNCH_W = 216f
    const val TITLE_SIDE_ICON_W = 72f

    const val PAUSE_ICON_W = 78f
    const val PAUSE_ICON_H = 56f

    const val STAGE_CLEAR_NEXT_W = 200f
    const val STAGE_CLEAR_NEXT_H = 54f

    const val GAME_OVER_BTN_W = 144f
    const val GAME_OVER_BTN_H = 56f

    const val SETTINGS_ROW_H = 48f
    const val SETTINGS_FOOTER_H = 48f
    const val SETTINGS_RESET_W = 112f
    const val SETTINGS_ABOUT_W = 112f
    const val SETTINGS_DONE_W = 160f

    const val CONFIRM_BTN_W = 148f
    const val CONFIRM_BTN_H = 52f

    const val ABOUT_BTN_W = 156f
    const val ABOUT_BTN_H = 50f

    const val HOW_TO_CLOSE_W = 136f
    const val HOW_TO_CLOSE_H = 50f

    fun allInteractiveTargets(): List<ControlTargetSpec> = listOf(
        ControlTargetSpec("hud_pause", UiIconKind.PAUSE, HUD_PAUSE_W, HUD_PAUSE_H),
        ControlTargetSpec("touch_fire", UiIconKind.FIRE, TOUCH_FIRE_RADIUS * 2f, TOUCH_FIRE_RADIUS * 2f),
        ControlTargetSpec("touch_auto_fire", UiIconKind.AUTO_FIRE, TOUCH_FIRE_RADIUS * 2f, TOUCH_FIRE_RADIUS * 2f),
        ControlTargetSpec("touch_jump", UiIconKind.JUMP, TOUCH_SECONDARY_RADIUS * 2f, TOUCH_SECONDARY_RADIUS * 2f),
        ControlTargetSpec("touch_focus", UiIconKind.FOCUS, TOUCH_SECONDARY_RADIUS * 2f, TOUCH_SECONDARY_RADIUS * 2f),
        ControlTargetSpec("title_launch", UiIconKind.PLAY, TITLE_LAUNCH_W, TITLE_ACTION_H),
        ControlTargetSpec("title_help", UiIconKind.HELP, TITLE_SIDE_ICON_W, TITLE_ACTION_H),
        ControlTargetSpec("title_settings", UiIconKind.SETTINGS, TITLE_SIDE_ICON_W, TITLE_ACTION_H),
        ControlTargetSpec("pause_resume", UiIconKind.PLAY, PAUSE_ICON_W, PAUSE_ICON_H),
        ControlTargetSpec("pause_retry", UiIconKind.RETRY, PAUSE_ICON_W, PAUSE_ICON_H),
        ControlTargetSpec("pause_settings", UiIconKind.SETTINGS, PAUSE_ICON_W, PAUSE_ICON_H),
        ControlTargetSpec("pause_home", UiIconKind.HOME, PAUSE_ICON_W, PAUSE_ICON_H),
        ControlTargetSpec("stage_clear_next", UiIconKind.NEXT_STAGE, STAGE_CLEAR_NEXT_W, STAGE_CLEAR_NEXT_H),
        ControlTargetSpec("game_over_retry", UiIconKind.RETRY, GAME_OVER_BTN_W, GAME_OVER_BTN_H),
        ControlTargetSpec("game_over_home", UiIconKind.HOME, GAME_OVER_BTN_W, GAME_OVER_BTN_H),
        ControlTargetSpec("how_to_close", UiIconKind.CHECK, HOW_TO_CLOSE_W, HOW_TO_CLOSE_H),
        ControlTargetSpec("settings_reset", UiIconKind.TRASH, SETTINGS_RESET_W, SETTINGS_FOOTER_H),
        ControlTargetSpec("settings_about", UiIconKind.INFO, SETTINGS_ABOUT_W, SETTINGS_FOOTER_H),
        ControlTargetSpec("settings_done", UiIconKind.CHECK, SETTINGS_DONE_W, SETTINGS_FOOTER_H),
        ControlTargetSpec("confirm_reset", UiIconKind.TRASH, CONFIRM_BTN_W, CONFIRM_BTN_H),
        ControlTargetSpec("confirm_cancel", UiIconKind.CLOSE, CONFIRM_BTN_W, CONFIRM_BTN_H),
        ControlTargetSpec("about_rate", UiIconKind.STAR, ABOUT_BTN_W, ABOUT_BTN_H),
        ControlTargetSpec("about_back", UiIconKind.BACK, ABOUT_BTN_W, ABOUT_BTN_H),
    )
}
