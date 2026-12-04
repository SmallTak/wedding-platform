-- 生日祝福订阅消息配置：模板 ID 与祝福语，后台可配（模板需在微信公众平台申请）
ALTER TABLE wechat_notify_config ADD COLUMN birthday_template_id VARCHAR(64) NULL;
ALTER TABLE wechat_notify_config ADD COLUMN birthday_blessing VARCHAR(200) NULL;
