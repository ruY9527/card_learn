#!/usr/bin/env python3
"""执行 V19 迁移 SQL：sys_user 表添加用户来源字段"""

import mysql.connector

DB_CONFIG = {
    'host': 'localhost',
    'port': 3306,
    'user': 'root',
    'password': '123456',
    'database': 'card_learn',
    'charset': 'utf8mb4',
}

SQL_STATEMENTS = [
    # 添加用户来源字段，默认值 'email'（邮箱注册）
    """ALTER TABLE `sys_user` ADD COLUMN `source` VARCHAR(20) NOT NULL DEFAULT 'email' COMMENT '用户来源: email=邮箱注册, admin=管理员添加, init=系统初始化' AFTER `del_flag`""",

    # 将已有admin账号标记为init来源
    """UPDATE `sys_user` SET `source` = 'init' WHERE `username` = 'admin'""",
]


def run():
    conn = mysql.connector.connect(**DB_CONFIG)
    cursor = conn.cursor()
    try:
        for i, sql in enumerate(SQL_STATEMENTS, 1):
            try:
                cursor.execute(sql)
                print(f"[{i}/{len(SQL_STATEMENTS)}] OK  ({cursor.rowcount} rows affected)")
            except mysql.connector.Error as e:
                if 'Duplicate' in str(e) or 'duplicate' in str(e):
                    print(f"[{i}/{len(SQL_STATEMENTS)}] SKIP (already exists)")
                    conn.commit()
                else:
                    print(f"[{i}/{len(SQL_STATEMENTS)}] ERROR: {e}")
                    conn.rollback()
                    raise
        conn.commit()
        print("\n✅ V19 迁移完成：已添加 source 用户来源字段并初始化已有数据")
    finally:
        cursor.close()
        conn.close()


if __name__ == '__main__':
    run()
