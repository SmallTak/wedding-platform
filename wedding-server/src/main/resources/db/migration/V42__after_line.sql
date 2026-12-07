-- 妆后一句：作品自己的一句优先，空则用分类默认。收藏不再发积分，历史流水保留。
ALTER TABLE work_collection ADD COLUMN after_line VARCHAR(40) NULL;
ALTER TABLE content_category ADD COLUMN after_line VARCHAR(40) NULL;

UPDATE content_category SET after_line = '这个红，适合夜里的那场' WHERE name = '主题妆造' AND is_deleted = FALSE;
UPDATE content_category SET after_line = '学会这一笔，以后自己也会' WHERE name = '美妆私教' AND is_deleted = FALSE;
UPDATE content_category SET after_line = '这个颜色，本来就属于你' WHERE name = '色彩分析' AND is_deleted = FALSE;
UPDATE content_category SET after_line = '这是你的样子，不是模板' WHERE name = '风格诊断' AND is_deleted = FALSE;
UPDATE content_category SET after_line = '衣服先开口，妆跟着走' WHERE name = '服装搭配' AND is_deleted = FALSE;
UPDATE content_category SET after_line = '肩线松开，人就亮了' WHERE name = '女子塑性' AND is_deleted = FALSE;
UPDATE content_category SET after_line = '这一帧，留到很久以后' WHERE name = '摄影摄像' AND is_deleted = FALSE;
UPDATE content_category SET after_line = '桌子清出来，心里也空一点' WHERE name = '空间收纳' AND is_deleted = FALSE;
UPDATE content_category SET after_line = '指尖这一点，就够被看见' WHERE name = '美甲美睫' AND is_deleted = FALSE;
UPDATE content_category SET after_line = '坐下来，把喜欢的说完' WHERE name = '女性成长主题沙龙' AND is_deleted = FALSE;
UPDATE content_category SET after_line = '今天的你，只为这场' WHERE name = '婚礼定制' AND is_deleted = FALSE;
