"""The modelled cosmetics (all but the first five, which are in meshgen.py). Coordinates are Bedrock pixels: y up from
the feet, the head pivot at y 24, the back of the body at z 2. Wings hang off the back, hats sit on the head (top at
y 32), pets are built round (0, 0, 0)."""
import math
import numpy as np
from meshgen import (Model, Paint, rgb, mix, seg, plane, flat, prism, lathe, ring, spin, bob, wave, _turn)

MODELS = {}


def model(fn):
    MODELS[fn.__name__.removeprefix("w_").removeprefix("h_")] = fn
    return fn


def smooth(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def alpha(mask):
    return np.where(mask, 255.0, 0.0)


def rgba(col, a=None):
    """col (..., 4) with alpha replaced."""
    out = np.array(col, float)
    if a is not None:
        a = np.asarray(a, float)
        out = np.broadcast_to(out, np.broadcast_shapes(out.shape[:-1], a.shape) + (4,)).copy()
        out[..., 3] = a
    return out


# ================================================================== wings

SIDES = (("right", -1), ("left", 1))


def wing_anims(m, names, idle=(4, 3.0, 18), fly=(26, 0.9, 4), phase=0.0):
    """Fold-back idle and strong flap for each (bone, side) pair. idle/fly: (amplitude, period, rest angle)."""
    idle_b, fly_b = {}, {}
    for bone, s, ph in names:
        a, p, o = idle
        idle_b[bone] = {"rotation": wave(-s * a, p, phase=ph, axis=1, offset=s * o)}
        a, p, o = fly
        fly_b[bone] = {"rotation": wave(-s * a, p, phase=ph, axis=1, offset=s * o)}
    m.anim("idle", idle[1], idle_b)
    m.anim("fly", fly[1], fly_b)


def feather_paint(base, tip, edge=None, seed=0, sheen=None, tipcol=None, bars=None):
    """A hanging feather: v runs from the root (top) to the tip (bottom)."""
    def fn(u, v):
        col = mix(base, tip, smooth(v, 0.1, 1.0))
        if tipcol:
            col = mix(col, tipcol, smooth(v, 0.72, 0.92))
        if sheen:
            col = mix(col, sheen, 0.35 * np.exp(-((u - 0.3) ** 2) / 0.02))
        if bars:
            col = mix(col, bars, 0.45 * (np.sin(v * 18) > 0.6))
        shaft = np.exp(-((u - 0.5) ** 2) / 0.006)
        col = mix(col, "#ffffff", 0.35 * shaft * (1 - v))
        barbs = 0.92 + 0.08 * np.sin((v * 14 + np.abs(u - 0.5) * 6) * math.pi)
        col[..., :3] *= barbs[..., None]
        side = np.minimum(u, 1 - u)
        col[..., :3] *= (0.78 + 0.22 * np.clip(side * 7, 0, 1))[..., None]
        if edge:
            col = mix(col, edge, smooth(np.abs(u - 0.5), 0.36, 0.5))
        r = ((u - 0.5) / 0.5) ** 2 + ((v - 0.86) / 0.14) ** 2
        return rgba(col, alpha(~((v > 0.86) & (r > 1))))
    return Paint.field(fn, seed=seed)


def leaf_paint(base, vein, seed=0):
    def fn(u, v):
        x = (u - 0.5) * 2
        width = np.sin(np.clip(v, 0, 1) * math.pi) ** 0.7
        inside = np.abs(x) < width * 0.98
        col = mix(base, "#1d4a1a", 0.35 * np.abs(x))
        col = mix(col, vein, np.exp(-x ** 2 / 0.004) * 0.9)
        side = np.abs(np.sin((v * 7 - np.abs(x) * 2.2) * math.pi))
        col = mix(col, vein, 0.45 * (side < 0.12) * (np.abs(x) < width * 0.85))
        return rgba(col, alpha(inside))
    return Paint.field(fn, seed=seed)


def petal_paint(base, tip, seed=0):
    def fn(u, v):
        x = (u - 0.5) * 2
        width = np.sqrt(np.clip(np.sin(v * math.pi * 0.95 + 0.1), 0, 1))
        notch = (v > 0.9) & (np.abs(x) < 0.18)
        col = mix(base, tip, smooth(v, 0.2, 1.0))
        col = mix(col, "#ffffff", 0.3 * np.exp(-x ** 2 / 0.03) * (1 - v))
        return rgba(col, alpha((np.abs(x) < width) & ~notch))
    return Paint.field(fn, seed=seed)


def feathered(ident, base, tip, cover, arm, edge=None, glow_tips=None, specks=None, pairs=1, sheen=None,
              tipcol=None, bars=None, painter=None, cover_painter=None, arm_edge=None):
    m = Model(ident, tex=1024 if pairs > 1 else 512, density=4)
    names = []
    rng = np.random.default_rng(len(ident))
    for k in range(pairs):
        f = 1.0 - 0.3 * k
        dy = -6.5 * k
        for side, s in SIDES:
            bone = f"{side}_wing{k if k else ''}"
            root = [s * 2, 22.5 + dy, 2.4 + 0.9 * k]
            m.bone(bone, root)
            names.append((bone, s, 0.5 * k))
            span = 11 * f
            m.cube(m.bones[-1], [min(s * 2, s * (2 + span)), 22 + dy, 2.4 + 0.9 * k], [span, 2.2 * f, 1.2],
                   Paint.grad(arm, cover, edge=0.12, noise=3), rotation=(0, 0, -s * 14), pivot=[s * 2, 23 + dy, 3])
            if arm_edge:
                m.cube(m.bones[-1], [min(s * 2, s * (2 + span)), 21.7 + dy, 2.35 + 0.9 * k], [span, 0.5, 1.3],
                       Paint.grad(arm_edge, arm_edge, edge=0.1, noise=4, shine=0.3), rotation=(0, 0, -s * 14),
                       pivot=[s * 2, 23 + dy, 3])
            wing = m.bones[-1]
            glow = None
            if glow_tips or specks:
                glow = m.bone(f"glow_{bone}", root, parent=bone)
            for i in range(7):
                x = s * (3.0 + i * 1.6 * f)
                top = 23.4 + i * 0.4 * f + dy
                length = (8.5 + i * 1.2) * f
                rot = (0, 0, -s * (4 + i * 5))
                piv = [x, top, 3.2 + 0.9 * k]
                z = 3.0 + (i % 2) * 0.12 + 0.9 * k
                paint = painter(base, tip, seed=i + 10 * k) if painter else \
                    feather_paint(base, tip, edge=edge, seed=i + 10 * k, sheen=sheen, tipcol=tipcol, bars=bars)
                m.cube(wing, [x - 1.15 * f, top - length, z], [2.3 * f, length, 0.4], paint, rotation=rot, pivot=piv)
                if glow_tips:
                    m.cube(glow, [x - 0.8 * f, top - length + 0.4, z - 0.05], [1.6 * f, 1.6, 0.5],
                           Paint.grad(glow_tips, glow_tips, edge=0.0, noise=8, shine=0.4), rotation=rot, pivot=piv)
                if specks:
                    for _ in range(2):
                        yy = top - length * rng.uniform(0.25, 0.85)
                        m.cube(glow, [x - 0.3 + rng.uniform(-0.5, 0.5), yy, z + 0.42], [0.5, 0.5, 0.1],
                               Paint.solid(specks), rotation=rot, pivot=piv)
            for i in range(6):
                x = s * (3.2 + i * 1.7 * f)
                top = 24.0 + i * 0.45 * f + dy
                p = cover_painter(cover, tip, seed=20 + i) if cover_painter else \
                    feather_paint(cover, cover, edge=edge, seed=20 + i, sheen=sheen)
                m.cube(wing, [x - 1.2 * f, top - 4.5 * f, 3.55 + 0.9 * k], [2.4 * f, 4.5 * f, 0.4], p,
                       rotation=(0, 0, -s * (6 + i * 4)), pivot=[x, top, 3.7 + 0.9 * k])
    wing_anims(m, names)
    return m


@model
def w_moonlit():
    return feathered("moonlit", "#b79cff", "#6c4bd6", "#d9cbff", "#efe8ff", specks="#f5e6ff")


@model
def w_frost():
    return feathered("frost", "#bfe9ff", "#7cc4f2", "#e3f6ff", "#ffffff", tipcol="#ffffff")


@model
def w_raven():
    return feathered("raven", "#2a2d3a", "#11131a", "#333747", "#3b4052", sheen="#4a7dff")


@model
def w_dusk():
    return feathered("dusk", "#8e5bd6", "#ff9a4a", "#b38ae6", "#d7c0f5")


@model
def w_owl():
    return feathered("owl", "#9a6a3e", "#6b4425", "#b98a5c", "#d8b48a", tipcol="#f3e3c4", bars="#4a2e17")


@model
def w_angel():
    return feathered("angel", "#ffffff", "#dfe7fb", "#ffffff", "#ffffff", edge="#ffe08a", arm_edge="#f2c24f")


@model
def w_phoenix():
    return feathered("phoenix", "#ff3d1f", "#ffb02e", "#ff6a2a", "#ffd36b", tipcol="#fff070", glow_tips="#ffd23f")


@model
def w_fallen():
    return feathered("fallen", "#1d1a22", "#0d0b10", "#2a2530", "#36303e", tipcol="#c0102a")


@model
def w_seraph():
    return feathered("seraph", "#ffffff", "#e7ecfa", "#ffffff", "#ffffff", edge="#ffd86b", glow_tips="#ffe9a0", pairs=2,
                     arm_edge="#f2c24f")


@model
def w_starlight():
    return feathered("starlight", "#1f2a63", "#0b1033", "#2c3a80", "#3a4aa0", specks="#fff6c0", pairs=2,
                     tipcol="#5b3fb0")


@model
def w_verdant():
    return feathered("verdant", "#5fbf4a", "#2f8a2c", "#78d35d", "#4f8f2f",
                     painter=lambda b, t, seed: leaf_paint(b, "#c8f0a0", seed),
                     cover_painter=lambda b, t, seed: leaf_paint("#8fdc6a", "#d8f8b8", seed))


@model
def w_sakura():
    return feathered("sakura", "#ffc3d8", "#ff8fb6", "#ffe0ea", "#ffd1e0",
                     painter=lambda b, t, seed: petal_paint(b, t, seed),
                     cover_painter=lambda b, t, seed: petal_paint("#ffe6ef", "#ffb3cc", seed))


# ---------------------------------------------------------------- insect wings

def lobe(u, v, cx, cy, rx, ry, tail=None):
    inside = ((u - cx) / rx) ** 2 + ((v - cy) / ry) ** 2 < 1
    if tail:
        tx, ty, tw = tail
        t = np.clip((v - cy) / (ty - cy + 1e-6), 0, 1)
        inside |= (np.abs(u - (cx + (tx - cx) * t)) < tw * (1 - t) + 0.02) & (v > cy) & (v < ty)
    return inside


def insect(ident, fore_fn, hind_fn, glow=False, fore=(13, 11), hind=(10, 9), idle=(6, 2.6, 22), fly=(38, 0.5, 8),
           tex=512, extra=None):
    m = Model(ident, tex=tex, density=5)
    names = []
    for side, s in SIDES:
        bone = f"glow_{side}_wing" if glow else f"{side}_wing"
        m.bone(bone, [s * 1.5, 21, 2.6])
        names.append((bone, s, 0.0))
        b = m.bones[-1]
        fw, fh = fore
        hw, hh = hind
        x0, x1 = s * 1.5, s * (1.5 + fw)
        plane(m, b, x0, x1, 21, 21 + fh, 3.0, Paint.field(fore_fn, noise=2), root_x=x0,
              rotation=(0, 0, -s * 12), pivot=[s * 1.5, 21.5, 3.0])
        x1 = s * (1.5 + hw)
        plane(m, b, x0, x1, 21 - hh, 21.5, 3.1, Paint.field(hind_fn, noise=2), root_x=x0,
              rotation=(0, 0, s * 10), pivot=[s * 1.5, 21, 3.1])
        if extra:
            extra(m, b, s)
    wing_anims(m, names, idle=idle, fly=fly)
    return m


def veins(u, v, n=5, w=0.035):
    """n veins fanning out from the root corner (u 0, v 1)."""
    a = np.arctan2(1.0 - v, u + 0.02)
    return np.abs(np.sin(a * 2 * n)) < w * 4


@model
def w_bee():
    def fore(u, v):
        inside = lobe(u, v, 0.55, 0.62, 0.48, 0.4)
        col = mix("#e8f6ff", "#bfe2f7", v)
        col = mix(col, "#2a2a2a", 0.85 * veins(u, v, 6))
        rim = ~lobe(u, v, 0.55, 0.62, 0.45, 0.36)
        col = mix(col, "#2a2a2a", 0.8 * rim)
        return rgba(col, np.where(inside, np.where(rim | veins(u, v, 6), 235, 120), 0))

    def hind(u, v):
        inside = lobe(u, v, 0.5, 0.35, 0.47, 0.33)
        col = mix("#e8f6ff", "#bfe2f7", v)
        rim = ~lobe(u, v, 0.5, 0.35, 0.43, 0.29)
        col = mix(col, "#2a2a2a", 0.8 * (rim | veins(u, 1 - v, 4)))
        return rgba(col, np.where(inside, np.where(rim, 235, 120), 0))
    return insect("bee", fore, hind, glow=True, fore=(10, 7), hind=(7, 5), fly=(40, 0.25, 6))


@model
def w_fairy():
    def fore(u, v):
        inside = lobe(u, v, 0.55, 0.55, 0.47, 0.42)
        col = mix("#f4e8ff", "#b9e8ff", u)
        rim = ~lobe(u, v, 0.55, 0.55, 0.43, 0.37)
        col = mix(col, "#ffffff", 0.9 * rim)
        return rgba(col, np.where(inside, np.where(rim, 250, 110), 0))

    def hind(u, v):
        inside = lobe(u, v, 0.45, 0.4, 0.42, 0.36, tail=(0.8, 0.98, 0.12))
        col = mix("#ffe6fb", "#c7f0ff", u)
        rim = ~lobe(u, v, 0.45, 0.4, 0.38, 0.31)
        col = mix(col, "#ffffff", 0.9 * rim)
        return rgba(col, np.where(inside, np.where(rim, 250, 110), 0))
    return insect("fairy", fore, hind, glow=True, fore=(12, 13), hind=(10, 10), fly=(30, 0.5, 8))


def butterfly(ident, base, dark, spots=None, tails=False, glow=False, galaxy=False):
    def colour(u, v, fore):
        if galaxy:
            sw = np.sin(u * 9 + np.sin(v * 7) * 2) * 0.5 + 0.5
            col = mix("#1b0f4a", "#7a3cff", sw)
            col = mix(col, "#ff5fd2", smooth(np.sin(v * 11 - u * 5), 0.6, 1.0) * 0.7)
            rng = np.random.default_rng(7 if fore else 8)
            stars = rng.random(u.shape) > 0.985
            col = mix(col, "#ffffff", stars)
        else:
            col = mix(base, dark, 0.15 * v)
            col = mix(col, dark, 0.9 * veins(u, v if fore else 1 - v, 5, 0.02))
        return col

    def fore(u, v):
        inside = lobe(u, v, 0.52, 0.55, 0.48, 0.45)
        col = colour(u, v, True)
        rim = ~lobe(u, v, 0.52, 0.55, 0.42, 0.38)
        col = mix(col, dark, 0.95 * rim)
        if spots:
            sp = (np.sin(u * 40) > 0.5) & (np.sin(v * 40) > 0.5) & rim & lobe(u, v, 0.52, 0.55, 0.47, 0.44)
            col = mix(col, spots, sp)
        return rgba(col, alpha(inside))

    def hind(u, v):
        inside = lobe(u, v, 0.45, 0.42, 0.43, 0.38, tail=(0.75, 0.99, 0.13) if tails else None)
        col = colour(u, v, False)
        rim = ~lobe(u, v, 0.45, 0.42, 0.37, 0.32)
        col = mix(col, dark, 0.95 * rim * (v < 0.8))
        if tails:
            eye = ((u - 0.5) ** 2 + (v - 0.4) ** 2) < 0.012
            col = mix(col, "#f2d36b", eye)
            col = mix(col, "#5a3b2a", ((u - 0.5) ** 2 + (v - 0.4) ** 2) < 0.004)
        return rgba(col, alpha(inside))
    return insect(ident, fore, hind, glow=glow, hind=(10, 12) if tails else (10, 9))


@model
def w_monarch():
    return butterfly("monarch", "#ff8a1c", "#1a1410", spots="#ffffff")


@model
def w_morpho():
    m = butterfly("morpho", "#2fa6ff", "#0b1e4a")
    return m


@model
def w_luna():
    return butterfly("luna", "#bff2b0", "#6aa86a", tails=True)


@model
def w_nebula():
    return butterfly("nebula", "#3b1f8a", "#120a2e", glow=True, galaxy=True)


# ---------------------------------------------------------------- membrane wings

def membrane(ident, skin_top, skin_bottom, bone_col, edge_glow=None, spikes=False, veins_col=None, cloud=False,
             crackle=None, tex=512):
    m = Model(ident, tex=tex, density=4)
    names = []
    for side, s in SIDES:
        bone = f"{side}_wing"
        m.bone(bone, [s * 2, 22.5, 2.6])
        names.append((bone, s, 0.0))
        b = m.bones[-1]
        tipx = 15.0
        # finger tips along the bottom edge (distance out from the root, height)
        pts = [(0.0, 21.0), (4.0, 15.0), (8.5, 12.5), (12.5, 15.5), (tipx, 29.0)]

        def shape(u, v, pts=pts):
            x = u * tipx
            y = 30.0 - v * 18.0
            top = np.interp(x, [0, 5.5, tipx], [23.6, 26.6, 29.8])
            xs = [p[0] for p in pts]
            ys = [p[1] for p in pts]
            base = np.interp(x, xs, ys)
            # scallops: the edge sags upward between fingers
            seg_i = np.clip(np.searchsorted(xs, x) - 1, 0, len(xs) - 2)
            x0 = np.take(xs, seg_i)
            x1 = np.take(xs, seg_i + 1)
            t = (x - x0) / (x1 - x0)
            sag = np.sin(t * math.pi) * 2.2
            bottom = base + sag
            return (y < top) & (y > bottom), y, x, bottom

        def skin(u, v):
            inside, y, x, bottom = shape(u, v)
            col = mix(skin_top, skin_bottom, smooth(v, 0.1, 0.9))
            if veins_col:
                col = mix(col, veins_col, 0.5 * (np.abs(np.sin(x * 1.3 + y * 0.4)) < 0.08))
            if cloud:
                n = np.sin(x * 0.9) * np.sin(y * 0.7) + np.sin(x * 0.37 + y * 0.53)
                col = mix(col, "#cfd8e6", smooth(n, 0.4, 1.6) * 0.6)
            edge = (y - bottom) < 0.9
            if edge_glow is None:
                col = mix(col, mix(skin_bottom, "#000000", 0.4), 0.7 * edge)
            return rgba(col, alpha(inside))

        plane(m, b, s * 2, s * (2 + tipx), 12, 30, 3.0, Paint.field(skin, noise=3), root_x=s * 2)
        if edge_glow or crackle:
            g = m.bone(f"glow_{side}_edge", [s * 2, 22.5, 2.6], parent=bone)

            def edge(u, v):
                inside, y, x, bottom = shape(u, v)
                band = inside & ((y - bottom) < 0.8)
                col = mix(edge_glow or crackle, "#ffffff", 0.2)
                a = band.copy()
                if crackle:
                    bolt = np.abs(np.sin(x * 1.7) * 2.0 + 20 - y) < 0.35
                    bolt |= np.abs(np.sin(x * 2.3 + 1) * 1.5 + 17 - y) < 0.3
                    a = a | (bolt & inside)
                return rgba(col, alpha(a))
            plane(m, g, s * 2, s * (2 + tipx), 12, 30, 2.9, Paint.field(edge, noise=0), root_x=s * 2, thick=0.1)
        bonep = Paint.grad(bone_col, bone_col, edge=0.2, noise=5, shine=0.15)
        elbow = [s * 7.5, 25.8, 3.25]
        tip = [s * (2 + tipx), 29.0, 3.3]
        seg(m, b, [s * 2, 22.8, 3.2], elbow, 1.1, bonep)
        seg(m, b, elbow, tip, 0.9, bonep)
        for fx, fy in pts[1:4]:
            seg(m, b, [s * 13.5, 28.2, 3.3], [s * (2 + fx), fy, 3.25], 0.5, bonep)
        if spikes:
            for px, py in ((s * 7.5, 26.6), (s * 11, 28.0), (s * (2 + tipx), 29.6)):
                seg(m, b, [px, py, 3.3], [px + s * 0.6, py + 2.0, 3.3], 0.6, Paint.grad("#e8e0c8", "#b8ab88", edge=0.1, noise=3))
    wing_anims(m, names, idle=(5, 3.2, 20), fly=(30, 1.0, 6))
    return m


@model
def w_void():
    return membrane("void", "#2a1745", "#120a20", "#3a2a55", edge_glow="#b45cff")


@model
def w_dragon():
    return membrane("dragon", "#3f8a5a", "#1f4a33", "#5a6e4a", spikes=True, veins_col="#2d6b42")


@model
def w_demon():
    return membrane("demon", "#a3121f", "#4a0610", "#3a0a0e", edge_glow="#ff7a1a")


@model
def w_storm():
    return membrane("storm", "#5a6a82", "#2c3648", "#47546a", cloud=True, crackle="#fff27a")


# ---------------------------------------------------------------- other wings

@model
def w_skeletal():
    m = Model("skeletal", tex=512, density=4)
    names = []
    bonep = Paint.grad("#f2ecdc", "#cfc5aa", edge=0.18, noise=6)
    for side, s in SIDES:
        bone = f"{side}_wing"
        m.bone(bone, [s * 2, 22.5, 2.6])
        names.append((bone, s, 0.0))
        b = m.bones[-1]
        g = m.bone(f"glow_{side}_joints", [s * 2, 22.5, 2.6], parent=bone)
        elbow = [s * 7.5, 26.0, 3.2]
        wrist = [s * 13.5, 28.5, 3.3]
        seg(m, b, [s * 2, 22.8, 3.1], elbow, 1.2, bonep)
        seg(m, b, elbow, wrist, 1.0, bonep)
        for fx, fy in ((6, 14.5), (10, 12.5), (14.5, 15.5), (16.5, 22)):
            seg(m, b, wrist, [s * (2 + fx), fy, 3.25], 0.6, bonep)
            m.cube(g, [s * (2 + fx) - 0.5, fy - 0.5, 2.75], [1.0, 1.0, 1.0], Paint.grad("#9bffcf", "#3cff9e", edge=0.0, noise=6))
        for j in (elbow, wrist):
            m.cube(g, [j[0] - 0.75, j[1] - 0.75, j[2] - 0.75], [1.5, 1.5, 1.5], Paint.grad("#9bffcf", "#3cff9e", edge=0.0, noise=6))
    wing_anims(m, names, idle=(5, 3.2, 20), fly=(30, 1.0, 6))
    return m


@model
def w_crystal():
    m = Model("crystal", tex=512, density=4)
    names = []
    shard = lambda a, b: Paint.grad(a, b, edge=0.25, noise=3, shine=0.35)
    for side, s in SIDES:
        bone = f"{side}_wing"
        m.bone(bone, [s * 2, 22.5, 2.6])
        names.append((bone, s, 0.0))
        b = m.bones[-1]
        g = m.bone(f"glow_{side}_shards", [s * 2, 22.5, 2.6], parent=bone)
        for i, (ang, length, w) in enumerate(((-10, 13, 2.4), (-30, 15, 2.6), (-52, 14, 2.4), (-75, 11, 2.2), (-100, 8, 2.0))):
            a = math.radians(ang)
            p0 = [s * 2.5, 22.5, 3.2 + 0.1 * i]
            p1 = [s * (2.5 + math.cos(a) * length), 22.5 - math.sin(a) * length, 3.2 + 0.1 * i]
            seg(m, b if i % 2 == 0 else g, p0, p1, w, shard("#dff6ff", "#7cc8ff") if i % 2 == 0 else
                Paint.field(lambda u, v: rgba(mix("#e8fbff", "#9fdcff", v), 190), noise=4), depth=1.0)
        for i in range(4):
            a = math.radians(-20 - i * 22)
            p0 = [s * (3 + math.cos(a) * 9), 22.5 - math.sin(a) * 9, 3.7]
            p1 = [s * (3 + math.cos(a) * 13), 22.5 - math.sin(a) * 13, 3.7]
            seg(m, g, p0, p1, 1.0, Paint.field(lambda u, v: rgba(mix("#ffffff", "#c8eeff", v), 220), noise=2), depth=0.8)
    wing_anims(m, names, idle=(3, 3.6, 20), fly=(22, 1.0, 6))
    return m


@model
def w_circuit():
    m = Model("circuit", tex=512, density=4)
    names = []
    plate = Paint.grad("#4a505c", "#2a2e36", edge=0.3, noise=4, shine=0.12)
    for side, s in SIDES:
        bone = f"{side}_wing"
        m.bone(bone, [s * 2, 22.5, 2.6])
        names.append((bone, s, 0.0))
        b = m.bones[-1]
        g = m.bone(f"glow_{side}_lines", [s * 2, 22.5, 2.6], parent=bone)
        for i, (ang, length) in enumerate(((-12, 13), (-30, 14), (-48, 13), (-66, 11), (-84, 9))):
            piv = [s * 2.5, 23.0, 3.2]
            rot = (0, 0, s * ang)
            x0 = s * 2.5 if s > 0 else -2.5 - length
            m.cube(b, [x0, 22.0, 3.0 + 0.25 * i], [length, 2.2, 0.6], plate, rotation=rot, pivot=piv)
            m.cube(g, [x0 + (0.6 if s > 0 else 0.4), 22.95, 3.0 + 0.25 * i + 0.62], [length - 1.0, 0.3, 0.1],
                   Paint.solid("#3ff0ff"), rotation=rot, pivot=piv)
        m.cube(b, [min(s * 1.5, s * 5), 21.0, 2.6], [3.5, 4.0, 1.4], Paint.grad("#5a616e", "#33373f", edge=0.3, noise=3), )
        m.cube(g, [min(s * 2.5, s * 4), 22.5, 4.0], [1.5, 1.0, 0.1], Paint.solid("#3ff0ff"))
    wing_anims(m, names, idle=(3, 3.6, 20), fly=(22, 1.0, 6))
    return m


# ================================================================== hats
# The head is the box x -4..4, y 24..32, z -4..4 (front of the face at z -4).

def hat(ident, **kw):
    return Model(ident, tex=kw.pop("tex", 512), density=kw.pop("density", 4))


@model
def h_cat_ears():
    m = hat("cat_ears")
    r = m.bone("ears", [0, 24, 0])
    fur = Paint.grad("#3a3a42", "#26262c", edge=0.15, noise=4)
    pink = Paint.grad("#ffb3c7", "#e88aa5", edge=0.0, noise=3)
    for s in (-1, 1):
        cx = s * 2.6
        for i, (w, h) in enumerate(((3.0, 1.2), (2.4, 1.1), (1.7, 1.0), (1.0, 0.9))):
            m.cube(r, [cx - w / 2, 32 + i * 1.0, -1.2], [w, 1.0, 1.4], fur, rotation=(0, 0, s * 8), pivot=[cx, 32, -0.5])
        for i, (w, h) in enumerate(((1.8, 1.0), (1.2, 1.0), (0.6, 0.8))):
            m.cube(r, [cx - w / 2, 32.2 + i * 1.0, -1.35], [w, 1.0, 0.2], pink, rotation=(0, 0, s * 8), pivot=[cx, 32, -0.5])
    m.anim("idle", 4.0, {"ears": {"rotation": {"0.0": [0, 0, 0], "3.4": [0, 0, 0], "3.6": [-8, 0, 0], "3.8": [0, 0, 0], "4.0": [0, 0, 0]}}})
    return m


@model
def h_fox_ears():
    m = hat("fox_ears")
    r = m.bone("ears", [0, 24, 0])
    fur = Paint.field(lambda u, v: mix("#ff8a2a", "#fff1dd", smooth(1 - v, 0.65, 0.85)), noise=5)
    inner = Paint.grad("#fff1dd", "#ffd9b0", edge=0.0, noise=3)
    for s in (-1, 1):
        cx = s * 2.6
        for i, w in enumerate((3.2, 2.6, 2.0, 1.4, 0.8)):
            m.cube(r, [cx - w / 2, 32 + i * 1.0, -1.0], [w, 1.0, 1.4], fur, rotation=(0, 0, s * 12), pivot=[cx, 32, -0.4])
        for i, w in enumerate((2.0, 1.4, 0.8)):
            m.cube(r, [cx - w / 2, 32.2 + i * 1.0, -1.15], [w, 1.0, 0.2], inner, rotation=(0, 0, s * 12), pivot=[cx, 32, -0.4])
    m.anim("idle", 3.0, {"ears": {"rotation": wave(2, 3.0, axis=2)}})
    return m


@model
def h_bunny_ears():
    m = hat("bunny_ears")
    up = m.bone("ear_up", [-2.2, 32, 0])
    flop = m.bone("ear_flop", [2.2, 32, 0])
    fur = Paint.grad("#ffffff", "#e8e4ea", edge=0.15, noise=3)
    pink = Paint.grad("#ffc6d6", "#f39bb8", edge=0.0, noise=2)
    m.cube(up, [-3.4, 32, -0.9], [2.4, 9, 1.4], fur, rotation=(0, 0, -6), pivot=[-2.2, 32, 0])
    m.cube(up, [-3.0, 32.6, -1.0], [1.6, 7.6, 0.2], pink, rotation=(0, 0, -6), pivot=[-2.2, 32, 0])
    # positive z turns an upright cube towards +x (outwards on this side)
    m.cube(flop, [1.0, 32, -0.9], [2.4, 5, 1.4], fur, rotation=(0, 0, 10), pivot=[2.2, 32, 0])
    m.cube(flop, [1.0, 36.4, -0.9], [2.4, 4.5, 1.4], fur, rotation=(0, 0, 105), pivot=[2.2, 36.9, 0])
    m.cube(flop, [1.4, 32.5, -1.0], [1.6, 4.2, 0.2], pink, rotation=(0, 0, 10), pivot=[2.2, 32, 0])
    m.anim("idle", 2.4, {"ear_flop": {"rotation": wave(5, 2.4, axis=2)}, "ear_up": {"rotation": wave(2, 2.4, axis=2, phase=1)}})
    return m


@model
def h_beanie():
    m = hat("beanie")
    r = m.bone("beanie", [0, 24, 0])
    knit = Paint.field(lambda u, v: mix(mix("#3b6fd8", "#ffffff", (np.floor(v * 4) % 2) * 0.85), "#000000",
                                          0.12 * (np.sin(u * 60) > 0)), noise=4)
    cuff = Paint.field(lambda u, v: mix("#2a55b0", "#1e3f88", 0.3 * (np.sin(u * 50) > 0)), noise=3)
    prism(m, r, 0, 0, 30.5, 2.2, 4.75, cuff, sides=2)
    lathe(m, r, 0, 0.3, 32.7, [(1.2, 4.5), (1.0, 4.2), (0.9, 3.7), (0.8, 3.0), (0.6, 2.0)], knit, sides=2)
    prism(m, r, 0, 0.3, 37.0, 1.8, 1.1, Paint.grad("#ffffff", "#dcdcdc", edge=0.1, noise=8), sides=2)
    return m


@model
def h_party_hat():
    m = hat("party_hat")
    r = m.bone("hat", [0, 24, 0], rotation=(0, 0, 8))
    stripes = Paint.field(lambda u, v: mix("#ff4f9a", "#ffd23f", (np.floor(v * 3 + u * 2) % 2)), noise=3)
    lathe(m, r, 0, 0, 32, [(1.0, 3.2 - i * 0.36) for i in range(9)], stripes, sides=2)
    g = m.bone("glow_pom", [0, 24, 0], parent="hat")
    prism(m, g, 0, 0, 41, 1.6, 1.0, Paint.grad("#fff7a0", "#ffe14a", edge=0.0, noise=8), sides=2)
    return m


@model
def h_headphones():
    m = hat("headphones")
    r = m.bone("phones", [0, 24, 0])
    band = Paint.grad("#2b2d33", "#1a1b1f", edge=0.2, noise=3, shine=0.15)
    pts = [(-4.6, 28), (-4.4, 31), (-3.4, 33.0), (-1.6, 33.8), (0, 34.0), (1.6, 33.8), (3.4, 33.0), (4.4, 31), (4.6, 28)]
    for a, b in zip(pts, pts[1:]):
        seg(m, r, [a[0], a[1], 0], [b[0], b[1], 0], 0.9, band, depth=1.6)
    g = m.bone("glow_cups", [0, 24, 0], parent="phones")
    for s in (-1, 1):
        m.cube(r, [4.0 if s > 0 else -5.6, 26.2, -1.8], [1.6, 3.6, 3.6],
               Paint.grad("#3a3d45", "#24262b", edge=0.25, noise=3))
        m.cube(g, [5.6 if s > 0 else -5.75, 26.9, -1.1], [0.15, 2.2, 2.2], Paint.grad("#7af0ff", "#2fc6ff", edge=0.0, noise=5))
    return m


@model
def h_flower_crown():
    m = hat("flower_crown")
    r = m.bone("crown", [0, 24, 0])
    vine = Paint.grad("#4f9a3a", "#2f6b26", edge=0.15, noise=4)
    ring(m, r, 0, 31.6, 0, 4.7, 0.6, 0.6, vine, n=18)
    cols = ["#ff7ab0", "#fff07a", "#b48cff", "#ff9a5a", "#ffffff", "#7ad0ff"]
    for k in range(10):
        a = 2 * math.pi * k / 10 + 0.2
        x, z = 4.8 * math.cos(a), 4.8 * math.sin(a)
        c = cols[k % len(cols)]
        for rot in (0, 45):
            m.cube(r, [x - 0.8, 31.8, z - 0.8], [1.6, 0.6, 1.6], Paint.grad(c, c, edge=0.15, noise=5), rotation=(0, rot, 0), pivot=[x, 32, z])
        m.cube(r, [x - 0.35, 32.2, z - 0.35], [0.7, 0.4, 0.7], Paint.solid("#ffd23f"))
        if k % 2:
            m.cube(r, [x - 0.2, 31.2, z - 1.1], [0.4, 0.3, 1.2], Paint.solid("#5aa83f"), rotation=(0, math.degrees(-a), 0), pivot=[x, 31.3, z])
    return m


@model
def h_cowboy():
    m = hat("cowboy")
    r = m.bone("hat", [0, 24, 0], rotation=(-5, 0, 0))
    leather = Paint.field(lambda u, v: mix("#9a6234", "#6e4221", v * 0.6 + 0.2 * np.sin(u * 30) ** 2), noise=5)
    # brim curls up at the sides: three bands, the outer ones tilted up
    m.cube(r, [-4.5, 31.6, -6.5], [9, 0.6, 13], leather)
    for s in (-1, 1):
        m.cube(r, [s * 4.5 if s > 0 else -7.5, 31.6, -6.0], [3.0, 0.6, 12], leather, rotation=(0, 0, s * 28), pivot=[s * 4.5, 31.9, 0])
    lathe(m, r, 0, 0.2, 32.2, [(1.2, 3.6), (1.2, 3.5), (1.2, 3.3), (1.0, 3.0)], leather, sides=2)
    m.cube(r, [-1.2, 36.0, -2.8], [2.4, 0.6, 5.6], leather)
    prism(m, r, 0, 0.2, 32.2, 1.0, 3.75, Paint.grad("#3a2414", "#2a190d", edge=0.2, noise=3), sides=2, top=False)
    return m


@model
def h_chef():
    m = hat("chef")
    r = m.bone("hat", [0, 24, 0])
    white = Paint.grad("#ffffff", "#e6e6ea", edge=0.08, noise=3)
    prism(m, r, 0, 0, 31.5, 2.6, 4.6, Paint.field(lambda u, v: mix("#f4f4f6", "#dcdce2", 0.5 * (np.sin(u * 40) > 0.3)), noise=2), sides=2)
    lathe(m, r, 0, 0, 34.0, [(1.2, 4.6), (1.4, 5.2), (1.2, 5.3), (1.0, 4.8), (0.8, 3.8)], white, sides=3)
    for k in range(6):
        a = 2 * math.pi * k / 6
        prism(m, r, 3.2 * math.cos(a), 3.2 * math.sin(a), 37.0, 1.4, 2.0, white, sides=2)
    return m


def bent_cone(m, bone, y0, base_r, height, slices, paint, bend=(0.0, 0.0), curl=1.6, sides=2):
    """Cone whose tip drifts by bend (x, z) with the drift growing as curl power."""
    prof = []
    for i in range(slices):
        t = i / slices
        prof.append((height / slices, base_r * (1 - t) + 0.15))
    y = y0
    for i, (h, r) in enumerate(prof):
        t = (i / slices) ** curl
        prism(m, bone, bend[0] * t, bend[1] * t, y, h * 1.02, r, paint, sides)
        y += h
    return y, (bend[0], bend[1])


@model
def h_wizard():
    m = hat("wizard")
    r = m.bone("hat", [0, 24, 0])
    cloth = Paint.field(lambda u, v: mix("#3d2aa8", "#24186a", v * 0.7 + 0.1 * np.sin(u * 20)), noise=4)
    prism(m, r, 0, 0, 31.6, 0.6, 6.6, cloth, sides=3)
    top, (bx, bz) = bent_cone(m, r, 32.2, 4.0, 11, 14, cloth, bend=(2.5, 3.0))
    g = m.bone("glow_stars", [0, 24, 0], parent="hat")
    for (x, y, z) in ((-2.8, 33.6, -3.0), (1.5, 35.8, -2.4), (2.6, 33.4, 1.8), (-1.8, 37.6, 0.2), (0.3, 39.2, 1.6)):
        for rot in (0, 45):
            m.cube(g, [x - 0.45, y - 0.45, z - 0.1], [0.9, 0.9, 0.2], Paint.solid("#fff07a"), rotation=(0, 0, rot), pivot=[x, y, z])
    m.anim("idle", 3.0, {"glow_stars": {"position": bob(3.0, 0.25)}})
    return m


@model
def h_witch():
    m = hat("witch")
    r = m.bone("hat", [0, 24, 0], rotation=(0, 0, -4))
    felt = Paint.field(lambda u, v: mix("#2a2233", "#15111b", v * 0.8), noise=4)
    prism(m, r, 0, 0, 31.6, 0.5, 7.6, felt, sides=3)
    bent_cone(m, r, 32.1, 4.2, 10, 13, felt, bend=(-3.5, 2.5), curl=2.4)
    prism(m, r, 0, 0, 32.1, 1.3, 4.35, Paint.grad("#7a2aa8", "#5a1a80", edge=0.15, noise=3), sides=2, top=False)
    m.cube(r, [-1.0, 32.0, -4.6], [2.0, 1.5, 0.4], Paint.grad("#ffd86b", "#d09a2a", edge=0.3, noise=3, shine=0.3))
    m.cube(r, [-0.5, 32.4, -4.75], [1.0, 0.7, 0.2], Paint.solid("#2a2233"))
    return m


def horn(m, bone, pts, r0, r1, paint):
    n = len(pts) - 1
    for i in range(n):
        t = i / max(1, n - 1)
        seg(m, bone, pts[i], pts[i + 1], r0 * (1 - t) + r1 * t, paint)


@model
def h_devil_horns():
    m = hat("devil_horns")
    r = m.bone("horns", [0, 24, 0])
    red = Paint.grad("#e0262f", "#8a0d14", edge=0.1, noise=3, shine=0.35)
    for s in (-1, 1):
        pts = [(s * 2.6, 31.6, -1.6), (s * 3.0, 33.2, -1.8), (s * 3.1, 34.6, -2.4), (s * 2.8, 35.6, -3.3), (s * 2.3, 36.0, -4.1)]
        horn(m, r, pts, 1.6, 0.5, red)
    return m


@model
def h_ram_horns():
    m = hat("ram_horns")
    r = m.bone("horns", [0, 24, 0])
    horn_p = Paint.field(lambda u, v: mix("#d8c9a6", "#9c8a63", 0.5 + 0.5 * np.sin(v * 25)), noise=4)
    for s in (-1, 1):
        pts = []
        for i in range(10):
            a = i / 9 * math.pi * 1.5
            rad = 3.0 - i * 0.18
            pts.append((s * (4.4 + 0.25 * i), 31.0 + math.sin(a) * rad, -0.5 - math.cos(a) * rad + 1.5))
        horn(m, r, pts, 1.8, 0.6, horn_p)
    return m


@model
def h_antlers():
    m = hat("antlers")
    r = m.bone("antlers", [0, 24, 0])
    wood = Paint.grad("#9a7448", "#6b4c2a", edge=0.12, noise=5)
    for s in (-1, 1):
        base = (s * 2.5, 31.8, -0.5)
        mid = (s * 4.0, 35.5, 0.0)
        top = (s * 5.5, 39.5, 0.8)
        horn(m, r, [base, mid, top], 1.0, 0.6, wood)
        for start, end in ((mid, (s * 6.5, 37.0, -0.6)), ((s * 4.7, 37.4, 0.4), (s * 4.2, 40.2, -0.2)),
                           (base, (s * 1.6, 34.0, -1.8)), (top, (s * 7.0, 40.6, 0.2))):
            seg(m, r, start, end, 0.55, wood)
    return m


@model
def h_mushroom():
    m = hat("mushroom")
    r = m.bone("cap", [0, 24, 0])
    red = Paint.field(lambda u, v: mix(mix("#e83a3a", "#a81e1e", v * 0.7), "#ffffff",
                                        ((np.sin(u * 23) * np.sin(v * 9 + 1) > 0.82))), noise=3)
    lathe(m, r, 0, 0, 31.4, [(1.0, 6.0), (1.0, 5.9), (1.0, 5.4), (0.9, 4.6), (0.8, 3.4), (0.6, 2.0)], red, sides=3)
    prism(m, r, 0, 0, 31.0, 0.5, 5.6, Paint.grad("#f6ead2", "#e0d0b0", edge=0.0, noise=3), sides=3)
    return m


@model
def h_santa():
    m = hat("santa")
    r = m.bone("hat", [0, 24, 0])
    red = Paint.field(lambda u, v: mix("#d8222b", "#981017", v * 0.7), noise=4)
    fur = Paint.grad("#ffffff", "#e8e8ec", edge=0.05, noise=10)
    prism(m, r, 0, 0, 31.2, 1.8, 4.85, fur, sides=3)
    bent_cone(m, r, 33.0, 4.1, 7, 10, red, bend=(4.0, 1.0), curl=2.2)
    prism(m, r, 4.0, 1.0, 39.8, 1.8, 1.1, fur, sides=2)
    return m


@model
def h_propeller():
    m = hat("propeller")
    r = m.bone("cap", [0, 24, 0])
    p = m.bone("propeller", [0, 37.2, 0], parent="cap")
    quarters = Paint.field(lambda u, v: mix("#ff3b3b", "#3b8bff", (u > 0.5) ^ (v > 0.5)), noise=3)
    lathe(m, r, 0, 0, 31.6, [(1.4, 4.6), (1.2, 4.2), (1.0, 3.3), (0.6, 2.0)], quarters, sides=2)
    m.cube(r, [-3.0, 31.6, -6.8], [6.0, 0.5, 3.0], Paint.grad("#3b8bff", "#2a6ad0", edge=0.15, noise=2))
    m.cube(r, [-0.3, 35.6, -0.3], [0.6, 1.6, 0.6], Paint.solid("#cccccc"))
    for rot in (0, 120, 240):
        m.cube(p, [0, 37.0, -0.7], [4.5, 0.25, 1.4], Paint.grad("#ffe14a", "#ffb000", edge=0.1, noise=2), rotation=(0, rot, 6),
               pivot=[0, 37.1, 0])
    m.anim("idle", 0.6, {"propeller": {"rotation": spin(0.6)}})
    return m


@model
def h_viking():
    m = hat("viking")
    r = m.bone("helmet", [0, 24, 0])
    steel = Paint.grad("#c4cad4", "#808894", edge=0.12, noise=4, shine=0.3)
    lathe(m, r, 0, 0, 30.4, [(1.6, 4.7), (1.2, 4.7), (1.0, 4.4), (0.9, 3.8), (0.7, 2.8), (0.5, 1.6)], steel, sides=3)
    prism(m, r, 0, 0, 30.4, 1.2, 4.85, Paint.grad("#8a6a3a", "#5e4524", edge=0.2, noise=4), sides=3, top=False)
    m.cube(r, [-0.6, 28.0, -5.0], [1.2, 3.6, 0.6], steel)
    for k in range(8):
        a = 2 * math.pi * k / 8
        m.cube(r, [4.9 * math.cos(a) - 0.25, 30.8, 4.9 * math.sin(a) - 0.25], [0.5, 0.5, 0.5], Paint.solid("#e8e2d0"))
    bone_col = Paint.field(lambda u, v: mix("#f2ead2", "#c8b890", v), noise=3)
    for s in (-1, 1):
        pts = [(s * 4.6, 32.0, 0), (s * 6.4, 33.0, 0), (s * 7.6, 35.0, -0.3), (s * 8.0, 37.4, -0.8)]
        horn(m, r, pts, 1.6, 0.5, bone_col)
    return m


@model
def h_grad_cap():
    m = hat("grad_cap")
    r = m.bone("cap", [0, 24, 0])
    black = Paint.grad("#24242a", "#141418", edge=0.15, noise=3)
    prism(m, r, 0, 0, 31.4, 1.8, 4.5, black, sides=2)
    m.cube(r, [-5.5, 33.2, -5.5], [11, 0.6, 11], black, rotation=(0, 45, 0), pivot=[0, 33.5, 0])
    m.cube(r, [-0.4, 33.8, -0.4], [0.8, 0.3, 0.8], Paint.solid("#ffd23f"))
    t = m.bone("tassel", [0, 34.0, 0], parent="cap")
    gold = Paint.grad("#ffe27a", "#d49a1c", edge=0.1, noise=5)
    seg(m, t, [0, 34.0, 0], [5.5, 33.8, -3.0], 0.25, gold)
    m.cube(t, [5.1, 31.0, -3.4], [0.8, 2.8, 0.8], gold)
    m.anim("idle", 2.0, {"tassel": {"rotation": wave(5, 2.0, axis=1)}})
    return m


@model
def h_frog():
    m = hat("frog")
    r = m.bone("frog", [0, 24, 0])
    green = Paint.grad("#6fd65a", "#3e9a35", edge=0.12, noise=4)
    lathe(m, r, 0, 0, 31.8, [(1.0, 4.6), (1.0, 4.4), (0.8, 3.8), (0.5, 2.6)], green, sides=3)
    for s in (-1, 1):
        prism(m, r, s * 2.2, -1.6, 34.2, 2.0, 1.4, green, sides=2)
        m.cube(r, [s * 2.2 - 0.9, 34.6, -3.15], [1.8, 1.4, 0.3], Paint.solid("#ffffff"))
        m.cube(r, [s * 2.2 - 0.45, 34.8, -3.3], [0.9, 0.9, 0.2], Paint.solid("#151515"))
    m.cube(r, [-2.0, 32.6, -4.75], [4.0, 0.3, 0.2], Paint.solid("#2a5a22"))
    for s in (-1, 1):
        m.cube(r, [s * 3.2 - 0.6, 32.6, -4.7], [1.2, 0.6, 0.15], Paint.solid("#ff8fb0"))
    return m


@model
def h_planet():
    m = hat("planet")
    o = m.bone("orbit", [0, 24, 0])
    p = m.bone("planet", [0, 40, 0], parent="orbit")
    body = Paint.field(lambda u, v: mix("#ffb35a", "#d0662a", 0.5 + 0.5 * np.sin(v * 18 + np.sin(u * 6))), noise=3)
    lathe(m, p, 0, 0, 37.6, [(0.8, 1.6), (0.8, 2.4), (0.8, 2.6), (0.8, 2.4), (0.8, 1.6)], body, sides=3)
    g = m.bone("glow_ring", [0, 40, 0], parent="planet", rotation=(18, 0, 10))
    ring(m, g, 0, 39.6, 0, 4.0, 1.2, 0.2, Paint.field(lambda u, v: rgba(mix("#fff1c8", "#c8a0ff", u), 220), noise=2), n=20)
    m.anim("idle", 8.0, {"orbit": {"rotation": spin(8.0)}, "planet": {"rotation": spin(8.0, turns=-2), "position": bob(8.0, 0.6)}})
    return m


@model
def h_star_crown():
    m = hat("star_crown")
    r = m.bone("circlet", [0, 24, 0])
    gold = Paint.grad("#fff2b0", "#e0b040", edge=0.1, noise=4, shine=0.35)
    ring(m, r, 0, 31.8, 0, 4.7, 0.5, 0.9, gold, n=18)
    g = m.bone("glow_stars", [0, 24, 0])
    for k in range(5):
        a = 2 * math.pi * k / 5
        x, z = 6.0 * math.cos(a), 6.0 * math.sin(a)
        y = 35.0 + 0.8 * math.sin(a * 2)
        for rot in (0, 36):
            for ax in ((0, 0, rot), (0, 90, rot)):
                m.cube(g, [x - 0.6, y - 0.6, z - 0.1], [1.2, 1.2, 0.2], Paint.grad("#fffbe0", "#ffe36b", edge=0.0, noise=6),
                       rotation=ax, pivot=[x, y, z])
    m.cube(m.bones[0], [-0.5, 32.4, -4.95], [1.0, 1.0, 0.3], Paint.solid("#9ad8ff"))
    m.anim("idle", 6.0, {"glow_stars": {"rotation": spin(6.0), "position": bob(6.0, 0.4)}})
    return m


@model
def h_pirate():
    m = hat("pirate")
    r = m.bone("hat", [0, 24, 0])
    black = Paint.grad("#26222a", "#141217", edge=0.15, noise=4)
    lathe(m, r, 0, 0, 31.6, [(1.2, 4.6), (1.0, 4.3), (0.8, 3.6)], black, sides=2)
    for k in range(3):
        a = k * 120 + 90
        rad = math.radians(a)
        cx, cz = 4.2 * math.cos(rad), -4.2 * math.sin(rad)
        m.cube(r, [cx - 4.0, 31.8, cz - 0.4], [8.0, 3.4, 0.8], black, rotation=(-14, a - 90, 0), pivot=[cx, 31.8, cz])
        m.cube(r, [cx - 4.0, 34.9, cz - 0.45], [8.0, 0.35, 0.9], Paint.solid("#d0a03a"), rotation=(-14, a - 90, 0), pivot=[cx, 31.8, cz])
    m.cube(r, [-1.0, 33.0, -5.6], [2.0, 1.8, 0.3], Paint.solid("#f2f0e8"))
    m.cube(r, [-0.6, 33.6, -5.75], [0.4, 0.4, 0.2], Paint.solid("#141217"))
    m.cube(r, [0.2, 33.6, -5.75], [0.4, 0.4, 0.2], Paint.solid("#141217"))
    return m


@model
def h_bow():
    m = hat("bow")
    r = m.bone("bow", [3.5, 31, -1])
    pink = Paint.field(lambda u, v: mix("#ff8fc0", "#e0508f", v * 0.6 + 0.25 * np.abs(u - 0.5)), noise=3)
    m.cube(r, [3.0, 30.0, -2.0], [1.6, 2.0, 2.0], pink)
    for s in (-1, 1):
        m.cube(r, [3.6, 30.2, -1.0 + (0.6 if s > 0 else -4.6)], [1.0, 3.6, 4.0], pink, rotation=(s * 18, 0, 0),
               pivot=[3.9, 31.0, -1.0])
        m.cube(r, [3.8, 27.5, -1.2 + (0.4 if s > 0 else -1.6)], [0.6, 3.0, 1.2], pink, rotation=(s * 12, 0, 0), pivot=[4.1, 30.0, -1.0])
    m.anim("idle", 3.0, {"bow": {"rotation": wave(3, 3.0, axis=0)}})
    return m


@model
def h_headband():
    m = hat("headband")
    r = m.bone("band", [0, 24, 0])
    red = Paint.grad("#e02a2a", "#a51515", edge=0.12, noise=3)
    prism(m, r, 0, 0, 29.2, 1.6, 4.55, red, sides=2, top=False)
    m.cube(r, [-1.6, 29.4, -4.8], [3.2, 1.2, 0.2], Paint.grad("#c8ccd6", "#8a909c", edge=0.2, noise=3, shine=0.3))
    t1 = m.bone("tie_a", [0.6, 30, 4.6], parent="band")
    t2 = m.bone("tie_b", [-0.6, 30, 4.6], parent="band")
    m.cube(t1, [0.2, 28.8, 4.6], [1.2, 1.0, 7.0], red, rotation=(-28, 12, 0), pivot=[0.6, 30, 4.6])
    m.cube(t2, [-1.4, 28.8, 4.6], [1.2, 1.0, 6.0], red, rotation=(-40, -10, 0), pivot=[-0.6, 30, 4.6])
    m.anim("idle", 1.6, {"tie_a": {"rotation": wave(8, 1.6, axis=0)}, "tie_b": {"rotation": wave(10, 1.6, axis=0, phase=1.2)}})
    return m


# ================================================================== pets (built round 0,0,0)

def pet(ident, **kw):
    return Model(ident, origin=(0, 0, 0), tex=kw.pop("tex", 512), density=kw.pop("density", 5))


@model
def pet_wisp():
    m = pet("pet_wisp")
    core = m.bone("glow_core", [0, 0, 0])
    prism(m, core, 0, 0, -1.5, 3.0, 1.5, Paint.grad("#ffffff", "#c8f4ff", edge=0.0, noise=4), sides=3)
    halo = m.bone("glow_halo", [0, 0, 0], parent="glow_core")
    lathe(m, halo, 0, 0, -1.9, [(0.8, 1.6), (2.2, 2.1), (0.8, 1.6)],
          Paint.field(lambda u, v: rgba(mix("#9be8ff", "#5ac8ff", v), 110), noise=2), sides=3)
    s = m.bone("glow_sparks", [0, 0, 0])
    for k in range(4):
        a = 2 * math.pi * k / 4
        m.cube(s, [3.2 * math.cos(a) - 0.3, 0.6 * math.sin(a * 2) - 0.3, 3.2 * math.sin(a) - 0.3], [0.6, 0.6, 0.6],
               Paint.solid("#e8fbff"))
    m.anim("idle", 3.0, {"glow_sparks": {"rotation": spin(3.0)}, "glow_core": {"position": bob(3.0, 0.5)}})
    m.anim("sleep", 3.0, {"glow_sparks": {"rotation": spin(3.0)}})
    return m


@model
def pet_slime():
    m = pet("pet_slime")
    b = m.bone("body", [0, -3, 0])
    m.cube(b, [-2.6, -5.6, -2.6], [5.2, 5.2, 5.2], Paint.field(lambda u, v: rgba(mix("#8af06a", "#4fc23a", v), 255), noise=4))
    m.cube(b, [-1.6, -4.6, -1.6], [3.2, 3.2, 3.2], Paint.grad("#4fb83a", "#3a9a2c", edge=0.0, noise=3))
    for s in (-1, 1):
        m.cube(b, [s * 1.3 - 0.5, -2.4, -2.75], [1.0, 1.2, 0.2], Paint.solid("#1b3a14"))
    m.cube(b, [-0.7, -3.7, -2.75], [1.4, 0.4, 0.2], Paint.solid("#1b3a14"))
    m.anim("idle", 1.0, {"body": {"position": {"0.0": {"post": [0, 0, 0], "lerp_mode": "catmullrom"},
                                               "0.5": {"post": [0, 2.0, 0], "lerp_mode": "catmullrom"},
                                               "1.0": {"post": [0, 0, 0], "lerp_mode": "catmullrom"}}}})
    return m


@model
def pet_ghost():
    m = pet("pet_ghost")
    b = m.bone("body", [0, 0, 0])
    white = Paint.field(lambda u, v: rgba(mix("#ffffff", "#dfe6f2", v), 255), noise=3)
    lathe(m, b, 0, 0, -3.0, [(1.2, 2.6), (1.2, 2.8), (1.2, 2.8), (1.0, 2.5), (0.8, 1.8)], white, sides=2)
    t = m.bone("tails", [0, -3, 0], parent="body")
    for k in range(5):
        a = 2 * math.pi * k / 5
        m.cube(t, [2.0 * math.cos(a) - 0.7, -4.4, 2.0 * math.sin(a) - 0.7], [1.4, 1.5, 1.4], white)
    for s in (-1, 1):
        m.cube(b, [s * 1.45 - 0.45, -0.6, -2.75], [0.9, 1.5, 0.2], Paint.solid("#262636"))
        m.cube(b, [s * 2.6 - (0 if s > 0 else 1.2), -1.0, -0.6], [1.2, 0.9, 1.2], white, rotation=(0, 0, -s * 30),
               pivot=[s * 2.6, -0.6, 0])
    m.anim("idle", 2.0, {"tails": {"rotation": wave(6, 2.0, axis=1)}, "body": {"position": bob(2.0, 0.6)}})
    return m


@model
def pet_bat():
    m = pet("pet_bat")
    b = m.bone("body", [0, 0, 0])
    fur = Paint.grad("#3a3036", "#221c20", edge=0.15, noise=5)
    m.cube(b, [-1.6, -2.2, -1.4], [3.2, 3.6, 2.8], fur)
    m.cube(b, [-1.8, 1.4, -1.6], [3.6, 2.6, 3.0], fur)
    for s in (-1, 1):
        m.cube(b, [s * 1.2 - 0.5, 4.0, -0.6], [1.0, 1.4, 0.8], fur, rotation=(0, 0, -s * 15), pivot=[s * 1.2, 4.0, 0])
    g = m.bone("glow_eyes", [0, 0, 0], parent="body")
    for s in (-1, 1):
        m.cube(g, [s * 0.8 - 0.35, 2.6, -1.75], [0.7, 0.6, 0.2], Paint.solid("#ff4a4a"))
    for side, s in SIDES:
        w = m.bone(f"{side}_wing", [s * 1.4, 1.0, 0], parent="body")

        def skin(u, v):
            top = 0.1 + 0.25 * u
            pts = np.interp(u, [0, 0.33, 0.66, 1.0], [0.75, 0.95, 0.85, 0.3])
            sag = np.abs(np.sin(u * math.pi * 3)) * 0.18
            inside = (v > top) & (v < pts - sag)
            col = mix("#4a3a44", "#2a2028", v)
            col = mix(col, "#1a1418", 0.7 * (np.abs(np.sin(u * math.pi * 3)) < 0.08))
            return rgba(col, alpha(inside))
        plane(m, w, s * 1.4, s * 7.4, -3.5, 2.5, 0.0, Paint.field(skin, noise=3), root_x=s * 1.4)
    m.anim("idle", 0.5, {"right_wing": {"rotation": wave(35, 0.5, axis=1)}, "left_wing": {"rotation": wave(-35, 0.5, axis=1)}})
    m.anim("sleep", 2.0, {"right_wing": {"rotation": [0, -70, 0]}, "left_wing": {"rotation": [0, 70, 0]}})
    return m


@model
def pet_book():
    m = pet("pet_book")
    b = m.bone("book", [0, 0, 0], rotation=(20, 0, 0))
    cover = Paint.grad("#7a2a2a", "#4a1515", edge=0.25, noise=4)
    page = Paint.field(lambda u, v: mix(mix("#f6eed8", "#e0d4b4", u), "#8a7a5a", 0.3 * ((np.sin(v * 40) > 0.7) & (u > 0.15) & (u < 0.85))), noise=2)
    for s in (-1, 1):
        pivot = [0, 0, 0]
        m.cube(b, [0 if s > 0 else -4.2, -0.2, -2.8], [4.2, 0.4, 5.6], cover, rotation=(0, 0, s * 12), pivot=pivot)
        m.cube(b, [0 if s > 0 else -3.9, 0.2, -2.6], [3.9, 0.6, 5.2], page, rotation=(0, 0, s * 12), pivot=pivot)
    m.cube(b, [-0.4, -0.5, -2.8], [0.8, 0.6, 5.6], Paint.solid("#3a1010"))
    r = m.bone("glow_runes", [0, 0, 0])
    for k in range(6):
        a = 2 * math.pi * k / 6
        x, z = 4.0 * math.cos(a), 4.0 * math.sin(a)
        m.cube(r, [x - 0.5, 1.5 + 0.6 * math.sin(a * 3) - 0.5, z - 0.1], [1.0, 1.0, 0.2],
               Paint.field(lambda u, v: rgba(mix("#b88cff", "#7a4dff", v), alpha((np.abs(u - 0.5) < 0.12) | (np.abs(v - 0.3) < 0.1) | (np.abs(u - v) < 0.1))), noise=0),
               rotation=(0, -math.degrees(a) + 90, 0), pivot=[x, 1.5, z])
    m.anim("idle", 4.0, {"glow_runes": {"rotation": spin(4.0)}, "book": {"position": bob(4.0, 0.4)}})
    return m


@model
def pet_crystal():
    m = pet("pet_crystal")
    c = m.bone("glow_crystal", [0, 0, 0])
    gem = Paint.field(lambda u, v: rgba(mix("#e6c8ff", "#9a5cff", v * 0.8 + 0.2 * np.abs(u - 0.5)), 230), noise=3)
    lathe(m, c, 0, 0, -3.5, [(0.9, 0.5), (0.9, 1.2), (1.0, 1.8), (1.1, 2.1), (1.0, 1.8), (0.9, 1.2), (0.8, 0.6), (0.6, 0.2)], gem, sides=2)
    o = m.bone("glow_shards", [0, 0, 0])
    for k in range(3):
        a = 2 * math.pi * k / 3
        x, z = 4.0 * math.cos(a), 4.0 * math.sin(a)
        for rot in (0, 45):
            m.cube(o, [x - 0.4, -0.9, z - 0.4], [0.8, 1.8, 0.8], gem, rotation=(0, rot, 0), pivot=[x, 0, z])
    m.anim("idle", 4.0, {"glow_crystal": {"rotation": spin(4.0)}, "glow_shards": {"rotation": spin(4.0, turns=-1), "position": bob(4.0, 0.5)}})
    return m


@model
def pet_dragon():
    m = pet("pet_dragon", tex=1024)
    b = m.bone("body", [0, 0, 0])
    scale = Paint.field(lambda u, v: mix("#a04ad8", "#6a2aa0", v * 0.6 + 0.2 * ((np.sin(u * 30) * np.sin(v * 30)) > 0.3)), noise=4)
    belly = Paint.grad("#ffd88a", "#e8b050", edge=0.1, noise=3)
    m.cube(b, [-1.6, -1.6, -2.0], [3.2, 3.2, 4.4], scale)
    m.cube(b, [-1.2, -1.75, -1.6], [2.4, 0.2, 3.6], belly)
    h = m.bone("head", [0, 1.2, -2.0], parent="body")
    m.cube(h, [-1.5, 0.6, -4.8], [3.0, 2.6, 3.0], scale)
    m.cube(h, [-1.0, 0.6, -6.4], [2.0, 1.6, 1.8], scale)
    for s in (-1, 1):
        m.cube(h, [s * 0.75 - 0.45, 2.2, -4.95], [0.9, 0.7, 0.2], Paint.solid("#ffe14a"))
        seg(m, h, [s * 0.9, 3.0, -3.0], [s * 1.3, 4.6, -2.0], 0.5, Paint.grad("#f2e6c0", "#c8b88a", edge=0.1, noise=2))
    t = m.bone("tail", [0, -0.6, 2.4], parent="body")
    seg(m, t, [0, -0.6, 2.4], [0, -0.2, 4.6], 1.6, scale)
    seg(m, t, [0, -0.2, 4.6], [0, 0.8, 6.4], 1.1, scale)
    seg(m, t, [0, 0.8, 6.4], [0, 1.8, 7.6], 0.7, scale)
    for side, s in SIDES:
        w = m.bone(f"{side}_wing", [s * 1.4, 1.4, -0.4], parent="body")

        def skin(u, v):
            inside = (v > 0.05 + 0.2 * u) & (v < np.interp(u, [0, 0.5, 1], [0.9, 1.0, 0.25]) - np.abs(np.sin(u * math.pi * 2)) * 0.15)
            return rgba(mix("#c88aff", "#7a3ac0", v), alpha(inside))
        plane(m, w, s * 1.4, s * 7.0, -2.0, 3.6, -0.4, Paint.field(skin, noise=3), root_x=s * 1.4, rotation=(0, 0, -s * 20),
              pivot=[s * 1.4, 1.4, -0.4])
    m.anim("idle", 0.9, {"right_wing": {"rotation": wave(30, 0.9, axis=1)}, "left_wing": {"rotation": wave(-30, 0.9, axis=1)},
                         "tail": {"rotation": wave(10, 0.9, axis=1)}, "head": {"rotation": wave(4, 0.9, axis=0)}})
    m.anim("sleep", 3.0, {"right_wing": {"rotation": [0, -60, 0]}, "left_wing": {"rotation": [0, 60, 0]},
                          "head": {"rotation": [20, 0, 0]}, "tail": {"rotation": wave(4, 3.0, axis=1)}})
    return m


@model
def w_mech():
    """Mecha wings: an armoured thruster pack and jointed hydraulic arm carrying angular armour blades with glowing
    icy edges that fan open in flight."""
    m = Model("mech", tex=1024, density=4)
    names = []
    armour = Paint.field(lambda u, v: rgba(mix(mix("#565c66", "#2a2d33", v), "#14161a",
                                               0.8 * ((np.abs(u - 0.5) > 0.44) | (np.abs(v - 0.5) > 0.44))), 255), noise=2)
    frame = Paint.grad("#3a3e45", "#1c1e22", edge=0.35, noise=2, shine=0.12)
    rod = Paint.grad("#d6dbe2", "#8e96a2", edge=0.1, noise=2, shine=0.35)
    glow = Paint.field(lambda u, v: rgba(mix("#d8fbff", "#33d6ff", v), 255), noise=3)

    def blade(u, v):
        x = np.abs(u - 0.5) * 2
        col = mix("#3a3f47", "#5c636e", smooth(v, 0.0, 0.5))
        col = mix(col, "#b7c6d6", smooth(v, 0.55, 0.85))
        col = mix(col, "#14161a", 0.85 * (np.abs(v - 0.3) < 0.01))                     # panel lines
        col = mix(col, "#14161a", 0.85 * (np.abs(v - 0.55) < 0.01))
        col = mix(col, "#14161a", 0.85 * ((np.abs(u - 0.5) < 0.02) & (v > 0.3) & (v < 0.55)))
        col = mix(col, "#e6c34a", 0.9 * ((v > 0.08) & (v < 0.14) & (np.sin(u * 30 + v * 60) > 0)))  # hazard band
        col = mix(col, "#14161a", 0.7 * (x > 0.88))                                     # hard edge
        point = v < 1.0 - 0.25 * x                                                      # chiselled point
        return rgba(col, alpha(point))
    blade_p = Paint.field(blade, noise=2)
    idle_extra, fly_extra = {}, {}
    for side, s in SIDES:
        bone = f"{side}_wing"
        m.bone(bone, [s * 2, 22.5, 2.6])
        names.append((bone, s, 0.0))
        w = m.bones[-1]
        g = m.bone(f"glow_{side}_lights", [s * 2, 22.5, 2.6], parent=bone)
        # thruster pack on the back with two nozzles pointing down
        m.cube(w, [s * 2 - (3.2 if s < 0 else 0), 19.5, 2.2], [3.2, 5.0, 2.6], armour)
        for nz in (0.8, 2.4):
            nx = s * (2 + nz)
            prism(m, w, nx, 3.5, 18.2, 1.4, 0.75, rod, sides=2, top=False)
            m.cube(g, [nx - 0.45, 18.15, 3.05], [0.9, 0.1, 0.9], glow)
        m.cube(g, [s * 3.6 - 0.9, 23.2, 4.81], [1.8, 0.35, 0.1], glow)                 # status light
        # jointed arm: shoulder, elbow, wrist, with hydraulic rods alongside
        sh, el, wr = [s * 4.0, 24.0, 3.4], [s * 7.5, 28.5, 3.4], [s * 12.0, 31.5, 3.4]
        seg(m, w, sh, el, 2.0, frame, depth=1.6)
        seg(m, w, el, wr, 1.7, frame, depth=1.4)
        seg(m, w, [s * 4.2, 22.8, 2.4], [s * 7.8, 27.2, 2.4], 0.5, rod)
        seg(m, w, [s * 7.8, 27.2, 2.4], [s * 11.5, 30.2, 2.4], 0.45, rod)
        for j, r in ((sh, 1.4), (el, 1.3), (wr, 1.1)):
            m.cube(w, [j[0] - r, j[1] - r, j[2] - r], [2 * r, 2 * r, 2 * r], armour)
            m.cube(g, [j[0] - 0.4, j[1] - 0.4, j[2] + r], [0.8, 0.8, 0.1], glow)
        # armour plates over the arm
        for i in range(4):
            t = i / 3
            px, py = s * (4.5 + t * 7.0), 25.5 + t * 5.5
            m.cube(w, [px - 1.3, py - 2.6, 4.3], [2.6, 3.4, 0.6], armour, rotation=(0, 0, -s * (36 - i * 4)),
                   pivot=[px, py, 4.6])
        # seven angular blades, each hinged on its own bone so they fan open in flight
        for i in range(7):
            t = i / 6
            hx, hy = s * (4.2 + t * 7.6), 24.5 + t * 6.8
            length = 10.0 + t * 7.0
            b = m.bone(f"{side}_blade{i}", [hx, hy, 3.6], parent=bone)
            gb = m.bone(f"glow_{side}_edge{i}", [hx, hy, 3.6], parent=f"{side}_blade{i}")
            rot = (0, 0, -s * (4 + i * 7))
            m.cube(b, [hx - 1.25, hy - length, 3.3 + 0.1 * i], [2.5, length, 0.6], blade_p, rotation=rot,
                   pivot=[hx, hy, 3.6], faces=("north", "south", "east", "west", "down"))
            m.cube(gb, [hx - (1.35 if s > 0 else -1.05), hy - length + 1.0, 3.25 + 0.1 * i], [0.3, length * 0.45, 0.7],
                   glow, rotation=rot, pivot=[hx, hy, 3.6])                                 # glowing outer edge
            m.cube(b, [hx - 0.8, hy - 0.8, 3.0 + 0.1 * i], [1.6, 1.6, 1.2], rod)            # hinge
            idle_extra[f"{side}_blade{i}"] = {"rotation": wave(-s * 1.2, 3.0, phase=i * 0.4, axis=2)}
            fly_extra[f"{side}_blade{i}"] = {"rotation": wave(-s * 5, 0.9, axis=2, offset=s * i * 3.0)}
    wing_anims(m, names, idle=(3, 3.0, 18), fly=(20, 0.9, 6))
    m.anims["animation.mech.idle"]["bones"].update(idle_extra)
    m.anims["animation.mech.fly"]["bones"].update(fly_extra)
    return m
