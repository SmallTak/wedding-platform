# 变更日志

本文件按时间倒序记录项目实现、验证与部署结果。每次代码、数据库、配置或线上状态变化时，
必须与 `docs/开发交接.md` 在同一提交更新。禁止记录数据库密码、JWT 密钥、证书私钥或长期账号密码。

## 2026-10-06

### 家具项目通过子路径共用域名

- 按用户追加要求，将家具官网和后台接入 `/furniture/`，家具 API 使用 `/furniture/api/` 转发至 `9028`；婚礼首页、`/console/`、`/api/` 和图片路由保留。
- 同步本仓库共享 Nginx 配置；家具会话 Cookie 限定至 `/furniture/api`，家具发布脚本增量维护自身路由。婚礼应用和数据库没有变更。
- 配置备份：`/home/apps/furniture-ledger/backups/shared-domain-20261006-233950/nginx.before.conf`。
- 验证：`nginx -t` 通过并重载；原共享配置在家具块外逐字一致；家具前端 lint、类型检查、构建和正式域名浏览器登录/刷新/图片/手机/退出检查通过。婚礼官网、工作台和 `wedding-server` 状态接口、趣迹净接口保持可用；两项 systemd 服务均为 `active`、`enabled`。

### 恢复婚礼项目及 vlinkbox.cn 域名

- 按用户要求，将 `vlinkbox.cn` 的官网、`/console/`、`/api/` 和派生图片路由恢复到原婚礼项目；保留现有 HTTPS、www 跳转及趣迹净全部视频路由。
- 找到保留在 `/home/apps/wedding-platform1` 的部署文件，创建 `/home/apps/wedding-platform` 兼容软链接后启动并启用 `wedding-platform.service`。沿用 `127.0.0.1:8080` 和 `Restart=no`；原家具进程与数据保留。
- 复用原 JAR、前端构建产物、环境配置、数据库和图片。启动日志确认 15 个 Flyway 迁移校验成功，schema 保持 `V15`，没有执行新迁移。
- 线上 Nginx 配置同步至 `deploy/nginx/vlinkbox.cn.conf`；备份位于 `/home/apps/wedding-platform1/backups/domain-restore-20261006-232541/`。
- 验证：`/usr/local/nginx/sbin/nginx -t` 通过并平滑重载；`systemctl is-active/is-enabled wedding-platform.service` 分别为 `active`、`enabled`。
- 验证：通过正式域名检查 HTTP/www 跳转、婚礼官网、工作台及深层路由、官网/工作台 JS/CSS、首页 API、服务状态、预览图和缩略图均符合预期；匿名管理 API 返回 `401`，原图静态目录返回 `404`，趣迹净管理端返回 `200`。受控原图携带官网 Referer 和 Range 返回 `206 image/jpeg`；对比确认 7 个视频 location 块逐字保持一致。
- 验证：使用本机 Docker `node:22.18.0-bookworm-slim` 分别执行官网 `npm run build` 和工作台 `VITE_BASE_PATH=/console/ npm run build`，均通过；本次不替换生产构建产物。

- 验证：`cd wedding-server && JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew test --console=plain` 通过，共 25 个测试，失败和错误均为 0；测试使用隔离 H2 数据库。`git diff --check` 通过。

## 2026-07-31

### 官网首页公开数据缓存与条件请求

- `GET /api/public/home` 增加后端单进程内存缓存，响应返回 `ETag` 和
  `Cache-Control: public, no-cache`；客户端携带匹配的 `If-None-Match` 时返回
  `304 Not Modified`，减少低带宽环境下首页轮播、近作选章和评价数据的重复传输。
- 首页配置、首页轮播、作品集发布或下架、公开评价和回复状态、分类标签、创作者展示资料或
  账号状态变更后，在事务提交后清理首页缓存，避免数据更新后继续返回旧首页。
- `GET /api/public/images/photos/{photoId}/original` 增加 `ETag` 和 `If-None-Match` 命中
  `304` 支持；接口仍先校验官网 Referer、作品集公开状态和密码访问会话，并保留
  `Cache-Control: private, max-age=3600` 与 `Vary: Referer`。
- 本批次没有 Flyway 迁移或数据库数据变更，生产 schema 继续保持 `V15`。
- 验证：执行
  `cd wedding-server && JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew test --tests com.wedding.platform.operations.web.OperationsFlowTests --tests com.wedding.platform.content.review.web.CollectionReviewFlowTests`，
  定向缓存与受控图片条件请求集成测试通过。
- 验证：执行
  `cd wedding-server && JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew test`，
  后端完整测试通过。
- 验证：本机 Node 版本低于 Vite 要求，使用 Docker `node:22.18.0-bookworm-slim` 分别执行
  `cd wedding-web && npm run build` 和 `cd wedding-console && npm run build`，官网和工作台
  生产构建均通过。
- 部署：执行 `./deploy/scripts/deploy-local.sh`，脚本内后端 `clean test`、官网生产构建、
  工作台 `/console/` 生产构建、Spring Boot JAR 构建、高清品牌图回填、应用与配置备份、
  服务重启、Nginx 校验和正式域名验收均通过；首次缓存发布备份目录为
  `/home/apps/wedding-platform/backups/20260731-232000`。
- 部署：推送前发现远端 `main` 新增 `7303a91` 域名迁移提交，将缓存提交变基到最新主线，
  保留 `vlinkbox.cn` 的 Nginx、CORS 和图片 Referer 配置后重新执行完整发布；最终备份目录为
  `/home/apps/wedding-platform/backups/20260731-234546`，两次高清品牌图回填结果均为
  `generated=0 skipped=227`。
- 验证：生产 `wedding-platform.service` 为 `active/running`，`Restart=no`，开机自启为
  `enabled`；Nginx 配置检查通过，官网、工作台和 `/api/public/status` 返回 `200`。
- 验证：正式 `https://vlinkbox.cn/api/public/home` 返回 `200`、`ETag` 和
  `Cache-Control: public, no-cache`，携带相同 `If-None-Match` 返回 `304` 且下载字节为 0；
  受控图片接口携带 `https://vlinkbox.cn/` Referer 时返回 `200`、`ETag`、
  `Cache-Control: private, max-age=3600` 和 `Vary: Referer`，条件请求返回 `304` 且下载字节为 0。
- 验证：启动日志确认生产 Flyway 当前版本为 `V15`，没有执行数据库迁移。线上 JAR SHA-256
  为 `46dfc3fca7443246e15dd05d5f2ca6e906ed0c3d8015e2b3e5d4bc5a95b62baf`，
  与本次构建产物一致。

## 2026-07-29

### 后端 systemd 自动重启策略调整

- 将 `wedding-platform.service` 的 `Restart` 从 `always` 改为 `no`，保留开机自启，但手动
  kill 后端 Java 进程后不再由 systemd 自动拉起。
- 已同步更新仓库 systemd 模板和当前机器 `/etc/systemd/system/wedding-platform.service`。
- 提交前复核发现后端服务因进程被 `KILL` 处于 `failed`；已执行
  `systemctl start wedding-platform` 恢复服务。
- 验证：`systemd-analyze verify deploy/systemd/wedding-platform.service` 和 `git diff --check`
  通过。
- 验证：通过
  `systemctl show wedding-platform -p Restart -p ActiveState -p SubState -p ExecMainPID -p UnitFileState`
  确认 `Restart=no`，服务为 `active/running`，开机自启状态为 `enabled`。
- 验证：启动日志确认生产 Flyway 当前版本为 `V15`，无新增迁移执行。
- 部署：仅调整 systemd 配置并手动恢复后端服务，未发布后端 JAR、官网、工作台、Nginx 配置或
  数据库迁移；生产应用仍运行 2026-07-21 版本，生产 schema 保持 `V15`。

## 2026-07-21

### 作品图片上传限制提升至 50 MB

- Spring multipart 单文件限制和图片存储服务大小校验由 30 MB 提升至 50 MB；单次请求总大小
  保持 300 MB，单批最多 50 张、JPEG/PNG 格式与像素尺寸限制不变。
- 工作台选图校验和后端错误映射同步显示“单张图片不能超过 50 MB”。
- 上传继续要求有效 JWT 登录和 `/content/collections` 权限，创作者还必须是作品集创建者或
  共同创作者；没有新增公开上传入口。
- 新增测试覆盖未登录上传返回 `401 UNAUTHORIZED`、multipart 配置为 `50 MB / 300 MB`，
  以及 50 MB 以上文件返回 `IMAGE_TOO_LARGE`。
- 验证：图片上传定向测试与工作台生产构建通过。
- 部署：2026-07-21 将源码同步到 iot 后，按要求跳过重复测试并执行生产构建与发布；官网、
  工作台、后端 JAR、systemd 和 Nginx 配置完成备份、替换及服务重启，备份目录为
  `/home/apps/wedding-platform/backups/20260721-171827`。本次没有 Flyway 迁移或数据库数据
  变更，生产 schema 保持 `V15`。
