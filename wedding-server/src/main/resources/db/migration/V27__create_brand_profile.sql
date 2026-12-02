CREATE TABLE brand_profile (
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

INSERT INTO brand_profile (id, content_json)
VALUES (1, '{"summary":"糖诗美学陪你准备重要场合。从妆造、色彩和衣着，到影像、空间和相处的样子，把一份心意留在现场。","offerings":["主题妆造","美妆私教","色彩分析","风格诊断","服装搭配","女子塑性","摄影摄像","空间收纳","美甲美睫","女性成长主题沙龙"]}');
