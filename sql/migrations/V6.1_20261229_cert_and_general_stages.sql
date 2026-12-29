-- v6.1 补齐 CERT（职业考证）与 GENERAL（通用学习）示范方向及科目（幂等，MySQL 8.0）

INSERT INTO biz_major (major_name, stage_code, stage_name, sort_order, description, status)
SELECT '职业考证通用基础', 'CERT', '职业考证', 10, '覆盖项目管理、法规通识、信息安全与财务基础高频考点', '0'
WHERE NOT EXISTS (SELECT 1 FROM biz_major WHERE major_name = '职业考证通用基础');

INSERT INTO biz_major (major_name, stage_code, stage_name, sort_order, description, status)
SELECT '高效学习与认知模型', 'GENERAL', '通用学习', 10, '覆盖间隔重复、费曼学习法、时间管理与思维模型', '0'
WHERE NOT EXISTS (SELECT 1 FROM biz_major WHERE major_name = '高效学习与认知模型');

INSERT INTO biz_subject (subject_id, major_id, subject_name, order_num)
SELECT 401, major_id, '职业考证通用', 1 FROM biz_major WHERE major_name = '职业考证通用基础'
  AND NOT EXISTS (SELECT 1 FROM biz_subject WHERE subject_id = 401);

INSERT INTO biz_subject (subject_id, major_id, subject_name, order_num)
SELECT 501, major_id, '高效学习与认知', 1 FROM biz_major WHERE major_name = '高效学习与认知模型'
  AND NOT EXISTS (SELECT 1 FROM biz_subject WHERE subject_id = 501);
