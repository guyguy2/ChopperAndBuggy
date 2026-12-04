package com.happypuppy.chopperandbuggy.sim

/**
 * Fixed-timestep (60 Hz) accumulator wrapper around CombatSimulation with dirty-only HudSnapshot
 * and reusable event drain buffer. Zero Android or libGDX imports.
 */
class CombatEngine(seed: Long = 1988L) {
    val sim = CombatSimulation(seed)
    private var accumulator = 0f
    private var lastSnapshot = sim.buildHudSnapshot()
    var hudSnapshot: HudSnapshot = lastSnapshot
        private set

    fun startMission(
        vehicle: VehicleType,
        mode: PlayMode,
        existingHighScore: Int = 0,
        seed: Long = 1988L,
        startStage: Int = 1,
    ) {
        accumulator = 0f
        sim.startMission(vehicle, mode, existingHighScore, seed, startStage)
        refreshSnapshot()
    }

    fun update(rawDt: Float, input: InputFrame) {
        if (sim.phase != GamePhase.PLAYING) return
        val dt = rawDt.coerceIn(0f, CombatConstants.MAX_RAW_DT)
        accumulator += dt
        var substeps = 0
        var firstSubstep = true
        while (accumulator >= CombatConstants.FIXED_STEP && substeps < CombatConstants.MAX_SUBSTEPS) {
            val frameInput = if (firstSubstep) input else input.copy(secondaryJustPressed = false)
            sim.stepFixed(frameInput, CombatConstants.FIXED_STEP)
            accumulator -= CombatConstants.FIXED_STEP
            substeps++
            firstSubstep = false
            if (sim.phase != GamePhase.PLAYING) {
                accumulator = 0f
                break
            }
        }
        refreshSnapshot()
    }

    fun pause(): Boolean {
        if (sim.phase != GamePhase.PLAYING) return false
        sim.phase = GamePhase.PAUSED
        accumulator = 0f
        refreshSnapshot()
        return true
    }

    fun resume(): Boolean {
        if (sim.phase != GamePhase.PAUSED) return false
        sim.phase = GamePhase.PLAYING
        accumulator = 0f
        refreshSnapshot()
        return true
    }

    fun nextStage() {
        if (sim.phase != GamePhase.STAGE_CLEAR) return
        accumulator = 0f
        sim.advanceToNextStage()
        refreshSnapshot()
    }

    fun returnToReady() {
        accumulator = 0f
        sim.phase = GamePhase.READY
        refreshSnapshot()
    }

    fun finishIntro() {
        if (sim.phase == GamePhase.INTRO) {
            sim.phase = GamePhase.READY
            refreshSnapshot()
        }
    }

    fun drainEvents(out: MutableList<CombatEvent>) {
        if (sim.events.isEmpty()) return
        out.addAll(sim.events)
        sim.events.clear()
    }

    fun refreshSnapshot(): Boolean {
        val next = sim.buildHudSnapshot()
        if (next == lastSnapshot) return false
        lastSnapshot = next
        hudSnapshot = next
        return true
    }
}
