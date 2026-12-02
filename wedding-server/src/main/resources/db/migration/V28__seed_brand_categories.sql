UPDATE content_category
SET status = 'ACTIVE', is_deleted = FALSE, deleted_at = NULL, parent_id = NULL, sort_order = 10
WHERE name = '主题妆造';
UPDATE content_category
SET status = 'ACTIVE', is_deleted = FALSE, deleted_at = NULL, parent_id = NULL, sort_order = 20
WHERE name = '美妆私教';
UPDATE content_category
SET status = 'ACTIVE', is_deleted = FALSE, deleted_at = NULL, parent_id = NULL, sort_order = 30
WHERE name = '色彩分析';
UPDATE content_category
SET status = 'ACTIVE', is_deleted = FALSE, deleted_at = NULL, parent_id = NULL, sort_order = 40
WHERE name = '风格诊断';
UPDATE content_category
SET status = 'ACTIVE', is_deleted = FALSE, deleted_at = NULL, parent_id = NULL, sort_order = 50
WHERE name = '服装搭配';
UPDATE content_category
SET status = 'ACTIVE', is_deleted = FALSE, deleted_at = NULL, parent_id = NULL, sort_order = 60
WHERE name = '女子塑性';
UPDATE content_category
SET status = 'ACTIVE', is_deleted = FALSE, deleted_at = NULL, parent_id = NULL, sort_order = 70
WHERE name = '摄影摄像';
UPDATE content_category
SET status = 'ACTIVE', is_deleted = FALSE, deleted_at = NULL, parent_id = NULL, sort_order = 80
WHERE name = '空间收纳';
UPDATE content_category
SET status = 'ACTIVE', is_deleted = FALSE, deleted_at = NULL, parent_id = NULL, sort_order = 90
WHERE name = '美甲美睫';
UPDATE content_category
SET status = 'ACTIVE', is_deleted = FALSE, deleted_at = NULL, parent_id = NULL, sort_order = 100
WHERE name = '女性成长主题沙龙';

INSERT INTO content_category (name, sort_order, status, created_by, updated_by, parent_id)
SELECT '主题妆造', 10, 'ACTIVE', u.id, u.id, NULL FROM sys_user u
WHERE NOT EXISTS (SELECT 1 FROM content_category c WHERE c.name = '主题妆造') ORDER BY u.id LIMIT 1;
INSERT INTO content_category (name, sort_order, status, created_by, updated_by, parent_id)
SELECT '美妆私教', 20, 'ACTIVE', u.id, u.id, NULL FROM sys_user u
WHERE NOT EXISTS (SELECT 1 FROM content_category c WHERE c.name = '美妆私教') ORDER BY u.id LIMIT 1;
INSERT INTO content_category (name, sort_order, status, created_by, updated_by, parent_id)
SELECT '色彩分析', 30, 'ACTIVE', u.id, u.id, NULL FROM sys_user u
WHERE NOT EXISTS (SELECT 1 FROM content_category c WHERE c.name = '色彩分析') ORDER BY u.id LIMIT 1;
INSERT INTO content_category (name, sort_order, status, created_by, updated_by, parent_id)
SELECT '风格诊断', 40, 'ACTIVE', u.id, u.id, NULL FROM sys_user u
WHERE NOT EXISTS (SELECT 1 FROM content_category c WHERE c.name = '风格诊断') ORDER BY u.id LIMIT 1;
INSERT INTO content_category (name, sort_order, status, created_by, updated_by, parent_id)
SELECT '服装搭配', 50, 'ACTIVE', u.id, u.id, NULL FROM sys_user u
WHERE NOT EXISTS (SELECT 1 FROM content_category c WHERE c.name = '服装搭配') ORDER BY u.id LIMIT 1;
INSERT INTO content_category (name, sort_order, status, created_by, updated_by, parent_id)
SELECT '女子塑性', 60, 'ACTIVE', u.id, u.id, NULL FROM sys_user u
WHERE NOT EXISTS (SELECT 1 FROM content_category c WHERE c.name = '女子塑性') ORDER BY u.id LIMIT 1;
INSERT INTO content_category (name, sort_order, status, created_by, updated_by, parent_id)
SELECT '摄影摄像', 70, 'ACTIVE', u.id, u.id, NULL FROM sys_user u
WHERE NOT EXISTS (SELECT 1 FROM content_category c WHERE c.name = '摄影摄像') ORDER BY u.id LIMIT 1;
INSERT INTO content_category (name, sort_order, status, created_by, updated_by, parent_id)
SELECT '空间收纳', 80, 'ACTIVE', u.id, u.id, NULL FROM sys_user u
WHERE NOT EXISTS (SELECT 1 FROM content_category c WHERE c.name = '空间收纳') ORDER BY u.id LIMIT 1;
INSERT INTO content_category (name, sort_order, status, created_by, updated_by, parent_id)
SELECT '美甲美睫', 90, 'ACTIVE', u.id, u.id, NULL FROM sys_user u
WHERE NOT EXISTS (SELECT 1 FROM content_category c WHERE c.name = '美甲美睫') ORDER BY u.id LIMIT 1;
INSERT INTO content_category (name, sort_order, status, created_by, updated_by, parent_id)
SELECT '女性成长主题沙龙', 100, 'ACTIVE', u.id, u.id, NULL FROM sys_user u
WHERE NOT EXISTS (SELECT 1 FROM content_category c WHERE c.name = '女性成长主题沙龙') ORDER BY u.id LIMIT 1;

UPDATE content_category
SET sort_order = 110
WHERE name = '婚礼定制' AND is_deleted = FALSE;
