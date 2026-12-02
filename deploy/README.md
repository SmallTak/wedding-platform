# Deploy

2026-12-02 16:22：对外名称由唐诗美学更正为糖诗美学。口号只留在官网首页和小程序首页，工作台不再每页重复。小程序「我的」为列表。`deploy/scripts/deploy-local.sh` 后端测试 1 分 16 秒通过。16:22:18 重启，MainPID 32126，没有新的数据库迁移，健康检查 UP。应用备份 `/home/apps/wedding-platform/backups/20261202-162217`。发布不备份数据库。
小程序 0.1.21 / 121 于 16:25 用官方 CI 上传开发版，机器人 1，整包 177182 字节，压缩包 148892 字节。未提交审核，体验版不会因此自动切换。

2026-12-02 15:47：品牌文案和标志改为唐诗美学，口号改为「重要场合 找糖诗」，官网首页加上客户评价区，小程序「我的」改为头像和两张卡片，新上传图片使用唐诗美学水印。`deploy/scripts/deploy-local.sh` 后端测试 1 分 26 秒通过。15:47:46 重启，MainPID 20862，Flyway 仍是 V26，健康检查 UP。应用备份 `/home/apps/wedding-platform/backups/20261202-154745`。发布不备份数据库。
小程序 0.1.19 / 119 于 15:45 用官方 CI 上传开发版，机器人 1，整包 172407 字节，压缩包 145955 字节。未提交审核，体验版不会因此自动切换。

2026-12-02 15:15：管理端去掉预约收款入口，首页运营只留轮播和评价，作品分类只留婚礼定制，字标换成同域名小图。`deploy/scripts/deploy-local.sh` 后端测试 1 分 28 秒通过。15:15:38 重启，MainPID 11213，Flyway 仍是 V26，健康检查 UP。首页服务板块为空，两件公开作品都挂在婚礼定制。应用备份 `/home/apps/wedding-platform/backups/20261202-151537`。发布不备份数据库。
小程序 0.1.18 / 118 于 15:12 用官方 CI 上传开发版，机器人 1，整包 211355 字节，压缩包 164200 字节。未提交审核，体验版不会因此自动切换。

2026-12-02 14:44：积分商品详情、多图、「我的」页和唐诗美学印章字标已发布。`deploy/scripts/deploy-local.sh` 先跑过后端测试（1 分 16 秒，BUILD SUCCESSFUL），再构建官网、工作台和 JAR。14:44:35 重启，MainPID 702，Flyway 从 V25 迁到 V26，健康检查 UP。6 件积分商品公开列表和详情都可打开。应用备份 `/home/apps/wedding-platform/backups/20261202-144434`。发布不备份数据库。
小程序 0.1.17 / 117 于 14:48 用官方 CI 上传开发版，机器人 1，整包 793975 字节，压缩包 743283 字节。未提交审核，体验版不会因此自动切换。

2026-12-02：糖诗甄选写入 6 件模拟彩妆，公开接口返回 6 条，图片可打开。没有发版，没有重启后端，没有备份数据库，没有重新上传小程序。

2026-12-02 13:54：小程序首页去掉顶部「唐诗美学」字标，轮播贴顶，作品错落排列。开发版 0.1.16 / 116 已上传，整包 219427 字节。未提交审核，体验版不会因此自动切换。后端未重启，未备份数据库。

2026-12-02 13:37：小程序首页去掉服务场景，只保留轮播和作品列表。开发版 0.1.15 / 115 已上传，整包 217898 字节。未提交审核，体验版不会因此自动切换。后端未重启，未备份数据库。

2026-12-02 13:32：官网和管理端去掉预约须知、咨询表单和咨询线索入口，只替换静态文件。旧入口备份 `/home/apps/wedding-platform/backups/no-inquiry-20261202-133241`。后端未重启，MainPID 仍是 4462，未备份数据库。
小程序 0.1.14 / 114 于 13:33 上传开发版，机器人 1，整包 224361 字节。未提交审核，体验版不会因此自动切换。

