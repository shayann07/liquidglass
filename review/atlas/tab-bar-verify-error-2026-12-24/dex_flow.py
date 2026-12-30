"""python3 dex_flow.py DEXDUMP DEX: follows float and int values through every method and prints each `if-eqz/if-nez/if-<cmp>` that tests a float,
which ART's verifier rejects. Exceptions and switches are not followed, so it can miss a fault but does not invent one."""
import re, subprocess, sys
dump = subprocess.run([sys.argv[1], '-d', sys.argv[2]], stdout=subprocess.PIPE, text=True, errors='replace', check=True).stdout
def params(sig):
    out = []; s = sig[1:sig.index(')')]
    for a, b in re.findall(r'(\[+(?:L[^;]+;|.))|(L[^;]+;|.)', s):
        t = a or b; out.append('F' if t == 'F' else 'W' if t in 'JD' else 'I' if t in 'IZBSC' else 'O')
        if t in 'JD': out.append('W')
    return out
FLOAT = re.compile(r'^(add|sub|mul|div|rem|neg)-float|^(int|long|double)-to-float')
WRITES_NOT = re.compile(r'^(if-|goto|return|invoke|filled-new|fill-|[ias]put|throw|monitor|nop|check-cast|packed-switch$|sparse-switch$)')
def flow(name, sig, static, regs, ins):
    order = [o for o, *_ in ins]; at = {o: i for i, o in enumerate(order)}
    p = ([] if static else ['O']) + params(sig); first = {regs - len(p) + i: t for i, t in enumerate(p)}
    seen = {}; work = [(0, first)]; bad = {}
    while work:
        i, st = work.pop()
        while i < len(ins):
            old = seen.get(i)
            if old is None: seen[i] = dict(st)
            else:
                new = {r: t for r, t in old.items() if st.get(r) == t or (st.get(r) == 'C' and t in 'FI') }
                for r, t in old.items():
                    if t == 'C' and st.get(r) in ('F', 'I'): new[r] = st[r]
                if new == old: break
                seen[i] = new; st = dict(new)
            o, op, a = ins[i]; st = dict(st); v = [int(x) for x in re.findall(r'\bv(\d+)', a.split('//')[0].split(', L')[0])]
            t = re.search(r'\b([0-9a-f]{4,}) // [+-]', a)
            if op.startswith('if-'):
                for r in v:
                    if st.get(r) == 'F': bad[o] = f'{o:04x}: {op} {a.split(" // ")[0]} tests a float in v{r}'
                if t: work.append((at[int(t.group(1), 16)], dict(st)))
            elif op.startswith('goto'):
                i = at[int(t.group(1), 16)]; continue
            elif op.startswith('return') or op == 'throw': break
            elif op.startswith('move-result') or op == 'move-exception':
                r = 'O'
                if op == 'move-result':
                    m = re.search(r':\([^)]*\)(.)', ins[i-1][2]); r = 'F' if m and m.group(1) == 'F' else 'I'
                st[v[0]] = r
                if op.endswith('wide'): st[v[0] + 1] = 'O'
            elif op.startswith('move'):
                st[v[0]] = st.get(v[1], '?')
                if 'wide' in op: st[v[0] + 1] = '?'
            elif not WRITES_NOT.match(op) and v:
                fl = FLOAT.match(op) or re.match(r'^[is]get$', op) and re.search(r':F( |$)', a)
                st[v[0]] = 'F' if fl else 'C' if op.startswith('const') and 'wide' not in op and not re.match('const-(string|class|method)', op) else 'I' if re.search(r'-int|-boolean|cmp|instance-of|array-length|-byte|-short|-char', op) else '?'
                # A comparison takes pairs and writes one int.
                if not op.startswith('cmp') and ('wide' in op or '-long' in op or '-double' in op): st[v[0] + 1] = '?'
            i += 1
    return [bad[k] for k in sorted(bad)]
n = total = 0; name = sig = ''; static = False; regs = 0; ins = []; big = (0, '')
def end():
    global n, total
    if ins:
        n += 1
        for b in flow(name, sig, static, regs, ins): total += 1; print(f'FAULT {name}{sig[:60]}.. registers {regs} at {b}')
for l in dump.splitlines() + ["      name          : ''"]:
    m = re.match(r"\s+name\s+: '(.*)'", l)
    if m: end(); ins = []; name = m.group(1); continue
    m = re.match(r"\s+type\s+: '(\(.*)'", l)
    if m: sig = m.group(1); continue
    m = re.match(r'\s+access\s+: 0x([0-9a-f]+)', l)
    if m: static = bool(int(m.group(1), 16) & 8); continue
    m = re.match(r'\s+registers\s+: (\d+)', l)
    if m: regs = int(m.group(1)); big = max(big, (regs, name)); continue
    m = re.match(r'[0-9a-f]+: .*\|([0-9a-f]{4,}): (\S+)\s?(.*)', l)
    if m and not m.group(2).endswith('-data'): ins.append((int(m.group(1), 16), m.group(2), m.group(3)))
print(f'methods {n}, faults {total}, most registers {big[0]} in {big[1]}')
