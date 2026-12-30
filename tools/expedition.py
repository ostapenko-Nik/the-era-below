"""The polar station: board, cable ways, bathyscaphe, the four settlers and everything they say. Lists are merged by add(), files written by run()."""
import math
import numpy as np
import content, depths
from content import L, M, R, T
from generate_assets import ASSETS, DATA, blockstate, block_texture, dump, model, noise, ramp, rng, save
from tides import cube, shape, tone
from lineage import SIDES

DROPS = ("expedition_board",)
STEEL = [(58, 64, 70), (82, 90, 98), (108, 118, 126), (140, 150, 156)]


def metal(name, colours=STEEL, rivets=True):
    px = ramp(noise(name, 16, 16, 8) * 0.4 + noise(name + "s", 16, 16, 2) * 0.3 + 0.2, colours)
    px[0, :], px[:, 0] = px[0, :] * 1.25, px[:, 0] * 1.15
    px[15, :], px[:, 15] = px[15, :] * 0.6, px[:, 15] * 0.7
    if rivets:
        for y, x in ((2, 2), (2, 13), (13, 2), (13, 13)):
            px[y, x] = np.array(colours[-1]) * 1.2
            px[y + 1, x] = np.array(colours[0]) * 0.8
    return px


def blocks():
    block_texture("steel", metal("steel"))
    block_texture("steel_orange", metal("steelorange", [(150, 74, 20), (190, 98, 26), (222, 126, 40), (240, 156, 66)]))
    r = rng("boardface")
    px = ramp(noise("cork", 16, 16, 2) * 0.6 + r.random((16, 16)) * 0.4, [(132, 92, 52), (156, 112, 66), (180, 134, 84)])
    for x0, y0, w, h, c in ((1, 1, 6, 7, (236, 226, 200)), (9, 2, 5, 5, (206, 222, 232)), (2, 10, 4, 4, (240, 214, 140)), (8, 9, 7, 6, (226, 214, 184))):
        px[y0:y0 + h, x0:x0 + w] = c
        px[y0 + h - 1, x0:x0 + w] = np.array(c) * 0.8
        px[y0, x0 + w // 2] = (196, 52, 40)
        for row in range(y0 + 2, y0 + h - 1, 2):
            px[row, x0 + 1:x0 + w - 1 - int(r.integers(0, 2))] = (108, 96, 84)
    for x, y in ((9, 13), (10, 12), (11, 12), (12, 11), (13, 10)):
        px[y, x] = (200, 60, 44)
    block_texture("board_face", px)
    wood = {"0": M + "block/spruce_planks", "1": M + "block/stripped_spruce_log", "2": L + "block/board_face", "particle": M + "block/spruce_planks"}
    panel = cube((0.8, 4, 7), (15.2, 15, 8.6))
    panel["faces"]["north"] = {"uv": [0, 0, 16, 16], "texture": "#2"}
    model("block", "expedition_board", {"parent": M + "block/block", "textures": wood, "elements": [panel, cube((0, 0, 6.6), (1.6, 16, 9), "#1"), cube((14.4, 0, 6.6), (16, 16, 9), "#1"), cube((0, 15, 5.6), (16, 16, 10), "#1"), cube((0, 3, 6.6), (16, 4.2, 9), "#1")]})
    model("item", "expedition_board", {"parent": L + "block/expedition_board"})
    blockstate("expedition_board", {"variants": {f"facing={d}": {"model": L + "block/expedition_board", **({"y": y} if y else {})} for d, y in SIDES}})

    tex = {"0": L + "block/steel", "1": L + "block/steel_orange", "2": M + "block/chain", "particle": L + "block/steel"}
    mast = cube((6, 0, 6), (10, 16, 10))
    ribs = [cube((5.4, a, 5.4), (10.6, a + 1.2, 10.6)) for a in (3, 11)]
    model("block", "cable_pylon_0", {"parent": M + "block/block", "textures": tex, "elements": [cube((2, 0, 2), (14, 1.5, 14)), cube((4, 1.5, 4), (12, 3, 12), "#1"), mast, cube((9.8, 7, 6.6), (12, 11, 9.4), "#1")] + ribs})
    model("block", "cable_pylon_1", {"parent": M + "block/block", "textures": tex, "elements": [mast] + ribs})
    arm = [cube((6.6, 9.4, -13), (9.4, 12, 8)), cube((7.2, 5, -4), (8.8, 9.4, -2.4)), cube((7.2, 3.4, -4), (8.8, 5, 7)),
           cube((6.6, 12, -15.4), (9.4, 13.4, -10.2), "#1"), cube((7.3, 10.6, -16), (8.7, 15.2, -9.6)), cube((7.3, 11.8, -17 + 1.05), (8.7, 14, -9.6), "#1")]
    model("block", "cable_pylon_2", {"parent": M + "block/block", "textures": tex, "elements": [cube((6, 0, 6), (10, 14, 10)), cube((5, 14, 5), (11, 16, 11), "#1")] + arm})
    blockstate("cable_pylon", {"variants": {f"facing={d},part={p}": {"model": L + f"block/cable_pylon_{p}", **({"y": y} if y else {})} for d, y in SIDES for p in range(3)}})
    small = 0.42
    whole = []
    for lift, part in ((0, [cube((2, 0, 2), (14, 1.5, 14)), mast]), (16, [mast]), (32, [cube((6, 0, 6), (10, 14, 10)), cube((5, 14, 5), (11, 16, 11), "#1"), arm[0], arm[3], arm[4]])):
        for e in part:
            whole.append({**e, "from": [8 + (e["from"][0] - 8) * small, (e["from"][1] + lift) * small - 2, 8 + (e["from"][2] - 4) * small], "to": [8 + (e["to"][0] - 8) * small, (e["to"][1] + lift) * small - 2, 8 + (e["to"][2] - 4) * small]})
    model("item", "cable_pylon", {"parent": M + "block/block", "textures": tex, "elements": whole})
    for b in DROPS:
        dump(f"{DATA}/lostworld/loot_table/blocks/{b}.json", {"type": M + "block", "pools": [{"rolls": 1, "entries": [{"type": M + "item", "name": L + b}]}]})
    dump(f"{DATA}/lostworld/loot_table/blocks/cable_pylon.json", {"type": M + "block", "pools": [{"rolls": 1, "entries": [{"type": M + "item", "name": L + "cable_pylon"}],
        "conditions": [{"condition": M + "block_state_property", "block": L + "cable_pylon", "properties": {"part": "0"}}]}]})


def scaled(a, b, texture="#0", **more):
    """A cube in blocks around the middle of the model, for the vehicles that are drawn one and a half times as large as written."""
    k = 16 / 1.5
    lo = tuple(round(8 + v * k, 3) if i != 1 else round(v * k, 3) for i, v in enumerate(a))
    hi = tuple(round(8 + v * k, 3) if i != 1 else round(v * k, 3) for i, v in enumerate(b))
    faces = {}
    for f in ("north", "south", "east", "west", "up", "down"):
        w, h = {"north": (hi[0] - lo[0], hi[1] - lo[1]), "south": (hi[0] - lo[0], hi[1] - lo[1]), "east": (hi[2] - lo[2], hi[1] - lo[1]), "west": (hi[2] - lo[2], hi[1] - lo[1])}.get(f, (hi[0] - lo[0], hi[2] - lo[2]))
        faces[f] = {"uv": [0, 0, round(min(16, max(1, w)), 2), round(min(16, max(1, h)), 2)], "texture": texture}
    return {"from": list(lo), "to": list(hi), "faces": faces, **more}


def vehicles():
    tex = {"0": M + "block/spruce_planks", "1": L + "block/steel", "2": L + "block/steel_orange", "3": M + "block/stripped_spruce_log", "4": M + "block/orange_wool", "5": M + "block/white_wool", "particle": L + "block/steel"}
    w = 0.8
    parts = [scaled((-w, 0, -w), (w, 0.1, w)), scaled((-w - 0.04, -0.02, -w - 0.04), (w + 0.04, 0.05, w + 0.04), "#1")]
    for sx in (-1, 1):
        for sz in (-1, 1):
            x, z = sorted((sx * w, sx * (w - 0.1))), sorted((sz * w, sz * (w - 0.1)))
            parts.append(scaled((x[0], 0.1, z[0]), (x[1], 2.0, z[1]), "#1"))
    for s in (-1, 1):
        a = sorted((s * w, s * (w - 0.06)))
        parts += [scaled((a[0], 0.1, -w + 0.1), (a[1], 0.62, w - 0.1), "#2"), scaled((a[0] - 0.01, 0.92, -w), (a[1] + 0.01, 1.0, w), "#3"),
                  scaled((-w + 0.1, 0.92, a[0]), (w - 0.1, 1.0, a[1]), "#3"), scaled((-w + 0.1, 0.1, a[0]), (w - 0.1, 0.4, a[1]), "#2")]
        b = sorted((s * (w - 0.08), s * (w - 0.42)))
        parts.append(scaled((b[0], 0.1, -w + 0.12), (b[1], 0.46, w - 0.12)))
    for i in range(4):
        parts.append(scaled((-w - 0.1 + i * 0.45, 2.0, -w - 0.1), (-w - 0.1 + (i + 1) * 0.45, 2.1, w + 0.1), "#4" if i % 2 == 0 else "#5"))
    parts += [scaled((-0.06, 2.1, -0.06), (0.06, 2.8, 0.06), "#1"), scaled((-0.09, 2.62, -0.34), (0.09, 2.78, 0.34), "#1"), scaled((-0.05, 2.7, -0.4), (0.05, 2.96, -0.16), "#2"), scaled((-0.05, 2.7, 0.16), (0.05, 2.96, 0.4), "#2")]
    model("entity", "cable_cabin", {"textures": tex, "elements": parts})

    tex = {"0": L + "block/steel_orange", "1": L + "block/steel", "2": M + "block/copper_block", "3": L + "block/rime_lamp", "4": M + "block/light_blue_stained_glass", "particle": L + "block/steel"}
    c = 1.2
    hull = []

    def box(x, y, z0, z1, t="#0"):
        hull.append(scaled((-x, c - y, z0), (x, c + y, z1), t))
    # A ball in steps, open towards the front.
    box(0.86, 0.86, -0.86, 0.5)
    del hull[0]["faces"]["south"]
    for s in (-1, 1):
        a = sorted((s * 0.86, s * 1.1))
        hull.append(scaled((a[0], c - 0.6, -0.6), (a[1], c + 0.6, 0.4)))
        hull.append(scaled((-0.6, c + a[0], -0.6), (0.6, c + a[1], 0.4)))
        # Portholes at both sides.
        b = sorted((s * 1.1, s * 1.18))
        hull.append(scaled((b[0], c - 0.34, -0.4), (b[1], c + 0.34, 0.28), "#1"))
        d = sorted((s * 1.18, s * 1.2))
        hull.append(scaled((d[0], c - 0.24, -0.3), (d[1], c + 0.24, 0.18), "#4"))
        # Ballast tanks and skids.
        e = sorted((s * 0.62, s * 1.02))
        hull.append(scaled((e[0], c - 1.06, -0.9), (e[1], c - 0.7, 0.7), "#1"))
        f = sorted((s * 0.72, s * 0.86))
        hull.append(scaled((f[0], 0, -0.9), (f[1], 0.1, 0.9), "#1"))
        hull += [scaled((f[0], 0.1, z), (f[1], 0.3, z + 0.12), "#1") for z in (-0.6, 0.4)]
        # Lamps in front.
        g = sorted((s * 0.62, s * 0.9))
        hull += [scaled((g[0], c + 0.62, 0.5), (g[1], c + 0.9, 0.76), "#1"), scaled((g[0] + 0.04, c + 0.66, 0.76), (g[1] - 0.04, c + 0.86, 0.8), "#3")]
    hull += [scaled((-0.6, c - 0.6, -1.1), (0.6, c + 0.6, -0.86)), scaled((-0.12, c - 0.12, -1.34), (0.12, c + 0.12, -1.1), "#1")]
    # Rim of the great window.
    for a, b in (((-0.9, c + 0.7, 0.5), (0.9, c + 0.9, 0.66)), ((-0.9, c - 0.9, 0.5), (0.9, c - 0.7, 0.66)), ((-0.9, c - 0.7, 0.5), (-0.7, c + 0.7, 0.66)), ((0.7, c - 0.7, 0.5), (0.9, c + 0.7, 0.66))):
        hull.append(scaled(a, b, "#2"))
    # The corners are filled in, so that the window is nearly round.
    for sx in (-1, 1):
        for sy in (-1, 1):
            for w, h in ((0.24, 0.1), (0.1, 0.24)):
                x, y = sorted((sx * 0.7, sx * (0.7 - w))), sorted((sy * 0.7, sy * (0.7 - h)))
                hull.append(scaled((x[0], c + y[0], 0.5), (x[1], c + y[1], 0.66), "#2"))
    # Hatch and its ring on top.
    hull += [scaled((-0.36, c + 1.1, -0.42), (0.36, c + 1.2, 0.3), "#2"), scaled((-0.24, c + 1.2, -0.06), (0.24, c + 1.25, 0.0), "#1")]
    # Rudders.
    hull += [scaled((-0.05, c + 0.5, -1.45), (0.05, c + 1.0, -0.86), "#2"), scaled((-0.05, c - 1.0, -1.45), (0.05, c - 0.5, -0.86), "#2")]
    model("entity", "bathyscaphe", {"textures": tex, "elements": hull})
    glass = [scaled((-0.7, c - 0.7, 0.5), (0.7, c + 0.7, 0.8), "#4"), scaled((-0.5, c - 0.5, 0.8), (0.5, c + 0.5, 1.02), "#4")]
    model("entity", "bathyscaphe_glass", {"textures": tex, "elements": glass})
    screw = [scaled((-0.44, c - 0.09, -1.42), (0.44, c + 0.09, -1.36), "#2"), scaled((-0.09, c - 0.44, -1.4), (0.09, c + 0.44, -1.34), "#2"), scaled((-0.1, c - 0.1, -1.47), (0.1, c + 0.1, -1.3), "#1")]
    model("entity", "bathyscaphe_screw", {"textures": tex, "elements": screw})
    cockpit(c)


def dial(name, colours, marks):
    """A round instrument, 32 by 32: arc in colours from the lower left over the top to the lower right."""
    y, x = np.mgrid[0:32, 0:32] - 15.5
    d, turn = np.hypot(x, y), (np.degrees(np.arctan2(x, -y)) + 135) / 270
    px = np.zeros((32, 32, 3)) + (30, 26, 24)
    px[d < 15.6] = (188, 134, 64)
    px[(d < 15.6) & (x + y > 6)] = (126, 82, 38)
    px[d < 13.6] = (18, 24, 30)
    ring = (d > 10.4) & (d < 12.8) & (turn >= 0) & (turn <= 1)
    for at, colour in colours:
        px[ring & (turn >= at)] = colour
    for i in range(marks + 1):
        px[(np.abs(turn - i / marks) * 270 < 4) & (d > 8.6) & (d < 12.8)] = (240, 236, 220)
    px[d < 2.2] = (200, 60, 40)
    block_texture(name, px)


def cockpit(c):
    """What is inside the ball: lining, two seats and the panel under the window. Seen by the crew and, through the glass, by everybody else."""
    dial("dial_depth", [(0, (120, 214, 240)), (0.4, (58, 130, 214)), (0.75, (40, 56, 150))], 8)
    dial("dial_hull", [(0, (206, 50, 36)), (0.25, (232, 170, 50)), (0.5, (92, 186, 84))], 4)
    dial("dial_speed", [(0, (214, 206, 180)), (0.8, (226, 120, 44))], 6)
    y, x = np.mgrid[0:32, 0:32] - 15.5
    d, turn = np.hypot(x, y), np.degrees(np.arctan2(x, -y)) % 360
    frames = []
    for k in range(16):
        behind = (k * 22.5 - turn) % 360
        px = np.zeros((32, 32, 3)) + (6, 30, 22)
        px += np.array((30, 170, 90)) * np.clip(1 - behind / 120, 0, 1)[..., None] ** 2
        px[(np.abs(d - 7) < 0.5) | (np.abs(d - 13) < 0.5) | (np.abs(x) < 0.6) | (np.abs(y) < 0.6)] += (8, 46, 28)
        for bx, by in ((6, -8), (-9, 3), (3, 7)):
            age = (k * 22.5 - np.degrees(np.arctan2(bx, -by))) % 360
            px[np.hypot(x - bx, y - by) < 1.7] = np.array((190, 255, 200)) * max(0.12, 1 - age / 260)
        px[(np.abs(x) > 14) | (np.abs(y) > 14)] = (70, 74, 78)
        frames.append(px)
    block_texture("sonar", np.vstack(frames))
    dump(f"{ASSETS}/textures/block/sonar.png.mcmeta", {"animation": {"frametime": 3, "interpolate": True}})
    block_texture("cabin_lining", metal("lining", [(66, 82, 82), (84, 104, 102), (102, 124, 120), (124, 146, 140)]))
    tex = {"0": L + "block/cabin_lining", "1": L + "block/steel", "2": M + "block/copper_block", "3": L + "block/rime_lamp", "4": M + "block/orange_wool", "5": M + "block/brown_wool", "6": M + "block/dark_oak_planks",
           "7": L + "block/dial_depth", "8": L + "block/dial_hull", "9": L + "block/dial_speed", "10": L + "block/sonar", "11": M + "block/redstone_block", "12": M + "block/lime_concrete", "particle": L + "block/steel"}
    out = []

    def put(a, b, t="#0"):
        lo, hi = zip(*(sorted(q) for q in zip(a, b)))
        out.append(scaled((lo[0], c + lo[1], lo[2]), (hi[0], c + hi[1], hi[2]), t))

    def face(x, y, z, r, t):
        """A picture that looks back at the crew."""
        put((x - r, y - r, z), (x + r, y + r, z + 0.02), "#2")
        out[-1]["faces"]["north"] = {"uv": [0, 0, 16, 16], "texture": t}

    # Floor, ceiling, back wall, the sides around the portholes and the front around the window.
    put((-0.85, -0.85, -0.85), (0.85, -0.78, 0.5), "#6")
    put((-0.85, 0.78, -0.85), (0.85, 0.85, 0.5))
    put((-0.85, -0.78, -0.85), (0.85, 0.78, -0.8))
    for s in (-1, 1):
        for y0, y1, z0, z1 in ((-0.78, -0.24, -0.8, 0.5), (0.24, 0.78, -0.8, 0.5), (-0.24, 0.24, -0.8, -0.3), (-0.24, 0.24, 0.18, 0.5)):
            put((s * 0.8, y0, z0), (s * 0.85, y1, z1))
        # Rings of the portholes, ribs and pipes.
        for y0, y1, z0, z1 in ((-0.3, -0.24, -0.36, 0.24), (0.24, 0.3, -0.36, 0.24), (-0.24, 0.24, -0.36, -0.3), (-0.24, 0.24, 0.18, 0.24)):
            put((s * 0.76, y0, z0), (s * 0.8, y1, z1), "#2")
        put((s * 0.74, -0.78, 0.36), (s * 0.8, 0.78, 0.44), "#1")
        put((s * 0.74, -0.78, -0.5), (s * 0.8, 0.78, -0.42), "#1")
        put((s * 0.66, 0.68, -0.8), (s * 0.72, 0.74, 0.5), "#2")
        put((s * 0.56, 0.7, -0.8), (s * 0.6, 0.74, 0.5), "#11" if s > 0 else "#1")
        put((s * 0.7, -0.78, 0.42), (s * 0.85, 0.78, 0.5))
        # A seat, clear of the knees.
        put((s * 0.2, -0.78, -0.42), (s * 0.52, -0.66, -0.1), "#1")
        put((s * 0.14, -0.66, -0.5), (s * 0.58, -0.56, 0.0), "#4")
        put((s * 0.14, -0.56, -0.62), (s * 0.58, 0.16, -0.54), "#4")
        put((s * 0.24, 0.18, -0.62), (s * 0.48, 0.34, -0.55), "#5")
        put((s * 0.61, -0.36, -0.46), (s * 0.67, -0.3, -0.04), "#6")
    put((-0.7, 0.7, 0.42), (0.7, 0.78, 0.5))
    put((-0.16, 0.72, -0.3), (0.16, 0.78, 0.02), "#1")
    put((-0.12, 0.7, -0.26), (0.12, 0.72, -0.02), "#3")
    # The hatch above the back.
    put((-0.26, 0.74, -0.74), (0.26, 0.78, -0.36), "#2")
    # The panel: a shelf across, the pilot's instruments to the left, the sounder to the right, levers between them.
    put((-0.74, -0.78, 0.4), (0.74, -0.16, 0.5), "#6")
    put((-0.74, -0.2, 0.3), (0.74, -0.14, 0.5), "#1")
    put((0.05, -0.14, 0.4), (0.7, 0.07, 0.48), "#6")
    put((0.03, 0.07, 0.38), (0.72, 0.09, 0.5), "#2")
    for i, t in enumerate(("#7", "#8", "#9")):
        face(0.58 - i * 0.21, -0.035, 0.38, 0.095, t)
    put((-0.62, -0.14, 0.4), (-0.2, 0.1, 0.48), "#1")
    face(-0.41, -0.02, 0.38, 0.11, "#10")
    for i in range(3):
        put((-0.255, -0.1 + i * 0.07, 0.385), (-0.225, -0.07 + i * 0.07, 0.4), ("#11", "#4", "#12")[i])
        put((-0.595, -0.1 + i * 0.07, 0.385), (-0.565, -0.07 + i * 0.07, 0.4), ("#12", "#12", "#4")[i])
    put((-0.13, -0.14, 0.36), (0.0, -0.1, 0.46), "#2")
    model("entity", "bathyscaphe_inside", {"textures": tex, "elements": out})
    model("entity", "bathyscaphe_needle", {"textures": {"0": M + "block/redstone_block", "particle": M + "block/redstone_block"}, "elements": [scaled((-0.007, 0, -0.004), (0.007, 0.07, 0.004))]})
    model("entity", "bathyscaphe_lever", {"textures": {"0": L + "block/steel", "1": M + "block/redstone_block", "particle": L + "block/steel"}, "elements": [scaled((-0.012, 0, -0.012), (0.012, 0.14, 0.012)), scaled((-0.03, 0.13, -0.03), (0.03, 0.18, 0.03), "#1")]})


# ---- people ----------------------------------------------------------------------------------------------------

BOXES = {"head": (0, 0, 8, 8, 8), "hat": (32, 0, 8, 8, 8), "body": (16, 16, 8, 12, 4), "coat": (16, 32, 8, 12, 4), "arm_r": (40, 16, 4, 12, 4), "arm_l": (32, 48, 4, 12, 4), "sleeve_r": (40, 32, 4, 12, 4),
         "sleeve_l": (48, 48, 4, 12, 4), "leg_r": (0, 16, 4, 12, 4), "leg_l": (16, 48, 4, 12, 4), "boot_r": (0, 32, 4, 12, 4), "boot_l": (0, 48, 4, 12, 4)}


def person(name, skin, hair, coat, trim, trousers, boots, face, extra):
    px, a = np.zeros((64, 64, 3)), np.zeros((64, 64))
    r = rng("settler" + name)

    def paint(part, what):
        u, v, w, h, d = BOXES[part]
        faces = {"up": (u + d, v, w, d), "down": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + d + w + d, v + d, w, h)}
        for f, (x0, y0, fw, fh) in faces.items():
            for y in range(fh):
                for x in range(fw):
                    c = what(f, x, y, fw, fh)
                    if c is not None:
                        shade = 0.93 + 0.12 * r.random() - (0.1 if f in ("left", "right") else 0) - (0.16 if f == "down" else 0) - 0.012 * y
                        px[y0 + y, x0 + x] = np.array(c) * shade
                        a[y0 + y, x0 + x] = 255

    def head(f, x, y, w, h):
        if f == "front":
            got = face(x, y)
            if got is not None:
                return got
            return hair if y == 0 or y == 1 and x in (0, 7) else skin
        if f == "up" or f == "back" and y < 7:
            return hair
        if f in ("left", "right"):
            back = x < 5 if f == "right" else x > 2
            return hair if y < 3 or back and y < 6 else skin
        return skin
    paint("head", head)
    paint("body", lambda f, x, y, w, h: trim if f == "front" and x in (3, 4) else (60, 44, 32) if y == 9 else coat)
    for s in "rl":
        paint(f"arm_{s}", lambda f, x, y, w, h: skin if y > 10 or f == "down" else trim if y in (9, 10) else coat)
        paint(f"leg_{s}", lambda f, x, y, w, h: boots if y > 7 or f == "down" else trousers)
        paint(f"boot_{s}", lambda f, x, y, w, h: trim if y in (6, 7) and f not in ("up", "down") else None)
    # Fur along the hem and at the collar.
    paint("coat", lambda f, x, y, w, h: trim if f not in ("up", "down") and (y < 2 or y > 10) else None)
    for part, what in extra.items():
        paint(part, what)
    save(f"{ASSETS}/textures/entity/settler_{name}.png", px, a)


