# -*- coding: utf-8 -*-
"""Report mapper XML column-list fragment usage and remaining SELECT *."""
import os
import re

BASE = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
    'card-learn-boot', 'src', 'main', 'resources', 'mapper')

FRAG = 'Base_Column_List'


def main():
    total_star = 0
    print('%-48s %-6s %-5s %-6s %s' % ('file', 'frag', 'incl', 'stmts', 'sql'))
    for dirpath, _dirnames, filenames in os.walk(BASE):
        for name in sorted(filenames):
            if not name.endswith('.xml'):
                continue
            path = os.path.join(dirpath, name)
            with open(path, encoding='utf-8') as fh:
                text = fh.read()
            stars = len(re.findall(r'SELECT\s+\*', text, re.I))
            total_star += stars
            has_frag = ('id="%s"' % FRAG) in text
            includes = text.count('include refid="%s"' % FRAG)
            stmts = len(re.findall(r'<(?:select|update|insert|delete)\b', text))
            sqls = len(re.findall(r'<sql\b', text))
            print('%-48s %-6s %-5d %-6d %d'
                  % (os.path.relpath(path, BASE), has_frag, includes, stmts, sqls))
    print()
    print('TOTAL SELECT *:', total_star)


if __name__ == '__main__':
    main()