2026-12-02 13:09：一级分类、积分商品和唐诗美学小程序已发布。`deploy/scripts/deploy-local.sh` 先跑后端 `clean test`（`:test` 完成，BUILD SUCCESSFUL，3 分 4 秒），再构建官网、工作台和 JAR。13:09 重启后 Flyway 为 V25，健康检查 UP，公开分类 19 条且没有上级，积分商品公开接口返回空数组。
小程序 0.1.13 / 113 于 13:11 用官方 CI 上传开发版，机器人 1，整包 285065 字节，无插件。未提交审核，体验版不会因此自动切换。已登录管理员需要重新登录才能看到「积分商品」。
应用备份 `/home/apps/wedding-platform/backups/20261202-130900`。发布不备份数据库。日志 `/tmp/wedding-tangshi-20261202/deploy.log`。

2026-10-12 09:26：工作台需求业务页改为当前阶段办理，09:26:36发布109文件，保留旧哈希资源。
最终构建通过58组阶段/宽度、15条实际交互和12组终态历史检查；纯流程规则15项及官网/工作台构建通过，后端测试任务UP-TO-DATE。线上390/1440只读复验30项通过，无生产业务写入、客户信息或凭据落盘。
本轮仅发布工作台；后端PID/JAR、Flyway V24、环境/官网/Nginx/systemd前后核验不变，未重启或迁移；小程序仍为开发版0.1.12。
脚本与证据：`/tmp/wedding-business-steps-20261012/`；备份：`/home/apps/wedding-platform/backups/business-steps-20261012-092634`。回退恢复备份工作台入口与文件并保留旧哈希资源，数据库无需回退。

2026-10-11 23:16：小程序搜索与全局操作分组开发版0.1.12 / 112于23:16:23通过官方CI上传，未提交审核或正式发布。
只更新小程序开发版；后端PID/JAR、Flyway V24、环境/官网/工作台/Nginx/systemd通过只读前后核验，无重启、迁移或生产业务测试写入。
脚本/证据：`/tmp/wedding-mini-actions-20261011/`；备份：`/home/apps/wedding-platform/backups/mini-actions-20261011-231558`（0.1.11/0.1.12包、源文件、验证及文档）。小程序回退通过官方开发版/审核发布流程切换，服务端无需回退。

2026-10-11 23:00：小程序、工作台手机/PC全局检查完成。工作台22:59:56发布109文件；小程序0.1.11 / 111于23:00:58上传开发版，未提交审核或正式发布。
本轮仅前端；后台进程/JAR、Flyway V24、环境/官网/Nginx/systemd前后核验不变，未重启或迁移。最终构建完成全页/弹窗/状态/交互检查，线上390/1440的15个已登录路由只读复验通过，业务写入为0。
脚本、结果与门禁：`/tmp/wedding-global-ui-20261011/`；备份：`/home/apps/wedding-platform/backups/global-ui-20261011-225955`（旧工作台与0.1.10/0.1.11包及验证记录）。
工作台回退恢复备份入口，保留旧哈希资源；小程序通过官方开发版/审核流程切换，数据库无需回退。

2026-10-11 22:14：我的订单入口、筛选与手机排版已更新。工作台22:13:18发布108文件；小程序0.1.10 / 110于22:14:21上传开发版，未提交审核或正式发布。
本轮仅发布前端；后端进程/JAR、Flyway V24、环境文件、官网/Nginx/systemd未变，未重启服务或迁移数据库。线上320/390/1440只读排版复验通过，业务写入为0。
脚本与结果：`/tmp/wedding-ui-details-20261011/`；备份：`/home/apps/wedding-platform/backups/ui-console-20261011-221316`（旧工作台与0.1.9/0.1.10小程序包）。
工作台恢复备份入口前保留旧哈希资源；小程序需通过官方开发版/审核发布流程切换版本，数据库无需回退。


2026-10-11 21:24：完整需求/报价/档期/收款/履约与退改售后流程已发布。后端21:23:47健康并由V22升级至V24，工作台21:23:59切换108文件；小程序0.1.9于21:24:26上传开发版，未提交审核或正式发布。
发布与验证脚本：`/tmp/wedding-lifecycle-20261011/`；备份：`/home/apps/wedding-platform/backups/lifecycle-20261011-212325`，包含一致性数据库快照、旧JAR/工作台与新旧小程序包。
新版小程序依赖V23需求与V24履约接口，必须先发布后端再发布工作台/小程序。旧咨询和预约订单兼容；没有生产业务验收写入，原数据计数、支付设置、官网/Nginx/systemd保持不变。
V23/V24均为增量迁移。回退应用不能删除新增列/表或覆盖新业务数据；若迁移中途失败，先检查Flyway状态，旧JAR回退不能保证自动恢复数据库。
微信真机登录、域名、真实分阶段付款/回调/退款及正式审核待验收，完整执行证据见开发交接与CHANGELOG。

