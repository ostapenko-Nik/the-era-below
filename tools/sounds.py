"""Every sound and all the music of the mod, made from numbers: numpy draws the waves, ffmpeg packs them. Nothing is recorded or borrowed."""
import json, math, os, subprocess
import numpy as np
from scipy.signal import butter, fftconvolve, lfilter, sosfilt
from generate_assets import ASSETS, dump, rng

SR = 44100
OUT = f"{ASSETS}/sounds"


def t(sec):
    return np.arange(int(sec * SR)) / SR


def low(x, f, order=2):
    return sosfilt(butter(order, f, "low", fs=SR, output="sos"), x)


def high(x, f, order=2):
    return sosfilt(butter(order, f, "high", fs=SR, output="sos"), x)


def band(x, a, b, order=2):
    return sosfilt(butter(order, [a, b], "band", fs=SR, output="sos"), x)


def hiss(name, sec):
    return rng(name).standard_normal(int(sec * SR))


def curve(sec, *points):
    """Straight lines between (share of the length, value)."""
    xs, ys = zip(*points)
    return np.interp(np.linspace(0, 1, int(sec * SR)), xs, ys)


def swell(sec, attack, release, power=1.6):
    x = t(sec)
    return np.clip(x / attack, 0, 1) ** 0.8 * np.clip((sec - x) / release, 0, 1) ** power


def voice(name, sec, pitch, rough=0.3, formants=((300, 1.0), (700, 0.6), (1500, 0.25)), breath=0.25):
    """A throat: a buzzing pulse whose pitch wanders and breaks, sent through a few resonances."""
    n = int(sec * SR)
    wander = low(hiss(name + "w", sec), 9) * 14
    f = pitch * (1 + 0.05 * wander * (0.4 + rough))
    phase = np.cumsum(f) / SR
    buzz = 2 * (phase % 1) - 1 + 0.6 * (2 * ((phase * 0.5) % 1) - 1) * rough * 2
    grain = 1 + rough * np.sign(np.sin(2 * np.pi * np.cumsum(f * 0.25 + 7) / SR)) * 0.5
    raw = buzz * grain + breath * hiss(name + "b", sec) * (0.6 + 0.4 * np.sin(2 * np.pi * phase))
    out = np.zeros(n)
    for centre, gain in formants:
        out += gain * band(raw, centre * 0.72, centre * 1.35)
    return np.tanh(out * 1.8)


def room(x, sec=2.0, wet=0.35, dark=3000, name="room"):
    """Reverberation of a big stone space."""
    tail = hiss(name, sec) * np.exp(-t(sec) * 5.5 / sec)
    tail = low(tail, dark)
    tail /= np.sqrt((tail ** 2).sum()) + 1e-9
    whole = np.concatenate([x, np.zeros(len(tail))])
    return whole * (1 - wet * 0.4) + fftconvolve(whole, tail)[:len(whole)] * wet * 3


def echo(x, delay, times, fade=0.55):
    d = int(delay * SR)
    out = np.zeros(len(x) + d * times)
    for k in range(times + 1):
        out[k * d:k * d + len(x)] += low(x, 6000 / (k + 1)) * fade ** k if k else x
    return out


def mix(sec, *parts):
    """parts: (start, wave)"""
    out = np.zeros(int(sec * SR))
    for at, wave in parts:
        a = int(at * SR)
        b = min(len(out), a + len(wave))
        if b > a:
            out[a:b] += wave[:b - a]
    return out


