-- 后台账号与权限管理：ADMIN 为内置超级管理员（全权限），新增运营角色与账号管理权限点。
-- 新开通的后台账号只绑所选角色，权限按角色授予；JWT 对后台账号补 ADMIN 基础角色满足接口 hasRole 校验。
INSERT INTO system_permission (name, resource, parent_id, sort_order)
VALUES ('账号管理', '/accounts/admins', NULL, 65);

INSERT INTO system_role (code, name) VALUES ('OPERATOR', '运营');

INSERT INTO system_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM system_role r CROSS JOIN system_permission p
WHERE r.code = 'ADMIN' AND p.resource = '/accounts/admins';

INSERT INTO system_role_permission (role_id, permission_id)
SELECT r.id, p.id FROM system_role r CROSS JOIN system_permission p
WHERE r.code = 'OPERATOR' AND p.status = 'ACTIVE'
  AND p.resource NOT IN ('/accounts/admins', '/system/audit', '/content/projects', '/operations/reservations', '/operations/inquiries');

UPDATE system_role SET name = '超级管理员' WHERE code = 'ADMIN';