- 验证：`wedding-platform.service` 为 `active`，Nginx 配置检查通过，正式首页、工作台和
  `/api/public/status` 返回 `200`；未登录调用图片上传接口返回 `401 UNAUTHORIZED`。
- 验证：线上 JAR SHA-256 为
  `df8650686275078688886cef38aef06620e48dea73b462176d690ee9e80f959c`，官网、工作台和后端
  线上文件与 iot 本次构建产物一致。

### 官网与客户中心“东方宋韵与留白”视觉重设计

- 官网首页移除随机 `heroPhotos` 照片墙，后台最多 5 张精选照片改为沉浸首屏；支持 7.6 秒慢速
  自动轮播、悬停/聚焦暂停、手动前后切换、移动端滑动和减少动态效果偏好。
- 首页重组为品牌叙事、近作选章、分类索引、客户评价和预约咨询；保留作品搜索、分类筛选、
  客户中心入口、作品跳转、咨询提交、服务状态和访问统计。
- 作品详情、客户评价、密码访问、客户登录/注册、客户消息、只读评价和账号设置统一为米白宣纸、
  墨色、松绿与少量朱砂的视觉系统；清理客户中心仍引用“项目关联”的过时文案。
- 重写 `wedding-web/src/style.css`，移除已删除项目页面遗留样式，补充桌面/移动端断点、键盘焦点
  和 `prefers-reduced-motion`；视觉检查发现并修复移动端作品网格继承 12 列导致的横向溢出。
- 新增 `docs/代码复查记录-2026-07-21.md`，记录 3 个 P1、3 个 P2 问题；按本次需求只记录，
  未修改后端访问控制、权限、V15 迁移或图片 MIME 行为。
- 验证：`cd wedding-web && npm run build` 通过，官网入口 JS `64.73 kB`、CSS `35.37 kB`。
- 验证：`cd wedding-console && npm run build` 通过，工作台入口 JS `52.21 kB`、
  CSS `94.33 kB`，无 `500 kB` chunk 警告。
- 验证：`cd wedding-server && ./gradlew test` 通过；本机任务均为最新状态。
- 验证：使用生产公开 API 和本地官网，在 `1440x1000`、`390x844` 视口检查首页、作品详情、
  15 张作品灯箱和客户登录页；页面宽度与视口一致，无全局横向溢出，图片和主要文字无重叠。
- 部署：将本次文件同步到 iot `/home/apps/wedding-platform/source`，SHA-256 与本地一致后执行
  `sudo ./deploy/scripts/deploy-local.sh`；脚本内后端完整测试、官网/工作台/JAR 构建、历史高清
  品牌图回填、应用与配置备份、服务重启、Nginx 校验和正式域名验收均通过。
- 部署：应用与配置备份目录为 `/home/apps/wedding-platform/backups/20260721-144750`；历史高清
  品牌图回填结果为 `generated=0 skipped=113`。本次没有数据库迁移，生产 schema 保持 `V15`。
- 验证：生产 `wedding-platform.service` 为 `active`，应用在 15.559 秒内启动，Nginx 配置检查
  通过；正式首页、客户登录、客户评价、作品详情、工作台、公开状态、首页、作品列表和评价 API
  均返回 `200`。
- 验证：线上 JAR SHA-256 为
  `19c4ca584998f529ff535f8ee1d54544de8c542d7c4c09cd7cc291f16e760127`；
  官网与工作台线上目录和 iot 本次构建 `dist` 无差异，正式 HTML 引用新官网
  `index-CEyPnAxf.css` 与 `index-ozPTWWBT.js`。
- 验证：正式域名在 `1440x1000` 和 `390x844` 视口读取首页布局指标，无横向溢出或失败图片；
  手机作品详情 15 张图片可进入灯箱，首张高清品牌图加载完成后宽度为 1440 px；客户登录页无
  溢出或失败图片。

## 2026-07-20

### 移除婚礼项目与作品集首页化

- 新增 Flyway `V15__remove_wedding_projects.sql`，迁移作品集日期地点字段、首页轮播照片引用和评价作品集引用，并删除婚礼项目、项目参与者、客户项目申请、项目审核/统计/推荐和 `/content/projects` 权限资源。
- 后端删除婚礼项目、公开项目、项目审核和客户项目关联代码；作品集、审核、评价、通知、统计和首页运营改为作品集/照片维度；客户中心评价保留只读列表 `GET /api/customer/feedback`，自助提交/修改/撤回下线。
- 官网删除婚礼项目入口、列表、详情和客户项目关联页；首页改为作品集精选照片轮播，点击跳转作品集；作品集详情灯箱支持左右按钮、键盘切换和移动端滑动；客户中心“我的评价”改为只读展示，移除写评价、修改和撤回入口。
- 工作台删除婚礼项目导航、路由和管理页；审核中心仅保留作品集；作品集不再关联项目；评价改为按作品集提交/筛选；首页轮播改为选择作品照片。
- 同步更新阶段二项目废弃说明、阶段二作品集、阶段三官网审核、阶段四评价运营、阶段四客户中心、数据统计接口文档和开发交接。
- 验证：执行 `cd wedding-server && ./gradlew test`，后端完整测试共 22 个通过。
- 验证：执行 `cd wedding-web && npm run build`，官网生产构建通过。
- 验证：执行 `cd wedding-console && npm install` 补齐本机依赖后，`npm run build` 工作台生产构建通过。
- 修复：根据复查结果补齐客户中心评价只读接口与页面，避免客户登录后访问已下线的 `/api/customer/feedback/options`、提交、修改和撤回接口导致 `404`。
- 验证：修复后再次执行 `cd wedding-server && ./gradlew test`、`cd wedding-web && npm run build`、`cd wedding-console && npm run build`，均通过。
- 部署：发布前在 iot 执行生产 MySQL 逻辑备份，备份目录为 `/home/apps/wedding-platform/backups/pre-v15-20260720-141028`。
- 部署：将当前源码同步到 iot 的 `/home/apps/wedding-platform/source`，执行 `sudo ./deploy/scripts/deploy-local.sh` 完成后端测试、官网/工作台/JAR 构建、高清品牌图回填、应用与配置备份、服务重启和正式域名验收；首次阶段六发布应用与配置备份目录为 `/home/apps/wedding-platform/backups/20260720-141331`。
- 部署：Flyway `V15` 已在生产 MySQL 成功执行，`wedding_project`、`project_creator`、`project_customer_application` 和 `work_collection.project_id` 已移除，`work_collection.event_date`、`homepage_carousel_item.photo_id`、`customer_feedback.collection_id` 已存在，`/content/projects` 权限资源已删除。
- 验证：生产 `wedding-platform.service` 为 `active`，Nginx 配置检查通过；正式首页、工作台、`/api/public/status`、`/api/public/collections`、`/api/public/home`、`/api/public/feedback` 和公开分类接口返回 `200`，`/api/public/projects` 返回 `404`，`/media/originals/not-exist.txt` 返回 `404`。
- 验证：线上 JAR SHA-256 为 `cd84052501f48123fb26a502422e8e2e07384327484e3fcfad4dbc297161ab71`，与 iot 构建产物一致；官网和工作台线上目录与 iot 构建 `dist` 无差异。
- 补发：修复客户中心评价残留接口后再次同步源码到 iot 并执行 `sudo ./deploy/scripts/deploy-local.sh`；脚本内后端测试、官网/工作台/JAR 构建、高清品牌图回填和正式域名验收均通过，应用与配置备份目录为 `/home/apps/wedding-platform/backups/20260720-145925`。
- 补发验证：生产 `wedding-platform.service` 为 `active`，Nginx 配置检查通过；正式首页、工作台、`/api/public/status`、`/api/public/collections`、`/api/public/home`、`/api/public/feedback` 返回 `200`，未认证 `GET /api/customer/feedback` 和已下线 `/api/customer/feedback/options` 均返回 `401`，`/api/public/projects` 和 `/media/originals/not-exist.txt` 返回 `404`；线上目录与 iot 构建 `dist` 无差异。
- 补发验证：线上 JAR SHA-256 为 `c9f11a3d3e4d21100500dd7c5be29c15dabaa6e1bf1d4aa3afe71fc519d2a073`，与 iot 构建产物一致；线上官网与源码中已无客户评价自助提交/修改/撤回接口调用字符串。
- 修复：根据移动端反馈，将官网首页最新作品轮播移动端样式从固定 `520px` 最小高度、`4 / 5` 比例改为 `clamp(320px, 62vw, 460px)` 与 `16 / 10` 比例，避免手机端图片区域过高。
- 验证：执行 `cd wedding-web && npm run build`，官网生产构建通过。
- 部署：将当前源码同步到 iot 的 `/home/apps/wedding-platform/source`，执行 `sudo SKIP_TEST=1 ./deploy/scripts/deploy-local.sh` 完成官网/工作台/JAR 构建、高清品牌图回填、应用与配置备份、服务重启和正式域名验收；应用与配置备份目录为 `/home/apps/wedding-platform/backups/20260720-151816`。
- 部署：本次没有后端变更或数据库迁移，JAR SHA-256 保持 `c9f11a3d3e4d21100500dd7c5be29c15dabaa6e1bf1d4aa3afe71fc519d2a073`；生产 schema 保持 `V15`。
- 验证：生产 `wedding-platform.service` 为 `active`，Nginx 配置检查通过；正式首页、工作台、`/api/public/status`、`/api/public/home`、`/api/public/collections`、`/api/public/feedback` 返回 `200`，`/api/public/projects` 和 `/media/originals/not-exist.txt` 返回 `404`。
- 验证：生产 CSS 已包含 `.work-carousel{aspect-ratio:16/10;min-height:clamp(320px,62vw,460px)}`，官网线上目录与 iot 构建 `dist` 无差异。
- 修复：初次修复未能解决根本问题——`aspect-ratio` 在窄屏上将轮播撑宽至超出容器（512px vs 320px 父容器），导致图片区域溢出。第二次修复移除桌面端 `.work-carousel` 的 `aspect-ratio: 16/9` 并加 `width: 100%`，移动端改为 `aspect-ratio: auto; min-height: clamp(280px, 75vw, 420px)`，轮播宽高由容器宽度和 min-height 自然决定。
- 验证：执行 `cd wedding-web && npm run build`，官网生产构建通过；CSS 哈希变为 `index-c0rcZRZq.css`。
- 部署：第二次修复于 2026-07-20 15:33 发布到 iot，备份目录为 `/home/apps/wedding-platform/backups/20260720-153309`；无后端变更或数据库迁移。
- 验证：生产 `wedding-platform.service` 为 `active`；正式首页、工作台、`/api/public/status` 返回 `200`；轮播不再溢出父容器。


