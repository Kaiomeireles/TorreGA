"""Renderiza a torre GA Vision (fundo transparente) para o app.

Uso: blender -b -P tools/blender/torre.py -- <logo.png> <saida.png> [azimute_graus]
"""
import math
import sys

import bmesh
import bpy
from mathutils import Vector

argv = sys.argv[sys.argv.index("--") + 1:]
LOGO, OUT = argv[0], argv[1]
AZ = float(argv[2]) if len(argv) > 2 else -26.0

PINK = (0.84, 0.0, 0.43, 1.0)

bpy.ops.wm.read_factory_settings(use_empty=True)
scene = bpy.context.scene


def mat(name, color, rough=0.35, metal=0.0, coat=0.0, emit=None, strength=0.0):
    m = bpy.data.materials.new(name)
    m.use_nodes = True
    b = m.node_tree.nodes["Principled BSDF"]
    b.inputs["Base Color"].default_value = color
    b.inputs["Roughness"].default_value = rough
    b.inputs["Metallic"].default_value = metal
    if "Coat Weight" in b.inputs:
        b.inputs["Coat Weight"].default_value = coat
    if emit is not None:
        b.inputs["Emission Color"].default_value = emit
        b.inputs["Emission Strength"].default_value = strength
    return m


def bevel(obj, width, segments=4):
    mod = obj.modifiers.new("bevel", "BEVEL")
    mod.width = width
    mod.segments = segments
    mod.limit_method = "ANGLE"
    bpy.ops.object.shade_smooth()


def box(name, size, loc, material, bevel_w=0.0):
    bpy.ops.mesh.primitive_cube_add(size=1, location=loc)
    o = bpy.context.active_object
    o.name = name
    o.scale = size
    bpy.ops.object.transform_apply(scale=True)
    o.data.materials.append(material)
    if bevel_w:
        bevel(o, bevel_w)
    return o


def extruded(name, pts, depth, y0, material, bevel_w):
    me = bpy.data.meshes.new(name)
    bm = bmesh.new()
    verts = [bm.verts.new((x, y0, z)) for x, z in pts]
    face = bm.faces.new(verts)
    res = bmesh.ops.extrude_face_region(bm, geom=[face])
    ext = [v for v in res["geom"] if isinstance(v, bmesh.types.BMVert)]
    bmesh.ops.translate(bm, vec=(0, depth, 0), verts=ext)
    bmesh.ops.recalc_face_normals(bm, faces=bm.faces)
    bm.to_mesh(me)
    bm.free()
    o = bpy.data.objects.new(name, me)
    scene.collection.objects.link(o)
    bpy.context.view_layer.objects.active = o
    o.select_set(True)
    o.data.materials.append(material)
    bevel(o, bevel_w)
    return o


white = mat("branco", (0.78, 0.78, 0.82, 1), rough=0.3, coat=0.3)
dark = mat("base", (0.07, 0.065, 0.08, 1), rough=0.3, metal=0.2)
pink = mat("rosa", PINK, rough=0.4, emit=PINK, strength=9.0)
glass = mat("vidro", (0.02, 0.02, 0.03, 1), rough=0.05, coat=1.0)

