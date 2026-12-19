"""Checks the case made by case.py before it is printed.

Run:  python hardware/check.py     (needs: pip install trimesh manifold3d rtree scipy pillow)
"""
import json
import sys
from pathlib import Path

import manifold3d as m3
import numpy as np
import trimesh
from PIL import Image, ImageDraw
from scipy import ndimage

HERE = Path(__file__).resolve().parent
S = json.loads((HERE / "check/sizes.json").read_text())
mesh = {p.stem: trimesh.load(p) for p in (HERE / "check").glob("*.stl")}
printed = {p.stem: trimesh.load(p) for p in (HERE / "stl").glob("*.stl")}
bad = 0


def report(name, ok, detail=""):
    global bad
    bad += not ok
    print(("ok    " if ok else "FAIL  ") + name + (f"   {detail}" if detail else ""))


def solid(m):
    return m3.Manifold(m3.Mesh(np.asarray(m.vertices, np.float32), np.asarray(m.faces, np.uint32)))


# 1. Files a slicer can trust
for name, m in sorted(printed.items()):
    size = m.extents
    report(f"{name}: closed, one piece, sits on the bed",
           m.is_watertight and m.is_winding_consistent and m.body_count == 1 and abs(m.bounds[0][2]) < 0.01,
           f"{size[0]:.0f} x {size[1]:.0f} x {size[2]:.0f} mm")

# 2. Nothing runs into anything else. The cable is soft, and the ridges are meant to bite into it.
solids = {n: solid(m) for n, m in mesh.items()}
assert all(s.volume() > 0 for s in solids.values())
names = list(solids)
clashes = []
for i, a in enumerate(names):
    for b in names[i + 1:]:
        if {a, b} == {"cable", "keycap"}:
            continue
        hit = solids[a] ^ solids[b]
        if hit.volume() > 0.3:
            clashes.append(f"{a} + {b}: {hit.volume():.1f} mm3 at {[round(v) for v in hit.bounding_box()]}")
report("parts do not run into each other", not clashes, "; ".join(clashes))

# 3. Assembly: the relay goes into the upside-down keycap, then the plate closes it. All straight.
smooth = solid(trimesh.load(HERE / "check/other/plate-without-snaps.stl"))
for part, against in (("relay", ["keycap"]), ("plate", ["keycap", "relay", "esp32", "cable", "tie-1", "tie-2"])):
    stuck = []
    for away in np.arange(0.5, 30, 0.75):
        moved = (smooth if part == "plate" else solids[part]).translate((0, 0, -float(away)))
        for other in against:
            v = (moved ^ solids[other]).volume()
            if v > 0.3:
                stuck.append(f"{other} at {away:.1f} mm")
    report(f"{part} goes in straight", not stuck, "; ".join(stuck[:4]))
grip = [(solids["plate"].translate((0, 0, -float(d))) ^ solids["keycap"]) for d in (0, 0.5, 0.9)]
beads = [g for g in grip[1].decompose() if g.volume() > 0.2]
report("the plate is loose when closed, and all four snaps hold when it is pulled",
       grip[0].volume() < 0.3 and len(beads) == 4, f"{grip[0].volume():.1f} mm3 closed, {len(beads)} snaps holding")
for part in ("oled", "screen-frame"):
    worst = max((solids[part].translate((0, 0, float(up))) ^ solids["keycap"]).volume() for up in np.arange(0.5, 8, 0.5))
    report(f"{part} drops in from above", worst < 0.3)

# 4. Where can a 1 mm wire go? Fill the air in and around the closed case and see.
pitch = 0.5
lo = np.array([-S["W"] / 2 - 4, -S["D"] / 2 - 4, -4.0])
n = np.ceil((np.array([S["W"] + 8, S["D"] + 8, S["H"] + 8])) / pitch).astype(int)


def area(p):
    return 0.5 * np.sum(p[:, 0] * np.roll(p[:, 1], -1) - np.roll(p[:, 0], -1) * p[:, 1])


def fill(without=()):
    """The space taken up by the case and everything in it, as small cubes."""
    cubes = np.zeros(n, bool)
    for k in range(n[2]):
        z = lo[2] + (k + 0.5) * pitch
        layer = Image.new("1", (n[0], n[1]))
        for s in (s for name, s in solids.items() if name not in without):
            one = Image.new("1", (n[0], n[1]))
            for p in sorted((p for p in s.slice(z).to_polygons() if len(p) > 2), key=lambda p: -abs(area(p))):
                ImageDraw.Draw(one).polygon([tuple((q - lo[:2]) / pitch) for q in p], fill=int(area(p) > 0))
            layer.paste(1, mask=one)
        cubes[:, :, k] = np.array(layer).T
    return cubes


def cell(p):
    return tuple(((np.asarray(p, float) - lo) / pitch).astype(int))


def rooms(filled):
    """Numbers the separate rooms of air, after closing every gap of 1 mm or less."""
    return ndimage.label(~ndimage.binary_dilation(filled, iterations=1))[0]


