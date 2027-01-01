"""The sets of armour as they are worn, all but the Pathfinder one: shapes and skins. Writes client/model/ArmourShapes.java and textures/entity/<set>_<layer>[_glow].png.

Kept as plain as the armour of the game: one texel to a unit, two or three tones to a surface, one or two things to remember about each set.
Everything is measured in model units, y down, the front towards -z. A part marked both= is drawn for the right side and mirrored to the left."""
import math
import numpy as np
from generate_assets import ASSETS, ROOT, save
from icons import BONE, CHITIN, COAL, DUSK, EMBER, GOLD, HIDE, LIGHT, PEARL, RED, SEA, SHELL, STORM, TEAL

Z, SIZE = 1, 64
WALLS = ("front", "back", "left", "right")


def faces(u, v, w, h, d):
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


class Stuff:
    """A ramp and the tone it rests on; kind says what happens at the edges. Gives (colour, shines)."""
    def __init__(self, ramp, level=3, kind="plain", hem=None):
        self.ramp, self.level, self.kind, self.hem = ramp, level, kind, hem

    def __call__(self, side, i, j, w, h, ox, oy):
        v, k = self.level + {"top": 1, "bottom": -1}.get(side, 0), self.kind
        if k == "glow":
            return self.ramp[5 - min(2, j * 3 // max(1, h))], True
        if k == "ribs":
            v += (1 if i % 2 == 0 else 0) + (-1 if h > 2 and j == h - 1 else 0)
        elif k == "rings":
            v += -1 if j % 4 == 3 else 0
        elif k == "plate":
            v += 1 if j == 0 or i == 0 and j < h - 1 else -1 if j == h - 1 or i == w - 1 else 0
        elif h > 2 and side not in ("top", "bottom"):
            # Cloth and leather: paler at the top, darker at the hem.
            v += 1 if j == 0 else -1 if j == h - 1 else 0
        if self.hem and j == h - 1 and side not in ("top", "bottom"):
            return self.hem[3], False
        return self.ramp[max(0, min(5, v))], False


class Skin:
    def __init__(self):
        self.px, self.lit = np.zeros((SIZE, SIZE, 4)), np.zeros((SIZE, SIZE, 4))

    def put(self, face, x, y, c, shines=False):
        self.px[face[1] + y, face[0] + x] = (*c, 255)
        self.lit[face[1] + y, face[0] + x] = (*c, 255) if shines else (0, 0, 0, 0)

    def area(self, face, side, stuff, x0=0, y0=0, w=None, h=None):
        w, h = face[2] - x0 if w is None else w, face[3] - y0 if h is None else h
        for j in range(h):
            for i in range(w):
                self.put(face, x0 + i, y0 + j, *stuff(side, i, j, w, h, face[0] + x0, face[1] + y0))

    def box(self, f, stuff):
        for side, face in f.items():
            self.area(face, side, stuff)

    def ring(self, f, stuff, y, h):
        for side in WALLS:
            self.area(f[side], side, stuff, 0, y, None, h)

    def clear(self, face, x0=0, y0=0, w=None, h=None):
        x, y, w, h = face[0] + x0, face[1] + y0, face[2] - x0 if w is None else w, face[3] - y0 if h is None else h
        self.px[y:y + h, x:x + w] = self.lit[y:y + h, x:x + w] = 0

    def draw(self, face, x0, y0, rows, ramps, shines=""):
        """Pixels by hand, written like the pictures in icons.py."""
        colors = {k: c for keys, ramp in zip(("123456", "abcdef", "ABCDEF"), ramps) for k, c in zip(keys, ramp)}
        for j, row in enumerate(rows):
            for i, ch in enumerate(row):
                if ch != ".":
                    self.put(face, x0 + i, y0 + j, colors[ch], ch in shines)


HEAD, BODY, ARM, LEG = faces(0, 0, 8, 8, 8), faces(16, 16, 8, 12, 4), faces(40, 16, 4, 12, 4), faces(0, 16, 4, 12, 4)


def part(on, stuff, box, pivot=(0, 0, 0), turn=(0, 0, 0), both=False):
    return {"on": on, "stuff": stuff, "box": box, "pivot": pivot, "turn": turn, "both": both or on in ("arm", "leg")}


def base(s, hood, coat, sleeve, boot, belt, face=True):
    """The close fitting shell: hood, coat with a belt, sleeves to the wrist, boots to the knee."""
    s.box(HEAD, hood)
    s.clear(HEAD["bottom"])
    if face:
        s.clear(HEAD["front"], 1, 3, 6, 5)
    s.box(BODY, coat)
    s.ring(BODY, belt, 9, 1)
    s.box(ARM, sleeve)
    s.clear(ARM["bottom"])
    s.box(LEG, boot)
    s.clear(LEG["top"])
    for side in WALLS:
        s.clear(ARM[side], 0, 11)
        s.clear(LEG[side], 0, 0, None, 6)
        s.area(LEG[side], side, boot, 0, 6)


def trousers(s, cloth, belt):
    s.ring(BODY, cloth, 9, 3)
    s.ring(BODY, belt, 9, 1)
    s.box(LEG, cloth)
    s.clear(LEG["bottom"])
    for side in WALLS:
        s.clear(LEG[side], 0, 10)


# ---- the sets --------------------------------------------------------------------------------------------------------

def chitin():
    """The back of a millipede over dark leather: smooth rings, two feelers."""
    shell, hide, rim = Stuff(CHITIN, 3, "rings"), Stuff(HIDE, 1), Stuff(CHITIN, 4)

    def outer(s):
        base(s, Stuff(CHITIN, 3), hide, hide, hide, rim)
        s.ring(HEAD, rim, 2, 1)
        s.ring(HEAD, Stuff(CHITIN, 2), 3, 1)
        s.clear(HEAD["front"], 1, 3, 6, 5)
        s.area(BODY["front"], "front", shell, 1, 0, 6, 8)
        s.ring(ARM, Stuff(CHITIN, 3), 8, 3)
        s.area(LEG["front"], "front", Stuff(CHITIN, 3), 0, 8, 4, 4)

    def inner(s):
        trousers(s, hide, rim)
        s.area(LEG["front"], "front", Stuff(CHITIN, 3), 0, 2, 4, 4)
    return outer, [part("head", rim, (-0.5, -5, -0.5, 1, 5, 1), (-2.5, -8.6, -4), (0.35, 0, -0.45), True), part("body", shell, (-4, 0, 0, 8, 8, 2), (0, -0.4, 2.9)),
                   part("arm", shell, (-5, -4, -3.5, 6, 4, 7), turn=(0, 0, -0.06))], inner, []


def firewalker():
    """Black stone, closed helmet with burning eyes, horns, a fire in the chest."""
    rock, hide = Stuff(COAL, 2, "plate"), Stuff(RED, 0)

    def outer(s):
        base(s, rock, hide, hide, rock, Stuff(COAL, 1), False)
        s.draw(HEAD["front"], 0, 3, ["44333332", "1de11ed1", "11111111", "43333332", "32122122"], (COAL, EMBER), "de")
        s.area(BODY["front"], "front", rock, 0, 0, 8, 8)
        s.area(BODY["back"], "back", rock, 0, 0, 8, 8)
        s.draw(BODY["front"], 2, 2, [".cd.", "cffd", "ceed", ".dc."], (COAL, EMBER), "cdef")
        s.ring(ARM, rock, 7, 4)
        for side in WALLS:
            s.draw(LEG[side], 0, 11, ["dcdd"], (COAL, EMBER), "cd")

    def inner(s):
        trousers(s, hide, Stuff(COAL, 1))
        s.area(LEG["front"], "front", rock, 0, 2, 4, 5)
    horn = Stuff(BONE, 3)
    return outer, [part("head", horn, (-3, -1, -1, 3, 2, 2), (-4.6, -6.6, -1), (0, 0, 0.3), True), part("head", Stuff(EMBER, 3, "glow"), (-1, -4, -1, 2, 4, 2), (-7, -7, -1), (0, 0, 0.1), True), part("arm", rock, (-5, -4, -3.5, 6, 5, 7), turn=(0, 0, -0.1))], inner, []


def rider():
    """A red coat with a golden hem, a scarf, goggles and a feather on a leather cap."""
    cloth, hide, gold = Stuff(RED, 2, hem=GOLD), Stuff(HIDE, 2), Stuff(GOLD, 3)
    scarf = Stuff(SEA, 3)

    def outer(s):
        base(s, hide, Stuff(RED, 2), Stuff(RED, 2), hide, Stuff(HIDE, 1))
        s.area(BODY["front"], "front", gold, 4, 2, 1, 7)
        s.draw(BODY["front"], 3, 9, ["55"], (GOLD,))
        s.ring(ARM, hide, 8, 3)
        s.ring(LEG, Stuff(HIDE, 4), 6, 1)
    lens = Stuff(GOLD, 3, "plate")

    def inner(s):
        trousers(s, Stuff(HIDE, 3), Stuff(HIDE, 1))
    return outer, [part("head", lens, (-4, -8, -6, 8, 3, 1)), part("head", Stuff(RED, 4), (-0.5, -7, -1, 1, 7, 2), (5, -6, 1), (-0.6, 0, 0.25)),
                   part("body", scarf, (-4, -1.4, -3.6, 8, 3, 7)), part("body", Stuff(SEA, 3, hem=GOLD), (-1.5, 0, 0, 3, 7, 1), (1.5, 0.6, 3), (0.14, 0, 0))], inner, \
        [part("leg", cloth, (-3, 1, -3, 5, 5, 6))]


def shadow():
    """A violet hood and cloak over black, nothing in the hood but two eyes."""
    cloth, black = Stuff(DUSK, 2), Stuff(COAL, 1)

    def outer(s):
        base(s, cloth, black, black, black, Stuff(DUSK, 3), False)
        s.draw(HEAD["front"], 0, 0, ["44444443", "31111112", "31111112", "3cf11fc2", "31111112", "31111112", "31111112", "32111122"], (DUSK, STORM), "cf")
        s.draw(BODY["front"], 3, 9, ["ed"], (DUSK, STORM), "ed")
        s.ring(ARM, Stuff(DUSK, 3), 8, 1)
        s.ring(LEG, Stuff(DUSK, 3), 6, 1)
    return outer, [part("head", cloth, (-3, -2, 0, 6, 5, 3), (0, -6.6, 4), (-0.5, 0, 0)), part("body", cloth, (-5, 0, 0, 10, 14, 1), (0, -0.6, 3), (0.08, 0, 0)), part("arm", cloth, (-5, -4, -3.5, 6, 5, 7), turn=(0, 0, -0.05))], \
        lambda s: trousers(s, black, Stuff(DUSK, 3)), []


def shellguard():
    """Scallops over dark green cloth, pearls for buttons."""
    shell, cloth, pearl = Stuff(SHELL, 3, "ribs"), Stuff(TEAL, 2), Stuff(PEARL, 4)

    def outer(s):
        base(s, cloth, cloth, cloth, cloth, pearl)
        s.ring(HEAD, pearl, 2, 1)
        s.ring(HEAD, shell, 0, 2)
        s.draw(BODY["front"], 0, 0, ["65656543", "54545432", ".545432.", ".434321.", "..4321..", "...fe..."], (SHELL, PEARL), "")
        s.draw(BODY["front"], 3, 9, ["fe"], (TEAL, LIGHT), "fe")
        s.ring(ARM, shell, 8, 3)
        s.area(LEG["front"], "front", shell, 0, 8, 4, 4)
    fan = [part("head", ((".5.66.5.", "56456546", "45456545", ".445544.", "..3443.."), (SHELL,)), (-4, -5, 0, 8, 5, 1), (0, -8.9, -5), (-0.15, 0, 0))]
    return outer, fan + [part("body", shell, (-4, 0, 0, 8, 9, 2), (0, -0.4, 2.9)), part("arm", shell, (-5, -4, -3.5, 6, 4, 7), turn=(0, 0, -0.1))], lambda s: trousers(s, cloth, pearl), [part("leg", Stuff(SEA, 2), (-3, 1, -3, 5, 4, 6))]


SETS = {f.__name__: f for f in (chitin, firewalker, rider, shadow, shellguard)}


def unwrap(shapes):
    """Gives every part its place on the sheet, tall ones first, in rows below the vanilla layout and to the right of it."""
    spots, x, y, row = {}, 0, 32, 0
    for n in sorted(range(len(shapes)), key=lambda n: -(shapes[n]["box"][4] + shapes[n]["box"][5])):
        w, h, d = shapes[n]["box"][3:]
        wide, high = 2 * (w + d), h + d
        if x + wide > SIZE:
            x, y, row = 0, y + row, 0
        spots[n] = (x, y)
        x, row = x + wide, max(row, high)
        assert y + high <= SIZE
    return spots


def sheets(name):
    """(skin, shapes with their places) of the outer and the inner layer."""
    outer, plates, inner, straps = SETS[name]()
    out = []
    for layer, (paint, shapes) in enumerate(((outer, plates), (inner, straps))):
        s, spots = Skin(), unwrap(shapes)
        paint(s)
        for n, p in enumerate(shapes):
            p["at"] = spots[n]
            f = faces(*spots[n], *p["box"][3:])
            if isinstance(p["stuff"], tuple):
                # Cut out by hand: one picture, seen from both sides, nothing on the edges.
                s.draw(f["front"], 0, 0, *p["stuff"])
            else:
                s.box(f, p["stuff"])
            if name == "rider" and layer == 0 and n == 0:
                s.draw(f["front"], 1, 1, ["dc..dc"], (GOLD, SEA))
        out.append((s, shapes))
    return out


def run():
    num = lambda v: f"{round(float(v), 4):g}F" if float(v) % 1 else f"{int(v)}"
    cases = []
    for name in SETS:
        cases.append(f'\t\t\tcase "{name}" -> {{')
        for layer, (s, shapes) in enumerate(sheets(name)):
            save(f"{ASSETS}/textures/entity/{name}_{layer + 1}.png", s.px[..., :3], s.px[..., 3])
            save(f"{ASSETS}/textures/entity/{name}_{layer + 1}_glow.png", s.lit[..., :3], s.lit[..., 3])
            # The same skin where the game looks for it, for whatever draws armour its own way.
            save(f"{ASSETS}/textures/models/armor/{name}_layer_{layer + 1}.png", s.px[:32, :, :3], s.px[:32, :, 3])
            cases.append("\t\t\t\tif (!inner) {" if layer == 0 else "\t\t\t\t} else {")
            for p in shapes:
                cases.append(f'\t\t\t\t\t{"pair" if p["both"] else "one"}(root, "{p["on"]}", {p["at"][0]}, {p["at"][1]}, {", ".join(num(v) for v in (*p["box"], *p["pivot"], *p["turn"]))});')
        cases.append("\t\t\t\t}\n\t\t\t}")
    with open(f"{ROOT}/src/client/java/com/lostworld/client/model/ArmourShapes.java", "w", encoding="utf-8", newline="\n") as f:
        f.write(JAVA.replace("CASES", "\n".join(cases)))


JAVA = '''package com.lostworld.client.model;

import net.minecraft.client.model.HumanoidArmorModel;
import net.minecraft.client.model.HumanoidModel;
import net.minecraft.client.model.geom.PartPose;
import net.minecraft.client.model.geom.builders.CubeDeformation;
import net.minecraft.client.model.geom.builders.CubeListBuilder;
import net.minecraft.client.model.geom.builders.LayerDefinition;
import net.minecraft.client.model.geom.builders.MeshDefinition;
import net.minecraft.client.model.geom.builders.PartDefinition;
import net.minecraft.world.entity.LivingEntity;

/** The usual armour shell with the plates, horns, hoods and shells of each set on it. Written by tools/armour.py, which paints the skins as well. */
public final class ArmourShapes {
	private ArmourShapes() {
	}

	public static HumanoidModel<LivingEntity> bake(String set, boolean inner) {
		MeshDefinition mesh = HumanoidArmorModel.createBodyLayer(new CubeDeformation(inner ? 0.5F : 1));
		PartDefinition root = mesh.getRoot();
		if (!inner) {
			// A hair thinner than the body, so that sleeve and coat never fight for the same plane.
			CubeDeformation sleeve = new CubeDeformation(0.96F);
			root.addOrReplaceChild("right_arm", CubeListBuilder.create().texOffs(40, 16).addBox(-3, -2, -2, 4, 12, 4, sleeve), PartPose.offset(-5, 2, 0));
			root.addOrReplaceChild("left_arm", CubeListBuilder.create().texOffs(40, 16).mirror().addBox(-1, -2, -2, 4, 12, 4, sleeve), PartPose.offset(5, 2, 0));
		}
		switch (set) {
CASES
			default -> throw new IllegalArgumentException(set);
		}
		return new HumanoidModel<>(LayerDefinition.create(mesh, 64, 64).bakeRoot());
	}

	private static void one(PartDefinition root, String on, int u, int v, float x, float y, float z, float w, float h, float d, float px, float py, float pz, float rx, float ry, float rz) {
		root.getChild(on).addOrReplaceChild("p" + u + "_" + v, CubeListBuilder.create().texOffs(u, v).addBox(x, y, z, w, h, d), PartPose.offsetAndRotation(px, py, pz, rx, ry, rz));
	}

	/** The same on both sides: arms and legs have a part each, head and body carry both. */
	private static void pair(PartDefinition root, String on, int u, int v, float x, float y, float z, float w, float h, float d, float px, float py, float pz, float rx, float ry, float rz) {
		boolean limb = on.equals("arm") || on.equals("leg");
		one(root, limb ? "right_" + on : on, u, v, x, y, z, w, h, d, px, py, pz, rx, ry, rz);
		root.getChild(limb ? "left_" + on : on).addOrReplaceChild("m" + u + "_" + v, CubeListBuilder.create().texOffs(u, v).mirror().addBox(-x - w, y, z, w, h, d), PartPose.offsetAndRotation(-px, py, pz, rx, -ry, -rz));
	}
}
'''


if __name__ == "__main__":
    run()
