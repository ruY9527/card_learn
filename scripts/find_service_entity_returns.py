# -*- coding: utf-8 -*-
"""List service interface methods whose return type mentions a given entity name."""
import os
import re
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = os.path.join(ROOT, 'card-learn-boot', 'src', 'main', 'java')

DECL_RE = re.compile(r'^\s{0,8}(?!\*|/|@|import|package)([\w<>,\[\]\.\? ]+?)\s+(\w+)\s*\(([^;]*)\)\s*;', re.M)


def main():
    targets = sys.argv[1:]
    for dirpath, _dirnames, filenames in os.walk(JAVA):
        for name in sorted(filenames):
            if not (name.startswith('I') or name.endswith('Service.java')):
                continue
            path = os.path.join(dirpath, name)
            with open(path, encoding='utf-8') as fh:
                text = fh.read()
            if 'interface' not in text:
                continue
            rel = os.path.relpath(path, JAVA)
            for match in DECL_RE.finditer(text):
                ret = match.group(1).strip()
                hit = [t for t in targets if re.search(r'\b' + t + r'\b', ret)]
                if hit:
                    print('%-64s %-34s %-46s %s'
                          % (rel, match.group(2), ret, ','.join(hit)))


if __name__ == '__main__':
    main()
