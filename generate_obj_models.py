#!/usr/bin/env python3
"""
Procedural Wavefront .OBJ + .MTL generator for Modern Warfare Core (Forge 1.20.1).
Generates 4 articulated, real-world layered air defense systems using smooth polygonal
geometry (cylinders, hemispheres, ogive nose cones, parabolic radar dishes, beveled
armor hulls, and 6-barrel rotary Gatling clusters).

Coordinate convention (Y-up, right-handed, 1 unit = 1 Minecraft block / ~1 meter):
  +Y : Up (y = 0 sits flush on the armored base pad surface)
  +Z : Forward (barrel / canister aim direction at yaw = 0)
  +X : Left (right-handed: X x Y = Z)

Each animated sub-assembly is written as a named Wavefront object `o <name>` with
its rest-pose vertices assembled together so opening any .obj directly in Blender
displays the complete weapon immediately. Pivot hints are emitted as standard OBJ
comments (`# pivot <group> <px> <py> <pz>`).
"""

from __future__ import annotations

import math
import os
import struct
import zlib
from dataclasses import dataclass, field
from typing import Dict, List, Optional, Sequence, Tuple

Vec3 = Tuple[float, float, float]
Vec2 = Tuple[float, float]


def v_add(a: Vec3, b: Vec3) -> Vec3:
    return (a[0] + b[0], a[1] + b[1], a[2] + b[2])


def v_sub(a: Vec3, b: Vec3) -> Vec3:
    return (a[0] - b[0], a[1] - b[1], a[2] - b[2])


def v_scale(a: Vec3, s: float) -> Vec3:
    return (a[0] * s, a[1] * s, a[2] * s)


def v_cross(a: Vec3, b: Vec3) -> Vec3:
    return (
        a[1] * b[2] - a[2] * b[1],
        a[2] * b[0] - a[0] * b[2],
        a[0] * b[1] - a[1] * b[0],
    )


def v_len(a: Vec3) -> float:
    return math.sqrt(a[0] * a[0] + a[1] * a[1] + a[2] * a[2])


def v_norm(a: Vec3) -> Vec3:
    l = v_len(a)
    if l < 1e-8:
        return (0.0, 1.0, 0.0)
    return (a[0] / l, a[1] / l, a[2] / l)


def rot_x(p: Vec3, deg: float) -> Vec3:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return (p[0], p[1] * c - p[2] * s, p[1] * s + p[2] * c)


def rot_y(p: Vec3, deg: float) -> Vec3:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return (p[0] * c + p[2] * s, p[1], -p[0] * s + p[2] * c)


def rot_z(p: Vec3, deg: float) -> Vec3:
    r = math.radians(deg)
    c, s = math.cos(r), math.sin(r)
    return (p[0] * c - p[1] * s, p[0] * s + p[1] * c, p[2])


def basis_from_dir(direction: Vec3) -> Tuple[Vec3, Vec3, Vec3]:
    """Return orthonormal right-handed basis (u, v, w) where w == normalize(direction).
    For vertical axes (|w.y| >= 0.92), aligns u with +-X and v with +Z so width/depth stay intuitive.
    """
    w = v_norm(direction)
    if abs(w[1]) >= 0.92:
        ref = (0.0, 0.0, 1.0)
        u = v_norm(v_cross(w, ref))
        v = v_cross(w, u)
        return (u, v, w)
    ref = (0.0, 1.0, 0.0)
    u = v_norm(v_cross(ref, w))
    v = v_cross(w, u)
    return (u, v, w)


@dataclass
class MaterialDef:
    name: str
    kd: Tuple[float, float, float]
    roughness: float = 0.55
    metalness: float = 0.15
    emissive: Tuple[float, float, float] = (0.0, 0.0, 0.0)
    opacity: float = 1.0

    def to_mtl(self) -> str:
        # Shininess approximation for classic MTL viewers + Blender PBR extensions (Pr, Pm, Ke)
        ns = max(4.0, (1.0 - self.roughness) ** 2 * 256.0)
        ks = 0.08 + self.metalness * 0.65 + (1.0 - self.roughness) * 0.22
        ks = min(0.95, ks)
        lines = [
            f"newmtl {self.name}",
            f"Ka {self.kd[0] * 0.22:.4f} {self.kd[1] * 0.22:.4f} {self.kd[2] * 0.22:.4f}",
            f"Kd {self.kd[0]:.4f} {self.kd[1]:.4f} {self.kd[2]:.4f}",
            f"Ks {ks:.4f} {ks:.4f} {ks:.4f}",
            f"Ke {self.emissive[0]:.4f} {self.emissive[1]:.4f} {self.emissive[2]:.4f}",
            f"Ns {ns:.2f}",
            f"Pr {self.roughness:.3f}",
            f"Pm {self.metalness:.3f}",
            f"d {self.opacity:.3f}",
            "illum 2",
        ]
        return "\n".join(lines)


def hex_rgb(h: str) -> Tuple[float, float, float]:
    h = h.lstrip("#")
    return (int(h[0:2], 16) / 255.0, int(h[2:4], 16) / 255.0, int(h[4:6], 16) / 255.0)


@dataclass
class Face:
    mat: str
    # List of (v_idx_1based, vt_idx_1based, vn_idx_1based)
    verts: List[Tuple[int, int, int]]


