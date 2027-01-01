"""Makes what 0.4.0 added: models, block states, shapes, recipes, tags and names for the turbines, the industrial engines, the mod's own shaft line
and the generators. Run it from anywhere: py tools/gen_0_4_0.py. It can be run again and again."""
import json
import math
import os
import re
import struct
import zlib

ROOT = os.path.join(os.path.dirname(os.path.abspath(__file__)), '..', 'src', 'main', 'resources')
MOD = 'create_engines_transmission'
A = os.path.join(ROOT, 'assets', MOD)
D = os.path.join(ROOT, 'data', MOD)
TURBINE_PLACES = os.path.join(ROOT, 'dev', 'enginestransmission', 'engine', 'turbine_places.txt')
SHAPES = os.path.join(ROOT, 'dev', 'enginestransmission', 'engine', 'big_engine_shapes.txt')

MATERIALS = {
    'iron': 'create:block/industrial_iron_block',
    'brass': 'create:block/brass_block',
    'axis': 'create:block/axis',
    'axis_top': 'create:block/axis_top',
    'casing': 'create:block/railway_casing',
    'gear_brass': 'create:block/brass_gearbox',
    'gear_andesite': 'create:block/gearbox',
    'red': 'minecraft:block/red_concrete',
    'blue': 'minecraft:block/blue_concrete',
    'yellow': 'minecraft:block/yellow_concrete',
    'gray': 'minecraft:block/gray_concrete',
    'gold': 'minecraft:block/gold_block',
    'netherite': 'minecraft:block/netherite_block',
    'diamond': 'minecraft:block/diamond_block',
    'paint': 'minecraft:block/cyan_terracotta',
    'magnet': 'minecraft:block/black_concrete',
    'winding': 'create_engines_transmission:block/power/winding',
}
for name in ('steel', 'cast', 'copper', 'coil', 'laminate', 'dark', 'black', 'white'):
    MATERIALS[name] = f'{MOD}:block/overhead/{name}'


def write(path, text):
    os.makedirs(os.path.dirname(path), exist_ok=True)
    with open(path, 'w', encoding='utf8', newline='\n') as f:
        f.write(text)


def dump(path, data):
    write(path, json.dumps(data, ensure_ascii=False, indent=1) + '\n')


def cuts(a, b):
    """a..b cut where the texture starts anew."""
    out = [a]
    k = math.floor(a / 16) * 16 + 16
    while k < b - 1e-6:
        if k > a + 1e-6:
            out.append(k)
        k += 16
    return out + [b]


def uv(a, base):
    return min(1.0, max(0.0, (a - base) / 16))


class Mesh:
    def __init__(self):
        self.quads = []

    def quad(self, mat, pts, uvs):
        self.quads.append((mat, pts, uvs))

    def box(self, mat, x0, y0, z0, x1, y1, z1, skip=''):
        """skip: faces that are never seen, of n s w e u d."""
        lo, hi = (x0, y0, z0), (x1, y1, z1)
        for axis, neg, pos in ((0, 'w', 'e'), (1, 'd', 'u'), (2, 'n', 's')):
            u, v = [(1, 2), (2, 0), (0, 1)][axis]
            for side, name in ((lo, neg), (hi, pos)):
                if name in skip:
                    continue
                cu, cv = cuts(lo[u], hi[u]), cuts(lo[v], hi[v])
                for a, b in zip(cu, cu[1:]):
                    for c, d in zip(cv, cv[1:]):
                        ring = [(a, c), (b, c), (b, d), (a, d)]
                        if side is lo:
                            ring.reverse()
                        pts = []
                        bu, bv = math.floor(a / 16 + 1e-6) * 16, math.floor(c / 16 + 1e-6) * 16
                        for p, q in ring:
                            w = [0, 0, 0]
                            w[axis], w[u], w[v] = side[axis], p, q
                            pts.append(tuple(w))
                        self.quad(mat, pts, [(uv(p, bu), uv(q, bv)) for p, q in ring])
        return self

    def rod(self, mat, axis, c, r, a0, a1, sides=12, caps=True, r1=None, cap=None, turn=0.5):
        """A cylinder along an axis; c is where its middle is in the two others (in the order x, y, z)."""
        r1 = r if r1 is None else r1
        others = [i for i in (0, 1, 2) if i != axis]

        def at(i, rad, a):
            t = 2 * math.pi * (i + turn) / sides
            w = [0, 0, 0]
            w[axis] = a
            w[others[0]] = c[0] + rad * math.cos(t)
            w[others[1]] = c[1] + rad * math.sin(t)
            return tuple(w)

        flip = axis == 1
        step = min(16, 2 * math.pi * max(r, r1) / sides) / 16
        cs = cuts(a0, a1)
        for a, b in zip(cs, cs[1:]):
            ra, rb = (r + (r1 - r) * (k - a0) / (a1 - a0) for k in (a, b))
            base = math.floor(a / 16 + 1e-6) * 16
            for i in range(sides):
                u0 = (i * step) % 1
                if u0 + step > 1:
                    u0 = 0
                pts = [at(i, ra, a), at(i + 1, ra, a), at(i + 1, rb, b), at(i, rb, b)]
                uvs = [(u0, uv(a, base)), (u0 + step, uv(a, base)), (u0 + step, uv(b, base)), (u0, uv(b, base))]
                if flip:
                    pts.reverse()
                    uvs.reverse()
                self.quad(mat, pts, uvs)
        if caps:
            for a, rad, front in ((a0, r, False), (a1, r1, True)):
                for i in range(0, sides - 2, 2):
                    pts = [at(k, rad, a) for k in (0, i + 1, i + 2, min(i + 3, sides))]
                    if front == flip:
                        pts.reverse()
                    uvs = [(min(1, max(0, .5 + (p[others[0]] - c[0]) / 16)), min(1, max(0, .5 + (p[others[1]] - c[1]) / 16))) for p in pts]
                    self.quad(cap or mat, pts, uvs)
        return self

    def put(self, other, f):
        """Adds another mesh moved by f."""
        for mat, pts, uvs in other.quads:
            self.quad(mat, [f(p) for p in pts], uvs)
        return self

    def save(self, name, item=None, gui=None, particle='steel', render=None):
        """block/power/x gets a model and its json. Pixels in, blocks out."""
        lines = [f'mtllib {MOD}:models/block/power/power.mtl']
        vs, ts, ns, faces = {}, {}, {}, {}
        for mat, pts, uvs in self.quads:
            n = [0, 0, 0]
            for i in range(4):
                p, q = pts[i], pts[(i + 1) % 4]
                n[0] += (p[1] - q[1]) * (p[2] + q[2])
                n[1] += (p[2] - q[2]) * (p[0] + q[0])
                n[2] += (p[0] - q[0]) * (p[1] + q[1])
            size = math.sqrt(sum(k * k for k in n))
            if size < 1e-6:
                continue
            nk = ns.setdefault('vn ' + ' '.join(f'{k / size:.4f}' for k in n), len(ns) + 1)
            f = []
            for p, t in zip(pts, uvs):
                vk = vs.setdefault('v ' + ' '.join(f'{k / 16:.5f}' for k in p), len(vs) + 1)
                tk = ts.setdefault(f'vt {t[0]:.4f} {t[1]:.4f}', len(ts) + 1)
                f.append(f'{vk}/{tk}/{nk}')
            faces.setdefault(mat, []).append('f ' + ' '.join(f))
        lines += list(vs) + list(ts) + list(ns)
        for mat, fs in faces.items():
            lines += [f'o {mat}', f'usemtl {mat}'] + fs
        write(os.path.join(A, 'models', *name.split('/')) + '.obj', '\n'.join(lines) + '\n')
        j = {
            'loader': 'neoforge:obj', 'model': f'{MOD}:models/{name}.obj', 'automatic_culling': False, 'emissive_ambient': False,
            'ambientocclusion': False, 'textures': {'particle': MATERIALS[particle]},
        }
        if render:
            j['render_type'] = render
        if gui:
            j['gui_light'] = 'side'
            j['display'] = {
                'gui': {'rotation': [30, 225, 0], 'scale': [gui] * 3},
                'ground': {'translation': [0, 3, 0], 'scale': [.35] * 3},
                'fixed': {'rotation': [0, 90, 0], 'scale': [.6] * 3},
                'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 2.5, 0], 'scale': [.4] * 3},
                'firstperson_righthand': {'rotation': [0, 45, 0], 'scale': [.45] * 3},
                'firstperson_lefthand': {'rotation': [0, 225, 0], 'scale': [.45] * 3},
            }
        dump(os.path.join(A, 'models', *name.split('/')) + '.json', j)


def scaled(mesh, k, about=(8, 8, 8), to=(8, 8, 8)):
    return Mesh().put(mesh, lambda p: tuple((p[i] - about[i]) * k + to[i] for i in range(3)))


# ---------------------------------------------------------------- the shaft line

def shaft(z0=0, z1=16):
    """Just like the shaft of Create, with its textures: on them the shaft is the strip from 6 to 10."""
    m = Mesh()
    for mat, pts, uvs in Mesh().box('axis', 6, 6, z0, 10, 10, z1).quads:
        if len({p[2] for p in pts}) == 1:
            m.quad('axis_top', pts, [(p[0] / 16, p[1] / 16) for p in pts])
        else:
            side = 1 if len({p[0] for p in pts}) == 1 else 0
            m.quad(mat, pts, [(p[side] / 16, p[2] / 16) for p in pts])
    return m


# Where the first, the second... of eight goes around the shaft: always opposite to the one before, so that it stays balanced.
PLACES = (0, 4, 2, 6, 1, 5, 3, 7)
GRADE = {1: 'steel', 2: 'copper', 3: 'brass'}


