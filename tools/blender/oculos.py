"""Renderiza armacoes de oculos (fundo transparente) para o carrossel da torre.

Uso: blender -b -P tools/blender/oculos.py -- <pasta_saida> [preset ...]
Sem presets, renderiza todos. Cada preset e uma funcionalidade do roadmap.
"""
import math
import os
import sys

import bmesh
import bpy
from mathutils import Vector

argv = sys.argv[sys.argv.index("--") + 1:]
OUT_DIR = argv[0]
ONLY = argv[1:]

W, H = 0.052, 0.042  # lente (m)
BRIDGE = 0.018

# ---------------------------------------------------------------- formas das lentes


def superellipse(n, w, h, count=72):
    pts = []
    for k in range(count):
        t = 2 * math.pi * k / count
        c, s = math.cos(t), math.sin(t)
        x = math.copysign(abs(c) ** (2 / n), c) * w / 2
        z = math.copysign(abs(s) ** (2 / n), s) * h / 2
        pts.append((x, z))
    return pts


def shape(style):
    """Contorno da lente DIREITA (nasal em -x, externo em +x)."""
    if style == "round":
        return superellipse(2.0, W * 0.92, W * 0.92)
    if style == "rect":
        return [(x, z * (1.06 if z > 0 else 0.96)) for x, z in superellipse(3.6, W, H * 0.98)]
    if style == "square":
        return superellipse(4.6, W * 0.96, H * 1.08)
    if style == "panto":
        return [(x, z * (0.78 if z > 0 else 1.0)) for x, z in superellipse(2.3, W * 0.96, H * 1.1)]
    if style == "aviator":
        out = []
        for x, z in superellipse(2.15, W * 1.04, H * 1.22):
            k = 1.0 + 0.16 * max(0.0, -z) / (H * 0.6)
            out.append((x * k, z * (1.0 if z > 0 else 1.05)))
        return out
    if style == "cat":
        out = []
        for x, z in superellipse(2.5, W * 1.02, H * 0.98):
            lift = 0.20 * H * max(0.0, x / (W / 2)) ** 2 * (1 if z > 0 else 0.25)
            out.append((x, z + lift))
        return out
    raise ValueError(style)


# ---------------------------------------------------------------- materiais

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene


def principled(name, base, rough=0.2, metal=0.0, trans=0.0, coat=0.0, ior=1.45):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = base
    b.inputs["Roughness"].default_value = rough
    b.inputs["Metallic"].default_value = metal
    b.inputs["IOR"].default_value = ior
    if "Transmission Weight" in b.inputs:
        b.inputs["Transmission Weight"].default_value = trans
    if "Coat Weight" in b.inputs:
        b.inputs["Coat Weight"].default_value = coat
    return m


def tortoise():
    m = principled("tortoise", (0.2, 0.08, 0.02, 1), rough=0.16, coat=0.9)
    nt = m.node_tree
    tex = nt.nodes.new("ShaderNodeTexNoise")
    tex.inputs["Scale"].default_value = 70
    tex.inputs["Detail"].default_value = 6
    coord = nt.nodes.new("ShaderNodeTexCoord")
    ramp = nt.nodes.new("ShaderNodeValToRGB")
    ramp.color_ramp.elements[0].position = 0.38
    ramp.color_ramp.elements[0].color = (0.05, 0.015, 0.005, 1)
    ramp.color_ramp.elements[1].position = 0.62
    ramp.color_ramp.elements[1].color = (0.62, 0.26, 0.05, 1)
    nt.links.new(coord.outputs["Object"], tex.inputs["Vector"])
    nt.links.new(tex.outputs["Fac"], ramp.inputs["Fac"])
    nt.links.new(ramp.outputs["Color"], nt.nodes["Principled BSDF"].inputs["Base Color"])
    return m


