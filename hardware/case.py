"""The Banger kit v2 case: a palm-size keycap for an ESP32-C3 SuperMini, a 50 x 26 mm relay module and a
0.96 inch OLED.

Run:  python hardware/case.py      (needs: pip install build123d)
It writes the files in hardware/stl, hardware/step and hardware/check.

Directions: X left/right, Y front (-) to back (+), Z up. All sizes are in mm.

The keycap is the whole body. Turn it upside down, lay the boards in, and press the bottom plate on until it
snaps. There are no screws: nothing made of metal goes through the case.
    front          relay module: control end on the left, 230 V terminals on the right
    back left      ESP32-C3, USB in the left side
    back right     230 V cable, held by two zip ties, out through the back
    top            OLED, dropped in from above and covered by a black frame. A solid floor is under it.
Walls close off the ESP32 corner. Only the three thin control wires cross, through one notch at the
control end of the relay, far from the 230 V terminals.
"""
import json
from math import hypot
from pathlib import Path

from build123d import (
    Align, Axis, Box, Cylinder, Plane, Polygon, Pos, RectangleRounded, Rot, Text, Vector,
    chamfer, export_step, export_stl, extrude, fillet, loft, offset,
)

HERE = Path(__file__).resolve().parent
FONT = HERE.parent / "android/app/src/main/res/font/archivo_black.ttf"

# ---------- Outside ----------
W, D, H = 68.4, 53.9, 30.7
R, TOP_R = 8.2, 6.2                     # corner radius at the bottom and at the top
BAND_Z = 8.4                            # the sides are upright up to here, then they lean in
RUN_X, RUN_F, RUN_B = 8.0, 8.0, 2.5     # how far each side leans: left/right, front, back

# ---------- Walls (nothing around the 230 V side is thinner than 2: 5 lines of a 0.4 nozzle) ----------
PLATE = 2.2
WALL = 2.0
LEAN_WALL = 2.6                         # 2.0 is left behind the colour panels
TOP_WALL = 2.6
INLAY, INLAY_GAP = 0.6, 0.15
CEILING = H - TOP_WALL
LIP, LIP_H, GAP = 1.2, 2.5, 0.25

XL, XR = -W / 2 + WALL, W / 2 - WALL    # inside of the upright walls
YF, YB = -D / 2 + WALL, D / 2 - WALL

# ---------- Relay module, 50 x 26, 18.5 tall ----------
PCB = 1.6
RELAY_Z = PLATE + 3.0                   # room for the solder joints below
RX0, RX1 = XL + 6.4, XL + 56.4          # 8 mm stay free on the right, where the 230 V wires bend in
RY0, RY1 = YF + 1.2, YF + 27.2
RYC = (RY0 + RY1) / 2

# ---------- Inner walls ----------
W1 = (RY1 + 0.4, RY1 + 2.4)             # between relay and ESP32
NOTCH = (XL + 0.5, RX0 - 0.1, PLATE + 6.2)      # where the control wires cross it: x from, x to, height

# ---------- ESP32-C3 SuperMini, 22.5 x 18 ----------
ESP_T = 1.0
ESP_Z = PLATE + 11.4                            # header pins that point down still fit
EX0 = -W / 2 + 6.6                      # the USB edge of the board
EX1 = EX0 + 22.5
EY0, EY1 = W1[1] + 0.3, W1[1] + 18.3
EYC = (EY0 + EY1) / 2
USB_Z = ESP_Z + ESP_T + 1.6
W2 = (EX1 + 0.4, EX1 + 2.4)             # between ESP32 and the cable

# ---------- 0.96 inch OLED, 4 pins, without the long header pins ----------
OLED = 28.2                             # room for boards from 27 x 27 to 27.8 x 27.8
OLED_T = 3.1                            # board and glass together, at most
OLED_BACK = 1.8                         # room for the solder joints behind it
FRAME, FRAME_T = 33.0, 1.2              # the black frame on top
WINDOW = (25.0, 15.0)                   # a little more than the lit area of 21.8 x 10.9
WINDOW_UP = 1.5                         # the lit area sits closer to the pins than to the middle
OLED_Z = H - FRAME_T - OLED_T - OLED_BACK   # top of the solid floor under the screen
OLED_FLOOR = 2.0
OLED_WIRES = (-12.0, -6.0, 8.0, 15.0)   # hole down to the ESP32 corner: x from, x to, y from, y to

