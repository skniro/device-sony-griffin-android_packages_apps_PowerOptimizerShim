import re, sys

def methods(path, cls):
    txt = open(path, encoding='utf-8', errors='ignore').read()
    blocks = re.split(r"Class descriptor\s*:\s*'", txt)
    for b in blocks:
        if b.startswith(cls + "'"):
            out = []
            for m in re.finditer(r"name\s*:\s*'([^']+)'\s*\n\s*type\s*:\s*'([^']+)'", b):
                if m.group(2).startswith('('):
                    out.append((m.group(1), m.group(2)))
            return out
    return None

c = methods(sys.argv[1], 'Lcom/sonymobile/cta/util/IPowerOptimizerInterface;')
s = methods(sys.argv[2], 'Lcom/sonymobile/cta/util/IPowerOptimizerInterface;')
print('client methods', len(c))
print('shim methods', len(s))
ci = {n: t for n, t in c}
si = {n: t for n, t in s}
ok = len(c) == len(s)
for n, t in c:
    if si.get(n) != t:
        print('DIFF/MISSING', n, t, 'shim=', si.get(n))
        ok = False
for n, t in s:
    if n not in ci:
        print('EXTRA', n, t)
        ok = False
print('MATCH' if ok else 'MISMATCH')
