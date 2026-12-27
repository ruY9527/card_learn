# -*- coding: utf-8 -*-
"""Phase 4 Task 4.3 前置盘点：
列出所有 Controller 方法签名中直接出现 Entity 类（module.*.model.entity.*）的位置，
以及这些方法对应的 Service 接口签名，作为改造清单。
"""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
JAVA = os.path.join(ROOT, 'card-learn-boot', 'src', 'main', 'java')

ENTITY_PKG = 'com.card.learn.module.'
SIG_RE = re.compile(
    r'public\s+([\w<>,\[\]\. ]+?)\s+(\w+)\s*\(([^)]*)\)',
    re.S)


def collect_entities():
    """返回 Entity 简单名集合。"""
    names = set()
    for dirpath, _dirnames, filenames in os.walk(JAVA):
        if os.sep + os.path.join('model', 'entity') not in dirpath + os.sep:
            continue
        for name in filenames:
            if name.endswith('.java'):
                names.add(name[:-5])
    return names


def main():
    entities = collect_entities()
    print('entities found: %d' % len(entities))
    print()

    hits = []
    for dirpath, _dirnames, filenames in os.walk(JAVA):
        for name in sorted(filenames):
            if not name.endswith('Controller.java'):
                continue
            path = os.path.join(dirpath, name)
            with open(path, encoding='utf-8') as fh:
                text = fh.read()
            rel = os.path.relpath(path, JAVA)
            for match in SIG_RE.finditer(text):
                ret = match.group(1).strip()
                used = [e for e in entities
                        if re.search(r'\b' + e + r'\b', ret)]
                if used:
                    hits.append((rel, match.group(2), ret, ','.join(used)))

    print('=== Controller 返回类型含 Entity ===')
    for rel, method, ret, used in hits:
        print('%-58s %-26s %-42s %s' % (rel, method, ret, used))
    print()
    print('TOTAL: %d' % len(hits))


if __name__ == '__main__':
    main()
