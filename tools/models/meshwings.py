"""Wings made as Blockbench meshes (free-form polygons, not cubes).

  python3 meshwings.py import <src.bbmodel> <id>      fixes a downloaded wing model up into bbmodel_mesh/<id>.bbmodel
  python3 meshwings.py build <resources dir> [id ...]  writes the game files for every bbmodel_mesh/<id>.bbmodel

import: the source files keep their vertices in absolute coordinates around a player centred on x 8, z 8 with the wing
roots at y 14, but give every mesh an origin as well, so Blockbench shows them shifted. import moves them into the same
space as the other cosmetics (Bedrock pixels, feet at y 0, back of the body at z 2; Blockbench's own x is mirrored),
puts the wing roots on the shoulder blades and scales them about the root, so the .bbmodel shows what the game draws.

build: one bone per outliner group, the polygons as "nightshade_quads" (x y z u v for each corner, Bedrock pixels and
0..1 texture coordinates, then an optional 0xRRGGBB tint). Faces that use a texture named "<base>_tR_G_B" are drawn
with the first texture tinted by that colour. Adds the shared wing idle/fly animations from designs.py.
"""
import base64
import copy
import io
import json
import math
import os
import re
import sys
import numpy as np
from PIL import Image

HERE = os.path.dirname(os.path.abspath(__file__))
SRC = os.path.join(HERE, "bbmodel_mesh")
ROOT_Y, SCALE = 22.0, 0.8


def _sorted(verts, keys):
    """Blockbench's MeshFace.getSortedVertices(): the corner order it draws a quad in (triangles 0 1 2 and 0 2 3)."""
    if len(keys) < 4:
        return keys
    p = [np.array(verts[k], float) for k in keys]

    def test(b1, b2, top, check):
        d = b2 - b1
        t = np.dot(top - b1, d) / max(np.dot(d, d), 1e-12)
        n = (b1 + d * t) - top                      # closest point on the line minus top
        return np.dot(n, check - b2) > 0            # plane through b2 with that normal
    if test(p[1], p[2], p[0], p[3]):
        return [keys[2], keys[0], keys[1], keys[3]]
    if test(p[0], p[1], p[2], p[3]):
        return [keys[0], keys[2], keys[1], keys[3]]
    return keys


def _groups(outliner, parent=None, out=None):
    """element uuid -> (group name, group origin), and group name -> (origin, parent name)."""
    out = out if out is not None else ({}, {})
    for g in outliner:
        if isinstance(g, dict):
            out[1][g["name"]] = (g.get("origin", [0, 0, 0]), parent)
            for c in g.get("children", []):
                if isinstance(c, str):
                    out[0][c] = g["name"]
            _groups([c for c in g.get("children", []) if isinstance(c, dict)], g["name"], out)
    return out


def do_import(src, ident):
    d = json.load(open(src))
    d.pop("groups", None)       # newer Blockbench files keep group data here as an object this Blockbench can't read
    owner, groups = _groups(d["outliner"])

    def to_ours(p, pivot):
        # source space -> Blockbench space of our models: x stays mirrored like Blockbench shows Bedrock files, the root
        # moves from y 14 to ROOT_Y and z 8 becomes the middle of the body; then scale about the wing root
        q = np.array([p[0] - 8, p[1] - 14 + ROOT_Y, p[2] - 8], float)
        return list(np.round(pivot + (q - pivot) * SCALE, 4))
    pivots = {n: np.array([o[0] - 8, o[1] - 14 + ROOT_Y, o[2] - 8], float) for n, (o, _) in groups.items()}
    for e in d["elements"]:
        if e.get("type") != "mesh":
            raise SystemExit(f"{src}: only mesh elements are supported, found {e.get('type')}")
        pv = pivots.get(owner.get(e["uuid"]), np.array([0, ROOT_Y, 2.5]))
        e["vertices"] = {k: to_ours(v, pv) for k, v in e["vertices"].items()}   # absolute in the source: drop the origin
        e["origin"] = [0, 0, 0]
        e["rotation"] = [0, 0, 0]

    def fix(gs):
        for g in gs:
            if isinstance(g, dict):
                g["origin"] = list(np.round(pivots[g["name"]], 4))
                fix(g.get("children", []))
    fix(d["outliner"])
    for a in d.get("animations", []):
        a["animators"] = {}
    d["name"] = ident
    os.makedirs(SRC, exist_ok=True)
    json.dump(d, open(os.path.join(SRC, ident + ".bbmodel"), "w"))
    print("imported", ident)


