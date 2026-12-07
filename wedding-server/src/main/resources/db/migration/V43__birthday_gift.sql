-- 生日当天首页展示的赠送内容。积分仍在 shop_pay_config.birthday_points，一年只发一次。
ALTER TABLE wechat_notify_config ADD COLUMN birthday_gift VARCHAR(80) NULL;
