"""The sets of armour as they are worn, all but the Pathfinder one: shapes and skins. Writes client/model/ArmourShapes.java and textures/entity/<set>_<layer>[_glow].png.

Worn, a set looks like its pictures in icons.py: few plain shapes, each with a dark outline, lit from the upper left and darker in clear steps to the lower right.
Shapes are measured in model units, y down, the front towards -z; skins have two texels to a unit. A part marked both= is drawn for the right side and mirrored to the left."""
import math
import numpy as np
from generate_assets import ASSETS, ROOT, save
from icons import CHITIN, COAL, DUSK, EMBER, GOLD, HIDE, KEYS, PEARL, RED, SEA, SHELL, STORM, TEAL

Z, SIZE = 2, 64
WALLS = ("front", "back", "left", "right")


def faces(u, v, w, h, d):
    return {"top": (u + d, v, w, d), "bottom": (u + d + w, v, w, d), "right": (u, v + d, d, h), "front": (u + d, v + d, w, h), "left": (u + d + w, v + d, d, h), "back": (u + 2 * d + w, v + d, w, h)}


class Stuff:
    """A ramp and how it is laid on. Gives (colour, shines) of a texel i, j of a surface w by h."""
    def __init__(self, ramp, kind="plate", hem=None):
        self.ramp, self.kind, self.hem = ramp, kind, hem

    def __call__(self, side, i, j, w, h):
        k, ramp = self.kind, self.ramp
        flat = side in ("top", "bottom")
        if k == "rings" and not flat:
            # Plates one below the other, five texels each.
            n = max(1, round(h / 5))
            row = min(n - 1, j * n // h)
            top, end = math.ceil(row * h / n), math.ceil((row + 1) * h / n)
            j, h = j - top, end - top
        slope = 0.45 * i / max(1, w - 1) + 0.55 * j / max(1, h - 1)
        if k == "glow":
            return ramp[5 - min(3, int(slope * 4))], True
        if k == "soft":
            # Cloth and leather: a wide light, a few short folds, a dark seam below.
            v = 3.9 - 2.1 * slope
            if (i + 2 * (j // 7)) % 6 == 4 and j % 7 > 1:
                v -= 1
            v = 0 if j == h - 1 and not flat else v
        else:
            v = 5.6 - 4.2 * slope
            if k == "ribs":
                v = 5.4 - 2.6 * j / max(1, h - 1) - (0, 0.9, 2.4)[i % 3]
            if (w > 3 and i in (0, w - 1)) or (h > 3 and j in (0, h - 1)):
                v = 0
        v += {"top": 0.5, "bottom": -1.5, "left": -0.4, "right": -0.4}.get(side, 0) if v else 0
        if self.hem and j >= h - 2 and not flat:
            return self.hem[3 if j == h - 2 else 1], False
        return ramp[max(0, min(len(ramp) - 1, int(v)))], False


class Skin:
    def __init__(self):
        self.px, self.lit = np.zeros((SIZE * Z, SIZE * Z, 4)), np.zeros((SIZE * Z, SIZE * Z, 4))

    def put(self, face, x, y, c, shines=False):
        x, y = int(face[0] * Z) + x, int(face[1] * Z) + y
        self.px[y, x] = (*c, 255)
        self.lit[y, x] = (*c, 255) if shines else (0, 0, 0, 0)

    def area(self, face, side, stuff, x0=0, y0=0, w=None, h=None):
        """Covers a piece of a face, counted in texels."""
        w, h = int(face[2] * Z) - x0 if w is None else w, int(face[3] * Z) - y0 if h is None else h
        for j in range(h):
            for i in range(w):
                self.put(face, x0 + i, y0 + j, *stuff(side, i, j, w, h))

    def box(self, f, stuff):
        for side, face in f.items():
            self.area(face, side, stuff)

    def ring(self, f, stuff, y, h):
        for side in WALLS:
            self.area(f[side], side, stuff, 0, y, None, h)

    def clear(self, face, x0=0, y0=0, w=None, h=None):
        x, y, w, h = int(face[0] * Z) + x0, int(face[1] * Z) + y0, int(face[2] * Z) - x0 if w is None else w, int(face[3] * Z) - y0 if h is None else h
        self.px[y:y + h, x:x + w] = self.lit[y:y + h, x:x + w] = 0

    def draw(self, face, x0, y0, rows, ramps, shines=""):
        """Texels by hand, written like the pictures in icons.py."""
        colors = {k: c for keys, ramp in zip(KEYS, ramps) for k, c in zip(keys, ramp)}
        for j, row in enumerate(rows.split()):
            assert len(row) <= int(face[2] * Z) - x0, row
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
        s.clear(HEAD["front"], 2, 6, 12, 10)
    s.box(BODY, coat)
    s.ring(BODY, belt, 18, 3)
    s.box(ARM, sleeve)
    s.clear(ARM["bottom"])
    s.box(LEG, boot)
    s.clear(LEG["top"])
    for side in WALLS:
        s.clear(ARM[side], 0, 21)
        s.clear(LEG[side], 0, 0, None, 11)
        s.area(LEG[side], side, boot, 0, 11)


def trousers(s, cloth, belt):
    s.ring(BODY, cloth, 18, 6)
    s.ring(BODY, belt, 18, 3)
    s.box(LEG, cloth)
    s.clear(LEG["bottom"])
    for side in WALLS:
        s.area(LEG[side], side, cloth, 0, 0, None, 20)
        s.clear(LEG[side], 0, 20)


# ---- the sets --------------------------------------------------------------------------------------------------------

def chitin():
    """The back of a millipede over dark leather: rings, two feelers."""
    plate, rings, hide = Stuff(CHITIN), Stuff(CHITIN, "rings"), Stuff(HIDE[:5], "soft")

    def outer(s):
        base(s, hide, hide, hide, hide, plate)
        s.area(HEAD["top"], "top", plate)
        s.ring(HEAD, plate, 0, 5)
        s.ring(HEAD, plate, 4, 5)
        s.clear(HEAD["front"], 2, 7, 12, 9)
        s.draw(BODY["front"], 0, 0, """
aaa1111111111aaa
add1666555441cba
aed1655544431cba
aed1544443321cba
aed1333322221bba
aed1111111111bba
aed1665555441bba
aed1655444331bba
aed1544433321bba
aed1332222211bba
aed1111111111bba
adc1655554431bba
adc1554443321bba
adc1443333221bba
adcb12222211bbaa
adccb111111bbbaa
adcccccbbbbbbbaa
aaaaaaaaaaaaaaaa""", (CHITIN, HIDE))
        s.ring(ARM, plate, 15, 6)
        s.ring(LEG, plate, 11, 4)
        s.area(LEG["front"], "front", plate, 0, 18, 8, 6)

    def inner(s):
        trousers(s, hide, plate)
        s.area(LEG["front"], "front", plate, 0, 2, 8, 5)
        s.area(LEG["front"], "front", plate, 0, 6, 8, 5)
    return outer, [part("head", plate, (-0.5, -5, -0.5, 1, 5, 1), (-2.5, -8.6, -4), (0.35, 0, -0.45), True), part("head", plate, (-5.6, -4.4, -4.6, 1, 5, 4), both=True), part("body", rings, (-4, 0, 0, 8, 9, 2), (0, -0.4, 2.9)),
                   part("arm", rings, (-5, -4, -3.5, 6, 5, 7), turn=(0, 0, -0.06))], inner, []


def firewalker():
    """Black stone, closed helmet with burning eyes, horns, a fire in the chest."""
    rock, hide = Stuff(COAL), Stuff(RED[:1] + RED[:3], "soft")

    def outer(s):
        base(s, rock, hide, hide, hide, rock, False)
        for side in ("left", "right", "back"):
            s.area(HEAD[side], side, rock, 0, 0, None, 6)
            s.area(HEAD[side], side, rock, 0, 5, None, 11)
        s.draw(HEAD["front"], 0, 0, """
1111111111111111
1665555444443331
1655444444333321
1544443333333221
1333222222222211
1111111111111111
11edc111111cde11
11feed1111deef11
111fee1111eef111
1111111111111111
1655555444444331
1544444333333221
15431c1dd1c13221
14431c1dd1c13221
1333222222222211
1111111111111111""", (COAL, EMBER), "cdef")
        s.draw(BODY["front"], 0, 0, """
1111111111111111
1655544444333321
1554444333333221
1544431111332221
154431CDDC132221
15431CEEEDC13221
1431CEFFEEDC1221
1431DEFFFEDC1221
1431DEEFEEDB1221
14431DEEEDC13221
144331CDDC132221
1443331111322211
1333333222222211
1122222222222111
a11111111111111a
aed1655115431bba
aed1443113321bba
aaa1111111111aaa
1444333333322221
1222221DD1222211
1111111111111111""", (COAL, RED, EMBER), "BCDEF")
        s.area(BODY["back"], "back", rock, 0, 0, 16, 8)
        s.area(BODY["back"], "back", rock, 2, 7, 12, 8)
        s.ring(ARM, rock, 13, 8)
        s.ring(LEG, rock, 11, 4)
        s.ring(LEG, rock, 17, 6)
        for side in WALLS:
            s.draw(LEG[side], 0, 23, "cdddcddc", (COAL, EMBER), "cd")

    def inner(s):
        trousers(s, hide, rock)
        s.area(LEG["front"], "front", rock, 0, 5, 8, 7)
    return outer, [part("head", Stuff(COAL), (-3, -1, -1, 3, 2, 2), (-4.6, -6.6, -1), (0, 0, 0.3), True), part("head", Stuff(EMBER, "glow"), (-1, -4, -1, 2, 4, 2), (-7, -7, -1), (0, 0, 0.1), True), part("arm", rock, (-5, -4, -3.5, 6, 5, 7), turn=(0, 0, -0.1))], inner, []


def rider():
    """A red coat with a golden hem, a scarf, goggles and a feather on a leather cap."""
    cloth, hide, gold, scarf = Stuff(RED, "soft"), Stuff(HIDE, "soft"), Stuff(GOLD), Stuff(SEA, "soft")
    pad = Stuff(HIDE)

    def outer(s):
        base(s, hide, cloth, cloth, hide, pad)
        s.ring(HEAD, pad, 5, 4)
        s.clear(HEAD["front"], 2, 6, 12, 10)
        plain = "aeeddda53acccbba"
        s.draw(BODY["front"], 0, 0, " ".join("aeed6da53ac5cbba" if j in (4, 9, 14) else plain if j else "a" * 16 for j in range(18)) + """
AFEEDD1661DCCCBA
ADDCCC1431CBBBAA
AAAAAA1111AAAAAA
aeedddaaaacccbba""", (GOLD, RED, HIDE))
        s.ring(BODY, Stuff(GOLD), 21, 3)
        s.ring(ARM, pad, 15, 6)
        s.ring(LEG, gold, 11, 3)
        s.area(LEG["front"], "front", pad, 0, 18, 8, 6)

    def inner(s):
        trousers(s, hide, pad)
        for side in ("left", "right"):
            s.area(LEG[side], side, gold, 3, 0, 2, 20)
    lens = """
1111111111111111
1655555115555431
15aaaa4115aaaa41
15afedb55afedb31
15aedcb55aedcb31
1111111111111111"""
    return outer, [part("head", (lens, (GOLD, SEA)), (-4, -8, -6, 8, 3, 1)), part("head", Stuff(RED), (-0.5, -7, -1, 1, 7, 2), (5, -6, 1), (-0.6, 0, 0.25)), part("body", scarf, (-4, -1.4, -3.6, 8, 3, 7)),
                   part("body", Stuff(SEA, "soft", GOLD), (-1.5, 0, 0, 3, 7, 1), (1.5, 0.6, 3), (0.14, 0, 0)), part("arm", pad, (-5, -4, -3.5, 6, 4, 7), turn=(0, 0, -0.06))], inner, \
        [part("leg", Stuff(RED, "soft", GOLD), (-3, 1, -3, 5, 5, 6))]


def shadow():
    """A violet hood and cloak over black, nothing in the hood but two eyes."""
    cloth, black, trim = Stuff(DUSK[:5], "soft"), Stuff(COAL[:4], "soft"), Stuff(DUSK)

    def outer(s):
        base(s, cloth, black, black, black, trim, False)
        s.draw(HEAD["front"], 0, 0, """
1111111111111111
1655544444433321
1554444433333221
1544111111113221
1541aaaaaaaa1321
154aaaaaaaaaa321
154aaaaaaaaaa321
154aBCaaaaCBa321
154aDFFaaFFDa321
154aaaaaaaaaa321
144aaaaaaaaaa321
144aaabbbbaaa321
143aabbbbbbaa221
143abbbbbbbba221
1331bbbbbbbb1211
1111111111111111""", (DUSK, COAL, STORM), "BCDF")
        s.draw(BODY["front"], 0, 0, """
1111111111111111
1554443333332221
1554411111132221
a15441aaaa13221a
aa15441aa13221aa
adc1544113221bba
adcc15444221bbba
adcccb1FE1bbbbba
adcccb1DC1bbbbba
adcc15411321bbba
adc1541aa1321bba
ad1541cbbb1321ba
a1541cccbbb1321a
1541ccccbbbb1321
141cccccbbbbb121
11cccccbbbbbbb11
adccccbbbbbbbbaa
aaaaaaaaaaaaaaaa
15554441FE133321
13333221DC122211
1111111111111111""", (DUSK, COAL, STORM), "CDEF")
        s.ring(ARM, trim, 15, 4)
        s.ring(LEG, trim, 11, 4)

    def inner(s):
        trousers(s, black, trim)
        for side in ("left", "right"):
            s.area(LEG[side], side, trim, 3, 0, 2, 20)
    return outer, [part("head", cloth, (-3, -2, 0, 6, 5, 3), (0, -6.6, 4), (-0.5, 0, 0)), part("body", cloth, (-5, 0, 0, 10, 14, 1), (0, -0.6, 3), (0.08, 0, 0)), part("arm", trim, (-5, -4, -3.5, 6, 5, 7), turn=(0, 0, -0.05))], inner, []


def shellguard():
    """Scallops over dark green cloth, pearls for buttons."""
    shell, cloth, pearl = Stuff(SHELL, "ribs"), Stuff(TEAL, "soft"), Stuff(PEARL)

    def outer(s):
        base(s, cloth, cloth, cloth, cloth, pearl)
        s.ring(HEAD, shell, 0, 4)
        s.ring(HEAD, pearl, 3, 4)
        s.clear(HEAD["front"], 2, 7, 12, 9)
        s.draw(BODY["front"], 0, 0, """
1111111111111111
1653165516531641
1653165516431541
1543155415431431
1543155415431431
a14315441543132a
a15415441543121a
ae141544153121ba
aed14154414121ba
aedd11544131bbba
aeddc114411bbbba
aedccb1FE1bbbbba
aedccb1DC1bbbbba
aedccccbbcbbbbba
aedccccbbbbbbbba
adcccccbbbbbbbba
adccccbbbbbbbbaa
aaaaaaaaaaaaaaaa""", (SHELL, TEAL, PEARL))
        s.ring(ARM, shell, 15, 6)
        s.ring(LEG, shell, 11, 4)
        s.area(LEG["front"], "front", shell, 0, 17, 8, 7)

    def inner(s):
        trousers(s, cloth, pearl)
        s.area(LEG["front"], "front", shell, 1, 6, 6, 6)
    fan = """
..111.1111.111..
.16511655115431.
1651165541154431
1651165441154431
1541154441143321
.15415443114321.
..154154431321..
...1415431321...
....11543211....
.....111111....."""
    return outer, [part("head", (fan, (SHELL,)), (-4, -5, 0, 8, 5, 1), (0, -8.7, -5), (-0.15, 0, 0)), part("head", shell, (-5.6, -4.4, -4.6, 1, 5, 4), both=True), part("body", shell, (-4, 0, 0, 8, 9, 2), (0, -0.4, 2.9)),
                   part("arm", shell, (-5, -4, -3.5, 6, 4, 7), turn=(0, 0, -0.1))], inner, [part("leg", Stuff(SEA[:5], "soft"), (-3, 1, -3, 5, 4, 6))]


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
    for paint, shapes in ((outer, plates), (inner, straps)):
        s, spots = Skin(), unwrap(shapes)
        paint(s)
        for n, p in enumerate(shapes):
            p["at"] = spots[n]
            f = faces(*spots[n], *p["box"][3:])
            if isinstance(p["stuff"], tuple):
                # Drawn by hand: the front is the picture, a full one has edges of its darkest tone, a cut out one has none.
                if "." not in p["stuff"][0]:
                    s.box(f, Stuff(p["stuff"][1][0][:3]))
                s.draw(f["front"], 0, 0, *p["stuff"])
            else:
                s.box(f, p["stuff"])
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
            save(f"{ASSETS}/textures/models/armor/{name}_layer_{layer + 1}.png", s.px[:32 * Z, :, :3], s.px[:32 * Z, :, 3])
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
