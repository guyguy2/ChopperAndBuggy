#!/usr/bin/env python3
"""
Deterministic 22050 Hz 16-bit mono PCM WAV synthesizer for Chopper & Buggy.
Synthesizes:
- 22 SFX in app/src/main/assets/sfx/ peak-normalized to -0.7 dB.
- 4 BGM / stinger tracks in app/src/main/assets/music/ peak-normalized to -6.0 dB.
"""

from __future__ import annotations

import os
import wave
import numpy as np
from scipy import signal

SR = 22050
SFX_PEAK = 10.0 ** (-0.7 / 20.0)   # ~0.9226 (-0.7 dB)
BGM_PEAK = 10.0 ** (-6.0 / 20.0)   # ~0.5012 (-6.0 dB)

REPO_ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
SFX_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "sfx")
MUSIC_DIR = os.path.join(REPO_ROOT, "app", "src", "main", "assets", "music")


def t_axis(dur_sec: float) -> np.ndarray:
    return np.arange(int(round(dur_sec * SR)), dtype=np.float64) / SR


def bandpass(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    lo = max(20.0, min(lo_hz, nyq - 150.0)) / nyq
    hi = max(lo + 0.005, min(hi_hz, nyq - 50.0) / nyq)
    sos = signal.butter(order, [lo, hi], btype="bandpass", output="sos")
    return signal.sosfilt(sos, x)


def lowpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="lowpass", output="sos")
    return signal.sosfilt(sos, x)


