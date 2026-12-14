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


def wing_wave(s, amp, period, phase=0.0, offset=0.0, lift=0.0, snap=0.0, steps=None):
    """Keys for one wing: a fold sine on y with a quicker downstroke (snap), a lagging lift on z and a little twist
    on x, so the wing rolls through the flap instead of swinging like a door."""
    # keys at least ~0.1 s apart: Blockbench snaps keyframes to its frame grid and would merge closer ones
    steps = steps or max(8, min(16, int(period / 0.1) // 2 * 2))
    keys = {}
    for i in range(steps + 1):
        th = 2 * math.pi * i / steps + phase
        w = th + snap * math.sin(th)
        v = [round(0.25 * lift * math.sin(2 * w), 3),
             round(s * amp * math.sin(w) - s * offset, 3),  # -s * angle sweeps the tip backwards, away from the body
             round(s * lift * math.sin(w - 0.9), 3)]
        keys[f"{period * i / steps:.4f}".rstrip("0").rstrip(".") if i else "0.0"] = {"post": v, "lerp_mode": "catmullrom"}
    return keys


def wing_anims(m, names, idle=(4, 3.0, 18), fly=(26, 0.9, 4), phase=0.0):
    """A breathing idle flutter and a strong rolling flap for each (bone, side) pair. idle/fly: (amplitude, period,
    rest angle)."""
    idle_b, fly_b = {}, {}
    for bone, s, ph in names:
        a, p, o = idle
        idle_b[bone] = {"rotation": wing_wave(s, a * 1.7, p, phase=ph, offset=o, lift=a * 0.9, snap=0.15)}
        a, p, o = fly
        o = max(o, a + 2)  # the flap opens to spread wide but never swings forward past the shoulders
        fly_b[bone] = {"rotation": wing_wave(s, a, p, phase=ph, offset=o, lift=a * 0.3, snap=0.4)}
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


def icicle_paint(base, tip, seed=0, **_):
    """A long jagged shard of ice: pointed tip, frosted edges, a bright core."""
    def fn(u, v):
        x = np.abs(u - 0.5) * 2
        width = 1.0 - smooth(v, 0.45, 1.0) * 0.95
        jag = 0.08 * (np.sin(v * 37 + seed) > 0.3)
        col = mix(base, tip, v)
        col = mix(col, "#ffffff", 0.6 * np.exp(-x ** 2 / 0.05))
        col = mix(col, "#ffffff", 0.5 * (x > width - 0.18))
        return rgba(col, alpha(x < width - jag))
    return Paint.field(fn, seed=seed)


def flame_paint(base, tip, seed=0, **_):
    """A tongue of flame: wavy edges narrowing to a flickering point."""
    def fn(u, v):
        x = (u - 0.5) * 2 + 0.18 * np.sin(v * 9 + seed) * v
        width = (1.0 - v ** 1.6) * (0.9 + 0.1 * np.sin(v * 23 + seed * 2))
        col = mix(base, tip, smooth(v, 0.2, 0.95))
        col = mix(col, "#fff3a0", 0.7 * np.exp(-x ** 2 / 0.04) * (1 - v))
        return rgba(col, alpha(np.abs(x) < width))
    return Paint.field(fn, seed=seed)


def torn_paint(base, tip, tipcol=None, seed=0, **_):
    """A ragged, battle-worn feather with bites taken out of its edges."""
    inner = feather_paint(base, tip, tipcol=tipcol, seed=seed)

    def fn(w, h, face):
        img = inner(w, h, face)
        rng = np.random.default_rng(seed * 7 + w + h)
        for _ in range(3):
            cx, cy, r = rng.choice([0, w - 1]), rng.uniform(0.2, 0.9) * h, rng.uniform(0.15, 0.35) * w
            yy, xx = np.mgrid[0:h, 0:w]
            img[((xx - cx) ** 2 + (yy - cy) ** 2) < r * r, 3] = 0
        return img
    return fn


def feathered(ident, base, tip, cover, arm, *, edge=None, glow_tips=None, specks=None, pairs=1, sheen=None,
              tipcol=None, bars=None, painter=None, cover_painter=None, arm_edge=None, n=7, span=11.0,
              lengths=(8.5, 15.7), width=2.3, fan=(4, 34), cup=0.25, layers=2, skip=(), jitter=0.0, slope=14,
              lower_fan=None, extra=None, idle=(4, 3.0, 18), fly=(26, 0.9, 4)):
    """A layered bird-style wing. Rows of feathers sit at different depths and the wing curls backwards towards the
    tip (cup), so it reads as a 3D wing from every side. extra(m, wing, glow, s, k, f) adds per-wing ornaments."""
    m = Model(ident, tex=1024, density=4)
    names = []
    rng = np.random.default_rng(len(ident) * 31)
    lerp = lambda ab, t: ab[0] + (ab[1] - ab[0]) * t
    for k in range(pairs):
        f = 1.0 - 0.3 * k
        dy = -6.5 * k
        zk = 0.9 * k
        kfan = lower_fan if (k and lower_fan) else fan
        for side, s in SIDES:
            bone = f"{side}_wing{k if k else ''}"
            root = [s * 2, 22.5 + dy, 2.4 + zk]
            wing = m.bone(bone, root)
            names.append((bone, s, 0.5 * k))
            glow = m.bone(f"glow_{bone}", root, parent=bone)
            sp = span * f
            armp = Paint.grad(arm, cover, edge=0.12, noise=3)
            m.cube(wing, [min(s * 2, s * (2 + sp)), 22 + dy, 2.4 + zk], [sp, 2.2 * f, 1.4], armp,
                   rotation=(0, 0, -s * slope), pivot=[s * 2, 23 + dy, 3])
            if arm_edge:
                m.cube(wing, [min(s * 2, s * (2 + sp)), 23.9 * 1 + dy, 2.3 + zk], [sp, 0.5, 1.6],
                       Paint.grad(arm_edge, arm_edge, edge=0.1, noise=4, shine=0.3), rotation=(0, 0, -s * slope),
                       pivot=[s * 2, 23 + dy, 3])
            rise = math.tan(math.radians(slope))
            for layer in range(layers):
                cnt = max(3, n - layer)
                for i in range(cnt):
                    if layer == 0 and i in skip:
                        continue
                    t = i / (cnt - 1)
                    x = s * (3.0 + t * (sp - 2.0))
                    top = 23.4 + abs(x - s * 2) * rise + dy + layer * 0.3
                    length = lerp(lengths, t) * f * (0.6 ** layer) * (1 + jitter * rng.uniform(-1, 1))
                    ang = lerp(kfan, t) * (0.85 ** layer) + 2 * layer
                    z = 3.0 + zk + (i % 2) * 0.12 + 0.48 * layer + cup * 4 * t ** 1.5
                    rot = (0, s * cup * 50 * t, -s * ang)
                    piv = [x, top, z + 0.2]
                    wd = width * f * (1.05 ** layer)
                    seed = i + 10 * k + 40 * layer
                    if layer == 0:
                        paint = painter(base, tip, seed=seed, edge=edge, sheen=sheen, tipcol=tipcol, bars=bars) \
                            if painter else feather_paint(base, tip, edge=edge, seed=seed, sheen=sheen, tipcol=tipcol, bars=bars)
                    else:
                        paint = cover_painter(cover, base, seed=seed) if cover_painter else \
                            feather_paint(cover, mix(cover, base, 0.5), edge=edge, seed=seed, sheen=sheen,
                                          bars=bars if layer == 1 else None)
                    m.cube(wing, [x - wd / 2, top - length, z], [wd, length, 0.4], paint, rotation=rot, pivot=piv)
                    if layer == 0 and glow_tips:
                        m.cube(glow, [x - wd * 0.35, top - length + 0.3, z - 0.05], [wd * 0.7, 1.8, 0.5],
                               Paint.grad(glow_tips, glow_tips, edge=0.0, noise=8, shine=0.4), rotation=rot, pivot=piv)
                    if layer == 0 and specks:
                        for _ in range(2):
                            yy = top - length * rng.uniform(0.25, 0.85)
                            m.cube(glow, [x - 0.3 + rng.uniform(-0.5, 0.5), yy, z + 0.42], [0.5, 0.5, 0.1],
                                   Paint.solid(specks), rotation=rot, pivot=piv)
            if extra:
                extra(m, wing, glow, s, k, f)
    wing_anims(m, names, idle=idle, fly=fly)
    return m


def star4(m, bone, c, size, paint):
    """A four-pointed star made of two thin crossed diamonds."""
    x, y, z = c
    for rz in (45, 0):
        sc = size if rz == 45 else size * 0.55
        m.cube(bone, [x - sc / 2, y - sc / 2, z - 0.1], [sc, sc, 0.2], paint, rotation=(0, 0, rz), pivot=[x, y, z])


def wrist(s, k=0, f=1.0, span=11.0, slope=14):
    """Where the arm of a feathered wing ends."""
    sp = span * f
    return [s * (2 + sp), 23 + sp * math.tan(math.radians(slope)) - 6.5 * k, 3.1 + 0.9 * k]


@model
def w_moonlit():
    def extra(m, wing, glow, s, k, f):
        wx, wy, wz = wrist(s, span=12)
        moon = Paint.grad("#fbf4ff", "#d9c6ff", edge=0.0, noise=4)
        for j in range(7):                                   # a crescent moon riding on the wrist
            a = math.radians(-60 + j * 20)
            m.cube(glow, [wx + 1.6 * math.cos(a) - 0.4, wy + 2.4 + 1.6 * math.sin(a) - 0.4, wz - 0.3],
                   [0.8, 0.8, 0.6], moon)
    return feathered("moonlit", "#b79cff", "#5a3ccc", "#d9cbff", "#efe8ff", specks="#f5e6ff", n=8, span=12,
                     lengths=(6.5, 15), fan=(0, 46), cup=0.3, layers=2, extra=extra)


@model
def w_frost():
    def extra(m, wing, glow, s, k, f):
        ice = Paint.field(lambda u, v: rgba(mix("#ffffff", "#a8e4ff", v), 190), noise=3)
        for j, (t, h) in enumerate(((0.15, 2.2), (0.4, 3.2), (0.65, 2.6), (0.9, 3.8))):
            x = s * (2.5 + t * 9.0)
            y = 23.6 + abs(x - s * 2) * math.tan(math.radians(14))
            seg(m, glow, [x, y, 3.0], [x + s * 0.5, y + h, 3.0 + 0.2 * j], 0.7, ice, depth=0.7)
    return feathered("frost", "#d6f3ff", "#6fb8ee", "#e8f8ff", "#ffffff", painter=icicle_paint,
                     cover_painter=lambda c, b, seed: icicle_paint("#ffffff", "#bfe6ff", seed=seed),
                     n=8, lengths=(9, 15), width=2.0, fan=(6, 30), cup=0.2, layers=2, extra=extra)


@model
def w_raven():
    return feathered("raven", "#2a2d3a", "#0d0f15", "#333747", "#3b4052", sheen="#4a7dff", n=6, span=12,
                     lengths=(10, 18.5), width=2.0, fan=(2, 42), cup=0.4, layers=2, idle=(4, 3.0, 22))


@model
def w_dusk():
    return feathered("dusk", "#8e5bd6", "#ff9a4a", "#b38ae6", "#d7c0f5", n=9, span=11.5, lengths=(10, 13),
                     width=2.4, fan=(4, 44), cup=0.25, layers=3)


@model
def w_owl():
    return feathered("owl", "#9a6a3e", "#6b4425", "#b98a5c", "#d8b48a", tipcol="#f3e3c4", bars="#4a2e17", n=8,
                     span=9.5, lengths=(7.5, 10.5), width=2.6, fan=(6, 40), cup=0.4, layers=4)


@model
def w_angel():
    return feathered("angel", "#ffffff", "#dfe7fb", "#ffffff", "#ffffff", edge="#ffd970", arm_edge="#f2c24f", n=9,
                     span=13, lengths=(9, 18), width=2.3, fan=(0, 40), cup=0.3, layers=3, slope=18)


@model
def w_phoenix():
    def extra(m, wing, glow, s, k, f):
        flame = flame_paint("#ff7a1a", "#ffe066", seed=3)
        for j, (x, ln, ang) in enumerate(((2.6, 19, 6), (3.4, 22, 12), (4.2, 17, 18))):   # trailing streamers
            m.cube(wing, [s * x - 0.9, 22.5 - ln, 2.6 + 0.15 * j], [1.8, ln, 0.3], flame,
                   rotation=(0, 0, -s * ang), pivot=[s * x, 22.5, 2.7])
        wx, wy, wz = wrist(s, span=11.5)
        for j in range(4):                                    # flame crest on the wrist
            seg(m, glow, [wx - s * j * 0.8, wy, wz], [wx - s * j * 0.6 + s * 0.6, wy + 2.5 - j * 0.4, wz], 0.6,
                Paint.grad("#fff6a0", "#ff8a1a", edge=0.0, noise=6))
    return feathered("phoenix", "#ff3d1f", "#ffb02e", "#ff6a2a", "#ffd36b", painter=flame_paint,
                     cover_painter=lambda c, b, seed: flame_paint("#ff5a1a", "#ff9a2a", seed=seed), n=8, span=11.5,
                     lengths=(10, 17), width=2.4, fan=(0, 36), cup=0.25, layers=2, extra=extra)


@model
def w_fallen():
    def extra(m, wing, glow, s, k, f):
        loose = m.bone(f"{'right' if s < 0 else 'left'}_loose", [s * 9, 14, 4])
        for j, (x, y, r) in enumerate(((7, 14, 30), (11, 11, -20))):            # feathers drifting down
            m.cube(loose, [s * x - 0.8, y, 4 + j], [1.6, 5, 0.3], torn_paint("#1d1a22", "#0d0b10", tipcol="#c0102a",
                   seed=90 + j), rotation=(20, 0, s * r), pivot=[s * x, y + 2.5, 4 + j])
    m = feathered("fallen", "#1d1a22", "#0d0b10", "#2a2530", "#36303e", tipcol="#c0102a", painter=torn_paint,
                  n=8, lengths=(9, 16), jitter=0.22, skip=(3, 6), fan=(10, 38), cup=0.15, layers=2, slope=6,
                  idle=(3, 3.6, 10), extra=extra)
    for side in ("right", "left"):
        m.anims["animation.fallen.idle"]["bones"][f"{side}_loose"] = {"position": bob(3.6, 1.2),
                                                                      "rotation": wave(8, 3.6, axis=2)}
    return m


@model
def w_seraph():
    def extra(m, wing, glow, s, k, f):
        if k == 0:
            star4(m, glow, [w + 0 for w in wrist(s, span=13, slope=20)][:2] + [3.0], 1.6, Paint.solid("#fff3b0"))
    return feathered("seraph", "#ffffff", "#e7ecfa", "#ffffff", "#ffffff", edge="#ffd86b", glow_tips="#ffe9a0",
                     pairs=2, arm_edge="#f2c24f", n=8, span=13, lengths=(9, 16), fan=(0, 34), lower_fan=(14, 44),
                     cup=0.3, layers=3, slope=20, extra=extra)


@model
def w_starlight():
    def extra(m, wing, glow, s, k, f):
        wx, wy, wz = wrist(s, k, f)
        star4(m, glow, [wx, wy + 0.5, wz - 0.4], 2.2 * f, Paint.grad("#fffbe0", "#ffe36b", edge=0.0, noise=6))
    return feathered("starlight", "#1f2a63", "#0b1033", "#2c3a80", "#3a4aa0", specks="#fff6c0", pairs=2,
                     tipcol="#6b4fd0", n=8, lengths=(8, 15), fan=(2, 38), lower_fan=(24, 60), cup=0.3, layers=2,
                     extra=extra)


def branch(m, bone, s, pts, thick, paint):
    for a, b in zip(pts, pts[1:]):
        seg(m, bone, a, b, thick, paint)
        thick *= 0.85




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
    def film(u, v, seed):
        # iridescent film: pink at the root, violet across the middle, cyan at the edge, with dark veins and sparkles
        r = np.sqrt((u - 0.1) ** 2 + (v - 0.5) ** 2)
        col = mix("#ff9ae6", "#a58bff", smooth(r, 0.1, 0.55))
        col = mix(col, "#7fe8ff", smooth(r, 0.5, 0.85))
        col = mix(col, "#ffffff", 0.25 * (np.sin(u * 14 + v * 9) * 0.5 + 0.5))
        col = mix(col, "#5b3a9e", 0.7 * veins(u, v, 4, 0.025))
        rng = np.random.default_rng(seed)
        col = mix(col, "#ffffff", rng.random(u.shape) > 0.988)
        return col

    def fore(u, v):
        inside = lobe(u, v, 0.55, 0.55, 0.47, 0.42)
        rim = ~lobe(u, v, 0.55, 0.55, 0.43, 0.37)
        col = mix(film(u, v, 3), "#fff4d6", 0.85 * rim)
        return rgba(col, np.where(inside, np.where(rim, 255, 175), 0))

    def hind(u, v):
        inside = lobe(u, v, 0.45, 0.4, 0.42, 0.36, tail=(0.8, 0.98, 0.12))
        rim = ~lobe(u, v, 0.45, 0.4, 0.38, 0.31)
        col = mix(film(u, v, 4), "#fff4d6", 0.85 * rim)
        return rgba(col, np.where(inside, np.where(rim, 255, 175), 0))
    return insect("fairy", fore, hind, glow=True, fore=(12, 13), hind=(10, 10), fly=(30, 0.5, 8))


def butterfly(ident, base, dark, spots=None, tails=False, glow=False, galaxy=False, extra=None, shape=(0.48, 0.45)):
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
            col = mix(col, dark, 0.9 * veins(u, v if fore else 1 - v, 5, 0.05))   # at least a pixel wide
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
    return insect(ident, fore, hind, glow=glow, hind=(10, 12) if tails else (10, 9), extra=extra)


@model
def w_monarch():
    return butterfly("monarch", "#ff8a1c", "#1a1410", spots="#ffffff")


@model
def w_morpho():
    def extra(m, b, s):                                  # an iridescent sheen layered over the blue
        g = m.bone(f"glow_{'right' if s < 0 else 'left'}_sheen", [s * 1.5, 21, 2.6],
                   parent=f"{'right' if s < 0 else 'left'}_wing")
        sheen = Paint.field(lambda u, v: rgba(mix("#bff6ff", "#7a5cff", u), alpha(lobe(u, v, 0.5, 0.55, 0.36, 0.3)) * 0.35),
                            noise=0)
        plane(m, g, s * 1.5, s * 14.5, 21, 32, 2.85, sheen, root_x=s * 1.5, rotation=(0, -s * 12, -s * 12),
              pivot=[s * 1.5, 21.5, 3.0], thick=0.05)
    return butterfly("morpho", "#2fa6ff", "#0b1e4a", extra=extra)


@model
def w_luna():
    def extra(m, b, s):                                  # long curling 3D tails
        tail = Paint.grad("#d6f7c8", "#8fd08a", edge=0.1, noise=3)
        pts = [[s * 6.5, 14.5, 3.5], [s * 7.4, 11.5, 3.9], [s * 7.6, 8.5, 4.5], [s * 7.0, 6.2, 5.2], [s * 6.2, 5.2, 5.6]]
        for i, (p0, p1) in enumerate(zip(pts, pts[1:])):
            seg(m, b, p0, p1, 1.2 - 0.2 * i, tail, depth=0.25)
    return butterfly("luna", "#bff2b0", "#6aa86a", tails=True, extra=extra)


@model
def w_nebula():
    def extra(m, b, s):                                  # little stars drifting around the wings
        rng = np.random.default_rng(5 if s > 0 else 6)
        for _ in range(6):
            x, y = s * rng.uniform(4, 14), rng.uniform(14, 32)
            star4(m, b, [x, y, rng.uniform(4.0, 6.0)], rng.uniform(0.6, 1.1), Paint.solid("#fff6ff"))
    m = butterfly("nebula", "#3b1f8a", "#120a2e", glow=True, galaxy=True, extra=extra)
    return m


# ---------------------------------------------------------------- membrane wings

def membrane(ident, skin_top, skin_bottom, bone_col, edge_glow=None, spikes=False, veins_col=None, cloud=False,
             crackle=None, tex=512, holes=False, scales=False, arm=1.1, pts_drop=0.0, extra=None):
    m = Model(ident, tex=tex, density=4)
    names = []
    for side, s in SIDES:
        bone = f"{side}_wing"
        m.bone(bone, [s * 2, 22.5, 2.6])
        names.append((bone, s, 0.0))
        b = m.bones[-1]
        tipx = 15.0
        # finger tips along the bottom edge (distance out from the root, height)
        pts = [(0.0, 21.0), (4.0, 15.0 - pts_drop), (8.5, 12.5 - pts_drop), (12.5, 15.5 - pts_drop), (tipx, 29.0)]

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
            if scales:
                col = mix(col, "#000000", 0.25 * ((np.sin(x * 3.1 + np.floor(y * 1.6) * 1.6) > 0.6) & (y > bottom + 2)))
            if holes:
                rng = np.random.default_rng(3)
                for hx, hy, hr in rng.uniform([3, 14, 0.5], [14, 24, 1.1], (6, 3)):
                    inside = inside & (((x - hx) ** 2 + (y - hy) ** 2) > hr * hr)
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
        seg(m, b, [s * 2, 22.8, 3.2], elbow, arm, bonep, depth=arm * 1.1)
        seg(m, b, elbow, tip, arm * 0.8, bonep, depth=arm * 0.9)
        m.cube(b, [elbow[0] - arm * 0.7, elbow[1] - arm * 0.7, elbow[2] - arm * 0.7], [arm * 1.4] * 3, bonep)
        for fx, fy in pts[1:4]:
            seg(m, b, [s * 13.5, 28.2, 3.3], [s * (2 + fx), fy, 3.25], 0.5, bonep)
        if spikes:
            for px, py in ((s * 7.5, 26.6), (s * 11, 28.0), (s * (2 + tipx), 29.6)):
                seg(m, b, [px, py, 3.3], [px + s * 0.6, py + 2.0, 3.3], 0.6, Paint.grad("#e8e0c8", "#b8ab88", edge=0.1, noise=3))
    wing_anims(m, names, idle=(5, 3.2, 20), fly=(30, 1.0, 6))
    if extra:
        idle_b = m.anims[f"animation.{ident}.idle"]["bones"]
        for side, s in SIDES:
            idle_b.update(extra(m, m.bones[[x["name"] for x in m.bones].index(f"{side}_wing")], s, side))
    return m


@model
def w_void():
    def extra(m, b, s, side):                            # shards of nothing orbiting under the wing
        g = m.bone(f"glow_{side}_shards", [s * 9, 16, 4.5], parent=f"{side}_wing")
        for j in range(4):
            a = 2 * math.pi * j / 4
            x, y = s * 9 + 3.2 * math.cos(a), 16 + 1.6 * math.sin(a)
            m.cube(g, [x - 0.4, y - 0.8, 4.3], [0.8, 1.6, 0.8], Paint.grad("#e2b8ff", "#8a3cff", edge=0.0, noise=6),
                   rotation=(0, 45, 20 * j), pivot=[x, y, 4.7])
        return {f"glow_{side}_shards": {"rotation": spin(4.0, axis=2, turns=-s)}}
    return membrane("void", "#2a1745", "#120a20", "#3a2a55", edge_glow="#b45cff", holes=True, extra=extra)


@model
def w_dragon():
    def extra(m, b, s, side):                            # thumb claw and a spined ridge along the arm
        horn = Paint.grad("#efe6cc", "#a89a74", edge=0.1, noise=3)
        seg(m, b, [s * 15.2, 29.0, 3.3], [s * 16.6, 31.4, 3.0], 0.9, horn)
        seg(m, b, [s * 16.6, 31.4, 3.0], [s * 16.2, 32.8, 2.6], 0.5, horn)
        for t in (0.15, 0.35, 0.55):
            x = s * (2 + t * 13)
            y = 23 + t * 6.5
            seg(m, b, [x, y + 0.4, 3.3], [x - s * 0.4, y + 1.8, 3.2], 0.55, horn)
        return {}
    return membrane("dragon", "#3f8a5a", "#1f4a33", "#5a6e4a", spikes=True, veins_col="#2d6b42", arm=1.6,
                    scales=True, extra=extra)


@model
def w_demon():
    def extra(m, b, s, side):                            # hooked claws on every finger and a horn at the wrist
        claw = Paint.grad("#2a0a0e", "#0e0306", edge=0.1, noise=3, shine=0.2)
        for fx, fy in ((4.0, 13.5), (8.5, 10.5), (12.5, 13.5)):
            x, y = s * (2 + fx), fy
            seg(m, b, [x, y + 0.6, 3.25], [x + s * 0.3, y - 1.4, 3.25], 0.5, claw)
            seg(m, b, [x + s * 0.3, y - 1.4, 3.25], [x - s * 0.5, y - 2.2, 3.25], 0.35, claw)
        seg(m, b, [s * 16.4, 29.4, 3.3], [s * 17.6, 32.2, 3.3], 0.8, claw)
        return {}
    return membrane("demon", "#a3121f", "#4a0610", "#3a0a0e", edge_glow="#ff7a1a", pts_drop=2.0, extra=extra)


@model
def w_storm():
    def extra(m, b, s, side):                            # puffy thunderclouds on top, lightning hanging below
        cloud = Paint.grad("#cfd6e2", "#8a96a8", edge=0.1, noise=4)
        for j, (t, r) in enumerate(((0.1, 1.6), (0.3, 2.1), (0.5, 1.8), (0.7, 2.3), (0.92, 1.7))):
            x = s * (2 + t * 14)
            y = 24.5 + t * 6.0
            m.cube(b, [x - r, y - r * 0.7, 3.4 - r * 0.5], [2 * r, 1.4 * r, r], cloud)
        g = m.bone(f"glow_{side}_bolts", [s * 8, 14, 3.4], parent=f"{side}_wing")
        bolt = Paint.solid("#fff6a0")
        for x0, ln in ((6.0, 4), (10.5, 5), (14.5, 3.5)):
            p = [s * (2 + x0), 15.0 if x0 != 10.5 else 12.8, 3.2]
            for j in range(3):
                q = [p[0] + s * (0.8 if j % 2 == 0 else -0.8), p[1] - ln / 3, 3.2]
                seg(m, g, p, q, 0.35, bolt)
                p = q
        return {}
    return membrane("storm", "#5a6a82", "#2c3648", "#47546a", cloud=True, crackle="#fff27a", extra=extra)


# ---------------------------------------------------------------- other wings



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
    m.ground = 5.6  # walks on the ground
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
    """Mecha wings: a dark armoured hub with two white eye lights on the upper back and, on each side, a short jointed
    arm carrying seven long flat blades that fan out like fingers, banded from charcoal at the root through steel blue
    to white tips cut on a slant."""
    m = Model("mech", tex=1024, density=4)
    names = []
    hub_p = Paint.field(lambda u, v: rgba(mix(mix("#4a4c52", "#2a2b30", smooth(v, 0.1, 0.9)), "#17181b",
                                              0.85 * ((u < 0.07) | (u > 0.93) | (v > 0.92))), 255), noise=2)
    hub_top = Paint.field(lambda u, v: rgba(mix("#5d6068", "#44464c", v), 255), noise=2)
    arm_p = Paint.field(lambda u, v: rgba(mix(mix("#55585f", "#303237", np.abs(u - 0.5) * 2), "#17181b",
                                              0.8 * ((u < 0.1) | (u > 0.9))), 255), noise=2)
    eye_p = Paint.field(lambda u, v: rgba(mix("#ffffff", "#c9e6ff", smooth(v, 0.5, 1.0)), 255), noise=0)
    joint_p = Paint.grad("#6b6f78", "#3a3c42", edge=0.4, noise=2)
    # banded like pixel art: charcoal root, grey, steel, ice blue, white tip
    bands = [(0.00, "#2b2c30"), (0.26, "#3c3e44"), (0.42, "#565a62"), (0.56, "#76818f"), (0.68, "#9bb1c9"),
             (0.80, "#c8d9eb"), (0.90, "#eef6ff"), (0.96, "#ffffff")]

    def blade_paint(length, seed):
        steps = max(4, int(round(length)))                      # one band row per pixel of blade
        def fn(u, v):
            vq = np.floor(v * steps) / steps
            col = np.broadcast_to(rgb(bands[0][1]), v.shape + (4,)).copy()
            for t, c in bands[1:]:
                col = np.where((vq >= t)[..., None], rgb(c), col)
            spine = (np.abs(u - 0.5) < 0.12) & (vq < 0.55)
            col = mix(col, "#4b4e55", 0.7 * spine)              # raised spine on the dark half
            col = mix(col, "#16171a", 0.8 * ((u < 0.14) & (vq < 0.62)))   # dark leading edge
            col = mix(col, "#ffffff", 0.6 * ((u > 0.86) & (vq > 0.62)))    # bright trailing edge near the tip
            cut = v <= 1.0 - 0.2 * np.floor(u * 3) / 2                          # tip cut on a slant
            return rgba(col, alpha(cut))
        return Paint.field(fn, seed=seed, noise=1)

    idle_extra, fly_extra = {}, {}
    pack = m.bone("mech_pack", [0, 22.5, 2.0])
    # hub: a chunky plate on the upper back, bevelled top, two eye lights looking backwards
    m.cube(pack, [-2.6, 20.0, 2.0], [5.2, 4.6, 2.8], hub_p, paints={"up": hub_top})
    m.cube(pack, [-2.0, 24.6, 2.4], [4.0, 0.6, 2.0], hub_top)
    m.cube(pack, [-1.8, 19.2, 2.3], [3.6, 0.8, 2.2], hub_p)
    eyes = m.bone("glow_mech_eyes", [0, 22.5, 4.8], parent="mech_pack")
    for ex in (-1.55, 0.55):
        m.cube(eyes, [ex, 22.0, 4.8], [1.0, 1.0, 0.12], eye_p, faces=("south",))
    for side, s in SIDES:
        # little ear fins on the hub's top corners
        m.cube(pack, [s * 2.2 - 0.5, 24.4, 2.9], [1.0, 1.8, 1.0], hub_p, rotation=(0, 0, -s * 28), pivot=[s * 2.2, 24.4, 3.4])
        bone = f"{side}_wing"
        root = [s * 2.6, 23.0, 3.6]
        m.bone(bone, root, parent="mech_pack")
        names.append((bone, s, 0.0))
        w = m.bones[-1]
        sh, wr = [s * 5.4, 25.4, 3.9], [s * 8.6, 26.6, 4.1]
        seg(m, w, root, sh, 1.7, arm_p, depth=1.5)
        seg(m, w, sh, wr, 1.4, arm_p, depth=1.3)
        for j, r in ((root, 1.0), (sh, 1.1), (wr, 0.9)):
            m.cube(w, [j[0] - r, j[1] - r, j[2] - r * 0.9], [2 * r, 2 * r, 1.8 * r], joint_p)
        # seven blades hinged along the arm, inner ones hanging, outer ones reaching out and up
        for i in range(7):
            t = i / 6
            hx = root[0] + (wr[0] - root[0]) * (0.45 + 0.55 * t)
            hy = root[1] + (wr[1] - root[1]) * (0.45 + 0.55 * t)
            length = 14.0 + 4.5 * math.sin(math.pi * (0.2 + 0.7 * t))
            angle = 36 + i * 12
            z = 3.55 + 0.16 * i
            b = m.bone(f"{side}_blade{i}", [hx, hy, z], parent=bone)
            m.cube(b, [hx - 1.4, hy - length, z - 0.2], [2.8, length, 0.4], blade_paint(length, i),
                   rotation=(0, 0, -s * angle), pivot=[hx, hy, z])
            m.cube(b, [hx - 0.7, hy - 0.7, z - 0.45], [1.4, 1.4, 0.9], joint_p)        # hinge cap
            idle_extra[f"{side}_blade{i}"] = {"rotation": wave(-s * 2.5, 3.0, phase=-i * 0.45, axis=2)}
            fly_extra[f"{side}_blade{i}"] = {"rotation": wave(-s * 4.0, 0.9, phase=-i * 0.3, axis=2, offset=-s * i * 2.2)}
    wing_anims(m, names, idle=(3, 3.0, 34), fly=(22, 0.9, 10))
    m.anims["animation.mech.idle"]["bones"].update(idle_extra)
    m.anims["animation.mech.fly"]["bones"].update(fly_extra)
    return m


# ---------------------------------------------------------------- newer wings

def gear(m, bone, c, r, teeth, paint, hub):
    """A flat cog: a ring of teeth with spokes, facing backwards."""
    x, y, z = c
    for j in range(teeth):
        a = 360 * j / teeth
        m.cube(bone, [x - 0.45, y + r - 0.2, z - 0.25], [0.9, 1.0, 0.5], paint, rotation=(0, 0, a), pivot=[x, y, z])
        m.cube(bone, [x - r * 0.35, y + r * 0.62, z - 0.2], [r * 0.7, 0.6, 0.4], paint, rotation=(0, 0, a + 180 / teeth),
               pivot=[x, y, z])
    for a in (0, 60, 120):
        m.cube(bone, [x - 0.25, y - r * 0.8, z - 0.15], [0.5, r * 1.6, 0.3], paint, rotation=(0, 0, a), pivot=[x, y, z])
    m.cube(bone, [x - 0.6, y - 0.6, z - 0.35], [1.2, 1.2, 0.7], hub)




@model
def w_biolume():
    """Deep-sea fins: dark see-through membranes with glowing spots and frilled glowing edges that ripple."""
    m = Model("biolume", tex=512, density=4)
    names, idle_x = [], {}
    for side, s in SIDES:
        bone = f"{side}_wing"
        w = m.bone(bone, [s * 2, 22, 2.6])
        names.append((bone, s, 0.0))
        g = m.bone(f"glow_{side}_fin", [s * 2, 22, 2.6], parent=bone)
        for j in range(3):                                # three fin lobes, each rippling a little out of step
            lb = m.bone(f"glow_{side}_lobe{j}", [s * 2, 22 - j * 2.5, 3.0 + 0.3 * j], parent=f"glow_{side}_fin")
            ln = 13 - j * 3
            y0 = 22 - j * 2.5

            def fin(u, v, j=j):
                inside = ((u - 0.0) ** 2 / 1.0 + (v - 0.5) ** 2 / 0.25) < 1
                spots = (np.sin(u * 22 + j) * np.sin(v * 17) > 0.75)
                edge = ((u ** 2 + (v - 0.5) ** 2 / 0.25) > 0.75)
                col = mix("#0a1a3a", "#123a6a", u)
                col = mix(col, "#5affe8", spots | edge)
                a = np.where(spots | edge, 255, 120) * inside
                return rgba(col, a)
            plane(m, lb, s * 2, s * (2 + ln), y0 - 3, y0 + 3, 3.0 + 0.3 * j, Paint.field(fin, noise=0), root_x=s * 2,
                  rotation=(0, -s * 10, -s * (20 - j * 22)), pivot=[s * 2, y0, 3.0 + 0.3 * j])
            idle_x[f"glow_{side}_lobe{j}"] = {"rotation": wave(6, 2.4, phase=j * 0.9, axis=0)}
    wing_anims(m, names, idle=(4, 2.4, 20), fly=(24, 0.9, 6))
    m.anims["animation.biolume.idle"]["bones"].update(idle_x)
    return m


# ---------------------------------------------------------------- Winter 2026 limiteds (sold through remote content)

def snowflake(m, bone, c, r, paint, arms=6):
    """A flat six-armed snowflake with little side branches."""
    x, y, z = c
    for j in range(arms):
        a = 360 * j / arms
        m.cube(bone, [x - 0.15, y, z - 0.08], [0.3, r, 0.16], paint, rotation=(0, 0, a), pivot=[x, y, z])
        for t, bl in ((0.45, 0.35), (0.72, 0.25)):
            for sgn in (-1, 1):
                m.cube(bone, [x - 0.1, y + r * t, z - 0.08], [0.2, r * bl, 0.16], paint, rotation=(0, 0, a + sgn * 40),
                       pivot=[x, y + r * t, z])
    m.cube(bone, [x - 0.3, y - 0.3, z - 0.1], [0.6, 0.6, 0.2], paint)


@model
def w_winter_frostbite_wings():
    flake = Paint.solid("#f2fdff")

    def extra(m, wing, glow, s, k, f):
        wx, wy, wz = wrist(s, span=11.5, slope=16)
        snowflake(m, glow, [wx, wy + 1.0, wz - 0.4], 1.8, flake)
        rng = np.random.default_rng(11 if s > 0 else 12)
        crys = Paint.field(lambda u, v: rgba(mix("#ffffff", "#9fe6ff", v), 210), noise=3)
        for _ in range(7):                                   # frost crystals growing on the feathers
            t = rng.uniform(0.1, 0.95)
            x = s * (3 + t * 9)
            y = 23.4 + t * 3 - rng.uniform(3, 10)
            m.cube(glow, [x - 0.35, y - 0.6, 4.35], [0.7, 1.2, 0.5], crys, rotation=(0, 45, rng.uniform(-30, 30)),
                   pivot=[x, y, 4.6])
    return feathered("winter_frostbite_wings", "#e6f6ff", "#8fcdf5", "#ffffff", "#f4fbff", tipcol="#ffffff",
                     edge="#bfeaff", glow_tips="#c8f6ff", specks="#ffffff", n=8, span=11.5, lengths=(8.5, 15.5),
                     fan=(2, 40), cup=0.3, layers=3, slope=16, extra=extra)


@model
def w_winter_aurora_wings():
    def aurora(u, v):
        band = np.sin(u * 7 + np.sin(v * 5) * 1.6) * 0.5 + 0.5
        col = mix("#3cffb0", "#2fd8ff", band)
        col = mix(col, "#b45cff", smooth(v, 0.55, 1.0))
        a = smooth(np.sin(u * 11 + v * 3) * 0.5 + 0.5, 0.1, 0.6) * (1 - smooth(v, 0.8, 1.0)) * 235
        return rgba(col, a)

    def extra(m, wing, glow, s, k, f):
        side = "right" if s < 0 else "left"
        g = m.bone(f"glow_{side}_aurora", [s * 2, 23, 4.7], parent=f"{side}_wing")
        for j in range(3):                                   # three rippling curtains of light
            plane(m, g, s * (2.5 + j * 3.2), s * (7.5 + j * 3.2), 13.5 + j * 1.2, 25.5 + j * 1.6, 4.7 + 0.15 * j,
                  Paint.field(aurora, seed=j, noise=0), root_x=s * (2.5 + j * 3.2), thick=0.05,
                  rotation=(0, 0, -s * (8 + j * 10)), pivot=[s * (2.5 + j * 3.2), 25.5, 4.7])
    m = feathered("winter_aurora_wings", "#16203f", "#070b1c", "#1f2b52", "#2a3866", sheen="#2fd8ff", specks="#e8fff6",
                  n=8, span=12, lengths=(9, 16.5), fan=(2, 40), cup=0.3, layers=2, extra=extra)
    for side in ("right", "left"):
        m.anims["animation.winter_aurora_wings.idle"]["bones"][f"glow_{side}_aurora"] = {
            "rotation": wave(5, 3.0, axis=0), "position": bob(3.0, 0.4, axis=2)}
    return m


@model
def h_winter_frost_crown():
    m = hat("winter_frost_crown")
    r = m.bone("crown", [0, 24, 0])
    silver = Paint.grad("#f4fbff", "#a9c6dc", edge=0.15, noise=3, shine=0.35)
    ring(m, r, 0, 31.8, 0, 4.75, 0.5, 0.9, silver, n=18)
    g = m.bone("glow_ice", [0, 24, 0], parent="crown")
    ice = Paint.field(lambda u, v: rgba(mix("#ffffff", "#8fdcff", v), 200), noise=3)
    for k in range(10):                                      # ice spikes, tallest at the front
        a = 2 * math.pi * k / 10 - math.pi / 2
        x, z = 4.6 * math.cos(a), 4.6 * math.sin(a)
        h = 2.0 + 2.2 * max(0.0, -math.sin(a)) + (0.6 if k % 2 else 0)
        seg(m, g, [x, 32.4, z], [x * 1.08, 32.4 + h, z * 1.08], 0.8, ice, depth=0.8)
    f = m.bone("glow_flake", [0, 38.6, -4.6], parent="crown")
    snowflake(m, f, [0, 38.6, -4.6], 1.6, Paint.solid("#eafcff"))
    m.anim("idle", 4.0, {"glow_flake": {"rotation": spin(4.0, axis=2)}})
    return m


@model
def pet_winter_globe():
    m = pet("pet_winter_globe")
    m.ground = 4.0  # walks on the ground
    b = m.bone("globe", [0, 0, 0])
    wood = Paint.grad("#8a5a32", "#5a3618", edge=0.2, noise=4, shine=0.15)
    lathe(m, b, 0, 0, -4.0, [(0.6, 3.0), (0.9, 2.7), (0.4, 2.9)], wood, sides=2)
    m.cube(b, [-0.8, -3.4, -2.75], [1.6, 0.6, 0.2], Paint.solid("#e8c060"))      # brass name plate
    tree = m.bone("glow_tree", [0, 0, 0], parent="globe")
    pine = Paint.grad("#4fd06a", "#1f8a3a", edge=0.15, noise=4)
    m.cube(tree, [-0.25, -2.1, -0.25], [0.5, 0.8, 0.5], Paint.solid("#6a4020"))
    lathe(m, tree, 0, 0, -1.3, [(0.9, 1.4), (0.8, 1.0), (0.7, 0.6), (0.4, 0.25)], pine, sides=2)
    star4(m, tree, [0, 1.95, 0], 0.8, Paint.solid("#ffe066"))
    snow = m.bone("glow_snow", [0, 0, 0], parent="globe")
    rng = np.random.default_rng(4)
    for _ in range(9):
        x, y, z = rng.uniform(-1.8, 1.8), rng.uniform(-1.6, 1.8), rng.uniform(-1.8, 1.8)
        m.cube(snow, [x - 0.15, y - 0.15, z - 0.15], [0.3, 0.3, 0.3], Paint.solid("#ffffff"))
    glass = m.bone("glow_glass", [0, 0, 0], parent="globe")
    lathe(m, glass, 0, 0, -2.6, [(0.7, 2.0), (0.9, 2.6), (1.4, 2.8), (0.9, 2.6), (0.7, 2.0), (0.4, 1.2)],
          Paint.field(lambda u, v: rgba(mix("#ffffff", "#cfefff", v), 55), noise=0), sides=2)
    m.anim("idle", 4.0, {"glow_snow": {"rotation": spin(4.0)}, "globe": {"position": bob(4.0, 0.4)}})
    m.anim("sleep", 4.0, {"glow_snow": {"rotation": spin(4.0)}})
    return m


@model
def pet_winter_reindeer():
    m = pet("pet_winter_reindeer")
    m.ground = 3.9  # walks on the ground
    fur = Paint.grad("#9a6a40", "#6e4626", edge=0.15, noise=5)
    light = Paint.grad("#e8d2b0", "#c8a87e", edge=0.1, noise=4)
    b = m.bone("body", [0, 0, 0])
    m.cube(b, [-1.5, -1.0, -2.6], [3.0, 2.6, 5.2], fur)
    m.cube(b, [-1.2, -1.15, -2.2], [2.4, 0.3, 4.4], light)                       # pale belly
    m.cube(b, [-0.5, 0.6, 2.5], [1.0, 1.0, 0.8], Paint.solid("#f6f0e6"))          # tail
    for x in (-1.0, 1.0):
        for z in (-1.8, 1.8):
            lb = m.bone(f"leg_{'l' if x > 0 else 'r'}{'f' if z < 0 else 'b'}", [x, -1.0, z], parent="body")
            m.cube(lb, [x - 0.4, -3.6, z - 0.4], [0.8, 2.8, 0.8], fur)
            m.cube(lb, [x - 0.45, -3.9, z - 0.45], [0.9, 0.5, 0.9], Paint.solid("#3a2616"))
    h = m.bone("head", [0, 1.2, -2.4], parent="body")
    m.cube(h, [-1.0, 1.0, -3.6], [2.0, 2.2, 2.2], fur)                          # neck and head
    m.cube(h, [-0.7, 1.2, -4.8], [1.4, 1.4, 1.3], light)                         # muzzle
    for s in (-1, 1):
        m.cube(h, [s * 0.55 - 0.2, 2.5, -3.65], [0.4, 0.4, 0.1], Paint.solid("#141010"))
        m.cube(h, [s * 1.0 - 0.3, 2.6, -2.2], [0.6, 0.9, 0.3], fur, rotation=(0, 0, -s * 40), pivot=[s * 1.0, 2.8, -2.0])
        ant = Paint.grad("#e8dcc0", "#b8a37a", edge=0.1, noise=3)
        base = [s * 0.6, 3.2, -2.6]
        mid = [s * 1.4, 4.8, -2.4]
        top = [s * 2.0, 6.0, -2.0]
        seg(m, h, base, mid, 0.4, ant)
        seg(m, h, mid, top, 0.32, ant)
        seg(m, h, mid, [s * 1.2, 5.6, -3.2], 0.28, ant)
        seg(m, h, [s * 1.8, 5.6, -2.2], [s * 2.6, 6.2, -2.8], 0.25, ant)
    nose = m.bone("glow_nose", [0, 1.9, -4.9], parent="head")
    m.cube(nose, [-0.4, 1.5, -5.2], [0.8, 0.8, 0.6], Paint.grad("#ff6a5a", "#e01a1a", edge=0.0, noise=4))
    trot = lambda ph: {"rotation": wave(18, 0.6, phase=ph)}
    m.anim("idle", 0.6, {"leg_lf": trot(0), "leg_rb": trot(0), "leg_rf": trot(math.pi), "leg_lb": trot(math.pi),
                         "body": {"position": bob(0.3, 0.25)}, "head": {"rotation": wave(4, 0.6, axis=0)}})
    m.anim("sleep", 3.0, {"head": {"rotation": [25, 0, 0]}, "leg_lf": {"rotation": [-80, 0, 0]},
                          "leg_rf": {"rotation": [-80, 0, 0]}, "leg_lb": {"rotation": [80, 0, 0]},
                          "leg_rb": {"rotation": [80, 0, 0]}, "body": {"position": [0, -2.5, 0]}})
    return m


# ---------------------------------------------------------------- 1.55 remodels: origami, prism, sakura

def osc(amp, period, phase=0.0, steps=12):
    """Looping rotation keys: amp (x, y, z) degrees times a sine over one period."""
    keys = {}
    for i in range(steps + 1):
        w = math.sin(2 * math.pi * i / steps + phase)
        keys[f"{period * i / steps:.4f}".rstrip("0").rstrip(".") if i else "0.0"] = {
            "post": [round(a * w, 3) for a in amp], "lerp_mode": "catmullrom"}
    return keys


def add_tracks(m, name, bones):
    m.anims[f"animation.{m.id}.{name}"]["bones"].update(bones)


def hsv(h, s, v):
    """Arrays of hue (0..1), saturation, value -> (..., 4) RGBA."""
    h = np.asarray(h, float) % 1.0
    i = np.floor(h * 6)
    f = h * 6 - i
    p, q, t = v * (1 - s), v * (1 - s * f), v * (1 - s * (1 - f))
    i = i.astype(int) % 6
    r = np.choose(i, [v, q, p, p, t, v])
    g = np.choose(i, [t, v, v, q, p, p])
    b = np.choose(i, [p, p, t, v, v, q])
    return np.stack([r * 255, g * 255, b * 255, np.full_like(r, 255.0)], -1)


@model
def w_origami():
    """A paper crane's wing: wide folded facets at the shoulder and long pointed flaps at the tip, folded on their own
    joint so the tips trail behind every beat. Alternate facets tilt the other way, so the folds catch the light."""
    m = Model("origami", tex=512, density=4)
    names = []
    washi = lambda c1, c2, pat: (lambda u, v: mix(mix(c1, c2, v), pat, 0.18 * (((np.floor(u * 7) + np.floor(v * 11)) % 2) == 0)))

    def facet(c1, c2, pat, shade, point="down"):
        def fn(u, v):
            col = washi(c1, c2, pat)(u, v)
            col = mix(col, "#000000", shade * (u > 0.5))                   # the far half of the facet is in shadow
            col = mix(col, "#ffffff", 0.55 * (np.abs(u - 0.5) < 0.025))    # the crease
            edge = np.abs(u - 0.5) * 2
            inside = edge < (1 - v) if point == "down" else edge < v
            col = mix(col, "#b9ae96", 0.5 * (np.abs(edge - ((1 - v) if point == "down" else v)) < 0.05))  # paper edge
            return rgba(col, alpha(inside))
        return Paint.field(fn, noise=2)

    inner = [("#fffdf6", "#efe6d2", "#e8d9bc"), ("#fff4f0", "#f6c9c2", "#eab3aa"), ("#fffdf6", "#efe6d2", "#e8d9bc")]
    outer = [("#f9b9ad", "#e66f62", "#c9483f"), ("#fffdf6", "#efe6d2", "#d9c9a8"), ("#9cc8ef", "#4f8fd4", "#2f6cb3"),
             ("#f9b9ad", "#e66f62", "#c9483f")]
    for side, s in SIDES:
        bone = f"{side}_wing"
        w = m.bone(bone, [s * 2, 22.5, 2.6])
        names.append((bone, s, 0.0))
        tip = m.bone(f"{side}_tip", [s * 8.5, 26.2, 3.4], parent=bone)
        for i, (c1, c2, pat) in enumerate(inner):                         # three broad folds from the shoulder
            hx, hy, z = s * (2.6 + i * 2.2), 23.2 + i * 1.1, 3.1 + 0.25 * i
            m.cube(w, [hx - 2.6, hy - 9.0 + i, z], [5.2, 9.0 - i, 0.1], facet(c1, c2, pat, 0.18),
                   rotation=(0, (1 if i % 2 else -1) * 28, -s * (4 + i * 8)), pivot=[hx, hy, z], faces=("north", "south"))
        seg(m, w, [s * 2.4, 22.8, 3.0], [s * 8.6, 26.2, 3.4], 0.35, Paint.solid("#e9dfc8"))   # the folded leading edge
        for i, (c1, c2, pat) in enumerate(outer):                         # long flaps that point out and back
            hx, hy, z = s * (8.4 + i * 1.6), 26.2 + i * 0.7, 3.5 + 0.2 * i
            length = 12 - i * 1.5
            m.cube(tip, [hx - 1.5, hy - length, z], [3.0, length, 0.1], facet(c1, c2, pat, 0.22),
                   rotation=(0, (1 if i % 2 else -1) * 32, -s * (22 + i * 14)), pivot=[hx, hy, z], faces=("north", "south"))
        m.cube(tip, [s * 8.5 - 0.6, 25.6, 3.0], [1.2, 1.2, 1.0], Paint.solid("#d9c9a8"))  # the fold joint
    wing_anims(m, names, idle=(3, 3.0, 20), fly=(28, 0.8, 6))
    for side, s in SIDES:   # the tip flaps lag a quarter beat behind and fold in on the upstroke
        add_tracks(m, "idle", {f"{side}_tip": {"rotation": osc((0, s * 6, s * 3), 3.0, phase=-1.2)}})
        add_tracks(m, "fly", {f"{side}_tip": {"rotation": osc((4, s * 22, s * 8), 0.8, phase=-1.4, steps=8)}})
    return m


@model
def w_prism():
    """Crystal shards along a silver arc. Light runs through each shard as a rainbow, every shard on its own joint so
    they ripple one after another, with little loose crystals floating round the tips."""
    m = Model("prism", tex=512, density=4)
    names = []
    frame = Paint.grad("#f6f8fc", "#9aa4b4", edge=0.15, noise=2, shine=0.5)

    def shard(offset):
        def fn(u, v):
            x = np.abs(u - 0.5) * 2
            # a long hexagonal crystal: straight sides, then a faceted point over the last quarter
            inside = np.where(v < 0.72, x < 0.92, x < (1 - v) / 0.28 * 0.92)
            col = hsv(offset + v * 0.55, 0.55 + 0.3 * v, 1.0)
            col = mix(col, "#ffffff", 0.75 * (x < 0.12) + 0.35 * (np.abs(x - 0.55) < 0.05))  # bright core, a facet line
            col = mix(col, "#ffffff", 0.6 * (np.abs(x - np.where(v < 0.72, 0.92, (1 - v) / 0.28 * 0.92)) < 0.07))
            return rgba(col, alpha(inside) * (0.62 + 0.3 * (x < 0.12)))
        return Paint.field(fn, noise=0)

    def gem(c):
        return Paint.field(lambda u, v: rgba(mix(c, "#ffffff", 0.5 * (np.abs(u - v) < 0.12)),
                                             alpha(np.abs(u - 0.5) + np.abs(v - 0.5) < 0.5) * 0.85), noise=0)

    idle_b, fly_b = {}, {}
    for side, s in SIDES:
        bone = f"{side}_wing"
        w = m.bone(bone, [s * 2, 22.5, 2.6])
        names.append((bone, s, 0.0))
        arc = [[s * 2.4, 23.0, 3.2], [s * 6.5, 26.2, 3.4], [s * 10.5, 28.6, 3.6], [s * 14.0, 29.6, 3.8]]
        branch(m, w, s, arc, 0.9, frame)
        for i in range(8):
            t = i / 7
            hx = s * (3.0 + t * 10.5)
            hy = 23.4 + 6.0 * math.sin(t * math.pi / 2)
            z = 3.5 + 0.1 * i
            b = f"glow_{side}_shard{i}"
            bd = m.bone(b, [hx, hy, z], parent=bone)
            length = 8 + 8 * math.sin(t * math.pi * 0.85)
            rot = (0, s * 10 * t, -s * (2 + i * 7.5))
            m.cube(bd, [hx - 1.1, hy - length, z], [2.2, length, 0.1], shard(i / 8), rotation=rot, pivot=[hx, hy, z],
                   faces=("north", "south"))
            m.cube(bd, [hx - 0.6, hy - length * 0.6, z + 0.35], [1.2, length * 0.6, 0.1], shard(i / 8 + 0.3),
                   rotation=(rot[0], rot[1] - s * 12, rot[2]), pivot=[hx, hy, z + 0.35], faces=("north", "south"))
            m.cube(w, [hx - 0.45, hy - 0.45, z - 0.4], [0.9, 0.9, 0.9], frame)                          # its setting
            idle_b[b] = {"rotation": osc((2, 0, s * 3), 3.0, phase=i * 0.7)}
            fly_b[b] = {"rotation": osc((3, s * 4, s * 7), 0.9, phase=i * 0.5, steps=8)}
        f = f"glow_{side}_sparks"
        fd = m.bone(f, [s * 14, 27, 4.2], parent=bone)
        for k, (dx, dy, c) in enumerate(((0.5, 1.5, "#ff8ad8"), (2.5, -2.0, "#8affe6"), (-1.0, -4.5, "#fff38a"))):
            x, y = s * (14 + dx), 27 + dy
            m.cube(fd, [x - 0.6, y - 0.6, 4.2], [1.2, 1.2, 0.1], gem(c), rotation=(0, 0, 45), pivot=[x, y, 4.25],
                   faces=("north", "south"))
        idle_b[f] = {"rotation": osc((0, 0, s * 8), 3.0), "position": {
            "0.0": {"post": [0, 0, 0], "lerp_mode": "catmullrom"}, "1.5": {"post": [0, 0.8, 0], "lerp_mode": "catmullrom"},
            "3.0": {"post": [0, 0, 0], "lerp_mode": "catmullrom"}}}
    wing_anims(m, names, idle=(3, 3.0, 18), fly=(24, 0.9, 6))
    add_tracks(m, "idle", idle_b)
    add_tracks(m, "fly", fly_b)
    return m


@model
def w_sakura():
    """A blossoming cherry branch: a crooked branch with two drooping twigs, clusters of five-petalled flowers, a few
    young leaves, a fringe of hanging petals that makes the wing's outline, and petals that drift off and fall."""
    m = Model("sakura", tex=512, density=4)
    names = []
    bark = Paint.grad("#6b4535", "#3e271e", edge=0.2, noise=6)
    pinks = [("#ffe3ee", "#ff9fc3"), ("#fff0f5", "#ffb8d2"), ("#ffd0e2", "#f582ab")]
    leaf = leaf_paint("#8fcf6a", "#5a9a3e", seed=3)
    rng = np.random.default_rng(55)

    def blossom(bone, x, y, z, size, k, tilt=0.0):
        base, tipc = pinks[k % 3]
        pp = petal_paint(base, tipc, seed=k)
        for j in range(5):
            m.cube(bone, [x - size * 0.4, y, z], [size * 0.8, size, 0.1], pp, rotation=(tilt, 0, j * 72 + k * 11),
                   pivot=[x, y, z], faces=("north", "south"))
        m.cube(bone, [x - 0.3, y - 0.3, z + 0.12], [0.6, 0.6, 0.15], Paint.solid("#ffd447"), faces=("north", "south"))

    idle_b, fly_b = {}, {}
    for side, s in SIDES:
        bone = f"{side}_wing"
        w = m.bone(bone, [s * 2, 22.5, 2.6])
        names.append((bone, s, 0.0))
        main = [[s * 2.2, 22.8, 3.2], [s * 5.5, 24.6, 3.8], [s * 8.2, 25.4, 3.4], [s * 11.0, 27.4, 4.0], [s * 14.0, 28.2, 3.8]]
        branch(m, w, s, main, 1.2, bark)
        twigs = []
        for n, (start, pts) in enumerate(((main[1], [[s * 6.5, 21.0, 4.0], [s * 7.2, 18.2, 4.3]]),
                                          (main[3], [[s * 12.2, 24.0, 4.4], [s * 12.8, 21.0, 4.6]]))):
            tb = f"{side}_twig{n}"
            td = m.bone(tb, list(start), parent=bone)
            branch(m, td, s, [start] + pts, 0.7, bark)
            twigs.append((td, [start] + pts))
            idle_b[tb] = {"rotation": osc((0, 0, s * 5), 3.0, phase=0.8 + n)}
            fly_b[tb] = {"rotation": osc((0, s * 6, s * 10), 0.9, phase=-1.0 - n * 0.4, steps=8)}
        # hanging petals along the bottom give the wing its shape
        for i in range(10):
            t = i / 9
            hx, hy = s * (2.8 + t * 11.0), 23.2 + t * 4.4
            length = 6 + 7 * math.sin(t * math.pi * 0.9 + 0.2)
            c1, c2 = pinks[i % 3]
            m.cube(w, [hx - 1.3, hy - length, 3.0 + 0.08 * i], [2.6, length, 0.1], petal_paint(c1, c2, seed=40 + i),
                   rotation=(0, s * 8, -s * (4 + 34 * t)), pivot=[hx, hy, 3.0], faces=("north", "south"))
        # flower clusters on the branch and twigs
        k = 0
        for bname, pts in [(w, main)] + twigs:
            for a, b in zip(pts, pts[1:]):
                for f in (0.3, 0.75):
                    p = np.array(a) + (np.array(b) - np.array(a)) * f
                    blossom(bname, *(p + [rng.uniform(-0.6, 0.6), rng.uniform(-0.5, 0.8), 0.7]),
                            size=1.6 + 0.4 * (k % 2), k=k, tilt=rng.uniform(-15, 15))
                    k += 1
        for (x, y, rz) in ((s * 4.2, 25.6, 30), (s * 9.6, 27.2, -20), (s * 12.6, 29.0, 50)):
            m.cube(w, [x - 0.8, y, 4.0], [1.6, 2.6, 0.1], leaf, rotation=(0, 0, s * rz), pivot=[x, y, 4.0], faces=("north", "south"))
        # petals that drift off the wing and fall, one after another
        d = f"{side}_drift"
        dd = m.bone(d, [s * 9, 22, 4.5], parent=bone)
        for j in range(3):
            x, y = s * (6 + j * 3), 22 - j
            m.cube(dd, [x - 0.5, y - 0.6, 4.5], [1.0, 1.2, 0.1], petal_paint(*pinks[j], seed=90 + j),
                   rotation=(20 * j, 0, 40 * j), pivot=[x, y, 4.5], faces=("north", "south"))
        idle_b[d] = {"position": {
            "0.0": {"post": [0, 0, 0]}, "2.9": {"post": [s * 2.5, -9, 1.5]}, "2.95": {"post": [0, 0, 0]}, "3.0": {"post": [0, 0, 0]}},
            "rotation": {"0.0": {"post": [0, 0, 0]}, "2.9": {"post": [80, 40, 200]}, "2.95": {"post": [0, 0, 0]}, "3.0": {"post": [0, 0, 0]}}}
    wing_anims(m, names, idle=(4, 3.0, 18), fly=(26, 0.9, 5))
    add_tracks(m, "idle", idle_b)
    add_tracks(m, "fly", fly_b)
    return m