FRAME_MATS = {
    "tortoise": lambda: tortoise(),
    "black": lambda: principled("black", (0.012, 0.012, 0.016, 1), rough=0.12, coat=1.0),
    "pink": lambda: principled("pink", (0.72, 0.02, 0.3, 1), rough=0.14, coat=1.0),
    "navy": lambda: principled("navy", (0.02, 0.05, 0.2, 1), rough=0.12, coat=1.0),
    "gold": lambda: principled("gold", (0.7, 0.46, 0.14, 1), rough=0.3, metal=1.0),
    "silver": lambda: principled("silver", (0.42, 0.43, 0.47, 1), rough=0.3, metal=1.0),
    "rose": lambda: principled("rose", (0.62, 0.3, 0.26, 1), rough=0.3, metal=1.0),
}


def lens_material(spec):
    """Vidro com transmissao. spec: color, rough, mirror, gradient(0..1 = quanto escurece em cima)."""
    color = spec.get("color", (1, 1, 1, 1))
    if spec.get("mirror"):
        return principled("lens", color, rough=0.03, metal=1.0)
    if spec.get("gradient") is None:
        color = tuple(min(c, v) for c, v in zip(color, (0.80, 0.90, 0.96, 1)))
    m = principled("lens", color, rough=0.02, trans=1.0, ior=1.52)
    if spec.get("gradient") is not None:
        nt = m.node_tree
        out = nt.nodes["Material Output"]
        tinted = nt.nodes["Principled BSDF"]
        clear = nt.nodes.new("ShaderNodeBsdfPrincipled")
        clear.inputs["Transmission Weight"].default_value = 1.0
        clear.inputs["Roughness"].default_value = 0.02
        clear.inputs["IOR"].default_value = 1.52
        mix = nt.nodes.new("ShaderNodeMixShader")
        coord = nt.nodes.new("ShaderNodeTexCoord")
        sep = nt.nodes.new("ShaderNodeSeparateXYZ")
        rng = nt.nodes.new("ShaderNodeMapRange")
        rng.inputs["From Min"].default_value = -H * 0.5
        rng.inputs["From Max"].default_value = H * 0.5
        rng.inputs["To Min"].default_value = 1.0 - spec["gradient"]
        rng.inputs["To Max"].default_value = 1.0
        nt.links.new(coord.outputs["Object"], sep.inputs["Vector"])
        nt.links.new(sep.outputs["Z"], rng.inputs["Value"])
        nt.links.new(rng.outputs["Result"], mix.inputs["Fac"])
        nt.links.new(clear.outputs["BSDF"], mix.inputs[1])
        nt.links.new(tinted.outputs["BSDF"], mix.inputs[2])
        nt.links.new(mix.outputs["Shader"], out.inputs["Surface"])
    return m


# ---------------------------------------------------------------- geometria


def smooth(obj, bevel_w, segments=3):
    mod = obj.modifiers.new("bevel", "BEVEL")
    mod.width = bevel_w
    mod.segments = segments
    mod.limit_method = "ANGLE"
    for p in obj.data.polygons:
        p.use_smooth = True


def link(obj):
    bpy.context.collection.objects.link(obj)
    return obj


def rim_mesh(name, outline, thick, depth, material, side):
    """Anel da armacao (acetato): contorno interno + espessura, extrudado em Y."""
    n = len(outline)
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    inner, outer = [], []
    for i, (x, z) in enumerate(outline):
        px, pz = outline[(i + 1) % n]
        qx, qz = outline[(i - 1) % n]
        nx, nz = (pz - qz), -(px - qx)
        ln = math.hypot(nx, nz) or 1
        nx, nz = nx / ln, nz / ln
        if nx * x + nz * z < 0:
            nx, nz = -nx, -nz
        inner.append((x, z))
        outer.append((x + nx * thick, z + nz * thick))
    ring = []
    for y in (-depth / 2, depth / 2):
        ring.append([bm.verts.new((x, y, z)) for x, z in inner])
        ring.append([bm.verts.new((x, y, z)) for x, z in outer])
    fi, fo, bi, bo = ring
    for i in range(n):
        j = (i + 1) % n
        for quad in ((fi[i], fi[j], fo[j], fo[i]), (bi[j], bi[i], bo[i], bo[j]),
                     (fo[i], fo[j], bo[j], bo[i]), (fi[j], fi[i], bi[i], bi[j])):
            bm.faces.new(quad)
    bm.to_mesh(me)
    bm.free()
    obj = link(bpy.data.objects.new(name, me))
    obj.location = (side, 0, 0)
    obj.data.materials.append(material)
    smooth(obj, 0.0007)
    return obj


