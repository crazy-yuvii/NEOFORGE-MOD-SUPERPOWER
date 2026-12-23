import math
import os
import random
import struct
import subprocess
import sys
import wave
from pathlib import Path

SR = 22050

def write_ogg(out_ogg: Path, samples):
    out_ogg.parent.mkdir(parents=True, exist_ok=True)
    wav_path = out_ogg.with_suffix(".wav")
    with wave.open(str(wav_path), "wb") as wf:
        wf.setnchannels(1)
        wf.setsampwidth(2)
        wf.setframerate(SR)
        buf = bytearray()
        for s in samples:
            clamped = max(-1.0, min(1.0, s))
            buf.extend(struct.pack("<h", int(clamped * 32000)))
        wf.writeframes(bytes(buf))
    subprocess.run(
        ["ffmpeg", "-y", "-loglevel", "error", "-i", str(wav_path), "-c:a", "libvorbis", "-q:a", "4", str(out_ogg)],
        check=True
    )
    wav_path.unlink(missing_ok=True)

def gen_flight_spin():
    # Smooth 1.2s seamless swirling cyclone hum (pitch-ramped dynamically in game over 3s)
    dur = 1.2
    n = int(SR * dur)
    rng = random.Random(42)
    lp = 0.0
    out = []
    for i in range(n):
        t = i / SR
        phase = t / dur
        lfo = 0.55 + 0.45 * math.sin(2 * math.pi * 6.0 * t)
        noise = rng.uniform(-1.0, 1.0)
        lp = lp * 0.86 + noise * 0.14
        tone = 0.35 * math.sin(2 * math.pi * (140.0 + 40.0 * math.sin(2 * math.pi * 3.0 * t)) * t)
        whirl = 0.25 * math.sin(2 * math.pi * 280.0 * t) * lfo
        val = (lp * 0.65 * lfo + tone + whirl) * 0.85
        # Smooth loop edge crossfade
        env = 1.0
        if phase < 0.05:
            env = phase / 0.05
        elif phase > 0.95:
            env = (1.0 - phase) / 0.05
        out.append(val * env)
    return out

def gen_sonic_boom():
    dur = 1.1
    n = int(SR * dur)
    rng = random.Random(7)
    lp = 0.0
    out = []
    for i in range(n):
        t = i / SR
        crack = math.exp(-t * 28.0) * rng.uniform(-1.0, 1.0) * 0.9
        sub = math.exp(-t * 4.5) * math.sin(2 * math.pi * (130.0 * math.exp(-t * 2.5) + 38.0) * t) * 0.95
        air = math.exp(-t * 3.0) * (lp := lp * 0.82 + rng.uniform(-1.0, 1.0) * 0.18) * 0.7
        out.append(max(-1.0, min(1.0, crack + sub + air)))
    return out

def gen_psychic_hum():
    dur = 1.0
    n = int(SR * dur)
    out = []
    for i in range(n):
        t = i / SR
        env = math.sin(math.pi * (t / dur))
        s1 = math.sin(2 * math.pi * 260.0 * t)
        s2 = math.sin(2 * math.pi * 265.5 * t)
        s3 = math.sin(2 * math.pi * 520.0 * t) * 0.35
        out.append((s1 * 0.4 + s2 * 0.4 + s3) * env * 0.65)
    return out

def gen_mind_control():
    dur = 1.3
    n = int(SR * dur)
    out = []
    for i in range(n):
        t = i / SR
        env = math.exp(-t * 1.8) * min(1.0, t / 0.04)
        freq = 440.0 * (1.0 - 0.35 * (t / dur))
        pulse = 0.65 + 0.35 * math.sin(2 * math.pi * 12.0 * t)
        val = (math.sin(2 * math.pi * freq * t) + 0.5 * math.sin(2 * math.pi * (freq * 1.498) * t)) * 0.5 * pulse * env
        out.append(val)
    return out