def magnet(mk, y=7):
    """A flat bar as long as the block, 3 pixels wide and 2 thick, with as many stripes as its grade."""
    m = Mesh().box('magnet', 6.5, y, 0, 9.5, y + 2, 16)
    for i in range(mk):
        z = 8 + (i - (mk - 1) / 2) * 1.8
        m.box(GRADE[mk], 6.45, y + .2, z - .45, 9.55, y + 2.06, z + .45, 'd')
    return m


def posts(m, mat):
    """What holds one plate: two short posts out of the shaft, each with a foot under the plate."""
    for z in (2.6, 12.2):
        m.box(mat, 7.4, 9.5, z, 8.6, 11.4, z + 1.2, 'ud').box(mat, 6.8, 11.4, z - .4, 9.2, 11.75, z + 1.6, 'u')
    return m


def around(one, count):
    m = Mesh()
    for i in PLACES[:count]:
        t = 2 * math.pi * i / 8
        m.put(one, lambda p: (8 + (p[0] - 8) * math.cos(t) - (p[1] - 8) * math.sin(t), 8 + (p[0] - 8) * math.sin(t) + (p[1] - 8) * math.cos(t), p[2]))
    return m


def rotor(mk, count):
    return around(posts(magnet(mk, 11.75), GRADE[mk]), count)


