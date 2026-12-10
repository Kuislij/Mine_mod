"""Rebuild the original Blockbench-compatible Java models and their pixel textures."""
from pathlib import Path
import json
import argparse
import math
import random
import struct
import zlib

ASSETS = Path(__file__).resolve().parents[1] / 'src/main/resources/assets/handsonarcana'
TEXTURES = {name: 'handsonarcana:block/' + name for name in ('soapstone', 'walnut', 'brass', 'verdigris', 'meal')}


def paint(name, base, size):
    rng = random.Random(name)
    rows = bytearray()
    for y in range(size):
        rows.append(0)
        for x in range(size):
            jitter = rng.choice((-5, -2, 0, 0, 3, 5))
            if name == 'walnut':
                jitter += int(8 * math.sin(y * 2.4 + math.sin(x * 0.6 + y)))
            elif name == 'soapstone':
                jitter += 12 if (y + x // 3) % 11 == 3 else 0
            elif name == 'brass':
                jitter += (7, -3, 0, 1)[y % 4]
            rows.extend(max(0, min(255, c + jitter)) for c in base)
    def chunk(tag, data):
        return struct.pack('>I', len(data)) + tag + data + struct.pack('>I', zlib.crc32(tag + data))
    png = b'\x89PNG\r\n\x1a\n'
    png += chunk(b'IHDR', struct.pack('>IIBBBBB', size, size, 8, 2, 0, 0, 0))
    png += chunk(b'IDAT', zlib.compress(bytes(rows))) + chunk(b'IEND', b'')
    path = ASSETS / 'textures/block' / (name + '.png')
    path.parent.mkdir(parents=True, exist_ok=True)
    path.write_bytes(png)


def box(name, a, b, material, rotation=None):
    faces = {face: {'texture': '#' + material} for face in ('up', 'down', 'north', 'south', 'west', 'east')}
    element = dict(name=name, **{'from': a, 'to': b, 'faces': faces})
    if rotation:
        element['rotation'] = rotation
    return element


def rim(name, radius, width, bottom, top, material):
    # Four straight walls and four bevels, joined around a genuinely hollow interior.
    cx, cz = 7, 9
    half = round(radius * 0.4143, 3)
    pieces = []
    for side in range(8):
        theta = math.radians(side * 45)
        mx = cx - (radius - width/2) * math.sin(theta)
        mz = cz - (radius - width/2) * math.cos(theta)
        # Odd sides rotate one local cuboid about its own centre by +/-45 degrees.
        dx, dz = (half, width/2) if side % 4 != 2 else (width/2, half)
        angle = (45 if side in (1,5) else -45) if side % 2 else 0
        rotation = {'angle': angle, 'axis': 'y', 'origin': [round(mx,3), bottom, round(mz,3)]} if angle else None
        pieces.append(box(name + ' ' + str(side+1), [round(mx-dx,3),bottom,round(mz-dz,3)],
                          [round(mx+dx,3),top,round(mz+dz,3)], material, rotation))
    return pieces


def model(path, elements, parent=None):
    materials = {face['texture'][1:] for el in elements for face in el['faces'].values()}
    palette = {m: TEXTURES[m] for m in sorted(materials)}
    data = {'textures': {'particle': TEXTURES['soapstone'], **palette}, 'elements': elements}
    if parent:
        data['parent'] = parent
    file = ASSETS / 'models' / (path + '.json')
    file.parent.mkdir(parents=True, exist_ok=True)
    # Keep one cuboid per line so hand edits and Blockbench exports are easy to diff.
    header = json.dumps({k:v for k,v in data.items() if k != 'elements'}, indent=2)[:-2]
    file.write_text(header + ',\n  "elements": [\n    ' + ',\n    '.join(json.dumps(el) for el in elements) + '\n  ]\n}\n', encoding='utf-8')


def build(texture_size):
    for name, rgb in {'soapstone': (68,84,86), 'walnut': (98,64,44), 'brass': (187,143,72),
                      'verdigris': (73,145,131), 'meal': (232,224,208)}.items():
        paint(name, rgb, texture_size)
    base = [box('carved board', [0.2,0.2,0.6],[15.8,1.35,15.4], 'walnut'),
            box('raised board', [0.6,1.35,1],[15.4,1.9,15], 'walnut')]
    for x in (1.3,14.7):
        for z in (2,14):
            base.append(box('brass nail', [x-.27,1.9,z-.27],[x+.27,2.1,z+.27],'brass'))
    base += [box('foot', [3.7,1.9,5.7],[10.3,2.8,12.3],'soapstone'),
             box('foot band', [4,2.8,6],[10,3.15,12],'brass'),
             box('stem', [4.6,3.15,6.6],[9.4,4.35,11.4],'soapstone'),
             box('basin floor', [3.5,4.35,5.5],[10.5,5.3,12.5],'soapstone')]
    base += rim('lower wall',3.9,1.6,4.6,6.2,'soapstone')
    base += rim('shoulder',4.65,1.35,5.65,7.35,'soapstone')
    base += rim('applied band',4.85,1.22,6.6,7.05,'brass')
    base += rim('rolled lip',5.05,1.25,7.35,8.05,'soapstone')
    for x,z in [(7,4.13),(7,13.87),(2.13,9),(11.87,9)]:
        base.append(box('enamel stud',[x-.36,6.54,z-.36],[x+.36,7.15,z+.36],'verdigris'))
    base.append(box('tool rest',[12.3,1.9,6.3],[15,2.24,9.2],'brass'))
    model('block/alchemical_mortar',base,'minecraft:block/block')
    tool = [box('grinding head',[6.8,0,6.8],[9.2,1.55,9.2],'soapstone'),
            box('neck',[7.13,1.55,7.13],[8.87,2.6,8.87],'soapstone'),
            box('collar',[7.03,2.4,7.03],[8.97,2.95,8.97],'brass'),
            box('handle',[7.3,2.95,7.3],[8.7,6.55,8.7],'walnut'),
            box('cap',[7.12,6.55,7.12],[8.88,7.1,8.88],'brass'),
            box('inlay',[7.46,7.1,7.46],[8.54,7.35,8.54],'verdigris')]
    model('diegesis/pestle',tool)
    rng = random.Random(543)
    grains = []
    for i in range(26):
        angle = i * 2.4
        r = 2.65 * math.sqrt(i/26)
        x,z = 8+r*math.cos(angle), 8+r*math.sin(angle)
        d = rng.uniform(.25,.55)
        grains.append(box('crumb', [round(x-d,2),0,round(z-d,2)], [round(x+d,2),round(d*.8,2),round(z+d,2)],'meal'))
    model('diegesis/grains',grains)


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--texture-size', type=int, choices=(16, 32), default=32)
    build(parser.parse_args().texture_size)
