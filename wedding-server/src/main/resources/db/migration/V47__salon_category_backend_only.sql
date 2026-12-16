-- 女性成长主题沙龙：只后台可选、不上首页
-- 分类恢复 ACTIVE（后台下拉/校验只认 ACTIVE），show_on_home=0 使首页 offerings/服务目录排除它，首页保持 10 个项目
ALTER TABLE content_category ADD COLUMN show_on_home BOOLEAN NOT NULL DEFAULT TRUE COMMENT '是否在首页项目展示';
UPDATE content_category SET status = 'ACTIVE', show_on_home = FALSE WHERE name = '女性成长主题沙龙';
