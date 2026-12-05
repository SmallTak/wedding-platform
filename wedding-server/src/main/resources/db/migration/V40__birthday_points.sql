-- 生日积分奖励（后台可配，默认 20 分，生日当天首次打开小程序发放一次）
ALTER TABLE shop_pay_config ADD COLUMN birthday_points INT NOT NULL DEFAULT 20;