def texture_png(t):
    return Image.open(io.BytesIO(base64.b64decode(t["source"].split(",", 1)[1]))).convert("RGBA")


def data_url(img):
    buf = io.BytesIO()
    Image.fromarray(np.asarray(img, np.uint8)).save(buf, "PNG", optimize=True)
    return "data:image/png;base64," + base64.b64encode(buf.getvalue()).decode()


def _rgb(h):
    return np.array([int(h[i:i + 2], 16) for i in (1, 3, 5)], float)


def ramp_recolor(stops):
    """A gradient map: each texel's brightness (stretched over the texture's own range) picks a colour from stops,
    a list of "#rrggbb" from darkest to brightest, so the painted shading and line work carry over in new colours."""
    stops = [c if isinstance(c, tuple) else (k / (len(stops) - 1), c) for k, c in enumerate(stops)]  # or (position, colour)
    cols = np.array([_rgb(c) for _, c in stops])
    pos = np.array([p for p, _ in stops], float)

    def f(img):
        a = img[..., 3] > 0
        lum = img[..., 0] * 0.299 + img[..., 1] * 0.587 + img[..., 2] * 0.114
        lo, hi = np.percentile(lum[a], [2, 98]) if a.any() else (0, 255)
        t = np.clip((lum - lo) / max(hi - lo, 1), 0, 1)
        out = img.copy()
        for c in range(3):
            out[..., c] = np.interp(t, pos, cols[:, c])
        return out
    return f


def _uvmap(d, W, H):
    """For every texel a face covers: where it sits on its wing, as (out, down, r) in 0..1 (out = distance from the
    root sideways, down = from the top of the wing to the bottom, r = distance from the root); NaN where no face."""
    owner, groups = _groups(d["outliner"])
    uw, uh = d["resolution"]["width"], d["resolution"]["height"]
    pos = np.full((H, W, 3), np.nan)
    wing = np.full((H, W), -1)
    names = [n for n in groups if re.fullmatch(r"(right|left)_wing\d*", n)]
    stats = {}
    for e in d["elements"]:
        g = owner.get(e["uuid"])
        if g not in names:
            continue
        piv = np.array(groups[g][0], float)
        side = 1 if piv[0] >= 0 else -1
        rel = {k: (np.array(p) - piv) * [side, 1, 1] for k, p in e["vertices"].items()}
        st = stats.setdefault(g, [0.0, 0.0, 0.0])
        for p in rel.values():
            st[0] = max(st[0], p[0]); st[1] = max(st[1], p[1]); st[2] = min(st[2], p[1])
        for f in e["faces"].values():
            ks = _sorted(e["vertices"], f["vertices"])
            for tri in ((ks[0], ks[1], ks[2]), (ks[0], ks[2], ks[3])) if len(ks) == 4 else ((ks[0], ks[1], ks[2]),):
                uv = np.array([[f["uv"][k][0] * W / uw, f["uv"][k][1] * H / uh] for k in tri])
                P = np.array([rel[k] for k in tri])
                x0, y0 = np.floor(uv.min(0)).astype(int)
                x1, y1 = np.ceil(uv.max(0)).astype(int)
                x0, y0, x1, y1 = max(x0, 0), max(y0, 0), min(x1, W), min(y1, H)
                if x1 <= x0 or y1 <= y0:
                    continue
                gx, gy = np.meshgrid(np.arange(x0, x1) + 0.5, np.arange(y0, y1) + 0.5)
                (ax, ay), (bx, by), (cx, cy) = uv
                den = (by - cy) * (ax - cx) + (cx - bx) * (ay - cy)
                if abs(den) < 1e-9:
                    continue
                l1 = ((by - cy) * (gx - cx) + (cx - bx) * (gy - cy)) / den
                l2 = ((cy - ay) * (gx - cx) + (ax - cx) * (gy - cy)) / den
                l3 = 1 - l1 - l2
                inside = (l1 >= -0.01) & (l2 >= -0.01) & (l3 >= -0.01)
                pp = l1[..., None] * P[0] + l2[..., None] * P[1] + l3[..., None] * P[2]
                sub = pos[y0:y1, x0:x1]
                sub[inside] = pp[inside]
                wing[y0:y1, x0:x1][inside] = names.index(g)
    out = np.full((H, W), np.nan); down = out.copy(); r = out.copy()
    for i, g in enumerate(names):
        if g not in stats:
            continue
        m = wing == i
        if not m.any():   # mirrored wings share their texels; the other side already filled them in
            continue
        span, top, bot = stats[g]
        out[m] = np.clip(pos[m][:, 0] / max(span, 1e-6), 0, 1)
        down[m] = np.clip((top - pos[m][:, 1]) / max(top - bot, 1e-6), 0, 1)
        r[m] = np.hypot(pos[m][:, 0], pos[m][:, 1])
        r[m] /= max(np.nanmax(r[m]), 1e-6)
    return out, down, r


