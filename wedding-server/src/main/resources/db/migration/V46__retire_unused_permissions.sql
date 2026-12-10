-- 清理已下线功能权限：婚礼项目、创作者账号、咨询线索、预约收款、操作审计无菜单/页面入口。
-- 权限点置 INACTIVE 并解除全部角色授权，角色勾选与接口鉴权同步失效；存量业务数据保留不删。
DELETE FROM system_role_permission
WHERE permission_id IN (SELECT id FROM system_permission
WHERE resource IN ('/content/projects', '/accounts/creators', '/operations/inquiries', '/operations/reservations', '/system/audit'));

UPDATE system_permission SET status = 'INACTIVE'
WHERE resource IN ('/content/projects', '/accounts/creators', '/operations/inquiries', '/operations/reservations', '/system/audit');

-- 权限名与后台菜单对齐
UPDATE system_permission SET name = '审核中心' WHERE resource = '/review/collections';
UPDATE system_permission SET name = '作品分类' WHERE resource = '/config/content';
UPDATE system_permission SET name = '首页运营' WHERE resource = '/site/home';
