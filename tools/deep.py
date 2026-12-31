"""The waters below the Abyss: rift, smokers, sunken ships, domes of air, the shell drawn by beasts and the Leviathan. Lists are merged by add(), files written by run()."""
import math
import numpy as np
import content, depths
from content import E, L, M, R, T, entry, pool
from expedition import scaled
from generate_assets import ASSETS, DATA, blockstate, block_texture, dump, model, noise, ramp, rng, save
from tides import shape, tone

BEASTS = ("helicoprion", "basilosaurus", "anomalocaris")
SOLID = ("rift_stone", "rift_rune", "vent_rock", "orichalcum_ore", "orichalcum_block", "wreck_planks", "ghost_lantern", "leviathan_lamp")
GOLD = [(86, 44, 26), (140, 74, 36), (190, 112, 48), (226, 156, 72), (248, 204, 122), (255, 238, 184)]


def blocks():
    # Stone of the ring: tiles of black glass with a green sheen.
    v = noise("riftstone", 16, 16, 4) * 0.6 + noise("riftstone2", 16, 16, 2) * 0.4
    px = ramp(v, [(16, 20, 26), (22, 28, 36), (28, 37, 46), (36, 48, 58)])
    for y in range(16):
        for x in range(16):
            if y % 8 == 7 or (x + (4 if y < 8 else 0)) % 8 == 7:
                px[y, x] = (9, 11, 15)
            elif y % 8 == 0 or (x + (4 if y < 8 else 0)) % 8 == 0:
                px[y, x] = px[y, x] * 1.25 + (4, 10, 12)
    block_texture("rift_stone", px)
    rune = px.copy()
    for y in range(16):
        for x in range(16):
            d, a = math.hypot(x - 7.5, y - 7.5), math.atan2(y - 7.5, x - 7.5)
            spiral = (d / 2.4 - a / (2 * math.pi)) % 1
            if d < 6.6 and spiral < 0.36:
                rune[y, x] = (150, 255, 236) if spiral < 0.2 else (54, 176, 176)
            elif d < 6.6:
                rune[y, x] = (12, 34, 42)
    block_texture("rift_rune", rune)

    # Mineral crust: layer on layer in ochre, rust and black.
    px = np.zeros((16, 16, 3))
    n, fine = noise("ventrock", 16, 16, 4), noise("ventrock2", 16, 16, 2)
    crust = [(52, 36, 34), (92, 54, 38), (136, 80, 44), (176, 114, 56), (206, 156, 84), (224, 192, 128)]
    for y in range(16):
        for x in range(16):
            px[y, x] = tone(crust, 0.5 + 0.28 * math.sin((y + 3 * n[y, x]) * math.pi / 4) + 0.5 * (fine[y, x] - 0.5))
    block_texture("vent_rock", px)
    ore = px * 0.82
    r = rng("orichalcumore")
    for cx, cy, size in ((4, 3, 2.1), (11, 5, 2.5), (6, 10, 2.4), (13, 12, 1.8), (2, 14, 1.3)):
        for y in range(16):
            for x in range(16):
                d = math.hypot((x - cx) * 0.9, y - cy) + 0.7 * (r.random() - 0.5)
                if d < size:
                    ore[y, x] = tone(GOLD, 0.95 - d / size * 0.5 - (x - cx + y - cy) * 0.05)
                elif d < size + 1:
                    ore[y, x] = (48, 28, 26)
    block_texture("orichalcum_ore", ore)

    # Red gold, beaten smooth, with a rim.
    n = noise("orichalcumblock", 16, 16, 8)
    px = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            rim = min(x, y, 15 - x, 15 - y)
            v = 0.6 + 0.3 * (n[y, x] - 0.5) - (x + y - 15) * 0.012 + 0.1 * (int((x + y) / 3) % 2)
            px[y, x] = tone(GOLD, 0.92 if rim == 0 and x + y < 15 else 0.2 if rim == 0 else 0.42 if rim == 1 and x + y > 15 else v)
    for x, y in ((2, 2), (13, 2), (2, 13), (13, 13)):
        px[y, x] = GOLD[5]
    block_texture("orichalcum_block", px)

    # Planks that have lain under water for a thousand years.
    wood = [(38, 42, 36), (54, 58, 46), (72, 72, 54), (90, 86, 62), (106, 98, 70)]
    grain = noise("wreckplanks", 16, 16, 2)
    px = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            board = y // 4
            v = 0.42 + 0.1 * (board * 7 % 3) + 0.5 * (grain[y, (x // 3 * 3 + board * 5) % 16] - 0.5) + 0.1 * math.sin(x * 0.7 + board * 2)
            px[y, x] = tone(wood, v)
            if y % 4 == 3 or x == (board * 7 + 3) % 16:
                px[y, x] = (24, 27, 25)
    for x, y in ((1, 1), (5, 6), (12, 9), (9, 13), (14, 2), (6, 5), (2, 9)):
        px[y, x] = (92, 118, 84)
        px[y, (x + 1) % 16] = (66, 92, 68)
    for x, y in ((10, 2), (4, 10), (13, 14)):
        px[y, x] = (196, 190, 170)
    block_texture("wreck_planks", px)

    # A lantern in which something still burns.
    n = noise("ghostlantern", 16, 16, 4)
    px = np.zeros((16, 16, 3))
    for y in range(16):
        for x in range(16):
            frame = x in (0, 15, 7, 8) or y in (0, 15)
            d = math.hypot((x - 7.5) * 0.9, y - 9)
            glow = max(0, 1 - d / 9.5) + 0.35 * (n[y, x] - 0.5)
            px[y, x] = tone([(58, 44, 30), (92, 70, 42), (128, 100, 58)], 0.4 + 0.5 * (n[y, x] - 0.3)) if frame else ramp(np.array([[min(0.99, max(0, glow))]]), [(18, 84, 92), (34, 142, 142), (84, 206, 190), (168, 246, 220), (236, 255, 244)])[0, 0]
    block_texture("ghost_lantern", px)

    # Light of the whale's own oil behind a lattice of bone.
    n = noise("leviathanlamp", 16, 16, 4)
    px = ramp(np.clip(0.5 + 0.6 * (n - 0.4), 0, 0.99), [(96, 168, 206), (142, 206, 230), (190, 232, 244), (232, 250, 255)])
    for y in range(16):
        for x in range(16):
            rib = abs(((x + y) % 8) - 3.5) > 3 or abs(((x - y) % 8) - 3.5) > 3
            if x in (0, 15) or y in (0, 15):
                px[y, x] = (206, 192, 158) if (x + y) % 5 else (170, 152, 118)
            elif rib:
                px[y, x] = (224, 212, 180)
    block_texture("leviathan_lamp", px)

    for n in SOLID:
        model("block", n, {"parent": M + "block/cube_all", "textures": {"all": L + f"block/{n}"}})
        model("item", n, {"parent": L + f"block/{n}"})
        blockstate(n, {"variants": {"": [{"model": L + f"block/{n}"}] + ([{"model": L + f"block/{n}", "y": q} for q in (90, 180, 270)] if n == "vent_rock" else [])}})

    # The rift: night with a few drifting lights in it, animated.
    frames = []
    a, b = noise("riftgate", 16, 16, 8), noise("riftgate2", 16, 16, 4)
    for f in range(16):
        px = np.zeros((16, 16, 3))
        for y in range(16):
            for x in range(16):
                v = 0.5 * a[(y + f) % 16, x] + 0.5 * b[(y - f) % 16, (x + f) % 16]
                px[y, x] = np.array((2, 8, 18)) + np.array((10, 84, 96)) * max(0, v - 0.42) * 2.2
                if v > 0.8:
                    px[y, x] = (120, 240, 226)
        frames.append(px)
    block_texture("rift_gate", np.concatenate(frames), np.full((256, 16), 226.0))
    dump(f"{ASSETS}/textures/block/rift_gate.png.mcmeta", {"animation": {"frametime": 4, "interpolate": True}})
    model("block", "rift_gate", {"parent": M + "block/block", "textures": {"0": L + "block/rift_gate", "particle": L + "block/rift_gate"}, "elements": [
        {"from": [0, 0, 6], "to": [16, 16, 10], "faces": {s: {"texture": "#0", "uv": [0, 0, 16, 16]} for s in ("north", "south")}}]})
    blockstate("rift_gate", {"variants": {"": {"model": L + "block/rift_gate"}}})

    # Tube worms: white stalks with red plumes. Polyps: a stem with a glowing crown.
    for v in range(3):
        rgb, al = np.zeros((16, 16, 3)), np.zeros((16, 16))
        r = rng(f"tubeworms{v}")
        for x0 in (2, 5, 8, 11, 14):
            top = int(3 + r.random() * 8)
            for y in range(top, 16):
                sway = int(round(0.6 * math.sin(y * 0.5 + x0 + v)))
                for dx in (0, 1):
                    x = min(15, max(0, x0 + sway + dx - 1))
                    rgb[y, x], al[y, x] = (236, 226, 204) if dx == 0 else (176, 160, 142), 255
                    if y % 4 == 3:
                        rgb[y, x] = rgb[y, x] * 0.8
            for y in range(max(0, top - 3), top):
                for dx in range(-1, 3 if y < top - 1 else 2):
                    x = min(15, max(0, x0 + dx - 1))
                    if (x + y) % 3 or y == top - 1:
                        rgb[y, x], al[y, x] = ((232, 54, 50), (178, 26, 40), (255, 110, 84))[(x * 3 + y) % 3], 255
        block_texture(f"tube_worms_{v}", rgb, al)
        model("block", f"tube_worms_{v}", {"parent": M + "block/cross", "textures": {"cross": L + f"block/tube_worms_{v}"}})
        rgb, al = np.zeros((16, 16, 3)), np.zeros((16, 16))
        for k in range(3):
            x0, top = 3 + k * 4 + int(2 * r.random()), int(4 + r.random() * 6)
            for y in range(top, 16):
                x = min(15, x0 + int(round(0.7 * math.sin(y * 0.6 + k))))
                rgb[y, x], al[y, x] = (36, 108, 128) if y > top + 3 else (62, 160, 172), 255
            for y in range(top - 3, top + 2):
                for x in range(x0 - 2, x0 + 3):
                    d = math.hypot(x - x0, (y - top + 0.6) * 1.1)
                    if d < 2.4 and 0 <= x < 16 and y >= 0:
                        rgb[y, x], al[y, x] = (238, 255, 246) if d < 0.9 else (128, 246, 224) if d < 1.7 else (56, 184, 196), 255
        block_texture(f"glow_polyp_{v}", rgb, al)
        model("block", f"glow_polyp_{v}", {"parent": M + "block/cross", "textures": {"cross": L + f"block/glow_polyp_{v}"}})
    for n in ("tube_worms", "glow_polyp"):
        blockstate(n, {"variants": {"": [{"model": L + f"block/{n}_{v}"} for v in range(3)]}})
        model("item", n, {"parent": M + "item/generated", "textures": {"layer0": L + f"block/{n}_0"}})


def items():
    def lump(x, y):
        d = math.hypot(x * 0.9 + 0.6 * math.sin(y), y * 1.1) + 0.5 * math.sin(x * 2 + y)
        return tone(GOLD, 0.62 - (x + y) * 0.06 + 0.12 * math.sin(x * 1.7 - y)) if d < 5 else None
    shape("raw_orichalcum", lump, (52, 26, 22))

    def ingot(x, y):
        u, v = x + y * 0.5, y
        if -6.4 < u < 6.4 and -2.6 < v < 3.4:
            return tone(GOLD, 0.95 if v < -1.6 else 0.72 - v * 0.09 - (0.14 if u > 4.4 else 0) + (0.12 if int(u + 20) % 5 == 0 else 0))
        return None
    shape("orichalcum_ingot", ingot, (66, 32, 24))

    amber = [(104, 98, 92), (146, 140, 130), (186, 182, 170), (220, 218, 206), (244, 244, 236)]

    def ambergris(x, y):
        d = math.hypot(x * 0.85, y * 1.15 - 0.4) - 0.6 * math.cos(3 * math.atan2(y, x))
        if d > 5:
            return None
        return (120, 220, 226) if abs(math.sin(x * 1.1 + y * 0.6)) < 0.16 else tone(amber, 0.62 - (x + y) * 0.055)
    shape("ambergris", ambergris, (54, 50, 52))

    def sounder(x, y):
        d = math.hypot(x, y - 0.6)
        if y < -4.4:
            return tone(GOLD, 0.6 - x * 0.1) if abs(x) < 1.6 else None
        if d > 5.6:
            return None
        if d > 4.2:
            return tone(GOLD, 0.62 - (x + y) * 0.07)
        return (190, 255, 236) if d < 0.9 or abs(d - 2.4) < 0.4 and x > -0.5 and y < 1.4 else (28, 98, 104) if abs(d - 3.9) < 0.4 else (10, 44, 54)
    shape("echo_sounder", sounder, (40, 24, 22))

    def chariot(x, y):
        # A nautilus of red gold with a dome of glass, seen from the side.
        d, a = math.hypot(x - 1.6, y - 0.6), math.atan2(y - 0.6, x - 1.6)
        if math.hypot(x + 2.6, y + 1) < 3.2 and x < 0.6:
            return (226, 250, 255) if math.hypot(x + 3.6, y + 2) < 0.9 else (112, 196, 222)
        if d < 5.1:
            coil = (d / 2.2 - a / (2 * math.pi)) % 1
            return (96, 46, 28) if coil < 0.2 else tone(GOLD, 0.7 - (x + y) * 0.045)
        if y > 1.6 and y < 3.6 and -6.6 < x < 2:
            return tone(GOLD, 0.45)
        if abs(y - 2.4) < 0.7 and x < -6:
            return (196, 178, 140)
        return None
    shape("tide_chariot", chariot, (46, 24, 22))

    def spear(x, y):
        u, v = (x - y) / math.sqrt(2), (x + y) / math.sqrt(2)
        if -9.6 < u < 2.8 and abs(v) < 0.8:
            return tone([(40, 62, 70), (62, 92, 98), (92, 128, 130)], 0.6 - v * 0.3) if int(u + 20) % 4 else (212, 160, 80)
        if 2.4 <= u < 9.4:
            w = 2.7 * math.sin(min(1, (u - 2.4) / 2.4) * math.pi / 2) * (1 - max(0, u - 4.6) / 5)
            if abs(v) < w:
                return (255, 238, 184) if abs(v) < 0.45 else tone(GOLD, 0.62 - v * 0.16)
        if 1.2 <= u < 3 and 1.2 < abs(v) < 2.9 and abs(abs(v) - 1.2 - (3 - u) * 0.9) < 0.9:
            return GOLD[3]
        return None
    shape("current_spear", spear, (30, 22, 26))

    pearl = [(70, 96, 128), (108, 142, 172), (158, 190, 208), (206, 228, 234), (244, 252, 250)]

    def shell(x, y):
        d, a = math.hypot(x + 0.6, y + 0.4), math.atan2(y + 0.4, x + 0.6)
        if d > 5.4 + 0.9 * a / math.pi:
            return None
        coil = (d / 2.6 - a / (2 * math.pi)) % 1
        return (30, 52, 84) if coil < 0.16 else (130, 255, 232) if abs(coil - 0.55) < 0.07 else tone(pearl, 0.55 + 0.2 * math.sin(a * 9) - (x + y) * 0.04)
    shape("song_shell", shell, (24, 34, 58))
    for n in ("raw_orichalcum", "orichalcum_ingot", "ambergris", "echo_sounder", "tide_chariot", "song_shell"):
        model("item", n, {"parent": M + "item/generated", "textures": {"layer0": L + f"item/{n}"}})
    model("item", "current_spear", {"parent": M + "item/handheld", "textures": {"layer0": L + "item/current_spear"}, "display": {
        "thirdperson_righthand": {"rotation": [0, -90, 55], "translation": [0, 6, 1], "scale": [1.3, 1.3, 0.85]}, "thirdperson_lefthand": {"rotation": [0, 90, -55], "translation": [0, 6, 1], "scale": [1.3, 1.3, 0.85]}}})


def chariot():
    """A nautilus shell on runners with a dome of glass in front."""
    cream, flame = [(176, 150, 128), (214, 192, 164), (238, 222, 196), (252, 244, 226)], [(98, 36, 26), (146, 58, 34), (188, 88, 46)]
    n, m = noise("shellflame", 16, 16, 4), noise("shellflame2", 16, 16, 2)
    px, coil, alpha = np.zeros((16, 16, 3)), np.zeros((16, 16, 3)), np.zeros((16, 16))
    for y in range(16):
        for x in range(16):
            # Tongues of rust run over the cream, as on a living nautilus.
            tongue = math.sin((x + 2.2 * math.sin(y * math.pi / 8)) * math.pi / 4) + 0.9 * (n[y, x] - 0.5)
            px[y, x] = tone(flame, 0.3 + 0.6 * m[y, x]) if tongue > 0.42 else tone(cream, 0.55 + 0.7 * (m[y, x] - 0.5))
            d, a = math.hypot(x - 7.5, y - 7.5), math.atan2(y - 7.5, x - 7.5)
            if d < 8.2:
                turn = (math.log(max(d, 0.8)) / 0.95 - a / (2 * math.pi)) % 1
                ray = math.sin(a * 11 + d * 0.8)
                coil[y, x] = (92, 40, 30) if turn < 0.13 else tone(flame, 0.75) if ray > 0.45 and d > 3 else tone(cream, 1.05 - turn * 0.6)
                alpha[y, x] = 255
    block_texture("shell_flame", px)
    block_texture("shell_coil", coil, alpha)
    tex = {"0": L + "block/orichalcum_block", "1": L + "block/shell_flame", "7": L + "block/shell_coil", "2": M + "block/dark_prismarine", "3": L + "block/ghost_lantern", "4": M + "block/light_blue_stained_glass", "5": M + "block/cyan_wool", "6": M + "block/stripped_spruce_log", "particle": L + "block/orichalcum_block"}
    c, out = 1.15, []
    put = lambda a, b, t="#0": out.append(scaled(a, b, t))
    def both(x0, x1, y0, y1, z0, z1, t="#0"):
        for s in (-1, 1):
            put((min(s * x0, s * x1), y0, z0), (max(s * x0, s * x1), y1, z1), t)
    # The hull, a boat in steps: pearl below, gold along the edges.
    put((-0.92, 0.5, -0.8), (0.92, 0.62, 0.95), "#2")
    put((-0.72, 0.28, -0.75), (0.72, 0.5, 0.8), "#1")
    put((-0.46, 0.14, -0.6), (0.46, 0.28, 0.6), "#1")
    both(0.9, 1.06, 0.5, 1.02, -0.8, 0.86, "#1")
    both(0.86, 1.12, 1.02, 1.12, -0.86, 0.92)
    put((-0.9, 0.5, 0.86), (0.9, 0.9, 1.02), "#1")
    put((-0.72, 0.42, 1.02), (0.72, 0.8, 1.14), "#1")
    put((-0.94, 0.9, 0.86), (0.94, 1.0, 1.08))
    # The coil behind, ring within ring, each ridge a step further in.
    for i, (w, r, z, y) in enumerate(((0.82, 0.86, -1.1, 1.2), (0.74, 0.72, -1.16, 1.26), (0.64, 0.56, -1.2, 1.32), (0.96, 0.4, -1.22, 1.34))):
        t = "#1" if i % 2 == 0 else "#0"
        put((-w, y - r, z - r * 0.55), (w, y + r, z + r * 0.55), t)
        put((-w + 0.02, y - r * 0.6, z - r), (w - 0.02, y + r * 0.6, min(-0.72, z + r)), t)
    # Its spiral, whole on either side, with a pearl of light in the middle.
    both(0.96, 1.0, 0.36, 2.04, -2.02, -0.34, "#7")
    for part in out[-2:]:
        for face in ("east", "west"):
            part["faces"][face]["uv"] = [0, 0, 16, 16] if face == "east" else [16, 0, 0, 16]
    both(1.0, 1.06, 1.08, 1.32, -1.3, -1.06, "#3")
    for k in range(5):
        a = 0.5 + k * 0.62
        put((-0.12, 1.2 + 0.98 * math.sin(a) - 0.1, -1.12 - 0.9 * math.cos(a) * (-1 if k > 2 else 1) * (1 if k < 3 else -1) * 0.98 - 0.1), (0.12, 1.2 + 0.98 * math.sin(a) + 0.1, -1.12 - 0.9 * math.cos(a) * 0.98 + 0.1))
    # Bench and back rest.
    put((-0.82, 0.62, -0.56), (0.82, 0.78, -0.04), "#5")
    put((-0.82, 0.78, -0.7), (0.82, 1.36, -0.56), "#5")
    # Scallops along the sides, like the fins of a cuttlefish.
    for i in range(5):
        z = -0.86 + i * 0.36
        w = 0.34 - 0.05 * abs(i - 2)
        both(1.06, 1.06 + w, 0.62 + 0.03 * (i % 2), 0.68 + 0.03 * (i % 2), z, z + 0.34, "#0" if i % 2 else "#2")
    # Runners.
    both(0.52, 0.64, 0.0, 0.08, -1.0, 1.05, "#6")
    for z in (-0.55, 0.45):
        both(0.53, 0.63, 0.08, 0.3, z, z + 0.12)
    # Two horns ahead that hold the traces, a lantern on each.
    both(0.66, 0.78, 0.72, 0.84, 1.0, 1.75)
    both(0.63, 0.81, 0.69, 0.87, 1.6, 1.72, "#6")
    both(0.64, 0.8, 0.84, 1.1, 1.16, 1.34, "#3")
    both(0.62, 0.82, 1.1, 1.15, 1.14, 1.36)
    # The hoop that carries the glass.
    both(0.86, 0.96, 1.12, 1.86, -0.72, -0.62)
    put((-0.86, 1.86, -0.72), (0.86, 1.96, -0.62))
    model("entity", "tide_chariot", {"textures": tex, "elements": out})
    model("entity", "tide_chariot_glass", {"textures": tex, "elements": [scaled((-0.88, 1.12, -0.62), (0.88, 1.84, 0.62), "#4"), scaled((-0.74, 1.12, 0.62), (0.74, 1.66, 0.92), "#4"), scaled((-0.66, 1.84, -0.5), (0.66, 2.02, 0.4), "#4")]})


def hide():
    """The skin of the Leviathan: 8 by 8 blocks of it at the size of blocks, grey, tinted where it is drawn. Beside it eye, baleen and leech."""
    size = 128
    big, mid, small = noise("levhide", size, size, 32), noise("levhide2", size, size, 8), noise("levhide3", size, size, 3)
    v = 0.56 + 0.34 * (big - 0.5) + 0.26 * (mid - 0.5) + 0.16 * (small - 0.5)
    px = np.zeros((size, size, 3))
    yy, xx = np.mgrid[0:size, 0:size]
    # Folds run along the body, bending with the large pattern.
    fold = np.abs(((yy + 9 * big + 3 * np.sin(xx * 2 * math.pi / 64)) % 16) - 8)
    v = np.where(fold < 0.9, v * 0.72, np.where(fold < 1.8, v * 1.12, v))
    px[:] = np.clip(v * 1.5, 0.25, 1)[..., None] * 255
    r = rng("levscars")
    for _ in range(9):
        x, y, a = r.random() * size, r.random() * size, r.random() * math.pi
        for t in range(int(14 + r.random() * 26)):
            i, j = int(y + t * math.sin(a) * 0.5) % size, int(x + t * math.cos(a)) % size
            px[i, j] = 236
            px[(i + 1) % size, j] = px[(i + 1) % size, j] * 0.7
    for _ in range(30):
        # Barnacles: pale rings with a dark mouth.
        x, y, rad = r.random() * size, r.random() * size, 1.6 + r.random() * 2
        for i in range(-4, 5):
            for j in range(-4, 5):
                d = math.hypot(i, j)
                if d < rad:
                    px[int(y + i) % size, int(x + j) % size] = (90, 84, 76) if d < rad * 0.4 else (250, 244, 226) if i + j < 0 else (198, 188, 168)
                elif d < rad + 1:
                    px[int(y + i) % size, int(x + j) % size] *= 0.62
    save(f"{ASSETS}/textures/entity/leviathan.png", px)
    # Lights along the flanks; transparent elsewhere.
    rgb, al = np.zeros((32, 128, 3)) + (150, 250, 236), np.zeros((32, 128))
    for k in range(8):
        cx, cy, rad = 8 + k * 16, 16 + 3 * math.sin(k * 1.7), 3.4 + (k % 3)
        for y in range(32):
            for x in range(128):
                d = math.hypot(x - cx, (y - cy) * 1.1)
                if d < rad:
                    al[y, x], rgb[y, x] = 255, (236, 255, 250) if d < rad * 0.45 else (110, 232, 220)
                elif d < rad + 1.5:
                    al[y, x], rgb[y, x] = 255, (30, 120, 130)
    save(f"{ASSETS}/textures/entity/leviathan_lights.png", rgb, al)
    eye, al = np.zeros((32, 32, 3)), np.full((32, 32), 255.0)
    n = noise("leveye", 32, 32, 4)
    for y in range(32):
        for x in range(32):
            d, a = math.hypot(x - 15.5, (y - 15.5) * 1.2), math.atan2(y - 15.5, x - 15.5)
            if d > 15.6:
                al[y, x] = 0
            elif d > 12.6:
                eye[y, x] = np.array((40, 50, 58)) * (0.8 + 0.5 * n[y, x])
            elif abs(x - 15.5) * 2.6 + abs(y - 15.5) * 0.62 < 7:
                eye[y, x] = (4, 6, 10)
            else:
                eye[y, x] = np.array((236, 170, 60)) * (0.55 + 0.35 * math.sin(a * 14) ** 2 + 0.45 * (1 - d / 12.6)) + (0, 20, 10)
            if math.hypot(x - 10, y - 9) < 2.4:
                eye[y, x] = (255, 252, 240)
    save(f"{ASSETS}/textures/entity/leviathan_eye.png", eye, al)
    plate = np.zeros((32, 32, 3))
    for y in range(32):
        for x in range(32):
            plate[y, x] = np.array((228, 214, 178)) * (0.55 + 0.45 * (x % 4) / 3) * (1 - 0.35 * y / 32) if x % 4 else (74, 56, 46)
    save(f"{ASSETS}/textures/entity/leviathan_baleen.png", plate)
    # The leech: wet, ringed, violet with a glow between the rings.
    n, m = noise("leech", 64, 64, 8), noise("leech2", 64, 64, 3)
    px = np.zeros((64, 64, 3))
    for y in range(64):
        for x in range(64):
            ring = (y + 1.5 * math.sin(x * 2 * math.pi / 32)) % 8
            col = tone([(62, 18, 44), (96, 28, 62), (138, 44, 80), (178, 70, 98), (214, 112, 122)], 0.5 + 0.7 * (n[y, x] - 0.5) + 0.3 * (m[y, x] - 0.5) + 0.1 * (ring - 4) / 4)
            px[y, x] = (255, 150, 90) if ring < 1 and m[y, x] > 0.45 else (40, 10, 30) if ring < 1.4 else col
    save(f"{ASSETS}/textures/entity/leviathan_leech.png", px)


def world():
    dump(f"{DATA}/lostworld/dimension_type/below_abyss.json", {
        "ultrawarm": False, "natural": False, "coordinate_scale": 1.0, "has_skylight": False, "has_ceiling": True, "ambient_light": 0.06, "fixed_time": 18000, "monster_spawn_light_level": 0,
        "monster_spawn_block_light_limit": 0, "piglin_safe": False, "bed_works": True, "respawn_anchor_works": False, "has_raids": False, "logical_height": 256, "min_y": -64, "height": 256,
        "infiniburn": "#minecraft:infiniburn_overworld", "effects": L + "below_abyss"})
    dump(f"{DATA}/lostworld/dimension/below_abyss.json", {"type": L + "below_abyss", "generator": {"type": L + "below_abyss"}})
    for n, fog, water, deep, music in (("ink_plain", 0x061018, 0x0B3550, 0x02080F, "music.sea"), ("smoker_field", 0x160B08, 0x3A2A28, 0x0C0605, "music.sea"), ("ship_graveyard", 0x08120F, 0x1C4A44, 0x040E0C, "music.sea"),
                                       ("air_hollow", 0x0B2430, 0x1E7C8C, 0x062028, "music.thicket"), ("leviathan_vault", 0x081A2C, 0x185C8A, 0x05162A, "music.sea")):
        dump(f"{DATA}/lostworld/worldgen/biome/{n}.json", {
            "has_precipitation": False, "temperature": 0.5, "downfall": 0.5, "carvers": {}, "features": [], "creature_spawn_probability": 0.0, "spawn_costs": {},
            "effects": {"fog_color": fog, "sky_color": fog, "water_color": water, "water_fog_color": deep, "grass_color": 0x4C8C6A, "foliage_color": 0x3E7C62, "ambient_sound": L + "ambient.sea_drone",
                        "additions_sound": {"sound": L + "ambient.distant_roar", "tick_chance": 0.0012}, "music": {"sound": L + music, "min_delay": 1200, "max_delay": 5000, "replace_current_music": False},
                        "mood_sound": {"sound": "minecraft:ambient.cave", "tick_delay": 6000, "block_search_extent": 8, "offset": 2.0}},
            "spawners": {k: [] for k in ("monster", "creature", "ambient", "axolotls", "misc", "water_creature", "underground_water_creature", "water_ambient")}})


def loot():
    def table(path, kind, *pools):
        dump(f"{DATA}/lostworld/loot_table/{path}.json", {"type": M + kind, "pools": list(pools)})
    smelt = [{"function": "minecraft:furnace_smelt", "conditions": [{"condition": "minecraft:entity_properties", "entity": "this", "predicate": {"flags": {"is_on_fire": True}}}]}]
    meat = lambda a, b: pool(1, entry("dino_meat", 1, a, b, extra=smelt))
    food = (entry(M + "cooked_cod", 6, 2, 6), entry(M + "bread", 5, 2, 5), entry(M + "torch", 5, 5, 12), entry(M + "coal", 5, 2, 8))
    enchanted = entry(M + "book", 4, 1, 1, content.ENCHANT)
    table("chests/rift_camp", "chest", pool(1, entry("echo_sounder")), pool((3, 5), *food, entry(M + "lead", 6, 1, 2), entry(M + "glass_bottle", 3, 1, 3), entry("raw_orichalcum", 4, 1, 3)))
    table("chests/hollow_camp", "chest", pool((4, 6), *food, entry(M + "lead", 5, 1, 2), entry(M + "iron_ingot", 5, 2, 6), entry("raw_orichalcum", 5, 1, 4)), pool(1, entry("echo_sounder", 1), entry(M + "spyglass", 2), entry(M + "compass", 2)))
    table("chests/hollow_cache", "chest", pool((4, 6), entry("pearl", 6, 1, 4), entry(M + "amethyst_shard", 6, 4, 12), entry("raw_orichalcum", 6, 2, 5), entry(M + "diamond", 4, 1, 3), entry(M + "glow_berries", 5, 3, 9), entry("amberite_ingot", 4, 1, 3)), pool(1, enchanted, entry(M + "golden_apple", 3, 1, 2)))
    table("chests/vent_hoard", "chest", pool(1, entry("orichalcum_ingot", 1, 3, 7)), pool((4, 6), entry("raw_orichalcum", 7, 3, 8), entry(M + "raw_gold", 5, 3, 9), entry(M + "diamond", 5, 2, 5), entry("amberite_ingot", 5, 2, 5), entry(M + "experience_bottle", 4, 4, 10)), pool(1, enchanted, entry(M + "enchanted_golden_apple", 1)))
    table("chests/ship_hoard", "chest", pool((4, 7), entry(M + "gold_nugget", 7, 6, 20), entry(M + "emerald", 6, 2, 7), entry(M + "iron_ingot", 6, 2, 8), entry("pearl", 5, 1, 4), entry(M + "leather", 4, 2, 5), entry(M + "gunpowder", 4, 2, 7), entry("orichalcum_ingot", 3, 1, 2), entry(M + "lead", 3, 1, 2)), pool(1, entry(M + "compass", 2), entry(M + "spyglass", 2), enchanted, entry(M + "nautilus_shell", 3, 1, 2)))
    table("chests/flagship", "chest", pool((5, 8), entry(M + "gold_ingot", 7, 4, 12), entry(M + "emerald", 6, 4, 12), entry(M + "diamond", 5, 2, 6), entry("orichalcum_ingot", 6, 2, 6), entry("pearl", 5, 2, 6)), pool(1, entry(M + "trident", 2), entry(M + "heart_of_the_sea", 2), entry(M + "enchanted_golden_apple", 1), enchanted))
    table("chests/vault_isle", "chest", pool((4, 6), *food, entry(M + "arrow", 6, 8, 24), entry(M + "golden_apple", 4, 1, 2), entry("orichalcum_ingot", 5, 1, 4), entry("pearl", 5, 1, 4), entry(M + "ladder", 3, 4, 10)))
    table("entities/helicoprion", "entity", meat(1, 3), pool(1, entry("raw_orichalcum", 1, 1, 2), chance=0.35), pool(1, entry(M + "bone", 1, 1, 3)))
    table("entities/basilosaurus", "entity", meat(5, 10), pool(1, entry(M + "bone", 1, 3, 7)), pool(1, entry("ambergris", 1), chance=0.2))
    table("entities/anomalocaris", "entity", meat(0, 1), pool(1, entry("chitin_plate", 1), chance=0.3))
    for b in SOLID:
        if b != "orichalcum_ore":
            table(f"blocks/{b}", "block", pool(1, {"type": M + "item", "name": L + b}))
    silk = {"condition": "minecraft:match_tool", "predicate": {"predicates": {"minecraft:enchantments": [{"enchantments": "minecraft:silk_touch", "levels": {"min": 1}}]}}}
    table("blocks/orichalcum_ore", "block", pool(1, {"type": M + "alternatives", "children": [{"type": M + "item", "name": L + "orichalcum_ore", "conditions": [silk]},
          {"type": M + "item", "name": L + "raw_orichalcum", "functions": [{"function": "minecraft:apply_bonus", "enchantment": "minecraft:fortune", "formula": "minecraft:ore_drops"}, {"function": "minecraft:explosion_decay"}]}]}))
    shears = {"condition": "minecraft:any_of", "terms": [{"condition": "minecraft:match_tool", "predicate": {"items": "minecraft:shears"}}, silk]}
    for b, other in (("tube_worms", M + "red_dye"), ("glow_polyp", M + "glowstone_dust")):
        table(f"blocks/{b}", "block", pool(1, {"type": M + "alternatives", "children": [{"type": M + "item", "name": L + b, "conditions": [shears]}, {"type": M + "item", "name": other, "conditions": [{"condition": "minecraft:random_chance", "chance": 0.3}]}]}))


def recipes(shaped):
    for kind, time in (("smelting", 200), ("blasting", 100)):
        for src in ("raw_orichalcum", "orichalcum_ore"):
            dump(f"{DATA}/lostworld/recipe/orichalcum_ingot_{kind}{'_ore' if src.endswith('ore') else ''}.json", {"type": M + kind, "category": "misc", "ingredient": {"item": L + src}, "result": {"id": L + "orichalcum_ingot"}, "experience": 1.0, "cookingtime": time})
    shaped("orichalcum_block", ["OOO", "OOO", "OOO"], {"O": "orichalcum_ingot"}, 1, "building")
    dump(f"{DATA}/lostworld/recipe/orichalcum_from_block.json", {"type": "minecraft:crafting_shapeless", "category": "misc", "ingredients": [{"item": L + "orichalcum_block"}], "result": {"id": L + "orichalcum_ingot", "count": 9}})
    shaped("echo_sounder", [" G ", "GPG", " A "], {"G": M + "gold_ingot", "P": "pearl", "A": M + "amethyst_shard"})
    shaped("tide_chariot", ["GGG", "OWO", "OLO"], {"G": M + "glass", "O": "orichalcum_ingot", "W": M + "white_wool", "L": M + "lantern"})
    shaped("current_spear", ["  O", " P ", "S  "], {"O": "orichalcum_ingot", "P": "pearl", "S": M + "stick"})
    shaped("rift_stone", ["DD", "DD"], {"D": M + "polished_blackstone"}, 4, "building")
    shaped("rift_rune", [" G ", "GRG", " G "], {"R": "rift_stone", "G": "glow_polyp"}, 1, "building")
    shaped("ghost_lantern", ["OPO", "PPP", "OPO"], {"O": M + "gold_nugget", "P": "glow_polyp"}, 1, "building")
    shaped("leviathan_lamp", ["BGB", "GAG", "BGB"], {"B": M + "bone", "G": M + "glass", "A": "ambergris"}, 4, "building")
    dump(f"{DATA}/lostworld/recipe/planks_from_wreck.json", {"type": "minecraft:crafting_shapeless", "category": "building", "ingredients": [{"item": L + "wreck_planks"}], "result": {"id": M + "dark_oak_planks", "count": 1}})


NAMES = {
    "block": {"rift_gate": ("Rift", "Разлом"), "rift_stone": ("Rift Stone", "Камень разлома"), "rift_rune": ("Rift Rune", "Руна разлома"), "vent_rock": ("Smoker Crust", "Корка курильщика"), "orichalcum_ore": ("Orichalcum Ore", "Орихалковая руда"),
              "orichalcum_block": ("Block of Orichalcum", "Орихалковый блок"), "wreck_planks": ("Wreck Planks", "Доски с затонувшего корабля"), "ghost_lantern": ("Ghost Lantern", "Призрачный фонарь"), "tube_worms": ("Tube Worms", "Трубчатые черви"),
              "glow_polyp": ("Glow Polyps", "Светящиеся полипы"), "leviathan_lamp": ("Leviathan Lamp", "Лампа Левиафана")},
    "item": {"raw_orichalcum": ("Raw Orichalcum", "Необработанный орихалк"), "orichalcum_ingot": ("Orichalcum Ingot", "Слиток орихалка"), "ambergris": ("Ambergris", "Амбра"),
             "echo_sounder": ("Echo Sounder", "Эхолот"), "echo_sounder.about": ("Use below the Abyss: shows the way to air, ships and smokers. In the hushed sea it finds the rift", "ПКМ ниже Бездны: покажет путь к воздуху, кораблям и курильщикам. В Безмолвном море найдёт разлом"),
             "tide_chariot": ("Tide Chariot", "Колесница глубин"), "tide_chariot.about": ("For two. Harness tame sea beasts with leads, shears let them go", "На двоих. Поводок запрягает ручных морских зверей, ножницы отпускают"),
             "current_spear": ("Current Spear", "Копьё течения"), "current_spear.about": ("Under water, use: rush forward through your enemies", "Под водой, ПКМ: рывок вперёд сквозь врагов"),
             "song_shell": ("Song Shell", "Поющая раковина"), "song_shell.about": ("Use: you and your friends breathe under water and feel no pressure for 3 minutes; hunters of the sea forget you for 30 seconds", "ПКМ: вы и друзья 3 минуты дышите под водой, и давление не страшно; морские хищники на 30 секунд забывают о вас")},
    "entity": {"helicoprion": ("Helicoprion", "Геликоприон"), "basilosaurus": ("Basilosaurus", "Базилозавр"), "anomalocaris": ("Anomalocaris", "Аномалокарис"), "leviathan": ("Leviathan", "Левиафан"), "leviathan_leech": ("Giant Leech", "Гигантская пиявка"), "tide_chariot": ("Tide Chariot", "Колесница глубин")},
    "gui": {"chariot.nobody": ("No tame sea beast of yours nearby", "Рядом нет вашего ручного морского зверя"), "chariot.full": ("Two beasts are enough", "Двух зверей хватит"), "chariot.ready": ("%s is harnessed", "Зверь в упряжке: %s"),
            "echo.nothing": ("Only silence here", "Здесь только тишина"), "echo.no_rift": ("No rift within reach", "Разлома поблизости нет"), "echo.rift": ("Rift in a trench: %s blocks", "Разлом во впадине: %s бл."), "echo.air": ("Air: %s blocks", "Воздух: %s бл."),
            "echo.smokers": ("Black smokers: %s blocks", "Чёрные курильщики: %s бл."), "echo.graves": ("Ship graveyard: %s blocks", "Кладбище кораблей: %s бл."), "echo.vault": ("Something huge: %s blocks", "Что-то огромное: %s бл."), "echo.ring": ("Way back up: %s blocks", "Путь наверх: %s бл."),
            "leviathan.wakes": ("The island opens its eyes!", "Остров открывает глаза!"), "leviathan.shake": ("It shakes itself! Sneak to hold on", "Он встряхивается! Пригнитесь, чтобы удержаться"), "leviathan.dive": ("It is going down! Its leeches are weaker under water", "Он ныряет! Под водой пиявки слабее"),
            "leviathan.queen": ("The queen is safe while the others live", "Королева неуязвима, пока живы остальные"), "leviathan.left": ("Leeches left on its back: %s, then the queen", "Осталось пиявок: %s, потом королева"), "leviathan.last": ("Now the queen on its crown!", "Теперь королева на темени!"),
            "leviathan.free": ("The Leviathan is free. It sings for you", "Левиафан свободен. Он поёт для вас"), "leviathan.gift": ("The Leviathan shares its ambergris", "Левиафан делится амброй")},
}

BOOK = {
    "below_abyss": ("Below the Abyss", "Ниже Бездны"),
    "below_abyss.1": ("In the deepest trenches of the Abyss stands a ring of black stone. Beyond it lies a world that is flooded to the roof.\n\nAn echo sounder finds the ring, and it is marked on the sea chart.",
                      "В самых глубоких впадинах Бездны стоит кольцо из чёрного камня. За ним мир, затопленный до потолка.\n\nКольцо найдёт эхолот, и оно отмечено на морской карте."),
    "below_abyss.2": ("There is air only under the domes, each with an island. The echo sounder always shows the nearest one.\n\nThe deeper, the more the water crushes you. Shell armour, a bathyscaphe or a tide chariot protect you.",
                      "Воздух есть только под куполами, в каждом свой остров. Эхолот всегда покажет ближайший.\n\nЧем глубже, тем сильнее давит вода. Спасают панцирная броня, батискаф или колесница глубин."),
    "smokers": ("Black Smokers", "Чёрные курильщики"),
    "smokers.1": ("Chimneys as tall as towers pour out black water. Orichalcum grows in their crust, and a hoard lies between the three largest.", "Трубы высотой с башню извергают чёрную воду. В их корке растёт орихалк, а между тремя самыми большими лежит клад."),
    "graves": ("Ship Graveyard", "Кладбище кораблей"),
    "graves.1": ("Longships, galleons and steamers from every age lie around one flagship. Each has at least one chest. Look for the lantern that still burns at the stern.", "Драккары, галеоны и пароходы всех времён лежат вокруг флагмана. В каждом есть хотя бы один сундук. Ищите фонарь, который всё ещё горит на корме."),
    "tide_chariot": ("Tide Chariot", "Колесница глубин"),
    "tide_chariot.1": ("Two sit dry under its glass, and the depth does not crush them. Use a lead on it and your nearest tame sea beast is harnessed; there is room for two. Shears let them go.\n\nWithout beasts it hardly moves.",
                       "Двое сидят под стеклом в сухости, и глубина их не давит. Нажмите ПКМ поводком, и ближайший ваш морской зверь встанет в упряжку. Помещаются двое. Ножницы отпускают.\n\nБез зверей она еле плывёт."),
    "tide_chariot.2": ("Basilosaurus: fastest.\nPlesiosaur: fast.\nArchelon: slow, but the hull takes half damage.\n\nAt full speed the beasts ram whatever is ahead. Controls and repairs as with the bathyscaphe.",
                       "Базилозавр: самый быстрый.\nПлезиозавр: быстрый.\nАрхелон: медленный, но корпус получает вдвое меньше урона.\n\nНа полном ходу звери таранят всё впереди. Управление и ремонт как у батискафа."),
    "current_spear": ("Current Spear", "Копьё течения"), "current_spear.1": ("Under water it carries you forward with a rush, right through your enemies.", "Под водой уносит вас вперёд рывком, прямо сквозь врагов."),
    "helicoprion.1": ("A shark with a wheel of teeth in its lower jaw. It circles you, rushes in and saws three times. Hit it hard while it saws and it lets go.", "Акула с колесом зубов в нижней челюсти. Кружит, бросается и пилит три раза. Ударьте посильнее, пока она пилит, и она отпустит."),
    "basilosaurus.1": ("An ancient whale, as long as a bus and calm. Tame it with fish and trust, like a plesiosaur. Under the saddle or before the tide chariot nothing is faster.", "Древний кит длиной с автобус, спокойный. Приручается рыбой и доверием, как плезиозавр. Под седлом и в упряжке колесницы быстрее никого нет."),
    "anomalocaris.1": ("Half a billion years ago it was the terror of the seas. Here it is prey: swarms of them flee from everything.", "Полмиллиарда лет назад он был грозой морей. Здесь он сам добыча: стайки уплывают от всех подряд."),
    "leviathan": ("Leviathan", "Левиафан"),
    "leviathan.1": ("In the largest vault an island drifts that is not on any chart. It is alive. Leeches the size of a man have bitten into its back and drive it mad.\n\nClimb up over the tail and tear them off: five, then the queen on its crown.",
                    "В самом большом куполе дрейфует остров, которого нет ни на одной карте. Он живой. В его спину впились пиявки ростом с человека и сводят его с ума.\n\nЗаберитесь по хвосту и сорвите их: пять, потом королеву на темени."),
    "leviathan.2": ("It shakes itself: sneak to hold on.\n\nFoam on its back: step aside, a jet of water follows.\n\nIt dives: hold on, under water the leeches take almost twice the damage.\n\nIn the water stay away from its mouth.",
                    "Встряхивается: пригнитесь, чтобы удержаться.\n\nПена на спине: отойдите, следом ударит струя.\n\nНыряет: держитесь, под водой пиявки получают почти вдвое больше урона.\n\nВ воде не подплывайте к пасти."),
    "leviathan.3": ("Free, it stays friendly for ever. Its back is an island you can live with, and now and then it shares ambergris with whoever stands there.", "Освобождённый, он навсегда останется другом. Его спина станет островом, на который можно вернуться, и время от времени он делится амброй с теми, кто на нём стоит."),
}

HANDED = {
    "below_abyss": ("abyss", "rift_rune", "task", ("done",), (("Below the Bottom", "Go through the ring in the Abyss"), ("Ниже дна", "Пройдите сквозь кольцо в Бездне"))),
    "deep_breath": ("below_abyss", "glow_polyp", "task", ("done",), (("Deep Breath", "Find an island under a dome of air"), ("Глубокий вдох", "Найдите остров под воздушным куполом"))),
    "flagship": ("below_abyss", "ghost_lantern", "goal", ("done",), (("Admiral of the Drowned", "Reach the flagship in the ship graveyard"), ("Адмирал утонувших", "Доберитесь до флагмана на кладбище кораблей"))),
    "tide_team": ("below_abyss", "tide_chariot", "goal", ("done",), (("Two Whale Power", "Harness two beasts to the tide chariot"), ("Две китовые силы", "Запрягите двух зверей в колесницу глубин"))),
    "living_island": ("below_abyss", "orichalcum_block", "goal", ("done",), (("It Moved", "Stand on the back of the Leviathan"), ("Оно шевелится", "Постойте на спине Левиафана"))),
    "hold_fast": ("living_island", "ambergris", "goal", ("done",), (("Hold Fast", "Hold on while the Leviathan shakes itself"), ("Держись крепче", "Удержитесь, пока Левиафан встряхивается"))),
    "leviathan": ("living_island", "song_shell", "challenge", ("done",), (("Free Again", "Free the Leviathan from its leeches"), ("Снова свободен", "Освободите Левиафана от пиявок"))),
}

MARKS = {"sea_rift": ["..1111..", ".1cccc1.", "1cb11bc1", "1c1111c1", "1c1111c1", "1cb11bc1", ".1cccc1.", "..1111.."]}


def add():
    for kind, names in NAMES.items():
        content.NAMES.setdefault(kind, {}).update(names)
    content.BIOMES.update({"ink_plain": ("Ink Plain", "Чернильная равнина"), "smoker_field": ("Black Smokers", "Чёрные курильщики"), "ship_graveyard": ("Ship Graveyard", "Кладбище кораблей"), "air_hollow": ("Dome of Air", "Воздушный купол"), "leviathan_vault": ("Leviathan's Vault", "Чертог Левиафана")})
    content.LANDMARKS.update({"sea_rift": ("Rift", "Разлом")})
    content.MARKS.update(MARKS)
    content.EGGS.update(BEASTS)
    content.BOOK.update(BOOK)
    for path, ids in {"block/mineable/pickaxe": tuple(n for n in SOLID if n != "wreck_planks"), "block/mineable/axe": ("wreck_planks",), "block/planks": ("wreck_planks",), "item/planks": ("wreck_planks",), "block/needs_iron_tool": ("orichalcum_ore", "orichalcum_block"),
                      "item/swords": ("current_spear",)}.items():
        depths.TAGS[path] = depths.TAGS.get(path, ()) + ids
    import texts
    texts.TITLES.update({n: v[4] for n, v in HANDED.items()})
    guide = {c: entries for c, _, entries in content.GUIDE}
    guide["depths"].extend([("below_abyss", "rift_rune", [T("below_abyss.1"), R("echo_sounder"), T("below_abyss.2")]), ("smokers", "orichalcum_ore", [T("smokers.1"), R("orichalcum_ingot_smelting", "orichalcum_block")]), ("graves", "ghost_lantern", [T("graves.1")])])
    guide["animals"].extend((n, f"{n}_spawn_egg", [T(f"{n}.1"), E(n)]) for n in BEASTS)
    guide["bosses"].append(("leviathan", "song_shell", [T("leviathan.1"), T("leviathan.2"), T("leviathan.3"), R("leviathan_lamp")]))
    guide["gear"].extend([("tide_chariot", "tide_chariot", [T("tide_chariot.1"), R("tide_chariot"), T("tide_chariot.2")]), ("current_spear", "current_spear", [T("current_spear.1"), R("current_spear")])])


def run():
    blocks()
    items()
    chariot()
    hide()
    world()
    loot()
    for n, (parent, icon, frame, criteria, _) in HANDED.items():
        dump(f"{DATA}/lostworld/advancement/{n}.json", {"parent": L + parent, "display": {"icon": {"id": L + icon}, "title": {"translate": f"advancement.lostworld.{n}"},
            "description": {"translate": f"advancement.lostworld.{n}.text"}, "frame": frame}, "criteria": {c: {"trigger": "minecraft:impossible"} for c in criteria}})