def _shade(img):
    a = img[..., 3] > 0
    lum = img[..., 0] * 0.299 + img[..., 1] * 0.587 + img[..., 2] * 0.114
    lo, hi = np.percentile(lum[a], [2, 98]) if a.any() else (0, 255)
    return np.clip((lum - lo) / max(hi - lo, 1), 0, 1)


def _ramp(stops, t):
    stops = [c if isinstance(c, tuple) else (k / (len(stops) - 1), c) for k, c in enumerate(stops)]
    cols = np.array([_rgb(c) for _, c in stops]); pos = np.array([p for p, _ in stops], float)
    return np.stack([np.interp(t, pos, cols[:, c]) for c in range(3)], -1)


def _edge(alpha, width):
    """Opaque texels within width texels of a transparent one."""
    solid = alpha > 0
    inner = solid.copy()
    for _ in range(max(1, int(round(width)))):
        n = inner.copy()
        n[1:] &= inner[:-1]; n[:-1] &= inner[1:]; n[:, 1:] &= inner[:, :-1]; n[:, :-1] &= inner[:, 1:]
        inner = n
    return solid & ~inner


def _effects(img, fx, maps, seed):
    """Position-based paint on top of the recoloured texture; returns the image and the texels that should glow."""
    out_, down, r = maps
    covered = ~np.isnan(r)
    H, W = img.shape[:2]
    px = W / 256.0                                   # effect sizes are given for a 256-texel texture
    shade = _shade(img)[..., None]
    glow = np.zeros((H, W), bool)
    rng = np.random.default_rng(seed)
    axes = {"r": r, "out": out_, "down": down}
    for f in fx:
        kind, o = f[0], f[1]
        if kind == "grad":                           # colour along the wing, keeping the painted shading
            t = np.nan_to_num(axes[o.get("axis", "r")], nan=0.0)
            col = _ramp(o["stops"], t) * (0.35 + 0.85 * shade)
            m = (covered * o.get("amount", 1.0))[..., None]
            img[..., :3] = img[..., :3] * (1 - m) + col * m
        elif kind == "tip":                          # tips dipped in a colour
            t = np.nan_to_num(r, nan=0.0)
            m = (smoothstep(t, o["start"], 1.0) * o.get("amount", 1.0) * covered)[..., None]
            img[..., :3] = img[..., :3] * (1 - m) + _rgb(o["color"]) * (0.45 + 0.75 * shade) * m
            if o.get("glow"):
                glow |= (m[..., 0] > 0.55) & (img[..., 3] > 0)
        elif kind == "bars":                         # bands across the feathers
            t = np.nan_to_num(axes[o.get("axis", "r")], nan=0.0)
            band = (np.sin(t * o["n"] * 2 * np.pi) > o.get("cut", 0.55)) & covered
            img[band, :3] *= 1 - o["depth"]
        elif kind == "edge":                         # a coloured rim round the outline
            m = _edge(img[..., 3], o["width"] * px)
            img[m, :3] = img[m, :3] * (1 - o.get("amount", 0.9)) + _rgb(o["color"]) * o.get("amount", 0.9)
            if o.get("glow"):
                glow |= m
        elif kind == "spots":                        # round spots (or specks) on the wing
            ok = covered & (img[..., 3] > 0) & (np.nan_to_num(r) >= o.get("min_r", 0.0)) & (np.nan_to_num(r) <= o.get("max_r", 1.0))
            ys, xs = np.nonzero(ok)
            if len(ys):
                pick = rng.choice(len(ys), size=min(o["count"], len(ys)), replace=False)
                yy, xx = np.mgrid[0:H, 0:W]
                for k in pick:
                    rad = o["radius"] * px * rng.uniform(0.6, 1.2)
                    y0, y1 = int(max(ys[k] - rad - 1, 0)), int(min(ys[k] + rad + 2, H))
                    x0, x1 = int(max(xs[k] - rad - 1, 0)), int(min(xs[k] + rad + 2, W))
                    d = np.hypot(yy[y0:y1, x0:x1] - ys[k], xx[y0:y1, x0:x1] - xs[k]) <= rad
                    d &= img[y0:y1, x0:x1, 3] > 0
                    img[y0:y1, x0:x1][d, :3] = _rgb(o["color"])
                    if o.get("glow"):
                        glow[y0:y1, x0:x1] |= d
        elif kind == "swirl":                        # a galaxy swirl for nebula
            t = np.nan_to_num(out_, nan=0.0); u = np.nan_to_num(down, nan=0.0)
            w = 0.5 + 0.5 * np.sin(t * 9 + np.sin(u * 7) * 2.2 + u * 4)
            col = _ramp(o["stops"], w) * (0.45 + 0.75 * shade)
            m = (covered * o.get("amount", 0.8))[..., None]
            img[..., :3] = img[..., :3] * (1 - m) + col * m
    return img, glow


