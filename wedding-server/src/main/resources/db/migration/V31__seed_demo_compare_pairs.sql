-- 演示对比组：给隐藏的测试作品集配 2-3 组妆前妆后对比（用现有图片配对，仅作功能演示，作品集保持隐藏）
-- 摄影摄像（id 39）：第 1、2 张为第 1 组，第 3、4 张为第 2 组
UPDATE collection_photo SET compare_group = 1, compare_role = 'BEFORE'
WHERE id = (SELECT id FROM (SELECT id FROM collection_photo WHERE collection_id = 39 AND is_deleted = 0 ORDER BY sort_order ASC, id ASC LIMIT 1 OFFSET 0) t);
UPDATE collection_photo SET compare_group = 1, compare_role = 'AFTER'
WHERE id = (SELECT id FROM (SELECT id FROM collection_photo WHERE collection_id = 39 AND is_deleted = 0 ORDER BY sort_order ASC, id ASC LIMIT 1 OFFSET 1) t);
UPDATE collection_photo SET compare_group = 2, compare_role = 'BEFORE'
WHERE id = (SELECT id FROM (SELECT id FROM collection_photo WHERE collection_id = 39 AND is_deleted = 0 ORDER BY sort_order ASC, id ASC LIMIT 1 OFFSET 2) t);
UPDATE collection_photo SET compare_group = 2, compare_role = 'AFTER'
WHERE id = (SELECT id FROM (SELECT id FROM collection_photo WHERE collection_id = 39 AND is_deleted = 0 ORDER BY sort_order ASC, id ASC LIMIT 1 OFFSET 3) t);
-- 美妆私教（id 34）：第 1、2 张为第 1 组
UPDATE collection_photo SET compare_group = 1, compare_role = 'BEFORE'
WHERE id = (SELECT id FROM (SELECT id FROM collection_photo WHERE collection_id = 34 AND is_deleted = 0 ORDER BY sort_order ASC, id ASC LIMIT 1 OFFSET 0) t);
UPDATE collection_photo SET compare_group = 1, compare_role = 'AFTER'
WHERE id = (SELECT id FROM (SELECT id FROM collection_photo WHERE collection_id = 34 AND is_deleted = 0 ORDER BY sort_order ASC, id ASC LIMIT 1 OFFSET 1) t);