class ObjBuilder:
    def __init__(self, title: str, mtl_filename: str, materials: Sequence[MaterialDef]):
        self.title = title
        self.mtl_filename = mtl_filename
        self.materials = list(materials)
        self.mat_names = {m.name for m in materials}
        self.positions: List[Vec3] = []
        self._pos_map: Dict[Tuple[int, int, int], int] = {}
        self.uvs: List[Vec2] = [(0.5, 0.5)]
        self.normals: List[Vec3] = []
        self._norm_map: Dict[Tuple[int, int, int], int] = {}
        self.groups: Dict[str, List[Face]] = {}
        self.group_order: List[str] = []
        self.pivots: Dict[str, Vec3] = {}
        self.current_group: str = "base"
        self.current_mat: str = materials[0].name
        self.set_group("base")

    def set_group(self, name: str, pivot: Optional[Vec3] = None) -> None:
        self.current_group = name
        if name not in self.groups:
            self.groups[name] = []
            self.group_order.append(name)
        if pivot is not None:
            self.pivots[name] = pivot

    def set_mat(self, mat: str) -> None:
        assert mat in self.mat_names, f"Unknown material '{mat}'"
        self.current_mat = mat

    def add_v(self, p: Vec3) -> int:
        key = (round(p[0] * 10000), round(p[1] * 10000), round(p[2] * 10000))
        idx = self._pos_map.get(key)
        if idx is not None:
            return idx
        self.positions.append(p)
        idx = len(self.positions)
        self._pos_map[key] = idx
        return idx

    def add_vn(self, n: Vec3) -> int:
        nn = v_norm(n)
        key = (round(nn[0] * 10000), round(nn[1] * 10000), round(nn[2] * 10000))
        idx = self._norm_map.get(key)
        if idx is not None:
            return idx
        self.normals.append(nn)
        idx = len(self.normals)
        self._norm_map[key] = idx
        return idx

    def add_flat_poly(self, pts: Sequence[Vec3], mat: Optional[str] = None) -> None:
        m = mat or self.current_mat
        assert m in self.mat_names, f"Unknown material '{m}'"
        if len(pts) < 3:
            return
        n = v_norm(v_cross(v_sub(pts[1], pts[0]), v_sub(pts[2], pts[0])))
        ni = self.add_vn(n)
        idxs = [(self.add_v(p), 1, ni) for p in pts]
        self.groups[self.current_group].append(Face(m, idxs))

    def add_smooth_quad(
        self,
        v0: int, n0: int,
        v1: int, n1: int,
        v2: int, n2: int,
        v3: int, n3: int,
        mat: Optional[str] = None,
    ) -> None:
        m = mat or self.current_mat
        self.groups[self.current_group].append(
            Face(m, [(v0, 1, n0), (v1, 1, n1), (v2, 1, n2), (v3, 1, n3)])
        )

    def add_smooth_tri(
        self,
        v0: int, n0: int,
        v1: int, n1: int,
        v2: int, n2: int,
        mat: Optional[str] = None,
    ) -> None:
        m = mat or self.current_mat
        self.groups[self.current_group].append(
            Face(m, [(v0, 1, n0), (v1, 1, n1), (v2, 1, n2)])
        )

    # ---------- Primitive Helpers ----------

    def add_box(
        self,
        center: Vec3,
        size: Vec3,
        mat: Optional[str] = None,
        rx: float = 0.0,
        ry: float = 0.0,
        rz: float = 0.0,
    ) -> None:
        hx, hy, hz = size[0] * 0.5, size[1] * 0.5, size[2] * 0.5
        corners = [
            (-hx, -hy, -hz),  # 0
            ( hx, -hy, -hz),  # 1
            ( hx,  hy, -hz),  # 2
            (-hx,  hy, -hz),  # 3
            (-hx, -hy,  hz),  # 4
            ( hx, -hy,  hz),  # 5
            ( hx,  hy,  hz),  # 6
            (-hx,  hy,  hz),  # 7
        ]
        def xf(p: Vec3) -> Vec3:
            if rx: p = rot_x(p, rx)
            if ry: p = rot_y(p, ry)
            if rz: p = rot_z(p, rz)
            return v_add(p, center)
        c = [xf(p) for p in corners]
        # Counter-clockwise outward normals
        quads = [
            (c[4], c[5], c[6], c[7]),  # +Z
            (c[1], c[0], c[3], c[2]),  # -Z
            (c[5], c[1], c[2], c[6]),  # +X
            (c[0], c[4], c[7], c[3]),  # -X
            (c[7], c[6], c[2], c[3]),  # +Y
            (c[0], c[1], c[5], c[4]),  # -Y
        ]
        for q in quads:
            self.add_flat_poly(q, mat)

    def add_beveled_box(
        self,
        center: Vec3,
        size: Vec3,
        bevel: float,
        mat: Optional[str] = None,
        rx: float = 0.0,
        ry: float = 0.0,
        rz: float = 0.0,
    ) -> None:
        """Octagonal-section chamfered box extruded along Z with beveled front/back caps."""
        hx, hy, hz = size[0] * 0.5, size[1] * 0.5, size[2] * 0.5
        b = min(bevel, hx * 0.42, hy * 0.42, hz * 0.42)
        if b < 1e-4:
            self.add_box(center, size, mat, rx, ry, rz)
            return

        # 8-point CCW octagon in XY plane
        def oct_ring(ix: float, iy: float, z: float) -> List[Vec3]:
            return [
                ( ix,     iy - b, z),
                ( ix - b, iy,     z),
                (-ix + b, iy,     z),
                (-ix,     iy - b, z),
                (-ix,    -iy + b, z),
                (-ix + b,-iy,     z),
                ( ix - b,-iy,     z),
                ( ix,    -iy + b, z),
            ]

        def xf(p: Vec3) -> Vec3:
            if rx: p = rot_x(p, rx)
            if ry: p = rot_y(p, ry)
            if rz: p = rot_z(p, rz)
            return v_add(p, center)

        r0 = [xf(p) for p in oct_ring(hx - b * 0.65, hy - b * 0.65, -hz)]
        r1 = [xf(p) for p in oct_ring(hx, hy, -hz + b)]
        r2 = [xf(p) for p in oct_ring(hx, hy,  hz - b)]
        r3 = [xf(p) for p in oct_ring(hx - b * 0.65, hy - b * 0.65,  hz)]

        rings = [r0, r1, r2, r3]
        for ri in range(len(rings) - 1):
            a, bb = rings[ri], rings[ri + 1]
            for i in range(8):
                j = (i + 1) % 8
                self.add_flat_poly((a[i], a[j], bb[j], bb[i]), mat)

        # Front (+Z) cap (fan from center)
        cf = xf((0.0, 0.0, hz))
        cb = xf((0.0, 0.0, -hz))
        for i in range(8):
            j = (i + 1) % 8
            self.add_flat_poly((cf, r3[i], r3[j]), mat)
            self.add_flat_poly((cb, r0[j], r0[i]), mat)

    def add_tapered_prism(
        self,
        p0: Vec3,
        size0: Tuple[float, float],
        p1: Vec3,
        size1: Tuple[float, float],
        mat: Optional[str] = None,
        bevel: float = 0.0,
    ) -> None:
        """Loft a (optionally chamfered) rectangle from p0 to p1 along Y (or arbitrary axis)."""
        d = v_sub(p1, p0)
        u, v, _ = basis_from_dir(d)
        def ring(origin: Vec3, sx: float, sy: float) -> List[Vec3]:
            hx, hy = sx * 0.5, sy * 0.5
            b = min(bevel, hx * 0.4, hy * 0.4)
            if b > 1e-4:
                pts2 = [
                    ( hx, hy - b), ( hx - b, hy), (-hx + b, hy), (-hx, hy - b),
                    (-hx, -hy + b), (-hx + b, -hy), ( hx - b, -hy), ( hx, -hy + b),
                ]
            else:
                pts2 = [(hx, hy), (-hx, hy), (-hx, -hy), (hx, -hy)]
            return [v_add(origin, v_add(v_scale(u, x), v_scale(v, y))) for x, y in pts2]

        r0 = ring(p0, size0[0], size0[1])
        r1 = ring(p1, size1[0], size1[1])
        n = len(r0)
        for i in range(n):
            j = (i + 1) % n
            self.add_flat_poly((r0[i], r0[j], r1[j], r1[i]), mat)
        for i in range(n):
            j = (i + 1) % n
            self.add_flat_poly((p1, r1[i], r1[j]), mat)
            self.add_flat_poly((p0, r0[j], r0[i]), mat)

    def add_cylinder(
        self,
        p0: Vec3,
        p1: Vec3,
        r0: float,
        r1: Optional[float] = None,
        segs: int = 16,
        mat: Optional[str] = None,
        cap0: bool = True,
        cap1: bool = True,
        smooth: bool = True,
        phase: float = 0.0,
    ) -> None:
        if r1 is None:
            r1 = r0
        d = v_sub(p1, p0)
        length = v_len(d)
        if length < 1e-6:
            return
        u, v, w = basis_from_dir(d)
        slope = (r0 - r1) / length

        ring0_pts: List[Vec3] = []
        ring1_pts: List[Vec3] = []
        ring_norms: List[Vec3] = []
        for i in range(segs):
            ang = phase + (2.0 * math.pi * i) / segs
            ca, sa = math.cos(ang), math.sin(ang)
            radial = v_add(v_scale(u, ca), v_scale(v, sa))
            ring0_pts.append(v_add(p0, v_scale(radial, r0)))
            ring1_pts.append(v_add(p1, v_scale(radial, r1)))
            ring_norms.append(v_norm(v_add(radial, v_scale(w, slope))))

        if smooth:
            v0i = [self.add_v(p) for p in ring0_pts] if r0 > 1e-6 else []
            v1i = [self.add_v(p) for p in ring1_pts] if r1 > 1e-6 else []
            ni = [self.add_vn(n) for n in ring_norms]
            if r0 > 1e-6 and r1 > 1e-6:
                for i in range(segs):
                    j = (i + 1) % segs
                    self.add_smooth_quad(v0i[i], ni[i], v0i[j], ni[j], v1i[j], ni[j], v1i[i], ni[i], mat)
            elif r1 <= 1e-6 and r0 > 1e-6:
                apex = self.add_v(p1)
                for i in range(segs):
                    j = (i + 1) % segs
                    nm = self.add_vn(v_add(ring_norms[i], ring_norms[j]))
                    self.add_smooth_tri(v0i[i], ni[i], v0i[j], ni[j], apex, nm, mat)
            elif r0 <= 1e-6 and r1 > 1e-6:
                apex = self.add_v(p0)
                for i in range(segs):
                    j = (i + 1) % segs
                    nm = self.add_vn(v_add(ring_norms[i], ring_norms[j]))
                    self.add_smooth_tri(apex, nm, v1i[j], ni[j], v1i[i], ni[i], mat)
        else:
            for i in range(segs):
                j = (i + 1) % segs
                if r0 > 1e-6 and r1 > 1e-6:
                    self.add_flat_poly((ring0_pts[i], ring0_pts[j], ring1_pts[j], ring1_pts[i]), mat)
                elif r1 <= 1e-6 and r0 > 1e-6:
                    self.add_flat_poly((ring0_pts[i], ring0_pts[j], p1), mat)
                elif r0 <= 1e-6 and r1 > 1e-6:
                    self.add_flat_poly((p0, ring1_pts[j], ring1_pts[i]), mat)

        if cap0 and r0 > 1e-6:
            n0 = self.add_vn(v_scale(w, -1.0))
            c0 = self.add_v(p0)
            rv = [self.add_v(p) for p in ring0_pts]
            for i in range(segs):
                j = (i + 1) % segs
                self.add_smooth_tri(c0, n0, rv[j], n0, rv[i], n0, mat)

        if cap1 and r1 > 1e-6:
            n1 = self.add_vn(w)
            c1 = self.add_v(p1)
            rv = [self.add_v(p) for p in ring1_pts]
            for i in range(segs):
                j = (i + 1) % segs
                self.add_smooth_tri(c1, n1, rv[i], n1, rv[j], n1, mat)

    def add_tube(
        self,
        p0: Vec3,
        p1: Vec3,
        r_outer: float,
        r_inner: float,
        segs: int = 16,
        mat: Optional[str] = None,
        inner_mat: Optional[str] = None,
    ) -> None:
        """Hollow cylinder with front/back annular rings."""
        d = v_sub(p1, p0)
        u, v, w = basis_from_dir(d)
        im = inner_mat or mat
        self.add_cylinder(p0, p1, r_outer, r_outer, segs, mat, cap0=False, cap1=False, smooth=True)
        # Inner wall (inverted winding)
        r0i_pts, r1i_pts, in_norms = [], [], []
        r0o_pts, r1o_pts = [], []
        for i in range(segs):
            ang = (2.0 * math.pi * i) / segs
            rad = v_add(v_scale(u, math.cos(ang)), v_scale(v, math.sin(ang)))
            r0i_pts.append(v_add(p0, v_scale(rad, r_inner)))
            r1i_pts.append(v_add(p1, v_scale(rad, r_inner)))
            r0o_pts.append(v_add(p0, v_scale(rad, r_outer)))
            r1o_pts.append(v_add(p1, v_scale(rad, r_outer)))
            in_norms.append(v_scale(rad, -1.0))

        v0i = [self.add_v(p) for p in r0i_pts]
        v1i = [self.add_v(p) for p in r1i_pts]
        ni = [self.add_vn(n) for n in in_norms]
        for i in range(segs):
            j = (i + 1) % segs
            self.add_smooth_quad(v0i[j], ni[j], v0i[i], ni[i], v1i[i], ni[i], v1i[j], ni[j], im)
        # End rings
        for i in range(segs):
            j = (i + 1) % segs
            self.add_flat_poly((r1o_pts[i], r1o_pts[j], r1i_pts[j], r1i_pts[i]), mat)
            self.add_flat_poly((r0i_pts[i], r0i_pts[j], r0o_pts[j], r0o_pts[i]), mat)

    def add_lathe(
        self,
        origin: Vec3,
        axis: Vec3,
        profile: Sequence[Tuple[float, float]],
        segs: int = 20,
        mat: Optional[str] = None,
        smooth: bool = True,
        close_bottom: bool = False,
        close_top: bool = False,
    ) -> None:
        """
        Revolve a list of (t_along_axis, radius) points around `axis` starting at `origin`.
        """
        u, v, w = basis_from_dir(axis)
        m_cnt = len(profile)
        # Compute 2D profile outward normals (dt, dr) -> (dr, -dt)
        prof_n: List[Tuple[float, float]] = []
        for k in range(m_cnt):
            if k == 0:
                dt = profile[1][0] - profile[0][0]
                dr = profile[1][1] - profile[0][1]
            elif k == m_cnt - 1:
                dt = profile[k][0] - profile[k - 1][0]
                dr = profile[k][1] - profile[k - 1][1]
            else:
                dt = profile[k + 1][0] - profile[k - 1][0]
                dr = profile[k + 1][1] - profile[k - 1][1]
            # Outward radial is +dt, axial is -dr
            ln = math.hypot(dt, dr)
            if ln < 1e-8:
                prof_n.append((0.0, 1.0))
            else:
                prof_n.append((-dr / ln, dt / ln))  # (axial, radial)

        rings_v: List[List[int]] = []
        rings_n: List[List[int]] = []
        rings_p: List[List[Vec3]] = []
        for k, (t, r) in enumerate(profile):
            na, nr = prof_n[k]
            center = v_add(origin, v_scale(w, t))
            if r <= 1e-6:
                vi = self.add_v(center)
                ni = self.add_vn(v_scale(w, 1.0 if na >= 0 else -1.0))
                rings_v.append([vi])
                rings_n.append([ni])
                rings_p.append([center])
            else:
                rv, rn, rp = [], [], []
                for i in range(segs):
                    ang = (2.0 * math.pi * i) / segs
                    rad = v_add(v_scale(u, math.cos(ang)), v_scale(v, math.sin(ang)))
                    pt = v_add(center, v_scale(rad, r))
                    nm = v_norm(v_add(v_scale(w, na), v_scale(rad, nr)))
                    rp.append(pt)
                    rv.append(self.add_v(pt))
                    rn.append(self.add_vn(nm))
                rings_v.append(rv)
                rings_n.append(rn)
                rings_p.append(rp)

        for k in range(m_cnt - 1):
            a_v, b_v = rings_v[k], rings_v[k + 1]
            a_n, b_n = rings_n[k], rings_n[k + 1]
            a_p, b_p = rings_p[k], rings_p[k + 1]
            if len(a_v) == 1 and len(b_v) == 1:
                continue
            elif len(a_v) == 1:
                for i in range(segs):
                    j = (i + 1) % segs
                    if smooth:
                        self.add_smooth_tri(a_v[0], a_n[0], b_v[j], b_n[j], b_v[i], b_n[i], mat)
                    else:
                        self.add_flat_poly((a_p[0], b_p[j], b_p[i]), mat)
            elif len(b_v) == 1:
                for i in range(segs):
                    j = (i + 1) % segs
                    if smooth:
                        self.add_smooth_tri(a_v[i], a_n[i], a_v[j], a_n[j], b_v[0], b_n[0], mat)
                    else:
                        self.add_flat_poly((a_p[i], a_p[j], b_p[0]), mat)
            else:
                for i in range(segs):
                    j = (i + 1) % segs
                    if smooth:
                        self.add_smooth_quad(a_v[i], a_n[i], a_v[j], a_n[j], b_v[j], b_n[j], b_v[i], b_n[i], mat)
                    else:
                        self.add_flat_poly((a_p[i], a_p[j], b_p[j], b_p[i]), mat)

        if close_bottom and profile[0][1] > 1e-6:
            c0 = self.add_v(v_add(origin, v_scale(w, profile[0][0])))
            n0 = self.add_vn(v_scale(w, -1.0))
            rv = [self.add_v(p) for p in rings_p[0]]
            for i in range(segs):
                j = (i + 1) % segs
                self.add_smooth_tri(c0, n0, rv[j], n0, rv[i], n0, mat)

        if close_top and profile[-1][1] > 1e-6:
            c1 = self.add_v(v_add(origin, v_scale(w, profile[-1][0])))
            n1 = self.add_vn(w)
            rv = [self.add_v(p) for p in rings_p[-1]]
            for i in range(segs):
                j = (i + 1) % segs
                self.add_smooth_tri(c1, n1, rv[i], n1, rv[j], n1, mat)

    def add_sphere(
        self,
        center: Vec3,
        radius: float,
        segs: int = 16,
        rings: int = 10,
        mat: Optional[str] = None,
        scale: Vec3 = (1.0, 1.0, 1.0),
    ) -> None:
        profile: List[Tuple[float, float]] = []
        for k in range(rings + 1):
            phi = -math.pi * 0.5 + math.pi * (k / rings)
            profile.append((math.sin(phi) * radius * scale[1], max(0.0, math.cos(phi) * radius * scale[0])))
        self.add_lathe(center, (0.0, 1.0, 0.0), profile, segs=segs, mat=mat, smooth=True)

    def add_bolt_ring(
        self,
        center: Vec3,
        axis: Vec3,
        ring_radius: float,
        count: int,
        bolt_r: float,
        bolt_h: float,
        mat: str,
    ) -> None:
        u, v, w = basis_from_dir(axis)
        for i in range(count):
            ang = (2.0 * math.pi * i) / count
            rad = v_add(v_scale(u, math.cos(ang)), v_scale(v, math.sin(ang)))
            b0 = v_add(center, v_scale(rad, ring_radius))
            b1 = v_add(b0, v_scale(w, bolt_h))
            self.add_cylinder(b0, b1, bolt_r, bolt_r, segs=6, mat=mat, smooth=False)

    def add_parabolic_dish(
        self,
        center: Vec3,
        axis: Vec3,
        radius: float,
        depth: float,
        thickness: float,
        segs: int = 20,
        rings: int = 6,
        front_mat: str = "",
        back_mat: str = "",
    ) -> None:
        # Outer front concave surface + back convex surface + rim
        front_prof: List[Tuple[float, float]] = []
        for k in range(rings + 1):
            f = k / rings
            r = f * radius
            z = (f * f) * depth
            front_prof.append((z, r))
        # Reverse for inward normal facing +axis
        front_prof_rev = list(reversed(front_prof))
        self.add_lathe(center, axis, front_prof_rev, segs=segs, mat=front_mat, smooth=True)

        back_prof: List[Tuple[float, float]] = []
        for k in range(rings + 1):
            f = k / rings
            r = f * radius
            z = (f * f) * depth - thickness * (1.0 - 0.35 * f)
            back_prof.append((z, r))
        self.add_lathe(center, axis, back_prof, segs=segs, mat=back_mat, smooth=True)

        # Rim collar linking front edge to back edge
        rim_prof = [
            (depth - thickness * 0.65, radius),
            (depth, radius),
        ]
        self.add_lathe(center, axis, rim_prof, segs=segs, mat=back_mat, smooth=True)

    def add_wing(
        self,
        root_pos: Vec3,
        span_x: float,
        root_chord: float,
        tip_chord: float,
        root_thick: float = 0.032,
        tip_thick: float = 0.014,
        sweep_z: float = -0.10,
        dihedral_y: float = 0.02,
        side: int = 1,
        mat: Optional[str] = None,
    ) -> None:
        """Watertight swept hexagonal airfoil wing lofted from root_pos along +X (side=1) or -X (side=-1).
        root_pos is at mid-chord center of wing root. +Z is leading edge, -Z is trailing edge.
        """
        m = mat or self.current_mat
        sx = 1.0 if side >= 0 else -1.0

        def section(cx: float, cy: float, cz: float, chord: float, thick: float) -> List[Vec3]:
            hc = chord * 0.5
            ht = thick * 0.5
            return [
                (cx, cy + ht * 0.32, cz + hc),         # 0 LE upper radius
                (cx, cy + ht * 0.92, cz + hc * 0.45),  # 1 top forward crest
                (cx, cy + ht,        cz - hc * 0.05),  # 2 top mid camber
                (cx, cy + ht * 0.58, cz - hc * 0.58),  # 3 top aft taper
                (cx, cy,             cz - hc),         # 4 TE sharp edge
                (cx, cy - ht * 0.52, cz - hc * 0.58),  # 5 bot aft taper
                (cx, cy - ht * 0.84, cz - hc * 0.05),  # 6 bot mid
                (cx, cy - ht * 0.32, cz + hc),         # 7 LE lower radius
            ]

        r_pts = section(root_pos[0], root_pos[1], root_pos[2], root_chord, root_thick)
        t_pts = section(
            root_pos[0] + sx * span_x,
            root_pos[1] + dihedral_y,
            root_pos[2] + sweep_z,
            tip_chord,
            tip_thick,
        )
        n = 8
        for i in range(n):
            j = (i + 1) % n
            if sx > 0:
                self.add_flat_poly((r_pts[i], r_pts[j], t_pts[j], t_pts[i]), m)
            else:
                self.add_flat_poly((r_pts[j], r_pts[i], t_pts[i], t_pts[j]), m)

        # Caps
        rc = root_pos
        tc = (root_pos[0] + sx * span_x, root_pos[1] + dihedral_y, root_pos[2] + sweep_z)
        for i in range(n):
            j = (i + 1) % n
            if sx > 0:
                self.add_flat_poly((rc, r_pts[j], r_pts[i]), m)
                self.add_flat_poly((tc, t_pts[i], t_pts[j]), m)
            else:
                self.add_flat_poly((rc, r_pts[i], r_pts[j]), m)
                self.add_flat_poly((tc, t_pts[j], t_pts[i]), m)

    def add_fin(
        self,
        base_pos: Vec3,
        height_y: float,
        root_chord: float,
        tip_chord: float,
        thick: float = 0.018,
        sweep_z: float = -0.06,
        tilt_x_deg: float = 0.0,
        mat: Optional[str] = None,
    ) -> None:
        """Aerodynamic vertical/canted tail stabilizer fin (+Y outward, tilted around Z by tilt_x_deg)."""
        m = mat or self.current_mat

        def fin_sec(dy: float, dz: float, chord: float, th: float) -> List[Vec3]:
            hc = chord * 0.5
            ht = th * 0.5
            raw = [
                ( ht * 0.28, dy, dz + hc),
                ( ht * 0.90, dy, dz + hc * 0.42),
                ( ht,        dy, dz - hc * 0.05),
                ( ht * 0.55, dy, dz - hc * 0.58),
                ( 0.0,       dy, dz - hc),
                (-ht * 0.55, dy, dz - hc * 0.58),
                (-ht,        dy, dz - hc * 0.05),
                (-ht * 0.90, dy, dz + hc * 0.42),
                (-ht * 0.28, dy, dz + hc),
            ]
            out: List[Vec3] = []
            for p in raw:
                q = rot_z(p, tilt_x_deg) if tilt_x_deg else p
                out.append(v_add(base_pos, q))
            return out

        sgn = 1.0 if height_y >= 0 else -1.0
        r_pts = fin_sec(0.0, 0.0, root_chord, thick)
        t_pts = fin_sec(height_y, sweep_z, tip_chord, thick * 0.55)
        n = 9
        for i in range(n):
            j = (i + 1) % n
            if sgn > 0:
                self.add_flat_poly((r_pts[j], r_pts[i], t_pts[i], t_pts[j]), m)
            else:
                self.add_flat_poly((r_pts[i], r_pts[j], t_pts[j], t_pts[i]), m)
        c0 = base_pos
        c1_local = rot_z((0.0, height_y, sweep_z), tilt_x_deg) if tilt_x_deg else (0.0, height_y, sweep_z)
        c1 = v_add(base_pos, c1_local)
        for i in range(n):
            j = (i + 1) % n
            if sgn > 0:
                self.add_flat_poly((c0, r_pts[i], r_pts[j]), m)
                self.add_flat_poly((c1, t_pts[j], t_pts[i]), m)
            else:
                self.add_flat_poly((c0, r_pts[j], r_pts[i]), m)
                self.add_flat_poly((c1, t_pts[i], t_pts[j]), m)

    def add_propeller(
        self,
        center: Vec3,
        radius: float,
        blades: int = 2,
        axis_dir: float = -1.0,
        mat_hub: str = "",
        mat_blade: str = "",
    ) -> None:
        """Pusher/tractor airplane propeller spinning around Z at `center`."""
        self.add_cylinder(
            center,
            (center[0], center[1], center[2] + axis_dir * max(0.03, radius * 0.28)),
            radius * 0.16,
            0.0,
            segs=12,
            mat=mat_hub,
            cap0=True,
            cap1=False,
        )
        for i in range(blades):
            ang = i * (360.0 / blades)
            bw = radius * 0.13
            self.add_beveled_box(
                (
                    center[0] + math.cos(math.radians(ang)) * radius * 0.52,
                    center[1] + math.sin(math.radians(ang)) * radius * 0.52,
                    center[2],
                ),
                (radius * 0.92, bw, 0.012),
                0.004,
                mat=mat_blade,
                rx=14.0,
                rz=ang,
            )

    def add_rotor(
        self,
        center: Vec3,
        radius: float,
        blades: int = 2,
        mat_hub: str = "",
        mat_blade: str = "",
    ) -> None:
        """Multirotor propeller assembly spinning around Y at `center`."""
        self.add_cylinder(
            (center[0], center[1] - 0.01, center[2]),
            (center[0], center[1] + 0.022, center[2]),
            radius * 0.14,
            radius * 0.07,
            segs=10,
            mat=mat_hub,
        )
        for i in range(blades):
            ang = i * (360.0 / blades)
            px = center[0] + math.cos(math.radians(ang)) * radius * 0.50
            pz = center[2] - math.sin(math.radians(ang)) * radius * 0.50
            self.add_beveled_box(
                (px, center[1] + 0.004, pz),
                (radius * 0.96, 0.009, radius * 0.14),
                0.003,
                mat=mat_blade,
                rx=10.0,
                ry=ang,
            )

    def add_lofted_wing(
        self,
        stations: Sequence[Tuple[float, float, float, float, float]],
        side: int = 1,
        mat: Optional[str] = None,
        cap_root: bool = True,
        cap_tip: bool = True,
    ) -> None:
        """Multi-station lofted airfoil wing / blended-wing-body planform.
        stations: sequence of (abs_x, y_center, z_leading_edge, z_trailing_edge, thickness)
                  ordered from inboard root to outboard wingtip.
        Produces strictly outward CCW normals on both +X (side=1) and -X (side=-1).
        """
        m = mat or self.current_mat
        sx = 1.0 if side >= 0 else -1.0

        def make_sec(st: Tuple[float, float, float, float, float]) -> List[Vec3]:
            ax, yc, zle, zte, th = st
            x = sx * ax
            c = max(0.015, zle - zte)
            ht = max(0.004, th * 0.5)
            return [
                (x, yc + ht * 0.30, zle),                   # 0 LE upper
                (x, yc + ht * 0.94, zle - c * 0.22),        # 1 top front
                (x, yc + ht,        zle - c * 0.42),        # 2 top crest
                (x, yc + ht * 0.58, zle - c * 0.72),        # 3 top aft
                (x, yc, zte),                               # 4 TE edge
                (x, yc - ht * 0.48, zle - c * 0.72),        # 5 bot aft
                (x, yc - ht * 0.80, zle - c * 0.35),        # 6 bot mid
                (x, yc - ht * 0.30, zle),                   # 7 LE lower
            ]

        rings = [make_sec(s) for s in stations]
        n = 8
        for k in range(len(rings) - 1):
            a, b_ring = rings[k], rings[k + 1]
            for i in range(n):
                j = (i + 1) % n
                if sx > 0:
                    self.add_flat_poly((a[i], b_ring[i], b_ring[j], a[j]), m)
                else:
                    self.add_flat_poly((a[i], a[j], b_ring[j], b_ring[i]), m)

        if cap_root:
            st = stations[0]
            rc = (sx * st[0], st[1], 0.5 * (st[2] + st[3]))
            r0 = rings[0]
            for i in range(n):
                j = (i + 1) % n
                if sx > 0:
                    self.add_flat_poly((rc, r0[i], r0[j]), m)
                else:
                    self.add_flat_poly((rc, r0[j], r0[i]), m)
        if cap_tip:
            st = stations[-1]
            tc = (sx * st[0], st[1], 0.5 * (st[2] + st[3]))
            rt = rings[-1]
            for i in range(n):
                j = (i + 1) % n
                if sx > 0:
                    self.add_flat_poly((tc, rt[j], rt[i]), m)
                else:
                    self.add_flat_poly((tc, rt[i], rt[j]), m)

    def add_lofted_hull(
        self,
        stations: Sequence[Tuple[float, float, float, float, float, float]],
        mat: Optional[str] = None,
        cap_back: bool = True,
        cap_front: bool = True,
    ) -> None:
        """Watertight chined fuselage / stealth hull / V-hull loft along +Z.
        stations: sequence of (z, half_width, y_top, y_bot, y_chine, top_width_ratio)
                  ordered from aft (-Z) to fore (+Z).
        """
        m = mat or self.current_mat

        def ring8(st: Tuple[float, float, float, float, float, float]) -> List[Vec3]:
            z, hw, yt, yb, yc, tr = st
            thw = hw * tr
            bhw = hw * max(0.25, tr * 0.85)
            shoulder_y = yc + (yt - yc) * 0.62
            belly_y = yc + (yb - yc) * 0.65
            return [
                ( thw * 0.45, yt, z),           # 0 top crown left
                (-thw * 0.45, yt, z),           # 1 top crown right
                (-thw,        shoulder_y, z),   # 2 shoulder right
                (-hw,         yc, z),           # 3 chine right
                (-bhw,        belly_y, z),      # 4 lower chine right
                (-bhw * 0.45, yb, z),           # 5 keel right
                ( bhw * 0.45, yb, z),           # 6 keel left
                ( bhw,        belly_y, z),      # 7 lower chine left
                ( hw,         yc, z),           # 8 chine left
                ( thw,        shoulder_y, z),   # 9 shoulder left
            ]

        rings = [ring8(s) for s in stations]
        n = 10
        for k in range(len(rings) - 1):
            a, b_ring = rings[k], rings[k + 1]
            for i in range(n):
                j = (i + 1) % n
                self.add_flat_poly((a[i], a[j], b_ring[j], b_ring[i]), m)

        if cap_back:
            s0 = stations[0]
            c0 = (0.0, 0.5 * (s0[2] + s0[3]), s0[0])
            r0 = rings[0]
            for i in range(n):
                j = (i + 1) % n
                self.add_flat_poly((c0, r0[j], r0[i]), m)
        if cap_front:
            s1 = stations[-1]
            c1 = (0.0, 0.5 * (s1[2] + s1[3]), s1[0])
            r1 = rings[-1]
            for i in range(n):
                j = (i + 1) % n
                self.add_flat_poly((c1, r1[i], r1[j]), m)

    def add_box_tail(
        self,
        center: Vec3,
        half_span: float,
        chord: float,
        thick: float = 0.010,
        mat: Optional[str] = None,
    ) -> None:
        """UMPK / JDAM cruciform tail with signature outer box-shroud ring stabilizer."""
        cx, cy, cz = center
        hs = half_span
        # Inner + fins
        self.add_box((cx, cy, cz), (hs * 2.0, thick, chord), mat=mat)
        self.add_box((cx, cy, cz), (thick, hs * 2.0, chord), mat=mat)
        # 4 outer shroud plates forming a rectangular box-ring tail
        self.add_box((cx, cy + hs, cz), (hs * 2.0 + thick, thick, chord), mat=mat)
        self.add_box((cx, cy - hs, cz), (hs * 2.0 + thick, thick, chord), mat=mat)
        self.add_box((cx + hs, cy, cz), (thick, hs * 2.0 + thick, chord), mat=mat)
        self.add_box((cx - hs, cy, cz), (thick, hs * 2.0 + thick, chord), mat=mat)

    def add_ogive_nose(
        self,
        origin: Vec3,
        axis: Vec3,
        base_r: float,
        length: float,
        segs: int = 20,
        steps: int = 7,
        mat: Optional[str] = None,
        power: float = 0.64,
        tip_r: float = 0.0,
    ) -> None:
        """Smooth aerodynamic tangent-ogive / Haack-series nose cone along `axis`."""
        prof: List[Tuple[float, float]] = []
        for k in range(steps + 1):
            t = k / steps
            r = tip_r + (base_r - tip_r) * max(0.0, (1.0 - t)) ** power
            if k == steps and tip_r <= 1e-5:
                r = 0.0
            prof.append((t * length, r))
        self.add_lathe(origin, axis, prof, segs=segs, mat=mat, smooth=True)

    def add_exhaust_nozzle(
        self,
        center: Vec3,
        axis: Vec3,
        r_outer: float,
        r_inner: float,
        length: float,
        segs: int = 18,
        mat_outer: Optional[str] = None,
        mat_inner: Optional[str] = None,
    ) -> None:
        """Realistic converging-diverging rocket/turbofan nozzle with recessed throat."""
        w = v_norm(axis)
        p_back = v_add(center, v_scale(w, length * 0.55))
        self.add_tube(center, p_back, r_outer, r_inner, segs=segs, mat=mat_outer, inner_mat=mat_inner)
        p_cone = v_add(center, v_scale(w, length * 0.35))
        self.add_cylinder(p_cone, v_add(center, v_scale(w, -length * 0.15)), r_inner * 0.45, 0.0, segs=max(10, segs - 4), mat=mat_outer, cap1=False)

    def add_dorsal_raceway(
        self,
        z0: float,
        z1: float,
        y_surf: float,
        width: float,
        height: float,
        mat: Optional[str] = None,
        x_offset: float = 0.0,
    ) -> None:
        """Tapered longitudinal umbilical/telemetry cable raceway along a missile hull."""
        zc = 0.5 * (z0 + z1)
        length = abs(z1 - z0)
        self.add_beveled_box((x_offset, y_surf, zc), (width, height, length), min(width, height) * 0.32, mat=mat)
        self.add_tapered_prism((x_offset, y_surf, z1), (width, height), (x_offset, y_surf - height * 0.25, z1 + min(0.08, length * 0.08)), (width * 0.35, height * 0.3), mat=mat, bevel=width * 0.12)
        self.add_tapered_prism((x_offset, y_surf, z0), (width, height), (x_offset, y_surf - height * 0.25, z0 - min(0.08, length * 0.08)), (width * 0.35, height * 0.3), mat=mat, bevel=width * 0.12)

    def add_gimbal_turret(
        self,
        mount_center: Vec3,
        ball_r: float,
        mat_housing: str,
        mat_metal: str,
        mat_optic: str,
        aim_offset: Vec3 = (0.0, -0.008, 1.0),
    ) -> None:
        """Multi-axis gyro-stabilized EO/IR gimbal ball with dual recessed optical apertures."""
        mx, my, mz = mount_center
        self.add_cylinder((mx, my + ball_r * 0.55, mz), (mx, my + ball_r * 1.15, mz), ball_r * 0.68, ball_r * 0.78, segs=16, mat=mat_housing)
        self.add_sphere((mx, my, mz), ball_r, segs=18, rings=10, mat=mat_housing)
        self.add_cylinder((mx - ball_r * 1.02, my, mz), (mx + ball_r * 1.02, my, mz), ball_r * 0.28, ball_r * 0.28, segs=10, mat=mat_metal)
        aw = v_norm(aim_offset)
        lens_pos = v_add((mx, my, mz), v_scale(aw, ball_r * 0.82))
        lens_end = v_add(lens_pos, v_scale(aw, ball_r * 0.30))
        self.add_tube(lens_pos, lens_end, ball_r * 0.48, ball_r * 0.34, segs=14, mat=mat_metal, inner_mat=mat_optic)
        self.add_cylinder(lens_pos, v_add(lens_pos, v_scale(aw, ball_r * 0.22)), ball_r * 0.33, ball_r * 0.33, segs=14, mat=mat_optic)

    # ---------- Serialization ----------

    def build_obj_mtl(self) -> Tuple[str, str, dict]:
        mtl_lines = [
            f"# Modern Warfare Core - {self.title}",
            "# Generated by generate_obj_models.py (Wavefront MTL + Blender PBR extensions)",
            "",
        ]
        for m in self.materials:
            mtl_lines.append(m.to_mtl())
            mtl_lines.append("")

        obj_lines = [
            f"# Modern Warfare Core - {self.title}",
            "# Wavefront OBJ (Y-up, +Z forward, 1 unit = 1 Minecraft block)",
            "# Open directly in Blender 3.x/4.x with matching .mtl for full shading.",
        ]
        for g in self.group_order:
            if g in self.pivots:
                px, py, pz = self.pivots[g]
                obj_lines.append(f"# pivot {g} {px:.5f} {py:.5f} {pz:.5f}")
        obj_lines.append(f"mtllib {self.mtl_filename}")
        obj_lines.append("")

        for x, y, z in self.positions:
            obj_lines.append(f"v {x:.5f} {y:.5f} {z:.5f}")
        for u, v in self.uvs:
            obj_lines.append(f"vt {u:.4f} {v:.4f}")
        for nx, ny, nz in self.normals:
            obj_lines.append(f"vn {nx:.5f} {ny:.5f} {nz:.5f}")
        obj_lines.append("")

        tri_count = 0
        quad_count = 0
        for g in self.group_order:
            faces = self.groups[g]
            if not faces:
                continue
            obj_lines.append(f"o {g}")
            last_mat = None
            for f in faces:
                if f.mat != last_mat:
                    obj_lines.append(f"usemtl {f.mat}")
                    last_mat = f.mat
                tok = " ".join(f"{vi}/{ti}/{ni}" for vi, ti, ni in f.verts)
                obj_lines.append(f"f {tok}")
                if len(f.verts) == 3:
                    tri_count += 1
                elif len(f.verts) == 4:
                    quad_count += 1
                    tri_count += 2
                else:
                    tri_count += len(f.verts) - 2
            obj_lines.append("")

        stats = {
            "vertices": len(self.positions),
            "normals": len(self.normals),
            "triangles": tri_count,
            "quads": quad_count,
            "groups": [g for g in self.group_order if self.groups[g]],
        }
        return "\n".join(obj_lines), "\n".join(mtl_lines), stats