# ---------- 230 V cable: 2 cores, round, 5 to 6.5 mm ----------
CABLE_X, CABLE_Z, CABLE_HOLE = XR - 12.0, PLATE + 7.7, 7.2
CLAMP_Y = (8.4, 17.6)
TIES = (10.6, 15.4)                     # zip ties 2.5 wide go round the cable and through the saddle

# ---------- Snaps: side, middle, length. Each sits where the wall is free to bend a little. ----------
SNAPS = [("front", -1.0, 20.0), ("back", 12.0, 16.0), ("left", -8.0, 16.0), ("right", 0.0, 20.0)]
BEAD = 0.7                              # how far the bead sticks out of the lip; 0.45 of it holds

LOW = (Align.CENTER, Align.CENTER, Align.MIN)


def box(x0, x1, y0, y1, z0, z1):
    return Pos((x0 + x1) / 2, (y0 + y1) / 2, z0) * Box(x1 - x0, y1 - y0, z1 - z0, align=LOW)


def rod(x, y, z0, z1, d):
    return Pos(x, y, z0) * Cylinder(d / 2, z1 - z0, align=LOW)


def slab(inset, z0, z1):
    """The outline of the case, moved in by `inset`."""
    return Pos(0, 0, z0) * extrude(RectangleRounded(W - 2 * inset, D - 2 * inset, R - inset), z1 - z0)


def slope(bottom, top):
    """The leaning part of the keycap. Each end is (half width, front, back, radius, height)."""
    ends = [Pos(0, (f + b) / 2, z) * RectangleRounded(2 * hx, b - f, r) for hx, f, b, r, z in (bottom, top)]
    return loft(ends, ruled=True)


def engrave(text, size, plane, depth):
    return extrude(plane * Text(text, font_size=size, font_path=str(FONT)), -depth)


def snap(side, middle, length, groove=False):
    """A bead on the lip of the plate, or the groove for it in the keycap. Slides in easily, comes out hard."""
    turn, half = {"right": (0, W), "back": (90, D), "left": (180, W), "front": (270, D)}[side]
    x = half / 2 - WALL - GAP
    low, peak, high = PLATE + 1.0, PLATE + 1.4, PLATE + LIP_H
    if groove:
        points = [(x - 1, low - 0.15), (x, low - 0.15), (x + BEAD + 0.15, peak - 0.1), (x + BEAD + 0.15, peak + 0.15),
                  (x, high + 0.2), (x - 1, high + 0.2)]
        length += 1.0
    else:
        points = [(x - 0.4, low), (x, low), (x + BEAD, peak), (x, high), (x - 0.4, high)]
    bar = extrude(Plane.XZ * Polygon(*points, align=None), length / 2, both=True)
    at = Pos(middle, 0, 0) if side in ("front", "back") else Pos(0, middle, 0)
    return at * (Rot(0, 0, turn) * bar)


# ---------- The keycap ----------

TOP_FRONT, TOP_BACK = -D / 2 + RUN_F, D / 2 - RUN_B
TOP_Y = (TOP_FRONT + TOP_BACK) / 2
RISE = H - BAND_Z


def outside():
    return slab(0, PLATE, BAND_Z) + slope(
        (W / 2, -D / 2, D / 2, R, BAND_Z), (W / 2 - RUN_X, TOP_FRONT, TOP_BACK, TOP_R, H))


def hollow():
    in_x, in_f, in_b = (LEAN_WALL * hypot(RISE, run) / RISE for run in (RUN_X, RUN_F, RUN_B))
    k = (CEILING - BAND_Z) / RISE
    low = (W / 2 - in_x, -D / 2 + in_f, D / 2 - in_b, R - LEAN_WALL)
    # The leaning thickness starts a little below the bend, so the bend itself is not a thin spot.
    bend = Pos(0, (low[1] + low[2]) / 2, BAND_Z - 1) * extrude(RectangleRounded(2 * low[0], low[2] - low[1], low[3]), 1)
    return slab(WALL, PLATE - 1, BAND_Z - 1) + bend + slope(
        (*low, BAND_Z),
        (W / 2 - RUN_X * k - in_x, -D / 2 + RUN_F * k + in_f, D / 2 - RUN_B * k - in_b, 4.0, CEILING))