def winding_texture():
    """Copper wires side by side, each two pixels wide: a light one and its shadow, a bit uneven along the way."""
    rows = b''
    for y in range(16):
        rows += b'\0'
        for x in range(16):
            k = (1.0 if x % 2 == 0 else .66) * (1 + .05 * ((x // 2 * 7 + y * 3) % 5 - 2) / 2)
            rows += bytes(min(255, round(c * k)) for c in (206, 116, 78)) + b'\xff'
    png('block/power/winding', rows)


def engine_plates():
    """What the engines are covered with, 32 x 32: brass and a plain bit of it, andesite, dark steel. The models take fixed parts of it."""
    img = [[(60, 62, 68)] * 32 for _ in range(32)]

    def plate(x0, y0, x1, y1, base, ribs):
        for y in range(y0, y1):
            for x in range(x0, x1):
                edge = min(x - x0, x1 - 1 - x, y - y0, y1 - 1 - y)
                k = 1 + .05 * ((x * 5 + y * 3 + x * y) % 4 - 1.5) / 1.5
                if edge == 0:
                    k *= 1.16 if y == y0 or x == x0 else .72
                elif edge == 2 and ribs:
                    k *= .7
                elif edge > 3 and ribs:
                    k *= 1.12 if (y - y0) % 3 == 1 else .92
                elif edge == 1 and (x - x0 == 1 or x1 - 2 == x) and (y - y0 == 1 or y1 - 2 == y):
                    k *= .6
                img[y][x] = tuple(min(255, round(c * k)) for c in base)

    plate(1, 1, 15, 15, (222, 172, 84), False)
    plate(17, 1, 31, 11, (242, 192, 104), True)
    plate(1, 17, 7, 23, (41, 45, 50), False)
    plate(13, 17, 31, 31, (54, 57, 64), True)
    png('block/engine_plates', b''.join(b'\0' + b''.join(bytes(c) + b'\xff' for c in row) for row in img), 32)


def png(name, rows, wide=16):
    """RGBA, a zero before every row."""
    chunk = lambda kind, d: struct.pack('>I', len(d)) + kind + d + struct.pack('>I', zlib.crc32(kind + d))
    p = os.path.join(A, 'textures', *name.split('/')) + '.png'
    os.makedirs(os.path.dirname(p), exist_ok=True)
    with open(p, 'wb') as f:
        f.write(b'\x89PNG\r\n\x1a\n' + chunk(b'IHDR', struct.pack('>IIBBBBB', wide, len(rows) // (wide * 4 + 1), 8, 6, 0, 0, 0)) + chunk(b'IDAT', zlib.compress(rows, 9)) + chunk(b'IEND', b''))


LAYER = 1.05
LEAN = .78


def upright(length):
    """A shaft of Create that stands."""
    return Mesh().put(shaft(), lambda p: (p[0], 8 - (p[2] - 8) * length / 16, p[1]))


def tilted(mesh, side):
    """What stands leans by 45 degrees: right = between the ways x and y go, left = across."""
    t = math.radians(-45 if side == 'right' else 45)
    return Mesh().put(mesh, lambda p: (8 + (p[0] - 8) * math.cos(t) - (p[1] - 8) * math.sin(t), 8 + (p[0] - 8) * math.sin(t) + (p[1] - 8) * math.cos(t), p[2]))


def lean_way(axis, second, back):
    """Which of the two models and which turn of it leans so. The same numbers as StatorCoilBlock.looks: next axis plus or minus the one after."""
    i = 'xyz'.index(axis)
    along = [0, 0, 0]
    along[i] = -1 if back else 1
    looks = [0, 0, 0]
    looks[(i + 1) % 3] = 1
    looks[(i + 2) % 3] = -1 if second else 1

    def turned(v, x, y):
        """As Minecraft turns a model of a block state."""
        a, b = math.radians(-x), math.radians(-y)
        px, py, pz = v
        py, pz = py * math.cos(a) - pz * math.sin(a), py * math.sin(a) + pz * math.cos(a)
        px, pz = px * math.cos(b) + pz * math.sin(b), -px * math.sin(b) + pz * math.cos(b)
        return [round(px), round(py), round(pz)]

    for x in (0, 90, 180, 270):
        for y in (0, 90, 180, 270):
            for side, way in (('right', (1, 1, 0)), ('left', (1, -1, 0))):
                w = turned(way, x, y)
                if turned((0, 0, 1), x, y) == along and w in (looks, [-k for k in looks]):
                    return side, {'x': x, 'y': y}


def coil(part, wires, lean=False):
    """A block of a coil: it goes along z, its shaft stands upright. An end begins with the shaft in the middle and goes on to the south.
    One that is to lean is a bit lower and its shaft longer: so it keeps clear of the straight ones beside it and reaches to its corners."""
    m = Mesh()
    k = LEAN if lean else 1
    up = lambda y: 8 + (y - 8) * k
    z0 = 8 if part == 'end' else 0
    m.box('dark', 5, up(1.6), z0, 11, up(14.4), 16, 'ns')
    if part == 'end':
        m.rod('dark', 1, (8, 8), 3 / math.cos(math.pi / 12), up(1.6), up(14.4), 12)
        m.put(upright(18 if lean else 16), lambda p: p)
    for i in range(wires):
        r0, r1 = 3 + LAYER * (i // 2), 3 + LAYER * (i // 2 + 1)
        y0, y1 = map(up, ((2.1, 7.9), (8.1, 13.9))[i % 2])
        # The way around: down one side to the shaft, around it, and back. x and z, and how far it is along the wire.
        turn = [(math.cos(math.pi * k / 8), -math.sin(math.pi * k / 8)) for k in range(9)] if part == 'end' else [(1, 0)]
        legs = [((1, 0, 16), (1, 0, z0))]
        legs += [((a[0], a[1], 8), (b[0], b[1], 8)) for a, b in zip(turn, turn[1:])]
        legs += [((-1, 0, z0), (-1, 0, 16))]
        for a, b in legs:
            at = lambda k, r: (8 + k[0] * r, k[2] + k[1] * r)
            (ax, az), (bx, bz), (cx, cz), (dx, dz) = at(a, r1), at(b, r1), at(b, r0), at(a, r0)
            long = min(1, math.dist((ax, az), (bx, bz)) / 16)
            m.quad('winding', [(ax, y0, az), (bx, y0, bz), (bx, y1, bz), (ax, y1, az)], [(y0 / 16, 0), (y0 / 16, long), (y1 / 16, long), (y1 / 16, 0)])
            edge = (i // 2 % 2) / 8
            m.quad('winding', [(ax, y1, az), (bx, y1, bz), (cx, y1, cz), (dx, y1, dz)], [(edge + .01, 0), (edge + .01, long), (edge + .1, long), (edge + .1, 0)])
            m.quad('winding', [(dx, y0, dz), (cx, y0, cz), (bx, y0, bz), (ax, y0, az)], [(edge + .1, 0), (edge + .1, long), (edge + .01, long), (edge + .01, 0)])
    return m


def studs(m, y0, x0, x1):
    for x, mat in ((x0, 'red'), (x1, 'black')):
        m.rod(mat, 1, (x, 8), 1.6, y0, y0 + .7, 8).rod('copper', 1, (x, 8), .8, y0 + .7, 16, 8)
    return m


def generator(mk):
    m = Mesh()
    m.box('cast', 1, 0, 2, 15, 1.5, 14)
    m.rod('paint', 2, (8, 7.6), 6.1, 2, 14, 16)
    for i in range(5):
        z = 3.6 + 2.2 * i - .4
        m.rod('dark', 2, (8, 7.6), 6.7, z, z + .8, 16)
    m.rod('steel', 2, (8, 7.6), 6.5, .8, 2, 16).rod('steel', 2, (8, 7.6), 6.5, 14, 15.2, 16)
    m.rod('cast', 2, (8, 8), 3.6, .2, .8, 12).rod('cast', 2, (8, 8), 3.6, 15.2, 15.8, 12)
    m.box('gray', 3, 13, 5, 13, 14.6, 11)
    # One brass stripe for every step of the magnet.
    for i in range(mk):
        m.box('brass', 14.2, 4 + 2.4 * i, 5, 14.9, 5.4 + 2.4 * i, 11).box('brass', 1.1, 4 + 2.4 * i, 5, 1.8, 5.4 + 2.4 * i, 11)
    return studs(m, 14.6, 5, 11)


def magnetizer():
    """The antenna that hangs where a mixer has its whisk, and two small studs on top. The casing is that of the mixer itself."""
    m = Mesh()
    m.rod('brass', 1, (8, 8), 2.6, .4, 2, 12).rod('dark', 1, (8, 8), 1.8, -.8, .4, 12).rod('steel', 1, (8, 8), .8, -12, -.8, 8)
    for y, half in ((-3, 6.2), (-6, 4.7), (-9, 3.2)):
        for flat in (False, True):
            turned = (lambda p: (p[2], p[1], p[0])) if flat else (lambda p: p)
            bar = Mesh().box('copper', 8 - half, y - .35, 7.65, 8 + half, y + .35, 8.35)
            for x in (8 - half - .3, 8 + half - .7):
                bar.box('brass', x, y - .5, 7.5, x + 1, y + .5, 8.5)
            for mat, pts, uvs in bar.quads:
                q = [turned(p) for p in pts]
                # Swapping two axes turns a face inside out.
                m.quad(mat, q[::-1] if flat else q, uvs[::-1] if flat else uvs)
        m.rod('dark', 1, (8, 8), 1.2, y - .8, y + .8, 8)
    for x in (3.5, 12.5):
        m.rod('dark', 1, (x, 8), 1.2, 16, 16.4, 8).rod('copper', 1, (x, 8), .6, 16.4, 17, 8)
    return m


def magnetizer_models():
    glow = {'block_light': 15, 'sky_light': 15, 'ambient_occlusion': False}
    side = {'texture': '#energy', 'uv': [3, 6, 13, 10]}
    ball = {'texture': '#energy', 'uv': [6, 6, 9, 9]}
    dump(os.path.join(A, 'models', 'block', 'power', 'magnetizer_energy.json'), {
        'ambientocclusion': False, 'textures': {'energy': f'{MOD}:block/power/energy', 'particle': f'{MOD}:block/power/energy'}, 'elements': [
            {'from': [3, 6, 3], 'to': [13, 10, 13], 'shade': False, 'neoforge_data': glow, 'faces': {k: side for k in ('north', 'south', 'west', 'east')}},
            {'from': [6.5, -14.6, 6.5], 'to': [9.5, -11.6, 9.5], 'shade': False, 'neoforge_data': glow,
             'faces': {k: ball for k in ('north', 'south', 'west', 'east', 'up', 'down')}}]})
    whole = {
        'loader': 'neoforge:composite', 'ambientocclusion': False, 'textures': {'particle': 'create:block/mixer_base_side'},
        'children': {
            # Named, not copied: it looks as the mixer does with any resource pack.
            'casing': {'parent': 'create:block/mechanical_mixer/block', 'render_type': 'minecraft:cutout_mipped'},
            'energy': {'parent': f'{MOD}:block/power/magnetizer_energy'},
            'antenna': {'parent': f'{MOD}:block/power/magnetizer_antenna'}}}
    dump(os.path.join(A, 'models', 'block', 'power', 'impulse_magnetizer.json'), whole)
    dump(os.path.join(A, 'models', 'item', 'impulse_magnetizer.json'), {**whole, 'gui_light': 'side', 'display': {
        'gui': {'rotation': [30, 225, 0], 'translation': [0, 2.7, 0], 'scale': [.48] * 3},
        'ground': {'translation': [0, 4, 0], 'scale': [.25] * 3},
        'fixed': {'translation': [0, 3, 0], 'scale': [.45] * 3},
        'thirdperson_righthand': {'rotation': [75, 45, 0], 'translation': [0, 3.5, 0], 'scale': [.3] * 3},
        'firstperson_righthand': {'rotation': [0, 45, 0], 'translation': [0, 3, 0], 'scale': [.35] * 3},
        'firstperson_lefthand': {'rotation': [0, 225, 0], 'translation': [0, 3, 0], 'scale': [.35] * 3}}})

    def spark(x, y, f):
        t = 2 * math.pi * f / FRAMES
        near = min(abs(y - 7.5 - 1.5 * math.sin(2 * math.pi * x * 3 / 16 + t) - .7 * math.sin(2 * math.pi * x * 5 / 16 - 2 * t)),
                   abs(y - 7.5 + 1.6 * math.sin(2 * math.pi * x * 2 / 16 - t) - .6 * math.sin(2 * math.pi * x * 7 / 16 + t)) + .25)
        return (236, 253, 255) if near < .45 else (126, 220, 255) if near < .95 else (48, 134, 232) if near < 1.8 else (26, 66, 158)

    paint('block/power/energy', spark, FRAMES)


FRAMES = 8
METALS = {'iron': (222, 222, 222), 'gold': (252, 208, 72), 'copper': (226, 122, 82), 'netherite': (82, 72, 78), 'diamond': (98, 230, 218)}
IRON_GOLD = ('iron', 'gold', 'copper')
NETHERITE_DIAMOND = ('netherite', 'gold', 'diamond')
# From where to where an ingot goes in every row of its picture, the outline of the ingots of the game.
INGOT = {2: (10, 11), 3: (7, 12), 4: (4, 13), 5: (1, 14), 6: (0, 15), 7: (0, 15), 8: (0, 15), 9: (0, 15), 10: (0, 14), 11: (1, 12), 12: (2, 9), 13: (3, 6)}


def paint(name, at, frames=1):
    """at: the colour at x, y in a frame, or None."""
    rows = b''
    for f in range(frames):
        for y in range(16):
            rows += b'\0'
            for x in range(16):
                c = at(x, y, f)
                rows += bytes(min(255, max(0, round(k))) for k in c) + b'\xff' if c else bytes(4)
    png(name, rows)
    if frames > 1:
        dump(os.path.join(A, 'textures', *name.split('/')) + '.png.mcmeta', {'animation': {'frametime': 2, 'interpolate': True}})


def current(x, f):
    """The current that runs along a seam of what is charged."""
    return ((214, 250, 255), (120, 216, 255), (62, 158, 240), (120, 216, 255))[(x // 2 - f) % 4]


def blend(a, b, k):
    return [p + (q - p) * k for p, q in zip(a, b)]


def alloy_colours(metals):
    """The metals a little closer to each other than they are, and the colour of the outline and the frame."""
    whole = (112, 100, 116) if 'netherite' in metals else (232, 178, 116)
    return [blend(METALS[m], whole, .18) for m in metals], whole


def ingot(name, metals, charged):
    """An ingot rolled out of layers: they lie along its top and show at the end and at the side."""
    layers, whole = alloy_colours(metals)
    inside = lambda x, y: y in INGOT and INGOT[y][0] <= x <= INGOT[y][1]

    def at(x, y, f):
        if not inside(x, y):
            return None
        if not all(inside(x + i, y + j) for i, j in ((1, 0), (-1, 0), (0, 1), (0, -1))):
            return [k * (.5 if y < 6 or x < 2 and y < 8 else .3) for k in whole]
        # The near edge of the top: down to the corner in front, then up along the side.
        edge = 5 + x if x < 5 else round(9.2 - (x - 5) / 2.7)
        deep = y - edge
        if deep < 0:
            stripe = (y * 3 + x) // 3
            return current(x, f) if charged and stripe == 8 else [k * 1.08 for k in blend(layers[0], layers[stripe % 3], .75)]
        if deep == 0:
            return blend(layers[0], (255, 255, 255), .45)
        if charged and deep == 2:
            return current(x, f)
        return [k * (.92 if x < 5 else .68) for k in layers[deep % 3]]

    paint('item/' + name, at, FRAMES if charged else 1)


def alloy_block(name, metals):
    """The same layers in a frame, with the current in two of the seams."""
    layers, whole = alloy_colours(metals)
    lines = [0, 1, 1, 2, 2, None, 0, 0, 1, 1, None, 2, 2, 0, 0, 1]

    def at(x, y, f):
        edge = min(x, y, 15 - x, 15 - y)
        if edge == 0:
            return [k * (1.0 if x + y < 15 else .5) for k in whole]
        if edge == 1:
            return [k * (.5 if x + y < 15 else .95) for k in whole]
        if lines[y] is None:
            return current(x, f)
        low = lines[y - 1] == lines[y]
        return [k * (.74 if low else .95) * (1.06 if (x * 7 + y * 3) % 5 == 0 else 1) for k in layers[lines[y]]]

    paint('block/alloy/' + name, at, FRAMES)


def reducer():
    """A whole block in the style of Create: brass where the mod's own speed comes out, andesite where the shaft of Create goes in."""
    raw = Mesh()
    raw.box('side', 0, 0, 2, 16, 16, 14)
    for z in (0, 14):
        # A plate with a hole for the shaft.
        raw.box('side', 0, 0, z, 16, 5, z + 2).box('side', 0, 11, z, 16, 16, z + 2)
        raw.box('side', 0, 5, z, 5, 11, z + 2, 'e').box('side', 11, 5, z, 16, 11, z + 2, 'w')
    m = Mesh()
    for _, pts, uvs in raw.quads:
        flat = [i for i in range(3) if len({p[i] for p in pts}) == 1][0]
        at = pts[0][flat]
        if flat == 2:
            if at in (0, 2, 14, 16):
                m.quad('gear_brass' if at < 8 else 'gear_andesite', pts, uvs)
        elif at in (0, 16):
            m.quad('casing', pts, uvs)
    for z in (0, 14):
        m.quads += [q for q in hole(z, z + 2).quads]
    # An arrow to the front on all four sides, pixel by pixel.
    arrow = Mesh()
    for z, w in ((4, 1), (5, 2), (6, 3)):
        arrow.box('brass', 8 - w, 15.8, z, 8 + w, 16.15, z + 1)
    arrow.box('brass', 7, 15.8, 7, 9, 16.15, 12)
    for c, d in ((1, 0), (0, 1), (-1, 0), (0, -1)):
        m.put(arrow, lambda p: (8 + (p[0] - 8) * c - (p[1] - 8) * d, 8 + (p[0] - 8) * d + (p[1] - 8) * c, p[2]))
    return m


def hole(z0, z1):
    """The walls of a hole from 5 to 11, seen from the inside."""
    m = Mesh()
    for _, pts, uvs in Mesh().box('black', 5, 5, z0, 11, 11, z1, 'ns').quads:
        m.quad('black', pts[::-1], uvs[::-1])
    return m


# Turbines look like the fans on the roof of a diesel locomotive (user): flat, their shaft upright, a grille on top. Square and made of boxes, not round (user).
FAN_R = 8


def turbine(mk):
    """The frame of one fan, FAN_R to every side and 1 high; the game makes it as big as it has to be."""
    m = Mesh()
    rim = {1: 'steel', 2: 'gold', 3: 'netherite'}[mk]
    m.box('black', -6, 0, -6, 6, .05, 6, 'nsewd')
    for a, b in ((-8, -6), (6, 8)):
        m.box(rim, -8, 0, a, 8, 1, b).box(rim, a, 0, -6, b, 1, 6, 'ns')
    # The grille, and a bolt on every corner.
    for k in (-3, 3):
        m.box('dark', -6, .84, k - .3, 6, .97, k + .3, 'ew').box('dark', k - .3, .83, -6, k + .3, .96, 6, 'ns')
    trim = {1: 'cast', 2: 'copper', 3: 'diamond'}[mk]
    for x in (-7, 7):
        for z in (-7, 7):
            m.box(trim, x - .5, 1, z - .5, x + .5, 1.12, z + .5, 'd')
    return m


def turbine_skirt():
    """What the frame stands on, from 0 down to -1: the game makes it as tall as the gap below."""
    return Mesh().box('cast', -7.4, -1, -7.4, 7.4, 0, 7.4, 'ud')


def turbine_blades(mk):
    """The part that turns: four blades around a hub."""
    m = Mesh()
    m.box({1: 'cast', 2: 'copper', 3: 'diamond'}[mk], -1.5, .05, -1.5, 1.5, .8, 1.5, 'd')
    blade = Mesh().box('steel', -.6, .4, 1.5, 2.9, .7, 5.2)
    for k in range(4):
        c, d = ((1, 0), (0, 1), (-1, 0), (0, -1))[k]
        m.put(blade, lambda p: (p[0] * c - p[2] * d, p[1], p[0] * d + p[2] * c))
    return m


TURBINES = {1: 1, 2: 2, 3: 4}

# Free roofs, one of several choices for every kind of engine: x0, x1, z0, z1 (0 and less count from the rear end), the height of the roof, how high a fan
# is, how deep its skirt goes and its greatest radius. A choice with two roofs gets half of the fans on each.
GAP = .3
ROOFS = {
    # Behind the tank cap, or in front of it too.
    'I': [[(1.4, 13.6, 10.3, -GAP, 18.05, 1.2, 15, 5)], [(1.4, 13.6, GAP, 5.7, 18.05, 1.2, 15, 5), (1.4, 13.6, 10.3, -GAP, 18.05, 1.2, 15, 5)]],
    # Its cap is in the middle: behind it, or on both sides of it.
    'i3': [[(1.4, 13.6, 7.13, -GAP, 18.05, 1.2, 15, 5)], [(1.80, 6.40, GAP, -GAP, 18.05, 1.2, 15, 5), (9.60, 14.20, GAP, -GAP, 18.05, 1.2, 15, 5)]],
    # Behind the cap, or on both banks beside it.
    'V': [[(-.4, 16.4, 10.3, -GAP, 16.05, 1.9, 14, 5)], [(-.4, 5.7, GAP, -GAP, 15.7, 1.9, 14, 5), (10.3, 16.4, GAP, -GAP, 15.7, 1.9, 14, 5)]],
    'W': [[(0, 16, GAP, -GAP, 18.25, 1.15, 15.5, 5)]],
    'B': [[(11, 21.8, GAP, -GAP, 10.05, 1.8, 8.5, 5)]],
    'big_I': [[(0, 16, 4.2, -6.3, 24.05, 1.5, 21, 6.5)]],
    'big_V': [[(0, 16, 4.2, -6.3, 20.95, 2.1, 18.5, 6.5)]],
    'big_W': [[(0, 16, 4.2, -6.3, 23.55, 1.6, 20.5, 6.5)]],
    'big_B': [[(.1, 15.9, 6.3, -6.3, 14.05, 1.9, 11.6, 6.5)]],
    'industrial_I': [[(-2, 18, 1, -1, 37.45, 2.4, 33.5, 8)]],
    'industrial_V': [[(.1, 15.9, 1, -1, 35.65, 2.2, 32, 8)]],
}


def engine_length(id):
    base = id.split('_')[-1]
    if id.startswith('industrial'):
        return INDUSTRIAL[base]
    return len([f for f in os.listdir(os.path.join(A, 'models', 'block', 'engine', id)) if f.startswith('body_')])


def fans(roof, length, count):
    """The biggest ones that fit, in one row if that does not make them much smaller."""
    x0, x1, z0, z1, y, high, low, most = roof
    z1 += length if z1 <= 0 else 0
    best = None
    for across in (1, 2):
        if count % across == 0:
            along = count // across
            r = min((x1 - x0) / across, (z1 - z0) / along) / 2
            r = min(most, r - .1 if count > 1 else r)
            if best is None or r > best[0] * 1.1:
                best = r, [(x0 + (x1 - x0) * (i + .5) / across, y, z0 + (z1 - z0) * (k + .5) / along, r, high, y - low) for k in range(along) for i in range(across)]
    return best


def turbine_places():
    """id mk, then for every fan: x and z of its middle with the height of the roof between them, its radius, its height and how deep its skirt is."""
    ids = [d for d in sorted(os.listdir(os.path.join(A, 'models', 'block', 'engine'))) if not d.startswith('industrial')] + ['industrial_' + n for n in INDUSTRIAL]
    out = {}
    for id in ids:
        choices = ROOFS.get(id) or ROOFS['_'.join(id.split('_')[:-1] + [id.split('_')[-1][0].upper()])]
        for mk, count in TURBINES.items():
            ways = [[fans(roof, engine_length(id) * 16, count // len(c)) for roof in c] for c in choices if count % len(c) == 0]
            best = max(ways, key=lambda w: min(r for r, _ in w))
            r = min(r for r, _ in best)
            out[id, mk] = [s[:3] + (r,) + s[4:] for _, spots in best for s in spots]
    write(TURBINE_PLACES, '# GENERATED by tools/gen_0_4_0.py: id mk, then x y z radius height skirt of every turbine (pixels, facing north, z from the front)\n' + ''.join(
        f'{id} {mk} ' + ' '.join(f'{k:.3f}' for s in spots for k in s) + '\n' for (id, mk), spots in out.items()))
    return out


def turbine_item(mk):
    """As many as there are on the engine."""
    m = Mesh()
    at = {1: [(8, 8, 8)], 2: [(8, 3.9, 4), (8, 12.1, 4)], 3: [(x, z, 4) for x in (3.9, 12.1) for z in (3.9, 12.1)]}[mk]
    high = {1: 3, 2: 2, 3: 2}[mk]
    for x, z, r in at:
        for part, k in ((turbine(mk), high), (turbine_blades(mk), high), (turbine_skirt(), 1.5)):
            m.put(part, lambda p: (x + p[0] * r / FAN_R, 7 + p[1] * k, z + p[2] * r / FAN_R))
        m.box('cast', x - r * .92, 5.4, z - r * .92, x + r * .92, 5.5, z + r * .92, 'u')
    return m


# ---------------------------------------------------------------- industrial engines

def front_gear(m, layout):
    """What is only at the front: the cabinet with the starter, the governor, the pulley cover."""
    m.box('gray', -12, 0, 1, -7, 28, 16)
    m.box('steel', -12.3, 13.8, 2, -12, 26, 15).box('yellow', -12.5, 25, 9, -12.3, 25.6, 14)
    m.box('dark', -12, 9.6, 1.6, -11.4, 13.2, 15)
    for z, mat in ((3, 'red'), (8, 'black'), (5.5, 'yellow'), (11, 'white'), (13.5, 'brass')):
        m.box(mat, -12.5, 10.6, z - .7, -11.8, 11, z + .7).rod('copper', 0, (11.5, z), .5, -12.8, -11.4, 6)
    for i in range(3):
        m.rod('white', 0, (22.5 if i < 2 else 17, 11 + 2.2 * (i % 2)), .8, -12.7, -12.3, 10)
    m.box('cast', 5, 19, .8, 11, 26.5, 4).rod('brass', 1, (8, 2.4), 1.6, 26.5, 27.5, 10)
    m.rod('steel', 2, (8, 8), 6, .6, 2, 16)


def rear_gear(m):
    m.rod('cast', 2, (8, 13), 13.5, 11, 14.6, 20)
    m.rod('steel', 2, (8, 8), 5, 14.6, 15.4, 14)


def industrial(layout, part):
    """One block of the engine, north is the front. part: front, mid or rear."""
    front, rear = part == 'front', part == 'rear'
    z0, z1 = (2 if front else 0), (14 if rear else 16)
    ends = ('' if front else 'n') + ('' if rear else 's')
    m = Mesh()
    # Rails it stands on.
    for x in (-9, 20):
        m.box('cast', x, 0, z0, x + 5, 2.5, z1, ends)
    if layout == 'I':
        m.box('iron', -6, 2.5, z0, 22, 17, z1, ends)
        m.box('paint', -3, 17, z0, 19, 31, z1, ends)
        m.box('cast', -4, 17, z0, 20, 18.2, z1, ends)
        # A door of the crankcase on both sides, round as they are on the real ones.
        for x0, x1 in ((-6.7, -6), (22, 22.7)):
            m.rod('steel', 0, (9.7, 8), 4.6, x0, x1, 14)
        # The head with its cover.
        m.box('cast', -1.5, 31, 1.2 if not front else 2.4, 17.5, 34, 14.8 if not rear else 13.6)
        m.box('steel', 1, 34, 2.8, 15, 37, 13.2).box('brass', 6.6, 37, 6.6, 9.4, 37.4, 9.4)
        # Exhaust on the right, fuel on the left.
        m.rod('dark', 2, (23.5, 28), 3.6, z0, z1, 12)
        m.box('dark', 19, 25.8, 5.5, 23, 30, 10.5)
        m.rod('copper', 2, (-5, 26), .8, z0, z1, 8).rod('steel', 2, (-5, 23.4), .8, z0, z1, 8)
        m.box('steel', -6.4, 21, 6, -3, 27.6, 10).rod('copper', 0, (29.5, 8), .5, -4.6, -1, 6)
    else:
        m.box('iron', -8, 2.5, z0, 24, 18, z1, ends)
        for x0, x1 in ((-8.7, -8), (24, 24.7)):
            m.rod('steel', 0, (9.7, 8), 4.6, x0, x1, 14)
        for side in (-1, 1):
            t = math.radians(32 * side)
            bank = Mesh()
            bank.box('paint', -6.5, 5, z0, 6.5, 19, z1, ends)
            bank.box('cast', -6, 19, 1.2 if not front else 2.4, 6, 21.6, 14.8 if not rear else 13.6)
            bank.box('steel', -4.6, 21.6, 2.8, 4.6, 24.2, 13.2).box('brass', -1.2, 24.2, 6.8, 1.2, 24.6, 9.2)
            out = side * 6.5
            bank.box('dark', min(out, out + side * 2.4), 14.5, 6, max(out, out + side * 2.4), 18, 10)
            m.put(bank, lambda p: (8 + p[0] * math.cos(t) + p[1] * math.sin(t), 14 - p[0] * math.sin(t) + p[1] * math.cos(t), p[2]))
            m.rod('dark', 2, (8 + side * 18.6, 21.4), 2.8, z0, z1, 12)
        # Air in the valley.
        m.rod('steel', 2, (8, 32), 3.6, z0, z1, 12)
        for x in (5.6, 10.4):
            m.box('cast', x - 1, 26, 6.6, x + 1, 31, 9.4)
    if front:
        front_gear(m, layout)
    if rear:
        rear_gear(m)
    return m


INDUSTRIAL = {'i6': 6, 'i8': 8, 'v12': 6, 'v16': 8, 'v20': 10}

# x0, y0, x1, y1 all along the engine; then boxes with their own z (minus counts from the end).
PROFILE = {
    'I': [(-9, 0, 25, 2.5), (-6, 2.5, 22, 17), (-6, 17, 27, 31), (-1.5, 31, 17.5, 37)],
    'V': [(-9, 0, 25, 2.5), (-8, 2.5, 24, 18), (-13, 18, 29, 26), (-12, 26, 28, 36), (-7, 36, 1, 38), (15, 36, 23, 38)],
}


def industrial_shapes():
    out = []
    for name, cells in INDUSTRIAL.items():
        layout = name[0].upper()
        length = cells * 16
        boxes = [(x0, y0, 1, x1, y1, length - 1) for x0, y0, x1, y1 in PROFILE[layout]]
        boxes += [(-12, 0, 1, -7, 28, 16), (5, 19, .8, 11, 27.5, 2)]
        boxes += [(5, 5, 0, 11, 11, 2), (5, 5, length - 2, 11, 11, length)]
        for cell in range(cells):
            for gx in range(3):
                for gy in range(3):
                    lo = (gx * 16 - 16, gy * 16, cell * 16)
                    seen = set()
                    for b in boxes:
                        c = [round(max(0, b[i] - lo[i]), 2) for i in range(3)] + [round(min(16, b[i + 3] - lo[i]), 2) for i in range(3)]
                        if all(c[i + 3] - c[i] > .2 for i in range(3)) and tuple(c) not in seen:
                            seen.add(tuple(c))
                            out.append(f'industrial_{name} {cell} {gx} {gy} ' + ' '.join(f'{k:g}' for k in c))
    old = open(SHAPES, encoding='utf8').read().split('\n')
    keep = [s for s in old if s.strip() and not s.startswith('industrial_') and 'gen_0_4_0' not in s]
    write(SHAPES, '\n'.join(keep + ['# GENERATED by tools/gen_0_4_0.py'] + out) + '\n')


# ---------------------------------------------------------------- everything into its file

def model(name, **kw):
    return {'model': f'{MOD}:block/{name}', **{k: v for k, v in kw.items() if v}}


def recipe(name, pattern, key, count=1, result=None):
    ks = {k: ({'tag': v[1:]} if v[0] == '#' else {'item': v}) for k, v in key.items()}
    write(os.path.join(D, 'recipe', name + '.json'), json.dumps(
        {'type': 'minecraft:crafting_shaped', 'category': 'misc', 'pattern': pattern, 'key': ks, 'result': {'count': count, 'id': result or f'{MOD}:{name}'}},
        indent=2) + '\n')
    crit = {'has_the_recipe': {'trigger': 'minecraft:recipe_unlocked', 'conditions': {'recipe': f'{MOD}:{name}'}}}
    for i, v in enumerate(v for v in key.values() if v[0] != '#'):
        crit[f'has_{i}'] = {'trigger': 'minecraft:inventory_changed', 'conditions': {'items': [{'items': v}]}}
    write(os.path.join(D, 'advancement', 'recipes', name + '.json'), json.dumps(
        {'parent': 'minecraft:recipes/root', 'criteria': crit, 'requirements': [list(crit)], 'rewards': {'recipes': [f'{MOD}:{name}']}}, indent=2) + '\n')


def of_create(name, kind, ingredients, count, heat):
    """A recipe of a machine of Create."""
    dump(os.path.join(D, 'recipe', name + '.json'), {
        'type': 'create:' + kind, 'heat_requirement': heat, 'ingredients': [{'tag': i} for i in ingredients], 'results': [{'count': count, 'id': f'{MOD}:{name}'}]})


def alloy(name, colors, parts, heat, joules, count=1):
    """The ingot out of the mixer, the same one magnetized, and a block of nine of those."""
    raw, charged, block = f'{name}_ingot', f'charged_{name}_ingot', f'charged_{name}_block'
    ingot(raw, colors, False)
    ingot(charged, colors, True)
    alloy_block(block, colors)
    for i in (raw, charged):
        dump(os.path.join(A, 'models', 'item', i + '.json'), {'parent': 'minecraft:item/generated', 'textures': {'layer0': f'{MOD}:item/{i}'}})
    dump(os.path.join(A, 'models', 'block', 'alloy', block + '.json'), {'parent': 'minecraft:block/cube_all', 'textures': {'all': f'{MOD}:block/alloy/{block}'}})
    dump(os.path.join(A, 'models', 'item', block + '.json'), {'parent': f'{MOD}:block/alloy/{block}'})
    dump(os.path.join(A, 'blockstates', block + '.json'), {'variants': {'': model('alloy/' + block)}})
    drops_itself(block)
    of_create(raw, 'mixing', parts, count, heat)
    dump(os.path.join(D, 'recipe', charged + '.json'), {
        'type': f'{MOD}:magnetizing', 'ingredient': {'item': f'{MOD}:{raw}'}, 'result': {'id': f'{MOD}:{charged}'}, 'energy': joules})
    recipe(block, ['CCC'] * 3, {'C': f'{MOD}:{charged}'})
    recipe(charged + '_from_block', ['B'], {'B': f'{MOD}:{block}'}, 9, f'{MOD}:{charged}')
    tag('minecraft/tags/block/mineable/pickaxe', [f'{MOD}:{block}'])


def drops_itself(block):
    dump(os.path.join(D, 'loot_table', 'blocks', block + '.json'), {
        'type': 'minecraft:block', 'pools': [{
            'rolls': 1.0, 'bonus_rolls': 0.0, 'entries': [{'type': 'minecraft:item', 'name': f'{MOD}:{block}'}],
            'conditions': [{'condition': 'minecraft:survives_explosion'}]}],
        'random_sequence': f'{MOD}:blocks/{block}'})


def tag(path, values, after=None):
    p = os.path.join(ROOT, 'data', *path.split('/')) + '.json'
    j = json.load(open(p, encoding='utf8')) if os.path.exists(p) else {'values': []}
    for v in values:
        if v not in j['values']:
            j['values'].append(v)
    write(p, json.dumps(j, indent=2) + '\n')


def fuels():
    """What the engines burn without Diesel Generators, whose own list comes first. For 4 cylinders. The names of other mods are optional, so a missing mod is no error."""
    maybe = lambda *ids: [{'id': i, 'required': False} for i in ids]
    tag(f'{MOD}/tags/fluid/fuel_oil', maybe('petrochem:fuel_oil', 'petrochem:flowing_fuel_oil'))
    tag(f'{MOD}/tags/fluid/crude_fuel', maybe('petrochem:petroleum', 'petrochem:flowing_petroleum'))
    tag(f'{MOD}/tags/item/engine_pistons', maybe('createdieselgenerators:engine_piston') + ['minecraft:piston'])
    # The first five as in Diesel Generators; the others burn as fast against diesel and gasoline as in the engines of Petrochem.
    fuel = lambda strength, burn=.05, speed=96: {'speed': speed, 'strength': strength, 'burn_rate': burn}
    dump(os.path.join(ROOT, 'data', MOD, 'data_maps', 'fluid', 'engine_fuels.json'), {'values': {
        '#c:diesel': fuel(8192), '#c:biodiesel': fuel(6144), '#c:gasoline': fuel(6144), '#c:ethanol': fuel(3072), '#c:plantoil': fuel(2560, speed=74),
        '#c:kerosene': fuel(6144, .04), f'#{MOD}:fuel_oil': fuel(8192, .0833), f'#{MOD}:crude_fuel': fuel(8192, .25)}})


def lang(code, names):
    p = os.path.join(A, 'lang', code + '.json')
    j = json.load(open(p, encoding='utf8'))
    for gone in ('create_engines_transmission.engine.big_turbo', 'create_engines_transmission.power_shaft.other_magnet', 'create_engines_transmission.goggles.turbo', 'block.create_engines_transmission.stator_terminal',
                 'create_engines_transmission.generator.own_volts', 'create_engines_transmission.goggles.terminals', 'create_engines_transmission.goggles.no_stator',
                 'create_engines_transmission.configuration.wireAmps', 'create_engines_transmission.configuration.wireAmps.tooltip',
                 'create_engines_transmission.configuration.wireAmpsPerBlock', 'create_engines_transmission.configuration.wireAmpsPerBlock.tooltip',
                 'create_engines_transmission.goggles.no_rotor', 'create_engines_transmission.goggles.stator', 'create_engines_transmission.goggles.stator_turns'):
        j.pop(gone, None)
    j.update(names)
    write(p, json.dumps(j, ensure_ascii=False, indent=2) + '\n')


def main():
    write(os.path.join(A, 'models', 'block', 'power', 'power.mtl'),
          ''.join(f'newmtl {k}\nKa 0 0 0\nKd 1 1 1\nmap_Kd {v}\n' for k, v in MATERIALS.items()))
    P = 'block/power/'
    shaft().save(P + 'shaft')
    shaft(0, 8).save(P + 'shaft_half')
    for mk in (1, 2, 3):
        for n in range(1, 9):
            rotor(mk, n).save(P + f'rotor_mk{mk}_{n}')
        turbine(mk).save(P + f'turbine_mk{mk}')
        turbine_blades(mk).save(P + f'turbine_blades_mk{mk}')
        magnet(mk).save(f'item/magnet_mk{mk}', gui=.9)
        turbine_item(mk).save(f'item/turbine_mk{mk}', gui=.85)
    turbine_skirt().save(P + 'turbine_skirt')
    winding_texture()
    engine_plates()
    fuels()
    for w in range(1, 9):
        for part in ('end', 'middle'):
            up = coil(part, w)
            flat = Mesh().put(up, lambda p: (p[1], 16 - p[0], p[2]))
            up.save(P + f'coil_{part}_up_{w}', particle='winding', render='minecraft:cutout_mipped')
            flat.save(P + f'coil_{part}_flat_{w}', particle='winding', render='minecraft:cutout_mipped')
            for side in ('right', 'left'):
                tilted(coil(part, w, True), side).save(P + f'coil_{part}_{side}_{w}', particle='winding', render='minecraft:cutout_mipped')
    for mk in range(4):
        generator(mk).save(P + f'generator_{mk}')
    for side in ('right', 'left'):
        tilted(upright(18), side).save(P + f'tilted_shaft_{side}')
    reducer().save(P + 'rotation_reducer', particle='casing')
    generator(0).put(shaft(), lambda p: p).save('item/generator', gui=.62)
    tilted(upright(18), 'right').save('item/tilted_shaft', gui=.85)
    reducer().put(shaft(), lambda p: p).save('item/rotation_reducer', gui=.62, particle='casing')

    dump(os.path.join(A, 'models', 'block', 'power', 'empty.json'), {'textures': {'particle': MATERIALS['steel']}})
    dump(os.path.join(A, 'blockstates', 'power_shaft.json'), {'variants': {'': model('power/empty')}})
    # The models go along z, from the shaft in the middle to the south; second: which of the two other axes the shafts lie along.
    coils = {}
    for axis, second, look, first, last in (
            ('z', 'true', 'up', {}, {'y': 180}), ('z', 'false', 'flat', {}, {'y': 180}),
            ('x', 'false', 'up', {'y': 270}, {'y': 90}), ('x', 'true', 'flat', {'y': 270}, {'y': 90}),
            ('y', 'false', 'up', {'x': 90}, {'x': 270}), ('y', 'true', 'flat', {'x': 90}, {'x': 270})):
        for w in range(1, 9):
            for part, (kind, turn) in enumerate((('end', first), ('middle', first), ('end', last))):
                coils[f'axis={axis},part={part},second={second},tilted=false,wires={w}'] = model(f'power/coil_{kind}_{look}_{w}', **turn)
    shafts = {}
    for axis in 'xyz':
        for second in ('false', 'true'):
            side, turn = lean_way(axis, second == 'true', False)
            shafts[f'axis={axis},second={second}'] = model(f'power/tilted_shaft_{side}', **turn)
            for part, kind in enumerate(('end', 'middle', 'end')):
                side, turn = lean_way(axis, second == 'true', part == 2)
                for w in range(1, 9):
                    coils[f'axis={axis},part={part},second={second},tilted=true,wires={w}'] = model(f'power/coil_{kind}_{side}_{w}', **turn)
    dump(os.path.join(A, 'blockstates', 'stator_coil.json'), {'variants': coils})
    dump(os.path.join(A, 'blockstates', 'tilted_shaft.json'), {'variants': shafts})
    ways = {'north': 0, 'east': 90, 'south': 180, 'west': 270}
    dump(os.path.join(A, 'blockstates', 'generator.json'),
         {'variants': {f'facing={f},magnet={mk}': model(f'power/generator_{mk}', y=y) for f, y in ways.items() for mk in range(4)}})
    six = {f'facing={f}': model('power/rotation_reducer', y=y) for f, y in ways.items()}
    six['facing=up'] = model('power/rotation_reducer', x=270)
    six['facing=down'] = model('power/rotation_reducer', x=90)
    dump(os.path.join(A, 'blockstates', 'rotation_reducer.json'), {'variants': six})

    for layout in 'IV':
        for part in ('front', 'mid', 'rear'):
            industrial(layout, part).save(f'block/engine/industrial_{layout.lower()}/{part}', particle='iron')
    for name, cells in INDUSTRIAL.items():
        lay = name[0]
        whole = Mesh()
        parts = []
        for c in range(cells):
            part = 'front' if c == 0 else ('rear' if c == cells - 1 else 'mid')
            whole.put(industrial(lay.upper(), part), lambda p: (p[0], p[1], p[2] + 16 * c))
            parts += [{'when': {'facing': f, 'cell': str(c)}, 'apply': model(f'engine/industrial_{lay}/{part}', y=y)} for f, y in ways.items()]
        dump(os.path.join(A, 'blockstates', f'industrial_{name}_engine.json'), {'multipart': parts})
        scaled(whole, 16 / (16 * cells), (8, 19, 8 * cells)).save(f'item/industrial_{name}_engine', gui=.95, particle='iron')
        # The industrial engine is built up from the locomotive diesel with as many cylinders.
        recipe(f'industrial_{name}_engine', ['BPB', 'SXS', 'BPB'], {'B': '#c:storage_blocks/brass', 'P': 'create:precision_mechanism', 'S': 'create:sturdy_sheet', 'X': f'{MOD}:big_{name}_engine'})
    industrial_shapes()
    turbine_places()

    # The turbocharger of Diesel Generators is no longer drawn into the engines: the turbines are put on by the renderer.
    states = os.path.join(A, 'blockstates')
    for f in os.listdir(states):
        p = os.path.join(states, f)
        j = json.load(open(p, encoding='utf8')) if f.endswith('_engine.json') else {}
        if 'multipart' in j and any('turbo' in q.get('when', {}) for q in j['multipart']):
            j['multipart'] = [q for q in j['multipart'] if 'turbo' not in q.get('when', {})]
            dump(p, j)

    recipe('turbine_mk1', [' i ', 'iFi', ' A '], {'i': '#c:plates/iron', 'F': 'create:propeller', 'A': 'create:andesite_alloy'})
    recipe('turbine_mk2', ['gAg', 'AXA', 'gAg'], {'g': '#c:plates/gold', 'A': f'{MOD}:iron_gold_ingot', 'X': f'{MOD}:turbine_mk1'})
    recipe('turbine_mk3', ['SAS', 'PXP', 'SAS'], {'S': 'create:sturdy_sheet', 'A': f'{MOD}:netherite_diamond_ingot', 'P': 'create:precision_mechanism', 'X': f'{MOD}:turbine_mk2'})
    recipe('magnet_mk1', ['iMi', 'M M', 'iMi'], {'i': '#c:plates/iron', 'M': 'electroenergetics:magnet'}, 2)
    recipe('magnet_mk2', ['bAb', 'CXC', 'bAb'], {'b': '#c:plates/brass', 'A': f'{MOD}:iron_gold_ingot', 'C': f'{MOD}:charged_iron_gold_block', 'X': f'{MOD}:magnet_mk1'}, 2)
    recipe('magnet_mk3', ['SAS', 'CXC', 'SAS'], {'S': 'create:sturdy_sheet', 'A': f'{MOD}:netherite_diamond_ingot', 'C': f'{MOD}:charged_netherite_diamond_block', 'X': f'{MOD}:magnet_mk2'}, 2)
    alloy('iron_gold', IRON_GOLD, ['c:ingots/copper', 'c:ingots/gold', 'c:ingots/iron'], 'heated', 20000)
    alloy('netherite_diamond', NETHERITE_DIAMOND, ['c:ingots/netherite'] + ['c:ingots/gold'] * 2 + ['c:gems/diamond'] * 2, 'superheated', 200000, 3)
    magnetizer().save(P + 'magnetizer_antenna')
    magnetizer_models()
    dump(os.path.join(A, 'blockstates', 'impulse_magnetizer.json'), {'variants': {f'facing={f}': model('power/impulse_magnetizer', y=y) for f, y in ways.items()}})
    drops_itself('impulse_magnetizer')
    recipe('impulse_magnetizer', ['cBc', 'wIw', 'wIw'], {
        'c': 'electroenergetics:connector', 'B': 'create:brass_casing', 'w': 'electroenergetics:copper_wire_spool', 'I': 'create:industrial_iron_block'})
    recipe('rotation_reducer', ['isi', 'cGc', 'isi'], {
        'i': '#c:plates/iron', 'c': 'create:cogwheel', 'G': 'create:gearbox', 's': 'create:shaft'})
    recipe('generator', ['iwi', 'sRs', 'iPi'], {
        'i': '#c:plates/iron', 'w': 'electroenergetics:copper_wire_spool', 's': 'electroenergetics:stator', 'R': 'electroenergetics:alternator_rotor',
        'P': 'create:shaft'})
    recipe('tilted_shaft', ['s ', ' s'], {'s': 'create:shaft'}, 2)
    recipe('shaft_from_tilted', ['s'], {'s': f'{MOD}:tilted_shaft'}, 1, 'create:shaft')

    engines = [f'{MOD}:industrial_{n}_engine' for n in INDUSTRIAL]
    tag('minecraft/tags/block/mineable/pickaxe', engines + [f'{MOD}:{b}' for b in ('power_shaft', 'stator_coil', 'rotation_reducer', 'generator', 'tilted_shaft', 'impulse_magnetizer')])
    tag(f'{MOD}/tags/item/industrial_engines', engines)
    tag(f'{MOD}/tags/item/engines', [f'#{MOD}:industrial_engines'])
    tag(f'{MOD}/tags/item/stator_wires', ['electroenergetics:copper_wire'])

    K = MOD + '.'
    uk = {
        K + 'engine.industrial_title': 'Промисловий двигун %s',
        K + 'engine.tooltip.size_industrial': 'Розмір: %s бл. завдовжки, 3 завширшки, 3 заввишки, вал з обох кінців',
        K + 'engine.tooltip.rpm': 'До %s об/хв',
        K + 'engine.tooltip.turbo': 'ПКМ турбіною Mk. I, II або III: встановити чи замінити. Ключем: зняти',
        K + 'engine.tooltip.big': 'Клеми стартера внизу зліва, важіль газу на регуляторі спереду',
        K + 'engine.tooltip.industrial': 'Клеми стартера на шафі спереду зліва, важіль газу на регуляторі спереду',
        K + 'engine.has_turbine': 'Тут уже стоїть турбіна %s',
        K + 'engine.tooltip.tank': 'Паливний бак: %s mB, паливо з Diesel Generators або Petrochem. Труба чи відро з будь-якого боку двигуна',
        K + 'engine.tooltip.no_fuel_mod': 'Палива немає: додай Create: Diesel Generators або Create: Petrochem',
        K + 'goggles.turbine': 'Турбіна %s: +%s%% потужності, +%s%% палива',
        K + 'turbine.hint1': 'Одна турбіна на будь-який двигун: +12,5%% потужності, +5%% палива',
        K + 'turbine.hint2': 'Дві турбіни на будь-який двигун: +25%% потужності, +10%% палива',
        K + 'turbine.hint3': 'Чотири турбіни на будь-який двигун: +50%% потужності, +20%% палива',
        K + 'magnet.hint1': 'По одному на вал Create, до 8, можна разом з іншими рівнями. Кожен дає 0,05 В за оберт на хвилину. У блок генератора 8 одразу',
        K + 'magnet.hint2': 'По одному на вал Create, до 8, можна разом з іншими рівнями. Кожен дає 0,16 В за оберт на хвилину. У блок генератора 8 одразу',
        K + 'magnet.hint3': 'По одному на вал Create, до 8, можна разом з іншими рівнями. Кожен дає 0,5 В за оберт на хвилину. У блок генератора 8 одразу',
        K + 'power_shaft.is_stator': 'Це котушка статора: магніти кладуть на вал ротора',
        K + 'power_shaft.is_rotor': 'Це ротор: на ньому магніти. Зніми їх ключем',
        K + 'power_shaft.same_magnet': 'Такі магніти тут уже є',
        K + 'power_shaft.all_magnets': 'Більше магнітів не влізе',
        K + 'power_shaft.magnets': 'Магнітів: %s / %s',
        K + 'generator.need_magnets': 'Потрібно магнітів одразу: %s',
        K + 'power_shaft.all_wires': 'Більше дротів не влізе',
        K + 'power_shaft.wires': 'Котушка, дротів: %s / %s, довжина: %s бл., до %s А. Дріт по котушці додає ще',
        K + 'power_shaft.from': 'Дріт на першому валу. Тепер клацни по другому такому самому валу вздовж ротора, до %s блоків',
        K + 'power_shaft.cancelled': 'Дріт відпущено',
        K + 'power_shaft.too_far': 'Обидва вали мають дивитися торцями на ротор і стояти на одній прямій уздовж нього, до %s блоків. Дріт тепер на цьому валу',
        K + 'power_shaft.in_the_way': 'Між цими валами щось стоїть: прибери',
        K + 'power_shaft.turns': 'Статор має стояти, а цей вал крутиться',
        K + 'generator.volts': 'Напруга: %s В',
        K + 'generator.upgraded': 'Тепер %s кВт на %s об/хв, швидше ще більше',
        K + 'generator.node.plus': 'Плюс (+)',
        K + 'generator.node.minus': 'Мінус (−)',
        K + 'goggles.own_speed': 'Оберти: %s об/хв',
        K + 'goggles.engine_rpm': 'Оберти: %s об/хв',
        K + 'desk.gauge.rpm': 'об/хв',
        K + 'goggles.rotor': 'Ротор, магніти %s / %s: %s',
        K + 'goggles.rotor_volts': 'Разом дають %s В за кожен оберт на хвилину',
        K + 'goggles.section': 'Цей блок ротора з котушками: %s В, %s А, %s кВт на %s об/хв',
        K + 'goggles.reducer_load': 'Створює навантаження: %s SU, секцій і генераторів: %s',
        K + 'goggles.reducer_gives': 'Крутить Create, до %s SU',
        K + 'goggles.no_magnet': 'Без магнітів',
        K + 'goggles.magnet': 'Магніти %s',
        K + 'goggles.wires': 'дротів: %s / %s',
        K + 'goggles.gives': 'Може дати: %s кВт',
        K + 'goggles.no_coils': 'Немає котушок поруч: два вали торцями до ротора, між ними дріт',
        K + 'goggles.gives_own': 'Може дати: %s В, %s А, %s кВт',
        K + 'goggles.output_own': 'Віддає: %s В, %s А, %s кВт',
        K + 'goggles.output': 'Віддає: %s В (задано %s), %s А, %s кВт',
        K + 'goggles.structure': 'Структурний генератор',
        K + 'goggles.structure_parts': 'Блоків ротора: %s, котушок: %s, дротів: %s',
        K + 'goggles.brushes': 'Щіток на цьому валу: %s, потужність ділиться порівну',
        K + 'goggles.rotor_stands': 'Не крутиться: ротор крутить редуктор, з\'єднай їх валами Create по прямій',
        K + 'tension.tensioner': 'Клацни по дроту: він підтягнеться. Що довший дріт, то більше їх треба: по одному на кожні 4 блоки. З усіма дріт майже рівний, зовсім рівним його робить несучий трос',
        K + 'tension.has': 'Більше натягувачів цьому дроту не треба',
        K + 'configuration.generators': 'Генератори',
        K + 'configuration.generatorPower': 'Потужність генераторів',
        K + 'configuration.coilAmpsPerBlock': 'Ампер на дріт за блок довжини котушки',
        K + 'configuration.coilAmpsPerBlock.tooltip': 'Скільки ампер дає кожен дріт котушки на кожен блок її довжини. Вольти залежать від обертів і магнітів',
        K + 'configuration.generatorPower.tooltip': 'У скільки разів генератори сильніші (і важчі для двигуна): 1 = як звичайно, 2 = удвічі',
        f'block.{MOD}.power_shaft': 'Секція генератора',
        f'block.{MOD}.stator_coil': 'Котушка статора',
        f'block.{MOD}.rotation_reducer': 'Редуктор Create 1 : 60',
        f'block.{MOD}.generator': 'Блок генератора',
        f'block.{MOD}.tilted_shaft': 'Похилий вал',
        K + 'tilted_shaft.hint': 'Для котушок по кутах ротора. ПКМ по ротору: стане навскоси, торцем до нього. Ключем: повернути',
        f'block.{MOD}.impulse_magnetizer': 'Імпульсний намагнічувач',
        f'block.{MOD}.charged_iron_gold_block': 'Блок зарядженого залізно-золотого сплаву',
        f'block.{MOD}.charged_netherite_diamond_block': 'Блок зарядженого незеритово-діамантового сплаву',
        f'item.{MOD}.iron_gold_ingot': 'Злиток залізно-золотого сплаву',
        f'item.{MOD}.charged_iron_gold_ingot': 'Заряджений злиток залізно-золотого сплаву',
        f'item.{MOD}.netherite_diamond_ingot': 'Злиток незеритово-діамантового сплаву',
        f'item.{MOD}.charged_netherite_diamond_ingot': 'Заряджений злиток незеритово-діамантового сплаву',
        K + 'alloy.hint1': 'Заряджається імпульсним намагнічувачем на депо чи стрічці: 20 кДж на злиток',
        K + 'alloy.hint2': 'Заряджається імпульсним намагнічувачем на депо чи стрічці: 200 кДж на злиток',
        K + 'magnetizer.hint1': 'Клацни ним по депо або стрічці: стане на 2 блоки вище, як прес',
        K + 'magnetizer.hint2': 'З\'єднай двома дротами з високовольтним конденсатором. Коли заряду вистачить, сам дасть імпульс',
        K + 'magnetizer.node': 'Вивід котушки, полярність не важлива',
        K + 'magnetizer.jei': 'Зарядка імпульсом',
        K + 'magnetizer.jei_energy': '%s кДж з високовольтних конденсаторів на одну штуку',
        K + 'goggles.no_capacitor': 'Немає високовольтного конденсатора: з\'єднай обидва виводи з його контактами',
        K + 'goggles.capacitors': 'Високовольтних конденсаторів: %s, напруга: %s В',
        K + 'goggles.charge': 'Накопичено: %s кДж',
        K + 'goggles.charge_need': 'На один злиток треба: %s кДж',
        f'tag.item.{MOD}.industrial_engines': 'Промислові двигуни',
        f'tag.item.{MOD}.stator_wires': 'Дроти для статора',
    }
    en = {
        K + 'engine.industrial_title': 'Industrial engine %s',
        K + 'engine.tooltip.size_industrial': 'Size: %s blocks long, 3 wide, 3 tall, shaft at both ends',
        K + 'engine.tooltip.rpm': 'Up to %s RPM',
        K + 'engine.tooltip.turbo': 'Right-click with a turbine Mk. I, II or III to install or swap it, wrench to remove',
        K + 'engine.tooltip.big': 'Starter studs on the lower left, throttle lever on the governor at the front',
        K + 'engine.tooltip.industrial': 'Starter studs on the cabinet at the front left, throttle lever on the governor at the front',
        K + 'engine.has_turbine': 'There already is a turbine %s here',
        K + 'engine.tooltip.tank': 'Fuel tank: %s mB, fuel of Diesel Generators or Petrochem. Pipe or bucket on any side of the engine',
        K + 'engine.tooltip.no_fuel_mod': 'There is no fuel: add Create: Diesel Generators or Create: Petrochem',
        K + 'goggles.turbine': 'Turbine %s: +%s%% power, +%s%% fuel',
        K + 'turbine.hint1': 'One turbine for any engine: +12.5%% power, +5%% fuel',
        K + 'turbine.hint2': 'Two turbines for any engine: +25%% power, +10%% fuel',
        K + 'turbine.hint3': 'Four turbines for any engine: +50%% power, +20%% fuel',
        K + 'magnet.hint1': 'One by one on a shaft of Create, up to 8, also together with other grades. Each gives 0.05 V for every RPM. Into a generator block 8 at once',
        K + 'magnet.hint2': 'One by one on a shaft of Create, up to 8, also together with other grades. Each gives 0.16 V for every RPM. Into a generator block 8 at once',
        K + 'magnet.hint3': 'One by one on a shaft of Create, up to 8, also together with other grades. Each gives 0.5 V for every RPM. Into a generator block 8 at once',
        K + 'power_shaft.is_stator': 'This is a coil of the stator: magnets go on the shaft of the rotor',
        K + 'power_shaft.is_rotor': 'This is a rotor, it has magnets. Take them off with a wrench',
        K + 'power_shaft.same_magnet': 'It already has these magnets',
        K + 'power_shaft.all_magnets': 'No more magnets will fit',
        K + 'power_shaft.magnets': 'Magnets: %s / %s',
        K + 'generator.need_magnets': 'Magnets needed at once: %s',
        K + 'power_shaft.all_wires': 'No more wires will fit',
        K + 'power_shaft.wires': 'Coil, wires: %s / %s, blocks long: %s, up to %s A. Click it with wire for more',
        K + 'power_shaft.from': 'The wire is on the first shaft. Now click the second one like it along the rotor, up to %s blocks away',
        K + 'power_shaft.cancelled': 'The wire is let go',
        K + 'power_shaft.too_far': 'Both shafts have to look at the rotor with their ends and stand in one line along it, up to %s blocks apart. The wire is on this shaft now',
        K + 'power_shaft.in_the_way': 'Something stands between these shafts: take it away',
        K + 'power_shaft.turns': 'A stator has to stand still, but this shaft turns',
        K + 'generator.volts': 'Voltage: %s V',
        K + 'generator.upgraded': 'Now %s kW at %s RPM, and more if faster',
        K + 'generator.node.plus': 'Plus (+)',
        K + 'generator.node.minus': 'Minus (−)',
        K + 'goggles.own_speed': 'Rotation: %s RPM',
        K + 'goggles.engine_rpm': 'Rotation: %s RPM',
        K + 'desk.gauge.rpm': 'rpm',
        K + 'goggles.rotor': 'Rotor, magnets %s / %s: %s',
        K + 'goggles.rotor_volts': 'Together they give %s V for every RPM',
        K + 'goggles.section': 'This block of the rotor with the coils: %s V, %s A, %s kW at %s RPM',
        K + 'goggles.reducer_load': 'Puts a load on Create: %s SU, sections and generators: %s',
        K + 'goggles.reducer_gives': 'Turns Create, up to %s SU',
        K + 'goggles.no_magnet': 'No magnets',
        K + 'goggles.magnet': 'Magnets %s',
        K + 'goggles.wires': 'wires: %s / %s',
        K + 'goggles.gives': 'Can give: %s kW',
        K + 'goggles.no_coils': 'No coils at it: two shafts with their ends to the rotor, and wire between them',
        K + 'goggles.gives_own': 'Can give: %s V, %s A, %s kW',
        K + 'goggles.output_own': 'Gives: %s V, %s A, %s kW',
        K + 'goggles.output': 'Gives: %s V (set to %s), %s A, %s kW',
        K + 'goggles.structure': 'Structural generator',
        K + 'goggles.structure_parts': 'Rotor blocks: %s, coils: %s, wires: %s',
        K + 'goggles.brushes': 'Brushes on this shaft: %s, they share the power equally',
        K + 'goggles.rotor_stands': 'Stands still: a reducer turns the rotor, join them with shafts of Create in a straight line',
        K + 'tension.tensioner': 'Click a wire to pull it up. The longer the wire, the more it needs: one for every 4 blocks. With all of them it is nearly straight, a carrying cable makes it quite straight',
        K + 'tension.has': 'This wire needs no more tensioners',
        K + 'configuration.generators': 'Generators',
        K + 'configuration.generatorPower': 'Generator power',
        K + 'configuration.coilAmpsPerBlock': 'Amperes for a wire on a block of a coil',
        K + 'configuration.coilAmpsPerBlock.tooltip': 'How many amperes every wire of a coil gives for each block that the coil is long. The volts come from the speed and the magnets',
        K + 'configuration.generatorPower.tooltip': 'How much stronger the generators are (and harder to turn): 1 = as usual, 2 = twice',
        f'block.{MOD}.power_shaft': 'Generator Section',
        f'block.{MOD}.stator_coil': 'Stator Coil',
        f'block.{MOD}.rotation_reducer': 'Create Reducer 1 : 60',
        f'block.{MOD}.generator': 'Generator Block',
        f'block.{MOD}.tilted_shaft': 'Tilted Shaft',
        K + 'tilted_shaft.hint': 'For coils at the corners of a rotor. Right-click the rotor: it goes to the corner and looks at the rotor. A wrench turns it',
        f'block.{MOD}.impulse_magnetizer': 'Impulse Magnetizer',
        f'block.{MOD}.charged_iron_gold_block': 'Block of Charged Iron-Gold Alloy',
        f'block.{MOD}.charged_netherite_diamond_block': 'Block of Charged Netherite-Diamond Alloy',
        f'item.{MOD}.iron_gold_ingot': 'Iron-Gold Alloy Ingot',
        f'item.{MOD}.charged_iron_gold_ingot': 'Charged Iron-Gold Alloy Ingot',
        f'item.{MOD}.netherite_diamond_ingot': 'Netherite-Diamond Alloy Ingot',
        f'item.{MOD}.charged_netherite_diamond_ingot': 'Charged Netherite-Diamond Alloy Ingot',
        K + 'alloy.hint1': 'An impulse magnetizer charges it on a depot or a belt: 20 kJ an ingot',
        K + 'alloy.hint2': 'An impulse magnetizer charges it on a depot or a belt: 200 kJ an ingot',
        K + 'magnetizer.hint1': 'Click a depot or a belt with it: it goes 2 blocks above, like a press',
        K + 'magnetizer.hint2': 'Join it to a high voltage capacitor with two wires. It fires by itself as soon as there is enough charge',
        K + 'magnetizer.node': 'End of the coil, either polarity',
        K + 'magnetizer.jei': 'Impulse Magnetizing',
        K + 'magnetizer.jei_energy': '%s kJ out of high voltage capacitors for each',
        K + 'goggles.no_capacitor': 'No high voltage capacitor: join both ends of the coil to its contacts',
        K + 'goggles.capacitors': 'High voltage capacitors: %s, voltage: %s V',
        K + 'goggles.charge': 'Stored: %s kJ',
        K + 'goggles.charge_need': 'One ingot needs: %s kJ',
        f'tag.item.{MOD}.industrial_engines': 'Industrial engines',
        f'tag.item.{MOD}.stator_wires': 'Wires for a stator',
    }
    for mk in (1, 2, 3):
        uk[f'item.{MOD}.turbine_mk{mk}'] = 'Турбіна Mk. ' + 'I' * mk
        en[f'item.{MOD}.turbine_mk{mk}'] = 'Turbine Mk. ' + 'I' * mk
        uk[f'item.{MOD}.magnet_mk{mk}'] = 'Магніт Mk. ' + 'I' * mk
        en[f'item.{MOD}.magnet_mk{mk}'] = 'Magnet Mk. ' + 'I' * mk
    for n in INDUSTRIAL:
        uk[f'block.{MOD}.industrial_{n}_engine'] = 'Промисловий двигун ' + n.upper()
        en[f'block.{MOD}.industrial_{n}_engine'] = 'Industrial Engine ' + n.upper()
    lang('uk_ua', uk)
    lang('en_us', en)
    print('done')


if __name__ == '__main__':
    main()
