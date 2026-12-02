ALTER TABLE consultation_lead ADD COLUMN service_label VARCHAR(100) NULL;

CREATE TABLE homepage_service_catalog (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    content_json LONGTEXT NOT NULL,
    created_by BIGINT NOT NULL DEFAULT 0,
    updated_by BIGINT NOT NULL DEFAULT 0,
    created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
    version BIGINT NOT NULL DEFAULT 0,
    is_deleted BOOLEAN NOT NULL DEFAULT FALSE,
    deleted_at TIMESTAMP NULL
);

-- Preserve the published service copy and resolve existing categories once.
-- Subsequent category links are maintained explicitly by ID in the console.
INSERT INTO homepage_service_catalog (id, content_json)
VALUES (1, CONCAT('[',
    CONCAT('{"id":"business","label":"商业活动","english":"Business occasions","description":"从品牌亮相到团队相聚，让主题、空间与现场氛围彼此呼应。","options":[{"id":"OPENING_CEREMONY","value":"OPENING_CEREMONY","label":"开业庆典","visible":true},{"id":"BRAND_ROADSHOW","value":"BRAND_ROADSHOW","label":"品牌路演","visible":true},{"id":"COMPANY_ANNUAL","value":"COMPANY_ANNUAL","label":"公司年会","visible":true},{"id":"ANNIVERSARY","value":"ANNIVERSARY","label":"周年庆","visible":true}],"visible":true,"categoryIds":[', (SELECT COALESCE(GROUP_CONCAT(id ORDER BY id SEPARATOR ','), '') FROM content_category WHERE is_deleted = FALSE AND (TRIM(name) IN ('商业活动', '开业庆典', '品牌路演', '公司年会', '周年庆') OR name LIKE '商业活动｜%' OR name LIKE '商业活动|%')), ']}'),
    ',',
    CONCAT('{"id":"life","label":"人生仪典","english":"Life celebrations","description":"婚礼、成长与团圆，为人生里值得纪念的日子，留一份认真与温柔。","options":[{"id":"WEDDING","value":"WEDDING","label":"婚礼","visible":true},{"id":"ENGAGEMENT_PROPOSAL","value":"ENGAGEMENT_PROPOSAL","label":"订婚求婚","visible":true},{"id":"BABY_BANQUET","value":"BABY_BANQUET","label":"宝宝宴","visible":true},{"id":"GRADUATION_BANQUET","value":"GRADUATION_BANQUET","label":"升学宴","visible":true},{"id":"BIRTHDAY_PARTY","value":"BIRTHDAY_PARTY","label":"生日派对","visible":true}],"visible":true,"categoryIds":[', (SELECT COALESCE(GROUP_CONCAT(id ORDER BY id SEPARATOR ','), '') FROM content_category WHERE is_deleted = FALSE AND (TRIM(name) IN ('人生仪典', '婚礼', '订婚求婚', '宝宝宴', '升学宴', '生日派对', '新娘主纱', '新娘秀禾') OR name LIKE '人生仪典｜%' OR name LIKE '人生仪典|%')), ']}'),
    ',',
    CONCAT('{"id":"ceremonies","label":"特色仪式","english":"Personal moments","description":"一次告白、一份惊喜、一个新的开始，把属于你的心意变成现场的仪式感。","options":[{"id":"SPECIAL_CEREMONY","value":"SPECIAL_CEREMONY","label":"特色仪式","visible":true},{"id":"VEHICLE_DELIVERY","value":"VEHICLE_DELIVERY","label":"提车交车","visible":true},{"id":"ROMANTIC_CONFESSION","value":"ROMANTIC_CONFESSION","label":"浪漫告白","visible":true}],"visible":true,"categoryIds":[', (SELECT COALESCE(GROUP_CONCAT(id ORDER BY id SEPARATOR ','), '') FROM content_category WHERE is_deleted = FALSE AND (TRIM(name) IN ('特色仪式', '特色仪式', '提车交车', '浪漫告白') OR name LIKE '特色仪式｜%' OR name LIKE '特色仪式|%')), ']}'),
    ',',
    CONCAT('{"id":"specialist","label":"专项服务","english":"Thoughtful details","description":"从舞台搭建到花束细节，按实际需要选择服务，也可以组合咨询。","options":[{"id":"STAGE_TRUSS","value":"STAGE_TRUSS","label":"舞台桁架","visible":true},{"id":"BALLOON_STYLING","value":"BALLOON_STYLING","label":"气球造型","visible":true},{"id":"FLOWER_BOUQUET","value":"FLOWER_BOUQUET","label":"花束定制","visible":true}],"visible":true,"categoryIds":[', (SELECT COALESCE(GROUP_CONCAT(id ORDER BY id SEPARATOR ','), '') FROM content_category WHERE is_deleted = FALSE AND (TRIM(name) IN ('专项服务', '舞台桁架', '气球造型', '花束定制', '舞台框架') OR name LIKE '专项服务｜%' OR name LIKE '专项服务|%')), ']}'),
    ']'));
