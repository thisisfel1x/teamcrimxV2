"""chunklist.py list <region dir>  -> prints chunk x z of every chunk
   chunklist.py forceload <region dir> -> forceload commands (block coords, rows of <=256 chunks)
   chunklist.py keep <region dir> <list file> -> removes chunks not in the list, prints versions"""
import sys, os, struct, collections
sys.path.insert(0, os.path.dirname(os.path.abspath(__file__)))
mode, region = sys.argv[1], sys.argv[2]
def coords():
    for name in sorted(os.listdir(region)):
        if not name.endswith('.mca'): continue
        _, rx, rz, _ = name.split('.')
        with open(os.path.join(region, name), 'rb') as f:
            head = f.read(4096)
        for i in range(1024):
            if struct.unpack('>I', head[i*4:i*4+4])[0]:
                yield int(rx) * 32 + i % 32, int(rz) * 32 + i // 32, name, i
if mode == 'list':
    for x, z, _, _ in coords(): print(x, z)
elif mode == 'forceload':
    rows = collections.defaultdict(list)
    for x, z, _, _ in coords(): rows[z].append(x)
    for z, xs in sorted(rows.items()):
        xs.sort(); start = prev = xs[0]
        for x in xs[1:] + [None]:
            if x is not None and x == prev + 1 and x - start < 255: prev = x; continue
            print(f"forceload add {start*16} {z*16} {prev*16+15} {z*16+15}")
            if x is not None: start = prev = x
elif mode == 'keep':
    wanted = {tuple(map(int, l.split())) for l in open(sys.argv[3]) if l.strip()}
    drop = collections.defaultdict(list)
    for x, z, name, i in coords():
        if (x, z) not in wanted: drop[name].append(i)
    for name, idx in drop.items():
        with open(os.path.join(region, name), 'r+b') as f:
            for i in idx:
                f.seek(i*4); f.write(b'\0'*4); f.seek(4096+i*4); f.write(b'\0'*4)
    print('removed', sum(len(v) for v in drop.values()))