# ==============================================================================
# 1. C-RAM PHALANX CIWS (Mk 15 Block 1B)
# ==============================================================================
def build_phalanx_ciws() -> ObjBuilder:
    mats = [
        MaterialDef("ciws_white",      hex_rgb("#e4e9ee"), roughness=0.38, metalness=0.06),
        MaterialDef("ciws_white_band", hex_rgb("#b8c3ce"), roughness=0.48, metalness=0.14),
        MaterialDef("ciws_steel",      hex_rgb("#54606c"), roughness=0.50, metalness=0.56),
        MaterialDef("ciws_dark",       hex_rgb("#262d35"), roughness=0.46, metalness=0.72),
        MaterialDef("ciws_gunmetal",   hex_rgb("#1c2228"), roughness=0.28, metalness=0.90),
        MaterialDef("ciws_chrome",     hex_rgb("#cfd8e0"), roughness=0.16, metalness=0.95),
        MaterialDef("ciws_brass",      hex_rgb("#b89548"), roughness=0.36, metalness=0.78),
        MaterialDef("ciws_optic",      hex_rgb("#0d283d"), roughness=0.06, metalness=0.32),
        MaterialDef("ciws_hazard",     hex_rgb("#dfa11f"), roughness=0.45, metalness=0.12),
        MaterialDef("ciws_beacon",     hex_rgb("#2ee87a"), roughness=0.20, metalness=0.05, emissive=hex_rgb("#1fc964")),
        MaterialDef("ciws_flash",      hex_rgb("#ffd15c"), roughness=0.10, metalness=0.00, emissive=hex_rgb("#ff9b24"), opacity=0.92),
    ]
    b = ObjBuilder("C-RAM Phalanx CIWS (Mk 15 Block 1B)", "phalanx_ciws.mtl", mats)

    # --- Stationary circular pedestal base ---
    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_cylinder((0, 0.0, 0), (0, 0.08, 0), 0.56, 0.53, segs=24, mat="ciws_dark", smooth=True)
    b.add_cylinder((0, 0.08, 0), (0, 0.14, 0), 0.52, 0.44, segs=24, mat="ciws_steel", smooth=True)
    b.add_cylinder((0, 0.14, 0), (0, 0.24, 0), 0.43, 0.43, segs=24, mat="ciws_dark", smooth=True)
    # Amber caution stripe band
    b.add_cylinder((0, 0.15, 0), (0, 0.19, 0), 0.442, 0.442, segs=24, mat="ciws_hazard", smooth=True)
    # 12 chrome mounting bolts on base flange
    b.add_bolt_ring((0, 0.08, 0), (0, 1, 0), 0.49, 12, 0.022, 0.022, "ciws_chrome")
    # 4 corner gusset fins
    for i in range(4):
        ang = 45.0 + i * 90.0
        px = math.cos(math.radians(ang)) * 0.45
        pz = math.sin(math.radians(ang)) * 0.45
        b.add_box((px, 0.14, pz), (0.05, 0.11, 0.14), mat="ciws_steel", ry=-ang + 90.0)
    # Slewing bearing collar
    b.add_cylinder((0, 0.24, 0), (0, 0.30, 0), 0.46, 0.45, segs=24, mat="ciws_chrome", smooth=True)
    b.add_cylinder((0, 0.30, 0), (0, 0.33, 0), 0.47, 0.47, segs=24, mat="ciws_dark", smooth=True)

    # --- Rotating turret + iconic tall smooth white "R2-D2" Ku-band radome ---
    b.set_group("turret", (0.0, 0.0, 0.0))
    # Lower rotating barbette drum & octagonal skirt
    b.add_cylinder((0, 0.33, 0), (0, 0.48, 0), 0.46, 0.48, segs=16, mat="ciws_steel", smooth=False)
    b.add_beveled_box((0, 0.47, -0.02), (0.86, 0.16, 0.78), 0.05, mat="ciws_steel")
    # Heavy rear counterweight / servo electronics cabinet with cooling ribs
    b.add_beveled_box((0, 0.78, -0.34), (0.70, 0.56, 0.32), 0.04, mat="ciws_steel")
    b.add_beveled_box((0, 0.80, -0.50), (0.52, 0.38, 0.06), 0.015, mat="ciws_dark")
    for k in range(5):
        y = 0.65 + k * 0.072
        b.add_box((0, y, -0.535), (0.44, 0.024, 0.03), mat="ciws_white_band")
    # Twin sculpted barbette yoke arms (left & right)
    for sx in (-1.0, 1.0):
        b.add_tapered_prism(
            (sx * 0.34, 0.48, 0.02), (0.16, 0.52),
            (sx * 0.31, 1.13, -0.01), (0.13, 0.34),
            mat="ciws_steel", bevel=0.022,
        )
        # Outer white armor cheek cover
        b.add_beveled_box((sx * 0.39, 0.82, -0.01), (0.075, 0.48, 0.32), 0.02, mat="ciws_white")
        # Circular gun trunnion bearing cap + bolt ring
        b.add_cylinder((sx * 0.25, 0.88, 0.08), (sx * 0.435, 0.88, 0.08), 0.125, 0.115, segs=16, mat="ciws_dark", smooth=True)
        b.add_cylinder((sx * 0.435, 0.88, 0.08), (sx * 0.46, 0.88, 0.08), 0.082, 0.072, segs=16, mat="ciws_chrome", smooth=True)
        b.add_bolt_ring((sx * 0.435, 0.88, 0.08), (sx, 0, 0), 0.098, 6, 0.011, 0.012, "ciws_chrome")
        # Curved shoulder fairing seated cleanly under upper radome collar
        b.add_beveled_box((sx * 0.28, 1.09, -0.02), (0.16, 0.11, 0.32), 0.024, mat="ciws_white_band")

    # Upper radome mounting collar
    b.add_cylinder((0, 1.13, -0.03), (0, 1.24, -0.03), 0.415, 0.37, segs=24, mat="ciws_dark", smooth=True)
    b.add_cylinder((0, 1.24, -0.03), (0, 1.29, -0.03), 0.38, 0.38, segs=24, mat="ciws_white_band", smooth=True)

    # Iconic smooth tall white "R2-D2" Ku-band search & track radome (lathe profile!)
    radome_prof: List[Tuple[float, float]] = [
        (0.00, 0.355),
        (0.06, 0.365),
        (0.32, 0.362),
        (0.56, 0.355),
    ]
    # Smooth hemispherical dome cap (11 latitude rings)
    dome_r = 0.355
    dome_base_y = 0.56
    for k in range(1, 11):
        phi = (math.pi * 0.5) * (k / 10.0)
        y = dome_base_y + math.sin(phi) * dome_r * 1.06
        r = max(0.0, math.cos(phi) * dome_r)
        radome_prof.append((y, r))
    b.add_lathe((0, 1.29, -0.03), (0, 1, 0), radome_prof, segs=24, mat="ciws_white", smooth=True, close_bottom=True)

    # Subtle maintenance collar rings around the white radome (breaks up silhouette cleanly)
    b.add_cylinder((0, 1.56, -0.03), (0, 1.59, -0.03), 0.369, 0.369, segs=24, mat="ciws_white_band", smooth=True, cap0=False, cap1=False)
    b.add_cylinder((0, 1.82, -0.03), (0, 1.845, -0.03), 0.362, 0.362, segs=24, mat="ciws_white_band", smooth=True, cap0=False, cap1=False)
    # Forward Ku-band track radar visor seam plate (curved flush collar)
    b.add_beveled_box((0, 1.44, 0.325), (0.28, 0.22, 0.08), 0.025, mat="ciws_white_band")
    # Small side hydraulic lift ducts on radome lower skirt
    for sx in (-1.0, 1.0):
        b.add_cylinder((sx * 0.35, 1.20, -0.10), (sx * 0.35, 1.38, -0.10), 0.026, 0.026, segs=10, mat="ciws_dark")
    # Top beacon socket collar
    b.add_cylinder((0, 2.21, -0.03), (0, 2.25, -0.03), 0.075, 0.062, segs=14, mat="ciws_dark")

    # --- Emissive top strobe beacon ---
    b.set_group("beacon", (0.0, 2.25, -0.03))
    b.add_sphere((0, 2.28, -0.03), 0.052, segs=14, rings=8, mat="ciws_beacon", scale=(1.0, 1.15, 1.0))

    # --- Elevating M61A1 gun cradle + underside 20mm cylindrical drum mag ---
    b.set_group("gun_cradle", (0.0, 0.88, 0.08))
    # Armored white-and-steel gun housing sleeve
    b.add_beveled_box((0, 0.88, 0.14), (0.36, 0.34, 0.62), 0.045, mat="ciws_white")
    b.add_beveled_box((0, 0.88, -0.18), (0.31, 0.29, 0.20), 0.03, mat="ciws_dark")
    # Front tapered barrel shroud nose cone
    b.add_cylinder((0, 0.88, 0.44), (0, 0.88, 0.60), 0.155, 0.118, segs=18, mat="ciws_steel", smooth=True)
    b.add_cylinder((0, 0.88, 0.60), (0, 0.88, 0.64), 0.125, 0.125, segs=18, mat="ciws_dark", smooth=True)
    # Iconic large cylindrical underside 20mm HEIT-SD drum magazine (1,550 rds)
    drum_z0, drum_z1 = -0.18, 0.46
    b.add_cylinder((0, 0.57, drum_z0), (0, 0.57, drum_z1), 0.215, 0.215, segs=22, mat="ciws_white", smooth=True)
    # Domed front & back drum end caps
    b.add_cylinder((0, 0.57, drum_z1), (0, 0.57, drum_z1 + 0.06), 0.215, 0.145, segs=22, mat="ciws_white_band", smooth=True)
    b.add_cylinder((0, 0.57, drum_z0 - 0.05), (0, 0.57, drum_z0), 0.155, 0.215, segs=22, mat="ciws_dark", smooth=True)
    # Stiffening drum band ribs + brass feed chute
    for dz in (-0.06, 0.14, 0.34):
        b.add_cylinder((0, 0.57, dz), (0, 0.57, dz + 0.03), 0.225, 0.225, segs=22, mat="ciws_steel", smooth=True, cap0=False, cap1=False)
    b.add_beveled_box((0.12, 0.72, 0.14), (0.11, 0.22, 0.26), 0.018, mat="ciws_brass", rz=14.0)
    b.add_beveled_box((-0.12, 0.72, 0.14), (0.10, 0.22, 0.24), 0.018, mat="ciws_dark", rz=-14.0)
    # Under-barrel hydraulic recoil damper cylinders
    for sx in (-1.0, 1.0):
        b.add_cylinder((sx * 0.11, 0.78, 0.40), (sx * 0.11, 0.78, 0.62), 0.024, 0.024, segs=10, mat="ciws_chrome")

    # --- Spinning 6-barrel M61A1 Vulcan 20mm rotary Gatling ---
    b.set_group("barrels", (0.0, 0.88, 0.08))
    ring_r = 0.064
    z_start = 0.56
    z_end = 1.48
    # Central rotor drive shaft
    b.add_cylinder((0, 0.88, z_start), (0, 0.88, 1.24), 0.026, 0.022, segs=10, mat="ciws_dark")
    # 6 smooth cylindrical tapered barrels in hexagonal layout
    for i in range(6):
        ang = (2.0 * math.pi * i) / 6.0
        bx = math.cos(ang) * ring_r
        by = 0.88 + math.sin(ang) * ring_r
        b.add_cylinder((bx, by, z_start), (bx, by, 1.42), 0.022, 0.018, segs=12, mat="ciws_gunmetal", smooth=True, cap1=False)
        # Flared muzzle bore sleeve
        b.add_tube((bx, by, 1.42), (bx, by, z_end), 0.021, 0.012, segs=10, mat="ciws_chrome", inner_mat="ciws_dark")
    # 3 precision circular perforated barrel-clamp collars
    for cz, cr, cl in ((0.76, 0.098, 0.042), (1.06, 0.094, 0.040), (1.36, 0.092, 0.046)):
        b.add_cylinder((0, 0.88, cz), (0, 0.88, cz + cl), cr, cr, segs=18, mat="ciws_steel", smooth=True)
        b.add_cylinder((0, 0.88, cz - 0.006), (0, 0.88, cz + cl + 0.006), cr * 0.88, cr * 0.88, segs=18, mat="ciws_dark", smooth=True)

    # --- Block 1B Left-Side Stabilized FLIR Electro-Optical Sensor Pod ---
    b.set_group("flir_pod", (0.50, 1.02, 0.04))
    # Horizontal cantilevered mounting boom attached to turret left yoke
    b.add_cylinder((0.35, 1.02, 0.04), (0.50, 1.02, 0.04), 0.045, 0.042, segs=12, mat="ciws_steel")
    b.add_beveled_box((0.50, 1.02, 0.04), (0.14, 0.24, 0.22), 0.025, mat="ciws_white")
    # Cylindrical armored FLIR turret head + hemispherical cap
    b.add_sphere((0.57, 1.02, 0.07), 0.115, segs=16, rings=10, mat="ciws_white", scale=(0.95, 1.0, 1.15))
    # Twin front thermal / day-TV lens bezels with recessed dark sapphire optics
    b.add_tube((0.57, 1.045, 0.14), (0.57, 1.045, 0.215), 0.052, 0.039, segs=16, mat="ciws_dark", inner_mat="ciws_optic")
    b.add_cylinder((0.57, 1.045, 0.18), (0.57, 1.045, 0.20), 0.039, 0.039, segs=16, mat="ciws_optic")
    b.add_tube((0.57, 0.965, 0.14), (0.57, 0.965, 0.205), 0.032, 0.022, segs=12, mat="ciws_dark", inner_mat="ciws_optic")
    b.add_cylinder((0.57, 0.965, 0.175), (0.57, 0.965, 0.195), 0.022, 0.022, segs=12, mat="ciws_optic")

    # --- Emissive star muzzle flash ---
    b.set_group("muzzle_flash", (0.0, 0.88, 1.50))
    b.add_cylinder((0, 0.88, 1.48), (0, 0.88, 1.98), 0.11, 0.0, segs=12, mat="ciws_flash", smooth=True, cap0=True)
    for i in range(6):
        ang = i * 60.0
        fx = math.cos(math.radians(ang)) * 0.20
        fy = 0.88 + math.sin(math.radians(ang)) * 0.20
        b.add_cylinder((0, 0.88, 1.54), (fx, fy, 1.66), 0.048, 0.0, segs=6, mat="ciws_flash", smooth=False)

    return b