def people():
    fair, tan, dark = (226, 178, 146), (196, 142, 104), (122, 80, 56)

    def eyes(colour, brow, more=lambda x, y: None):
        def face(x, y):
            got = more(x, y)
            if got is not None:
                return got
            if y == 4 and x in (1, 6):
                return (244, 244, 244)
            if y == 4 and x in (2, 5):
                return colour
            if y == 3 and x in (1, 2, 5, 6):
                return brow
            if y == 5 and x in (3, 4):
                return (188, 134, 104) if brow != (30, 22, 20) else (96, 60, 42)
            return None
        return face
    beard = (96, 60, 34)
    fur = (206, 190, 164)
    person("hunter", fair, beard, (112, 82, 52), fur, (84, 72, 56), (52, 38, 28), eyes((70, 110, 84), beard, lambda x, y: beard if y >= 6 and not (y == 6 and x in (3, 4)) or y == 5 and x in (0, 7) else None),
           {"hat": lambda f, x, y, w, h: fur if f not in ("up", "down") and y in (0, 1, 2) and not (f == "front" and y == 2) else (134, 104, 72) if f == "up" else fur if f in ("left", "right") and y < 7 and 2 < x < 6 else None})
    red = (178, 78, 38)
    person("biologist", fair, red, (62, 112, 82), (226, 222, 210), (72, 78, 92), (70, 52, 40), eyes((62, 96, 150), red, lambda x, y: (52, 46, 44) if y == 4 and x in (0, 3, 4, 7) or y == 5 and x in (1, 2, 5, 6) else (196, 96, 88) if y == 6 and x in (3, 4) else None),
           {"hat": lambda f, x, y, w, h: red if f == "back" and 2 < x < 6 or f == "up" and y < 3 or f in ("left", "right") and y > 5 and (x < 3 if f == "right" else x > 4) else None})
    grey = (182, 180, 176)
    person("cartographer", tan, grey, (56, 80, 128), (214, 186, 120), (66, 62, 70), (44, 36, 34), eyes((74, 58, 42), grey, lambda x, y: grey if y == 6 and 1 < x < 6 else (170, 110, 84) if y == 7 and x in (3, 4) else None),
           {"hat": lambda f, x, y, w, h: (44, 62, 104) if f == "up" or f not in ("up", "down") and y in (0, 1) else (214, 186, 120) if f not in ("up", "down") and y == 2 else None,
            "coat": lambda f, x, y, w, h: (192, 62, 48) if f not in ("up", "down") and y < 3 or f == "front" and x == 5 and y < 8 else (214, 186, 120) if f not in ("up", "down") and y > 10 else None})
    black = (30, 22, 20)
    person("mechanic", dark, black, (206, 122, 38), (74, 78, 84), (58, 66, 84), (40, 38, 40), eyes((60, 40, 28), black, lambda x, y: (150, 84, 70) if y == 6 and 1 < x < 6 else None),
           {"hat": lambda f, x, y, w, h: ((120, 200, 226) if f == "front" and x in (1, 2, 5, 6) else (66, 60, 58)) if f not in ("up", "down") and y in (1, 2) else None,
            "coat": lambda f, x, y, w, h: (150, 156, 160) if f == "front" and x in (1, 6) and y < 7 else (74, 78, 84) if f not in ("up", "down") and y in (8, 9) else None})