### 高清品牌图与原始文件私有化

- 新增高清品牌图派生路径解析，公开响应继续保留 `coverOriginalUrl` 和 `originalUrl` 字段名，
  但字段值改为 `/media/branded/...jpg`，不再指向原始文件。
- 新上传图片同步生成最长边 2560 px 的带“糖诗·美学”水印高清品牌图；原始 JPEG/PNG 字节、
  缩略图和既有预览图保持不变。
- 新增 `backfillBrandedImages` Gradle 任务，发布脚本会在替换应用前为历史原图补生成缺失的
  高清品牌图，默认跳过已存在文件。
- Nginx 生产配置已公开 `/media/branded/`、`/media/previews/` 和 `/media/thumbnails/`，
  `/media/originals/` 固定返回 `404`；发布脚本同时验证高清品牌图可访问和原图不可访问。
- 官网列表、首页推荐、项目详情、作品集封面和首页轮播优先使用缩略图或预览图；作品集灯箱先
  显示预览图，高清品牌图加载成功后替换。
- 同步更新阶段二图片、阶段三官网、阶段四首页轮播、产品方案、品牌要求、部署说明和开发交接；
  `.gitignore` 新增 `tmp/`，避免提交本地生成提示词。
- 验证：执行
  `cd wedding-server && JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew test`，
  后端完整测试共 29 个通过。
- 验证：直接执行两个前端 `PATH=/opt/node22/bin:$PATH npm run build` 因本机 glibc 版本过低失败；
  随后使用 `node:22.18.0-bookworm-slim` Docker 分别执行 `npm ci && npm run build`，官网和
  工作台 `/console/` 生产构建通过。官网主入口 JS 为 `65.33 kB`、CSS 为 `36.34 kB`；
  工作台主入口 JS 为 `52.72 kB`、CSS 为 `94.33 kB`。
- 验证：执行
  `cd wedding-server && JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew backfillBrandedImages -PstorageRoot=/tmp/wedding-branded-backfill-check-empty`，
  任务入口执行通过，输出 `generated=0 skipped=0`。
- 验证：`bash -n deploy/scripts/deploy-local.sh` 和 `git diff --check` 通过。
- 部署：已随同日阶段六发布到 iot；本批次本身没有数据库迁移，生产 schema 随阶段六升级为 `V15`。

## 2026-07-19

### 官网业务图片原图展示与工作台按需拆分生产部署

- 公开项目和作品集摘要新增 `coverOriginalUrl`，公开作品图片和首页轮播新增 `originalUrl`；
  原有预览图和缩略图字段继续保留，内部 `originalPath` 不进入公开响应。
- 官网推荐项目、搜索结果、项目列表、项目详情、作品集封面、作品集图片和首页作品轮播统一
  使用原图；静态首屏与品牌图片继续使用版本化前端资源。
- Nginx 新增 `/media/originals/` 静态路由；发布脚本改为创建临时原图文件验证正式域名访问，
  验证完成后立即删除，失败时也会清理并进入既有回滚流程。
- 保留 2026-07-18 已完成的工作台 Element Plus 按需加载改动，并随本批次正式发布；工作台
  主入口 JS 为 `52.72 kB`、CSS 为 `94.33 kB`，不再出现 `500 kB` chunk 警告。
- 测试：执行 `./deploy/scripts/deploy-local.sh`，脚本内后端 `clean test` 共 26 个测试通过；
  官网、工作台和 Spring Boot JAR 生产构建通过。
- 验证：公开作品详情集成测试覆盖封面和图片原图 URL，首页运营集成测试覆盖轮播原图 URL；
  `git diff --check` 与发布脚本语法检查通过。
- 部署：完成官网、工作台、后端 JAR、systemd 和 Nginx 配置备份与替换，备份目录为
  `/home/apps/wedding-platform/backups/20260719-175622`；本次没有 Flyway 迁移或数据库备份，
  生产 schema 保持 `V14`。
- 部署：服务为 `active`，Nginx 配置有效；正式首页、工作台和公开状态接口返回 `200`，
  原图临时探针访问成功并已删除，不存在的原图路径返回 `404`。
- 验证：线上 JAR SHA-256 为
  `8a9c5dc1d41fd8560195cf7b2336bba0f42aad4c1dd7c38dea7e1f8bea4754ba`，
  与本地构建一致，官网和工作台线上目录与本地 `dist` 无差异。
- 按用户安排未执行生产业务页面浏览器人工验收；当前公开项目、作品集和轮播为空，后续由用户
  使用正式内容确认原图加载、构图和移动端流量表现。

## 2026-07-18

### 工作台 Element Plus 按需拆分

- 新增 `unplugin-vue-components`，通过 Element Plus 解析器按懒加载页面引入实际使用的组件、
  指令和 CSS；移除入口完整插件注册及全量样式加载。
- 保留 `ElMessage`、`ElMessageBox` 的页面级异步加载，并显式引入两者基础样式，现有业务页面
  和路由结构不变。
- 工作台生产构建主入口 JS 从 `791.85 kB` 降至 `52.72 kB`，入口 CSS 从 `409.66 kB`
  降至 `94.33 kB`，不再出现 chunk 超过 `500 kB` 的构建警告。
- 验证：使用 `node:22.18.0-bookworm-slim` Docker 执行干净的
  `npm ci && VITE_BASE_PATH=/console/ npm run build`，构建通过且依赖锁文件可复现。
- 验证：使用本地生产构建和模拟 API，在 `1440x1000` 与 `390x844` 视口检查登录页、项目页、
  加载遮罩、项目弹窗、日期选择、消息提示和删除确认框；无横向溢出、控制台错误、警告或
  页面脚本异常。
- 部署：本批次尚未发布生产，没有后端、数据库、官网、生产配置或线上状态变化。

### 首页轮播、客户中心、数据统计与统一站内消息生产部署

- 完成 Flyway `V9` 至 `V14`：作品集级首页轮播、客户项目关联、客户站内消息、官网访问事件，
  以及将 `customer_notification` 迁移为面向所有账号的 `user_notification`。
- 新增 `/notifications` 权限并分配给 `ADMIN`、`CREATOR`；工作台提供消息列表、未读角标、
  只看未读、单条已读、全部已读和关联业务跳转，客户中心继续使用独立客户消息入口。
- 统一消息覆盖项目与作品集审核提交和结果、参与创作者增删、发布和下架、客户项目关联申请、
  客户评价提交和审核结果、评价回复提交和审核结果，以及新咨询线索。
- 修复 `site_visit_event.visitor_hash` 与 Hibernate schema 校验不一致，将字段统一为
  `VARCHAR(64)`；客户消息点击增加并发保护，避免连续点击重复提交已读请求。