2026-10-11 19:49:10：案例咨询来源、首页预约须知、后台咨询与勘场待办已发布，生产数据库 V22。
先发布后端并执行 V22，真实只读接口验收通过后再切换官网 23 个和工作台 98 个构建文件；小程序前端未修改、未重新上传。
备份：`/home/apps/wedding-platform/backups/inquiry-optimizations-20261011-194810`（数据库一致性快照、旧 JAR、两端静态文件）；脚本及验收：`/tmp/wedding-optimizations-live-20261011/`。
原业务数据、环境/支付配置、共享 Nginx、systemd 和 COS 保持原状态。V22 为三个可空来源字段，应用回滚保留新增列，不自动回退数据库或覆盖发布后的业务数据。

2026-10-10 17:54:27：小程序登录恢复开发版 `0.1.8` 已通过官方 CI 上传；既有 8 小时 JWT 有效期不变，客户端自动恢复既有登录并友好处理失效。
仅上传开发版，未提交审核或正式发布；导入包 `wedding-miniapp/dist/zhixi-wechat-0.1.8.zip`。
备份：`/home/apps/wedding-platform/backups/mini-session-20261010-175359`；验证记录 `/tmp/wedding-mini-session/`。官网/后台、后端及支付配置不变，无数据库写入或服务重启。

2026-10-10 13:34:40：小程序彩色 Logo 开发版 `0.1.7` 已通过官方 CI 上传，首页和「我的」同步粉绿配色，保留原首页安全间距。
仅上传开发版，未提交审核或正式发布；导入包 `wedding-miniapp/dist/zhixi-wechat-0.1.7.zip`。
备份：`/home/apps/wedding-platform/backups/mini-logo-20261010-133411`；验证记录 `/tmp/zhixi-mini-logo/`。官网/后台、后端与支付配置不变，无数据库写入或服务重启。

2026-10-10 12:23:46：小程序开发版 `0.1.6` 已通过官方 CI 上传，首页移除重复标题并调整品牌 Logo 安全间距。
仅上传开发版，未提交审核或正式发布；导入包 `wedding-miniapp/dist/zhixi-wechat-0.1.6.zip`。
备份：`/home/apps/wedding-platform/backups/mini-header-20261010-122322`；验证记录 `/tmp/wedding-mini-header/`。
后端/支付配置未改，无数据库写入或服务重启；期间官网与工作台由独立品牌配色任务更新，本次未覆盖。

2026-10-09 18:46：官网服务项目改为对应分类案例入口，小程序开发版 `0.1.2` 于 18:47 上传成功。
本次只发布官网和小程序，后端/后台/数据库继续原状态（V20）；备份：`/home/apps/wedding-platform/backups/service-cases-20261009-184656`。

2026-10-09 18:35：已部署两级分类及统一服务名称，生产 V20；官网、工作台与后端同时更新。
小程序开发版 `0.1.1` 已上传。备份：`/home/apps/wedding-platform/backups/taxonomy-20261009-183445`，包括数据库与迁移前后配置。

## 两级服务分类配置

后端需先执行 Flyway V20。名称清单在 `deploy/content/service-taxonomy.json`；
使用 `python3 deploy/scripts/apply-service-taxonomy.py --base-url http://127.0.0.1:8080/api` 预览，
从标准输入提供短时管理员访问令牌，不将令牌写入命令参数、日志或仓库。
确认计划后添加 `--apply --snapshot <新的受保护目录>` 执行；生产执行前另做完整数据库及应用备份。

脚本先快照分类与首页服务配置，通过带版本校验的管理接口建立 4 个大类、15 个小类。
现有分类原编号重命名并归入父级；服务仍保留原项目 ID、咨询枚举、排序与展示状态。
移动前临时解除相关服务关联，完成后绑定新父子级；所有修改均保留应用审计。
脚本不删除分类、作品、图片或历史咨询；可重复执行，完成状态不再写入。
失败时保留快照和进度，先检查并排除错误再重跑，不能用旧快照覆盖期间新增的业务数据。
全新环境也需要执行此配置步骤，V20 仅新增结构，不覆盖运营内容。