def smoothstep(x, a, b):
    t = np.clip((x - a) / (b - a), 0, 1)
    return t * t * (3 - 2 * t)


def _warp(d, w):
    """Reshapes every wing: span/height scale, droop (degrees, tips down), lift/curl (tips up/back, pixels), tail
    (stretches the lower part downwards)."""
    owner, groups = _groups(d["outliner"])
    for e in d["elements"]:
        g = owner.get(e["uuid"])
        if not g or not re.fullmatch(r"(right|left)_wing\d*", g):
            continue
        piv = np.array(groups[g][0], float)
        side = 1 if piv[0] >= 0 else -1
        rel = {k: (np.array(p) - piv) * [side, 1, 1] for k, p in e["vertices"].items()}
        span = max(max(p[0] for p in rel.values()), 1e-6)
        low = min(min(p[1] for p in rel.values()), -1e-6)
        a = math.radians(w.get("droop", 0))
        out = {}
        for k, p in rel.items():
            x, y, z = p[0] * w.get("sx", 1), p[1] * (w.get("sy", 1) if p[1] < 0 else w.get("sy_up", w.get("sy", 1))), p[2]
            if w.get("tail") and p[1] < 0:
                y *= 1 + w["tail"] * (p[1] / low) ** 2
            x, y = x * math.cos(a) + y * math.sin(a), -x * math.sin(a) + y * math.cos(a)
            t = (p[0] / span) ** 2
            y += w.get("lift", 0) * t
            z += w.get("curl", 0) * t
            out[k] = list(np.round(piv + np.array([x, y, z]) * [side, 1, 1], 4))
        e["vertices"] = out


