# 同频 · TongPin

两个人用的三件套安卓应用：**他一个、她一个、还有一个带图标的管理端**。

两个手机端**从安装那一刻起就没有桌面图标**——不是应用里点"隐藏"，而是清单里根本没有 `MAIN/LAUNCHER` 入口。它们靠通知栏快捷磁贴和 1×1 桌面小组件进出，进去之后是一个只属于你们两个人的私密空间。

三个包内置同一把钥匙和同一个房间号，**装好即配对**：没有配对码、没有邀请链接、没有"连接失败"这种状态。

```
┌──────────┐   ┌──────────┐        ┌──────────────┐
│  他 him  │   │  她 her  │        │  管理 admin  │
│ 无桌面图标 │   │ 无桌面图标 │        │  有桌面图标   │
└────┬─────┘   └────┬─────┘        └──────┬───────┘
     │              │                     │
     └──── 同一个房间（AES-256-GCM 密文）────┘
                    │
            ┌───────▼────────┐
            │ 自建/免费后端   │  只存 room + 密文
            └────────────────┘
```

## 三个应用分别做什么

| 应用 | 包名 | 桌面图标 | 角色 |
| --- | --- | --- | --- |
| 他 | `com.shengqing.tongpin.him` | 无 | 写内容、共享自己的痕迹 |
| 她 | `com.shengqing.tongpin.her` | 无 | 同上，视角对调 |
| 同频管理 | `com.shengqing.tongpin.admin` | 有 | 只读看两人数据，兼做服务器配置入口 |

管理端填一次服务器地址，两台手机会通过同签名的 `ContentProvider` 自动继承——不用在两个手机上各折腾一遍。

## 功能

**手机端（四页 + 设置）**

- **此刻**：在一起第几天、两个人今天的心情和一句话、下一个纪念日倒计时、最近三条动态
- **时光**：文字 + 照片（自动压缩到 340KB 内），长按删除，两边一起消失
- **清单**：在一起的起点、纪念日（每年/单次）、想一起做的事（打勾）
- **痕迹**：三个共享开关 + TA 今天的用机时长、已发短信、收到的通知
- **设置**：昵称、服务器、自检、备份导出导入、清空本机

**管理端**：概览 / 时光 / 清单 / 痕迹 / 设置，全部只读，另带统计与服务器配置。

**痕迹的三个采集项（默认全关，各自在自己手机上打开）**

| 项 | 内容 | 权限 |
| --- | --- | --- |
| 应用使用记录 | 今天每个应用前台时长、总计 | 系统「使用情况访问」 |
| 已发送短信 | 最近 20 条，号码打码、正文截 80 字 | `READ_SMS` 运行时授权 |
| 收到的通知 | 最近的通知，标题/正文 | 「通知使用权」 |
| 位置 | 一次坐标 + 反查「省市区街道」，可在地图里打开 | 位置权限（精准/大致） |
| 后台定时位置 | 固定每 15 分钟抓一次，**没有任何通知** | 位置权限选「始终允许」 |
| 手机状态 | 权限、电量、网络、上次后台抓取上报给管理端 | 无（自动） |
| 内置服务器 | 管理端当服务器，两端零配置接入 | 无（默认开） |

内置过滤：常驻通知、分组摘要、前台服务、媒体控制、系统界面通知不采集；同一条通知 90 秒内只记一次；本地最多留 240 条。

两端**不需要任何配置**：服务器地址由管理端通过 `CfgProvider` 下发，配对由房间号天然完成，共享开关首次安装即为开启；用户要做的只有授权（「痕迹」页「授权」一入口，四项一次配齐）。间隔固定 15 分钟，不给选择。

后台定时位置用 `AlarmManager` 到点唤醒（`setExactAndAllowWhileIdle`，无精确闹钟权限时自动退化为 `setAndAllowWhileIdle`），在 `BroadcastReceiver` 里加 `PARTIAL_WAKE_LOCK` 抓坐标、写库、推送——**不起前台服务，所以没有常驻通知**。代价要讲清楚：Android 10 起后台读位置必须拿到「始终允许」（`ACCESS_BACKGROUND_LOCATION`），否则系统静默拦截；Doze／国产 ROM 省电策略会把间隔拉长到半小时以上；进程被杀后靠下一次闹钟或「打开 App」自愈，重启后由 `BOOT_COMPLETED` 补排。