2026-10-09 17:47：官网服务区更新为场景切换，电脑左右布局、手机上下布局，保留后台配置和咨询/案例联动。
仅更新官网 23 个构建文件；备份：`/home/apps/wedding-platform/backups/services-redesign-20261009-174725`。
后端、工作台、Nginx、systemd、环境和后端 PID 未变，无数据库操作或服务重启。
7 种宽度、本地及线上各 21 个场景通过；咨询提交仅浏览器内模拟，未写生产。验证记录见 `/tmp/zhixi-services-redesign/`。

2026-10-09 17:29：官网导航、轮播暂停、图片灯箱、错误重试、未知路径及浏览位置恢复已优化发布。
官网 23 个构建文件校验一致，备份：`/home/apps/wedding-platform/backups/web-audit-20261009-172841`。
仅更新官网静态文件，工作台、后端 JAR、共享 Nginx、systemd、环境和后端 PID 未变。
无数据库变更或服务重启；本次没有提交生产咨询或发布示例作品。验证记录位于 `/tmp/zhixi-web-audit/`。

2026-10-09 17:21：图片直传 COS 与后台异步处理已发布，生产 Flyway 为 `V19`。
数据库快照、后端/工作台及 COS 跨域规则备份：`/home/apps/wedding-platform/backups/direct-upload-20261009-172107`。
后端和工作台 91 个文件与构建一致；官网、Nginx、systemd、环境配置和原业务数据保持发布前状态。
正式静态产物直传 COS、刷新恢复及生产新接口只读检查通过，原图私有，收款关闭。详见下方 V19 部署说明和 `CHANGELOG.md`。

2026-10-09 17:05：首页轮播文案位置、「关于我们」导航及介绍区布局已发布。
仅切换官网 21 个文件，备份：`/home/apps/wedding-platform/backups/home-layout-20261009-170540`；保留旧哈希资源。
工作台、后端 JAR、Nginx、环境、systemd 和后端 PID 未变，无数据库变更或服务重启。
脚本与验收截图位于 `/tmp/zhixi-home-layout/`，备份目录另存发布元数据，详情见 `CHANGELOG.md`。

2026-10-09 16:51：知喜鲜花 C 款品牌与后台共用弹窗修复已发布，官网、工作台和后端内置水印更新。
应用备份：`/home/apps/wedding-platform/backups/brand-c-20261009-165040`；官网 21 个、工作台 91 个文件及 JAR 与构建一致。
Flyway 保持 V18，无数据库变更，未另行备份数据库；Nginx、systemd、环境配置和旧 COS 派生图未修改。
后续生成图片使用新水印，历史照片中的旧水印未重建。收款仍关闭，小程序已更新构建但未提交微信审核。
部署与验证记录位于 `/tmp/zhixi-brand/`，备份目录另存 `deployment.json`，详见 `CHANGELOG.md`。

2026-10-09 15:59：预约收款后端与工作台已发布，生产 Flyway 为 `V18`，收款保持关闭。
数据库一致性快照与应用备份：`/home/apps/wedding-platform/backups/reservations-20261009-155933`。
本次只切换后端 JAR 和 `/console/` 产物，官网、Nginx、systemd、环境配置和 COS 保持原状态。
后台入口 `/console/reservations`；管理员需退出重新登录获取新增权限。微信小程序尚未提交审核。
部署脚本与验证结果保留在 `/tmp/wedding-mini-deploy/`，发布元数据也保存在备份目录的 `deployment.json`。

2026-10-07 14:31：服务板块后台管理已发布，生产 Flyway 为 `V17`。官网读取数据库配置；
维护入口为工作台「首页运营 → 服务板块」。发布前备份完整数据库与应用，目录为
`/home/apps/wedding-platform/backups/service-admin-20261007-143045`；更新后端及两端前端，
保留 Nginx、systemd 与 COS 运行配置。详情见 `CHANGELOG.md`。