def items():
    gold = [(120, 70, 20), (186, 116, 34), (232, 166, 62), (252, 214, 120)]

    def mark(x, y):
        d = math.hypot(x, y)
        if d > 5.9:
            return None
        if d > 4.7:
            return tone(gold, 0.7 - (x + y) * 0.06)
        # A mountain under a star.
        if y > 2.6 - 0 and abs(x) < 4 or y > -1 + abs(x + 0.8) * 1.1 and y < 3:
            return (236, 244, 250) if y < 0.4 + abs(x + 0.8) * 0.3 else (86, 132, 168)
        if abs(x - 2) < 0.8 and abs(y + 2.6) < 0.8:
            return (255, 240, 170)
        return (34, 58, 88)
    shape("expedition_mark", mark, (60, 34, 12))

    def spool(x, y):
        if abs(y) > 4.6 and abs(y) < 6.4 and abs(x) < 5.6:
            return tone([(96, 66, 40), (130, 92, 56), (164, 120, 76)], 0.6 - x * 0.07)
        if abs(y) <= 4.6 and abs(x) < 4.6 - 0.05 * y * y * 0.3:
            return tone([(44, 48, 54), (72, 78, 86), (112, 120, 128), (168, 176, 180)], (0.75 if int(y + 20) % 2 else 0.35) - abs(x) * 0.05)
        return None
    shape("cable_spool", spool)

    def craft(x, y):
        d = math.hypot(x + 0.4, y - 0.2)
        if d < 5.4:
            if math.hypot(x + 1.6, y) < 2.7:
                return (222, 246, 255) if math.hypot(x + 2.4, y + 1) < 0.9 else (96, 182, 226)
            if math.hypot(x + 1.6, y) < 3.6:
                return (196, 116, 74)
            return tone([(140, 66, 18), (188, 96, 26), (224, 128, 42), (244, 164, 74)], 0.7 - (x + y) * 0.06)
        if abs(y) < 0.8 and 4.5 < x < 6.6 or 5.8 < x < 6.9 and abs(y) < 3 or y > 5 and abs(x) < 5 and y < 6.6:
            return (108, 118, 126)
        return None
    shape("bathyscaphe", craft, (40, 26, 18))
    for n in ("expedition_mark", "cable_spool", "bathyscaphe"):
        model("item", n, {"parent": M + "item/generated", "textures": {"layer0": L + f"item/{n}"}})


