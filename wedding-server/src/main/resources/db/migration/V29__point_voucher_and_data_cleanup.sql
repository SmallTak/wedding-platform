-- 积分下发凭证：流水增加凭证图片地址（历史记录为空）
ALTER TABLE customer_point_ledger ADD COLUMN voucher_path VARCHAR(300) NULL;

-- 分类错别字修正：女子塑性 -> 女子塑形
UPDATE content_category SET name = '女子塑形' WHERE name = '女子塑性';
UPDATE brand_profile SET content_json = REPLACE(content_json, '女子塑性', '女子塑形') WHERE content_json LIKE '%女子塑性%';

-- 关于区文案逗号前多空格修正
UPDATE brand_profile SET content_json = REPLACE(content_json, ' ，', '，') WHERE content_json LIKE '% ，%';

-- 测试作品集下线（隐藏，不删除数据）
UPDATE work_collection SET visibility = 'HIDDEN' WHERE title LIKE '测试作品集%';

-- 测试客户账号停用（保留数据，禁止登录）
UPDATE sys_user SET account_status = 'DISABLED'
WHERE account_type = 'CUSTOMER'
  AND display_name IN ('流程核对', '流程核对A', '测试客户');