def _variant(d, v):
    """The base project in a variant's own colours, pattern and shape (still a Blockbench project)."""
    d = copy.deepcopy(d)
    texs = d["textures"]
    img = np.asarray(texture_png(texs[0])).astype(float)
    H, W = img.shape[:2]
    if v.get("recolor"):
        img = v["recolor"](img)
    glow = np.zeros((H, W), bool)
    if v.get("fx"):
        img, glow = _effects(img, v["fx"], _uvmap(d, W, H), len(v["id"]) * 97)
    v["_glow"] = glow if glow.any() else None
    texs[0]["source"] = data_url(np.clip(img, 0, 255))
    for t in texs[1:]:
        m = re.search(r"_t(\d+)_(\d+)_(\d+)\.png$", t["name"])
        k = np.array([int(m[1]), int(m[2]), int(m[3])], float) / 255
        tinted = img.copy()
        tinted[..., :3] *= k
        t["source"] = data_url(np.clip(tinted, 0, 255))
    if v.get("warp"):
        _warp(d, v["warp"])
    if v.get("pairs", 1) > 1:   # a smaller second pair under the first, a little further back
        owner, groups = _groups(d["outliner"])
        by_uuid = {e["uuid"]: e for e in d["elements"]}

        def add(gs):
            extra = []
            for g in gs:
                if isinstance(g, dict) and re.fullmatch(r"(right|left)_wing", g["name"]):
                    piv = np.array(g["origin"], float)
                    np2 = piv + np.array([0, -5.0, 1.0])
                    kids = []
                    for c in g.get("children", []):
                        if isinstance(c, str) and c in by_uuid:
                            e = copy.deepcopy(by_uuid[c])
                            e["uuid"] = f"{c[:-4]}{(int(c[-4:], 16) ^ 0x5a5a):04x}"
                            e["name"] = e["name"] + "_lower"
                            side = 1 if piv[0] >= 0 else -1
                            a = math.radians(24)   # fanned downwards so it shows under the upper pair

                            def low(p):
                                x, y, z = (np.array(p) - piv) * [side, 1, 1] * 0.72
                                x, y = x * math.cos(a) + y * math.sin(a), -x * math.sin(a) + y * math.cos(a)
                                return list(np.round(np2 + np.array([x * side, y, z]), 4))
                            e["vertices"] = {k: low(p) for k, p in e["vertices"].items()}
                            d["elements"].append(e)
                            kids.append(e["uuid"])
                    extra.append({**{k: g[k] for k in g if k not in ("children", "uuid", "name", "origin")},
                                  "name": g["name"] + "1", "origin": list(np.round(np2, 4)),
                                  "uuid": g["uuid"][:-4] + f"{(int(g['uuid'][-4:], 16) ^ 0x5a5a):04x}", "children": kids})
                elif isinstance(g, dict):
                    add(g.get("children", []))
            gs.extend(extra)
        add(d["outliner"])
    return d