# ==============================================================================
# 2. MIM-104 PATRIOT PAC-3 (M903 Quad-Pack)
# ==============================================================================
def build_patriot_launcher() -> ObjBuilder:
    mats = [
        MaterialDef("pat_tan",        hex_rgb("#c2ac84"), roughness=0.72, metalness=0.06),
        MaterialDef("pat_tan_dark",   hex_rgb("#96825e"), roughness=0.76, metalness=0.12),
        MaterialDef("pat_olive_trim", hex_rgb("#4f563e"), roughness=0.68, metalness=0.16),
        MaterialDef("pat_steel",      hex_rgb("#353c43"), roughness=0.48, metalness=0.66),
        MaterialDef("pat_dark",       hex_rgb("#1f242a"), roughness=0.44, metalness=0.76),
        MaterialDef("pat_chrome",     hex_rgb("#d2dbe3"), roughness=0.16, metalness=0.95),
        MaterialDef("pat_cap",        hex_rgb("#6e563a"), roughness=0.60, metalness=0.06),
        MaterialDef("pat_missile",    hex_rgb("#e8ecef"), roughness=0.34, metalness=0.12),
        MaterialDef("pat_dish",       hex_rgb("#dadde0"), roughness=0.38, metalness=0.18),
        MaterialDef("pat_hazard",     hex_rgb("#d9a021"), roughness=0.48, metalness=0.10),
        MaterialDef("pat_beacon",     hex_rgb("#2ee87a"), roughness=0.20, metalness=0.05, emissive=hex_rgb("#1fc964")),
        MaterialDef("pat_flash",      hex_rgb("#ffb845"), roughness=0.10, metalness=0.00, emissive=hex_rgb("#ff7b14"), opacity=0.90),
    ]
    b = ObjBuilder("MIM-104 Patriot PAC-3 (M903 Launcher)", "patriot_launcher.mtl", mats)

    # --- Stationary octagonal armored base & 4 outrigger hydraulic jacks ---
    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_cylinder((0, 0.0, 0), (0, 0.11, 0), 0.72, 0.66, segs=8, mat="pat_steel", smooth=False, phase=math.pi / 8)
    b.add_cylinder((0, 0.11, 0), (0, 0.22, 0), 0.56, 0.56, segs=24, mat="pat_dark", smooth=True)
    b.add_cylinder((0, 0.22, 0), (0, 0.27, 0), 0.59, 0.59, segs=24, mat="pat_chrome", smooth=True)
    b.add_bolt_ring((0, 0.27, 0), (0, 1, 0), 0.53, 16, 0.018, 0.016, "pat_dark")
    # 4 heavy diagonal outrigger stabilizer legs with vertical hydraulic foot jacks
    for i in range(4):
        ang = 45.0 + i * 90.0
        rad = math.radians(ang)
        cx, cz = math.cos(rad), math.sin(rad)
        p_in = (cx * 0.44, 0.15, cz * 0.44)
        p_out = (cx * 0.90, 0.17, cz * 0.90)
        b.add_tapered_prism(p_in, (0.14, 0.14), p_out, (0.11, 0.11), mat="pat_tan_dark", bevel=0.02)
        # Vertical hydraulic jack cylinder + chrome screw + circular ground footpad
        b.add_cylinder((cx * 0.90, 0.12, cz * 0.90), (cx * 0.90, 0.34, cz * 0.90), 0.068, 0.068, segs=12, mat="pat_tan")
        b.add_cylinder((cx * 0.90, 0.04, cz * 0.90), (cx * 0.90, 0.13, cz * 0.90), 0.042, 0.042, segs=12, mat="pat_chrome")
        b.add_cylinder((cx * 0.90, 0.00, cz * 0.90), (cx * 0.90, 0.045, cz * 0.90), 0.135, 0.105, segs=12, mat="pat_steel")

    # --- Rotating turret turntable, LRU cabinets & trunnion cradle ---
    b.set_group("turret", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.36, 0.02), (1.18, 0.18, 1.18), 0.05, mat="pat_tan")
    b.add_beveled_box((0, 0.44, -0.02), (1.06, 0.06, 1.02), 0.025, mat="pat_tan_dark")
    # Caution stripe bumper strips front & rear
    b.add_box((0, 0.35, 0.615), (0.84, 0.055, 0.025), mat="pat_hazard")
    b.add_box((0, 0.35, -0.575), (0.84, 0.055, 0.025), mat="pat_hazard")
    # Side power-generator & electronics LRU cabinets
    for sx in (-1.0, 1.0):
        b.add_beveled_box((sx * 0.56, 0.56, 0.16), (0.20, 0.28, 0.54), 0.025, mat="pat_tan_dark")
        b.add_box((sx * 0.665, 0.56, 0.16), (0.02, 0.18, 0.38), mat="pat_olive_trim")
        # Heavy tapered rear trunnion pivot pillars
        b.add_tapered_prism(
            (sx * 0.44, 0.45, -0.28), (0.16, 0.38),
            (sx * 0.44, 0.80, -0.28), (0.13, 0.24),
            mat="pat_tan", bevel=0.02,
        )
        b.add_cylinder((sx * 0.34, 0.72, -0.28), (sx * 0.54, 0.72, -0.28), 0.078, 0.078, segs=14, mat="pat_chrome")
        # Lower hydraulic mounting clevis blocks on deck (pin at y=0.45, z=0.36)
        b.add_beveled_box((sx * 0.34, 0.45, 0.36), (0.14, 0.09, 0.13), 0.015, mat="pat_dark")
        b.add_cylinder((sx * 0.26, 0.45, 0.36), (sx * 0.42, 0.45, 0.36), 0.028, 0.028, segs=10, mat="pat_chrome")

    # --- Articulated telescoping hydraulic lift sleeves & chrome rods ---
    # Pivoted at lower deck pin (0, 0.45, 0.36); renderer aims straight at rack lug (0, 0.72, 0.36) rotated by pitch!
    b.set_group("hydraulic_sleeve", (0.0, 0.45, 0.36))
    for sx in (-1.0, 1.0):
        b.add_cylinder((sx * 0.34, 0.45, 0.36), (sx * 0.34, 0.71, 0.36), 0.054, 0.054, segs=14, mat="pat_olive_trim")
        b.add_cylinder((sx * 0.34, 0.69, 0.36), (sx * 0.34, 0.73, 0.36), 0.062, 0.062, segs=14, mat="pat_dark")

    b.set_group("hydraulic_piston", (0.0, 0.45, 0.36))
    for sx in (-1.0, 1.0):
        b.add_cylinder((sx * 0.34, 0.45, 0.36), (sx * 0.34, 0.72, 0.36), 0.032, 0.032, segs=12, mat="pat_chrome")

    # --- Spinning parabolic datalink radar mast (rear-left corner) ---
    b.set_group("radar_mast", (0.50, 0.60, -0.44))
    b.add_cylinder((0.50, 0.44, -0.44), (0.50, 1.56, -0.44), 0.044, 0.036, segs=14, mat="pat_steel")
    b.add_cylinder((0.50, 0.96, -0.44), (0.50, 1.03, -0.44), 0.056, 0.056, segs=14, mat="pat_tan_dark")
    b.add_cylinder((0.50, 1.54, -0.44), (0.50, 1.66, -0.44), 0.068, 0.062, segs=14, mat="pat_tan")
    # Smooth concave parabolic dish tilted slightly upward
    dish_axis = (0.0, 0.28, 0.96)
    dish_center = (0.50, 1.72, -0.34)
    b.add_parabolic_dish(
        dish_center, dish_axis,
        radius=0.28, depth=0.10, thickness=0.028,
        segs=20, rings=6, front_mat="pat_dish", back_mat="pat_tan_dark",
    )
    # Feed horn transceiver + tripod struts
    feed_tip = v_add(dish_center, v_scale(v_norm(dish_axis), 0.22))
    b.add_cylinder(
        v_add(dish_center, v_scale(v_norm(dish_axis), 0.17)),
        feed_tip, 0.034, 0.022, segs=12, mat="pat_dark",
    )
    du, dv, dw = basis_from_dir(dish_axis)
    for k in range(3):
        ang = math.radians(k * 120.0 + 30.0)
        rim = v_add(
            v_add(dish_center, v_scale(dw, 0.085)),
            v_add(v_scale(du, math.cos(ang) * 0.23), v_scale(dv, math.sin(ang) * 0.23)),
        )
        b.add_cylinder(rim, feed_tip, 0.009, 0.009, segs=6, mat="pat_steel")

    # --- Elevating 2x2 Quad-Pack M903 PAC-3 MSE Canister Rack ---
    # Rest pose at 0 deg (horizontal forward along +Z); renderer tilts upward ~38 deg!
    pivot_rack = (0.0, 0.72, -0.28)
    b.set_group("rack", pivot_rack)
    # Steel cradle spine & transverse locking beams
    b.add_beveled_box((0, 0.72, 0.14), (0.86, 0.11, 1.28), 0.025, mat="pat_steel")
    for bz in (-0.34, 0.14, 0.62):
        b.add_beveled_box((0, 1.12, bz), (1.06, 0.07, 0.08), 0.015, mat="pat_olive_trim")
        b.add_beveled_box((0, 0.74, bz), (1.06, 0.08, 0.08), 0.015, mat="pat_steel")
    # Underside hydraulic attachment clevis lugs aligned at (sx*0.34, 0.72, 0.36)
    for sx in (-1.0, 1.0):
        b.add_beveled_box((sx * 0.34, 0.69, 0.36), (0.11, 0.09, 0.12), 0.015, mat="pat_dark")
        b.add_cylinder((sx * 0.28, 0.68, 0.36), (sx * 0.40, 0.68, 0.36), 0.024, 0.024, segs=10, mat="pat_chrome")

    # 2x2 Quad-Pack canisters (each canister holds 4 PAC-3 MSE interceptor tubes = 16 total!)
    pod_xs = (-0.27, 0.27)
    pod_ys = (0.94, 1.32)
    pod_w, pod_h, pod_l = 0.46, 0.33, 1.88
    pod_zc = 0.18
    for px in pod_xs:
        for py in pod_ys:
            b.add_beveled_box((px, py, pod_zc), (pod_w, pod_h, pod_l), 0.032, mat="pat_tan")
            # Circumferential dark olive-drab tie-down straps
            for sz in (-0.54, -0.10, 0.34, 0.78):
                b.add_beveled_box((px, py, sz), (pod_w + 0.032, pod_h + 0.032, 0.052), 0.022, mat="pat_olive_trim")
            # Front recessed dark face plate + rear exhaust blast ring plate
            b.add_box((px, py, pod_zc + pod_l * 0.5 - 0.01), (pod_w - 0.06, pod_h - 0.06, 0.025), mat="pat_dark")
            b.add_box((px, py, pod_zc - pod_l * 0.5 + 0.01), (pod_w - 0.06, pod_h - 0.06, 0.025), mat="pat_dark")

            # Inside each pod: 2x2 internal PAC-3 MSE nose cones & rear circular blast nozzles
            for sx in (-0.105, 0.105):
                for sy in (-0.072, 0.072):
                    tx, ty = px + sx, py + sy
                    # Rear circular rocket nozzle bell
                    b.add_tube(
                        (tx, ty, pod_zc - pod_l * 0.5 - 0.055),
                        (tx, ty, pod_zc - pod_l * 0.5 + 0.01),
                        0.058, 0.042, segs=12, mat="pat_steel", inner_mat="pat_dark",
                    )
                    # Front hollow tube collar + sleek conical white PAC-3 MSE nose tucked inside
                    b.add_tube(
                        (tx, ty, pod_zc + pod_l * 0.5 - 0.02),
                        (tx, ty, pod_zc + pod_l * 0.5 + 0.022),
                        0.062, 0.050, segs=12, mat="pat_tan_dark", inner_mat="pat_dark",
                    )
                    b.add_cylinder(
                        (tx, ty, pod_zc + pod_l * 0.5 - 0.08),
                        (tx, ty, pod_zc + pod_l * 0.5 + 0.032),
                        0.044, 0.0, segs=12, mat="pat_missile", smooth=True, cap0=False,
                    )

    # --- 16 individually removable frangible front nose caps (cap_0..cap_15) ---
    cap_idx = 0
    front_z = pod_zc + pod_l * 0.5 + 0.020
    for py in reversed(pod_ys):
        for px in pod_xs:
            for sy in (0.072, -0.072):
                for sx in (-0.105, 0.105):
                    tx, ty = px + sx, py + sy
                    b.set_group(f"cap_{cap_idx}", pivot_rack)
                    b.add_cylinder((tx, ty, front_z), (tx, ty, front_z + 0.028), 0.058, 0.048, segs=12, mat="pat_cap", smooth=True)
                    cap_idx += 1

    # --- Emissive turret warning strobe beacons ---
    b.set_group("beacon", (0.0, 0.68, 0.0))
    for sx in (-0.56, 0.56):
        b.add_sphere((sx, 0.72, 0.36), 0.036, segs=10, rings=6, mat="pat_beacon")

    # --- Emissive rear backblast exhaust flash ---
    b.set_group("exhaust_flash", pivot_rack)
    bz = pod_zc - pod_l * 0.5 - 0.05
    b.add_cylinder((0, 1.13, bz), (0, 1.13, bz - 1.15), 0.34, 0.04, segs=16, mat="pat_flash", smooth=True, cap0=True)
    b.add_cylinder((0, 1.13, bz), (0, 1.13, bz - 0.62), 0.22, 0.38, segs=14, mat="pat_flash", smooth=True, cap0=False, cap1=False)

    return b


