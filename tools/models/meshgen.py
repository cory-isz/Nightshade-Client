"""Starting point for the modelled cosmetics: writes a Bedrock geometry, animation file and painted texture for each,
which tools/models/blockbench.js then opens in Blockbench and turns into the .bbmodel project and the game files.

    python3 tools/models/meshgen.py <models dir> [id ...]

Writes <id>.geo.json, <id>.animation.json, <id>.png and <id>.nightshade.json into the models dir. Once a model has a
.bbmodel in <models dir>/bbmodel, Blockbench is the source and this script is only needed for new models. Models are made of cubes in Bedrock units (pixels, y up, feet at 0, the head
pivot at y 24). Every face gets its own area of the texture at DENSITY texels per pixel, so faces can carry smooth
gradients and detail instead of one colour per voxel.
"""
import json, math, os, sys
import numpy as np
from PIL import Image

DENSITY = 4
TEX = 256


def rgb(h):
    h = h.lstrip("#")
    return np.array([int(h[i:i + 2], 16) for i in (0, 2, 4)] + [255], dtype=float)


class Paint:
    """Face painters: each returns an RGBA array of shape (h, w, 4) for a face w x h texels."""

    @staticmethod
    def grad(top, bottom, edge=0.35, noise=6, shine=0.0, seed=0):
        def f(w, h, face):
            t = np.linspace(0, 1, h)[:, None, None]
            img = rgb(top) * (1 - t) + rgb(bottom) * t
            img = np.repeat(img, w, axis=1)
            if shine:
                x = np.linspace(-1, 1, w)[None, :, None]
                img[..., :3] += shine * 255 * np.exp(-((x + 0.35) ** 2) / 0.04)
            rng = np.random.default_rng(seed + w * 31 + h)
            img[..., :3] += rng.normal(0, noise, (h, w, 1))
            if edge:
                m = np.ones((h, w, 1))
                m[0, :] = m[-1, :] = m[:, 0] = m[:, -1] = 1 - edge
                img[..., :3] *= m
            return img
        return f

    @staticmethod
    def feather(base, tip, rachis="#ffffff", seed=0):
        """Long feather: base colour fading to the tip, a light shaft down the middle and soft barbs."""
        def f(w, h, face):
            u = np.linspace(0, 1, w)[None, :, None]
            v = np.linspace(0, 1, h)[:, None, None]
            img = rgb(base) * (1 - u) + rgb(tip) * u
            img = np.broadcast_to(img, (h, w, 4)).copy()
            barbs = 0.5 + 0.5 * np.sin((u * 5 + v * 9) * math.pi * 2)
            img[..., :3] *= 0.9 + 0.1 * barbs
            shaft = np.exp(-((v - 0.5) ** 2) / 0.004)
            img[..., :3] = img[..., :3] * (1 - 0.6 * shaft) + rgb(rachis)[:3] * 0.6 * shaft
            edge = np.minimum(v, 1 - v)
            img[..., :3] *= 0.75 + 0.25 * np.clip(edge * 8, 0, 1)
            # rounded tip: transparent corners at the outer end
            r = ((u - 0.82) / 0.18) ** 2 + ((v - 0.5) / 0.5) ** 2
            img[..., 3] = np.where((u > 0.82) & (r > 1), 0, 255)[..., 0]
            rng = np.random.default_rng(seed + w + h * 7)
            img[..., :3] += rng.normal(0, 4, (h, w, 1))
            return img
        return f

    @staticmethod
    def field(fn, seed=0, noise=3):
        """fn(u, v) -> (h, w, 4) array from grids u (left to right) and v (top to bottom), both 0..1."""
        def f(w, h, face):
            u = np.broadcast_to(np.linspace(0, 1, w)[None, :], (h, w))
            v = np.broadcast_to(np.linspace(0, 1, h)[:, None], (h, w))
            img = np.array(fn(u, v), dtype=float)
            if noise:
                rng = np.random.default_rng(seed + w * 13 + h)
                img[..., :3] += rng.normal(0, noise, (h, w, 1))
            return img
        return f

    @staticmethod
    def solid(c, edge=0.0):
        return Paint.grad(c, c, edge=edge, noise=0)

    @staticmethod
    def stripes(a, b, n=3, axis="u"):
        def f(w, h, face):
            g = np.linspace(0, n, w if axis == "u" else h)
            band = (np.floor(g) % 2)[None, :, None] if axis == "u" else (np.floor(g) % 2)[:, None, None]
            img = rgb(a) * (1 - band) + rgb(b) * band
            img = np.broadcast_to(img, (h, w, 4)).copy()
            t = np.linspace(0, 1, h)[:, None, None]
            img[..., :3] *= 1.08 - 0.25 * t
            return img
        return f