def usb_cut(grow=0.0):
    """The wider pocket for the plug. The colour panel needs the same cut, a little larger."""
    size = RectangleRounded(13.6 + 2 * grow, 8.0 + 2 * grow, 2.5 + grow)
    return extrude(Plane((EX0 - 1.2, EYC, USB_Z), x_dir=(0, 1, 0), z_dir=(-1, 0, 0)) * size, 20)


def panel_corners():
    """The three leaning sides that get a colour: name -> four corners, anticlockwise seen from outside."""
    bx, by, tx = W / 2, D / 2, W / 2 - RUN_X
    y0, y1 = TOP_FRONT + TOP_R, TOP_BACK - TOP_R
    return {
        "panel-front-blue": [(-bx + R, -by, BAND_Z), (bx - R, -by, BAND_Z), (tx - TOP_R, TOP_FRONT, H), (-tx + TOP_R, TOP_FRONT, H)],
        "panel-left-red": [(-bx, by - R, BAND_Z), (-bx, -by + R, BAND_Z), (-tx, y0, H), (-tx, y1, H)],
        "panel-right-amber": [(bx, -by + R, BAND_Z), (bx, by - R, BAND_Z), (tx, y1, H), (tx, y0, H)],
    }


def panel(corners, shrink=0.0):
    """One panel where it belongs on the case, and the plane it lies on."""
    a, b, c, d = (Vector(*p) for p in corners)
    plane = Plane(origin=a, x_dir=b - a, z_dir=(b - a).cross(d - a))
    flat_corners = [plane.to_local_coords(p) for p in (a, b, c, d)]
    shape = offset(Polygon(*[(p.X, p.Y) for p in flat_corners], align=None), -1.8)
    shape = fillet(shape.vertices(), 2.0)
    if shrink:
        shape = offset(shape, -shrink)
    return extrude(plane * shape, -INLAY), plane


def square(side, radius, z0, z1):
    """A square block in the middle of the top."""
    return Pos(0, TOP_Y, z0) * extrude(RectangleRounded(side, side, radius), z1 - z0)


def break_away():
    """Thin fins that carry the floor under the screen while it prints. Snap them off afterwards."""
    return [box(x - 0.23, x + 0.23, TOP_Y - 13, TOP_Y + 13, OLED_Z - 0.01, H) for x in (-4.7, 4.7)]