def highpass(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = 0.5 * SR
    c = max(20.0, min(cutoff_hz, nyq - 50.0)) / nyq
    sos = signal.butter(order, c, btype="highpass", output="sos")
    return signal.sosfilt(sos, x)


def sine_sweep(f_start: float, f_end: float, dur_sec: float, exp_curve: bool = True) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = 2.0 * np.pi * np.cumsum(freq) / SR
    return np.sin(phase)


def pulse_wave(freq: float, dur_sec: float, duty: float = 0.25) -> np.ndarray:
    t = t_axis(dur_sec)
    return np.where(((t * freq) % 1.0) < duty, 1.0, -1.0)


def saw_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * ((t * freq) % 1.0) - 1.0


def triangle_wave(freq: float, dur_sec: float) -> np.ndarray:
    t = t_axis(dur_sec)
    return 2.0 * np.abs(2.0 * ((t * freq) % 1.0) - 1.0) - 1.0


def pulse_sweep(
    f_start: float,
    f_end: float,
    dur_sec: float,
    duty: float = 0.25,
    steps: int = 0,
    exp_curve: bool = True,
) -> np.ndarray:
    t = t_axis(dur_sec)
    u = t / max(dur_sec, 1e-6)
    if steps > 1:
        u = np.clip(np.floor(u * steps) / float(steps - 1), 0.0, 1.0)
    freq = f_start * ((f_end / f_start) ** u) if exp_curve else (f_start + (f_end - f_start) * u)
    phase = np.cumsum(freq / SR) % 1.0
    return np.where(phase < duty, 1.0, -1.0)


def chip_noise(dur_sec: float, step_div: int = 6, seed: int = 1988) -> np.ndarray:
    n = int(round(dur_sec * SR))
    if n <= 0:
        return np.zeros(0, dtype=np.float64)
    rng = np.random.default_rng(seed)
    div = max(1, int(step_div))
    m = (n + div - 1) // div
    raw = np.where(rng.random(m) >= 0.5, 1.0, -1.0)
    return np.repeat(raw, div)[:n]


def adsr_env(n: int, attack_s: float = 0.003, decay_s: float = 0.04, sustain: float = 0.5, release_s: float = 0.025) -> np.ndarray:
    env = np.ones(n, dtype=np.float64) * sustain
    a_n = min(n, max(1, int(round(attack_s * SR))))
    d_n = min(max(0, n - a_n), int(round(decay_s * SR)))
    r_n = min(n, max(1, int(round(release_s * SR))))
    env[:a_n] = np.linspace(0.0, 1.0, a_n)
    if d_n > 0:
        env[a_n : a_n + d_n] = np.linspace(1.0, sustain, d_n)
    env[-r_n:] *= np.linspace(1.0, 0.0, r_n)
    return env


def place(buf: np.ndarray, src: np.ndarray, start_sec: float, gain: float = 1.0) -> None:
    idx = int(round(start_sec * SR))
    if idx >= len(buf) or len(src) == 0:
        return
    end = min(len(buf), idx + len(src))
    if end > idx:
        buf[idx:end] += src[: end - idx] * gain


def save_wav(path: str, samples: np.ndarray, target_peak: float) -> None:
    os.makedirs(os.path.dirname(path), exist_ok=True)
    x = np.asarray(samples, dtype=np.float64)
    x = x - np.mean(x) if len(x) > 0 else x
    peak = float(np.max(np.abs(x))) if len(x) > 0 else 0.0
    if peak > 1e-9:
        x = x * (target_peak / peak)
    pcm = np.clip(np.round(x * 32767.0), -32768, 32767).astype(np.int16)
    with wave.open(path, "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        wf.writeframes(pcm.tobytes())


def midi_to_hz(note: float) -> float:
    return 440.0 * (2.0 ** ((note - 69.0) / 12.0))


def synth_sfx() -> dict[str, np.ndarray]:
    out: dict[str, np.ndarray] = {}

    # 1. heli_gun: punchy rapid autocannon burst
    dur = 0.075
    n = int(round(dur * SR))
    gun = 0.65 * pulse_sweep(880, 190, dur, 0.25) + 0.55 * bandpass(chip_noise(dur, 4, 101), 900, 4200)
    out["heli_gun"] = gun * np.exp(-t_axis(dur) * 42.0)

    # 2. buggy_gun: crisp heavy turret cannon snap
    dur = 0.09
    gun_j = 0.7 * pulse_sweep(620, 140, dur, 0.35) + 0.6 * bandpass(chip_noise(dur, 5, 102), 500, 3200)
    out["buggy_gun"] = gun_j * np.exp(-t_axis(dur) * 34.0)

    # 3. buggy_jump: hydraulic spring + upward boost whoosh
    dur = 0.20
    t = t_axis(dur)
    jmp = 0.75 * pulse_sweep(210, 690, dur, 0.25) + 0.35 * sine_sweep(180, 520, dur)
    out["buggy_jump"] = jmp * adsr_env(len(t), 0.004, 0.05, 0.6, 0.05)

    # 4. buggy_land: heavy suspension thud
    dur = 0.13
    t = t_axis(dur)
    land = 0.8 * sine_sweep(155, 48, dur) + 0.45 * lowpass(chip_noise(dur, 10, 104), 600)
    out["buggy_land"] = land * np.exp(-t * 28.0)

    # 5. rotor_loop: seamless integer-cycle helicopter chop loop (12 Hz blade thump)
    dur = 0.50  # 6 exact blade cycles at 12 Hz
    t = t_axis(dur)
    blade_env = 0.35 + 0.65 * (0.5 + 0.5 * np.sin(2.0 * np.pi * 12.0 * t)) ** 2
    sub = 0.6 * np.sin(2.0 * np.pi * 48.0 * t) + 0.25 * np.sin(2.0 * np.pi * 96.0 * t)
    chop_noise = lowpass(chip_noise(dur, 6, 105), 420)
    loop = (sub + 0.55 * chop_noise) * blade_env
    # Smooth wrap blend on first/last 6ms
    fade = min(128, len(loop) // 8)
    loop[:fade] = loop[:fade] * np.linspace(0.7, 1.0, fade) + loop[-fade:] * np.linspace(0.3, 0.0, fade)
    out["rotor_loop"] = loop

    # 6. ricochet_metal: high-pitched metallic ping when hitting closed Clamshell AA
    dur = 0.16
    t = t_axis(dur)
    ping = 0.7 * sine_sweep(2200, 1450, dur) + 0.5 * pulse_sweep(3100, 2600, dur, 0.15)
    out["ricochet_metal"] = ping * np.exp(-t * 24.0)

    # 7. goose_klaxon: urgent 2-tone military alert
    dur = 0.72
    buf = np.zeros(int(round(dur * SR)))
    for start in (0.0, 0.36):
        seg = 0.65 * saw_wave(520, 0.26) + 0.45 * pulse_wave(780, 0.26, 0.4)
        seg *= adsr_env(len(seg), 0.01, 0.04, 0.85, 0.04)
        place(buf, lowpass(seg, 2400), start)
    out["goose_klaxon"] = buf

    # 8. goose_assemble: heavy hydraulic lock clank
    dur = 0.32
    t = t_axis(dur)
    buf = np.zeros(len(t))
    c1 = (0.7 * sine_sweep(280, 80, 0.12) + 0.5 * bandpass(chip_noise(0.12, 4, 108), 800, 3500)) * np.exp(-t_axis(0.12) * 26.0)
    c2 = (0.8 * pulse_sweep(420, 110, 0.16, 0.3) + 0.5 * sine_sweep(190, 60, 0.16)) * np.exp(-t_axis(0.16) * 18.0)
    place(buf, c1, 0.0)
    place(buf, c2, 0.12)
    out["goose_assemble"] = buf

    # 9. enemy_hit: crisp armor crunch
    dur = 0.08
    t = t_axis(dur)
    out["enemy_hit"] = (0.6 * bandpass(chip_noise(dur, 4, 109), 600, 2800) + 0.5 * sine_sweep(300, 95, dur)) * np.exp(-t * 38.0)

    # 10. explosion_small
    dur = 0.28
    t = t_axis(dur)
    out["explosion_small"] = (0.75 * lowpass(chip_noise(dur, 8, 110), 1600) + 0.6 * sine_sweep(190, 42, dur)) * np.exp(-t * 11.0)

    # 11. explosion_large
    dur = 0.55
    t = t_axis(dur)
    out["explosion_large"] = (0.8 * lowpass(chip_noise(dur, 10, 111), 1300) + 0.7 * sine_sweep(150, 32, dur)) * np.exp(-t * 5.8)

    # 12. boss_explode
    dur = 1.15
    buf = np.zeros(int(round(dur * SR)))
    for i, st in enumerate((0.0, 0.18, 0.38, 0.60)):
        d = 0.45 if i < 3 else 0.55
        burst = (0.7 * lowpass(chip_noise(d, 10, 112 + i), 1200) + 0.7 * sine_sweep(140 - i * 15, 28, d)) * np.exp(-t_axis(d) * 5.0)
        place(buf, burst, st)
    out["boss_explode"] = buf

    # 13. missile_launch
    dur = 0.24
    t = t_axis(dur)
    out["missile_launch"] = (0.7 * bandpass(chip_noise(dur, 3, 113), 1200, 5000) + 0.35 * sine_sweep(550, 190, dur)) * adsr_env(len(t), 0.01, 0.06, 0.6, 0.07)

    # 14. pod_pop
    dur = 0.16
    t = t_axis(dur)
    out["pod_pop"] = (0.7 * sine_sweep(260, 740, dur) + 0.4 * pulse_sweep(380, 920, dur, 0.25)) * np.exp(-t * 18.0)

    # 15. shield_pickup: shimmering ascending chord
    dur = 0.45
    buf = np.zeros(int(round(dur * SR)))
    for i, note in enumerate((60, 64, 67, 72)):
        tone = 0.55 * triangle_wave(midi_to_hz(note), 0.22) + 0.35 * pulse_wave(midi_to_hz(note), 0.22, 0.25)
        tone *= adsr_env(len(tone), 0.006, 0.05, 0.65, 0.08)
        place(buf, tone, i * 0.065)
    out["shield_pickup"] = buf

    # 16. shrapnel_nuke: glass shatter + massive screen-clearing blast
    dur = 0.85
    t = t_axis(dur)
    shatter = highpass(chip_noise(0.22, 2, 116), 2400) * np.exp(-t_axis(0.22) * 14.0)
    boom = (0.85 * lowpass(chip_noise(dur, 12, 117), 1400) + 0.8 * sine_sweep(220, 28, dur)) * np.exp(-t * 4.2)
    buf = boom.copy()
    place(buf, shatter, 0.0, 0.9)
    out["shrapnel_nuke"] = buf

    # 17. weapon_upgrade: triumphant 3-note arpeggio chime
    dur = 0.42
    buf = np.zeros(int(round(dur * SR)))
    for i, note in enumerate((64, 68, 76)):
        tone = 0.7 * pulse_wave(midi_to_hz(note), 0.18, 0.25) + 0.3 * triangle_wave(midi_to_hz(note) * 2.0, 0.18)
        tone *= adsr_env(len(tone), 0.005, 0.04, 0.6, 0.06)
        place(buf, tone, i * 0.085)
    out["weapon_upgrade"] = buf

    # 18. formation_bonus
    dur = 0.48
    buf = np.zeros(int(round(dur * SR)))
    for i, note in enumerate((67, 71, 74, 79)):
        tone = 0.7 * pulse_wave(midi_to_hz(note), 0.16, 0.3)
        tone *= adsr_env(len(tone), 0.004, 0.04, 0.7, 0.05)
        place(buf, tone, i * 0.075)
    out["formation_bonus"] = buf

    # 19. extra_life: classic 1-UP jingle
    dur = 0.65
    buf = np.zeros(int(round(dur * SR)))
    for i, note in enumerate((64, 67, 76, 72, 74, 79)):
        tone = 0.7 * pulse_wave(midi_to_hz(note), 0.12, 0.25) + 0.25 * triangle_wave(midi_to_hz(note), 0.12)
        tone *= adsr_env(len(tone), 0.004, 0.03, 0.7, 0.03)
        place(buf, tone, i * 0.085)
    out["extra_life"] = buf

    # 20. player_die: descending explosion crunch
    dur = 0.75
    t = t_axis(dur)
    die = (0.75 * pulse_sweep(520, 55, dur, 0.35, steps=14) + 0.7 * lowpass(chip_noise(dur, 10, 120), 1400)) * np.exp(-t * 3.8)
    out["player_die"] = die

    # 21. stage_clear: heroic stage victory fanfare SFX
    dur = 0.90
    buf = np.zeros(int(round(dur * SR)))
    for i, (note, d) in enumerate(((60, 0.12), (64, 0.12), (67, 0.12), (72, 0.40))):
        tone = 0.65 * pulse_wave(midi_to_hz(note), d, 0.3) + 0.35 * saw_wave(midi_to_hz(note), d)
        tone *= adsr_env(len(tone), 0.006, 0.05, 0.75, 0.08)
        place(buf, lowpass(tone, 3800), i * 0.13)
    out["stage_clear"] = buf

    # 22. ui_click
    dur = 0.055
    t = t_axis(dur)
    out["ui_click"] = pulse_sweep(1300, 820, dur, 0.25) * np.exp(-t * 60.0)

    return out


def synth_music_track(
    bpm: float,
    bars: int,
    bass_pattern: list[int],
    lead_pattern: list[int],
    arp_chords: list[tuple[int, int, int]],
    seed: int,
    gritty: bool = False,
) -> np.ndarray:
    step_sec = 60.0 / bpm / 4.0  # 16th-note step
    total_steps = bars * 16
    total_sec = total_steps * step_sec
    buf = np.zeros(int(round(total_sec * SR)), dtype=np.float64)

    for s in range(total_steps):
        st = s * step_sec
        b_note = bass_pattern[s % len(bass_pattern)]
        if b_note > 0:
            freq = midi_to_hz(b_note)
            wave_b = saw_wave(freq, step_sec * 0.9) if gritty else pulse_wave(freq, step_sec * 0.9, 0.35)
            wave_b = lowpass(wave_b, 950 if gritty else 750) * adsr_env(len(wave_b), 0.003, 0.03, 0.65, 0.02)
            place(buf, wave_b, st, 0.55)

        l_note = lead_pattern[s % len(lead_pattern)]
        if l_note > 0:
            freq = midi_to_hz(l_note)
            dur = step_sec * 1.65
            wave_l = 0.65 * pulse_wave(freq, dur, 0.25) + 0.35 * saw_wave(freq * 1.003, dur)
            wave_l = lowpass(wave_l, 3200) * adsr_env(len(wave_l), 0.006, 0.04, 0.72, 0.04)
            place(buf, wave_l, st, 0.42)

        chord = arp_chords[(s // 8) % len(arp_chords)]
        arp_note = chord[s % 3]
        arp_w = pulse_wave(midi_to_hz(arp_note), step_sec * 0.75, 0.2) * adsr_env(int(round(step_sec * 0.75 * SR)), 0.002, 0.02, 0.4, 0.02)
        place(buf, arp_w, st, 0.16)

        # Kick on 0, 8; snare on 4, 12; closed hat on odd steps
        pos = s % 16
        if pos in (0, 8) or (gritty and pos == 10):
            kd = 0.11
            kick = sine_sweep(140, 42, kd) * np.exp(-t_axis(kd) * 28.0)
            place(buf, kick, st, 0.60)
        if pos in (4, 12):
            sd = 0.10
            snare = bandpass(chip_noise(sd, 4, seed + s), 800, 4500) * np.exp(-t_axis(sd) * 30.0)
            place(buf, snare, st, 0.42)
        elif pos % 2 == 1:
            hd = 0.035
            hat = highpass(chip_noise(hd, 2, seed + 50 + s), 5500) * np.exp(-t_axis(hd) * 65.0)
            place(buf, hat, st, 0.18)

    return buf


def synth_music() -> dict[str, np.ndarray]:
    # 1. title_theme: Driving Amiga synth-rock anthem (homage to Barry Leitch energy, 100% original)
    title = synth_music_track(
        bpm=136.0,
        bars=4,
        bass_pattern=[40, 40, 52, 40, 40, 40, 52, 40, 43, 43, 55, 43, 45, 45, 57, 45],
        lead_pattern=[64, 0, 67, 69, 71, 0, 69, 67, 64, 0, 71, 0, 74, 72, 71, 69,
                      64, 0, 67, 71, 76, 0, 74, 72, 71, 69, 67, 64, 62, 64, 0, 0],
        arp_chords=[(52, 55, 59), (55, 59, 62), (57, 60, 64), (55, 59, 62)],
        seed=1989,
        gritty=True,
    )

    # 2. combat_theme: High-energy 16-bit side-scrolling action loop
    combat = synth_music_track(
        bpm=148.0,
        bars=4,
        bass_pattern=[38, 38, 50, 38, 41, 41, 53, 41, 43, 43, 55, 43, 40, 40, 52, 40],
        lead_pattern=[62, 65, 69, 0, 74, 0, 72, 69, 67, 65, 62, 0, 65, 67, 69, 0,
                      62, 65, 69, 72, 74, 0, 76, 74, 72, 69, 67, 65, 64, 67, 69, 0],
        arp_chords=[(50, 53, 57), (53, 57, 60), (55, 59, 62), (52, 55, 59)],
        seed=1988,
        gritty=False,
    )

    # 3. boss_theme: Urgent high-tempo boss encounter loop
    boss = synth_music_track(
        bpm=162.0,
        bars=4,
        bass_pattern=[36, 48, 36, 48, 39, 51, 39, 51, 41, 53, 41, 53, 43, 55, 43, 42],
        lead_pattern=[60, 63, 67, 68, 67, 63, 60, 0, 63, 67, 70, 72, 70, 68, 67, 0,
                      72, 71, 70, 68, 67, 65, 63, 62, 60, 63, 67, 72, 75, 74, 72, 0],
        arp_chords=[(48, 51, 55), (51, 55, 58), (53, 56, 60), (55, 58, 62)],
        seed=2026,
        gritty=True,
    )

    # 4. victory_fanfare: Triumphant mission-complete stinger
    dur = 2.1
    vic = np.zeros(int(round(dur * SR)))
    melody = [(60, 0.0, 0.14), (64, 0.14, 0.14), (67, 0.28, 0.14), (72, 0.42, 0.28),
              (71, 0.72, 0.14), (72, 0.86, 0.14), (76, 1.00, 0.85)]
    for note, st, d in melody:
        hz = midi_to_hz(note)
        w = 0.65 * pulse_wave(hz, d, 0.3) + 0.35 * saw_wave(hz, d) + 0.25 * triangle_wave(hz * 0.5, d)
        w = lowpass(w, 3600) * adsr_env(len(w), 0.008, 0.05, 0.75, 0.10)
        place(vic, w, st, 0.7)

    return {
        "title_theme": title,
        "combat_theme": combat,
        "boss_theme": boss,
        "victory_fanfare": vic,
    }


def main() -> None:
    os.makedirs(SFX_DIR, exist_ok=True)
    os.makedirs(MUSIC_DIR, exist_ok=True)

    sfx_map = synth_sfx()
    for name, samples in sfx_map.items():
        save_wav(os.path.join(SFX_DIR, f"{name}.wav"), samples, SFX_PEAK)

    music_map = synth_music()
    for name, samples in music_map.items():
        save_wav(os.path.join(MUSIC_DIR, f"{name}.wav"), samples, BGM_PEAK)

    print(f"Generated {len(sfx_map)} SFX in {SFX_DIR} and {len(music_map)} music tracks in {MUSIC_DIR}.")


if __name__ == "__main__":
    main()