def build(res, ident, v=None, icon_dir=None):
    """Writes the game files for one wing. v: a VARIANTS entry (another wing's shape in new colours); icon_dir: also
    save the project there as <ident>.bbmodel for meshicon.js."""
    sys.path.insert(0, HERE)
    import designs
    v = dict(v or {}, id=ident)
    d = json.load(open(os.path.join(SRC, v.get("base", ident) + ".bbmodel")))
    if v.get("base"):
        d = _variant(d, v)
    owner, groups = _groups(d["outliner"])
    texs = d["textures"]
    tint = []
    for t in texs:
        m = re.search(r"_t(\d+)_(\d+)_(\d+)\.png$", t["name"])
        tint.append((int(m[1]) << 16) | (int(m[2]) << 8) | int(m[3]) if m else None)
    if tint[0] is not None or any(c is None for c in tint[1:]):
        raise SystemExit(f"{ident}: textures must be one base texture followed by tinted copies of it")
    uw, uh = d["resolution"]["width"], d["resolution"]["height"]

    bones, order = {}, []
    for name, (origin, parent) in groups.items():
        bones[name] = {"name": name, "pivot": [-origin[0], origin[1], origin[2]], "nightshade_quads": []}
        if parent:
            bones[name]["parent"] = parent
        order.append(name)
    for e in d["elements"]:
        bone = bones.get(owner.get(e["uuid"]))
        if bone is None:
            bone = bones.setdefault("body", {"name": "body", "pivot": [0, ROOT_Y, 2.5], "nightshade_quads": []})
            if "body" not in order:
                order.append("body")
        for f in e["faces"].values():
            keys = _sorted(e["vertices"], f["vertices"])
            if len(keys) == 3:
                keys = keys + [keys[2]]
            if len(keys) != 4:
                continue
            q = []
            for k in keys:
                x, y, z = e["vertices"][k]
                u, w = f["uv"][k]
                q += [round(-x, 4), round(y, 4), round(z, 4), round(u / uw, 6), round(w / uh, 6)]
            ti = f.get("texture")
            if isinstance(ti, int) and tint[ti] is not None:
                q.append(tint[ti])
            bone["nightshade_quads"].append(q)

    img = np.asarray(texture_png(texs[0])).astype(float)
    wings = [n for n in order if re.search(r"(right|left)_wing\d*$", n)]
    if v.get("_glow") is not None:
        # the glowing parts again in a "glow" bone (drawn full bright): the texture gets a second, masked copy below
        mask = img.copy()
        mask[..., 3] = np.where(v["_glow"] & (img[..., 3] > 0), 255, 0)
        img = np.concatenate([img, mask], axis=0)
        for n in wings:
            b = bones[n]
            g = {"name": "glow_" + n, "parent": n, "pivot": b["pivot"], "nightshade_quads": []}
            for q in b["nightshade_quads"]:
                for i in range(4):
                    q[i * 5 + 4] = round(q[i * 5 + 4] / 2, 6)
                gq = list(q)
                for i in range(4):
                    gq[i * 5 + 4] = round(gq[i * 5 + 4] + 0.5, 6)
                g["nightshade_quads"].append(gq)
            bones[g["name"]] = g
            order.insert(order.index(n) + 1, g["name"])
    img = np.clip(img, 0, 255).astype(np.uint8)
    tw, th = img.shape[1], img.shape[0]

    class M:  # the bit of meshgen.Model that designs.wing_anims needs
        def anim(self, name, length, b):
            self.anims[f"animation.{ident}.{name}"] = {"loop": True, "animation_length": length, "bones": b}
    m = M()
    m.anims = {}
    names = [(n, -1 if bones[n]["pivot"][0] < 0 else 1, 0.5 if n[-1].isdigit() else 0.0) for n in wings]
    idle, fly = v.get("anim", ((3, 3.2, 22), (22, 0.9, 8)))
    designs.wing_anims(m, names, idle=idle, fly=fly)
    game = {
        "format_version": "1.12.0",
        "minecraft:geometry": [{"description": {"identifier": f"geometry.{ident}", "texture_width": tw, "texture_height": th},
                                "bones": [bones[n] for n in order]}],
        "animations": m.anims,
        "nightshade": {"origin": [0, 24, 0], "scale": 1},
    }
    out = os.path.join(res, "assets/nightshade")
    json.dump(game, open(os.path.join(out, "cosmetic_models", ident + ".json"), "w"), separators=(",", ":"))
    Image.fromarray(img).save(os.path.join(out, "textures/cosmetic/model", ident + ".png"), optimize=True)
    if icon_dir:
        d["name"] = ident
        json.dump(d, open(os.path.join(icon_dir, ident + ".bbmodel"), "w"))
    print("built", ident, sum(len(b["nightshade_quads"]) for b in bones.values()), "quads", f"{tw}x{th}")


