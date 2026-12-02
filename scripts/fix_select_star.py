# -*- coding: utf-8 -*-
"""Phase 4 Task 4.2: replace `SELECT *` with `<sql id="Base_Column_List">` includes."""
import os
import re

BASE = os.path.join(
    os.path.dirname(os.path.dirname(os.path.abspath(__file__))),
    'card-learn-boot', 'src', 'main', 'resources', 'mapper')

COLS = {
    'biz_feedback': 'id, user_id, card_id, major_id, subject_id, type, rating, content, contact, images, status, admin_reply, create_time, update_time, create_by, update_by',
    'biz_card': 'card_id, subject_id, front_content, back_content, difficulty_level, audit_status, create_by, audit_user_id, audit_time, audit_remark, del_flag, create_time, update_time, update_by',
    'biz_major': 'major_id, major_name, description, status, create_time, update_time, create_by, update_by',
    'biz_tag': 'tag_id, tag_name, subject_id, create_by, update_by',
    'biz_learning_streak': 'id, user_id, current_streak, longest_streak, last_study_date, total_days, update_time, create_by, update_by',
    'biz_review_plan': 'id, user_id, card_id, scheduled_date, status, actual_review_date, sm2_quality, create_time, update_time, create_by, update_by',
    'biz_study_history': 'id, user_id, card_id, status, source, create_time, create_by, update_by',
    'biz_user_device': 'id, user_id, device_token, device_type, push_enabled, last_active_time, create_time, update_time, create_by, update_by',
    'biz_user_progress': 'id, user_id, card_id, status, ease_factor, repetitions, interval_days, next_review_time, update_time, create_by, update_by',
    'biz_weak_point': 'id, user_id, card_id, error_count, last_error_time, status, created_at, updated_at',
    'biz_daily_stats_snapshot': 'id, user_id, stats_date, total_cards, new_mastered, forgotten, study_duration, mastery_rate, created_at',
    'sys_config': 'id, config_key, config_value, config_name, config_type, description, create_time, update_time, create_by, update_by',
    'sys_oper_log': 'oper_id, title, business_type, method, request_method, operator_type, oper_name, oper_url, oper_param, json_result, status, error_msg, oper_time, create_by, update_by',
    'sys_request_log': 'id, request_method, request_url, class_name, method_name, request_params, response_result, execution_time, status, error_msg, ip_address, user_id, user_name, create_time, create_by, update_by',
    'sys_role': 'role_id, role_name, role_key, status, create_time, create_by, update_by',
    'sys_user': 'user_id, username, password, nickname, email, avatar, status, del_flag, source, create_by, create_time, update_by, update_time',
    'sys_user_role': 'user_id, role_id, create_by, update_by',
}

SEL_STAR = re.compile(r'SELECT\s+\*\s+FROM\s+(\w+)', re.I)
MAPPER_OPEN = re.compile(r'(<mapper\s+namespace="[^"]+"\s*>\s*\r?\n)')


def main():
    report = []
    for dirpath, _dirnames, filenames in os.walk(BASE):
        for name in sorted(filenames):
            if not name.endswith('.xml'):
                continue
            path = os.path.join(dirpath, name)
            with open(path, 'rb') as fh:
                raw = fh.read()
            text = raw.decode('utf-8')
            if text.startswith('\ufeff'):
                text = text.lstrip('\ufeff')
            if not SEL_STAR.search(text):
                continue
            tables = set(m.group(1).lower() for m in SEL_STAR.finditer(text))
            missing = [t for t in tables if t not in COLS]
            if missing:
                report.append('SKIP %s missing cols %s' % (path, missing))
                continue
            new_text = SEL_STAR.sub(
                lambda m: 'SELECT <include refid="Base_Column_List"/> FROM ' + m.group(1),
                text)
            if 'id="Base_Column_List"' not in new_text:
                table = sorted(tables)[0]
                fragment = ('    <sql id="Base_Column_List">\n        %s\n    </sql>\n\n'
                            % COLS[table])
                match = MAPPER_OPEN.search(new_text)
                if not match:
                    report.append('NO-MAPPER-OPEN %s' % path)
                    continue
                pos = match.end()
                new_text = new_text[:pos] + fragment + new_text[pos:]
            with open(path, 'wb') as fh:
                fh.write(new_text.encode('utf-8'))
            report.append('FIXED %s tables=%s'
                          % (os.path.relpath(path, BASE), sorted(tables)))
    print('\n'.join(report))


if __name__ == '__main__':
    main()
