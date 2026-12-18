"""Lists or removes chunks of region files by status.
usage: region.py stats <world>   |   region.py strip <world>   (strip removes chunks that are not fully generated)"""
import sys, os, struct, zlib, gzip, collections

def read_nbt_status(data):
    # minimal NBT walk: find top-level DataVersion and Status
    pos = 0
    def rd(n):
        nonlocal pos
        b = data[pos:pos+n]; pos += n; return b
    def rstr():
        n = struct.unpack('>H', rd(2))[0]; return rd(n).decode('utf-8', 'replace')
    def skip(t):
        nonlocal pos
        if t == 1: pos += 1
        elif t == 2: pos += 2
        elif t == 3: pos += 4
        elif t == 4: pos += 8
        elif t == 5: pos += 4
        elif t == 6: pos += 8
        elif t == 7: n = struct.unpack('>i', rd(4))[0]; pos += n
        elif t == 8: rstr()
        elif t == 9:
            et = rd(1)[0]; n = struct.unpack('>i', rd(4))[0]
            for _ in range(n): skip(et)
        elif t == 10:
            while True:
                tt = rd(1)[0]
                if tt == 0: break
                rstr(); skip(tt)
        elif t == 11: n = struct.unpack('>i', rd(4))[0]; pos += 4 * n
        elif t == 12: n = struct.unpack('>i', rd(4))[0]; pos += 8 * n
    t = rd(1)[0]; rstr()
    assert t == 10
    version, status, level = None, None, False
    while True:
        tt = rd(1)[0]
        if tt == 0: break
        name = rstr()
        if name == 'DataVersion' and tt == 3: version = struct.unpack('>i', rd(4))[0]
        elif name == 'Status' and tt == 8: status = rstr()
        elif name == 'Level' and tt == 10:
            level = True
            while True:  # old format: Status inside Level
                t2 = rd(1)[0]
                if t2 == 0: break
                n2 = rstr()
                if n2 == 'Status' and t2 == 8: status = rstr()
                else: skip(t2)
        else: skip(tt)
    return version, status, level

def chunks(path):
    with open(path, 'rb') as f:
        head = f.read(8192)
        for i in range(1024):
            loc = struct.unpack('>I', head[i*4:i*4+4])[0]
            if loc == 0: continue
            f.seek((loc >> 8) * 4096)
            length, comp = struct.unpack('>IB', f.read(5))
            raw = f.read(length - 1)
            data = zlib.decompress(raw) if comp == 2 else gzip.decompress(raw) if comp == 1 else raw
            yield i, read_nbt_status(data)

mode, world = sys.argv[1], sys.argv[2]
region = os.path.join(world, 'region')
counter = collections.Counter(); removed = 0
for name in sorted(os.listdir(region)):
    if not name.endswith('.mca'): continue
    path = os.path.join(region, name)
    drop = []
    for i, (version, status, level) in chunks(path):
        full = status is None or status.replace('minecraft:', '') in ('full', 'postprocessed')
        counter[(version, status, level)] += 1
        if not full: drop.append(i)
    if mode == 'strip' and drop:
        with open(path, 'r+b') as f:
            for i in drop:
                f.seek(i * 4); f.write(b'\0' * 4)
                f.seek(4096 + i * 4); f.write(b'\0' * 4)
        removed += len(drop)
for key, n in counter.most_common(): print(key, n)
if mode == 'strip': print('removed', removed)
