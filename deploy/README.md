# 部署服务器（四种，任选一种）

三端只认一个东西：`https://或http://某个地址` + 可选的访问口令。服务器只存 `{room,id,t,k,d}`，`d` 是端到端密文，服务器自己解不开。

配好之后在**管理端 → 设置 → 外部服务器**填地址（有口令就一起填），并把**内置服务器关掉**，两台手机会自动继承，不用再填。

## 一、云服务器 / NAS / 树莓派（最稳，5 分钟）

任何有公网 IP 的 Linux 机器：

```bash
scp backend/server.js 你的机器:/opt/tongpin/
ssh 你的机器
cd /opt/tongpin
PORT=8787 TOKEN=自己起个长口令 nohup node server.js > srv.log 2>&1 &
curl http://127.0.0.1:8787/health     # 应返回 {"ok":true,...}
```

开机自启：把 `deploy/tongpin.service` 里的 `TOKEN` 改成你的口令，丢到 `/etc/systemd/system/`，然后：

```bash
systemctl daemon-reload && systemctl enable --now tongpin
```

地址填 `http://你的公网IP:8787`（App 已允许明文 HTTP）。有域名就套 Nginx/Caddy 上 HTTPS，更稳。

**Docker 版**（同一台机器装了 docker 就行）：

```bash
cd tongpin
TOKEN=自己起个长口令 docker compose -f deploy/docker-compose.yml up -d
```

## 二、Cloudflare Worker + D1（免费，异地首选）

```bash
cd tongpin
./deploy/worker-deploy.sh      # 会打开浏览器让你登录一次
```

脚本做完会输出 `https://tongpin.xxx.workers.dev`，填进管理端即可。免费额度：每天 10 万次请求、D1 5GB，两个人用不完。

## 三、Supabase（免费，能在网页后台看数据）

建项目 → SQL Editor 跑 `backend/supabase.sql` → 管理端选「Supabase」，填 `https://xxx.supabase.co` 和 anon key。

## 四、什么都不部署（管理端当服务器）

管理端「内置服务器」默认开着，同 Wi-Fi 直连，见主 README。异地不行。

## 换服务器会丢数据吗

不会。事件在两端本地 SQLite 里都有明文，换地址后把没上传的重新推上去即可；已拉下来的也在本地。但**旧服务器上的历史不会自动搬到新服务器**——两端各自 `since` 游标是新的，只有新产生的事件会过去。