# base
box("base", (0.98, 0.64, 0.05), (0, 0, 0.025), dark, 0.012)
# corpo afunilado (silhueta frontal), profundidade 0.22
body_pts = [(-0.30, 0.94), (0.30, 0.94), (0.215, 0.50), (0.215, 0.05), (-0.215, 0.05), (-0.215, 0.50)]
extruded("corpo", body_pts, 0.22, -0.11, white, 0.01)
# cabeca
box("cabeca", (0.64, 0.20, 0.95), (0, 0, 1.425), white, 0.025)
# tela: moldura escura e vidro claro com degrade rosa
box("moldura", (0.54, 0.012, 0.82), (0, -0.103, 1.40), glass, 0.01)
scr = bpy.data.materials.new("tela")
scr.use_nodes = True
nt = scr.node_tree
nt.nodes.clear()
tc = nt.nodes.new("ShaderNodeTexCoord")
ramp = nt.nodes.new("ShaderNodeValToRGB")
ramp.color_ramp.elements[0].color = (1.0, 0.86, 0.93, 1)
ramp.color_ramp.elements[1].color = (0.98, 0.97, 1.0, 1)
sep = nt.nodes.new("ShaderNodeSeparateXYZ")
em = nt.nodes.new("ShaderNodeEmission")
em.inputs["Strength"].default_value = 0.9
out = nt.nodes.new("ShaderNodeOutputMaterial")
nt.links.new(tc.outputs["UV"], sep.inputs[0])
nt.links.new(sep.outputs["Y"], ramp.inputs[0])
nt.links.new(ramp.outputs[0], em.inputs["Color"])
nt.links.new(em.outputs[0], out.inputs["Surface"])
bpy.ops.mesh.primitive_plane_add(size=1, location=(0, -0.1105, 1.40))
tela = bpy.context.active_object
tela.name = "tela"
tela.rotation_euler = (math.pi / 2, 0, 0)
tela.scale = (0.50, 0.78, 1)
tela.data.materials.append(scr)
# lente da camera
bpy.ops.mesh.primitive_cylinder_add(radius=0.016, depth=0.01, location=(0, -0.104, 1.865), rotation=(math.pi / 2, 0, 0))
lens = bpy.context.active_object
lens.data.materials.append(glass)
bpy.ops.mesh.primitive_cylinder_add(radius=0.006, depth=0.012, location=(0, -0.1075, 1.865), rotation=(math.pi / 2, 0, 0))
dot = bpy.context.active_object
dot.data.materials.append(pink)
# faixa de luz rosa
box("faixa", (0.68, 0.215, 0.014), (0, 0, 0.945), pink, 0.003)
# logo no corpo
lg = bpy.data.images.load(LOGO)
lm = bpy.data.materials.new("logo")
lm.use_nodes = True
tex = lm.node_tree.nodes.new("ShaderNodeTexImage")
tex.image = lg
bs = lm.node_tree.nodes["Principled BSDF"]
bs.inputs["Roughness"].default_value = 0.5
lm.node_tree.links.new(tex.outputs["Color"], bs.inputs["Base Color"])
lm.node_tree.links.new(tex.outputs["Alpha"], bs.inputs["Alpha"])
bpy.ops.mesh.primitive_plane_add(size=1, location=(0, -0.1115, 0.74))
logo = bpy.context.active_object
logo.name = "logo"
logo.rotation_euler = (math.pi / 2, 0, 0)
logo.scale = (0.36, 0.36 * 649 / 2000, 1)
logo.data.materials.append(lm)

# chao so para sombra
bpy.ops.mesh.primitive_plane_add(size=12, location=(0, 0, 0))
floor = bpy.context.active_object
floor.is_shadow_catcher = True

# luzes
def area(name, loc, energy, size, color=(1, 1, 1)):
    d = bpy.data.lights.new(name, "AREA")
    d.energy, d.size, d.color = energy, size, color
    o = bpy.data.objects.new(name, d)
    scene.collection.objects.link(o)
    o.location = loc
    c = o.constraints.new("TRACK_TO")
    c.target = target
    c.track_axis, c.up_axis = "TRACK_NEGATIVE_Z", "UP_Y"
    return o

target = bpy.data.objects.new("alvo", None)
target.location = (0, 0, 0.95)
scene.collection.objects.link(target)
area("key", (-2.6, -3.0, 3.2), 190, 2.5)
area("fill", (3.2, -2.2, 1.6), 60, 3.0, (1.0, 0.88, 0.95))
area("rim", (1.5, 3.0, 2.6), 90, 1.5, (1.0, 0.8, 0.9))
world = bpy.data.worlds.new("w")
world.use_nodes = True
bg = world.node_tree.nodes["Background"]
bg.inputs["Color"].default_value = (0.92, 0.90, 0.96, 1)
bg.inputs["Strength"].default_value = 0.35
scene.world = world

# camera 3/4
cam = bpy.data.cameras.new("cam")
cam.lens = 50
co = bpy.data.objects.new("cam", cam)
scene.collection.objects.link(co)
r, az = 4.0, math.radians(AZ)
co.location = (r * math.sin(az), -r * math.cos(az), 1.05)
tr = co.constraints.new("TRACK_TO")
tr.target = target
tr.track_axis, tr.up_axis = "TRACK_NEGATIVE_Z", "UP_Y"
scene.camera = co

scene.render.engine = "CYCLES"
scene.cycles.samples = 64
scene.cycles.use_denoising = True
scene.render.film_transparent = True
scene.render.resolution_x, scene.render.resolution_y = 1000, 1600
scene.render.image_settings.file_format = "PNG"
scene.render.image_settings.color_mode = "RGBA"
scene.render.filepath = OUT
scene.view_settings.view_transform = "Standard"
bpy.ops.render.render(write_still=True)
