#!/usr/bin/env python3
"""Checks the stripped (release) build on an emulator: installs it over the debug build and uses the main screens."""
import os, re, subprocess, sys, time, xml.etree.ElementTree as ET
os.makedirs('out/screens', exist_ok=True); PKG = 'com.pmpmastery.ai'; log = []
def sh(*a): return subprocess.run(['adb', *a], capture_output=True, text=True, timeout=180).stdout
def note(s): print(s, flush=True); log.append(s); open('out/smoke.txt', 'w').write('\n'.join(log))
def nodes():
    for _ in range(5):
        sh('shell', 'uiautomator', 'dump', '/sdcard/ui.xml'); x = sh('exec-out', 'cat', '/sdcard/ui.xml')
        if x.startswith('<?xml'):
            out = []
            for n in ET.fromstring(x.encode()).iter('node'):
                b = list(map(int, re.findall(r'\d+', n.get('bounds'))))
                out.append((n.get('text') or n.get('content-desc') or '', (b[0] + b[2]) // 2, (b[1] + b[3]) // 2, n))
            return out
        time.sleep(2)
    return []
def tap(x, y): sh('shell', 'input', 'tap', str(x), str(y)); time.sleep(1.5)
def swipe(): sh('shell', 'input', 'swipe', '540', '1700', '540', '800', '300'); time.sleep(1)
def find(s, wait=30, scroll=False, last=False):
    end = time.time() + wait
    while True:
        m = [n for n in nodes() if s.lower() in n[0].lower()]
        if m: return m[-1 if last else 0]
        if time.time() > end: return None
        if scroll: swipe()
        time.sleep(1)
def shot(n): open(f'out/screens/{n}.png', 'wb').write(subprocess.run(['adb', 'exec-out', 'screencap', '-p'], capture_output=True).stdout)
def see(s, wait=30, scroll=False):
    n = find(s, wait, scroll)
    if not n: shot('failed'); note(f'FAIL: did not see "{s}". On screen: ' + ' | '.join(x[0] for x in nodes() if x[0])[:900]); finish(1)
    return n
def press(s, wait=30, scroll=False, last=False):
    see(s, wait, scroll); n = find(s, 5, False, last); tap(n[1], n[2])
def start(): sh('shell', 'am', 'force-stop', PKG); sh('shell', 'am', 'start', '-W', '-n', PKG + '/.app.MainActivity')
def finish(rc):
    crash = sh('logcat', '-d', '-v', 'time'); bad = [l for l in crash.splitlines() if re.search('FATAL EXCEPTION|Fatal signal|E/AndroidRuntime', l)]
    open('out/logcat.txt', 'w').write('\n'.join([l for l in crash.splitlines() if re.search('AndroidRuntime|pmpmastery|FATAL', l)][-500:]))
    if bad: note('FAIL: crash in log: ' + '\n'.join(bad[:10])); rc = 1
    note('RESULT: ' + ('PASS' if rc == 0 else 'FAIL')); sys.exit(rc)

sh('logcat', '-c'); sh('shell', 'settings', 'put', 'secure', 'immersive_mode_confirmations', 'confirmed'); sh('shell', 'settings', 'put', 'global', 'hide_error_dialogs', '1')
sh('push', 'app/src/androidTest/assets/sample.pdf', '/sdcard/Download/sample.pdf'); sh('shell', 'content', 'call', '--method', 'scan_volume', '--uri', 'content://media', '--arg', 'external_primary'); time.sleep(5)
note(sh('install', '-r', 'app/build/outputs/apk/debug/app-debug.apk').strip())
start(); see('Today', 180)
press('Make a study plan', scroll=True); see('When is your exam'); press('60 days', scroll=True); press('Build my plan', scroll=True); see('days to go', 60)
note('ok: old build set up with a study plan')
r = sh('install', '-r', 'app/build/outputs/apk/release/app-release.apk').strip(); note(r)
if 'Success' not in r: finish(1)
start(); see('until your exam', 180); shot('01-home-after-update'); note('ok: small build installs over the old one and keeps the study plan')
press('Practice', last=True); press('Quick 10', scroll=True); see('Skip', 60); shot('02-question')
# choose the first answer row below the question text, then check it
opts = [n for n in nodes() if n[3].get('clickable') == 'true' and 450 < n[2] < 1950]
if opts: tap(opts[0][1], opts[0][2])
n = find('answer', 5)
if n: tap(n[1], n[2])
see('orrect', 20, True); shot('03-answered'); note('ok: practice question answered and marked')
start(); press('Mock exam', 90, last=True); press('Start full exam', scroll=True) if find('Start full exam', 10) else None
if find('Start', 5): press('Start', last=True)
see('of 180', 90); shot('04-exam'); note('ok: 180-question exam builds')
start(); press('Learn', 90, last=True); see('lessons finished'); note('ok: lessons')
start(); press('Tutor', 90, last=True); see('Offline', 30); f = [n for n in nodes() if n[3].get('class') == 'android.widget.EditText']
tap(f[0][1], f[0][2]); sh('shell', 'input', 'text', 'What%sis%sa%sservant%sleader'); sh('shell', 'input', 'keyevent', '66'); time.sleep(1)
if not find('obstacles', 5): press('Send')
see('obstacles', 30); shot('05-tutor'); note('ok: tutor answers')
start(); press('Open menu', 90); press('Library', scroll=False); see('Add books', 30, True); press('Add books'); time.sleep(3)
if not find('sample.pdf', 8):
    note('picker folder is empty; opening device storage. file: ' + sh('shell', 'ls', '-l', '/sdcard/Download').strip())
    press('Show roots', 10); time.sleep(2); note('roots: ' + ' | '.join(x[0] for x in nodes() if x[0]))
    r = find('sdk', 5) or find('x86', 5) or find('Android SDK', 5)
    if r:
        tap(r[1], r[2]); press('Download', 15, True)
    else:
        press('Recent', 10)
press('sample.pdf', 20); time.sleep(2)
for b in ('Select', 'Open'):
    n = find(b, 3)
    if n and n[0].strip().lower() == b.lower(): tap(n[1], n[2]); break
time.sleep(8); see('sample', 60, True); shot('06-library'); press('sample'); see('1 of 5', 30); shot('07-reader'); press('Show text'); see('Ventilation', 30); note('ok: a PDF is added, read and opened')
finish(0)