不开后台定时时，位置只在打开 App 或点「立即采集」时抓一次（精度优先 GPS/网络，5 秒超时），不做后台常驻定位，也不申请「始终允许」；坐标本机加密后再上传，服务器看不到。

**验证码默认记录**，可在「痕迹 → 记录验证码」一行关掉；关掉后带「验证码/校验码/OTP」字样或纯 4–8 位数字的通知不入库。注意验证码等于账号钥匙，开着就等于把它给对方看。

## 端的分工与版本节奏

- `him` / `her`：无桌面图标，采集端。**功能已冻结在 v1.8.1**，只修致命问题，不再加东西。
- `admin`：有桌面图标，只读汇总。**继续升级**，v1.9.0 起多了「体检」页（在线状态、权限差距、定位达成率、今日通知/短信/用机统计、两人距离、数据通道）。管理端只消费两端已经上报的事件，不需要两端跟着改。

## 服务器怎么来（三种，任选）

| 方式 | 要准备什么 | 适用 |
| --- | --- | --- |
| **Supabase（当前默认，已内置）** | 什么都不用：地址和 anon key 已编进 APK | 异地、长期在线 |
| 内置服务器 | 什么都不用：管理端那台手机自己就是服务器（默认关） | 两台手机连同一个 Wi-Fi |
| Cloudflare Worker | 一个免费 CF 账号 + `wrangler deploy` | 异地、长期在线 |
| Supabase | 一个免费 Supabase 项目 | 异地、要后台看表 |

默认走 Supabase（`backend/supabase.sql` 建 `ev` 表 + RLS + `grant select,insert to anon`）。地址与 anon key 由 `build.sh` 从环境变量 `SUPA_URL` / `SUPA_KEY` 或本地 `secrets.txt` 注入到 `Secrets.java`，不进仓库；没有注入时自动退回演示密钥与内置服务器。

内置服务器就是 `MiniServer.java`：管理端进程里开一个 `ServerSocket`（默认 8787，占用则往后顺延），实现 `/health`、`GET /events`、`POST /events`，协议与 `backend/server.js` 逐字节一致；事件落在独立的 `tongpin-srv.db`，只存 `{room,id,t,k,d}`，`d` 是端到端密文。管理端把 `http://<局域网IP>:<端口>` 通过 `CfgProvider` 交给两端，所以两台手机装上即连、地址换了会自己跟着变。代价是管理端进程不能被杀，且必须是同一个 Wi-Fi。

## 编译

不需要 gradle，也不需要 AndroidX。纯 Java + Android 框架 API，`aapt2 + javac + d8 + zipalign + apksigner` 手动出包。

```bash
# 1. 装 JDK 17 和 Android SDK（build-tools 34.x + platforms;android-34）
# 2. 指定路径后打包
export JDK=$HOME/jdk
export SDK=$HOME/android-sdk

./build.sh him   1.0.0 1     # 男方端
./build.sh her   1.0.0 1     # 女方端
./build.sh admin 1.0.0 1     # 管理端
```

产物在 `dist/tongpin-<role>-v<版本名>.apk`。

**密钥不写在源码里**。构建时按这个顺序取值：

1. 环境变量 `KEY` / `TOKEN`
2. 项目根 `secrets.txt`（已在 `.gitignore` 里）
3. 都没有 → 公开演示密钥（能编能装，但请自己换）

```bash
KEY=你的密钥 TOKEN=你的口令 ./build.sh him 1.0.0 1
# 或者
printf 'KEY=你的密钥\nTOKEN=你的口令\n' > secrets.txt
```

**签名**：仓库不含 keystore。没有 `signing/tongpin.jks` 时输出 `*.unsigned`，自己做一把：