- 新增 `UserNotificationFlowTests`，验证管理员、创作者和客户的收件人隔离、角色与接口隔离、
  跨收件人访问拒绝、乐观锁冲突、单条已读、未读数量和全部已读。
- 验证：后端完整测试共 26 个测试通过；官网和工作台生产构建通过，工作台主 chunk
  `791.85 kB` 的既知警告仍存在；`git diff --check` 和发布脚本语法检查通过。
- 部署：执行 `./deploy/scripts/deploy-local.sh`，Flyway `V9` 至 `V14` 全部成功，
  生产 schema 当前为 `V14`；`user_notification`、`site_visit_event`、
  `project_customer_application` 和 `homepage_carousel_item` 均已核验。
- 部署：生产服务为 `active`，Nginx 配置有效；官网、工作台、客户登录和公开状态接口返回
  `200`，未认证统计与消息接口返回 `401`，原图测试路径返回 `404`。
- 验证：线上 JAR SHA-256 为
  `56f94c4e237c4330d14b8002df685824735910c7d5b35e7a16e649bbcf696019`，
  与本地构建一致，官网和工作台线上目录与本地 `dist` 一致。
- 验证：正式域名在 `1440x1000` 和 `390x844` 视口检查首页、项目、评价、客户登录和工作台
  登录页，无横向溢出、按钮裁切、控制台错误或失败响应；浏览器统计请求使用本地 `204`
  拦截，没有写入生产访问事件。
- 备份目录为 `/home/apps/wedding-platform/backups/20260719-001010`；目录名中的 `20260719`
  来自时间超前的生产主机时钟，本次变更和部署实际记录日期为 2026-07-18。
- 生产当前没有站内消息和首页轮播配置；仅有有效管理员账号，因此没有使用生产客户或创作者
  执行认证业务流程，后续需在正式账号和内容建立后补充人工验收。

### 官网访问与运营统计

- 新增 Flyway `V13__create_site_visit_events.sql`，建立官网访问事件表，支持 `SITE`、
  `PROJECT`、`COLLECTION` 三类事件，并通过匿名访客、目标和 30 分钟时间桶唯一约束去重。
- 官网为公共访问生成独立本地匿名标识，服务端只保存 SHA-256 哈希，不保存原始 IP、手机号、
  客户账号或访问密码；埋点失败不阻断页面展示。
- 首页、项目列表、项目详情、作品集详情和客户评价公共路由记录官网访问；项目和作品集详情
  仅在内容成功加载后记录浏览，密码内容在正确解锁后才计数。
- 新增 `POST /api/public/analytics/visits` 和管理员
  `GET /api/admin/analytics/overview?days=30`；后者要求 `/analytics` 权限，返回访问量、
  独立访客、项目与作品浏览、咨询、创作者上传、内容状态、连续趋势和热门内容。
- 工作台“数据统计”由首页占位链接改为独立 `/console/analytics` 页面，支持近 7 天和近 30 天
  切换、趋势图、业务概览及热门项目和作品集排行。
- 新增 `docs/阶段四数据统计接口.md`，同步阶段三官网、阶段四运营接口和开发交接。
- 验证与部署：已随本批次完成完整测试、两个前端生产构建、正式域名浏览器检查和生产发布；
  Flyway `V13` 已执行，生产 schema 当前为 `V14`。

### 统一站内消息

- 新增 Flyway `V12__create_customer_notifications.sql`，建立按客户收件人隔离的站内消息表，
  保存消息类型、标题、内容、关联业务、阅读时间、审计字段、逻辑删除和乐观锁版本。
- 新增 Flyway `V14__generalize_user_notifications.sql`，将表重命名为 `user_notification`，
  增加 `/notifications` 权限并分配给管理员与创作者，客户接口保持兼容。
- 项目关联申请通过或驳回后自动通知申请客户；客户本人提交的评价通过、驳回或下架后自动通知
  对应客户，管理员和创作者代提交评价因没有客户账号收件人不生成客户消息。
- 管理员和创作者消息覆盖审核任务与结果、参与关系、发布下架、客户申请与评价、评价回复和
  咨询线索；操作人不会收到自己触发的同一条广播消息。
- 消息内容只使用项目编号，不写入完全隐藏项目的标题、日期、地点或新人称呼，避免通过通知
  绕过客户项目内容隐藏规则。
- 新增客户消息分页、未读数量、单条已读和全部已读接口；单条操作校验收件人归属和版本，
  全部已读只批量更新当前客户的未读消息。
- 官网客户中心新增“站内消息”入口、未读角标、只看未读、单条已读、全部已读和关联业务跳转，
  项目申请消息进入项目关联页，评价消息进入我的评价页。
- 工作台新增 `/console/notifications`，支持管理员与创作者的未读角标、消息列表、已读操作和
  关联业务跳转；后端接口为 `/api/notifications`。
- 验证与部署：统一消息集成测试及完整回归通过，`V12`、`V14` 已执行到生产，生产表为
  `user_notification`，旧 `customer_notification` 已不存在。

### 客户注册、项目关联与客户中心

- 新增 Flyway `V11__create_customer_project_applications.sql`，建立客户与婚礼项目的关联申请表；
  同一客户与同一项目复用唯一记录，支持 `PENDING`、`APPROVED`、`REJECTED`、乐观锁、
  审核信息和逻辑删除。
- 新增公开客户注册、客户昵称维护和客户专用认证状态；客户注册后分配既有 `CUSTOMER` 角色，
  官网与运营工作台使用独立本地存储，客户账号不能进入运营工作台。
- 官网新增客户登录、注册、项目关联、我的评价和账号设置页面；支持首次申请、驳回后重新提交、
  已关联项目查看、客户直接评价、评价修改与撤回、昵称和密码修改。
- 客户只能评价已审核关联项目中的参与创作者；客户称呼由当前账号昵称生成，不信任请求传入姓名。
  完全隐藏项目仍可用于关联和评价，但客户接口不返回项目标题、新人称呼、日期和地点。
- 管理员工作台新增“客户账号”入口，支持客户账号查询、启停、人工重置密码，以及项目关联申请
  列表、状态筛选、通过和驳回；账号停用后当前 JWT 立即失效，重置后客户下次登录必须先改密。
- 修复客户通过专用接口撤回自己尚未公开评价时，被通用后台账号类型校验拒绝的问题。
- 新增 `docs/阶段四客户中心接口.md`，同步阶段一账号接口、阶段四评价边界和开发交接。
- 验证与部署：已随本批次完成完整测试、官网与工作台生产构建和生产发布；Flyway `V11`
  已执行，客户账号、项目关联审核和客户中心页面已上线。

### 首页作品轮播与运营填写引导

- 保留 `V9__create_homepage_carousel.sql` 的已提交迁移记录，新增
  `V10__make_homepage_carousel_collection_based.sql`；由于 `V9` 尚未进入生产，`V10` 在同次
  迁移链中将轮播配置从单张 `photo_id` 改为唯一 `collection_id`，并逻辑停用旧的首页
  作品集推荐记录。
- 管理员轮播接口继续使用 `GET/PUT /api/admin/site/home/carousel`，每项直接引用一个已审核、
  公开发布且设置了有效封面的作品集，最多 5 项；封面变化时自动读取作品集当前封面，不再单独
  选择某张作品图片。
- 公开轮播响应补充作品标题、摘要、关联项目地点和日期；作品下架、隐藏、删除、取消封面、
  封面未通过审核或媒体处理失效后，官网自动过滤，后台保留失效原因供运营移除。
- 工作台首页运营页改为作品集候选搜索、拖动或按钮排序、水平/垂直焦点、桌面横屏与手机竖屏
  同步预览，并增加候选条件、字段来源和发布影响的就地填写说明。
- 首页顶部继续固定使用现有 `wedding-hero.png`、标题、文案和按钮；作品轮播下移并替换默认
  精选作品列表。存在搜索或分类条件时临时展示原作品结果网格，清除条件后恢复运营轮播；
  未配置有效轮播作品时隐藏整个作品区域。
- 首页人工推荐移除作品集类型，继续支持项目和客户评价；历史 `COLLECTION` 推荐只逻辑停用，
  不物理删除。
- 验证：在调整后端领域模型和 `V10` 后执行
  `cd wedding-server && JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH
  ./gradlew test --tests com.wedding.platform.operations.web.OperationsFlowTests --rerun-tasks`，
  该测试类 5 个测试通过；覆盖管理员权限、作品重复拒绝、作品元数据与焦点返回、下架隐藏和
  取消封面后的自动过滤。
- 验证与部署：当前作品集级实现已完成完整测试、两个前端生产构建、正式域名浏览器检查和
  生产发布；Flyway `V9`、`V10` 已执行，当前生产轮播配置为空。