# ==============================================================================
# 3. IRIS-T SLM (8-Cell Vertical Launch System)
# ==============================================================================
def build_iris_t_launcher() -> ObjBuilder:
    mats = [
        MaterialDef("iris_olive",      hex_rgb("#516044"), roughness=0.68, metalness=0.08),
        MaterialDef("iris_olive_dark", hex_rgb("#37422e"), roughness=0.74, metalness=0.14),
        MaterialDef("iris_steel",      hex_rgb("#2e353c"), roughness=0.48, metalness=0.68),
        MaterialDef("iris_dark",       hex_rgb("#1c2126"), roughness=0.45, metalness=0.78),
        MaterialDef("iris_chrome",     hex_rgb("#d2dbe3"), roughness=0.16, metalness=0.95),
        MaterialDef("iris_blast",      hex_rgb("#52504c"), roughness=0.40, metalness=0.78),
        MaterialDef("iris_missile",    hex_rgb("#edf1f5"), roughness=0.30, metalness=0.10),
        MaterialDef("iris_seeker",     hex_rgb("#281f16"), roughness=0.06, metalness=0.34),
        MaterialDef("iris_radome",     hex_rgb("#d4dade"), roughness=0.36, metalness=0.14),
        MaterialDef("iris_yellow",     hex_rgb("#e0aa20"), roughness=0.40, metalness=0.16),
        MaterialDef("iris_beacon",     hex_rgb("#2ee87a"), roughness=0.20, metalness=0.05, emissive=hex_rgb("#1fc964")),
        MaterialDef("iris_flash",      hex_rgb("#ffc94a"), roughness=0.10, metalness=0.00, emissive=hex_rgb("#ff8a18"), opacity=0.90),
    ]
    b = ObjBuilder("IRIS-T SLM (8-Cell VLS)", "iris_t_launcher.mtl", mats)

    # --- Stationary armored sub-frame & 4 hydraulic leveling outriggers ---
    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.14, 0.04), (1.16, 0.20, 1.38), 0.045, mat="iris_olive_dark")
    b.add_beveled_box((0, 0.25, 0.24), (0.98, 0.10, 0.86), 0.025, mat="iris_olive")
    # Forward auxiliary power unit (APU) & cooling louver box
    b.add_beveled_box((0, 0.42, 0.46), (0.86, 0.28, 0.36), 0.03, mat="iris_olive")
    b.add_cylinder((0.24, 0.43, 0.64), (0.24, 0.43, 0.665), 0.10, 0.10, segs=16, mat="iris_dark")
    b.add_cylinder((-0.22, 0.56, 0.48), (-0.22, 0.64, 0.48), 0.032, 0.028, segs=10, mat="iris_steel")
    # Twin VLS rear hinge trunnion brackets
    for sx in (-0.42, 0.42):
        b.add_tapered_prism(
            (sx, 0.22, -0.44), (0.14, 0.28),
            (sx, 0.48, -0.44), (0.12, 0.18),
            mat="iris_steel", bevel=0.018,
        )
        b.add_cylinder((sx - 0.09, 0.40, -0.44), (sx + 0.09, 0.40, -0.44), 0.052, 0.052, segs=12, mat="iris_chrome")
        # Lower hydraulic erection cylinder sleeve
        b.add_cylinder((sx * 0.90, 0.26, 0.18), (sx * 0.90, 0.82, -0.10), 0.050, 0.050, segs=14, mat="iris_olive_dark")
    # 4 corner angled leveling outriggers with chrome hydraulic jacks & round footplates
    for sx in (-1.0, 1.0):
        for sz in (-1.0, 1.0):
            p_in = (sx * 0.50, 0.14, sz * 0.48)
            p_out = (sx * 0.86, 0.16, sz * 0.76)
            b.add_tapered_prism(p_in, (0.12, 0.13), p_out, (0.10, 0.10), mat="iris_olive", bevel=0.018)
            b.add_cylinder((sx * 0.86, 0.12, sz * 0.76), (sx * 0.86, 0.36, sz * 0.76), 0.058, 0.058, segs=12, mat="iris_olive_dark")
            b.add_cylinder((sx * 0.86, 0.04, sz * 0.76), (sx * 0.86, 0.12, sz * 0.76), 0.038, 0.038, segs=12, mat="iris_chrome")
            b.add_cylinder((sx * 0.86, 0.00, sz * 0.76), (sx * 0.86, 0.042, sz * 0.76), 0.125, 0.098, segs=12, mat="iris_steel")

    # --- Rear unfolding titanium exhaust blast deflector apron ---
    apron_piv = (0.0, 0.16, -0.58)
    b.set_group("blast_apron", apron_piv)
    b.add_beveled_box((0, 0.14, -0.84), (1.02, 0.06, 0.50), 0.02, mat="iris_blast", rx=-16.0)
    for rx_off in (-0.36, -0.12, 0.12, 0.36):
        b.add_box((rx_off, 0.18, -0.84), (0.045, 0.05, 0.44), mat="iris_steel", rx=-16.0)

    # --- Erecting 8-cell (2x4) vertical VLS launch pack ---
    # Rest pose is upright (deployed vertical = 0 deg rotation); renderer folds forward +88 deg when stowed!
    vls_piv = (0.0, 0.40, -0.44)
    b.set_group("vls_frame", vls_piv)
    # Outer beveled steel exoskeleton collar rings around 2 columns x 4 rows
    vls_zc = -0.34
    vls_w, vls_d = 0.90, 0.52
    vls_y0, vls_y1 = 0.36, 2.16
    vls_h = vls_y1 - vls_y0
    vls_yc = (vls_y0 + vls_y1) * 0.5
    b.add_beveled_box((0, vls_yc, vls_zc), (vls_w, vls_h, vls_d), 0.036, mat="iris_olive")
    # Structural horizontal stiffening ribs & vertical corner armor posts
    for ry in (0.44, 0.96, 1.52, 2.08):
        b.add_beveled_box((0, ry, vls_zc), (vls_w + 0.06, 0.075, vls_d + 0.06), 0.02, mat="iris_steel")
    for sx in (-0.45, 0.45):
        for sz in (-0.26, 0.26):
            b.add_cylinder((sx, vls_y0, vls_zc + sz), (sx, vls_y1, vls_zc + sz), 0.034, 0.034, segs=10, mat="iris_olive_dark")
    # Dark recessed top launch deck plate
    b.add_box((0, vls_y1 - 0.01, vls_zc), (vls_w - 0.08, 0.03, vls_d - 0.08), mat="iris_dark")
    # Twin long chrome hydraulic erection rods spanning to chassis
    for sx in (-0.38, 0.38):
        b.add_cylinder((sx, 0.78, -0.06), (sx, 1.48, -0.10), 0.032, 0.032, segs=12, mat="iris_chrome")

    # 8 cylindrical launch tube collars (4 across X x 2 deep Z) + bottom exhaust manifold bells
    cell_xs = (-0.315, -0.105, 0.105, 0.315)
    cell_zs = (vls_zc - 0.115, vls_zc + 0.115)
    for cz in cell_zs:
        for cx in cell_xs:
            b.add_tube((cx, vls_y1 - 0.16, cz), (cx, vls_y1 + 0.04, cz), 0.088, 0.073, segs=14, mat="iris_steel", inner_mat="iris_dark")
            b.add_tube((cx, vls_y0 - 0.09, cz), (cx, vls_y0 + 0.02, cz), 0.080, 0.064, segs=12, mat="iris_blast", inner_mat="iris_dark")

    # --- 8 outward-swinging hinged top blast hatches (hatch_0..hatch_7) ---
    idx = 0
    for rz_i, cz in enumerate(cell_zs):
        hinge_dir = -1.0 if rz_i == 0 else 1.0  # Back row hinges backward (-Z), front row hinges forward (+Z)
        for cx in cell_xs:
            hz = cz + hinge_dir * 0.092
            b.set_group(f"hatch_{idx}", (cx, vls_y1 + 0.045, hz))
            b.add_beveled_box((cx, vls_y1 + 0.062, cz), (0.185, 0.036, 0.185), 0.012, mat="iris_olive_dark")
            b.add_cylinder((cx - 0.07, vls_y1 + 0.048, hz), (cx + 0.07, vls_y1 + 0.048, hz), 0.016, 0.016, segs=8, mat="iris_chrome")
            idx += 1

    # --- 8 sculpted smooth ogive-nose IRIS-T missiles inside tubes (missile_0..missile_7) ---
    idx = 0
    ogive_prof: List[Tuple[float, float]] = [
        (0.00, 0.056),
        (0.22, 0.056),
        (0.28, 0.052),
        (0.34, 0.042),
        (0.39, 0.028),
        (0.42, 0.015),
    ]
    seeker_prof: List[Tuple[float, float]] = [
        (0.415, 0.016),
        (0.435, 0.010),
        (0.448, 0.000),
    ]
    for cz in cell_zs:
        for cx in cell_xs:
            b.set_group(f"missile_{idx}", vls_piv)
            m_base_y = vls_y1 - 0.24
            b.add_lathe((cx, m_base_y, cz), (0, 1, 0), ogive_prof, segs=14, mat="iris_missile", smooth=True)
            b.add_lathe((cx, m_base_y, cz), (0, 1, 0), seeker_prof, segs=12, mat="iris_seeker", smooth=True)
            # Yellow live-warhead collar band
            b.add_cylinder((cx, m_base_y + 0.18, cz), (cx, m_base_y + 0.215, cz), 0.0585, 0.0585, segs=14, mat="iris_yellow", cap0=False, cap1=False)
            # 4 cruciform low-drag strakes
            for fi in range(4):
                ang = fi * 90.0 + 45.0
                b.add_box(
                    (cx + math.cos(math.radians(ang)) * 0.055, m_base_y + 0.11, cz + math.sin(math.radians(ang)) * 0.055),
                    (0.032, 0.13, 0.008), mat="iris_steel", ry=-ang,
                )
            idx += 1

    # --- Unfolding rotating TRML-4D datalink omnidirectional mast (front deck) ---
    mast_piv = (0.0, 0.54, 0.44)
    b.set_group("datalink_mast", mast_piv)
    b.add_cylinder((0.0, 0.54, 0.44), (0.0, 1.58, 0.44), 0.036, 0.028, segs=12, mat="iris_steel")
    b.add_cylinder((0.0, 1.02, 0.44), (0.0, 1.09, 0.44), 0.048, 0.048, segs=12, mat="iris_olive")
    # Smooth pill-shaped omnidirectional datalink radome
    pill: List[Tuple[float, float]] = [(0.0, 0.0)]
    for k in range(1, 5):
        a = -math.pi * 0.5 + (math.pi * 0.5) * (k / 4.0)
        pill.append((0.08 + math.sin(a) * 0.08, math.cos(a) * 0.095))
    pill.append((0.28, 0.095))
    for k in range(1, 6):
        a = (math.pi * 0.5) * (k / 5.0)
        pill.append((0.28 + math.sin(a) * 0.09, max(0.0, math.cos(a) * 0.095)))
    b.add_lathe((0.0, 1.56, 0.44), (0, 1, 0), pill, segs=16, mat="iris_radome", smooth=True)
    # Cross VHF dipole arms
    for ang in (0.0, 90.0):
        b.add_box((0.0, 1.44, 0.44), (0.34, 0.018, 0.018), mat="iris_steel", ry=ang)

    # --- Emissive warning beacons ---
    b.set_group("beacon", (0.0, 0.58, 0.46))
    for sx in (-0.38, 0.38):
        b.add_sphere((sx, 0.59, 0.58), 0.034, segs=10, rings=6, mat="iris_beacon")

    # --- Emissive vertical VLS ignition exhaust flare ---
    b.set_group("exhaust_flash", vls_piv)
    b.add_cylinder((0, vls_y1 + 0.05, vls_zc), (0, vls_y1 + 1.12, vls_zc), 0.16, 0.02, segs=14, mat="iris_flash", smooth=True)
    b.add_cylinder((0, vls_y0 - 0.05, vls_zc - 0.06), (0, vls_y0 + 0.12, vls_zc - 0.72), 0.14, 0.28, segs=14, mat="iris_flash", smooth=True)

    return b