2026-10-07 08:21：海报业务咨询与勘场安排上线，当时生产数据库升级为 Flyway `V16`。复用已验证的
两端前端产物并重新打包后端，执行 `SKIP_TEST=1 SKIP_BUILD=1 DEPLOY_NGINX=0 ./deploy/scripts/deploy-local.sh`。
应用与 systemd 备份为 `/home/apps/wedding-platform/backups/20261007-082117`；共享 Nginx 未替换。
发布脚本现先部署后端并等待迁移和健康检查成功，再切换官网与工作台。详情见根目录变更日志。

2026-10-06：按用户要求将 `vlinkbox.cn` 恢复到婚礼项目。官网 `/`、工作台 `/console/`、
API `/api/` 和派生图片目录已恢复，婚礼服务为 `active/running`、`enabled`。实际应用目录
`/home/apps/wedding-platform1` 通过 `/home/apps/wedding-platform` 软链接兼容现有服务和存储配置。
本次复用现有 JAR 和前端产物，数据库保持 `V15`，未执行新迁移。Nginx 配置已同步到
`deploy/nginx/vlinkbox.cn.conf`，其中保留趣迹净的视频接口和管理端路由。
切换前备份：`/home/apps/wedding-platform1/backups/domain-restore-20261006-232541/`。
家具项目同日已接入 `/furniture/`，登录为 `/furniture/login`，API 为 `/furniture/api/`。
本仓库 Nginx 快照已包含家具路由；家具发布脚本已改为增量维护自身路由，两套项目可共用域名。

当前采用 Nginx、Spring Boot 和 MySQL，生产图片存入腾讯云 COS 私有对象存储。
Nginx 将高清品牌图、预览图和缩略图路径转发到后端，后端返回短时签名跳转；原始文件不通过 Nginx
公开。官网列表和封面使用缩略图或预览图，作品灯箱按需加载高清品牌图。

一个域名即可承载全部服务：

- `/`：公开官网。
- `/console/`：管理员与创作者工作台。
- `/api/`：Spring Boot API。

管理端生产构建命令：

```bash
VITE_BASE_PATH=/console/ npm run build
```

生产环境启动后端前至少需要设置：

```text
SPRING_PROFILES_ACTIVE=prod
DB_HOST=127.0.0.1
DB_NAME=wedding_platform
DB_USERNAME=wedding_app
DB_PASSWORD=replace-me
JWT_SECRET=replace-with-at-least-32-random-bytes
STORAGE_ROOT=/home/apps/wedding-platform/storage
```

首次部署可以临时设置 `BOOTSTRAP_ADMIN_ENABLED=true`、`BOOTSTRAP_ADMIN_MOBILE` 和
`BOOTSTRAP_ADMIN_PASSWORD` 创建首个管理员，创建成功后关闭该开关。

## iot 服务器约定

- SSH 目标：`iot`。
- 应用目录：`/home/apps/wedding-platform`。
- 后端端口：`8080`，只由 Nginx 反向代理。
- systemd 服务：`wedding-platform.service`。
- Nginx：`/usr/local/nginx/sbin/nginx`。
- Nginx 站点配置：`/usr/local/nginx/conf/conf.d/vlinkbox.cn.conf`。
- 证书目录：`/usr/local/nginx/conf/ssl/vlinkbox.cn`。
- 域名：`vlinkbox.cn`，`www.vlinkbox.cn` 跳转到主域名。
- MySQL：复用参考项目所在实例，独立使用 `wedding_platform` schema 和 `wedding_app` 用户。

iot 服务器只有 JDK 17，因此项目以 Java 17 为生产目标编译。

阿里云 DNS 当前已配置主域名：

```text
vlinkbox.cn      A      47.104.21.68
```

`www.vlinkbox.cn` 已解析到同一服务器，证书覆盖该别名，Nginx 将其重定向到主域名。

## 证书

证书和私钥保留在工作站，不提交 Git。默认读取：

```text
~/Downloads/26141245_vlinkbox.cn_nginx/vlinkbox.cn.pem
~/Downloads/26141245_vlinkbox.cn_nginx/vlinkbox.cn.key
```

如果原始文件不存在，脚本会回退读取下载目录下的 `26141245_vlinkbox.cn_nginx.zip`。
部署前会检查有效期、域名和公私钥是否匹配。远端私钥权限固定为 `0600`。

只校验证书和部署输入，不修改服务器：

```bash
DRY_RUN=1 ./deploy/scripts/deploy-nginx.sh
```