### 运营工作台登录页图片

- 将新的婚礼图片同步为 `wedding-console/src/assets/login-wedding.png`，并将
  `LoginView.vue` 从旧 JPG 切换到新 PNG；原有 JPG 保留。
- 验证：使用 `node:22.18.0-bookworm-slim` Docker 和 `/console/` 基础路径执行工作台
  `npm ci && npm run build`，生产构建通过；主 chunk 仍提示约 `790.95 kB` 的既知警告。
- 部署：仅备份和替换生产工作台静态目录，未发布官网、后端或数据库变更，未重启后端服务；
  备份目录为 `/home/apps/wedding-platform/backups/20260718-202703-console-login`。
- 验证：发布命令确认 Nginx 配置有效、后端服务保持 `active`；线上登录图片 SHA-256 为
  `ee7724533c76566a4519536076160cf15642dab9da8406e56e58b110d4ddc4f1`，与本地一致。

### 官网首页中国风首屏图片

- 从远程提交 `0df84dd` 获取新的 `wedding-web/src/assets/wedding-hero.png`，尺寸为
  `1672 × 941`，作为官网首页首屏兜底图。
- `wedding-web/src/views/HomeView.vue` 已改为引用 PNG；原有 JPG 保留，未删除或覆盖。
- 验证：执行 `git fetch --prune origin`、图片文件类型检查和 SHA-256 校验，并人工检查构图。
- 验证：使用 `node:22.18.0-bookworm-slim` Docker 执行官网 `npm run build`，生产构建通过；
  新图片打包产物约 `2.17 MB`。
- 部署：仅备份和替换生产官网静态目录，未发布工作台、后端或数据库变更，未重启后端服务；
  备份目录为 `/home/apps/wedding-platform/backups/20260718-200145-web-hero`。
- 验证：线上官网目录与本地 `wedding-web/dist` 无差异；新图片 SHA-256 为
  `ee7724533c76566a4519536076160cf15642dab9da8406e56e58b110d4ddc4f1`，与本地一致。
- 验证：Nginx 配置检查通过，后端服务保持 `active`；正式首页、工作台、公开状态接口和新图片
  均返回 `200`，图片响应类型为 `image/png`。
- 验证：使用正式域名在 `1440x1000` 和 `390x844` 视口检查首页首屏，文字可读、人物主体
  保留，无明显遮挡或横向溢出。

### 生产人工验收与当前数据状态

- 用户通过生产管理员主动完成两次咨询提交和一次跟进更新、空首页推荐保存、两个未引用停用分类
  删除、创作者逻辑删除及删除后登录拒绝、一个测试作品集逻辑删除。
- 用户将保留作品集重新提交审核，通过 7 个字段和 15 张图片后公开发布，再执行下架和封面修改；
  当前状态为 `DRAFT + OFFLINE + PUBLIC`，验证下架后修改必须重新提交变化项审核。
- 上述线上数据变化均为用户主动操作，不执行恢复；当前仅管理员账号有效，现有项目均已逻辑
  删除，公开婚礼项目和公开作品集列表均为 0，生产咨询线索为 2 条，首页推荐和公开评价为空。
- 逻辑删除记录和历史业务、审核、审计关系继续保留，图片物理文件仍按长期保留规则保存。

### 下架内容重新上架与配置、创作者删除

- 项目和作品集发布接口支持将未修改的 `APPROVED + OFFLINE` 内容直接重新上架；重新发布
  会更新发布配置、发布时间和版本，使旧密码访问会话失效。
- 项目、作品集资料更新及图片排序、封面设置增加无变化识别；相同内容不递增版本、不撤销
  审核任务，也不阻断下架内容直接重新上架。
- 下架后实际修改仍进入 `DRAFT + OFFLINE`，必须重新提交变化项并审核通过；参与创作者
  调整新增兼容历史数据的审核项，图片顺序变化会使变化图片回到草稿，删除已通过图片会使
  剩余有效图片重新进入审核。
- 修复已发布项目仍可通过参与者分配接口修改参与关系的问题，项目发布期间参与者分配保持锁定。
- 新增分类和标签逻辑删除接口及工作台删除入口；仍被未删除作品集引用时返回冲突，历史记录
  保留，已逻辑删除名称因现有数据库唯一约束不能重复创建。
- 新增创作者账号逻辑删除接口、乐观锁版本和工作台删除入口；删除后立即停用当前 JWT 与密码
  登录，从账号及可选创作者列表移除，同时保留历史项目、作品集、评价和审计关联。
- 本批次未新增 Flyway 迁移，继续使用现有逻辑删除、时间和乐观锁字段。
- 验证：后端 `clean test` 共 24 个测试通过，无失败、错误或跳过；覆盖项目与作品集未修改
  直接重新上架、字段和参与创作者修改后发布拒绝、图片顺序和已通过图片删除重审、配置引用
  保护及创作者删除。
- 验证：`./deploy/scripts/build-all.sh` 完成官网、工作台和 Spring Boot JAR 生产构建；
  工作台仍提示主 chunk `790.95 kB` 超过 500 kB。
- 部署：与阶段四 `V8` 一并执行 `./deploy/scripts/deploy-local.sh`，完成应用与配置备份、
  官网和工作台替换、后端发布、Nginx 重载、systemd 重启及正式域名验收；最终备份目录为
  `/home/apps/wedding-platform/backups/20260718-174628`。
- 部署：服务保持 `active`，线上官网、工作台、后端 JAR、Nginx 和 systemd 配置与本地
  构建及仓库一致；本批次应用变更已上线。

### 客户评价、咨询线索和首页人工推荐

- 新增 Flyway `V8`，建立客户评价、创作者回复、咨询线索和首页推荐配置表，并新增
  `/operations/feedback` 权限分配给管理员与创作者。
- 实现管理员和创作者代提交评价、原提交人或管理员修改与公开前撤回、管理员审核公开、
  驳回和下架；创作者只能在参与项目中为自己代提交，被评价创作者可提交经管理员审核的回复。
- 官网公开评价统一脱敏客户称呼，只展示公开项目下已审核发布的评价和回复；新增评价列表页，
  首页和项目详情接入评价内容。
- 实现官网咨询提交、隐藏蜜罐和单进程 IP 每小时 5 次限制；生产 Nginx 覆盖客户端传入的
  转发地址，后端优先使用可信 `X-Real-IP`，并周期清理过期限流桶，避免伪造地址绕过限制或
  长期积累无效内存记录。
- 管理员可筛选咨询线索并维护 `NEW`、`CONTACTED`、`FOLLOWING`、`COMPLETED`、
  `INVALID` 状态及跟进备注。
- 实现项目、作品集和评价的首页人工推荐、置顶与手动排序；无有效配置时回退最近发布内容，
  失效推荐不进入候选也不占展示数量，替换配置采用逻辑停用与重新激活。
- 工作台新增客户评价、咨询线索和首页运营页面；官网首页新增咨询表单和推荐内容，
  官网 Vite 开发代理支持 `VITE_API_PROXY_TARGET`。
- 新增 `docs/阶段四客户评价与运营接口.md`，同步阶段三边界和开发交接；该次 `V8` 上线范围
  仍由管理员或创作者代提交评价，客户注册和客户中心随后已在 `V11` 完成。
- 验证：后端 `clean test` 共 23 个测试通过，无失败、错误或跳过；新增用例确认蜜罐请求
  不落库，同一可信真实 IP 即使携带不同伪造转发地址，第 6 次提交仍返回 `429`。
- 验证：使用 `node:22.18.0-bookworm-slim` Docker 分别执行官网和工作台 `npm run build`，
  两个生产构建均通过；工作台仍提示主 chunk 超过 500 kB。
- 验证：独立 H2 环境完成 Flyway `V1` 至 `V8` 迁移；隔离浏览器走通评价撤回、咨询跟进、
  首页推荐、官网咨询提交、公开评价列表和项目评价展示。
- 验证：`1440x1000` 和 `390x844` 共检查 11 个页面状态，无横向溢出、按钮裁切、
  浏览器错误或非预期失败请求；`git diff --check` 通过。
- 部署：Flyway 于 2026-07-18 17:37 成功执行 `V8`，四张运营表及权限资源均已核验；
  `/operations/feedback` 已分配给 `ADMIN` 和 `CREATOR`，该次部署将 schema 升级至 `V8`。
- 部署：首次发布备份目录为 `/home/apps/wedding-platform/backups/20260718-173725`，
  最终重复发布后的最新备份目录为 `/home/apps/wedding-platform/backups/20260718-174628`；
  本次兼容性向前迁移按常规发布约定未执行数据库备份。
- 验证：正式首页、婚礼项目、客户评价、工作台及新增公开 API 返回 `200`；评价、咨询和
  首页运营后台接口未认证返回 `401`，原图测试路径返回 `404`。