# ==============================================================================
# 4. NASAMS-3 (Canister Launcher Mk II — 6x AIM-120 AMRAAM)
# ==============================================================================
def build_nasams_launcher() -> ObjBuilder:
    mats = [
        MaterialDef("nas_forest",      hex_rgb("#41543d"), roughness=0.68, metalness=0.08),
        MaterialDef("nas_forest_dark", hex_rgb("#2b3828"), roughness=0.74, metalness=0.14),
        MaterialDef("nas_steel",       hex_rgb("#2c3239"), roughness=0.46, metalness=0.72),
        MaterialDef("nas_dark",        hex_rgb("#1c2026"), roughness=0.44, metalness=0.78),
        MaterialDef("nas_chrome",      hex_rgb("#d2dbe3"), roughness=0.16, metalness=0.95),
        MaterialDef("nas_missile",     hex_rgb("#dce2e7"), roughness=0.34, metalness=0.14),
        MaterialDef("nas_nose",        hex_rgb("#f4f6f8"), roughness=0.24, metalness=0.05),
        MaterialDef("nas_yellow",      hex_rgb("#e2b222"), roughness=0.40, metalness=0.16),
        MaterialDef("nas_optic",       hex_rgb("#0f3040"), roughness=0.06, metalness=0.34),
        MaterialDef("nas_beacon",      hex_rgb("#2ee87a"), roughness=0.20, metalness=0.05, emissive=hex_rgb("#1fc964")),
        MaterialDef("nas_flash",       hex_rgb("#ffba42"), roughness=0.10, metalness=0.00, emissive=hex_rgb("#ff8014"), opacity=0.90),
    ]
    b = ObjBuilder("NASAMS-3 (Canister Launcher Mk II)", "nasams_launcher.mtl", mats)

    # --- Stationary low-profile Mk II armored base & slewing ring ---
    b.set_group("base", (0.0, 0.0, 0.0))
    b.add_cylinder((0, 0.0, 0), (0, 0.10, 0), 0.70, 0.65, segs=8, mat="nas_steel", smooth=False, phase=math.pi / 8)
    b.add_cylinder((0, 0.10, 0), (0, 0.21, 0), 0.54, 0.54, segs=24, mat="nas_dark", smooth=True)
    b.add_cylinder((0, 0.21, 0), (0, 0.26, 0), 0.57, 0.57, segs=24, mat="nas_chrome", smooth=True)
    b.add_bolt_ring((0, 0.26, 0), (0, 1, 0), 0.51, 14, 0.017, 0.015, "nas_dark")
    # 4 heavy corner leveling jacks
    for sx in (-1.0, 1.0):
        for sz in (-1.0, 1.0):
            b.add_tapered_prism((sx * 0.42, 0.12, sz * 0.42), (0.12, 0.12), (sx * 0.78, 0.14, sz * 0.70), (0.095, 0.095), mat="nas_forest_dark", bevel=0.016)
            b.add_cylinder((sx * 0.78, 0.04, sz * 0.70), (sx * 0.78, 0.28, sz * 0.70), 0.046, 0.046, segs=12, mat="nas_chrome")
            b.add_cylinder((sx * 0.78, 0.00, sz * 0.70), (sx * 0.78, 0.042, sz * 0.70), 0.115, 0.092, segs=12, mat="nas_steel")

    # --- Rotating turret turntable & twin U-frame cradle arms ---
    b.set_group("turret", (0.0, 0.0, 0.0))
    b.add_beveled_box((0, 0.34, 0.02), (1.18, 0.16, 1.08), 0.045, mat="nas_forest")
    b.add_beveled_box((-0.52, 0.54, 0.18), (0.18, 0.26, 0.44), 0.02, mat="nas_forest_dark")
    for sx in (-0.48, 0.48):
        b.add_tapered_prism(
            (sx, 0.42, -0.22), (0.14, 0.34),
            (sx, 0.76, -0.22), (0.11, 0.22),
            mat="nas_steel", bevel=0.018,
        )
        b.add_cylinder((sx - 0.08, 0.68, -0.22), (sx + 0.08, 0.68, -0.22), 0.068, 0.068, segs=14, mat="nas_chrome")
        # Lower hydraulic mounting clevis blocks on deck (pin at y=0.42, z=0.36)
        b.add_beveled_box((sx * 0.76, 0.42, 0.36), (0.12, 0.08, 0.11), 0.012, mat="nas_dark")
        b.add_cylinder((sx * 0.76 - 0.06, 0.42, 0.36), (sx * 0.76 + 0.06, 0.42, 0.36), 0.024, 0.024, segs=10, mat="nas_chrome")

    # --- Articulated telescoping hydraulic lift sleeves & chrome rods ---
    b.set_group("hydraulic_sleeve", (0.0, 0.42, 0.36))
    for sx in (-0.365, 0.365):
        b.add_cylinder((sx, 0.42, 0.36), (sx, 0.66, 0.36), 0.046, 0.046, segs=12, mat="nas_steel")
        b.add_cylinder((sx, 0.64, 0.36), (sx, 0.68, 0.36), 0.054, 0.054, segs=12, mat="nas_dark")

    b.set_group("hydraulic_piston", (0.0, 0.42, 0.36))
    for sx in (-0.365, 0.365):
        b.add_cylinder((sx, 0.42, 0.36), (sx, 0.68, 0.36), 0.028, 0.028, segs=12, mat="nas_chrome")

    # --- Independent MSP-500 spherical Electro-Optical/IR sensor turret (left shoulder) ---
    eo_piv = (0.56, 0.62, 0.22)
    b.set_group("eo_turret", eo_piv)
    b.add_cylinder((0.56, 0.42, 0.22), (0.56, 0.66, 0.22), 0.095, 0.082, segs=16, mat="nas_forest_dark")
    b.add_cylinder((0.56, 0.66, 0.22), (0.56, 0.72, 0.22), 0.098, 0.098, segs=16, mat="nas_steel")
    # Gimbal yoke arms cradling the spherical EO ball
    for sx in (-0.11, 0.11):
        b.add_beveled_box((0.56 + sx, 0.84, 0.22), (0.042, 0.22, 0.11), 0.012, mat="nas_forest")
    b.add_sphere((0.56, 0.88, 0.22), 0.125, segs=18, rings=10, mat="nas_forest_dark")
    # Armored eyebrow sunshade hood
    b.add_beveled_box((0.56, 0.96, 0.29), (0.16, 0.032, 0.11), 0.01, mat="nas_steel", rx=14.0)
    # Dual front circular thermal + laser-rangefinder optics
    b.add_tube((0.515, 0.88, 0.30), (0.515, 0.88, 0.365), 0.044, 0.033, segs=14, mat="nas_dark", inner_mat="nas_optic")
    b.add_cylinder((0.515, 0.88, 0.335), (0.515, 0.88, 0.352), 0.033, 0.033, segs=14, mat="nas_optic")
    b.add_tube((0.605, 0.88, 0.30), (0.605, 0.88, 0.360), 0.034, 0.024, segs=12, mat="nas_dark", inner_mat="nas_optic")
    b.add_cylinder((0.605, 0.88, 0.332), (0.605, 0.88, 0.348), 0.024, 0.024, segs=12, mat="nas_optic")

    # --- Elevating 3x2 6-cell AIM-120 AMRAAM canister exoskeleton rack ---
    rack_piv = (0.0, 0.68, -0.22)
    b.set_group("rack", rack_piv)
    pod_xs = (-0.31, 0.0, 0.31)
    pod_ys = (0.86, 1.18)
    cw, ch, cl = 0.265, 0.255, 1.72
    czc = 0.14
    front_z = czc + cl * 0.5
    rear_z = czc - cl * 0.5

    # Heavy dark-steel open exoskeleton frame + diagonal truss braces
    for bz in (-0.56, -0.10, 0.36, 0.82):
        b.add_beveled_box((0, 0.69, bz), (1.02, 0.068, 0.072), 0.014, mat="nas_steel")
        b.add_beveled_box((0, 1.35, bz), (1.02, 0.062, 0.068), 0.014, mat="nas_steel")
        for sx in (-0.49, 0.49):
            b.add_beveled_box((sx, 1.02, bz), (0.062, 0.70, 0.068), 0.014, mat="nas_steel")
    for sx in (-0.49, 0.49):
        for sy in (0.69, 1.35):
            b.add_cylinder((sx, sy, -0.60), (sx, sy, 0.86), 0.028, 0.028, segs=10, mat="nas_steel")
        # Side diagonal truss tubes
        b.add_cylinder((sx, 0.70, -0.54), (sx, 1.34, -0.10), 0.018, 0.018, segs=8, mat="nas_steel")
        b.add_cylinder((sx, 1.34, -0.10), (sx, 0.70, 0.36), 0.018, 0.018, segs=8, mat="nas_steel")
        b.add_cylinder((sx, 0.70, 0.36), (sx, 1.34, 0.80), 0.018, 0.018, segs=8, mat="nas_steel")
    # Underside hydraulic attachment clevis lugs aligned at (sx, 0.68, 0.36)
    for sx in (-0.365, 0.365):
        b.add_beveled_box((sx, 0.66, 0.36), (0.095, 0.075, 0.10), 0.012, mat="nas_dark")
        b.add_cylinder((sx - 0.05, 0.65, 0.36), (sx + 0.05, 0.65, 0.36), 0.022, 0.022, segs=10, mat="nas_chrome")

    # 6 individual beveled forest-green AMRAAM canisters + dark interiors + rear circular nozzles
    for py in pod_ys:
        for px in pod_xs:
            b.add_beveled_box((px, py, czc), (cw, ch, cl), 0.024, mat="nas_forest")
            b.add_box((px, py, front_z - 0.012), (cw - 0.048, ch - 0.048, 0.028), mat="nas_dark")
            b.add_tube((px, py, rear_z - 0.06), (px, py, rear_z + 0.01), 0.095, 0.074, segs=14, mat="nas_steel", inner_mat="nas_dark")
            b.add_tube((px, py, front_z - 0.02), (px, py, front_z + 0.018), 0.096, 0.080, segs=14, mat="nas_forest_dark", inner_mat="nas_dark")

    # --- 6 upward-hinging front blast doors (door_0..door_5) ---
    idx = 0
    for py in reversed(pod_ys):
        for px in pod_xs:
            hinge_y = py + ch * 0.5 - 0.01
            b.set_group(f"door_{idx}", (px, hinge_y, front_z + 0.022))
            b.add_beveled_box((px, py, front_z + 0.034), (cw - 0.02, ch - 0.02, 0.030), 0.010, mat="nas_forest_dark")
            b.add_cylinder((px - 0.09, hinge_y, front_z + 0.028), (px + 0.09, hinge_y, front_z + 0.028), 0.016, 0.016, segs=8, mat="nas_chrome")
            idx += 1

    # --- 6 smooth conical AIM-120 AMRAAM missiles inside canisters (missile_0..missile_5) ---
    idx = 0
    amraam_body: List[Tuple[float, float]] = [
        (0.00, 0.058),
        (0.22, 0.058),
        (0.30, 0.050),
    ]
    amraam_radome: List[Tuple[float, float]] = [
        (0.30, 0.050),
        (0.38, 0.036),
        (0.45, 0.018),
        (0.50, 0.000),
    ]
    for py in reversed(pod_ys):
        for px in pod_xs:
            b.set_group(f"missile_{idx}", rack_piv)
            mz0 = front_z - 0.34
            b.add_lathe((px, py, mz0), (0, 0, 1), amraam_body, segs=14, mat="nas_missile", smooth=True)
            b.add_lathe((px, py, mz0), (0, 0, 1), amraam_radome, segs=14, mat="nas_nose", smooth=True)
            b.add_cylinder((px, py, mz0 + 0.19), (px, py, mz0 + 0.225), 0.060, 0.060, segs=14, mat="nas_yellow", cap0=False, cap1=False)
            for fi in range(4):
                ang = fi * 90.0 + 45.0
                b.add_box(
                    (px + math.cos(math.radians(ang)) * 0.058, py + math.sin(math.radians(ang)) * 0.058, mz0 + 0.14),
                    (0.036, 0.008, 0.11), mat="nas_steel", rz=ang,
                )
            idx += 1

    # --- Emissive warning beacon ---
    b.set_group("beacon", (0.0, 0.68, 0.0))
    b.add_sphere((-0.52, 0.69, 0.34), 0.034, segs=10, rings=6, mat="nas_beacon")

    # --- Emissive rear exhaust flash ---
    b.set_group("exhaust_flash", rack_piv)
    b.add_cylinder((0, 1.02, rear_z - 0.05), (0, 1.02, rear_z - 1.08), 0.30, 0.03, segs=16, mat="nas_flash", smooth=True)

    return b