def gen_meteor_impact():
    dur = 2.0
    n = int(SR * dur)
    rng = random.Random(99)
    lp = 0.0
    out = []
    for i in range(n):
        t = i / SR
        noise = rng.uniform(-1.0, 1.0)
        lp = lp * 0.92 + noise * 0.08
        boom = math.exp(-t * 2.2) * math.sin(2 * math.pi * (95.0 * math.exp(-t * 1.6) + 28.0) * t)
        rumble = math.exp(-t * 1.2) * lp * 1.4
        crack = math.exp(-t * 22.0) * noise * 0.8
        out.append(max(-1.0, min(1.0, (boom + rumble + crack) * 0.85)))
    return out

def gen_awakening_burst():
    dur = 1.8
    n = int(SR * dur)
    out = []
    freqs = [261.63, 329.63, 392.0, 523.25, 659.25]
    for i in range(n):
        t = i / SR
        env = math.exp(-t * 1.7) * min(1.0, t / 0.02)
        chord = sum(math.sin(2 * math.pi * f * t) for f in freqs) / len(freqs)
        boom = math.exp(-t * 5.0) * math.sin(2 * math.pi * (110.0 * math.exp(-t * 2.0) + 40.0) * t) * 0.7
        out.append(max(-1.0, min(1.0, (chord * 0.8 + boom) * env)))
    return out

def gen_speed_blitz():
    dur = 0.65
    n = int(SR * dur)
    rng = random.Random(13)
    out = []
    for i in range(n):
        t = i / SR
        env = math.exp(-t * 6.5) * min(1.0, t / 0.01)
        zap = math.sin(2 * math.pi * (950.0 - 700.0 * (t / dur)) * t)
        crackle = rng.uniform(-1.0, 1.0) * (1.0 if (i % 19) < 4 else 0.15)
        out.append((zap * 0.55 + crackle * 0.45) * env * 0.85)
    return out

def gen_titan_slam():
    dur = 1.2
    n = int(SR * dur)
    rng = random.Random(55)
    lp = 0.0
    out = []
    for i in range(n):
        t = i / SR
        lp = lp * 0.88 + rng.uniform(-1.0, 1.0) * 0.12
        thud = math.exp(-t * 4.5) * math.sin(2 * math.pi * (115.0 * math.exp(-t * 3.0) + 32.0) * t)
        out.append(max(-1.0, min(1.0, (thud * 0.9 + lp * math.exp(-t * 3.0) * 0.9) * 0.9)))
    return out

def gen_phase_shift():
    dur = 0.75
    n = int(SR * dur)
    out = []
    for i in range(n):
        t = i / SR
        env = math.sin(math.pi * (t / dur))
        f = 300.0 + 500.0 * (t / dur)
        val = math.sin(2 * math.pi * f * t) * 0.5 + math.sin(2 * math.pi * (f * 0.5) * t) * 0.35
        out.append(val * env * 0.7)
    return out

def main():
    root = Path(sys.argv[1]) if len(sys.argv) > 1 else Path(".")
    sounds_dir = root / "src/main/resources/assets/superpowerssmp/sounds"
    generators = {
        "flight_spin.ogg": gen_flight_spin,
        "flight_sonic_boom.ogg": gen_sonic_boom,
        "psychic_hum.ogg": gen_psychic_hum,
        "mind_control.ogg": gen_mind_control,
        "meteor_impact.ogg": gen_meteor_impact,
        "awakening_burst.ogg": gen_awakening_burst,
        "speed_blitz.ogg": gen_speed_blitz,
        "titan_slam.ogg": gen_titan_slam,
        "phase_shift.ogg": gen_phase_shift,
    }
    for fname, fn in generators.items():
        write_ogg(sounds_dir / fname, fn())
    print(f"Synthesized {len(generators)} custom OGG sounds into {sounds_dir}")

if __name__ == "__main__":
    main()