class Model:
    def __init__(self, ident, origin=(0, 24, 0), scale=1.0, tex=TEX, density=DENSITY):
        self.id = ident
        self.tex = tex
        self.density = density
        self.origin = list(origin)
        self.scale = scale
        self.bones = []
        self.anims = {}
        self.atlas = np.zeros((tex, tex, 4))
        self.shelf = [0, 0, 0]  # x, y, row height
        self.pixel = int(os.environ.get("NS_PIXEL", "0"))  # texels per Bedrock pixel after the pixel-art pass (0 = off)

    def bone(self, name, pivot, parent=None, rotation=(0, 0, 0)):
        b = {"name": name, "pivot": list(pivot), "rotation": list(rotation), "cubes": []}
        if parent:
            b["parent"] = parent
        self.bones.append(b)
        return b

    def _alloc(self, w, h):
        x, y, rh = self.shelf
        if x + w > self.tex:
            x, y, rh = 0, y + rh + 1, 0
        if y + h > self.tex:
            raise RuntimeError(f"{self.id}: texture full")
        self.shelf = [x + w + 1, y, max(rh, h)]
        return x, y

    def cube(self, bone, origin, size, paint, rotation=None, pivot=None, faces=None, paints=None):
        """paint: one painter for all faces, or paints={face: painter}; faces limits which faces are drawn."""
        sx, sy, sz = size
        dims = {"north": (sx, sy), "south": (sx, sy), "east": (sz, sy), "west": (sz, sy), "up": (sx, sz), "down": (sx, sz)}
        uv = {}
        for face, (fw, fh) in dims.items():
            if faces and face not in faces:
                continue
            if fw <= 0 or fh <= 0:
                continue
            w, h = max(1, round(fw * self.density)), max(1, round(fh * self.density))
            x, y = self._alloc(w, h)
            painter = (paints or {}).get(face, paint)
            img = np.clip(painter(w, h, face), 0, 255)
            if self.pixel:
                img = pixelate(img, self.density // self.pixel)
            self.atlas[y:y + h, x:x + w] = img
            uv[face] = {"uv": [x, y], "uv_size": [w, h]}
        c = {"origin": list(origin), "size": list(size), "uv": uv}
        if rotation:
            c["rotation"] = list(rotation)
            c["pivot"] = list(pivot if pivot else [origin[i] + size[i] / 2 for i in range(3)])
        bone["cubes"].append(c)
        return c

    def anim(self, name, length, bones):
        self.anims[f"animation.{self.id}.{name}"] = {"loop": True, "animation_length": length, "bones": bones}

    def json(self):
        return {
            "format_version": "1.12.0",
            "minecraft:geometry": [{
                "description": {"identifier": f"geometry.{self.id}", "texture_width": self.tex, "texture_height": self.tex},
                "bones": self.bones,
            }],
            "animations": self.anims,
            "nightshade": {"origin": self.origin, "scale": self.scale, **({"ground": self.ground} if getattr(self, "ground", 0) else {})},
        }


def pixelate(img, k):
    """Pixel-art pass: average k x k texel blocks into one flat colour with a hard alpha edge, so faces read as crisp
    Minecraft pixels instead of smooth gradients."""
    if k <= 1:
        return img
    h, w = img.shape[:2]
    out = img.copy()
    for y in range(0, h, k):
        for x in range(0, w, k):
            blk = img[y:y + k, x:x + k]
            a = blk[..., 3]
            solid = a > 127
            if solid.sum() * 4 < a.size:          # keep thin tips: a quarter-covered block stays
                out[y:y + k, x:x + k, 3] = 0
                continue
            px = blk[solid][:, :3]
            col = px.mean(axis=0)
            lum = px @ np.array([0.3, 0.59, 0.11])
            dark, bright = lum < lum.mean() - 35, lum > lum.mean() + 50
            if dark.sum() * 4 >= len(px):          # keep dark lines (veins, outlines) instead of averaging them away
                col = px[dark].mean(axis=0)
            elif bright.sum() * 4 >= len(px):      # and bright specks (glints, glowing spots)
                col = px[bright].mean(axis=0)
            out[y:y + k, x:x + k, :3] = np.round(col / 6) * 6      # light posterise: flat, even bands
            out[y:y + k, x:x + k, 3] = 255
    return out


def mix(a, b, t):
    """Blend two colours (hex strings or arrays) by t, which may be an array; returns (..., 4)."""
    a = rgb(a) if isinstance(a, str) else np.asarray(a, float)
    b = rgb(b) if isinstance(b, str) else np.asarray(b, float)
    t = np.asarray(t, float)[..., None]
    return a * (1 - t) + b * t


def seg_rotation(p0, p1):
    """Bedrock cube rotation that turns a cube standing along +y to point from p0 to p1."""
    d = np.array(p1, float) - np.array(p0, float)
    d /= np.linalg.norm(d)
    # Blockbench shows Bedrock files with x mirrored and x/y rotations negated: solve in its view, then convert back
    dx, dy, dz = -d[0], d[1], d[2]
    rx = math.degrees(math.asin(max(-1, min(1, dz))))
    rz = math.degrees(math.atan2(-dx, dy))
    return (-rx, 0, rz)


def seg(m, bone, p0, p1, thick, paint, depth=None):
    """A bar from p0 to p1 (Bedrock coordinates)."""
    p0, p1 = np.array(p0, float), np.array(p1, float)
    length = float(np.linalg.norm(p1 - p0))
    mid = (p0 + p1) / 2
    dz = depth if depth is not None else thick
    return m.cube(bone, [mid[0] - thick / 2, mid[1] - length / 2, mid[2] - dz / 2], [thick, length, dz], paint,
                  rotation=seg_rotation(p0, p1), pivot=list(mid))


def plane(m, bone, x0, x1, y0, y1, z, paint, root_x=None, rotation=None, pivot=None, thick=0.2):
    """A flat panel facing backwards/forwards. paint gets u running from root_x to the far end and v top to bottom,
    on both sides, so wings on either side of the body read the same way."""
    lo, hi = min(x0, x1), max(x0, x1)
    root_x = lo if root_x is None else root_x
    outward = 1 if root_x <= lo + 1e-6 else -1  # +1: u grows with x
    keep = lambda p: p
    flipu = lambda p: (lambda w, h, f: p(w, h, f)[:, ::-1])
    # checked in Blockbench previews: south faces run u along -x, north faces along +x
    south = flipu(paint) if outward > 0 else keep(paint)
    north = keep(paint) if outward > 0 else flipu(paint)
    return m.cube(bone, [lo, y0, z], [hi - lo, y1 - y0, thick], paint, faces=("north", "south"),
                  paints={"north": north, "south": south}, rotation=rotation, pivot=pivot)


def flat(m, bone, x0, x1, z0, z1, y, paint, rotation=None, pivot=None, thick=0.2):
    """A flat panel facing up/down."""
    return m.cube(bone, [min(x0, x1), y, min(z0, z1)], [abs(x1 - x0), thick, abs(z1 - z0)], paint, faces=("up", "down"),
                  rotation=rotation, pivot=pivot)


def prism(m, bone, cx, cz, y, height, r, paint, sides=2, top=True):
    """A roughly round column: `sides` squares turned evenly around y (2 makes an octagon)."""
    faces = ("north", "south", "east", "west", "up", "down") if top else ("north", "south", "east", "west")
    w = r * 2 * math.cos(math.pi / (sides * 4))
    for k in range(sides):
        m.cube(bone, [cx - w / 2, y, cz - w / 2], [w, height, w], paint, rotation=(0, 90 * k / sides, 0), pivot=[cx, y, cz],
               faces=faces)


def lathe(m, bone, cx, cz, y0, profile, paint, sides=2, lean=(0.0, 0.0)):
    """Stack of round slices: profile is a list of (height, radius). lean shifts each slice by (dx, dz) per unit up."""
    y = y0
    for h, r in profile:
        if r > 0.05:
            up = y - y0
            prism(m, bone, cx + lean[0] * up, cz + lean[1] * up, y, h, r, paint, sides)
        y += h
    return y


def ring(m, bone, cx, y, cz, radius, thick, height, paint, n=16, phase=0.0):
    """A ring of n short bars."""
    seglen = 2 * math.pi * radius / n * 1.08
    for k in range(n):
        a = 2 * math.pi * k / n + phase
        x, z = cx + radius * math.cos(a), cz + radius * math.sin(a)
        m.cube(bone, [x - seglen / 2, y, z - thick / 2], [seglen, height, thick], paint,
               rotation=(0, -math.degrees(a) + 90, 0), pivot=[x, y + height / 2, z])


def spin(period, axis=1, turns=1):
    keys = {"0.0": [0, 0, 0]}
    v = [0, 0, 0]
    v[axis] = 360 * turns
    keys[f"{period}"] = v
    return keys


def bob(period, amount, axis=1):
    keys = {}
    for i, f in enumerate((0, 0.25, 0.5, 0.75, 1.0)):
        v = [0, 0, 0]
        v[axis] = round(amount * math.sin(2 * math.pi * f), 3)
        keys["0.0" if i == 0 else f"{period * f:g}"] = {"post": v, "lerp_mode": "catmullrom"}
    return keys


def wave(amp, period, phase=0.0, axis=0, steps=8, offset=0.0):
    """Keyframes for a smooth sine on one rotation axis."""
    keys = {}
    for i in range(steps + 1):
        t = period * i / steps
        v = [0.0, 0.0, 0.0]
        v[axis] = round(offset + amp * math.sin(2 * math.pi * i / steps + phase), 3)
        keys[f"{t:.4f}".rstrip("0").rstrip(".") if i else "0.0"] = {"post": v, "lerp_mode": "catmullrom"}
    return keys


# ---------------------------------------------------------------- the models

def crown():
    m = Model("crown")
    root = m.bone("crown", [0, 24, 0])
    gold = Paint.grad("#ffe27a", "#c98a1c", edge=0.25, shine=0.35)
    # band: four sides, slightly wider than the head
    m.cube(root, [-4.6, 32, -4.6], [9.2, 2, 0.6], gold)
    m.cube(root, [-4.6, 32, 4.0], [9.2, 2, 0.6], gold)
    m.cube(root, [-4.6, 32, -4.0], [0.6, 2, 8.0], gold)
    m.cube(root, [4.0, 32, -4.0], [0.6, 2, 8.0], gold)
    # points: three per side, the middle one taller
    for side in range(4):
        for i, (x, h) in enumerate(((-3.2, 2.2), (-0.6, 3.4), (2.0, 2.2))):
            ox, oz, sx, sz = {
                0: (x, -4.6, 1.2, 0.6), 1: (x, 4.0, 1.2, 0.6),
                2: (-4.6, x, 0.6, 1.2), 3: (4.0, x, 0.6, 1.2)}[side]
            m.cube(root, [ox, 34, oz], [sx, h, sz], gold)
            m.cube(root, [ox + sx / 2 - 0.35, 34 + h, oz + sz / 2 - 0.35], [0.7, 0.7, 0.7], Paint.grad("#fff6c8", "#e0a93a", edge=0.1))
    glow = m.bone("glow_gems", [0, 24, 0], parent="crown")
    gems = ["#ff3b5c", "#3b8bff", "#ff3b5c", "#3b8bff"]
    for side, c in enumerate(gems):
        ox, oz, sx, sz = {0: (-0.7, -4.9, 1.4, 0.4), 1: (-0.7, 4.5, 1.4, 0.4), 2: (-4.9, -0.7, 0.4, 1.4), 3: (4.5, -0.7, 0.4, 1.4)}[side]
        m.cube(glow, [ox, 32.3, oz], [sx, 1.4, sz], Paint.grad(c, c, edge=0.3, noise=10, shine=0.5))
    return m


def top_hat():
    m = Model("top_hat")
    root = m.bone("hat", [0, 24, 0], rotation=(0, 0, -6))
    felt = Paint.grad("#2b2b33", "#141418", edge=0.2, noise=5)
    band = Paint.grad("#9b1b30", "#5e0f1d", edge=0.2, noise=3, shine=0.15)
    # brim and a round crown built from rotated slabs
    for k in range(4):
        m.cube(root, [-6, 32, -2.5], [12, 0.6, 5], felt, rotation=(0, k * 45, 0), pivot=[0, 32, 0])
    for k in range(4):
        m.cube(root, [-3.6, 32.6, -1.5], [7.2, 6.5, 3], felt, rotation=(0, k * 45, 0), pivot=[0, 32, 0])
        m.cube(root, [-3.7, 32.6, -1.55], [7.4, 1.4, 3.1], band, rotation=(0, k * 45, 0), pivot=[0, 32, 0])
    m.anim("idle", 4.0, {"hat": {"rotation": wave(1.5, 4.0, axis=2)}})
    return m


def halo():
    m = Model("halo")
    spin = m.bone("glow_halo", [0, 24, 0])
    gold = Paint.grad("#fff7c2", "#ffd34d", edge=0.0, noise=4, shine=0.4)
    n = 16
    r = 4.2
    for k in range(n):
        a = 360 * k / n
        x, z = r * math.cos(math.radians(a)), r * math.sin(math.radians(a))
        m.cube(spin, [x - 0.9, 34.5, z - 0.45], [1.8, 0.7, 0.9], gold, rotation=(0, -a + 90, 0), pivot=[x, 34.85, z])
    spin_keys = {"0.0": [0, 0, 0], "6.0": [0, 360, 0]}
    m.anim("idle", 6.0, {"glow_halo": {"rotation": spin_keys,
                                        "position": {"0.0": {"post": [0, 0, 0], "lerp_mode": "catmullrom"},
                                                     "1.5": {"post": [0, 0.6, 0], "lerp_mode": "catmullrom"},
                                                     "3.0": {"post": [0, 0, 0], "lerp_mode": "catmullrom"},
                                                     "4.5": {"post": [0, 0.6, 0], "lerp_mode": "catmullrom"},
                                                     "6.0": {"post": [0, 0, 0], "lerp_mode": "catmullrom"}}}})
    return m


def angel():
    m = Model("angel", tex=512)
    vfeather = lambda base, tip, seed: _turn(Paint.feather(base, tip, seed=seed))
    for side, s in (("right", -1), ("left", 1)):
        wing = m.bone(f"{side}_wing", [s * 2, 22.5, 2.4])
        # leading edge: the "arm" the feathers hang from, rising outwards
        m.cube(wing, [min(s * 2, s * 13), 22, 2.4], [11, 2.2, 1.2], Paint.grad("#ffffff", "#e3e9f8", edge=0.12, noise=3),
               rotation=(0, 0, -s * 14), pivot=[s * 2, 23, 3])
        # primaries: long feathers hanging down, fanning out towards the tip
        for i in range(7):
            x = s * (3.0 + i * 1.6)
            top = 23.4 + i * 0.4
            length = 8.5 + i * 1.2
            m.cube(wing, [x - 1.15, top - length, 3.0 + (i % 2) * 0.12], [2.3, length, 0.4],
                   vfeather("#f7f9ff", "#c9d4f0", i), rotation=(0, 0, -s * (4 + i * 5)), pivot=[x, top, 3.2])
        # coverts: a short soft layer over the top of the primaries
        for i in range(6):
            x = s * (3.2 + i * 1.7)
            top = 24.0 + i * 0.45
            m.cube(wing, [x - 1.2, top - 4.5, 3.55], [2.4, 4.5, 0.4], vfeather("#ffffff", "#e6ecfb", 10 + i),
                   rotation=(0, 0, -s * (6 + i * 4)), pivot=[x, top, 3.7])
    m.anim("idle", 3.0, {
        "right_wing": {"rotation": wave(4, 3.0, axis=1, offset=-18)},
        "left_wing": {"rotation": wave(-4, 3.0, axis=1, offset=18)},
    })
    m.anim("fly", 0.9, {
        "right_wing": {"rotation": wave(26, 0.9, axis=1, offset=-4)},
        "left_wing": {"rotation": wave(-26, 0.9, axis=1, offset=4)},
    })
    return m


def _turn(painter):
    """Same painter with u and v swapped: for feathers that hang down instead of pointing sideways."""
    def f(w, h, face):
        return np.transpose(painter(h, w, face), (1, 0, 2))[::-1]
    return f


def _flip(painter):
    def f(w, h, face):
        return painter(w, h, face)[:, ::-1]
    return f


def pet_bee():
    m = Model("pet_bee", origin=(0, 0, 0))
    body = m.bone("body", [0, 0, 0])
    stripes = Paint.stripes("#ffcf3a", "#2a1f12", n=5)
    m.cube(body, [-2.5, -2.5, -3.5], [5, 5, 7], stripes,
           paints={"north": Paint.grad("#ffd84d", "#e8a91c", edge=0.25), "south": Paint.grad("#3a2a16", "#22180b", edge=0.2),
                   "up": Paint.stripes("#ffcf3a", "#2a1f12", n=5, axis="v"), "down": Paint.stripes("#e8b52a", "#22180b", n=5, axis="v")})
    m.cube(body, [-1.6, -0.6, -3.8], [1.0, 1.4, 0.4], Paint.solid("#151515"))
    m.cube(body, [0.6, -0.6, -3.8], [1.0, 1.4, 0.4], Paint.solid("#151515"))
    m.cube(body, [-0.4, -0.8, 3.5], [0.8, 0.8, 1.2], Paint.solid("#1a1a1a"))
    for side, sign in (("right", -1), ("left", 1)):
        w = m.bone(f"glow_{side}_wing", [sign * 0.8, 2.5, -0.5], parent="body")
        x0 = sign * 0.8 if sign > 0 else -4.8
        m.cube(w, [x0, 2.5, -1.5], [4, 0.2, 3.5], Paint.grad("#e9f6ff", "#b6dcf5", edge=0.4, noise=2),
               faces=("up", "down"))
    m.anim("idle", 1.2, {
        "body": {"position": {"0.0": {"post": [0, 0, 0], "lerp_mode": "catmullrom"},
                              "0.6": {"post": [0, 0.8, 0], "lerp_mode": "catmullrom"},
                              "1.2": {"post": [0, 0, 0], "lerp_mode": "catmullrom"}}},
        "glow_right_wing": {"rotation": wave(30, 0.15, axis=2, steps=4)},
        "glow_left_wing": {"rotation": wave(-30, 0.15, axis=2, steps=4)},
    })
    m.anim("sleep", 2.0, {"glow_right_wing": {"rotation": [0, 0, -10]}, "glow_left_wing": {"rotation": [0, 0, 10]}})
    return m


MODELS = {"crown": crown, "top_hat": top_hat, "halo": halo, "angel": angel, "pet_bee": pet_bee}


def build(out, ids):
    os.makedirs(out, exist_ok=True)
    for ident in ids:
        m = MODELS[ident]()
        j = m.json()
        anims = j.pop("animations")
        extra = j.pop("nightshade")
        for name, data in ((".geo.json", j), (".animation.json", {"format_version": "1.8.0", "animations": anims}), (".nightshade.json", extra)):
            with open(os.path.join(out, ident + name), "w") as f:
                json.dump(data, f, indent=1)
        Image.fromarray(np.clip(m.atlas, 0, 255).astype(np.uint8), "RGBA").save(os.path.join(out, ident + ".png"))
        print("generated", ident)


if __name__ == "__main__":
    import designs
    import meshwings
    MODELS.update(designs.MODELS)
    # wings drawn on the Blockbench mesh designs are built by meshwings.py instead; their old cube designs stay here
    meshed = set(meshwings.VARIANTS) | {f[:-8] for f in os.listdir(meshwings.SRC) if f.endswith(".bbmodel")}
    ids = sys.argv[2:] or [i for i in MODELS if i not in meshed]
    if meshed & set(ids):
        sys.exit(f"built by meshwings.py, not here: {' '.join(sorted(meshed & set(ids)))}")
    build(sys.argv[1], ids)