def lens_mesh(name, outline, thickness, material, side, scale=0.985):
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    front = [bm.verts.new((x * scale, -thickness / 2, z * scale)) for x, z in outline]
    back = [bm.verts.new((x * scale, thickness / 2, z * scale)) for x, z in outline]
    bm.faces.new(front[::-1])
    bm.faces.new(back)
    n = len(outline)
    for i in range(n):
        j = (i + 1) % n
        bm.faces.new((front[i], front[j], back[j], back[i]))
    bm.to_mesh(me)
    bm.free()
    obj = link(bpy.data.objects.new(name, me))
    obj.location = (side, 0, 0)
    obj.data.materials.append(material)
    smooth(obj, 0.0004, 2)
    return obj


def tube(name, pts, radius, material, flat=1.0):
    cu = bpy.data.curves.new(name, "CURVE")
    cu.dimensions = "3D"
    cu.bevel_depth = radius
    cu.bevel_resolution = 5
    cu.use_fill_caps = True
    sp = cu.splines.new("POLY" if len(pts) < 3 else "NURBS")
    sp.points.add(len(pts) - 1)
    for p, (x, y, z) in zip(sp.points, pts):
        p.co = (x, y, z, 1)
    if sp.type == "NURBS":
        sp.order_u = 4
        sp.use_endpoint_u = True
    obj = link(bpy.data.objects.new(name, cu))
    obj.data.materials.append(material)
    obj.scale = (1, 1, flat)
    return obj


def build_glasses(p):
    frame_m = FRAME_MATS[p["frame_mat"]]()
    lens_m = lens_material(p["lens"])
    outline = shape(p["style"])
    acetate = p["frame"] == "acetate"
    thick = 0.0030 if acetate else 0.0011
    depth = 0.0070 if acetate else 0.0018
    side = W / 2 + BRIDGE / 2
    for sgn in (1, -1):
        pts = [(sgn * x, z) for x, z in outline]
        if sgn < 0:
            pts = pts[::-1]
        rim_mesh(f"rim{sgn}", pts, thick, depth, frame_m, sgn * side)
        lens_mesh(f"lens{sgn}", pts, p.get("lens_thickness", 0.0028), lens_m, sgn * side)
        # haste
        xo = sgn * (side + W / 2 + thick)
        zc = H * 0.28
        tube(f"temple{sgn}", [(xo, 0.0, zc), (xo + sgn * 0.002, 0.045, zc), (xo + sgn * 0.005, 0.11, zc - 0.002),
                              (xo + sgn * 0.006, 0.145, zc - 0.022)],
             0.0030 if acetate else 0.0010, frame_m, 0.55 if acetate else 1.0)
        if p.get("pads"):
            tube(f"pad{sgn}", [(sgn * (BRIDGE / 2 - 0.001), 0.0, -0.004), (sgn * (BRIDGE / 2 - 0.004), 0.007, -0.014)],
                 0.0012, FRAME_MATS["silver"]())
    # ponte
    tube("bridge", [(-BRIDGE / 2 - 0.003, 0, H * 0.18), (-BRIDGE / 4, 0, H * 0.28), (BRIDGE / 4, 0, H * 0.28),
                    (BRIDGE / 2 + 0.003, 0, H * 0.18)], 0.0030 if acetate else 0.0011, frame_m, 0.6 if acetate else 1.0)
    # detalhes por funcionalidade
    if p.get("segment"):
        z0 = -H * 0.12
        near = [x for x, z in outline if abs(z - z0) < H * 0.07]
        for sgn in (1, -1):
            x0, x1 = (sgn * min(near), sgn * max(near))
            tube(f"seg{sgn}", [(x0 + sgn * side, -0.0018, z0), (x1 + sgn * side, -0.0018, z0)], 0.0007,
                 FRAME_MATS["silver"]())

    if p.get("map"):
        for sgn in (1, -1):
            m = bpy.data.materials.new("map")
            m.use_nodes = True
            nt = m.node_tree
            for n in list(nt.nodes):
                nt.nodes.remove(n)
            out = nt.nodes.new("ShaderNodeOutputMaterial")
            emis = nt.nodes.new("ShaderNodeEmission")
            emis.inputs["Color"].default_value = (0.9, 0.0, 0.42, 1)
            emis.inputs["Strength"].default_value = 3.0
            tr = nt.nodes.new("ShaderNodeBsdfTransparent")
            mix = nt.nodes.new("ShaderNodeMixShader")
            coord = nt.nodes.new("ShaderNodeTexCoord")
            sep = nt.nodes.new("ShaderNodeSeparateXYZ")
            rng = nt.nodes.new("ShaderNodeMapRange")
            rng.inputs["From Min"].default_value = -H * 0.5
            rng.inputs["From Max"].default_value = H * 0.2
            rng.inputs["To Min"].default_value = 0.55
            rng.inputs["To Max"].default_value = 0.0
            rng.clamp = True
            nt.links.new(coord.outputs["Object"], sep.inputs["Vector"])
            nt.links.new(sep.outputs["Z"], rng.inputs["Value"])
            nt.links.new(rng.outputs["Result"], mix.inputs["Fac"])
            nt.links.new(tr.outputs["BSDF"], mix.inputs[1])
            nt.links.new(emis.outputs["Emission"], mix.inputs[2])
            nt.links.new(mix.outputs["Shader"], out.inputs["Surface"])
            pts = [(sgn * x, z) for x, z in outline]
            if sgn < 0:
                pts = pts[::-1]
            lens_mesh(f"map{sgn}", pts, 0.0004, m, sgn * side, 0.97).location.y = -0.0018


