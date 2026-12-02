# 知喜鲜花 · 朱文印

2026-12-02 起，页头标志改为朱文方印「知喜」配宋体横排「知喜鲜花 / ZHIXI FLOWERS」。方印用于 favicon、侧栏和头像位；横排字标是黑色宋体剪影，官网和工作台仍用原来的 CSS mask 着色。照片水印 `watermark.png` 这一轮不换，已印在照片上的旧花枝也不会变。

2026-10-09 用户选定 C 款：手写「知喜鲜花」和延伸花枝。正式英文辅助名为 `ZHIXI FLOWERS`。
根目录 `brand/` 是官网、工作台、小程序及新上传图片水印的共同素材源。

## 素材

- `approved-concept-c.png`：用户选定的完整概念稿，保留作为视觉依据。
- `lockup-dark.png`：透明底宋体「知喜鲜花 / ZHIXI FLOWERS」黑色剪影，供 CSS mask 着色。
- `wordmark-colors.css`：官网与工作台的彩色字标配方，沿用主字标透明轮廓；「知喜」玫瑰粉、「鲜花」花叶绿，花苞粉色、英文暖金色。深底采用更明亮的同系颜色。
- `lockup-color.png`：将同一网页配色导出的 1086×362 透明字标，用于小程序首页与「我的」；保留原笔形及 3:1 比例。
- `lockup-dark.svg`、`lockup-light.svg`：内嵌同一主字标的便携包装，并非文字转曲矢量稿；浅色版保留原透明轮廓，仅渲染为白色。
- `mark-dark.svg`、`mark-light.svg`、`mark-mono.svg`：双线朱文方印，印文竖排「知」「喜」。深色底用浅色印，单色版跟随 `currentColor`。
- `favicon.svg`：宣纸底上的同一方朱文印。
- `app-icon.png`：同一花枝图标的 512×512 PNG 导出，可用于小程序头像；正式微信后台仍需单独上传。
- `watermark.png`、`watermark.svg`：照片水印及便携包装。服务端加载 PNG 并按其透明通道渲染白色字标；外部自定义水印的原色不变。
- `generation-prompts.json`：内置 image_gen 的定稿提示词及素材来源记录。

## 使用

主字标保留完整手写笔形，不用系统字体重排。官网与工作台通过 CSS mask 对原字标分区着色，浅色页面使用深色配色，深色页面使用浅粉与浅叶绿；
中文名是首要识别信息。页头建议宽 136–156px，后台侧栏 152px，手机后台 126px。
浏览器图标和窄侧栏使用独立花枝，不能把四字横标直接缩成方形。窄侧栏花枝同步使用粉绿配色。
不支持 CSS mask 的浏览器保留原深色字标或同形反白；原 PNG、便携 SVG 包装、favicon 和照片水印不随网页配色变化。小程序使用导出的彩色 PNG。
生成的两次浅色图片因存在杂点未采用，所有网页配色均使用原透明轮廓，确保笔形一致。

执行 `bash deploy/scripts/sync-brand-assets.sh` 同步各独立构建模块的运行素材。
调整配色后，先用 Playwright 执行 `node deploy/scripts/export-brand-wordmark.mjs` 导出小程序字标，再运行同步脚本。
导出工具支持 `BRAND_PLAYWRIGHT_MODULE` 指定 Playwright 模块、`BRAND_CHROMIUM_PATH` 指定 Chromium；未设置时使用环境内默认安装。
不要在运行时依赖 `/root/.codex/generated_images/` 的生成目录。

水印素材更新只影响后续生成的预览图和高清品牌图；已有照片里已合成的旧水印不会随前端 Logo 替换而自动改变。
历史派生图重建需单独备份并从原图处理，不能在旧水印上再叠加新水印。原图长期保留。
