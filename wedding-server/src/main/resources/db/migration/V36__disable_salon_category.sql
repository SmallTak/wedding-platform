-- 首页项目去掉「女性成长主题沙龙」，保持 10 个项目（5x2 网格）
-- offerings 取 ACTIVE 分类（BrandProfileService.offerings），停用该分类即从首页与服务目录移除
UPDATE content_category
SET status = 'DISABLED'
WHERE name = '女性成长主题沙龙' AND status = 'ACTIVE';
