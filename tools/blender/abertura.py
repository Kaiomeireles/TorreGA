"""Abertura da torre (video MP4, 4 s): a camera revela a torre enquanto a faixa rosa e a tela acendem.

Uso: blender -b -P tools/blender/abertura.py -- <logo.png> <saida.mp4>
Reaproveita a cena de torre.py (tudo antes da secao da camera).
"""
import math
import sys

src = open(__file__.replace("abertura.py", "torre.py")).read().split("# camera 3/4")[0]
exec(compile(src, "torre.py", "exec"))  # noqa: S102  (monta a cena: modelos, luzes, mundo)

FPS, SECONDS = 24, 4
N = FPS * SECONDS
scene.frame_start, scene.frame_end = 1, N
scene.render.fps = FPS

# fundo claro (nao transparente) e chao brilhante para reflexo
bg.inputs["Color"].default_value = (0.95, 0.90, 0.94, 1)
bg.inputs["Strength"].default_value = 0.8
floor.is_shadow_catcher = False
fm = mat("chao", (0.97, 0.95, 0.98, 1), rough=0.12, coat=0.3)
floor.data.materials.append(fm)
scene.render.film_transparent = False

# camera: comeca perto da faixa rosa, afasta e gira ate o plano 3/4 final
cam = bpy.data.cameras.new("cam")
cam.lens = 50
co = bpy.data.objects.new("cam", cam)
scene.collection.objects.link(co)
scene.camera = co
tr = co.constraints.new("TRACK_TO")
tr.target = target
tr.track_axis, tr.up_axis = "TRACK_NEGATIVE_Z", "UP_Y"


def ease(t):
    return t * t * (3 - 2 * t)


for f in range(1, N + 1):
    t = ease((f - 1) / (N - 1))
    r = 1.5 + (4.3 - 1.5) * t
    az = math.radians(-60 + (-26 + 60) * t)
    z = 0.95 + (1.1 - 0.95) * t
    co.location = (r * math.sin(az), -r * math.cos(az), z)
    co.keyframe_insert("location", frame=f)
    target.location = (0, 0, 0.95 + 0.05 * t)
    target.keyframe_insert("location", frame=f)

# a faixa rosa acende primeiro; depois a tela e o ponto da lente
pink_node = pink.node_tree.nodes["Principled BSDF"].inputs["Emission Strength"]
for frame, val in ((1, 0.0), (10, 0.0), (28, 10.0), (N, 9.0)):
    pink_node.default_value = val
    pink_node.keyframe_insert("default_value", frame=frame)
em_in = em.inputs["Strength"]
for frame, val in ((1, 0.0), (34, 0.0), (64, 0.9)):
    em_in.default_value = val
    em_in.keyframe_insert("default_value", frame=frame)

scene.render.engine = "CYCLES"
scene.cycles.samples = 24
scene.cycles.use_denoising = True
scene.render.resolution_x, scene.render.resolution_y = 720, 1280
scene.render.image_settings.media_type = "VIDEO"
scene.render.image_settings.file_format = "FFMPEG"
scene.render.ffmpeg.format = "MPEG4"
scene.render.ffmpeg.codec = "H264"
scene.render.ffmpeg.constant_rate_factor = "HIGH"
scene.render.ffmpeg.ffmpeg_preset = "GOOD"
scene.render.filepath = OUT
scene.view_settings.view_transform = "Standard"
bpy.ops.render.render(animation=True)