def make_keycap():
    out = outside()
    # Everything inside hangs from the ceiling, so the keycap prints upside down without supports.
    parts = []
    top, board = H, RELAY_Z + PCB + 0.2

    # Relay: four legs on the corners of the board, and skirts that keep it from sliding.
    for x0, x1, stop0, stop1 in ((RX0, RX0 + 4.5, RX0 - 2.0, RX0 - 0.4), (RX1 - 4.5, RX1, RX1 + 0.4, RX1 + 2.0)):
        for y0, y1 in ((RY0, RY0 + 4.0), (RY1 - 4.0, RY1)):
            parts.append(box(x0, x1, y0, y1, board, top))
            parts.append(box(stop0, stop1, y0, y1, RELAY_Z - 0.2, top))
            parts.append(box(min(x0, stop0), max(x1, stop1), y0, y1, board + 1, top))
        parts.append(box(x0, x1, YF - 1, RY0 - 0.3, RELAY_Z - 0.2, top))

    # The two inner walls, down to the plate.
    parts.append(box(XL - 1, W2[1], *W1, PLATE + 0.2, top) - box(NOTCH[0], NOTCH[1], W1[0] - 1, W1[1] + 1, 0, NOTCH[2]))
    parts.append(box(*W2, W1[0], YB + 1, PLATE + 0.2, top))

    # ESP32: a pad behind the USB socket, a rest for the socket, a ledge at the far end, and a side guide.
    parts.append(box(-W / 2, EX0, EYC - 8.9, YB + 1, ESP_Z - 3.7, top))
    parts.append(box(EX0 - 1, EX0 + 5.5, EYC - 4, EYC + 4, ESP_Z + ESP_T + 3.4, top))
    for y0, y1 in ((EY0, EY0 + 3.5), (EY1 - 3.5, EY1)):
        parts.append(box(EX1 - 1.0, W2[0] + 0.1, y0, y1, ESP_Z + ESP_T + 0.2, top))
    parts.append(box(EX0 + 4, EX1 - 4, EY1 + 0.3, YB + 1, ESP_Z - 1.5, top))

    # Cable: a saddle with ridges that bite into it. Two tunnels take the zip ties.
    parts.append(box(CABLE_X - 4.5, CABLE_X + 4.5, *CLAMP_Y, CABLE_Z + 3.4, top))
    for y in (CLAMP_Y[0] + 0.5, sum(TIES) / 2, CLAMP_Y[1] - 0.5):
        parts.append(box(CABLE_X - 3.5, CABLE_X + 3.5, y - 0.5, y + 0.5, CABLE_Z + 2.6, top))
    parts.append(box(RX1 - 3.2, RX1 - 1.0, RY1 - 1, CLAMP_Y[0] + 1, CABLE_Z + 4.5, top))  # steadies a leg

    inner = parts[0]
    for p in parts[1:]:
        inner += p
    inner += square(OLED + 4, 3, OLED_Z - OLED_FLOOR, H)
    inner += square(FRAME + 4, 4, H - FRAME_T - 2.0, H)  # keeps 2 mm under the edge of the frame
    body = (out - hollow()) + (inner & out)

    # The room for the screen. Its board rests on the four corners.
    room = square(OLED, 1.0, OLED_Z, H + 1)
    half = OLED / 2
    for sx in (-1, 1):
        for sy in (-1, 1):
            corner = Polygon((sx * half, sy * half), (sx * (half - 5), sy * half), (sx * half, sy * (half - 5)), align=None)
            room -= Pos(0, TOP_Y, OLED_Z - 1) * extrude(corner, OLED_BACK + 1)
    body -= room
    body -= square(FRAME, 3.0, H - FRAME_T, H + 1)
    body -= box(*OLED_WIRES, OLED_Z - OLED_FLOOR - 1, OLED_Z + 1)

    # The corners of both boards stay free, all the way down to where they go in.
    body -= box(RX0 - 0.25, RX0 + 3, RY0 - 0.25, RY0 + 6, PLATE - 1, RELAY_Z + PCB + 0.15)
    body -= box(EX0, EX1 + 0.3, EY0 - 0.25, EY1 + 0.25, PLATE - 1, ESP_Z + ESP_T + 0.15)

    body -= usb_cut()
    body -= extrude(Plane((EX0 + 0.01, EYC, USB_Z), x_dir=(0, 1, 0), z_dir=(-1, 0, 0)) * RectangleRounded(9.8, 4.2, 1.2), 10)
    body -= Pos(CABLE_X, YB, CABLE_Z) * (Rot(90, 0, 0) * Cylinder(CABLE_HOLE / 2, 14))
    for y in TIES:
        body -= box(CABLE_X - 8, CABLE_X + 8, y - 1.7, y + 1.7, CABLE_Z + 5.4, CABLE_Z + 7.4)
    for side in SNAPS:
        body -= snap(*side, groove=True)

    for corners in panel_corners().values():
        body -= panel(corners)[0]
    mid = (PLATE + BAND_Z) / 2
    # Raised, not cut in, so the walls keep their full thickness.
    body += engrave("BANGER KIT v2", 5.5, Plane((0, -D / 2 + 0.2, mid), x_dir=(1, 0, 0), z_dir=(0, -1, 0)), -0.6)
    body += engrave("USB 5V", 4.5, Plane((-W / 2 + 0.2, EYC, mid), x_dir=(0, -1, 0), z_dir=(-1, 0, 0)), -0.6)
    body += engrave("230V", 4.5, Plane((CABLE_X - 15, D / 2 - 0.2, mid), x_dir=(-1, 0, 0), z_dir=(0, 1, 0)), -0.6)
    return body


# ---------- The bottom plate ----------