只安装证书和 Nginx 配置：

```bash
./deploy/scripts/deploy-nginx.sh
```

脚本会备份现有配置，执行 Nginx 配置测试；测试失败时自动恢复，不会 reload 错误配置。

## 发布命令

首次部署前，在服务器创建 `/etc/wedding-platform/wedding-platform.env`，可参考
`deploy/wedding-platform.env.example`。确认数据库和环境变量完成后执行：

```bash
./deploy/scripts/deploy-all.sh
```

也可以分开执行：

```bash
./deploy/scripts/build-all.sh
./deploy/scripts/deploy-app.sh
./deploy/scripts/deploy-nginx.sh
```

如果代码仓库就在生产主机上，使用本机发布脚本，不需要经过 SSH：

```bash
sudo ./deploy/scripts/deploy-local.sh
```

本机发布脚本会执行后端测试和全量构建，备份当前官网、工作台、后端 JAR、systemd
单元和 Nginx 站点配置（`DEPLOY_NGINX=0` 时跳过 Nginx 备份与替换），先更新后端并重启服务，
等待 Flyway 和健康检查通过后再切换前端，最后通过正式域名验收。脚本要求生产环境文件明确设置
`BOOTSTRAP_ADMIN_ENABLED=false`，失败时自动恢复上一版应用文件和配置。数据库迁移由
Flyway 执行。发布不备份数据库，也不为迁移单独停服务导出。应用回滚不会自动回退数据库 schema，
因此 Flyway 迁移必须采用可向前执行、与上一版应用兼容的增量设计。

已经单独完成测试或构建时，可以按实际情况跳过对应步骤：

```bash
SKIP_TEST=1 SKIP_BUILD=1 sudo ./deploy/scripts/deploy-local.sh
```

部署完成后的检查：

```bash
ssh iot 'systemctl status wedding-platform --no-pager'
ssh iot '/usr/local/nginx/sbin/nginx -t'
curl -I http://vlinkbox.cn/
curl -I https://vlinkbox.cn/
curl https://vlinkbox.cn/api/public/status
```

截至 2026-07-31，生产服务、HTTPS、主域名解析、登录接口、审核中心、密码访问、客户中心、
数据统计、统一站内消息、官网分级图片展示、单张 50 MB 作品图片上传、官网首页公开数据缓存
和受控图片 `ETag` 条件请求均已部署，生产数据库保持 Flyway `V15`。作品图片上传接口继续要求
有效 JWT、`/content/collections` 权限和作品集参与关系。
首个生产管理员已经创建，
`BOOTSTRAP_ADMIN_ENABLED` 保持为 `false`，环境文件中不保留临时密码。

## COS 图片直传部署（V19）

- 新工作台需配套 V19 后端。先完成数据库/应用备份、迁移并发布后端，健康检查通过后原子替换工作台入口；
  保留旧哈希文件和 multipart 接口，避免已打开的旧页面失效。官网、Nginx、systemd 和生产环境文件无需改动。
- 发布前从生产环境安全注入 COS 变量，执行 `./gradlew configureUploadCors -PcorsBackup=<备份 JSON>`：
  备份并保留现有桶跨域规则，仅新增/更新 `wedding-console-direct-upload`，允许 `https://vlinkbox.cn`
  执行 PUT，允许 Content-Type/Content-MD5/Content-Length，暴露 ETag。桶仍私有；不扩大原图公开路径。
  恢复规则可添加 `-PrestoreCors`，读取同一备份。勿将凭据或签名 URL 写进命令参数、日志或版本库。
- 默认每 2 秒扫描数据库队列，独立单线程处理；`app.storage.direct-upload.worker-enabled=false`
  可在隔离测试中关闭自动处理。生产新任务、失败重试、过期临时对象清理均由后台完成，服务中断后租约到期可继续。
- 验收需包含真实浏览器跨域 PUT、内容/大小篡改拒绝、刷新恢复和原图私有性。使用独立 H2 验证完整业务流程，
  不向生产作品插入测试图片；只清理隔离测试创建的 COS 对象。
- V19 仅增加任务表。应用回滚不删除该表或回退 Flyway；回滚期间新队列不会处理，旧 multipart 上传仍可使用。

## 腾讯云 COS 迁移与回退（2026-10-07）

