# -*- coding: utf-8 -*-
"""扫描源码中的中文乱码文件（mojibake / 替换字符）。"""
import os
import sys

ROOT = r"D:\coding\github_self\card_learn\card-learn-boot\src"

GBK_MARKERS = ['锛', '銆', '鐨', '璇', '鏌', '鍒', '鑾', '闂', '灏', '鏂', '浠', '瀵',
               '缂', '鍔', '鏄', '涓', '鍗', '鐐', '妫', '鏁', '瀹', '鐢', '鍙', '绋',
               '璁', '瘎', '鏃', '鏈', '澶', '瀛', '鍜', '鎴', '闁', '閻', '缁', '寮']


def suspicious(ch):
    code = ord(ch)
    if code == 0xFFFD:
        return True
    # 希伯来文/西里尔等被误用的区段（UTF-8 中文被当作单字节重新编码后的典型产物）
    if 0x0590 <= code <= 0x05FF:
        return True
    if 0x0400 <= code <= 0x04FF:
        return True
    if 0xE000 <= code <= 0xF8FF:
        return True
    return False


def main():
    bad = []
    for dirpath, _, filenames in os.walk(ROOT):
        for name in filenames:
            if not (name.endswith('.java') or name.endswith('.xml')):
                continue
            path = os.path.join(dirpath, name)
            raw = open(path, 'rb').read()
            if raw.startswith(b'\xef\xbb\xbf'):
                raw = raw[3:]
            try:
                text = raw.decode('utf-8')
            except UnicodeDecodeError:
                bad.append((os.path.relpath(path, ROOT), 'DECODE_ERROR', 0))
                continue
            hits = sum(1 for ch in text if suspicious(ch))
            gbk = sum(1 for ch in text if ch in GBK_MARKERS)
            if hits or gbk:
                bad.append((os.path.relpath(path, ROOT), 'mojibake', hits + gbk))
    for item in sorted(bad):
        print('%s | %s | %d' % item)
    print('TOTAL BAD FILES: %d' % len(bad))
    return 0 if not bad else 1


if __name__ == '__main__':
    sys.exit(main())