# ---------------------------------------------------------------- cena


def setup_scene(az, elev):
    scene.render.engine = "CYCLES"
    scene.cycles.samples = int(os.environ.get("SAMPLES", 40))
    scene.render.resolution_percentage = int(os.environ.get("RES", 100))
    scene.view_settings.view_transform = "Standard"
    scene.view_settings.exposure = -0.2
    scene.cycles.use_denoising = True
    scene.render.film_transparent = True
    scene.render.resolution_x, scene.render.resolution_y = 1100, 640
    scene.render.image_settings.file_format = "PNG"
    scene.render.image_settings.color_mode = "RGBA"
    try:
        prefs = bpy.context.preferences.addons["cycles"].preferences
        prefs.compute_device_type = "METAL"
        prefs.get_devices()
        for d in prefs.devices:
            d.use = True
        scene.cycles.device = "GPU"
    except Exception:
        pass
    world = bpy.data.worlds.new("w")
    world.use_nodes = True
    nt = world.node_tree
    bg = nt.nodes["Background"]
    sky = nt.nodes.new("ShaderNodeTexSky")
    if hasattr(sky, "sun_disc"):
        sky.sun_disc = False
    nt.links.new(sky.outputs["Color"], bg.inputs["Color"])
    bg.inputs["Strength"].default_value = 0.14
    gray = nt.nodes.new("ShaderNodeBackground")
    gray.inputs["Color"].default_value = (0.55, 0.55, 0.6, 1)
    gray.inputs["Strength"].default_value = 0.85
    lp = nt.nodes.new("ShaderNodeLightPath")
    mixw = nt.nodes.new("ShaderNodeMixShader")
    out = nt.nodes["World Output"]
    nt.links.new(lp.outputs["Is Transmission Ray"], mixw.inputs["Fac"])
    nt.links.new(bg.outputs["Background"], mixw.inputs[1])
    nt.links.new(gray.outputs["Background"], mixw.inputs[2])
    nt.links.new(mixw.outputs["Shader"], out.inputs["Surface"])
    scene.world = world
    # chao so para sombra
    bpy.ops.mesh.primitive_plane_add(size=2, location=(0, 0.05, -0.034))
    floor = bpy.context.active_object
    floor.is_shadow_catcher = True
    floor.visible_transmission = False
    floor.visible_glossy = False
    for name, loc, energy, size in (("key", (-0.45, -0.5, 0.45), 15, 0.5), ("fill", (0.5, -0.45, 0.1), 5, 0.7),
                                    ("rim", (0.1, 0.55, 0.35), 12, 0.4)):
        bpy.ops.object.light_add(type="AREA", location=loc)
        li = bpy.context.active_object
        li.data.energy = energy
        li.data.size = size
        direction = Vector((0, 0.03, 0.0)) - Vector(loc)
        li.rotation_euler = direction.to_track_quat("-Z", "Y").to_euler()
    r, a, e = 0.5, math.radians(az), math.radians(elev)
    cam_loc = (r * math.sin(a) * math.cos(e), -r * math.cos(a) * math.cos(e), r * math.sin(e))
    bpy.ops.object.camera_add(location=cam_loc)
    cam = bpy.context.active_object
    cam.data.lens = 70
    target = Vector((0.0, 0.05, -0.002))
    cam.rotation_euler = (target - Vector(cam_loc)).to_track_quat("-Z", "Y").to_euler()
    scene.camera = cam


