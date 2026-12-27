import io, os, re, sys

BASE = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
paths = []
for root, dirs, files in os.walk(os.path.join(BASE, 'card-mini')):
    dirs[:] = [d for d in dirs if d not in ('node_modules', '.git')]
    for f in files:
        if f.endswith('.wxml'):
            paths.append(os.path.join(root, f))

EMOJI = re.compile(
    '[\U0001F300-\U0001FAFF\u2699\u26A0\u2705\u274C\u2714\u2716\u2728\u2B50\u2764\u270F\u2611\u2610\u25B6\u25C0\u2b06\u2b07\u2192\u2190\U0001F000-\U0001F2FF]'
)

for p in paths:
    with io.open(p, 'r', encoding='utf-8-sig') as fh:
        text = fh.read()
    for i, line in enumerate(text.splitlines(), 1):
        for m in EMOJI.finditer(line):
            ch = m.group(0)
            print('EMOJI %s:%d U+%04X %r | %s' % (os.path.relpath(p, BASE), i, ord(ch), ch, line.strip()[:150]))
print('SCAN DONE, files=%d' % len(paths))
