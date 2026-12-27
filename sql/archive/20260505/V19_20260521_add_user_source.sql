-- 用户来源字段
ALTER TABLE `sys_user` ADD COLUMN `source` varchar(20) NOT NULL DEFAULT 'email' COMMENT '用户来源: email=邮箱注册, admin=管理员添加, init=系统初始化' AFTER `del_flag`;

-- 将已有admin账号标记为init来源
UPDATE `sys_user` SET `source` = 'init' WHERE `username` = 'admin';