def make_plate(snaps=True):
    body = slab(0, 0, PLATE)
    body = chamfer(body.faces().sort_by(Axis.Z)[0].edges(), 0.6)

    # A lip just inside the walls, so no straight gap leads in.
    up = slab(WALL + GAP, PLATE - 0.01, PLATE + LIP_H) - slab(WALL + GAP + LIP, PLATE - 1, PLATE + LIP_H + 1)
    # A rib on the 230 V side of each inner wall: whoever wants to cross has to go round a corner.
    rib, high = 1.4, PLATE + 2.6
    up += box(XL + GAP, W2[1] + GAP + rib, W1[0] - GAP - rib, W1[0] - GAP, PLATE - 0.01, high)
    up += box(W2[1] + GAP, W2[1] + GAP + rib, W1[0] - GAP - rib, YB - GAP, PLATE - 0.01, high)
    up -= box(XL - 1, W2[1] + GAP, W1[0] - GAP, W1[1] + GAP, 0, 20)
    up -= box(W2[0] - GAP, W2[1] + GAP, W1[0], YB + 2, 0, 20)
    up -= box(XL + GAP + LIP, NOTCH[1], W1[0] - 3, W1[1] + 3, 0, 20)
    body += up
    if snaps:
        for side in SNAPS:
            body += snap(*side)

    # Pads that hold the relay board up against the legs, and a pillar that does the same for the ESP32.
    for x0 in (RX0 + 0.3, RX1 - 4.3):
        for y0 in (RY0 + 0.3, RY1 - 4.3):
            body += box(x0, x0 + 4, y0, y0 + 4, PLATE - 0.01, RELAY_Z - 0.2)
    for y in (EYC - 4.6, EYC + 4.6):  # thin walls do the same job as a solid block
        body += box(EX0 + 3, EX1 - 2.5, y - 0.8, y + 0.8, PLATE - 0.01, ESP_Z - 0.2)
    for x in (EX0 + 6, EX1 - 6):
        body += box(x - 0.6, x + 0.6, EYC - 4.6, EYC + 4.6, PLATE - 0.01, ESP_Z - 2)

    # A notch for a flat screwdriver, on the USB side. It ends before the lip, so it opens no way in.
    body -= box(-W, XL - 0.6, EYC - 4, EYC + 4, PLATE - 1.1, PLATE + 0.01)
    under = Plane((0, 0, 0), x_dir=(1, 0, 0), z_dir=(0, 0, -1))
    body -= engrave("230V INSIDE", 5.5, under * Pos(0, 5), 0.2)
    body -= engrave("UNPLUG BEFORE OPENING", 3.6, under * Pos(0, -4), 0.2)
    return body


# ---------- Colours ----------

def inlays_in_place():
    placed = {name: panel(corners, INLAY_GAP)[0] for name, corners in panel_corners().items()}
    placed["panel-left-red"] -= usb_cut(0.3)
    frame = square(FRAME - 2 * INLAY_GAP, 3.0 - INLAY_GAP, H - FRAME_T, H)
    ends = [Pos(0, TOP_Y + WINDOW_UP, z) * RectangleRounded(WINDOW[0] + g, WINDOW[1] + g, 1.2 + g / 2)
            for z, g in ((H - 0.7, 0.0), (H + 0.1, 1.6))]
    frame -= loft(ends, ruled=True)
    frame -= Pos(0, TOP_Y + WINDOW_UP, H - 3) * extrude(RectangleRounded(*WINDOW, 1.2), 2.4)
    # Small bumps hold the frame in its place without glue.
    for side in (-1, 1):
        for along in (-9, 9):
            edge = side * (FRAME / 2 - INLAY_GAP - 0.1)
            frame += rod(edge, TOP_Y + along, H - FRAME_T, H - 0.3, 0.7)
            frame += rod(along, TOP_Y + edge, H - FRAME_T, H - 0.3, 0.7)
    placed["screen-frame"] = frame
    return placed


def flat(part, plane):
    """Lays a panel on the print bed, good side up."""
    part = plane.to_local_coords(part)
    b = part.bounding_box()
    return Pos(-b.center().X, -b.center().Y, -b.min.Z) * part


# ---------- The boards and screws as simple blocks, to check that everything fits ----------