air = rooms(fill())
out, mains, control = air[2, 2, 2], air[cell(S["mains"])], air[cell(S["control"])]
report("test points are in open air", min(out, mains, control) > 0, f"{out} {mains} {control}")
report("a 1 mm wire cannot get in from outside", out not in (mains, control))
report("the control wires can cross the inner wall", mains == control)
# From here on the screen and its frame are gone, as if somebody had pulled them out.
shut = fill(without=("oled", "screen-frame"))
a = cell((S["NOTCH"][0] - 0.8, S["W1"][0] - 0.4, 0))
b = cell((S["NOTCH"][1] + 0.8, S["W1"][1] + 0.4, S["NOTCH"][2] + 0.8))
shut[a[0]:b[0], a[1]:b[1], a[2]:b[2]] = True
air = rooms(shut)
out, mains, control = air[2, 2, 2], air[cell(S["mains"])], air[cell(S["control"])]
report("that notch is the only way to the ESP32 side", min(mains, control) > 0 and mains != control)
report("even without the screen, nothing leads to the 230 V room", mains != out)

# 5. How much plastic is between a hand and the room with 230 V? All plastic parts count together.
shell = [mesh["keycap"], mesh["plate"]]


def stretches(m, start, way):
    """For each ray: the stretches of solid plastic along it, as (from, to)."""
    hits, ray, _ = m.ray.intersects_location(start, way, multiple_hits=True)
    far = np.einsum("ij,ij->i", hits - start[ray], way[ray])
    began = m.contains(start)
    for r in range(len(start)):
        d = np.unique(np.round(far[ray == r], 3))
        d = np.concatenate([[0.0], d]) if began[r] else d
        yield [(d[k], d[k + 1]) for k in range(0, len(d) - 1, 2)]


thinnest, count = (99.0, None), 0
for m in shell:
    pts, face = trimesh.sample.sample_surface(m, 14000, seed=1)
    normal = m.face_normals[face]
    c = ((pts + normal * 1.3 - lo) / pitch).astype(int)
    skin = ((c >= 0) & (c < n)).all(axis=1)
    skin[skin] = air[tuple(c[skin].T)] == out
    # The hole for the cable is filled by the cable itself.
    x, z, r = S["cable"]
    skin &= ~((np.hypot(pts[:, 0] - x, pts[:, 2] - z) < r + 0.6) & (pts[:, 1] > 15))
    pts, way = pts[skin], -normal[skin]
    start = pts + way * 0.02
    solid_on = [list(stretches(s, start, way)) for s in shell]
    steps = np.arange(0.5, 12, 0.25)
    for k in range(len(pts)):
        c = ((start[k] + steps[:, None] * way[k] - lo) / pitch).astype(int)
        good = ((c >= 0) & (c < n)).all(axis=1)
        reach = next((t for t, q, g in zip(steps, c, good) if g and air[tuple(q)] == mains), None)
        if reach is None:
            continue  # this ray never comes to the 230 V room
        mm = sum(max(0, min(b, reach) - a) for part in solid_on for a, b in part[k] if a < reach)
        count += 1
        if mm < thinnest[0]:
            thinnest = (mm, np.round(pts[k], 1).tolist())
report("at least 1.95 mm of plastic around the 230 V room", thinnest[0] >= 1.95 and count > 1500,
       f"thinnest {thinnest[0]:.2f} mm at {thinnest[1]}, {count} places measured")

# 6. Printing without supports. Up to 50 degrees a wall prints by itself; anything flatter is a ceiling.
for name in ("keycap", "plate"):
    m = printed[name]
    lean = np.degrees(np.arcsin(np.clip(-m.face_normals[:, 2], -1, 1)))
    down = (lean >= 50) & (m.triangles_center[:, 2] > 0.3) & (m.area_faces > 1e-4)
    spans = []
    for g in trimesh.graph.connected_components(
            m.face_adjacency[down[m.face_adjacency].all(axis=1)], nodes=np.where(down)[0]):
        tri = m.triangles[g][:, :, :2]
        low_xy = tri.min(axis=(0, 1)) - 1
        px = np.ceil((tri.max(axis=(0, 1)) + 1 - low_xy) / 0.2).astype(int)
        img = Image.new("1", tuple(px))
        for t in tri:
            ImageDraw.Draw(img).polygon([tuple((q - low_xy) / 0.2) for q in t], fill=1)
        spans.append((2 * ndimage.distance_transform_edt(np.array(img)).max() * 0.2, m.triangles_center[g].mean(axis=0)))
    spans.sort(key=lambda s: -s[0])
    report(f"{name}: ceilings are short enough to bridge (12 mm)", not spans or spans[0][0] <= 12,
           "widest " + ", ".join(f"{w:.1f} mm at {np.round(c).astype(int).tolist()}" for w, c in spans[:4]))

print(f"\n{bad} problem(s)" if bad else "\nAll checks passed")
sys.exit(bool(bad))
