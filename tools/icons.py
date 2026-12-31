"""Converts Lucide SVG icons (ISC licence) to Android vector drawables. Usage: icons.py <lucide icons folder>"""
import re, sys
import xml.etree.ElementTree as E
N = "house book-open square-pen timer message-circle chart-column library layers calculator compass calendar-days rotate-ccw database settings menu search bookmark flag grid-3x3 chevron-left chevron-right chevron-down chevron-up grip-vertical check x play coffee upload download pencil trash-2 star external-link cpu wifi-off shield-check bell file-text plus arrow-left lightbulb circle-alert target send notebook-pen shuffle trending-up clock circle-help list-checks scale pickaxe".split()
f = lambda a, k, d=0: float(a.get(k, d))
for n in N:
    P = []
    for e in E.parse(f'{sys.argv[1]}/{n}.svg').getroot().iter():
        t = e.tag.split('}')[-1]; a = e.attrib
        if t == 'path': P.append(a['d'])
        elif t == 'circle': x, y, r = f(a, 'cx'), f(a, 'cy'), f(a, 'r'); P.append(f'M{x-r},{y}a{r},{r} 0 1,0 {2*r},0a{r},{r} 0 1,0 {-2*r},0z')
        elif t == 'line': P.append(f"M{a['x1']},{a['y1']}L{a['x2']},{a['y2']}")
        elif t in ('polyline', 'polygon'): p = re.split(r'[ ,]+', a['points'].strip()); P.append('M' + 'L'.join(f'{p[i]},{p[i+1]}' for i in range(0, len(p), 2)) + ('z' if t == 'polygon' else ''))
        elif t == 'rect': x, y, w, h, r = f(a, 'x'), f(a, 'y'), f(a, 'width'), f(a, 'height'), f(a, 'rx'); P.append(f'M{x+r},{y}h{w-2*r}a{r},{r} 0 0,1 {r},{r}v{h-2*r}a{r},{r} 0 0,1 {-r},{r}h{-(w-2*r)}a{r},{r} 0 0,1 {-r},{-r}v{-(h-2*r)}a{r},{r} 0 0,1 {r},{-r}z')
    open(f"app/src/main/res/drawable/i_{n.replace('-', '_')}.xml", 'w').write('<vector xmlns:android="http://schemas.android.com/apk/res/android" android:width="24dp" android:height="24dp" android:viewportWidth="24" android:viewportHeight="24">\n' + ''.join(f'    <path android:strokeColor="#FF000000" android:strokeWidth="1.8" android:strokeLineCap="round" android:strokeLineJoin="round" android:pathData="{p}" />\n' for p in P) + '</vector>\n')
print(len(N), 'icons')