```bash
keytool -genkeypair -keystore signing/tongpin.jks -alias tongpin \
  -keyalg RSA -keysize 2048 -validity 10000
KS_PASS=你的口令 KEY_PASS=你的口令 ./build.sh him 1.0.0 1
```

## 后端（三选一，都免费）

三个客户端只认两个接口：

```
GET  {base}/events?room=R&since=N   → {events:[{seq,id,t,k,d}], now}
POST {base}/events  {room, events:[{id,t,k,d}]}
```

**A. Supabase**：建项目 → SQL Editor 跑 `backend/supabase.sql` → 客户端后端选 Supabase，地址填 Project URL，口令填 anon key。

**B. Cloudflare Worker + D1**

```bash
wrangler d1 create tongpin     # 把 database_id 填进 backend/wrangler.toml
cd backend && wrangler d1 execute tongpin --remote --file=schema.sql && wrangler deploy
```

**C. 任意一台机器**

```bash
PORT=8787 TOKEN=随便设个口令 node backend/server.js
```

`backend/server.js` 零依赖，VPS、NAS、树莓派、Termux 都能跑。

## 隐私

- 所有内容在本机用 **AES-256-GCM** 加密后才上传，钥匙由内置口令经 PBKDF2-HMAC-SHA256（6 万轮）派生；
- 服务器上只有 `room + seq + 时间戳 + 密文`，没有昵称、没有内容、没有账号体系；
- 房间号 = `sha256("room|" + 口令)` 前 24 位，口令相同才是同一个房间；
- 没有第三方统计、没有广告 SDK、不收集手机号；
- 备份导出的是明文 JSON，导出的文件请自己收好。

## 伦理与法律（请认真读）

这个项目**只为两个都知情、都自愿的人设计**。三个手机端的采集项默认全部关闭，而且开关存在**各自手机本地**——任何人都无法远程替别人打开，这是刻意的设计。

因此：

- 只能在**你自己拥有、且对方明确同意**的手机上安装；
- 不要用它去监控不知情的人。在他人手机上安装并读取短信、通知、使用记录，在中国大陆可能触犯《刑法》第二百五十三条之一（侵犯公民个人信息罪）、《治安管理处罚法》相关规定，也可能违反《个人信息保护法》；
- 小组件与磁贴的"无图标"是为了不弄脏桌面、给关系留点私密感，不是用来藏起来的；
- 一旦关系结束，请卸载并把后端数据清掉。

## 目录结构

```
shared/src/com/shengqing/couple/   三端共用代码
  ├── MainActivity.java   页面骨架、同步、采集
  ├── HomePane / FeedPane / PlanPane / TracePane / SetPane
  ├── NotiService.java    通知监听服务
  ├── Usage.java  Sms.java  Noti.java   三个采集器
  ├── Crypto.java         PBKDF2 + AES-GCM
  ├── Net.java  Store.java  State.java  同步、事件日志、状态重放
  └── TileEntry / WidgetEntry          磁贴与小组件入口
flavor/{him,her,admin}/   各端差异（角色、标签、管理端专属页面）
manifest/{him,her,admin}.xml
res/  build.sh  backend/  test/
```

`test/run.sh` 是一个不依赖安卓运行时的全链路自测：用真实的 `Crypto` + `State` + `backend/server.js`，模拟"他上传 → 她拉取解密 → 重放成痕迹页数据"，覆盖密文校验、篡改检测、增量拉取、聚合顺序等 21 项断言。

```bash
./test/run.sh
```

## 已知限制

- 只在真机上做静态与逻辑验证，没有做多机型 UI 回归；不同 ROM 的磁贴/小组件入口位置差异较大；
- 「使用情况访问」依赖系统 `UsageStatsManager`，部分 ROM 的省电策略会截断前台事件，导致时长偏小；
- 微信等 IM 在多会话并发时会发合并通知（`FLAG_GROUP_SUMMARY`），这类被刻意跳过，只会记录逐条到达的通知；
- 管理端只读，不能替两人写内容。

## License

MIT，见 [LICENSE](LICENSE)。