def recipes(shaped):
    shaped("expedition_board", ["PCP", "SSS", "L L"], {"P": M + "paper", "C": M + "compass", "S": M + "spruce_planks", "L": M + "stick"}, 1, "misc")
    shaped("cable_pylon", ["III", " C ", "III"], {"I": M + "iron_ingot", "C": M + "copper_block"}, 2, "misc")
    shaped("cable_spool", ["CCC", "CSC", "CCC"], {"C": M + "chain", "S": M + "stick"}, 1, "misc")


NAMES = {
    "block": {"expedition_board": ("Expedition Board", "Доска экспедиции"), "cable_pylon": ("Cable Pylon", "Опора канатной дороги")},
    "item": {"expedition_mark": ("Expedition Mark", "Жетон экспедиции"), "cable_spool": ("Cable Spool", "Катушка троса"),
             "cable_spool.about": ("Use on one pylon, then on another", "ПКМ по одной опоре, затем по другой"),
             "bathyscaphe": ("Bathyscaphe", "Батискаф"), "bathyscaphe.about": ("For two. W: ahead, Space: up, Sprint: down. Repair with iron", "На двоих. W: вперёд, пробел: вверх, бег: вниз. Чинится железом")},
    "entity": {"settler": ("Settler", "Поселенец"), "settler.0": ("Hunter", "Охотник"), "settler.1": ("Biologist", "Биолог"), "settler.2": ("Cartographer", "Картограф"), "settler.3": ("Mechanic", "Механик"),
               "cable_cabin": ("Cable Cabin", "Кабина канатной дороги"), "bathyscaphe": ("Bathyscaphe", "Батискаф")},
    "gui": {
        "station": ("Polar Station", "Полярная станция"), "station.nowhere": ("There is no polar station here. Look for a hut on the glacier", "Здесь нет полярной станции. Ищите избу на леднике"),
        "station.far": ("The station of this cavern is at %s, %s", "Станция этой пещеры стоит на %s, %s"), "station.renown": ("Errands done: %s", "Поручений: %s"),
        "station.stage.1": ("Repair the hut. A hunter will come", "Починить избу. Приедет охотник"), "station.stage.2": ("Build a laboratory. A biologist will come", "Построить лабораторию. Приедет биолог"),
        "station.stage.3": ("Build a tower of maps. A cartographer will come", "Построить башню карт. Приедет картограф"), "station.stage.4": ("Build a workshop. A mechanic will come", "Построить мастерскую. Приедет механик"),
        "station.building": ("Under construction. Stay near and watch", "Идёт стройка. Побудьте рядом"), "station.complete": ("The station is complete. Everybody is here", "Станция отстроена. Все на месте"),
        "station.give": ("Contribute", "Внести припасы"), "station.away": ("not here yet", "ещё не приехал"), "station.asleep": ("%s is asleep. Come back in the morning", "%s спит. Приходите утром"),
        "station.need.logs": ("Logs", "Брёвна"), "station.need.wool": ("Wool", "Шерсть"), "station.need.coals": ("Coal", "Уголь"), "station.need.planks": ("Planks", "Доски"), "station.need.stones": ("Stone Bricks", "Каменные кирпичи"),
        "station.begun.1": ("Work on the hut begins", "Начался ремонт избы"), "station.begun.2": ("Work on the laboratory begins", "Началась стройка лаборатории"), "station.begun.3": ("Work on the tower begins", "Началась стройка башни"),
        "station.begun.4": ("Work on the workshop begins", "Началась стройка мастерской"),
        "station.done.1": ("There is smoke over the hut again: the hunter has moved in", "Над избой снова дым: приехал охотник"), "station.done.2": ("Green behind glass: the biologist has moved in", "За стеклом зелень: приехал биолог"),
        "station.done.3": ("Light in the tower: the cartographer has moved in", "В башне свет: приехал картограф"), "station.done.4": ("Hammering in the workshop: the mechanic has moved in", "В мастерской стучит молоток: приехал механик"),
        "station.hand": ("Hand over", "Отдать"), "station.claim": ("Report", "Доложить"), "station.trade": ("Trade", "Торговать"), "station.swap": ("Another", "Другое"),
        "station.errand": ("Errand", "Поручение"), "station.pay": ("Pay: %s", "Плата: %s"),
        "station.ready": ("%s: done, come and report", "%s: готово, можно доложить"), "station.counted": ("%s: %s of %s", "%s: %s из %s"),
        "station.task.bring": ("Bring: %s, %s pcs", "Принести: %s, %s шт."), "station.task.hunt": ("Hunt down: %s, %s", "Добыть на охоте: %s, %s"), "station.task.watch": ("Observe with the journal in your bag: %s, %s", "Понаблюдать с журналом в сумке: %s, %s"),
        "station.task.look": ("Observe: %s, %s", "Понаблюдать: %s, %s"),
        "station.task.visit": ("Reach: %s", "Дойти: %s"), "station.task.ride": ("Ride %s blocks by cable", "Проехать по канатке %s блоков"),
        "station.hello.hunter.0": ("Wipe your boots. And tell me what you have seen down there.", "Ноги вытри. И расскажи, кого видел внизу."),
        "station.hello.hunter.1": ("The dakotaraptors were loud last night. Somebody should have a word with them.", "Дакотарапторы ночью орали. Кто-то должен с ними поговорить."),
        "station.hello.hunter.2": ("Hide for me, marks for you. An honest trade.", "Мне шкуры, тебе жетоны. Честный обмен."),
        "station.hello.biologist.0": ("Did you know they sing in the morning? Please don't shoot before I have it written down.", "Знаете, что они поют по утрам? Не стреляйте, пока я не запишу."),
        "station.hello.biologist.1": ("Two seconds of patience, and you see more than in a year with a rifle.", "Две секунды терпения, и увидишь больше, чем за год с ружьём."),
        "station.hello.biologist.2": ("Mind the ferns. They are older than your town.", "Осторожно, папоротники. Они старше вашего города."),
        "station.hello.cartographer.0": ("My map ends where your footprints begin.", "Моя карта кончается там, где начинаются ваши следы."),
        "station.hello.cartographer.1": ("Go and look, come back, tell me. That is all of geography.", "Сходить, посмотреть, вернуться, рассказать. Вот и вся география."),
        "station.hello.cartographer.2": ("There is a white spot left in the corner. It bothers me.", "В углу осталось белое пятно. Не даёт мне покоя."),
        "station.hello.mechanic.0": ("Climbing is for goats. Give me two pylons and a cable.", "Лазать по скалам козам положено. Дайте две опоры и трос."),
        "station.hello.mechanic.1": ("It holds the weight of the Abyss. I have tested it. In a barrel.", "Давление Бездны держит. Я проверил. В бочке."),
        "station.hello.mechanic.2": ("If it rattles, it runs.", "Гремит, значит едет."),
        "tide_lock": ("%s of %s levers stand right. The stone eyes in the flooded hall show how", "Верно стоят %s из %s рычагов. Как надо, показывают каменные очи в затопленном зале"),
        "cable.first": ("First pylon chosen. Now the second one", "Первая опора выбрана. Теперь вторая"), "cable.done": ("The cable is up. Take a seat in the cabin", "Канат натянут. Садитесь в кабину"),
        "cable.lost": ("The first pylon is gone", "Первой опоры больше нет"), "cable.length": ("%s blocks. A cable reaches from %s to %s", "%s блоков. Трос берёт от %s до %s"), "cable.there": ("These two are joined already", "Эти опоры уже связаны"),
        "cable.full": ("A pylon carries two cables at most", "Опора держит не больше двух тросов"), "cable.blocked": ("In the way: %s at %s, %s, %s", "Мешает: %s на %s, %s, %s"),
        "cable.none": ("No cable here yet. Use a spool", "Троса ещё нет. Нужна катушка"), "cable.here": ("The cabin is here", "Кабина здесь"), "cable.comes": ("The cabin is coming", "Кабина едет"), "cable.busy": ("Somebody is riding", "Кабина занята"),
        "bathyscaphe": ("Depth: %s   Hull: %s %%", "Глубина: %s   Корпус: %s %%"), "bathyscaphe.broken": ("The hull is broken. Repair it with iron on an anvil", "Корпус пробит. Почините железом на наковальне"), "bathyscaphe.room": ("Not enough room", "Мало места"),
    },
}
BOOK = {
    "station": ("Polar Station", "Полярная станция"),
    "station.1": ("Huts of polar explorers stand on the glacier. In each hangs a board. Read it: the first hut you begin with becomes the station of this cavern.\n\nBring what the board asks for. When all is there, the house builds itself and somebody moves in.",
                  "На леднике стоят избы полярников. В каждой есть доска. Прочтите её: изба, с которой вы начнёте, станет станцией этой пещеры.\n\nПринесите то, что просит доска. Когда всё собрано, дом строится сам, и в нём кто-то поселяется."),
    "station.2": ("Hunter, biologist, cartographer and mechanic give out errands and pay in marks. Marks buy maps, eggs, gear and machines.\n\nThe station belongs to all players: supplies and deeds add up.",
                  "Охотник, биолог, картограф и механик дают поручения и платят жетонами. За жетоны можно купить карты, яйца, снаряжение и машины.\n\nСтанция общая для всех игроков: припасы и дела складываются."),
    "cable": ("Cable Ways", "Канатные дороги"),
    "cable.1": ("Two pylons and a spool: use the spool on one, then on the other. Up to 160 blocks, also straight up as a lift.\n\nThe arm points away from you when you place it. Let it stick out over the edge.",
                "Две опоры и катушка: щёлкните катушкой по одной, потом по другой. До 160 блоков, можно и вертикально, как лифт.\n\nСтрела смотрит от вас, когда вы ставите опору. Пусть торчит над обрывом."),
    "cable.2": ("Sit down in the cabin and it leaves by itself. It holds four. Use a pylon to call it.", "Сядьте в кабину, и она поедет сама. Мест четыре. Щёлкните по опоре, чтобы вызвать её."),
    "bathyscaphe": ("Bathyscaphe", "Батискаф"),
    "bathyscaphe.1": ("The mechanic sells it. Two people sit dry in it, the Abyss does not crush them, and the lamp lights the way. Blows hit the hull instead of you.\n\nW: where you look. Space: up. Sprint key: down.",
                      "Его продаёт механик. Внутри сухо и хватит места двоим, Бездна не давит, а лампа освещает путь. Удары достаются корпусу, не вам.\n\nW: куда смотрите. Пробел: вверх. Клавиша бега: вниз."),
    "bathyscaphe.2": ("It picks up what lies near. Hit it while it is empty to pack it up. Iron repairs the hull. Sneak and use to switch the lamp.", "Подбирает то, что лежит рядом. Ударьте пустой батискаф, чтобы забрать его. Железо чинит корпус. Присядьте и щёлкните, чтобы включить или погасить лампу."),
}
HANDED = {
    "station": ("root", "expedition_board", "goal", ("stage1", "stage2", "stage3", "stage4"), (("Somebody Lives Here", "Complete all four houses of the polar station"), ("Здесь живут", "Отстройте все четыре дома полярной станции"))),
    "errand": ("station", "expedition_mark", "task", ("done",), (("Payday", "Do an errand for one of the settlers"), ("День выплаты", "Выполните поручение поселенца"))),
    "renown": ("errand", "guide_book", "challenge", ("done",), (("One of Us", "Twelve errands done at one station"), ("Свой человек", "Двенадцать поручений на одной станции"))),
    "cable": ("station", "cable_pylon", "goal", ("done",), (("Over the Edge", "Ride a cable way of 40 blocks or more"), ("Через край", "Проедьте по канатной дороге длиной от 40 блоков"))),
    "bathyscaphe": ("station", "bathyscaphe", "goal", ("done",), (("Dry Feet", "Reach a depth of 60 blocks in the bathyscaphe"), ("С сухими ногами", "Погрузитесь на 60 блоков в батискафе"))),
}


