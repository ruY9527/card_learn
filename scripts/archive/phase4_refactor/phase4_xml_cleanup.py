# -*- coding: utf-8 -*-
"""Phase 4 Task 4.2 收尾：
1) 删除纯空 XML（仅 namespace，无任何语句/resultMap），其 Mapper 仅使用 MyBatis-Plus 内置方法。
2) 为保留聚合 CASE WHEN / 窗口函数的 XML 补充「为何留在 SQL 层」的说明注释。
"""
import os
import re

ROOT = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
XML_BASE = os.path.join(ROOT, 'card-learn-boot', 'src', 'main', 'resources', 'mapper')

STMT_RE = re.compile(r'<(?:select|update|insert|delete|resultMap)\b')

RETAIN_NOTES = {
    'learning/BizUserProgressMapper.xml': (
        'CASE WHEN 说明：本文件的 CASE WHEN 均为集合级条件计数（按 status 分桶统计卡片数），\n'
        '    属于一次性聚合，若下沉到 Service 层需把整表行数据拉回内存再遍历，会放大 IO 与内存开销。\n'
        '    status 取值与 StudyStatus 枚举（common.constant.StudyStatus）一一对应：0 未学 / 1 模糊 / 2 掌握。'
    ),
    'incentive/BizGoalRecordMapper.xml': (
        'CASE WHEN 说明：selectWeekRecords 的 CASE WHEN 是行转列（把同一 goal_date 的\n'
        '    daily_learn / daily_master 两条记录透视成一行），依赖 GROUP BY 在同一结果集内完成，\n'
        '    无法在 Service 层等价实现而不引入额外查询。goal_type 取值与 AppConstants.GOAL_TYPE_* 一致。'
    ),
    'incentive/BizUserLevelMapper.xml': (
        '窗口函数说明：ROW_NUMBER() OVER 与相关子查询用于计算全表排名，属于数据库擅长的集合运算，\n'
        '    下沉到 Service 层需要把全部用户等级数据加载到内存排序，不具备可行性。\n'
        '    rank 为 MySQL 关键字，已用反引号转义；排名口径与 RankingService 的分页 total 保持一致。'
    ),
}


def main():
    removed = []
    annotated = []

    # 1) 删除纯空 XML
    for dirpath, _dirnames, filenames in os.walk(XML_BASE):
        for name in sorted(filenames):
            if not name.endswith('.xml'):
                continue
            path = os.path.join(dirpath, name)
            with open(path, encoding='utf-8') as fh:
                text = fh.read()
            if STMT_RE.search(text):
                continue
            os.remove(path)
            removed.append(os.path.relpath(path, XML_BASE))

    # 2) 补说明注释
    for rel, note in RETAIN_NOTES.items():
        path = os.path.join(XML_BASE, rel.replace('/', os.sep))
        if not os.path.exists(path):
            annotated.append('MISSING %s' % rel)
            continue
        with open(path, encoding='utf-8') as fh:
            text = fh.read()
        if '说明：' in text:
            annotated.append('SKIP %s' % rel)
            continue
        match = re.search(r'(<mapper\s+namespace="[^"]+"\s*>\s*\r?\n)', text)
        if not match:
            annotated.append('NO-OPEN %s' % rel)
            continue
        block = '\n    <!--\n    %s\n    -->\n' % note
        pos = match.end()
        text = text[:pos] + block + text[pos:]
        with open(path, 'w', encoding='utf-8', newline='\n') as fh:
            fh.write(text)
        annotated.append('ANNOTATED %s' % rel)

    print('REMOVED:', removed)
    print('ANNOTATED:', annotated)


if __name__ == '__main__':
    main()
