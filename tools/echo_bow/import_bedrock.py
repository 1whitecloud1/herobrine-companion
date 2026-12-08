"""Import the active echo bow assets and authoritative timing, without changing the source pack.

Usage: python tools/echo_bow/import_bedrock.py <Bedrock addon root>
"""
import hashlib
import json
from pathlib import Path
import shutil
import sys

ROOT = Path(__file__).resolve().parents[2]
SOURCE = Path(sys.argv[1]).resolve()
RP = SOURCE / 'resource_pack_5597f53e'
OUT = ROOT / 'src/main/resources/assets/herobrine_companion'
sys.path.insert(0, str(SOURCE / 'behavior_pack_463f8ec2'))
from PoemStandaloneScripts.item.keepsake.echo_archer_data import CLIPS
from PoemStandaloneScripts.item.keepsake.echo_archer import timing, window

manifest = {}
def copy(source, target):
    dest = OUT / target
    dest.parent.mkdir(parents=True, exist_ok=True)
    shutil.copyfile(RP / source, dest)
    manifest[str(target).replace('\\', '/')] = hashlib.sha256(dest.read_bytes()).hexdigest()

for name in ('echo_archer_player', 'echo_archer_viewmodel', 'echo_archer_bow', 'echo_archer_armor', 'poem_trial_echo_bow'):
    copy(f'models/entity/{name}.geo.json', f'echo_bow/geometry/{name}.geo.json')
for path in sorted((RP / 'animations/echo_archer').glob('*.json')):
    copy(path.relative_to(RP), f'echo_bow/animations/{path.name}')
copy('textures/items/poem_echo_bow.png', 'textures/item/echo_bow.png')
copy('textures/entity/echo_archer_bow.png', 'textures/item/echo_bow_3d.png')
for name in ('star_trail', 'resonance'):
    for suffix in ('vertex', 'fragment'):
        copy(f'shaders/glsl/poem_trial_echo_bow_{name}.{suffix}', f'echo_bow/source_shaders/{name}.{suffix}')
copy('shaders/glsl/poem_trial_star_rift.h', 'echo_bow/source_shaders/poem_trial_star_rift.h')
clips = []
for id, clip in sorted(CLIPS.items()):
    start, end = window(id)
    fire, duration, chain = timing(id)
    clips.append(dict(id=id, name=clip['animation'], length=clip['length'], start=start, end=end,
                      fire=fire, chain=chain, loop=clip.get('loop', False), draw=clip.get('draw', [[0, 2]])))
(OUT / 'echo_bow/clips.json').write_text(json.dumps(clips, indent=2), encoding='utf-8')
(OUT / 'echo_bow/import_manifest.json').write_text(json.dumps(manifest, indent=2), encoding='utf-8')
print(f'Imported {len(manifest)} assets and {len(clips)} authored clips.')

# Keep the actual fragment formulas. Only the engine's uniforms and GLSL entry points change.
header = (RP / 'shaders/glsl/poem_trial_star_rift.h').read_text(encoding='utf-8')
noise = header[header.index('float srHash'):header.index('float srStars')]
shader_dir = OUT / 'shaders/core'
shader_dir.mkdir(parents=True, exist_ok=True)
for kind, source in [('trail', 'star_trail'), ('wave', 'resonance')]:
    fragment = (RP / f'shaders/glsl/poem_trial_echo_bow_{source}.fragment').read_text(encoding='utf-8')
    fragment = '\n'.join(line for line in fragment.splitlines() if not line.startswith(('#include', '// __multiversion__')))
    fragment = fragment.replace('uniform highp vec4 EXTRA_ACTOR_UNIFORM1;', 'uniform vec4 EchoParams;')
    fragment = fragment.replace('uniform highp vec4 EXTRA_ACTOR_UNIFORM3;', 'uniform vec4 EchoShape;')
    fragment = fragment.replace('EXTRA_ACTOR_UNIFORM1', 'EchoParams').replace('EXTRA_ACTOR_UNIFORM3', 'EchoShape')
    fragment = fragment.replace('varying highp ', 'in ').replace('gl_FragColor', 'fragColor')
    fragment = fragment.replace('uv *', 'texCoord0 *')
    fragment = '#version 150\nin vec2 texCoord0;\nout vec4 fragColor;\n' + noise + fragment + '\n'
    varying = 'out vec4 trailPath;\nout float trailPixel;' if kind == 'trail' else 'out vec2 waveScale;'
    assignment = ('''trailPath = vec4(EchoShape.y + UV0.x * EchoShape.x,
        EchoParams.x + (1.0 - UV0.x) * EchoShape.z, UV0.y * 2.0 - 1.0, EchoExtent);
    trailPixel = pixel;''' if kind == 'trail' else 'waveScale = vec2(EchoExtent, pixel);')
    vertex = f'''#version 150
in vec3 Position;
in vec2 UV0;
uniform mat4 ModelViewMat;
uniform mat4 ProjMat;
uniform vec4 EchoParams;
uniform vec4 EchoShape;
uniform float EchoExtent;
out vec2 texCoord0;
{varying}
void main() {{
    gl_Position = ProjMat * ModelViewMat * vec4(Position, 1.0);
    texCoord0 = UV0;
    float pixel = 0.0026 * max(length(Position), 0.3) / max(EchoExtent, 0.001);
    {assignment}
}}
'''
    name = f'echo_bow_{kind}'
    (shader_dir / f'{name}.fsh').write_text(fragment, encoding='utf-8')
    (shader_dir / f'{name}.vsh').write_text(vertex, encoding='utf-8')
    uniforms = [dict(name=n, type='matrix4x4', count=16, values=[1,0,0,0,0,1,0,0,0,0,1,0,0,0,0,1]) for n in ['ModelViewMat', 'ProjMat']]
    uniforms += [dict(name=n, type='float', count=4, values=values) for n, values in [('EchoParams', [0,.5,0,2]), ('EchoShape',[1,0,0,2])]]
    uniforms += [dict(name='EchoExtent', type='float', count=1, values=[.34])]
    spec = dict(vertex=f'herobrine_companion:{name}', fragment=f'herobrine_companion:{name}', attributes=['Position','UV0'], samplers=[], uniforms=uniforms)
    (shader_dir / f'{name}.json').write_text(json.dumps(spec, indent=2), encoding='utf-8')
print('Adapted both effect shaders to Minecraft Java GLSL 150.')

# Keep the active editable model alongside the runtime assets; historical backups are not imported.
authoring = ROOT / 'art_source/echo_bow'
authoring.mkdir(parents=True, exist_ok=True)
for name in ('echo_bow.bbmodel', 'echo_bow.geo.json', 'echo_bow_64.png', 'echo_bow_icon.png', 'mount.json'):
    shutil.copyfile(SOURCE / 'art_source/echo_bow' / name, authoring / name)
print('Copied the active Blockbench authoring files.')
