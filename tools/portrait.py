"""Draws the finished models with their textures, without the game. Usage: python tools/portrait.py out.png [gape] [zoom: head|all] [names...]"""
import sys
import numpy as np
from PIL import Image, ImageDraw
import dinosaurs as d


def matrix(pivot, rot):
    (cx, cy, cz), (sx, sy, sz) = np.cos(rot), np.sin(rot)
    m = np.eye(4)
    m[:3, :3] = np.array([[cz, -sz, 0], [sz, cz, 0], [0, 0, 1]]) @ np.array([[cy, 0, sy], [0, 1, 0], [-sy, 0, cy]]) @ np.array([[1, 0, 0], [0, cx, -sx], [0, sx, cx]])
    m[:3, 3] = pivot
    return m


def cloud(name, gape, head_only, bones=False):
    """Coloured points on every face, in model space."""
    parts = d.build(name)
    if bones:
        parts = d.skeleton(name, parts)
    boxes = [(p[0], i, b) for p in parts for i, b in enumerate(p[4])]
    offs, width, height = d.layout(name, boxes)
    sheet = np.asarray(Image.open(f"{d.TEX}/{d.file_name(name)}{'_bones' if bones else ''}.png").convert("RGBA")).astype(float)
    mats, points, colours = {None: np.eye(4)}, [], []
    near = set()
    for pname, parent, pivot, rot, bs in parts:
        rot = (rot[0] + (gape if pname == "jaw" else 0), rot[1], rot[2])
        mats[pname] = mats[parent] @ matrix(pivot, rot)
        if pname == "head" or parent in near:
            near.add(pname)
        if head_only and pname not in near:
            continue
        for i, b in enumerate(bs):
            u, v = offs[pname, i]
            (w, h, deep), p, q = b["s"], np.array(b["p"]), 7
            tw, th, td = d.sheet_size(b)
            su, sv, sd = tw / w, th / h, td / deep
            for face, fx, fy, fw, fh, light, ka, ke in (("top", u + td, v, w, deep, 1.0, su, sd), ("bottom", u + td + tw, v, w, deep, 0.62, su, sd), ("right", u, v + td, deep, h, 0.8, sd, sv),
                                                ("front", u + td, v + td, w, h, 0.92, su, sv), ("left", u + td + tw, v + td, deep, h, 0.8, sd, sv), ("back", u + 2 * td + tw, v + td, w, h, 0.7, su, sv)):
                A, B = np.meshgrid((np.arange(int(fw * q)) + 0.5) / q, (np.arange(int(fh * q)) + 0.5) / q)
                a, e, z = A.ravel(), B.ravel(), np.zeros(A.size)
                at = {"top": (a, z, deep - e), "bottom": (a, z + h, deep - e), "right": (z, e, deep - a), "front": (a, e, z), "left": (z + w, e, a), "back": (w - a, e, z + deep)}[face]
                rgba = sheet[((fy + e * ke) * d.RES).astype(int), ((fx + a * ka) * d.RES).astype(int)]
                seen = rgba[:, 3] > 25
                points.append(((np.stack(at, 1) + p) @ mats[pname][:3, :3].T + mats[pname][:3, 3])[seen])
                colours.append(rgba[seen, :3] * light)
    return np.vstack(points), np.vstack(colours)


def draw(name, gape, head_only, yaw, pitch, size=(460, 380), bones=False):
    P, C = cloud(name, gape, head_only, bones)
    c, s, cp, sp = np.cos(yaw), np.sin(yaw), np.cos(pitch), np.sin(pitch)
    X, Z = P[:, 0] * c + P[:, 2] * s, -P[:, 0] * s + P[:, 2] * c
    Y, Z = P[:, 1] * cp - Z * sp, P[:, 1] * sp + Z * cp
    k = min((size[0] - 20) / np.ptp(X), (size[1] - 30) / np.ptp(Y), 14)
    ix = ((X - (X.max() + X.min()) / 2) * k + size[0] / 2).astype(int)
    iy = ((Y - (Y.max() + Y.min()) / 2) * k + size[1] / 2 + 8).astype(int)
    img, depth = np.zeros((size[1], size[0], 3)) + (70, 84, 92), np.full((size[1], size[0]), 1e9)
    r = 1 if k > 6 else 0
    for dx in range(-r, r + 1):
        for dy in range(-r, r + 1):
            x, y = (ix + dx).clip(0, size[0] - 1), (iy + dy).clip(0, size[1] - 1)
            order = np.argsort(-Z)
            front = Z[order] < depth[y[order], x[order]] - 0.02
            o = order[front]
            img[y[o], x[o]] = C[o]
            np.minimum.at(depth, (y, x), Z)
    out = Image.fromarray(img.clip(0, 255).astype(np.uint8))
    ImageDraw.Draw(out).text((6, 4), name, fill=(255, 255, 255))
    return out


if __name__ == "__main__":
    path, gape, zoom = sys.argv[1], float(sys.argv[2]), sys.argv[3]
    names = sys.argv[4:] or [n for n in d.SPECIES]
    views = ((np.pi / 2, 0.0), (0.7, 0.0)) if zoom == "head" else ((np.pi / 2, 0.0), (0.8, -0.25))
    tiles = [draw(n, gape, zoom == "head", yaw, pitch) for n in names for yaw, pitch in views]
    cols = 4
    sheet = Image.new("RGB", (460 * cols, 380 * -(-len(tiles) // cols)))
    for i, tile in enumerate(tiles):
        sheet.paste(tile, (i % cols * 460, i // cols * 380))
    sheet.save(path)
