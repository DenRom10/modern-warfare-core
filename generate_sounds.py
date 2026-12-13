#!/usr/bin/env python3
"""
Procedural military sound designer for Modern Warfare Core (1.20.1).
Generates 44.1 kHz mono Ogg Vorbis assets with realistic layered DSP synthesis
and multi-variation combat audio, then updates sounds.json cleanly.
"""
import json
import math
import pathlib
import subprocess
import tempfile
import wave
import numpy as np
from scipy import signal

SR = 44100
SOUNDS_DIR = pathlib.Path("src/main/resources/assets/modern_warfare_core/sounds")
SOUNDS_JSON = pathlib.Path("src/main/resources/assets/modern_warfare_core/sounds.json")


def rng(seed: int) -> np.random.Generator:
    return np.random.default_rng(seed)


def env_fade(x: np.ndarray, attack_s: float = 0.008, release_s: float = 0.04) -> np.ndarray:
    n = len(x)
    a = min(int(attack_s * SR), n // 3)
    r = min(int(release_s * SR), n // 2)
    out = x.copy()
    if a > 0:
        out[:a] *= np.linspace(0.0, 1.0, a, dtype=np.float64)
    if r > 0:
        out[-r:] *= np.linspace(1.0, 0.0, r, dtype=np.float64)
    return out


def butter_lp(x: np.ndarray, cutoff_hz: float, order: int = 4) -> np.ndarray:
    nyq = SR * 0.5
    wn = min(0.98, max(0.001, cutoff_hz / nyq))
    b, a = signal.butter(order, wn, btype="low")
    return signal.lfilter(b, a, x)


def butter_hp(x: np.ndarray, cutoff_hz: float, order: int = 3) -> np.ndarray:
    nyq = SR * 0.5
    wn = min(0.98, max(0.001, cutoff_hz / nyq))
    b, a = signal.butter(order, wn, btype="high")
    return signal.lfilter(b, a, x)


def butter_bp(x: np.ndarray, lo_hz: float, hi_hz: float, order: int = 3) -> np.ndarray:
    nyq = SR * 0.5
    lo = min(0.95, max(0.001, lo_hz / nyq))
    hi = min(0.98, max(lo + 0.005, hi_hz / nyq))
    b, a = signal.butter(order, [lo, hi], btype="band")
    return signal.lfilter(b, a, x)


def pink_noise(n: int, seed: int) -> np.ndarray:
    g = rng(seed)
    white = g.standard_normal(n)
    b = [0.049922035, -0.095993537, 0.050612699, -0.004408786]
    a = [1.0, -2.494956002, 2.017265875, -0.522189400]
    p = signal.lfilter(b, a, white)
    p /= max(1e-6, np.max(np.abs(p)))
    return p


def soft_limit(x: np.ndarray, target_peak: float = 0.90) -> np.ndarray:
    x = x - np.mean(x)
    x = np.tanh(x * 1.15)
    peak = np.max(np.abs(x))
    if peak > 1e-6:
        x = x * (target_peak / peak)
    return x


def add_reverb_tail(x: np.ndarray, seed: int, wet: float = 0.28, decay_s: float = 0.9) -> np.ndarray:
    g = rng(seed)
    ir_len = int(decay_s * SR)
    t = np.arange(ir_len) / SR
    ir = g.standard_normal(ir_len) * np.exp(-t / (decay_s * 0.32))
    ir = butter_lp(ir, 1800.0, 2)
    ir[0] = 1.0
    ir /= np.sqrt(np.sum(ir ** 2))
    conv = signal.fftconvolve(x, ir, mode="full")[:len(x)]
    return (1.0 - wet) * x + wet * conv


def save_ogg(name: str, samples: np.ndarray) -> None:
    samples = soft_limit(samples, 0.90)
    pcm = np.clip(samples * 32767.0, -32767, 32767).astype(np.int16)
    out_ogg = SOUNDS_DIR / f"{name}.ogg"
    with tempfile.NamedTemporaryFile(suffix=".wav", delete=True) as tmp:
        with wave.open(tmp.name, "wb") as wf:
            wf.setnchannels(1)
            wf.setsampwidth(2)
            wf.setframerate(SR)
            wf.writeframes(pcm.tobytes())
        subprocess.run(
            ["ffmpeg", "-y", "-loglevel", "error", "-i", tmp.name, "-c:a", "libvorbis", "-q:a", "5", str(out_ogg)],
            check=True,
        )


# ==================== GENERATORS ====================

def gen_fpv_motor(seed: int = 101) -> np.ndarray:
    dur = 1.20
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    g = rng(seed)
    # 4 slightly detuned brushless rotors
    rotors = np.zeros_like(t)
    for idx, base_f in enumerate([178.0, 183.5, 189.0, 194.2]):
        wobble = 4.0 * np.sin(2 * np.pi * (1.8 + idx * 0.4) * t + idx)
        phase = 2 * np.pi * np.cumsum((base_f + wobble) / SR)
        rotors += (0.55 * np.sin(phase) + 0.32 * np.sin(2 * phase) +
                   0.22 * np.sin(3 * phase) + 0.14 * np.sin(4 * phase))
    air = butter_bp(pink_noise(len(t), seed + 1), 350.0, 3200.0) * (0.28 + 0.08 * np.sin(2 * np.pi * 6.5 * t))
    sig = rotors * 0.25 + air + g.standard_normal(len(t)) * 0.015
    return env_fade(sig, 0.08, 0.12)


def gen_shahed_engine(seed: int = 102) -> np.ndarray:
    dur = 1.45
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # Gritty 2-stroke moped-like drone engine (~54 Hz firing rate)
    f0 = 54.0 + 1.4 * np.sin(2 * np.pi * 2.1 * t)
    ph = 2 * np.pi * np.cumsum(f0 / SR)
    pulse = np.zeros_like(t)
    for k, amp in [(1, 0.85), (2, 0.65), (3, 0.55), (4, 0.42), (5, 0.30), (6, 0.22), (7, 0.14)]:
        pulse += amp * np.sin(k * ph)
    pulse = np.tanh(pulse * 1.4)
    flutter = 0.78 + 0.22 * np.sin(2 * np.pi * 27.0 * t)
    exhaust = butter_lp(pink_noise(len(t), seed + 2), 950.0) * 0.45
    sig = butter_lp(pulse * flutter * 0.65 + exhaust, 1600.0)
    return env_fade(sig, 0.10, 0.14)


def gen_jet_turbine(seed: int = 103) -> np.ndarray:
    dur = 1.60
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    whine = (0.18 * np.sin(2 * np.pi * (2150.0 + 35.0 * np.sin(2 * np.pi * 1.3 * t)) * t) +
             0.10 * np.sin(2 * np.pi * 3420.0 * t))
    core = butter_bp(pink_noise(len(t), seed), 90.0, 620.0) * 0.65
    efflux = butter_bp(pink_noise(len(t), seed + 5), 600.0, 4800.0) * 0.42
    sig = core + efflux + whine
    return env_fade(sig, 0.12, 0.16)


def gen_pulsejet_engine(seed: int = 104) -> np.ndarray:
    dur = 1.20
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    f_pulse = 46.0
    throb = 0.55 + 0.45 * np.maximum(0.0, np.sin(2 * np.pi * f_pulse * t)) ** 0.7
    brass = sum((1.0 / k) * np.sin(2 * np.pi * f_pulse * k * t) for k in range(1, 7))
    roar = butter_lp(pink_noise(len(t), seed), 2200.0) * throb
    sig = brass * 0.35 + roar * 0.75
    return env_fade(sig, 0.08, 0.12)


def gen_missile_launch(seed: int = 201) -> np.ndarray:
    dur = 1.75
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    g = rng(seed)
    # Igniter pop + propellant ramp + supersonic tail
    pop = butter_lp(g.standard_normal(len(t)), 700.0) * np.exp(-t / 0.05) * 1.5
    thump = np.sin(2 * np.pi * np.linspace(130.0, 42.0, len(t)) * t) * np.exp(-t / 0.12) * 0.8
    roar_env = np.minimum(1.0, t / 0.08) * np.exp(-np.maximum(0.0, t - 0.25) / 0.55)
    roar = butter_bp(pink_noise(len(t), seed + 1), 160.0, 3800.0) * roar_env * 1.15
    whistle = np.sin(2 * np.pi * np.linspace(550.0, 1450.0, len(t)) * t) * roar_env * 0.09
    sig = add_reverb_tail(pop + thump + roar + whistle, seed + 2, wet=0.22, decay_s=0.7)
    return env_fade(sig, 0.004, 0.12)


def gen_heavy_missile_launch(seed: int = 202) -> np.ndarray:
    dur = 2.75
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    g = rng(seed)
    sub = np.sin(2 * np.pi * np.linspace(88.0, 30.0, len(t)) * t) * np.exp(-t / 0.35) * 1.1
    plume_env = np.minimum(1.0, t / 0.12) * np.exp(-np.maximum(0.0, t - 0.55) / 0.95)
    # Crackle modulation typical of heavy solid-fuel boosters
    crackle = np.maximum(0.0, butter_bp(g.standard_normal(len(t)), 200.0, 1200.0))
    roar = butter_lp(pink_noise(len(t), seed + 1), 2400.0) * (0.65 + 0.9 * crackle) * plume_env
    sig = add_reverb_tail(sub + roar, seed + 3, wet=0.30, decay_s=1.1)
    return env_fade(sig, 0.006, 0.18)


def gen_sam_launch(seed: int = 203) -> np.ndarray:
    dur = 1.95
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # VLS cold launch thump at 0.0s, booster ignition at 0.14s
    ejection = np.sin(2 * np.pi * np.linspace(140.0, 48.0, len(t)) * t) * np.exp(-t / 0.09) * 1.1
    ign_t = np.maximum(0.0, t - 0.12)
    ign_mask = (t >= 0.12).astype(float)
    booster = butter_bp(pink_noise(len(t), seed), 220.0, 5200.0) * ign_mask * np.minimum(1.0, ign_t / 0.04) * np.exp(-ign_t / 0.65) * 1.3
    screech = np.sin(2 * np.pi * np.linspace(900.0, 2100.0, len(t)) * t) * ign_mask * np.exp(-ign_t / 0.55) * 0.14
    sig = add_reverb_tail(ejection + booster + screech, seed + 1, wet=0.24, decay_s=0.8)
    return env_fade(sig, 0.003, 0.12)


def gen_stinger_launch(seed: int = 204) -> np.ndarray:
    dur = 1.35
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # Soft-launch tube pop + flight motor ignition at 0.16s
    pop = np.sin(2 * np.pi * np.linspace(190.0, 75.0, len(t)) * t) * np.exp(-t / 0.05) * 0.85
    ign_t = np.maximum(0.0, t - 0.16)
    ign_mask = (t >= 0.16).astype(float)
    whoosh = butter_bp(pink_noise(len(t), seed), 450.0, 5800.0) * ign_mask * np.minimum(1.0, ign_t / 0.03) * np.exp(-ign_t / 0.42) * 1.2
    sig = add_reverb_tail(pop + whoosh, seed + 1, wet=0.18, decay_s=0.5)
    return env_fade(sig, 0.003, 0.10)


def gen_catapult_launch(seed: int = 205) -> np.ndarray:
    dur = 0.90
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    clank = (np.sin(2 * np.pi * 620.0 * t) + 0.6 * np.sin(2 * np.pi * 1340.0 * t)) * np.exp(-t / 0.06) * 0.6
    rail = butter_bp(pink_noise(len(t), seed), 300.0, 3200.0) * np.exp(-t / 0.22) * 0.9
    spin = np.sin(2 * np.pi * np.linspace(90.0, 220.0, len(t)) * t) * np.minimum(1.0, t / 0.25) * np.exp(-t / 0.55) * 0.35
    return env_fade(clank + rail + spin, 0.003, 0.08)


def gen_howitzer_fire(seed: int = 206) -> np.ndarray:
    dur = 2.65
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    g = rng(seed)
    crack = butter_hp(g.standard_normal(len(t)), 900.0) * np.exp(-t / 0.025) * 1.5
    boom = np.sin(2 * np.pi * np.linspace(95.0, 28.0, len(t)) * t) * np.exp(-t / 0.22) * 1.3
    blast = butter_lp(pink_noise(len(t), seed + 1), 1600.0) * np.exp(-t / 0.32) * 1.25
    breech = (np.sin(2 * np.pi * 1120.0 * np.maximum(0.0, t - 0.14)) *
              np.exp(-np.maximum(0.0, t - 0.14) / 0.08) * (t >= 0.14) * 0.22)
    sig = add_reverb_tail(crack + boom + blast + breech, seed + 2, wet=0.42, decay_s=1.6)
    return env_fade(sig, 0.002, 0.20)


def gen_flak_fire(seed: int = 207) -> np.ndarray:
    dur = 0.65
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    g = rng(seed)
    snap = butter_bp(g.standard_normal(len(t)), 700.0, 5000.0) * np.exp(-t / 0.03) * 1.3
    punch = np.sin(2 * np.pi * np.linspace(165.0, 58.0, len(t)) * t) * np.exp(-t / 0.07) * 1.1
    mech = np.sin(2 * np.pi * 1650.0 * np.maximum(0.0, t - 0.07)) * np.exp(-np.maximum(0.0, t - 0.07) / 0.03) * (t >= 0.07) * 0.25
    sig = add_reverb_tail(snap + punch + mech, seed + 1, wet=0.22, decay_s=0.4)
    return env_fade(sig, 0.002, 0.06)


def gen_explosion_heavy(seed: int = 301) -> np.ndarray:
    dur = 3.20
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    g = rng(seed)
    shock = g.standard_normal(len(t)) * np.exp(-t / 0.03) * 1.6
    sub = np.sin(2 * np.pi * np.linspace(72.0, 24.0, len(t)) * t) * np.exp(-t / 0.38) * 1.4
    fireball = butter_lp(pink_noise(len(t), seed + 1), 1100.0) * np.exp(-t / 0.55) * 1.25
    debris_mask = np.maximum(0.0, t - 0.22)
    debris = butter_bp(g.standard_normal(len(t)), 500.0, 3500.0) * np.exp(-debris_mask / 0.75) * (t >= 0.22) * 0.35
    sig = add_reverb_tail(shock + sub + fireball + debris, seed + 2, wet=0.40, decay_s=1.8)
    return env_fade(sig, 0.002, 0.25)


def gen_explosion_distant(seed: int = 302) -> np.ndarray:
    dur = 2.90
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # Atmospheric low-passed double thump
    thump1 = butter_lp(pink_noise(len(t), seed), 340.0) * np.exp(-t / 0.48) * 1.3
    t2 = np.maximum(0.0, t - 0.16)
    thump2 = np.sin(2 * np.pi * 34.0 * t2) * np.exp(-t2 / 0.52) * (t >= 0.16) * 0.85
    sig = add_reverb_tail(thump1 + thump2, seed + 1, wet=0.50, decay_s=1.8)
    return env_fade(butter_lp(sig, 450.0), 0.015, 0.25)


def gen_flak_airburst(seed: int = 303) -> np.ndarray:
    dur = 0.88
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    g = rng(seed)
    crack = g.standard_normal(len(t)) * np.exp(-t / 0.025) * 1.5
    pop = np.sin(2 * np.pi * np.linspace(140.0, 52.0, len(t)) * t) * np.exp(-t / 0.08) * 0.9
    shrapnel = butter_bp(g.standard_normal(len(t)), 1800.0, 6200.0) * np.exp(-t / 0.16) * 0.65
    sig = add_reverb_tail(crack + pop + shrapnel, seed + 1, wet=0.30, decay_s=0.55)
    return env_fade(sig, 0.002, 0.08)


def gen_sonic_boom(seed: int = 304) -> np.ndarray:
    dur = 1.70
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    g = rng(seed)
    # Double N-wave crack ("ba-boom")
    n1 = np.sin(2 * np.pi * 65.0 * t) * np.exp(-t / 0.06) + g.standard_normal(len(t)) * np.exp(-t / 0.02) * 0.9
    t2 = np.maximum(0.0, t - 0.075)
    m2 = (t >= 0.075).astype(float)
    n2 = (np.sin(2 * np.pi * 52.0 * t2) * np.exp(-t2 / 0.09) + g.standard_normal(len(t)) * np.exp(-t2 / 0.025) * 0.8) * m2
    rumble = butter_lp(pink_noise(len(t), seed + 1), 360.0) * np.exp(-t / 0.55) * 0.9
    sig = add_reverb_tail(n1 + n2 + rumble, seed + 2, wet=0.35, decay_s=1.0)
    return env_fade(sig, 0.002, 0.15)


def gen_stage_separation(seed: int = 305) -> np.ndarray:
    dur = 1.15
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    bolt = (np.sin(2 * np.pi * 920.0 * t) + 0.7 * np.sin(2 * np.pi * 1780.0 * t)) * np.exp(-t / 0.06) * 0.75
    vent = butter_bp(pink_noise(len(t), seed), 1200.0, 6500.0) * np.exp(-t / 0.35) * 0.9
    return env_fade(bolt + vent, 0.002, 0.10)


def gen_missile_flyby(seed: int = 401) -> np.ndarray:
    dur = 1.50
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # Doppler sweep centered at t0 = 0.50s
    t0 = 0.50
    doppler = 1.0 - 0.52 * np.tanh((t - t0) / 0.14)
    freq = 440.0 * doppler
    ph = 2 * np.pi * np.cumsum(freq / SR)
    scream = (0.55 * np.sin(ph) + 0.30 * np.sin(2 * ph)) * np.exp(-((t - t0) / 0.36) ** 2)
    whoosh = butter_bp(pink_noise(len(t), seed), 350.0, 4200.0) * np.exp(-((t - t0) / 0.32) ** 2) * 1.15
    return env_fade(scream + whoosh, 0.04, 0.12)


def gen_shell_whistle(seed: int = 402) -> np.ndarray:
    dur = 1.20
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    freq = np.linspace(1450.0, 480.0, len(t)) + 28.0 * np.sin(2 * np.pi * 14.0 * t)
    ph = 2 * np.pi * np.cumsum(freq / SR)
    whistle = (0.6 * np.sin(ph) + 0.25 * np.sin(1.98 * ph)) * (0.3 + 0.7 * (t / dur))
    air = butter_bp(pink_noise(len(t), seed), 600.0, 3000.0) * (0.2 + 0.8 * (t / dur)) * 0.55
    return env_fade(whistle + air, 0.05, 0.06)


def gen_bullet_impact_metal(seed: int = 403) -> np.ndarray:
    dur = 0.55
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    g = rng(seed)
    f_base = 1350.0 + (seed % 7) * 85.0
    clang = (0.65 * np.sin(2 * np.pi * f_base * t) * np.exp(-t / 0.11) +
             0.45 * np.sin(2 * np.pi * (f_base * 1.88) * t) * np.exp(-t / 0.07) +
             0.30 * np.sin(2 * np.pi * (f_base * 2.95) * t) * np.exp(-t / 0.04))
    zing = np.sin(2 * np.pi * np.linspace(3400.0, 1100.0, len(t)) * t) * np.exp(-t / 0.09) * 0.35
    thud = butter_lp(g.standard_normal(len(t)), 600.0) * np.exp(-t / 0.025) * 0.85
    return env_fade(clang + zing + thud, 0.001, 0.05)


def gen_flare_deploy(seed: int = 404) -> np.ndarray:
    dur = 0.75
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    g = rng(seed)
    pop = np.sin(2 * np.pi * np.linspace(240.0, 90.0, len(t)) * t) * np.exp(-t / 0.04) * 0.9
    crackle = np.maximum(0.0, butter_hp(g.standard_normal(len(t)), 1500.0)) * np.exp(-t / 0.35) * 1.1
    hiss = butter_bp(pink_noise(len(t), seed), 1800.0, 6800.0) * np.exp(-t / 0.32) * 0.7
    return env_fade(pop + crackle + hiss, 0.002, 0.08)


def gen_atgm_lock_tone(seed: int = 501) -> np.ndarray:
    dur = 0.42
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    gate = ((t < 0.14) | ((t >= 0.22) & (t < 0.36))).astype(float)
    tone = 0.65 * np.sin(2 * np.pi * 880.0 * t) + 0.25 * np.sin(2 * np.pi * 1760.0 * t)
    return env_fade(tone * gate * 0.7, 0.005, 0.015)


def gen_atgm_locked_tone(seed: int = 502) -> np.ndarray:
    dur = 0.58
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # Rapid military lock-confirm warble
    freq = np.where((t * 16.0).astype(int) % 2 == 0, 1320.0, 1568.0)
    ph = 2 * np.pi * np.cumsum(freq / SR)
    tone = 0.7 * np.sin(ph) + 0.2 * np.sin(2 * ph)
    return env_fade(tone * 0.75, 0.005, 0.025)


def gen_air_raid_siren(seed: int = 503) -> np.ndarray:
    dur = 2.90
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    # Classic rising-and-falling civil defense siren
    freq = 210.0 + 340.0 * np.sin(np.pi * (t / dur) ** 0.85)
    ph = 2 * np.pi * np.cumsum(freq / SR)
    siren = 0.75 * np.sin(ph) + 0.35 * np.sin(2 * ph) + 0.18 * np.sin(3 * ph)
    siren = np.tanh(siren * 1.3)
    sig = add_reverb_tail(siren * 0.65, seed, wet=0.45, decay_s=1.4)
    return env_fade(sig, 0.08, 0.25)


def gen_ew_hum(seed: int = 504) -> np.ndarray:
    dur = 1.10
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    hum = 0.55 * np.sin(2 * np.pi * 60.0 * t) + 0.35 * np.sin(2 * np.pi * 120.0 * t) + 0.2 * np.sin(2 * np.pi * 180.0 * t)
    sweep = 0.14 * np.sin(2 * np.pi * (420.0 + 180.0 * np.sin(2 * np.pi * 3.5 * t)) * t)
    static = butter_bp(pink_noise(len(t), seed), 900.0, 4200.0) * 0.14
    return env_fade(hum * 0.55 + sweep + static, 0.08, 0.10)


def gen_acoustic_ping(seed: int = 505) -> np.ndarray:
    dur = 0.65
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    p1 = np.sin(2 * np.pi * 1880.0 * t) * np.exp(-t / 0.08) * 0.7
    t2 = np.maximum(0.0, t - 0.14)
    p2 = np.sin(2 * np.pi * 1420.0 * t2) * np.exp(-t2 / 0.12) * (t >= 0.14) * 0.55
    sig = add_reverb_tail(p1 + p2, seed, wet=0.25, decay_s=0.45)
    return env_fade(sig, 0.002, 0.04)


def gen_repair_wrench(seed: int = 506) -> np.ndarray:
    dur = 0.72
    t = np.linspace(0, dur, int(SR * dur), endpoint=False)
    sig = np.zeros_like(t)
    for offset, f in [(0.02, 2200.0), (0.14, 2450.0), (0.26, 2600.0), (0.44, 1480.0)]:
        dt = np.maximum(0.0, t - offset)
        mask = (t >= offset).astype(float)
        sig += mask * (np.sin(2 * np.pi * f * dt) + 0.6 * np.sin(2 * np.pi * f * 1.73 * dt)) * np.exp(-dt / 0.035) * 0.65
    return env_fade(sig, 0.002, 0.05)


def main() -> None:
    SOUNDS_DIR.mkdir(parents=True, exist_ok=True)

    # Single-asset sounds
    singles = {
        "fpv_motor": (gen_fpv_motor(101), 0.68),
        "shahed_engine": (gen_shahed_engine(102), 0.85),
        "jet_turbine": (gen_jet_turbine(103), 0.88),
        "pulsejet_engine": (gen_pulsejet_engine(104), 0.90),
        "catapult_launch": (gen_catapult_launch(205), 0.95),
        "flare_deploy": (gen_flare_deploy(404), 0.85),
        "atgm_lock_tone": (gen_atgm_lock_tone(501), 0.72),
        "atgm_locked_tone": (gen_atgm_locked_tone(502), 0.80),
        "air_raid_siren": (gen_air_raid_siren(503), 1.0),
        "ew_hum": (gen_ew_hum(504), 0.65),
        "acoustic_ping": (gen_acoustic_ping(505), 0.75),
        "repair_wrench": (gen_repair_wrench(506), 0.85),
        "stage_separation": (gen_stage_separation(305), 0.90),
    }

    # Multi-variation combat sounds (key -> (generator_fn, base_seed, count, volume))
    multi = {
        "missile_launch": (gen_missile_launch, 201, 2, 1.0),
        "heavy_missile_launch": (gen_heavy_missile_launch, 202, 2, 1.0),
        "sam_launch": (gen_sam_launch, 203, 2, 1.0),
        "stinger_launch": (gen_stinger_launch, 204, 2, 1.0),
        "howitzer_fire": (gen_howitzer_fire, 206, 3, 1.0),
        "flak_fire": (gen_flak_fire, 207, 3, 0.92),
        "explosion_heavy": (gen_explosion_heavy, 301, 3, 1.0),
        "explosion_distant": (gen_explosion_distant, 302, 2, 0.92),
        "flak_airburst": (gen_flak_airburst, 303, 3, 0.95),
        "sonic_boom": (gen_sonic_boom, 304, 2, 1.0),
        "missile_flyby": (gen_missile_flyby, 401, 2, 1.0),
        "shell_whistle": (gen_shell_whistle, 402, 2, 0.95),
        "bullet_impact_metal": (gen_bullet_impact_metal, 403, 3, 0.85),
    }

    sounds_manifest = {}

    for key, (audio, vol) in singles.items():
        save_ogg(key, audio)
        sounds_manifest[key] = {
            "subtitle": f"subtitles.modern_warfare_core.{key}",
            "sounds": [{"name": f"modern_warfare_core:{key}", "volume": vol, "pitch": 1.0}],
        }

    for key, (fn, base_seed, count, vol) in multi.items():
        entries = []
        for idx in range(count):
            asset_name = key if idx == 0 else f"{key}_v{idx + 1}"
            audio = fn(base_seed + idx * 17)
            save_ogg(asset_name, audio)
            entries.append({"name": f"modern_warfare_core:{asset_name}", "volume": vol, "pitch": 1.0})
        sounds_manifest[key] = {
            "subtitle": f"subtitles.modern_warfare_core.{key}",
            "sounds": entries,
        }

    SOUNDS_JSON.write_text(json.dumps(sounds_manifest, indent=2) + "\n", encoding="utf-8")
    print(f"Generated {sum(len(v['sounds']) for v in sounds_manifest.values())} OGG files across {len(sounds_manifest)} sound events.")


if __name__ == "__main__":
    main()