- 验证：线上后端 JAR SHA-256 为
  `06332af867935126292ee084bdd11aef189eaac7dd8618391d1c0f73502cef65`，与本地一致，
  官网和工作台目录无差异，Nginx 与 systemd 配置与仓库一致。
- 验证：正式域名在 `1440x1000` 和 `390x844` 下检查官网首页、婚礼项目、客户评价和
  工作台登录页，共 8 个页面状态；无横向溢出、按钮裁切、控制台错误、页面异常或失败请求。

### 管理员与创作者完整流程隔离验收

- 使用独立 H2 内存库、临时媒体目录和本地构建产物完成 Flyway `V1` 至 `V7` 迁移，不连接
  或修改生产数据库和生产媒体目录。
- 创作者完成首次改密、头像上传和资料完善，创建项目及关联作品集，上传两张真实 JPEG、设置
  封面，并分别提交项目和作品集审核。
- 管理员完成项目字段审核、作品集字段与图片审核，以密码访问方式发布项目和作品集；官网错误
  密码提示、正确密码解锁和两张作品图片加载均正常，审核字段通过后的网格布局保持正常。
- 管理员通过工作台先下架作品集再下架项目；创作者重新登录后依次删除作品集和项目，列表记录
  均移除，两个详情接口均按预期返回 `404`。
- 验证：检查 `1440x1000` 的首次资料完善、项目提交、作品集提交和删除完成截图，无控件错位、
  内容遮挡或横向溢出；续跑阶段浏览器控制台无错误，除预期 `404` 外无失败请求。
- 部署：本次只进行隔离验收和文档同步，没有修改应用代码、数据库 schema、生产配置或线上
  状态，因此未执行生产部署；生产账号完整人工流程仍保留为待办。

### 审核中心字段布局修复与“糖诗·美学”品牌上线

- 修复审核中心字段通过后复选框消失、三列网格未同步收缩，导致字段内容挤入 22 px 窄列的
  布局问题；默认使用内容与状态两列，仅待审核字段显示复选框时使用三列。
- 新增根品牌资产目录 `brand/`，提供横版、方形、深浅背景、单色、favicon 和水印资源；
  新增 `deploy/scripts/sync-brand-assets.sh`，全量构建前同步官网、工作台和后端运行时副本。
- 官网首页、项目列表、项目详情和作品集详情统一使用“糖诗·美学”，并更新首页 H1、页尾、
  浏览器标题、favicon、动态标题和无障碍名称。
- 工作台登录页、首次登录页、侧边栏和移动导航完成品牌替换；登录页使用真实婚礼照片，
  增加密码显隐、加载状态、防重复提交和认证、权限、网络、服务端错误的分级提示。
- 后端预览图改为加载 `classpath:/brand/watermark.png` 透明品牌水印并在右下角低干扰合成；
  缩略图和原图不加水印，历史预览图本轮未批量重建。
- 验证：后端 `clean test` 共 19 个测试通过；使用 `node:22.18.0-bookworm-slim` Docker
  分别执行官网和工作台 `npm run build`，两个生产构建均通过，工作台仍有主 chunk
  超过 500 kB 的警告。
- 验证：`git diff --check`、品牌同步和全量构建脚本 `bash -n` 通过；后端 JAR 包含品牌水印。
- 验证：审核字段通过后的桌面和手机布局无横向溢出；登录页检查 `1440x1000`、`1024x768`、
  `390x844` 和 `360x800`，密码显隐实际切换正常；官网首页桌面和手机端首屏品牌显示正常。
- 部署：执行 `./deploy/scripts/deploy-local.sh`，后端 `clean test` 共 19 个测试通过，官网、
  工作台和 Spring Boot JAR 构建通过；完成应用与配置备份、文件替换、systemd 重启、
  Nginx 校验和正式域名验收，备份目录为
  `/home/apps/wedding-platform/backups/20260718-103325`。
- 部署：本次没有 Flyway 迁移或数据库备份，生产 schema 保持 `V7`；systemd 服务为
  `active`，应用在 16.774 秒内启动，官网、工作台和公开状态接口返回成功，未认证审核接口
  返回 `401`，原图测试路径返回 `404`。
- 验证：线上官网和工作台目录与构建输出一致，线上后端 JAR SHA-256 为
  `b988258a72650e8aa72cfdc563f5699494db89c6ab542f5d1863599fd9b8786d`，与本地一致；
  正式官网和登录页在 `1440x1000`、`390x844` 均完整渲染且无页面溢出或图片加载失败。

### “糖诗·美学”品牌与后台登录页需求

- 确认正式品牌名为“糖诗·美学”，中文名作为官网和工作台第一品牌信号。
- 新增 `docs/品牌与后台登录页设计要求.md`，明确 Logo 方向、资源规格、全站替换范围、
  品牌水印迁移和登录页桌面/移动端验收标准。
- 更新主产品方案和开发交接，将品牌升级列为待实现事项；本次没有修改应用代码或生产环境。
- 验证：人工核对当前前端品牌文本和水印配置，`git diff --check`。

### 修复上传图片自动翻转

- 修复手机 JPEG 依赖 EXIF Orientation 显示方向，但后端生成预览图和缩略图时忽略方向元数据，
  导致上传后横置、倒置或镜像的问题。
- 引入 `metadata-extractor 2.20.0` 读取 JPEG EXIF，在缩放和加水印前归一化方向 1 至 8；
  原图保持不变，数据库宽高改为转正后的展示尺寸。
- 新增非对称四象限图片测试，覆盖 8 种方向的尺寸交换和四角像素位置。
- 验证：后端 `clean test` 共 18 个测试通过。
- 验证：开发机默认 Node.js 16 直接执行两个 `npm run build` 时因不支持
  `node:util.styleText` 失败；随后执行 `./deploy/scripts/build-all.sh`，官网、工作台和
  Spring Boot `bootJar` 构建通过，工作台仍有主 chunk 超过 500 kB 的警告。
- 验证：`git diff --check` 通过。
- 部署：执行 `./deploy/scripts/deploy-local.sh`，脚本内后端 `clean test` 共 18 个测试通过，
  官网、工作台和 Spring Boot `bootJar` 构建通过；工作台仍有主 chunk 超过 500 kB 的警告。
- 部署：完成应用与配置备份、文件替换、systemd 重启、Nginx 校验和正式域名验收；备份目录为
  `/home/apps/wedding-platform/backups/20260718-085606`，本次没有 Flyway 迁移或数据库备份。
- 验证：systemd 服务为 `active`，应用在 17.323 秒内启动，生产 schema 保持 `V7`；官网、
  工作台、公开状态和公开作品集接口返回 `200`，Nginx 配置检查通过。
- 验证：线上后端 JAR 与本次构建哈希一致并包含 `metadata-extractor 2.20.0`，官网和工作台
  线上文件与构建输出一致。
- 已有错误预览图和缩略图不会自动重建，需删除并重新上传对应图片，或另行执行派生图重建。

### 作品集列表补充发布入口

- 修复管理员看到作品集为 `APPROVED + READY`，但作品集列表没有发布操作的问题。
- 作品集列表在 `READY` 状态下新增发布按钮，复用审核中心的公开、密码访问和隐藏发布弹窗；
  发布成功后刷新列表，已发布内容继续显示下架操作。
- 执行 `./deploy/scripts/deploy-local.sh`，后端 `clean test` 共 17 个测试通过；官网、
  工作台和 Spring Boot `bootJar` 构建通过，工作台仍有主 chunk 超过 500 kB 的警告。
- 本次没有数据库变更，生产 schema 保持 `V7`；发布脚本完成应用与配置备份、文件替换、
  服务重启、Nginx 校验和正式域名验收，备份目录为
  `/home/apps/wedding-platform/backups/20260718-083159`。
- 线上 systemd 服务为 `active`，正式工作台和公开状态接口返回成功；线上工作台产物与
  本次构建完全一致，作品集页面产物已确认包含“发布作品集”入口。

### 密码访问、公开项目与逻辑删除生产部署

- 执行 `./deploy/scripts/deploy-local.sh`，后端 `clean test` 共 17 个测试通过；官网、
  工作台和 Spring Boot `bootJar` 生产构建通过，工作台仍有主 chunk 超过 500 kB 的警告。
- 发布密码访问、公开婚礼项目、项目与作品集逻辑删除、作品集列表下架和对应官网页面。
- 本次没有新增 Flyway 迁移，生产 schema 保持 `V7`；按常规发布约定未执行数据库备份。
- 发布脚本完成应用与配置备份、文件替换、systemd 重启、Nginx 校验和正式域名验收；
  备份目录为 `/home/apps/wedding-platform/backups/20260718-081517`。