R = ramp_recolor
FEATHER, MEMBRANE, SCALED, BUTTERFLY = "archangel", "devil", "elder_dragon", "butterfly"
# The older wings, redrawn on the four mesh designs. Each gets its own outline (warp), colours and pattern (fx), so no
# two read the same: grad = colour along the wing, tip = dipped tips, bars = bands, edge = rim, spots, swirl.
VARIANTS = {
    # feathers
    "angel": dict(base=FEATHER, recolor=R(["#9a8a70", "#e8dcc4", "#fffaf0", "#ffffff"]),
                  warp=dict(sx=0.9, sy=0.9, lift=2.0),
                  fx=[("edge", dict(color="#e2b545", width=2.2)), ("tip", dict(color="#f2cf6a", start=0.82, amount=0.6))]),
    "moonlit": dict(base=FEATHER, recolor=R(["#1d0e3a", "#4a2c8e", "#8e6ae6", "#d9cbff"]),
                    warp=dict(sx=0.95, sy=1.15, droop=10),
                    fx=[("grad", dict(axis="r", stops=["#5b3bb0", "#3a1f7a", "#24124f"], amount=0.45)),
                        ("spots", dict(color="#efe2ff", count=55, radius=0.9, min_r=0.15, glow=True))]),
    "frost": dict(base=FEATHER, recolor=R(["#0f3a66", "#3d8fd6", "#8fd0ff", "#e6f7ff"]),
                  warp=dict(sx=0.85, sy=0.95, curl=3.0, lift=1.0),
                  fx=[("tip", dict(color="#ffffff", start=0.55, amount=0.9)),
                      ("edge", dict(color="#e8fbff", width=1.4, amount=0.7)),
                      ("spots", dict(color="#ffffff", count=30, radius=0.7, min_r=0.5))]),
    "raven": dict(base=FEATHER, recolor=R(["#010204", "#06080e", "#121a2c", "#2b3f6a"]),
                  warp=dict(sx=1.12, sy=0.78, droop=-6),
                  fx=[("grad", dict(axis="out", stops=["#0a0d16", "#1a2a52", "#3a64b8"], amount=0.35))]),
    "dusk": dict(base=FEATHER, recolor=R(["#2a1048", "#5a2a7a", "#a85a9a", "#ffd2a0"]),
                 warp=dict(sx=1.0, sy=0.9, lift=4.0),
                 fx=[("grad", dict(axis="r", stops=["#6a2fa8", "#c2457a", "#ff8a3a", "#ffd06a"], amount=0.85))]),
    "owl": dict(base=FEATHER, recolor=R(["#2e1b0e", "#6e4426", "#b88a5a", "#f3e4c6"]),
                warp=dict(sx=0.82, sy=0.82, curl=1.5),
                fx=[("bars", dict(n=7, depth=0.42, axis="r")), ("tip", dict(color="#f6ead0", start=0.8, amount=0.85))]),
    "phoenix": dict(base=FEATHER, recolor=R(["#4a0800", "#9a1e04", "#e8560e", "#ffd27a"]),
                    warp=dict(sx=0.9, sy=1.3, tail=0.5, droop=4),
                    fx=[("grad", dict(axis="r", stops=["#8a1200", "#e03a08", "#ff9a1a", "#ffe680"], amount=0.75)),
                        ("tip", dict(color="#ffe066", start=0.72, amount=0.9, glow=True))]),
    "fallen": dict(base=FEATHER, recolor=R([(0, "#020202"), (0.6, "#121014"), (0.9, "#262028"), (1, "#3a3036")]),
                   warp=dict(sx=0.95, sy=1.1, droop=22),
                   fx=[("tip", dict(color="#b0142a", start=0.6, amount=0.95))]),
    "seraph": dict(base=FEATHER, recolor=R(["#9a8a70", "#ece2cc", "#fffaf0", "#ffffff"]), pairs=2,
                   warp=dict(sx=0.9, sy=0.85, lift=3.0),
                   fx=[("tip", dict(color="#f0c040", start=0.7, amount=0.85, glow=True))]),
    "starlight": dict(base=FEATHER, recolor=R(["#070a24", "#16205a", "#3c4ea8", "#a9b8ff"]), pairs=2,
                      warp=dict(sx=1.0, sy=0.9, curl=2.0),
                      fx=[("grad", dict(axis="r", stops=["#1a2470", "#0c1240", "#05081e"], amount=0.5)),
                          ("edge", dict(color="#c8d4ff", width=1.2, amount=0.8)),
                          ("spots", dict(color="#ffffff", count=90, radius=0.6, glow=True)),
                          ("spots", dict(color="#ffe9a8", count=12, radius=1.1, glow=True))]),
    # membranes
    "demon": dict(base=MEMBRANE, recolor=R(["#070000", "#3d0000", "#8a0800", "#e0401a"]),
                  warp=dict(sx=1.1, sy=0.95, lift=2.0),
                  fx=[("edge", dict(color="#ff7a1a", width=1.6, glow=True)),
                      ("tip", dict(color="#ff5a10", start=0.85, amount=0.6))]),
    "void": dict(base=MEMBRANE, recolor=R(["#030006", "#10041f", "#2e0d5a", "#6a2ab8"]),
                 warp=dict(sx=1.22, sy=0.85, droop=-8),
                 fx=[("grad", dict(axis="r", stops=["#1a0638", "#3a0f78", "#8a3cff"], amount=0.5)),
                     ("edge", dict(color="#b46bff", width=1.3, glow=True))]),
    "storm": dict(base=MEMBRANE, recolor=R(["#07090d", "#252e3a", "#55657a", "#aabbd0"]),
                  warp=dict(sx=0.95, sy=1.15, curl=2.5, tail=0.3),
                  fx=[("bars", dict(n=5, depth=0.25, axis="down", cut=0.7)),
                      ("edge", dict(color="#d8ecff", width=1.0, glow=True)),
                      ("spots", dict(color="#e8f6ff", count=18, radius=0.6, min_r=0.4, glow=True))]),
    "dragon": dict(base=SCALED, recolor=R(["#0a160c", "#24462a", "#4f8f48", "#c8eca0"]),
                   warp=dict(sx=1.08, sy=1.0, lift=2.5),
                   fx=[("grad", dict(axis="r", stops=["#2a4a1e", "#4f8a32", "#b8d25a"], amount=0.35)),
                       ("tip", dict(color="#e0c070", start=0.88, amount=0.7))]),
    # butterflies
    "monarch": dict(base=BUTTERFLY, recolor=R(["#0a0503", "#1a0d05", "#d9620a", "#ff9a2a", "#ffd27a"]),
                    warp=dict(sx=1.0, sy=1.0),
                    fx=[("edge", dict(color="#0c0604", width=3.2, amount=1.0)),
                        ("spots", dict(color="#fff8e6", count=26, radius=0.9, min_r=0.82))]),
    "morpho": dict(base=BUTTERFLY, recolor=R(["#020a1e", "#062a7a", "#0f6cff", "#a6ecff"]),
                   warp=dict(sx=1.12, sy=0.92, lift=1.5),
                   fx=[("grad", dict(axis="r", stops=["#7fe8ff", "#1a8cff", "#0a3ab0", "#05123a"], amount=0.6)),
                       ("edge", dict(color="#04081a", width=2.4, amount=1.0))]),
    "luna": dict(base=BUTTERFLY, recolor=R(["#14301c", "#4f8f4a", "#a8e08e", "#f4ffe8"]),
                 warp=dict(sx=0.92, sy=1.0, tail=1.1),
                 fx=[("edge", dict(color="#8a3a5a", width=1.6, amount=0.8)),
                     ("grad", dict(axis="down", stops=["#d8ffc8", "#a8e08e", "#7ac46a"], amount=0.3))]),
    "nebula": dict(base=BUTTERFLY, recolor=R(["#0b0420", "#3a1680", "#9a3cff", "#ff7ad8"]),
                   warp=dict(sx=1.08, sy=1.08, curl=1.5),
                   fx=[("swirl", dict(stops=["#1a0a4a", "#6a2ccf", "#ff6fd8", "#7ad8ff"], amount=0.85)),
                       ("spots", dict(color="#ffffff", count=60, radius=0.5, glow=True))]),
}


if __name__ == "__main__":
    if sys.argv[1] == "import":
        do_import(sys.argv[2], sys.argv[3])
    else:
        res = sys.argv[2]
        icon_dir = os.environ.get("NS_ICON_DIR")
        ids = sys.argv[3:] or [f[:-8] for f in sorted(os.listdir(SRC)) if f.endswith(".bbmodel")] + list(VARIANTS)
        for i in ids:
            build(res, i, VARIANTS.get(i), icon_dir)
