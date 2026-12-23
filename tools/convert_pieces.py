"""Converts the cburnett SVG piece set (lichess, GPLv2+/BSD) to Android VectorDrawables.
Usage: python3 convert_pieces.py <svg_dir> <out_res_drawable_dir>
Produces pc_{w,b,g}_{p,n,b,r,q,k}.xml  (w = white, b = black, g = gray)"""
import re, sys, os
import xml.etree.ElementTree as ET

NUM = re.compile(r'[-+]?(?:\d*\.\d+|\d+\.?)(?:[eE][-+]?\d+)?')
ARITY = dict(M=2, L=2, H=1, V=1, C=6, S=4, Q=4, T=2, A=7, Z=0)

def norm_path(d):
    out, i, n = [], 0, len(d)
    cmd = None
    first = True
    while i < n:
        c = d[i]
        if c in ' ,\t\n\r':
            i += 1; continue
        if c.isalpha():
            cmd = c; i += 1
            if cmd in 'zZ':
                out.append('Z'); cmd = None
            continue
        if cmd is None:
            raise ValueError('bad path ' + d)
        ar = ARITY[cmd.upper()]
        vals = []
        for k in range(ar):
            while i < n and d[i] in ' ,\t\n\r': i += 1
            if cmd.upper() == 'A' and k in (3, 4):
                vals.append(d[i]); i += 1          # flag: exactly one char
            else:
                m = NUM.match(d, i)
                vals.append(m.group(0)); i = m.end()
        out.append(cmd + ' ' + ' '.join(vals))
        if cmd == 'M': cmd = 'L'
        elif cmd == 'm': cmd = 'l'
    return ' '.join(out)

def circle_path(cx, cy, r):
    return norm_path(f'M{cx-r} {cy}a{r} {r} 0 1 0 {2*r} 0a{r} {r} 0 1 0 {-2*r} 0z')

def flatten(svg_text):
    root = ET.fromstring(svg_text)
    paths = []
    def walk(el, inh):
        st = dict(inh)
        for k in ('fill', 'stroke', 'stroke-width', 'stroke-linecap', 'stroke-linejoin', 'fill-rule'):
            if k in el.attrib: st[k] = el.attrib[k]
        tag = el.tag.split('}')[1]
        if tag == 'path':
            paths.append((norm_path(el.attrib['d']), st))
        elif tag == 'circle':
            paths.append((circle_path(float(el.attrib['cx']), float(el.attrib['cy']), float(el.attrib['r'])), st))
        for ch in el: walk(ch, st)
    walk(root, {'fill': '#000', 'stroke': 'none', 'stroke-width': '1', 'stroke-linecap': 'butt',
                'stroke-linejoin': 'miter', 'fill-rule': 'nonzero'})
    return paths

def argb(c):
    c = c.lower()
    if c == 'none': return None
    if len(c) == 4: c = '#' + ''.join(ch * 2 for ch in c[1:])
    return '#FF' + c[1:].upper()

def to_vector(paths, recolor=None):
    lines = ['<?xml version="1.0" encoding="utf-8"?>',
             '<vector xmlns:android="http://schemas.android.com/apk/res/android"',
             '    android:width="45dp" android:height="45dp"',
             '    android:viewportWidth="45" android:viewportHeight="45">']
    for d, st in paths:
        fill = st['fill']
        if recolor and fill.lower() in ('#fff', '#ffffff'): fill = recolor
        f, s = argb(fill), argb(st['stroke'])
        a = [f'android:pathData="{d}"']
        if f: a.append(f'android:fillColor="{f}"')
        if st['fill-rule'] == 'evenodd': a.append('android:fillType="evenOdd"')
        if s:
            a.append(f'android:strokeColor="{s}"')
            a.append(f'android:strokeWidth="{st["stroke-width"]}"')
            a.append(f'android:strokeLineCap="{st["stroke-linecap"]}"')
            a.append(f'android:strokeLineJoin="{st["stroke-linejoin"]}"')
            a.append('android:strokeMiterLimit="4"')
        lines.append('    <path ' + '\n          '.join(a) + '/>')
    lines.append('</vector>')
    return '\n'.join(lines)

if __name__ == '__main__':
    src, dst = sys.argv[1], sys.argv[2]
    GRAY = '#9AA4B0'
    for t in 'kqrbnp':
        w = flatten(open(f'{src}/w{t.upper()}.svg').read())
        b = flatten(open(f'{src}/b{t.upper()}.svg').read())
        open(f'{dst}/pc_w_{t}.xml', 'w').write(to_vector(w))
        open(f'{dst}/pc_b_{t}.xml', 'w').write(to_vector(b))
        open(f'{dst}/pc_g_{t}.xml', 'w').write(to_vector(w, recolor=GRAY))
    print('ok')
