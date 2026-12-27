# -*- coding: utf-8 -*-
"""Dump entity source for Phase 4 Task 4.3 VO authoring."""
import os
import sys

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = os.path.join(ROOT, 'card-learn-boot', 'src', 'main', 'java')

TARGETS = sys.argv[1:] or [
    'SysConfig', 'SysRole', 'SysMenu', 'SysOperLog', 'SysRequestLog',
    'BizCard', 'BizCardDraft', 'BizFeedback', 'BizTag', 'BizMajor',
    'BizUserProgress',
]


def find(name):
    for dirpath, _dirnames, filenames in os.walk(JAVA):
        if name + '.java' in filenames:
            return os.path.join(dirpath, name + '.java')
    return None


def main():
    for name in TARGETS:
        path = find(name)
        print('=' * 30, name, '->', os.path.relpath(path, JAVA) if path else 'MISSING')
        if path:
            with open(path, encoding='utf-8') as fh:
                print(fh.read())
        print()


if __name__ == '__main__':
    main()