- systemd 服务为 `active`；官网、婚礼项目页、工作台、审核中心和公开 API 返回 `200`，
  未认证审核接口返回 `401`，原图测试路径返回 `404`。
- 官网、工作台、后端 JAR、systemd 和 Nginx 线上文件与本次构建及仓库配置一致。
- 公开接口当前返回 0 个婚礼项目和 1 个作品集；访问日志确认两个原有项目已在本次部署前
  由管理员主动下架，不是发布回归。
- 生产管理员与创作者账号的完整人工业务流程尚待体验，本次未将该项记录为已通过。

## 2026-07-17

### 密码访问、公开婚礼项目与逻辑删除

- 项目和作品集发布支持 `PASSWORD`，管理员发布时设置访问密码，数据库只保存 BCrypt 摘要。
- 新增默认 30 分钟的路径限定 `HttpOnly + SameSite=Lax` 访问 Cookie，签名令牌绑定内容类型、
  内容编号和版本，下架、删除或重新发布后旧会话失效。
- 增加相同客户端、相同内容 10 分钟内最多 10 次失败密码尝试限制。
- 新增公开婚礼项目列表、关键词与地区筛选、详情、参与创作者和项目下公开作品集接口。
- 官网新增婚礼项目列表、详情和项目/作品集共用密码访问页；密码内容不进入公开列表。
- 新增项目与作品集逻辑删除接口，已发布内容必须先下架，项目存在作品集时阻止删除。
- 工作台项目和作品集列表增加删除入口，作品集列表新增已发布内容直接下架入口。
- 调整项目和作品集工作台表格，桌面端操作按钮可见，移动端改为无需横向滚动的卡片式行。
- 本批次复用现有密码摘要和逻辑删除字段，没有新增 Flyway 迁移。
- 验证：后端 `clean test` 共 16 个测试通过。
- 验证：`./deploy/scripts/build-all.sh`，官网、工作台和 Spring Boot `bootJar` 构建通过；
  工作台仍有主 chunk 超过 500 kB 的警告。
- 验证：使用本地构建产物和只读模拟 API，在 `1440x1000`、`390x844` 视口检查项目列表、
  项目详情、密码页及工作台项目/作品集列表，无横向溢出或按钮裁切。
- 验证：`git diff --check` 通过。
- 当时部署未执行；本批次后续已于 2026-07-18 部署，结果见上方记录。

### 审核中心默认待审核队列

- 审核中心进入页面、重置筛选和切换项目/作品集时默认查询 `PENDING` 内容，草稿不再混入
  可操作的审核队列。
- 默认待审核队列为空时显示“暂无待审核内容”；清空审核状态后仍可查看草稿、已通过和其他状态。

### 婚礼项目发布与下架

- 新增管理员项目发布和下架接口，发布前校验 `APPROVED + READY`、当前字段全部通过和
  乐观锁版本。
- 项目发布支持 `PUBLIC`、`HIDDEN`，密码访问继续明确拒绝；发布后记录管理员和时间并锁定
  公共资料，下架时记录原因并恢复编辑。
- 项目列表和审核中心均新增发布、下架操作，修复项目显示“可发布”但没有可执行动作的问题。
- 项目响应补充发布时间、发布管理员和下架原因。
- 验证：`JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew clean test`，
  共 15 个测试；项目审核集成测试覆盖管理员权限、密码可见性拒绝、发布锁和下架后恢复编辑。
- 验证：`./deploy/scripts/build-all.sh`，官网、工作台和 Spring Boot `bootJar` 构建通过；
  工作台仍有主 chunk 超过 500 kB 的警告。
- 部署：执行 `SKIP_TEST=1 SKIP_BUILD=1 ./deploy/scripts/deploy-local.sh`，完成应用与配置备份、
  发布、systemd 重启、Nginx 校验和正式域名验收；备份目录为
  `/home/apps/wedding-platform/backups/20260718-065257`，按常规发布约定未执行数据库备份。
- 验证：生产 schema 保持 `V7`，官网、工作台、后端 JAR、systemd 和 Nginx 线上文件与构建输出
  一致；正式域名公开路由返回 `200`，未认证审核接口返回 `401`，原图路径返回 `404`。
- 验证：Chromium 在 `1440x1000` 和 `390x844` 视口确认两个项目发布按钮均可用，审核中心默认
  请求包含 `reviewStatus=PENDING`，无控制台错误、失败请求、横向溢出或按钮裁切。
- 线上状态：生产管理员随后通过移动端工作台成功公开发布两个原有 `READY` 项目，发布接口均返回
  `200`，当前两个项目均为 `APPROVED + PUBLISHED + PUBLIC`。
- 上述 `20260718` 目录名和日志时间由生产主机本地时间生成，本次部署记录日期为
  2026-07-17。

### 生产部署数据库备份约定

- 明确后续常规生产发布不停止服务导出或备份数据库，只保留官网、工作台、后端 JAR、
  systemd 和 Nginx 配置备份。
- 数据库继续统一通过 Flyway 向前迁移；应用文件回滚不自动回退 schema，后续迁移必须
  与上一版应用兼容。
- `deploy-local.sh` 原本即不包含数据库备份逻辑，本次只同步部署说明和开发交接。
- 验证：`bash -n deploy/scripts/deploy-local.sh`、`git diff --check` 通过。

### Flyway V7 与字段级审核正式部署

- 发布前确认生产 MySQL 为 `8.0.32`、Flyway 最新成功版本为 `V6`，且 `V7` 的三张审核表和
  项目审核字段尚不存在；systemd 服务、Nginx、`/tmp` 权限和磁盘余量正常。
- 在短暂停止后端写入期间完成生产数据库逻辑备份并通过压缩文件校验，备份目录为
  `/home/apps/wedding-platform/backups/20260718-060025-pre-v7`；目录名由生产主机本地时间自动生成，
  本次部署记录日期为 2026-07-17。
- 执行 `SKIP_TEST=1 SKIP_BUILD=1 ./deploy/scripts/deploy-local.sh` 发布前已完成完整测试和构建的
  官网、工作台和后端产物；应用与配置备份目录为
  `/home/apps/wedding-platform/backups/20260718-060026`。
- Flyway 启动日志确认 `V7 - create review revision tables` 成功执行，生产 schema 当前为 `V7`；
  `review_task`、`review_item`、`review_action_log`、项目四个审核字段和相关索引均已核验。
- systemd 服务保持 `active`，Nginx 配置检查通过；官网、工作台、`/console/reviews`、公开状态、
  分类和作品列表接口返回 `200`，未认证项目与作品集审核接口返回 `401`，原图路径返回 `404`。
- 使用未落盘的 5 分钟短期认证令牌验证 `/api/auth/me`、项目审核队列、作品集审核队列和运营概览，
  响应结构均正确。
- 使用生产主机 Chromium 在 `1440x1000` 和 `390x844` 视口检查正式审核中心的作品集/项目切换
  与详情抽屉；无控制台错误、失败请求、全局横向溢出或按钮文字裁切。

### 字段级审核、内容快照与修订记录

- 新增 Flyway `V7`，为婚礼项目补充审核元数据，并建立 `review_task`、
  `review_item` 和 `review_action_log`。
- 项目和作品集每次提交生成递增修订任务，字段与图片保存提交快照和当前版本标记。
- 首次提交审核全部字段；再次提交只审核变化字段，已通过且未修改的字段沿用原结论。
- 待审期间编辑会撤回未处理审核项并恢复上一版有效结论；删除驳回图片保留
  `REMOVED` 审核记录。
- 新增项目提交、项目审核队列、字段批量通过或驳回和项目审核历史接口。
- 作品集审核增加关联项目、标题、介绍、分类、标签和封面字段级批量审核。
- 工作台项目页新增提交与审核历史，审核中心新增项目/作品集分段视图和修订记录。
- 管理员概览的待审核、部分驳回数量已包含婚礼项目。
- 验证：后端 `clean test` 共 15 个测试通过。
- 验证：`./deploy/scripts/build-all.sh`，官网、工作台和 Spring Boot `bootJar` 构建通过；
  工作台仍有主 chunk 超过 500 kB 的警告。
- 验证：使用隔离 H2 数据库启动后端，Flyway `V1` 至 `V7` 全部迁移成功，
  `http://127.0.0.1:18080/api/public/status` 返回 `UP`。
- 验证：工作台开发服务代理至隔离后端，认证登录、项目与作品集审核队列和运营概览
  接口返回成功；隔离数据首次提交生成 6 个项目字段项、6 个作品集字段项和 1 个图片项。
- 验证：使用 Chromium 在 `1440x1000` 和 `390x844` 视口检查项目/作品集切换、
  审核详情、批量选择和修订记录；按生产 Nginx 路由约定将 `/media` 替换为本地测试图，
  检查中无控制台错误、失败请求、页面横向溢出或按钮文字裁切。