def write(path, x, peak=0.9, quality=4):
    """x: one channel, or two as columns."""
    x = np.asarray(x)
    if x.ndim == 1:
        x = x[:, None]
    x = x / (np.abs(x).max() + 1e-9) * peak
    fade = min(len(x) // 4, 600)
    x[-fade:] *= np.linspace(1, 0, fade)[:, None]
    os.makedirs(os.path.dirname(f"{OUT}/{path}"), exist_ok=True)
    subprocess.run(["ffmpeg", "-loglevel", "error", "-y", "-f", "s16le", "-ar", str(SR), "-ac", str(x.shape[1]), "-i", "-", "-map_metadata", "-1", "-fflags", "+bitexact", "-flags:a", "+bitexact",
                    "-c:a", "libvorbis", "-q:a", str(quality), f"{OUT}/{path}.ogg"], input=(x * 32767).astype("<i2").tobytes(), check=True)


# ---- voices and noises ------------------------------------------------------------------------------------------

def effects():
    made = {}

    def put(event, waves, **options):
        names = []
        for i, wave in enumerate(waves):
            path = event.replace(".", "/") + (str(i + 1) if len(waves) > 1 else "")
            write(path, wave)
            names.append({"name": "lostworld:" + path, **options})
        made[event] = names

    def click(k):
        parts = []
        r = rng(f"click{k}")
        at = 0.0
        for i in range(5 + 2 * k):
            s = 0.02
            tick = np.sin(2 * np.pi * (2300 + 500 * r.random()) * t(s)) * np.exp(-t(s) * 260) + 0.5 * band(hiss(f"t{k}{i}", s), 1500, 6000) * np.exp(-t(s) * 300)
            parts.append((at, tick * (0.5 + 0.5 * r.random())))
            at += 0.045 + 0.05 * r.random() * (1 if i % 4 else 2.4)
        return room(mix(at + 0.1, *parts), 0.7, 0.3, 6000)
    put("entity.harker.click", [click(k) for k in range(3)])

    def scream(k):
        s = 1.3 + 0.2 * k
        x = voice(f"scream{k}", s, curve(s, (0, 420), (0.12, 980 + 80 * k), (0.6, 820), (1, 380)), 0.8, ((900, 1), (1900, 0.9), (3400, 0.5)), 0.5)
        return room(x * swell(s, 0.03, 0.6), 1.2, 0.3, 5000)
    put("entity.harker.scream", [scream(k) for k in range(2)])
    put("entity.harker.hurt", [room(voice(f"hh{k}", 0.4, curve(0.4, (0, 700 - 90 * k), (1, 340)), 0.7, ((900, 1), (2100, 0.8)), 0.5) * swell(0.4, 0.01, 0.3), 0.6, 0.2) for k in range(2)])

    def song(k):
        # Two gliding whistles over a deep hum, like something singing far away.
        s = 3.4
        f = curve(s, (0, 190), (0.25, 300 + 40 * k), (0.5, 250), (0.75, 380 - 50 * k), (1, 210))
        ph = 2 * np.pi * np.cumsum(f * (1 + 0.012 * np.sin(2 * np.pi * 5.2 * t(s)))) / SR
        x = np.sin(ph) + 0.35 * np.sin(2 * ph) + 0.16 * np.sin(3.01 * ph) + 0.3 * np.sin(ph * 0.5)
        return room(x * swell(s, 0.7, 1.3), 3, 0.6, 2200)
    put("entity.plesiosaur.song", [song(k) for k in range(3)])
    put("entity.plesiosaur.hurt", [room(voice(f"ph{k}", 0.6, curve(0.6, (0, 420 - 60 * k), (0.3, 520), (1, 230)), 0.4, ((420, 1), (1100, 0.5))) * swell(0.6, 0.02, 0.4), 0.9, 0.3) for k in range(2)])

    def call(k):
        s = 4.2
        f = curve(s, (0, 62), (0.3, 88 - 8 * k), (0.7, 54), (1, 40))
        x = voice(f"mcall{k}", s, f, 0.35, ((130, 1), (260, 0.7), (520, 0.25)), 0.12) + 0.8 * np.sin(2 * np.pi * np.cumsum(f * 0.5) / SR)
        return room(low(x, 900) * swell(s, 0.9, 1.6), 3.5, 0.55, 900)
    put("entity.mosasaur.call", [call(k) for k in range(2)])

    def roar(name, s, a, b, forms, rough=0.7, sub=0.6):
        f = curve(s, (0, a * 0.8), (0.14, a), (0.55, (a + b) / 2), (1, b))
        x = voice(name, s, f, rough, forms, 0.45) + sub * np.sin(2 * np.pi * np.cumsum(f * 0.5) / SR) * 0.7 + 0.35 * band(hiss(name + "r", s), 200, 1800) * (1 + low(hiss(name + "g", s), 24) * 14)
        return room(np.tanh(x * 1.5) * swell(s, 0.09, s * 0.5), 2.2, 0.35, 2400)
    put("entity.mosasaur.roar", [roar("mr1", 2.6, 105, 48, ((220, 1), (480, 0.8), (1100, 0.35))), roar("mr2", 2.2, 92, 44, ((200, 1), (430, 0.8), (980, 0.35)))])
    put("entity.alpha.roar", [roar("ar1", 2.4, 128, 62, ((330, 1), (760, 0.8), (1700, 0.4))), roar("ar2", 2.1, 142, 70, ((360, 1), (820, 0.8), (1900, 0.4)))])

    def step(k):
        s = 0.8
        x = np.sin(2 * np.pi * np.cumsum(curve(s, (0, 74 - 5 * k), (0.2, 44), (1, 30))) / SR) * np.exp(-t(s) * 7) + 0.5 * low(hiss(f"step{k}", s), 240) * np.exp(-t(s) * 12) * 5 + 0.12 * band(hiss(f"dirt{k}", s), 600, 2600) * np.exp(-t(s) * 22)
        return room(np.tanh(x * 1.7), 0.9, 0.2, 700)
    put("entity.giant.step", [step(k) for k in range(4)], attenuation_distance=40)

    s = 2.6
    f = curve(s, (0, 146), (0.06, 176), (0.5, 180), (0.6, 236), (0.92, 232), (1, 170))
    ph = np.cumsum(f * (1 + 0.006 * np.sin(2 * np.pi * 5 * t(s)))) / SR
    horn = sum(np.sin(2 * np.pi * ph * k) / k ** 1.15 for k in range(1, 9)) * (0.9 + 0.1 * low(hiss("lip", s), 40) * 9)
    put("item.lure.horn", [room(np.tanh(low(horn, 1700) * 0.9) * swell(s, 0.09, 0.4), 2.6, 0.45, 2000)], attenuation_distance=48)

    # Many throats at once: the whole herd, near and far.
    parts = []
    for i in range(7):
        x = song(i % 3)
        parts.append((i * 0.55 + 0.3 * (i % 2), x[np.minimum((np.arange(int(len(x) / (0.72 + 0.11 * i))) * (0.72 + 0.11 * i)).astype(int), len(x) - 1)] * (1 - 0.09 * i)))
    put("entity.plesiosaur.choir", [room(mix(11, *parts), 3.5, 0.5, 2400)], attenuation_distance=96)

    def squid(k):
        s = 3.6
        f = curve(s, (0, 34), (0.35, 52 + 8 * k), (0.8, 30), (1, 24))
        x = voice(f"squid{k}", s, f, 0.8, ((90, 1), (210, 0.8), (430, 0.3)), 0.3)
        bubbles = [(0.2 + 3 * rng(f"sb{k}{i}").random(), np.sin(2 * np.pi * np.cumsum(curve(0.14, (0, 160), (1, 520))) / SR) * np.exp(-t(0.14) * 26) * 0.3) for i in range(14)]
        return room(mix(s, (0, low(x, 700) * swell(s, 0.6, 1.4)), *bubbles), 3, 0.5, 1000)
    put("entity.giant_squid.call", [squid(k) for k in range(2)], attenuation_distance=48)

    def grab(k):
        s = 0.7
        wet = band(hiss(f"grab{k}", s), 200, 1500) * np.exp(-t(s) * 9) * 1.3 + np.sin(2 * np.pi * np.cumsum(curve(s, (0, 130 - 20 * k), (1, 38))) / SR) * np.exp(-t(s) * 6)
        return room(wet, 0.8, 0.25, 1800)
    put("entity.giant_squid.grab", [grab(k) for k in range(2)])

    s = 3.4
    grind = band(hiss("seal", s), 60, 700) * (0.7 + 30 * np.abs(low(hiss("seal2", s), 9))) * swell(s, 0.2, 1.6)
    put("block.seal.open", [room(mix(s, (0, grind), (0.1, np.sin(2 * np.pi * np.cumsum(curve(2.4, (0, 58), (1, 34))) / SR) * np.exp(-t(2.4) * 1.4) * 1.2)), 2.6, 0.4, 2400)], attenuation_distance=32)

    s = 3.0
    creak = voice("press", s, curve(s, (0, 44), (0.4, 38), (0.6, 60), (1, 30)), 0.9, ((120, 1), (340, 0.5), (900, 0.2)), 0.15)
    put("ambient.pressure", [room(low(creak, 600) * swell(s, 0.8, 1.4), 2.6, 0.5, 800)], volume=0.8)

    def metal(s, freqs, decay):
        return sum(np.sin(2 * np.pi * f * t(s) + i) * np.exp(-t(s) * decay * (1 + 0.3 * i)) / (1 + 0.4 * i) for i, f in enumerate(freqs))
    put("block.trap.snap", [room(mix(0.7, (0, band(hiss("snap", 0.05), 800, 7000) * np.exp(-t(0.05) * 90) * 2.4), (0.004, metal(0.6, (640, 1130, 1710, 2570, 3940), 14)), (0.05, metal(0.4, (820, 1490, 2230), 22) * 0.6)), 0.6, 0.18, 6000)])

    s = 4.5
    wind = band(hiss("storm", s), 120, 900) * (1.1 + low(hiss("gust", s), 1.4) * 60) + 0.35 * band(hiss("ash", s), 1800, 6000) * (0.4 + 0.6 * np.abs(low(hiss("ash2", s), 5) * 30))
    put("entity.ashfang.storm", [room(wind * swell(s, 0.9, 1.8), 2, 0.3)], attenuation_distance=48)
    crack = [(0, high(hiss("crack", 0.25), 500) * np.exp(-t(0.25) * 26) * 1.6), (0, np.sin(2 * np.pi * np.cumsum(curve(1.2, (0, 90), (1, 28))) / SR) * np.exp(-t(1.2) * 4))]
    r = rng("shards")
    for i in range(22):
        at = 0.08 + 1.2 * r.random() ** 1.6
        crack.append((at, band(hiss(f"sh{i}", 0.06), 700 + 1800 * r.random(), 4200 + 2500 * r.random()) * np.exp(-t(0.06) * 70) * (0.8 - 0.4 * at)))
    put("entity.ashfang.horn_crack", [room(mix(1.6, *crack), 1.8, 0.3)], attenuation_distance=48)

    far = lambda name, a, b: low(roar(name, 3.0, a, b, ((180, 1), (380, 0.6)), 0.5), 520)
    put("ambient.distant_roar", [echo(far("far1", 96, 44), 0.7, 3), echo(far("far2", 120, 58), 0.9, 2), echo(low(song(1), 700), 0.8, 2)], volume=0.7)

    def stones(k):
        r = rng(f"stones{k}")
        parts = [(0.3 * i + 0.25 * r.random(), band(hiss(f"st{k}{i}", 0.09), 300 + 500 * r.random(), 2200) * np.exp(-t(0.09) * 60) * (1 - 0.1 * i)) for i in range(3 + k * 2)]
        drops = [(0.4 + 2 * r.random(), np.sin(2 * np.pi * np.cumsum(curve(0.12, (0, 900 + 600 * r.random()), (1, 1700))) / SR) * np.exp(-t(0.12) * 34) * 0.4) for _ in range(3)]
        return room(echo(mix(2.6, *parts, *drops), 0.62, 3, 0.5), 3, 0.5, 2600)
    put("ambient.chasm_echo", [stones(k) for k in range(3)], volume=0.7)

    s = 22
    drone = sum(np.sin(2 * np.pi * f * t(s) + p) * (0.55 + 0.45 * np.sin(2 * np.pi * k / s * t(s) + p)) for f, k, p in ((41, 2, 0), (55, 3, 1), (61.5, 1, 2), (82, 4, 3), (110, 3, 4)))
    lap = band(hiss("lap", s), 160, 700)
    lap *= 0.12 * (1 + np.sin(2 * np.pi * 3 / s * t(s))) ** 2
    loop = drone * 0.3 + lap * 0.8
    n = int(1.5 * SR)
    # Ends where it began, so that it can go round for ever.
    head = loop[:n] * np.linspace(0, 1, n) + loop[-n:] * np.linspace(1, 0, n)
    write("ambient/sea_drone", np.concatenate([head, loop[n:-n]]), 0.5)
    made["ambient.sea_drone"] = [{"name": "lostworld:ambient/sea_drone", "volume": 0.5, "stream": True}]

    def rustle(k):
        s = 1.8
        x = band(hiss(f"rus{k}", s), 1800, 7000) * np.clip(low(hiss(f"rus2{k}", s), 6) * 40, 0, 2)
        pops = [(0.2 + 1.4 * rng(f"pop{k}{i}").random(), np.sin(2 * np.pi * np.cumsum(curve(0.09, (0, 300), (1, 760))) / SR) * np.exp(-t(0.09) * 40)) for i in range(4)]
        return room(x * swell(s, 0.3, 0.8) * 0.5 + mix(s, *pops) * 0.4, 1.4, 0.35)
    put("ambient.spore_rustle", [rustle(k) for k in range(3)], volume=0.6)

    def moan(k):
        s = 5.0
        f = curve(s, (0, 150 + 20 * k), (0.4, 214 - 30 * k), (0.8, 170), (1, 140))
        x = sum(band(hiss(f"mo{k}{j}", s), 100 * j + 60, 100 * j + 120) for j in (1, 2, 4)) * 1.4
        x += 0.5 * np.sin(2 * np.pi * np.cumsum(f) / SR) * (0.6 + low(hiss(f"mo3{k}", s), 3) * 20)
        return room(x * swell(s, 1.6, 2.2), 3, 0.5, 1800)
    put("ambient.bone_wind", [moan(k) for k in range(2)], volume=0.6)
    return made


# ---- music -----------------------------------------------------------------------------------------------------
# Few notes and much silence: a felt piano, an old synthesiser slightly out of tune, long rooms. All tunes are the mod's own.

STEPS = {"C": 0, "D": 2, "E": 4, "F": 5, "G": 7, "A": 9, "B": 11}


def key(name):
    """C#4 or Eb3 as a number, middle C being 60."""
    return STEPS[name[0]] + name.count("#") - name[1:].count("b") + 12 * int(name[-1]) + 12


def note(n):
    return 440 * 2 ** ((n - 69) / 12)


def piano(n, sec=7.0, hard=0.4, seed=0):
    """Two strings a hair apart under a felt hammer. The harder the stroke, the more overtones."""
    f = note(n)
    x = t(sec)
    stiff = 0.00022 * 2 ** ((n - 60) / 14)
    fall = 0.42 * 2 ** ((n - 60) / 17)
    out = np.zeros(len(x))
    for k in range(1, 13):
        g = f * k * math.sqrt(1 + stiff * k * k)
        if g > 9000:
            break
        loud = k ** -0.9 * math.exp(-(k - 1) * (1.05 - 0.75 * hard) * 2 ** ((n - 60) / 30))
        ring = 0.72 * np.exp(-x * fall * (1 + 0.55 * k) * 1.7) + 0.28 * np.exp(-x * fall * (0.5 + 0.2 * k))
        out += loud * ring * (np.sin(2 * np.pi * g * 0.99978 * x + k) + np.sin(2 * np.pi * g * 1.00024 * x + k + 0.4)) / 2
    knock = low(hiss(f"felt{seed % 5}", 0.09), 380) * np.exp(-t(0.09) * 55)
    out[:len(knock)] += knock * (0.35 + 0.5 * hard)
    out *= np.clip(x / 0.007, 0, 1) ** 0.7
    out[-4000:] *= np.linspace(1, 0, 4000)
    return out


def tape(n, sec, bright=700, seed=0, attack=2.6):
    """A warm synthesiser on worn tape: three saws that drift apart, almost everything above the voice cut away."""
    f = note(n)
    x = t(sec)
    out = np.zeros(len(x))
    for j, off in enumerate((-0.0035, 0.0006, 0.0041)):
        drift = 1 + off + 0.0011 * np.sin(2 * np.pi * (0.13 + 0.07 * j) * x + seed * 1.9 + j * 2.1)
        ph = np.cumsum(f * drift) / SR + 0.31 * j
        out += sum(np.sin(2 * np.pi * ph * k) / k for k in range(1, 8) if f * k < 5000)
    out = low(out, bright)
    return out * swell(sec, min(attack, sec * 0.45), sec * 0.45, 1.3) / 3


def glass(n, sec=5):
    """A small bell heard through a wall."""
    f = note(n)
    x = t(sec)
    return sum(a * np.sin(2 * np.pi * f * k * x) * np.exp(-x * d) for k, a, d in ((1, 1, 1.0), (2.0, 0.22, 1.9), (3.01, 0.10, 3.2), (5.4, 0.05, 6))) * np.clip(x / 0.004, 0, 1)


def thumb(n, sec=2.2):
    """A tine of metal over a hollow box."""
    f = note(n)
    x = t(sec)
    return sum(a * np.sin(2 * np.pi * f * k * x) * np.exp(-x * d) for k, a, d in ((1, 1, 2.4), (2.02, 0.12, 5), (5.8, 0.10, 16))) * np.clip(x / 0.003, 0, 1)


def drum(f=58, sec=0.9, hard=0.4):
    x = t(sec)
    return np.sin(2 * np.pi * np.cumsum(f * (1 + 1.3 * np.exp(-x * 34))) / SR) * np.exp(-x * 5.5) + hard * band(hiss(f"skin{f}", sec), 120, 1400) * np.exp(-x * 34) * 1.4


class Score:
    def __init__(self, beats, name, beat):
        self.beat, self.r = beat, rng(name)
        self.sec = beats * beat
        self.left, self.right = np.zeros(int((self.sec + 9) * SR)), np.zeros(int((self.sec + 9) * SR))

    def add(self, at, wave, gain=1.0, pan=0.0):
        """at: seconds"""
        a = int(max(0, at) * SR)
        b = min(len(self.left), a + len(wave))
        if b > a:
            self.left[a:b] += wave[:b - a] * gain * math.cos((pan + 1) * math.pi / 4)
            self.right[a:b] += wave[:b - a] * gain * math.sin((pan + 1) * math.pi / 4)

    def play(self, start, text, gain=0.3, hard=0.4, voice=piano, sec=7.0, loose=0.03, up=0):
        """Notes in a row from this beat on, "E4+B4:2" being two of them held for two beats and "-:1" a rest. A trailing ! or ? makes one louder or softer."""
        at = start
        for word in text.split():
            accent = 1.25 if "!" in word else 0.65 if "?" in word else 1
            names, _, length = word.replace("!", "").replace("?", "").partition(":")
            if names != "-":
                for i, name in enumerate(names.split("+")):
                    n = key(name) + up
                    # Nobody plays like a clock, and chords are rolled a little.
                    late = loose * (self.r.random() - 0.4) + 0.018 * i
                    touch = accent * (0.86 + 0.28 * self.r.random())
                    wave = voice(n, sec, min(1, hard * touch), int(self.r.integers(0, 99))) if voice is piano else voice(n, sec)
                    self.add(at * self.beat + late, wave, gain * touch, max(-0.5, min(0.5, (n - 62) / 45)))
            at += float(length or 1)
        return at

    def hold(self, start, beats, names, gain=0.07, bright=700, attack=2.6):
        """A chord of the synthesiser, breathing into the next one."""
        notes = names.split()
        for i, name in enumerate(notes):
            self.add(start * self.beat, tape(key(name), beats * self.beat + 3.5, bright, i + start, attack), gain, (i / max(1, len(notes) - 1) - 0.5) * 0.9)

    def save(self, name, wet=0.4, dark=3500, hall=3.6, peak=0.6, top=7500, wow=0.0011, loop=False, quality=3):
        both = np.stack([room(side, hall, wet, dark, f"hall{k}")[:len(side)] for k, side in enumerate((self.left, self.right))], 1)
        both = np.stack([high(low(both[:, k], top), 32) for k in range(2)], 1)
        if wow:
            # The tape runs a little unevenly.
            x = np.arange(len(both)) / SR
            read = np.arange(len(both)) + SR * wow * (np.sin(2 * np.pi * 0.41 * x) / 0.41 + 0.4 * np.sin(2 * np.pi * 1.13 * x + 1) / 1.13) / (2 * np.pi)
            both = np.stack([np.interp(read, np.arange(len(both)), both[:, k]) for k in range(2)], 1)
        if loop:
            n = int(self.sec * SR)
            body = both[:n].copy()
            body[:len(both) - n] += both[n:]
            both = body
        else:
            n = int(5 * SR)
            both[-n:] *= np.linspace(1, 0, n)[:, None] ** 1.5
        # Loud strokes are rounded off, never cut.
        both = np.tanh(both / (np.quantile(np.abs(both), 0.9995) + 1e-9) * 0.9)
        write(f"music/{name}", both, peak, quality)


def music():
    # Jungle, morning: D major that never quite settles. The left hand walks, the right one answers when it feels like it.
    s = Score(148, "jungle", 0.86)
    left = ["D2:1 A2:1 F#3:2 -:4", "B1:1 F#2:1 D3:2 -:4", "G1:1 D2:1 B2:2 -:4", "A1:1 E2:1 B2:2 -:4"]
    for i in range(16):
        s.play(4 + i * 8, left[i % 4] if i != 11 else "G1:1 D2:1 A2:2 -:4", 0.30, 0.3)
    s.play(12, "-:4 F#4:1.5 A4:0.5 E4:4 -:6 D4:1 E4:3", 0.26, 0.42)
    s.play(36, "F#4:1.5 A4:0.5 C#5:4 -:2 B4:1 A4:1 F#4:5 -:3 E4:1 D4:1 E4:4 -:4", 0.27, 0.45)
    s.play(68, "A4+D5:3 C#5:1 A4:4 -:1 F#4:1 A4:1 B4:5 -:2 D5:1.5 B4:0.5 A4:5 -:1 F#4:1 E4:5", 0.27, 0.5)
    s.play(100, "F#5:2? E5:1? C#5:5? -:2 A4:1 F#4:1 E4:4 -:2 F#4:1.5 A4:0.5 E4:4 -:4 D4+A4:6", 0.24, 0.4)
    for i in range(4, 15):
        s.hold(4 + i * 8, 8, ("D3 A3 C#4 F#4", "B2 F#3 A3 D4", "G2 D3 F#3 B3", "A2 E3 G3 D4")[i % 4], 0.050 if i < 8 else 0.066, 620)
    s.play(132, "D2+A2:2 F#3:2 E4:4 -:2 D3+A3+E4:6?", 0.25, 0.3)
    s.save("jungle", 0.42, 3200)

    # Jungle, afternoon: a slow waltz in F with a tine over it.
    s = Score(150, "jungle2", 0.74)
    bass = ["F2:1 C3+A3:2", "F2:1 C3+E3:2", "D2:1 A2+F3:2", "D2:1 A2+C3:2", "Bb1:1 F2+D3:2", "Bb1:1 F2+A2:2", "C2:1 G2+D3:2", "C2:1 G2+Bb2:2"]
    for i in range(44):
        if i < 40 or i % 2 == 0:
            s.play(3 + i * 3, bass[i % 8], 0.24, 0.26)
    s.play(15, "-:12 A4:2 G4:1 C5:6 -:3 F4:2 E4:1 A4:3 G4:6", 0.25, 0.42)
    s.play(51, "C5:2 A4:1 E5:3 D5:3 -:3 F4:1 A4:1 C5:1 D5:3 C5:3 A4:3 G4:6", 0.25, 0.45)
    s.play(75, "A4:1 C5:1 E5:1 G4:3 -:3 F4:1 A4:1 C5:1 E4:3 -:3 D4:1 F4:1 A4:1 C4:6 -:3 G4:2 F4:1 G4:6", 0.17, 0.4, thumb, 2.4)
    s.play(99, "C5:2 A4:1 G4:6 -:3 F4:2 E4:1 C4:6 -:3 A4+C5:3? G4:6?", 0.24, 0.36)
    for i in range(3, 11):
        s.hold(3 + i * 12, 12, ("F3 C4 E4 A4", "Bb2 F3 A3 D4")[i % 2], 0.045, 580)
    s.save("jungle2", 0.42, 3000)

    # Chasm: single strokes over a floor that is hardly there.
    s = Score(66, "chasm", 1.9)
    for i, (at, chord) in enumerate(((0, "A1 E2"), (11, "F1 C2"), (22, "D1 A1 E2"), (33, "E1 B1"), (44, "A1 E2"), (54, "F1 C2 G2"))):
        s.hold(at, 11, chord, 0.17, 300, 5)
        s.hold(at + 4, 7, ("C4 E4", "A3 E4", "F3 C4", "B3 D4", "G3 C4", "E3 A3")[i], 0.035, 640, 4)
    s.play(3, "E4:4 B3:7 C4:1 A3:6 -:3 E4:1.5 F4:0.5 C4:8 -:4 B3:1 D4:7 -:3 E4:4 G4:2? E4:5 C4:1 A3:5", 0.30, 0.3, sec=9)
    s.play(3, "A2:11 F2:11 D2:11 E2:11 A2:11 F2:8", 0.26, 0.25, sec=9)
    for at in (9, 20.5, 29, 41, 51):
        s.add(at * s.beat, piano(key("E5"), 6, 0.3)[::-1] * 0.8, 0.05, 0.5)
    s.save("chasm", 0.62, 2400, 5.5)

    # Fire: something huge turns over in its sleep, and somebody plays a broken piano upstairs.
    s = Score(56, "fire", 2.1)
    for i, chord in enumerate(("D1 A1 D2", "D1 Ab1 D2", "Bb0 F1 Db2", "C1 G1 Eb2", "D1 A1 D2", "D1 Ab1 F2", "A0 E1 C2")):
        s.hold(i * 8, 8, chord, 0.20, 340, 5)
        groan = curve(7, (0, note(key("D2"))), (0.4, note(key("Eb2"))), (1, note(key("C#2"))))
        s.add((i * 8 + 3) * s.beat, low(np.tanh(3 * np.sin(2 * np.pi * np.cumsum(groan) / SR)), 260) * swell(7, 3, 3.4), 0.07, 0.6 - 0.2 * i)
        s.add(i * 8 * s.beat, drum(38, 2.4, 0.08), 0.26)
        s.add((i * 8 + 4.5) * s.beat, drum(34, 2.4, 0.05), 0.16)
    s.play(6, "F4:1 E4:1 D4:5 -:3 Ab4:1 F4:1 D4:6 -:2 Db4:1 F4:5 -:3 Eb4:1 D4:1 G3:6 -:2 F4:1 A4:1 E4:6 D4:4", 0.20, 0.36, sec=8)
    s.play(6.06, "F4:1 E4:1 D4:5 -:3 Ab4:1 F4:1 D4:6 -:2 Db4:1 F4:5 -:3 Eb4:1 D4:1 G3:6", 0.05, 0.6, sec=5, up=-0.35)
    s.save("fire", 0.5, 1900, 5, wow=0.0024)

    # Glacier: high keys, cold hands, and a chord that keeps the door open.
    s = Score(120, "glacier", 0.98)
    for i in range(14):
        s.play(2 + i * 8, ("A2:1 E3:1 B3:6", "F2:1 C3:1 A3:6", "C3:1 G3:1 E4:6", "G2:1 D3:1 B3:6")[i % 4], 0.22, 0.24)
        if i > 1:
            s.hold(2 + i * 8, 8, ("A3 E4 G4 B4", "F3 C4 E4 A4", "C4 E4 G4 B4", "G3 D4 A4")[i % 4], 0.040, 1000)
    s.play(10, "-:2 E5:1 G5:1 B4:4 -:3 E5:1 D5:4 -:4 B4:1 C5:1 G4:6 -:2 A4:1 B4:5", 0.22, 0.44)
    s.play(50, "E5:2 B5:1 A5:1 E5:4 -:2 C5:1 E5:1 G5:4 -:1 F#5:1 G5:1 D5:5 -:3 B4:1 D5:4", 0.21, 0.46)
    s.play(84, "G5:3? E5:1? B4:4? -:4 A4:1 C5:3 -:4 G4:1 B4:1 E5:6? -:2 D5:6?", 0.20, 0.36)
    for at, n in ((23, "B6"), (31, "E6"), (45, "G6"), (59, "E6"), (66, "B5"), (75, "D6"), (82, "G6"), (95, "E6"), (106, "B6")):
        s.add(at * s.beat, glass(key(n), 5), 0.028, s.r.random() - 0.5)
    s.save("glacier", 0.55, 5200, 4.6, top=9000)

    # The sea: slow rolling fifths, the tide coming in and going out over them.
    s = Score(156, "sea", 0.72)
    roll = ["D2:1 A2:1 E3:1 F3:1 A3:1 E3:1", "D2:1 A2:1 E3:1 F3:1 C4:1 F3:1", "Bb1:1 F2:1 C3:1 D3:1 A3:1 D3:1", "Bb1:1 F2:1 C3:1 D3:1 F3:1 C3:1",
            "G1:1 D2:1 A2:1 Bb2:1 F3:1 D3:1", "G1:1 D2:1 A2:1 Bb2:1 D3:1 A2:1", "A1:1 E2:1 B2:1 C3:1 G3:1 C3:1", "A1:1 E2:1 B2:1 C3:1 E3:1 B2:1"]
    for i in range(24):
        if i not in (8, 9, 17):
            s.play(i * 6, roll[i % 8], 0.19 + 0.04 * math.sin(i * 0.8), 0.24, loose=0.04)
    s.play(24, "-:3 A4:3 E4:6 -:3 F4:1 G4:2 D4:6 -:3 E4:2 C4:1 B3:6", 0.27, 0.4)
    s.play(60, "A4:2 C5:1 E5:6 -:3 D5:2 C5:1 A4:6 -:3 F4:1 A4:1 Bb4:1 A4:6 -:3 G4:2 E4:1 B4:6", 0.26, 0.44)
    s.play(108, "E5:3? C5:3? A4:6? -:3 F4:2 E4:1 D4:9 C4:3 E4:6?", 0.24, 0.34)
    for i in range(12):
        s.hold(i * 12, 12, ("D3 A3 C4 E4", "Bb2 F3 A3 D4", "G2 D3 F3 Bb3", "A2 E3 G3 C4")[i % 4], 0.055 if i > 1 else 0.035, 480 + 60 * (i % 3), 3.4)
    for at, n in ((20, "A5"), (44, "E5"), (56, "C6"), (83, "A5"), (104, "E6"), (126, "D5"), (140, "A5")):
        for k in range(3):
            s.add((at + k * 1.5) * s.beat, glass(key(n), 4), 0.035 * 0.5 ** k, 0.5 - 0.5 * k)
    s.play(144, "D2+A2:3 E3:1 F3:1 A3:6?", 0.24, 0.26)
    s.save("sea", 0.55, 2600, 5)

    # Thicket: a music box that has forgotten how it goes on.
    s = Score(96, "thicket", 1.08)
    for i, chord in enumerate(("B1 F#2", "C2 G2", "A1 E2", "Bb1 F2", "B1 F#2", "G1 D2 Bb2")):
        s.hold(i * 16, 16, chord, 0.15, 320, 5)
        s.hold(i * 16 + 6, 9, ("D4 F#4", "E4 F4", "C4 E4", "D4 Eb4", "D4 A4", "F4 Bb4")[i], 0.028, 900, 4)
    s.play(4, "B4:1 F#4:1 D5:2 C#5:4 -:7 B4:1 G4:1 E5:2 Eb5:4 -:8", 0.17, 0.4, thumb, 2.6)
    s.play(36, "A4:1 E4:1 C5:2 B4:4 -:3 C5:0.5 B4:0.5 F4:4 -:4 Bb4:1 F4:1 D5:2 Db5:5", 0.17, 0.4, thumb, 2.6)
    s.play(68, "B4:1.2 F#4:1.4 D5:2.4 C#5:5 -:6 Bb4:1.5 G4:1.8 D5:6", 0.15, 0.4, thumb, 2.6)
    s.play(12, "F#3:2 D3:10 -:4 G3:2 E3:12 -:2 E3:2 C3:12 -:3 F3:1 D3:12 F#3:2 D3:12", 0.22, 0.26, sec=8)
    s.save("thicket", 0.58, 2300, 4.8, wow=0.0026)

    # Boss: the same piano, now afraid. A low pulse, soft drums, and a tune that climbs and is thrown back. Goes round without a seam.
    s = Score(192, "boss", 0.44)
    roots = ("D", "D", "Bb", "C", "D", "F", "G", "A", "D", "Bb", "Eb", "A")
    for i, root in enumerate(roots):
        at = i * 16
        minor = {"D": "D3 A3 F4", "Bb": "Bb2 F3 D4", "C": "C3 G3 Eb4", "F": "F3 C4 Ab4", "G": "G2 D3 Bb3", "A": "A2 E3 C#4", "Eb": "Eb3 Bb3 G4"}[root]
        s.hold(at, 16, minor, 0.075, 900, 1.2)
        low_ = key(root + "2") - (12 if root in ("G", "A", "Bb") else 0)
        for j in range(32):
            n = low_ + (0, 0, 12, 0, 7, 0, 12, 3)[j % 8]
            x = t(0.42)
            pulse = low(sum(np.sin(2 * np.pi * note(n) * k * x) / k for k in range(1, 7)), 420 + 260 * math.sin(math.pi * j / 32)) * np.exp(-x * 7) * np.clip(x / 0.004, 0, 1)
            s.add((at + j * 0.5) * s.beat, pulse, 0.17 if j % 4 else 0.23, 0.25 if j % 2 else -0.25)
        for j, c in enumerate("X..x..X...X.x..." if i % 4 else "X.....X...X....."):
            if c != ".":
                s.add((at + j) * s.beat, drum(46 if c == "X" else 64, 1.0, 0.35), 0.40 if c == "X" else 0.2, 0 if c == "X" else 0.3)
        for j in range(4, 16, 4):
            s.add((at + j) * s.beat, band(hiss(f"brush{j}", 0.25), 1500, 5000) * np.exp(-t(0.25) * 22), 0.05, -0.35)
    for i, words in enumerate(("", "A4:2 F4:1 E4:1 D4:4 -:8", "D5:2 Bb4:1 A4:1 F4:4 -:8", "G4:1 Eb4:1 C5:2 G4:4 -:8", "D5!:1 A4:1 F5:2 E5:4 D5:2 A4:2 F4:4", "Ab4:1 C5:1 F5!:2 Eb5:4 C5:2 Ab4:6", "Bb4:1 D5:1 G5!:2 F5:4 D5:2 Bb4:6",
                               "C#5:2 E5:2 A5!:4 G5:2 E5:2 C#5:4", "", "D4:2 F4:2 Bb4:4 A4:8?", "G4:2 Bb4:2 Eb5:4 D5:8?", "C#5:2 A4:2 E4:4 -:8")):
        if words:
            s.play(i * 16, words, 0.27, 0.62, loose=0.012)
            if i in (4, 5, 6, 7):
                s.play(i * 16, words, 0.16, 0.5, loose=0.012, up=-12)
    s.save("boss", 0.26, 3600, 2.4, 0.75, wow=0, loop=True)

    out = {}
    for n, v in (("jungle", 0.6), ("chasm", 0.65), ("fire", 0.6), ("glacier", 0.6), ("sea", 0.6), ("thicket", 0.6), ("boss", 0.7)):
        out[f"music.{n}"] = [{"name": f"lostworld:music/{m}", "stream": True, "volume": v} for m in ((n, "jungle2") if n == "jungle" else (n,))]
    return out


TITLES = {"entity.harker.click": ("Something clicks", "Кто-то щёлкает"), "entity.harker.scream": ("Harker screams", "Слухач кричит"), "entity.harker.hurt": ("Harker hurts", "Слухач ранен"),
          "entity.plesiosaur.song": ("Plesiosaur sings", "Плезиозавр поёт"), "entity.plesiosaur.hurt": ("Plesiosaur hurts", "Плезиозавр ранен"), "entity.mosasaur.call": ("Something calls from the deep", "Кто-то зовёт из глубины"),
          "entity.mosasaur.roar": ("Deep Maw roars", "Глубинная Пасть ревёт"), "entity.giant.step": ("The ground trembles", "Земля дрожит"), "entity.alpha.roar": ("Alpha roars", "Альфа ревёт"), "item.lure.horn": ("Beast horn sounds", "Трубит манок"),
          "block.trap.snap": ("Trap snaps shut", "Капкан захлопнулся"), "entity.ashfang.storm": ("Ash storm howls", "Воет пепельная буря"), "entity.ashfang.horn_crack": ("Stone horn cracks", "Каменный рог трескается"),
          "ambient.distant_roar": ("Distant roar", "Далёкий рёв"), "entity.plesiosaur.choir": ("Plesiosaurs sing together", "Плезиозавры поют хором"), "entity.giant_squid.call": ("Something stirs in the Abyss", "Что-то шевелится в Бездне"),
          "entity.giant_squid.grab": ("Tentacles seize", "Щупальца хватают"), "block.seal.open": ("A seal crumbles", "Печать рассыпается"), "ambient.pressure": ("The deep groans", "Глубина стонет")}


def run():
    # The waves change only together with this file: skip the slow part when it has not been touched.
    import hashlib
    mark = hashlib.sha1(open(__file__, "rb").read()).hexdigest()
    note_path = os.path.join(os.path.dirname(os.path.abspath(__file__)), ".sounds")
    if os.path.exists(note_path) and open(note_path).read() == mark and os.path.exists(f"{ASSETS}/sounds.json"):
        return
    events = {**effects(), **music()}
    dump(f"{ASSETS}/sounds.json", {k: {**({"subtitle": f"subtitles.lostworld.{k}"} if k in TITLES else {}), "sounds": v} for k, v in events.items()})
    open(note_path, "w").write(mark)


if __name__ == "__main__":
    run()