def make_boards():
    z = RELAY_Z + PCB
    relay = box(RX0, RX1, RY0, RY1, RELAY_Z, z)
    relay += box(RX0 + 14, RX0 + 33.5, RYC - 7.8, RYC + 7.8, z, RELAY_Z + 17.1)              # the relay itself
    for x0 in (RX0 + 0.5, RX1 - 8.5):
        relay += box(x0, x0 + 8, RYC - 7.8, RYC + 7.8, z, z + 10.5)                          # screw terminals
    relay += box(RX0 + 9, RX0 + 13, RY0 + 4.5, RY1 - 4.5, z, z + 11.5)                       # High/Low jumper, small parts
    relay += box(RX0 + 2, RX1 - 2, RYC - 6.9, RYC + 6.9, RELAY_Z - 2.5, RELAY_Z)             # solder joints
    esp = box(EX0, EX1, EY0, EY1, ESP_Z, ESP_Z + ESP_T)
    esp += box(EX0 - 1.3, EX0 + 6.2, EYC - 4.5, EYC + 4.5, ESP_Z + ESP_T, ESP_Z + ESP_T + 3.2)
    for sy in (-1, 1):
        y = EYC + sy * 7.62
        esp += box(EX0 + 1.2, EX1 - 1.2, y - 1.27, y + 1.27, ESP_Z - 2.5, ESP_Z)
        esp += box(EX0 + 2, EX1 - 2, y - 0.35, y + 0.35, ESP_Z - 11, ESP_Z)
    b = OLED_Z + OLED_BACK
    oled = Pos(0, TOP_Y, b) * Box(27.6, 27.6, 1.2, align=LOW)
    oled += Pos(0, TOP_Y, b + 1.2) * Box(26.7, 19.3, 1.5, align=LOW)
    oled += Pos(0, TOP_Y + 12.2, b - 1.5) * Box(10.5, 2.4, 1.6, align=LOW)
    parts = {"relay": relay, "esp32": esp, "oled": oled}
    parts["cable"] = Pos(CABLE_X, CLAMP_Y[0] - 2, CABLE_Z) * (Rot(-90, 0, 0) * Cylinder(2.75, 60, align=LOW))
    for i, y in enumerate(TIES):
        ring = box(CABLE_X - 6.2, CABLE_X + 6.2, y - 1.25, y + 1.25, CABLE_Z - 4.0, CABLE_Z + 7.0)
        ring -= box(CABLE_X - 5.0, CABLE_X + 5.0, y - 2, y + 2, CABLE_Z - 2.8, CABLE_Z + 5.8)
        parts[f"tie-{i + 1}"] = ring
    return parts


def main():
    for folder in ("stl", "step", "check"):
        (HERE / folder).mkdir(exist_ok=True)
        for old in (HERE / folder).rglob("*"):
            if old.is_file():
                old.unlink()
    (HERE / "check/other").mkdir(exist_ok=True)
    keycap, plate, placed = make_keycap(), make_plate(), inlays_in_place()
    with_fins = keycap
    for fin in break_away():
        with_fins += fin
    to_print = {
        "keycap": Pos(0, 0, H) * (Rot(180, 0, 0) * with_fins),  # upside down, flat face on the bed
        "plate": plate,
        "screen-frame": Pos(0, -TOP_Y, FRAME_T - H) * placed["screen-frame"],
        **{name: flat(placed[name], panel(corners)[1]) for name, corners in panel_corners().items()},
    }
    for name, part in to_print.items():
        export_stl(part, str(HERE / "stl" / f"{name}.stl"), tolerance=0.03, angular_tolerance=0.2)
        export_step(part, str(HERE / "step" / f"{name}.step"))
        s = part.bounding_box().size
        print(f"{name:18s} {s.X:6.1f} x {s.Y:6.1f} x {s.Z:5.1f} mm   {part.volume / 1000:5.1f} cm3   bodies {len(part.solids())}")
    for name, part in {"keycap": keycap, "plate": plate, **placed, **make_boards(),
                       "other/plate-without-snaps": make_plate(snaps=False)}.items():
        export_stl(part, str(HERE / "check" / f"{name}.stl"), tolerance=0.05, angular_tolerance=0.25)
    (HERE / "check" / "sizes.json").write_text(json.dumps(dict(
        W=W, D=D, H=H, W1=W1, NOTCH=NOTCH, cable=(CABLE_X, CABLE_Z, CABLE_HOLE / 2), mains=(XR - 5, RYC, 13), control=(EX1 - 1, EYC, 9))))


if __name__ == "__main__":
    main()