def write_solid_white_png(path: str, size: int = 4) -> None:
    """Write a tiny valid opaque white RGBA PNG for vertex-colored OBJ rendering in Minecraft."""
    os.makedirs(os.path.dirname(path), exist_ok=True)
    raw = bytearray()
    for _ in range(size):
        raw.append(0)  # filter type None
        raw.extend(b"\xff\xff\xff\xff" * size)

    def chunk(tag: bytes, data: bytes) -> bytes:
        crc = zlib.crc32(tag + data) & 0xFFFFFFFF
        return struct.pack(">I", len(data)) + tag + data + struct.pack(">I", crc)

    ihdr = struct.pack(">IIBBBBB", size, size, 8, 6, 0, 0, 0)
    png = b"\x89PNG\r\n\x1a\n" + chunk(b"IHDR", ihdr) + chunk(b"IDAT", zlib.compress(bytes(raw), 9)) + chunk(b"IEND", b"")
    with open(path, "wb") as f:
        f.write(png)


def main() -> None:
    from obj_builders_blocks import BLOCK_BUILDERS
    from obj_builders_drones import DRONE_BUILDERS
    from obj_builders_missiles import MISSILE_BUILDERS

    out_dirs = [
        "src/main/resources/assets/modern_warfare_core/models/obj",
        "public/models",
    ]
    for d in out_dirs:
        os.makedirs(d, exist_ok=True)

    models: List[Tuple[str, callable]] = [
        ("phalanx_ciws", build_phalanx_ciws),
        ("patriot_launcher", build_patriot_launcher),
        ("iris_t_launcher", build_iris_t_launcher),
        ("nasams_launcher", build_nasams_launcher),
    ]
    models.extend(BLOCK_BUILDERS.items())
    models.extend(DRONE_BUILDERS.items())
    models.extend(MISSILE_BUILDERS.items())

    for slug, builder_fn in models:
        builder = builder_fn()
        obj_txt, mtl_txt, stats = builder.build_obj_mtl()
        for d in out_dirs:
            with open(os.path.join(d, f"{slug}.obj"), "w", encoding="utf-8", newline="\n") as f:
                f.write(obj_txt)
            with open(os.path.join(d, f"{slug}.mtl"), "w", encoding="utf-8", newline="\n") as f:
                f.write(mtl_txt)
        print(
            f"[OK] {slug}.obj: {stats['vertices']} verts, {stats['triangles']} tris "
            f"({stats['quads']} quads), {len(stats['groups'])} groups, {len(obj_txt)//1024} KB"
        )

    write_solid_white_png("src/main/resources/assets/modern_warfare_core/textures/entity/obj_white.png", 4)
    print(f"[OK] Total generated: {len(models)} OBJ/MTL models + obj_white.png")


if __name__ == "__main__":
    main()