- 验证：`git diff --check` 通过。
- 部署：已完成，结果见本日期“Flyway V7 与字段级审核正式部署”。

### 阶段三审核发布与官网正式接口

- 新增 Flyway `V6`，补充作品集提交、审核人、审核时间和驳回原因。
- 实现创作者提交审核、待审核修改自动撤回、图片批量通过或驳回和删除驳回图片后的状态重算。
- 实现作品集资料通过或驳回、可发布状态计算、管理员发布下架和发布锁定。
- 新增公开分类、作品列表、关键词与分类筛选和作品详情接口，只返回审核通过的水印预览图。
- 工作台新增审核中心，图片管理页新增提交审核、图片状态和驳回原因。
- 工作台首页移除静态指标与队列，改为真实运营概览接口。
- 官网首页移除硬编码作品，接入正式公开接口并新增作品集详情与预览图库。
- 新增 `docs/阶段三审核发布与官网接口.md` 和阶段三完整流程集成测试。
- 验证：后端 `clean test` 共 14 个测试通过。
- 验证：`./deploy/scripts/build-all.sh`，官网、工作台和 Spring Boot `bootJar` 构建通过；
  工作台仍有主 chunk 超过 500 kB 的警告。
- 验证：`git diff --check`、两个部署脚本 `bash -n` 通过。
- 部署：首次发布时 V6 在创建 `idx_work_collection_review_queue` 阶段因生产主机
  `/tmp` 权限为 `0700` 导致 InnoDB 无法创建临时归并文件，应用文件由发布脚本自动回滚；
  确认其他 V6 schema 变更已完成后，将 `/tmp` 恢复为标准 `1777`、补建索引并修复
  Flyway 失败记录为成功。
- 部署：修正 systemd 219 兼容性，将服务 unit 的 `ReadWritePaths` 改为
  `ReadWriteDirectories`；最终部署备份为
  `/home/apps/wedding-platform/backups/20260717-230529`。
- 部署：生产 schema 已为 `V6`，systemd 服务启动并通过 Flyway 校验；官网、工作台、
  `/console/reviews`、公开分类、公开作品列表接口均返回 `200`，未认证审核接口返回
  `401`，原图测试路径返回 `404`。

### 阶段二工作台与本机生产发布

- 工作台新增婚礼项目列表、筛选、创建、编辑和管理员参与创作者分配。
- 工作台新增分类标签创建、编辑、启停和排序管理。
- 工作台新增作品集筛选、创建、编辑、项目关联、分类标签和管理员共同创作者分配。
- 工作台新增作品图片批量上传、预览、完整排序、封面设置和逻辑删除。
- 新增阶段二统一 API 封装、状态与错误提示工具，并按权限资源接入路由和导航。
- 工作台 Vite API 代理支持通过 `VITE_API_PROXY_TARGET` 覆盖目标地址。
- 新增 `deploy/scripts/deploy-local.sh`，支持在生产主机直接执行测试、构建、备份、
  应用与 Nginx 发布、失败回滚和正式域名验收。
- 更新 `deploy/README.md`、阶段二接口文档和开发交接。
- 验证：`bash -n deploy/scripts/deploy-local.sh` 和 `git diff --check` 通过。
- 验证：`./deploy/scripts/deploy-local.sh` 内执行后端 `clean test`，13 个测试通过。
- 验证：官网、工作台和 Spring Boot `bootJar` 生产构建通过；工作台仍有主 chunk
  超过 500 kB 的警告。
- 部署：Flyway `V4`、`V5`、阶段二后端、工作台页面和 Nginx 媒体路由已部署到
  `photo.shop-hz.top`，生产 schema 当前为 `V5`。
- 部署：systemd、Nginx 和构建产物比对通过；官网、工作台、工作台深层路由和 API
  返回成功状态，原图测试路径返回 `404`。
- 回滚点：`/home/apps/wedding-platform/backups/20260717-214359`。

### 阶段二作品图片处理

- 新增 Flyway `V5`，建立媒体资源、作品图片及作品集封面外键。
- 实现 JPEG/PNG 真实格式校验、尺寸与 SHA-256 提取、UUID 分层存储。
- 实现统一水印预览图和缩略图生成，原图路径不通过接口或 Nginx 公开。
- 实现作品图片批量上传、完整排序、封面设置、逻辑删除和作品集版本递增。
- 实现图片操作的权限、参与关系、发布锁、乐观锁和操作日志校验。
- 增加上传事务回滚后的文件清理与对应集成测试。
- 新增 `docs/阶段二图片接口.md`，并补充 Nginx 预览图和缩略图静态路由。
- 改进全量构建脚本的 Node.js/Docker 兼容路径，并修复 Java 17 版本识别。
- 验证：`cd wedding-server && JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew clean test`，13 个测试通过。
- 验证：`./deploy/scripts/build-all.sh`，官网、工作台和 Spring Boot `bootJar` 构建通过。
- 验证：使用临时主配置包含 `deploy/nginx/photo.shop-hz.top.conf` 执行 Nginx `-t`，语法检查通过。
- 部署：未执行，本次阶段二数据库、后端接口和媒体 Nginx 路由尚未上线。

### 阶段二分类与作品集协作

- 实现管理员分类和标签查询、创建、编辑、启停、排序及重复名称校验。
- 实现作品集表单启用分类标签选项接口。
- 实现独立或关联项目的作品集创建、编辑、详情和分页查询。
- 实现作品集共同创作者分配、创作者数据范围和关联项目参与关系校验。
- 实现作品集乐观锁、已发布锁定及分类、标签、作品集操作日志。
- 新增 3 个作品集流程集成测试与 `docs/阶段二作品集接口.md`。
- 验证：`JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew test`，10 个测试通过。
- 验证：`JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew bootJar`。
- 部署：未执行，本次仅完成本地开发与验证。

### 阶段二婚礼项目基础

- 新增 Flyway `V4`，建立婚礼项目、项目参与者、分类、标签、作品集及关联表。
- 新增统一业务实体字段和项目、分类、标签、作品集 JPA 基础模型。
- 实现婚礼项目创建、编辑、详情、分页查询和管理员参与者分配接口。
- 实现创作者“创建人或参与者”数据范围、已发布锁定、乐观锁版本校验和操作日志。
- 新增项目流程集成测试与 `docs/阶段二项目接口.md`。
- 验证：`JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew test`，7 个测试通过。
- 验证：`JAVA_HOME=/opt/java/jdk17 PATH=/opt/java/jdk17/bin:$PATH ./gradlew bootJar`。
- 部署：未执行，本次仅完成本地开发与验证。

### 文档交接规范

- 新增 `docs/开发交接.md`，集中记录当前阶段、生产状态、安全约束、最近验证和下一步。
- 更新 `AGENTS.md`，要求后续每次变更同步维护交接文档和本日志。
- 校正 Java 版本、数据库用户、DNS 状态和证书路径等陈旧说明。
- 验证：人工核对当前代码、部署配置、Git 状态和线上已完成检查。

### 生产登录修复

- 将正式域名及其 `www` 别名加入 Spring Security CORS 白名单。
- 增加正式域名 Origin 登录集成测试。
- 创建首个生产管理员，并要求首次登录修改临时密码。
- 初始化完成后关闭管理员引导，并清空环境文件中的临时密码。
- 验证：`./gradlew test`、`bootJar`、iot 服务重启、正式 Origin 正确凭据返回 `200`、错误凭据返回 `401`。

### 域名与 HTTPS

- 配置 `photo.shop-hz.top` A 记录指向 `47.104.21.68`。
- 更新并部署重新签发的 DigiCert 证书，覆盖主域名和 `www` 别名。
- Nginx 配置检查与重载通过，旧证书已在服务器备份。
- 验证：官网与工作台返回 `200`，API 状态返回 `UP`，线上证书序列号与新证书一致。

### 首次生产部署

- 将官网、工作台和 Spring Boot 服务部署到 iot。
- 使用独立 `wedding_platform` schema 和 `wedding_app` 数据库用户，Flyway 迁移至 `V3`。
- 后端改为 Java 17 目标，适配 iot 的 JDK 17。
- 配置 systemd、Nginx、HTTPS 部署和回滚脚本。
- 验证：后端测试和 `bootJar`、两个 Vue 生产构建、生产 Flyway、systemd、Nginx 及 API 健康检查通过。

### 阶段一账号体系

- 实现手机号密码登录、JWT、RBAC、创作者账号管理和多职业角色。
- 实现首次改密、头像上传、资料完善、前后端访问保护和操作日志。
- 新增 Flyway `V1` 至 `V3` 及完整账号流程集成测试。
- 验证：`./gradlew test`、官网与工作台生产构建通过。
