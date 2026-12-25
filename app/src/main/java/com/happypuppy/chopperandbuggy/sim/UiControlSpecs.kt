package com.happypuppy.chopperandbuggy.sim

/**
 * Pure-Kotlin UI icon catalog, safe-area inset conversion, and touch-target layout specs
 * (zero libGDX/Android imports) so JVM unit tests verify physical >= 48dp (64u) touch targets,
 * non-overlapping action circles, modal font fit, and complete interactive target coverage.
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
    MOVE_STICK,
    VEHICLE_HELI,
    VEHICLE_BUGGY,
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

data class SafeAreaInsets(
    var leftPx: Float = 0f,
    var topPx: Float = 0f,
    var rightPx: Float = 0f,
    var bottomPx: Float = 0f,
) {
    fun set(leftPx: Float, topPx: Float, rightPx: Float, bottomPx: Float) {
        this.leftPx = leftPx
        this.topPx = topPx
        this.rightPx = rightPx
        this.bottomPx = bottomPx
    }
}

data class SafeAreaBounds(
    var leftX: Float = 0f,
    var bottomY: Float = 0f,
    var rightX: Float = 0f,
    var topY: Float = 0f,
) {
    fun set(leftX: Float, bottomY: Float, rightX: Float, topY: Float): SafeAreaBounds {
        this.leftX = leftX
        this.bottomY = bottomY
        this.rightX = rightX
        this.topY = topY
        return this
    }
}

data class ControlTargetSpec(
    val id: String,
    val icon: UiIconKind,
    val width: Float,
    val height: Float,
    val hitWidth: Float = maxOf(width, UiControlSpecs.MIN_TOUCH_TARGET),
    val hitHeight: Float = maxOf(height, UiControlSpecs.MIN_TOUCH_TARGET),
)

object UiControlSpecs {
    // On Pixel_10 landscape (~411dp tall), 540u -> 411dp (1u ~= 0.761dp), so 48dp requires >= 64u.
    const val MIN_TOUCH_TARGET = 64f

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
    const val HUD_ALERT_BAR_W = 172f
    const val HUD_ALERT_ICON_X_OFFSET = HUD_ALERT_BAR_X_OFFSET - 14f
    const val HUD_ALERT_LABEL_SCALE = 0.42f
    const val HUD_WARNING_ICON_HALF_W = 7.6f
    const val TOUCH_FIRE_RADIUS = 46f
    const val TOUCH_SECONDARY_RADIUS = 38f
    const val TOUCH_STICK_RADIUS = 62f
    const val TOUCH_FIRE_RIGHT_OFFSET = 92f
    const val TOUCH_FIRE_BOTTOM_OFFSET = 112f
    const val TOUCH_SEC_RIGHT_OFFSET = 208f
    const val TOUCH_SEC_BOTTOM_OFFSET = 90f
    const val TOUCH_ACTION_HIT_PAD = 12f

    fun hudBarBottomY(topY: Float): Float = topY - CombatConstants.HUD_HEIGHT

    fun pauseButtonX(rightX: Float): Float = rightX - HUD_PAUSE_W - HUD_PAUSE_RIGHT_MARGIN

    fun pauseButtonY(topY: Float): Float = hudBarBottomY(topY) + HUD_PAUSE_BOTTOM_PADDING

    fun computeSafeAreaBounds(
        leftX: Float,
        bottomY: Float,
        worldW: Float,
        worldH: Float,
        screenW: Float,
        screenH: Float,
        insets: SafeAreaInsets,
        out: SafeAreaBounds = SafeAreaBounds(),
    ): SafeAreaBounds {
        val scaleX = if (screenW > 0f) worldW / screenW else 0f
        val scaleY = if (screenH > 0f) worldH / screenH else 0f
        val rightX = leftX + worldW
        val topY = bottomY + worldH
        return out.set(
            leftX = leftX + insets.leftPx.coerceAtLeast(0f) * scaleX,
            bottomY = bottomY + insets.bottomPx.coerceAtLeast(0f) * scaleY,
            rightX = rightX - insets.rightPx.coerceAtLeast(0f) * scaleX,
            topY = topY - insets.topPx.coerceAtLeast(0f) * scaleY,
        )
    }

    // Modal dimensions (visual rects paired with invisible hit-rect padding >= 64u x 64u)
    const val TITLE_CARD_W = 760f
    const val TITLE_VEHICLE_CARD_W = 340f
    const val TITLE_VEHICLE_CARD_H = 166f
    const val TITLE_UNIT_NAME_SCALE = 0.52f
    const val TITLE_UNIT_DESC_SCALE = 0.44f
    const val TITLE_UNIT_BEST_SCALE = 0.44f
    const val TITLE_MODE_TOGGLE_W = 268f
    const val TITLE_MODE_TOGGLE_H = 48f
    const val TITLE_MODE_TEXT_SCALE = 0.50f
    const val TITLE_ACTION_H = 52f
    const val TITLE_LAUNCH_W = 216f
    const val TITLE_SIDE_ICON_W = 72f

    const val PAUSE_ICON_W = 78f
    const val PAUSE_ICON_H = 56f

    const val STAGE_CLEAR_NEXT_W = 200f
    const val STAGE_CLEAR_NEXT_H = 54f

    const val GAME_OVER_BTN_W = 144f
    const val GAME_OVER_BTN_H = 56f

    const val SETTINGS_CARD_W = 820f
    const val SETTINGS_CARD_H = 388f
    const val SETTINGS_ROW_W = 376f
    const val SETTINGS_ROW_H = 56f
    const val SETTINGS_ROW_PITCH = 68f
    const val SETTINGS_COL_GAP = 16f
    const val SETTINGS_ROW_LABEL_X_OFFSET = 48f
    const val SETTINGS_ROW_RIGHT_PAD = 14f
    const val SETTINGS_TOGGLE_W = 48f
    const val SETTINGS_ROW_LABEL_SCALE = 0.52f
    const val SETTINGS_ROW_VALUE_SCALE = 0.50f
    const val SETTINGS_FOOTER_H = 50f
    const val SETTINGS_RESET_W = 112f
    const val SETTINGS_ABOUT_W = 112f
    const val SETTINGS_DONE_W = 160f

    const val CONFIRM_CARD_W = 410f
    const val CONFIRM_TITLE_SCALE = 0.66f
    const val CONFIRM_BODY_SCALE = 0.44f
    const val CONFIRM_BTN_W = 148f
    const val CONFIRM_BTN_H = 52f
    const val CONFIRM_BTN_LABEL_SCALE = 0.50f
    const val CONFIRM_BTN_ICON_GAP = 10f

    const val ABOUT_CARD_W = 490f
    const val ABOUT_TRUST_PILL_W = 360f
    const val ABOUT_VERSION_SCALE = 0.46f
    const val ABOUT_TRUST_SCALE = 0.46f
    const val ABOUT_FOOTER_SCALE = 0.45f
    const val ABOUT_BTN_W = 156f
    const val ABOUT_BTN_H = 50f
    const val ABOUT_BTN_LABEL_SCALE = 0.50f
    const val ABOUT_BTN_ICON_GAP = 10f

    const val HOW_TO_CARD_W = 780f
    const val HOW_TO_CARD_PAD_X = 28f
    const val HOW_TO_TEXT_SCALE = 0.44f
    const val HOW_TO_CLOSE_W = 136f
    const val HOW_TO_CLOSE_H = 50f

    val HOW_TO_BRIEFING_LINES: List<String> = listOf(
        "WASP-9 HELI: 8-way flight + down cannon. Toggle FOCUS for tight stream.",
        "DUSTER-4 BUGGY: Variable JUMP over mines. Fires straight forward + 45-deg roof turret.",
        "ORANGE PODS -> SHIELD ORB: Touch orb for 8s Shield, OR shoot 4x for 2x Shrapnel Nuke!",
        "CLAMSHELL AA: Deflects shots when closed. Wait for open cupola.",
        "THE GOOSE: Assembles from 3 parts every 30 kills. Drops WEAPON CORE (LVL 1-3).",
        "GOLD SQUADRONS: Destroy all 4 gold copters for +1,000 bonus.",
    )

    fun allInteractiveTargets(): List<ControlTargetSpec> = listOf(
        ControlTargetSpec("hud_pause", UiIconKind.PAUSE, HUD_PAUSE_W, HUD_PAUSE_H),
        ControlTargetSpec("touch_stick", UiIconKind.MOVE_STICK, TOUCH_STICK_RADIUS * 2f, TOUCH_STICK_RADIUS * 2f),
        ControlTargetSpec(
            "touch_fire",
            UiIconKind.FIRE,
            TOUCH_FIRE_RADIUS * 2f,
            TOUCH_FIRE_RADIUS * 2f,
            (TOUCH_FIRE_RADIUS + TOUCH_ACTION_HIT_PAD) * 2f,
            (TOUCH_FIRE_RADIUS + TOUCH_ACTION_HIT_PAD) * 2f,
        ),
        ControlTargetSpec(
            "touch_auto_fire",
            UiIconKind.AUTO_FIRE,
            TOUCH_FIRE_RADIUS * 2f,
            TOUCH_FIRE_RADIUS * 2f,
            (TOUCH_FIRE_RADIUS + TOUCH_ACTION_HIT_PAD) * 2f,
            (TOUCH_FIRE_RADIUS + TOUCH_ACTION_HIT_PAD) * 2f,
        ),
        ControlTargetSpec(
            "touch_jump",
            UiIconKind.JUMP,
            TOUCH_SECONDARY_RADIUS * 2f,
            TOUCH_SECONDARY_RADIUS * 2f,
            (TOUCH_SECONDARY_RADIUS + TOUCH_ACTION_HIT_PAD) * 2f,
            (TOUCH_SECONDARY_RADIUS + TOUCH_ACTION_HIT_PAD) * 2f,
        ),
        ControlTargetSpec(
            "touch_focus",
            UiIconKind.FOCUS,
            TOUCH_SECONDARY_RADIUS * 2f,
            TOUCH_SECONDARY_RADIUS * 2f,
            (TOUCH_SECONDARY_RADIUS + TOUCH_ACTION_HIT_PAD) * 2f,
            (TOUCH_SECONDARY_RADIUS + TOUCH_ACTION_HIT_PAD) * 2f,
        ),
        ControlTargetSpec("title_heli_card", UiIconKind.VEHICLE_HELI, TITLE_VEHICLE_CARD_W, TITLE_VEHICLE_CARD_H),
        ControlTargetSpec("title_buggy_card", UiIconKind.VEHICLE_BUGGY, TITLE_VEHICLE_CARD_W, TITLE_VEHICLE_CARD_H),
        ControlTargetSpec("title_mode_toggle", UiIconKind.SOLO, TITLE_MODE_TOGGLE_W, TITLE_MODE_TOGGLE_H),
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
        ControlTargetSpec("settings_sfx", UiIconKind.SFX, SETTINGS_ROW_W, SETTINGS_ROW_H),
        ControlTargetSpec("settings_music", UiIconKind.MUSIC, SETTINGS_ROW_W, SETTINGS_ROW_H),
        ControlTargetSpec("settings_haptics", UiIconKind.HAPTICS, SETTINGS_ROW_W, SETTINGS_ROW_H),
        ControlTargetSpec("settings_auto_fire", UiIconKind.AUTO_FIRE, SETTINGS_ROW_W, SETTINGS_ROW_H),
        ControlTargetSpec("settings_default_mode", UiIconKind.WINGMAN, SETTINGS_ROW_W, SETTINGS_ROW_H),
        ControlTargetSpec("settings_reduced_motion", UiIconKind.MOTION, SETTINGS_ROW_W, SETTINGS_ROW_H),
        ControlTargetSpec("settings_reset", UiIconKind.TRASH, SETTINGS_RESET_W, SETTINGS_FOOTER_H),
        ControlTargetSpec("settings_about", UiIconKind.INFO, SETTINGS_ABOUT_W, SETTINGS_FOOTER_H),
        ControlTargetSpec("settings_done", UiIconKind.CHECK, SETTINGS_DONE_W, SETTINGS_FOOTER_H),
        ControlTargetSpec("confirm_reset", UiIconKind.TRASH, CONFIRM_BTN_W, CONFIRM_BTN_H),
        ControlTargetSpec("confirm_cancel", UiIconKind.CLOSE, CONFIRM_BTN_W, CONFIRM_BTN_H),
        ControlTargetSpec("about_rate", UiIconKind.STAR, ABOUT_BTN_W, ABOUT_BTN_H),
        ControlTargetSpec("about_back", UiIconKind.BACK, ABOUT_BTN_W, ABOUT_BTN_H),
    )
}
