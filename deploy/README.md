# Deploy

2026-10-06：按用户要求将 `vlinkbox.cn` 恢复到婚礼项目。官网 `/`、工作台 `/console/`、
API `/api/` 和派生图片目录已恢复，婚礼服务为 `active/running`、`enabled`。实际应用目录
`/home/apps/wedding-platform1` 通过 `/home/apps/wedding-platform` 软链接兼容现有服务和存储配置。
本次复用现有 JAR 和前端产物，数据库保持 `V15`，未执行新迁移。Nginx 配置已同步到
`deploy/nginx/vlinkbox.cn.conf`，其中保留趣迹净的视频接口和管理端路由。
切换前备份：`/home/apps/wedding-platform1/backups/domain-restore-20261006-232541/`。
家具项目同日已接入 `/furniture/`，登录为 `/furniture/login`，API 为 `/furniture/api/`。
本仓库 Nginx 快照已包含家具路由；家具发布脚本已改为增量维护自身路由，两套项目可共用域名。

第一阶段部署采用 Nginx、Spring Boot 和 MySQL，图片文件保存在服务器本地磁盘。
Nginx 公开高清品牌图、预览图和缩略图目录，原始文件只在服务器磁盘保存，不通过 Nginx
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
单元和 Nginx 站点配置，然后重启服务并通过正式域名验收。脚本要求生产环境文件明确设置
`BOOTSTRAP_ADMIN_ENABLED=false`，失败时自动恢复上一版应用文件和配置。数据库迁移由
Flyway 执行，常规发布不停止服务导出或备份数据库。应用回滚不会自动回退数据库 schema，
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
