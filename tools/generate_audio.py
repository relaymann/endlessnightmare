import math
import os
import random
import struct
import subprocess
import sys

names = ["hollow", "runner", "climber", "disruptor", "infiltrator", "mimic", "siege_titan", "siegebreaker", "watcher", "harbinger", "bastion", "ravager", "breacher", "hunter", "warden"]
actions = ["ambient", "step", "hurt", "death", "attack", "detect", "breach"]
profiles = {
    "hollow": (78, "rough"), "runner": (145, "rasp"), "climber": (205, "click"),
    "disruptor": (52, "electric"), "infiltrator": (175, "dry"), "mimic": (92, "hollow"),
    "siege_titan": (38, "heavy"), "siegebreaker": (58, "metal"), "watcher": (44, "sub"),
    "harbinger": (68, "choir"), "bastion": (48, "metal"), "ravager": (62, "rough"),
    "breacher": (54, "impact"), "hunter": (118, "airy"), "warden": (34, "sub")
}
durations = {"ambient": 1.5, "step": 0.28, "hurt": 0.62, "death": 1.55, "attack": 0.72, "detect": 0.92, "breach": 0.86}
rate = 22050
random.seed(4121)

def render(creature, action):
    base, kind = profiles[creature]
    duration = durations[action]
    count = int(rate * duration)
    samples = []
    phases = [0.0, 0.0, 0.0]
    noise = [random.uniform(-1.0, 1.0) for _ in range(count)]
    for i in range(count):
        t = i / rate
        fade_in = min(1.0, t / (0.025 if action not in ("ambient", "step") else 0.08))
        fade_out = min(1.0, max(0.0, (duration - t) / (0.4 if action in ("ambient", "death") else 0.22)))
        env = fade_in * fade_out
        if action == "step":
            pulse = 0.0
            for beat in (0.035, 0.11) if creature in ("siege_titan", "siegebreaker", "bastion", "ravager", "breacher", "warden") else (0.025, 0.09, 0.17):
                age = t - beat
                if 0 <= age < 0.08:
                    pulse += math.exp(-age * 72.0)
            value = pulse * (0.58 * math.sin(2 * math.pi * base * 0.42 * t) + 0.42 * noise[i])
            if kind in ("click", "dry"):
                value += 0.13 * noise[i] * math.exp(-t * 35)
        elif action in ("ambient", "detect"):
            freq = base * (0.78 if action == "ambient" else 1.3)
            wobble = math.sin(2 * math.pi * (0.45 if action == "ambient" else 1.7) * t)
            value = 0.42 * math.sin(2 * math.pi * freq * t + 0.4 * math.sin(2 * math.pi * 3.1 * t))
            value += 0.22 * math.sin(2 * math.pi * freq * 1.49 * t)
            value += 0.13 * math.sin(2 * math.pi * freq * 0.51 * t)
            if kind == "electric":
                value += 0.24 * math.sin(2 * math.pi * freq * 3.97 * t) + 0.16 * noise[i] * math.sin(2 * math.pi * 18 * t)
            elif kind == "choir":
                value += 0.17 * math.sin(2 * math.pi * freq * 2.01 * t) + 0.11 * math.sin(2 * math.pi * freq * 0.5 * t)
            elif kind == "click":
                value += 0.18 * noise[i] if int(t * 14) % 5 == 0 else 0.0
            elif kind in ("rough", "rasp", "dry"):
                carrier = math.sin(2 * math.pi * freq * 0.51 * t)
                value += 0.18 * math.copysign(abs(carrier) ** 0.7, carrier)
            elif kind == "sub":
                value = 0.65 * math.sin(2 * math.pi * freq * 0.7 * t) + 0.12 * noise[i]
            value *= (1.0 + 0.18 * wobble) * env
        elif action in ("hurt", "death"):
            glide = base * (1.7 if action == "hurt" else 1.25) * (1.0 - (0.32 if action == "hurt" else 0.48) * t / duration)
            phases[0] += 2 * math.pi * glide / rate
            value = 0.52 * math.sin(phases[0]) + 0.22 * math.sin(phases[0] * 2.03) + 0.23 * noise[i]
            if kind in ("metal", "electric"):
                value += 0.18 * math.sin(phases[0] * 3.1)
            if action == "death":
                value += 0.14 * math.sin(2 * math.pi * base * 0.38 * t) * math.sin(math.pi * t / duration)
            value *= env
        else:
            freq = base * (2.1 if action == "attack" else 1.55) * (1.45 - 0.8 * t / duration)
            phases[1] += 2 * math.pi * freq / rate
            value = 0.5 * math.sin(phases[1]) + 0.2 * math.sin(phases[1] * 2.4) + 0.32 * noise[i]
            if kind == "electric":
                value += 0.22 * math.sin(phases[1] * 4.0) * math.sin(2 * math.pi * 27 * t)
            if kind == "metal":
                value += 0.2 * (1 if math.sin(2 * math.pi * freq * 0.5 * t) >= 0 else -1)
            if action == "breach" and t > 0.25:
                value += 0.35 * noise[i] * math.exp(-(t - 0.25) * 8.0)
            value *= env
        if kind in ("sub", "heavy"):
            value = 0.78 * value + 0.22 * math.sin(2 * math.pi * min(base, 80) * t)
        elif kind in ("click", "electric"):
            value = 0.58 * value + 0.42 * (noise[i] if action != "step" else value)
        elif kind in ("airy", "choir"):
            value = 0.72 * value + 0.28 * math.sin(2 * math.pi * base * 2.4 * t)
        samples.append(value)
    if action in ("ambient", "detect", "attack", "death", "breach"):
        dry = samples[:]
        first_echo = int(rate * 0.075)
        second_echo = int(rate * 0.145)
        for i in range(count):
            echo = 0.0
            if i >= first_echo:
                echo += dry[i - first_echo] * 0.16
            if i >= second_echo:
                echo += dry[i - second_echo] * 0.08
            samples[i] = dry[i] + echo
    peak = max(0.001, max(abs(x) for x in samples))
    pcm = bytearray()
    for value in samples:
        pcm.extend(struct.pack("<h", int(max(-1.0, min(1.0, value / (peak * 1.08))) * 25000)))
    return pcm

def main():
    output = sys.argv[1]
    os.makedirs(output, exist_ok=True)
    for creature in names:
        for action in actions:
            folder = os.path.join(output, "assets", "endlessnightmare", "sounds", "entity", creature)
            os.makedirs(folder, exist_ok=True)
            wav = os.path.join(folder, action + ".wav")
            ogg = os.path.join(folder, action + ".ogg")
            with open(wav, "wb") as stream:
                stream.write(b"RIFF" + struct.pack("<I", 36 + len(render(creature, action))) + b"WAVEfmt ")
                stream.write(struct.pack("<IHHIIHH", 16, 1, 1, rate, rate * 2, 2, 16))
                pcm = render(creature, action)
                stream.seek(4)
                stream.write(struct.pack("<I", 36 + len(pcm)))
                stream.seek(0, os.SEEK_END)
                stream.write(b"data" + struct.pack("<I", len(pcm)) + pcm)
            subprocess.run(["ffmpeg", "-y", "-loglevel", "error", "-i", wav, "-c:a", "libvorbis", "-q:a", "2", ogg], check=True)
            os.remove(wav)

if __name__ == "__main__":
    main()