def add():
    for kind, names in NAMES.items():
        content.NAMES.setdefault(kind, {}).update(names)
    content.BOOK.update(BOOK)
    depths.TAGS["block/mineable/pickaxe"] = depths.TAGS.get("block/mineable/pickaxe", ()) + ("cable_pylon",)
    import texts
    texts.TITLES.update({n: v[4] for n, v in HANDED.items()})
    guide = {c: entries for c, _, entries in content.GUIDE}
    guide["world"].append(("station", "expedition_board", [T("station.1"), R("expedition_board"), T("station.2")]))
    guide["gear"].extend([("cable", "cable_pylon", [T("cable.1"), R("cable_pylon", "cable_spool"), T("cable.2")]), ("bathyscaphe", "bathyscaphe", [T("bathyscaphe.1"), T("bathyscaphe.2")])])


def run():
    blocks()
    vehicles()
    people()
    items()
    for n, (parent, icon, frame, criteria, _) in HANDED.items():
        dump(f"{DATA}/lostworld/advancement/{n}.json", {"parent": L + parent, "display": {"icon": {"id": L + icon}, "title": {"translate": f"advancement.lostworld.{n}"},
            "description": {"translate": f"advancement.lostworld.{n}.text"}, "frame": frame}, "criteria": {c: {"trigger": "minecraft:impossible"} for c in criteria}})