生产使用 `STORAGE_BACKEND=cos`，配置项见 `wedding-platform.env.example`。
密钥仅保存在 `/etc/wedding-platform/wedding-platform.env`，权限设为 `0600`；从趣迹净
复用已授权的 COS 凭据、地域和存储桶，婚礼项目使用独立 `COS_PREFIX=wedding-platform`。
不修改共享桶策略、趣迹净对象或其他站点路由。开发与测试默认仍为 `local`。
生产启动会读取桶 ACL 并要求私有读写；新对象继承私有桶权限，不逐张增加对象 ACL。
凭据需具备读取桶 ACL、读取/上传对象、初始化/上传/完成/中止分块上传以及失败上传清理所需的删除权限。

首次切换顺序：

1. 完成 `./gradlew test`、两端 `npm run build`、`./gradlew bootJar`。
2. 使用限制权限的环境文件运行 `ENV_FILE=<配置路径> ./deploy/scripts/migrate-media-to-cos.sh`。
   工具只处理图片目录，保留相对路径并校验大小与 CRC64（缺失时校验单次上传 MD5 ETag），冲突停止且不覆盖；重复执行跳过
   已一致对象。`--verify` 只读验证。必要时可通过 `COS_MIGRATION_PROXY=http://<host>:<port>`
   为迁移进程指定 HTTP CONNECT 代理，SDK 仍使用 HTTPS；生产默认直连。
3. 暂停婚礼后端写入，重跑迁移收尾，确认所有源文件校验通过。备份旧 JAR、环境配置和当前共享
   Nginx；环境配置备份同样限制权限。安装新 JAR 并启用 COS，健康检查通过后，将三个
   `/media/` 派生图 location 的 alias 改为仓库中的 proxy_pass，并把婚礼 `/api/` 的
   `proxy_read_timeout` 调整为 3600 秒。校验 Nginx 后平滑重载。
4. 检查真实旧图、头像、受控大图跳转和 COS 下载、原始文件匿名拒绝、生产新上传及失败清理；
   桌面/手机浏览器验证图片解码，确认家具与趣迹净路由仍正常。清理验证对象，不创建业务测试数据。

COS 模式没有本地持久图片读写或读取失败时的隐式本地回退；仅使用系统临时目录进行上传处理。
`deploy-local.sh` 会跳过本地品牌图回填，并跟随已有首页派生图片跳转验证可达性。
工作台作品图片上传超时为 3600 秒、头像上传超时为 300 秒，兼容服务器低上行带宽下的转存。
官网、客户登录和工作台登录的品牌背景图也存入 COS `assets/` 前缀。发布前执行
`ENV_FILE=/etc/wedding-platform/wedding-platform.env ./deploy/scripts/migrate-media-to-cos.sh --brand-assets`
会按内容哈希校验/上传两份去重背景图，本机发布脚本已自动调用；更换品牌图片时需同步更新
三个页面中的哈希地址。开发环境仍用仓库本地图，生产正常首页不会提前下载空内容占位图。
旧版前端打包品牌图片路径也经 Nginx 精确路由跳转 COS，以兼容已打开的旧页面。

保留的旧本地目录只作迁移备份。初次切换期间可同时恢复 JAR、旧环境配置与三个 Nginx location。
上线后新上传仅存在 COS；之后若要回退为 local，必须先将新增 COS 图片完整同步回本地，
否则新图不可用。不得直接把 `STORAGE_BACKEND` 改回 local 后视作已完成回退。

SDK 签名机制参考腾讯云[Java 预签名 URL 文档](https://cloud.tencent.com/document/product/436/35217)。


2026-10-07 线上状态：所有新上传和图片读取已切 COS，禁止恢复图片本地读取回退。
展示用历史文件共 683 个（品牌图、预览图、缩略图和头像）已校验完成，全部使用各自 COS 文件；
临时的 COS 品牌图替代及首页精确优先路由已移除。`wedding-cos-migration-priority.service`
负责原图全量迁移，`wedding-cos-finish-history.service` 执行迁完后的最终只读校验；
它不会重新部署应用或前端。运行脚本、固定 JAR 与结果位于
`/home/apps/wedding-platform/backups/cos-reads-20261007`。
迁移完成状态以 `history-result.json` 与开发交接为准。本地历史源文件保留备份，原图静态入口一直 404。