PRESETS = {
    "coloracao": dict(style="rect", frame="acetate", frame_mat="tortoise",
                      lens=dict(color=(0.11, 0.045, 0.012, 1), gradient=0.9)),
    "fotossensiveis": dict(style="square", frame="acetate", frame_mat="black",
                           lens=dict(color=(0.07, 0.075, 0.08, 1))),
    "espelhadas": dict(style="aviator", frame="metal", frame_mat="gold", pads=True,
                       lens=dict(color=(0.25, 0.55, 0.95, 1), mirror=True)),
    "antirreflexo": dict(style="panto", frame="metal", frame_mat="silver", pads=True,
                         lens=dict(color=(0.93, 1.0, 0.94, 1))),
    "polarizadas": dict(style="rect", frame="acetate", frame_mat="navy",
                        lens=dict(color=(0.2, 0.25, 0.2, 1))),
    "blended": dict(style="round", frame="metal", frame_mat="rose", pads=True,
                    lens=dict(color=(0.97, 0.97, 1.0, 1)), lens_thickness=0.0016),
    "espessuras": dict(style="square", frame="acetate", frame_mat="black", az=-48,
                       lens=dict(color=(0.95, 0.97, 1.0, 1)), lens_thickness=0.0075),
    "asfericas": dict(style="panto", frame="metal", frame_mat="gold", pads=True,
                      lens=dict(color=(0.96, 0.98, 1.0, 1))),
    "ametropias": dict(style="round", frame="acetate", frame_mat="tortoise",
                       lens=dict(color=(0.88, 0.95, 1.0, 1))),
    "bifocais": dict(style="rect", frame="acetate", frame_mat="black", segment=True,
                     lens=dict(color=(0.96, 0.98, 1.0, 1))),
    "multifocais": dict(style="panto", frame="metal", frame_mat="silver", pads=True, map=True,
                        lens=dict(color=(0.97, 0.98, 1.0, 1))),
    "ocupacionais": dict(style="square", frame="acetate", frame_mat="navy",
                         lens=dict(color=(0.78, 0.84, 1.0, 1))),
    "visagismo": dict(style="cat", frame="acetate", frame_mat="pink",
                      lens=dict(color=(0.96, 0.96, 1.0, 1))),
}

for key, preset in PRESETS.items():
    if ONLY and key not in ONLY:
        continue
    bpy.ops.wm.read_factory_settings(use_empty=True)
    scene = bpy.context.scene
    setup_scene(preset.get("az", -30), preset.get("elev", 9))
    build_glasses(preset)
    scene.render.filepath = f"{OUT_DIR}/oculos_{key}.png"
    bpy.ops.render.render(write_still=True)
    print("OK", key)
