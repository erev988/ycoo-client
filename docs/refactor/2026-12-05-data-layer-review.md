# ycoo-client 数据层重构评估（DDD 视角）

> 结论先行：这里缺的不是 DDD 战术，是**防腐层**。
> UI 不动，把 `data/` 拆成「Discuz 协议适配（ACL）→ 端口 → 领域模型」三段；
> 只给两处真正有行为的地方做聚合（`ComposeDraft`、`ThreadAccess`），其余走端口，不套全套 DDD。

---

## 0. 前提

- 本文的「后端」按**客户端数据层**理解：`data/` 下的接口调用、解析、会话、本地存储。
- 仓库没有服务端代码，站点 API 不可改，只能适配。
- UI 层（Compose 屏幕、主题）保持不动，重构只动数据边界。

---

## 1. 现状诊断（证据）

| # | 症状 | 证据 | 后果 |
|---|---|---|---|
| 1 | **四种协议挤在一个对象里** | `Repo.kt` 633 行、49 个 `suspend fun`；其中 14 处 `Jsoup.parse` | 改一处解析要通读全文件；无法单独替换/测试 |
| 2 | 协议类型不分层 | ①`api/mobile/index.php` JSON ②`forum.php` 整页 HTML ③`plugin.php?inajax=1` 的 CDATA 片段 ④WebView Cookie 互导（`Cookies.kt`） | 同一函数里混着 JSON、正则、HTML、Cookie |
| 3 | **DTO = 领域模型 = UI 模型** | `Models.kt:34` 的 `typealias S`；`Models.kt:127` 的 `isTop`；`Models.kt:172` 的 `Attachment.fullUrl → Api.abs` | 模型依赖传输层；站点字段名（`dbdateline`、`recommend_add`）泄漏到 UI |
| 4 | 全局可变状态 | `Api.BASE` 是 `@Volatile var`；全部是 `object` 单例；`Repo.uploadHash` 是**不分 fid 的全局缓存** | 并发/多版块上传会串凭证；无法构造测试实例 |
| 5 | **取数函数里做业务决策** | `Api.kt:126` 里 `Session.update` 偷改会话；`Repo.kt:69/116/169/193/323/575` 六处 `Blocklist.blocked`；`Repo.kt:119` `History.record` | 读一次帖子列表=一次写历史+一次全局会话变更，副作用不可见 |
| 6 | **错误不可判定** | `ApiException(message=中文, code=messageval)`（`Api.kt:19`）；未登录只能靠 `"请先登录"` 字符串判断 | UI 无法分支处理「请登录 / 无权限 / 付费 / 404」，只能弹 toast |
| 7 | **数据层返回 UI 文案** | `spacecp()`、`buyThread()`、`followUser()`、`addFriend()`、`blockUser()` 直接返回中文字符串 | 业务结果不可编程；文案改动要动数据层 |
| 8 | 分页协议知识在 UI | `ui/Paged.kt` 里处理「Discuz 页码越界返回第 1 页 → 整页去重」 | 协议细节穿透到 Compose 层；换数据源要改 UI |
| 9 | 线路配置两处真相 | `Mirrors.all` 与 `Cookies.MIRROR_HOSTS` 各维护一份域名；`Api.DEFAULT_BASE = ycoo.net` 而列表里「主域名」是 `src.top` | 加一条线路要改两处，且默认值与命名不一致 |
| 10 | 不可测 | 全仓 1 个测试文件、40 行（`UtilTest.kt`） | 站点一改版只能靠人肉回归 |

补充事实：UI 里 49 处直接 `Repo.xxx()`，12 处自己拼 `Api.BASE` 生成 URL；`OkHttpClient` 有两份（`Api`、`Mirrors.probeClient`）；UA 里还写死 `YcooClient/0.1`。

---

## 2. 阶段 1｜范围收敛

**问题陈述**：数据层把协议适配、业务规则、会话状态、本地副作用揉成一个 633 行的单例，站点改版和需求变化都会引发全文件改动，且没有任何自动测试兜底。

**价值陈述**：让「站点长什么样」和「客户端怎么理解」解耦——站点改版只改一个 parser，规则变更只改一处，核心流程可被 JVM 单测覆盖。

### 目标

1. 数据层可按协议类型独立测试（JSON / HTML 抓取 / 表单动作各归其位）。
2. 错误类型化，UI 能区分 `未登录 / 无权限 / 需付费 / 不存在 / 网络`。
3. 领域模型不依赖 OkHttp/Jsoup/Android/站点字段名。
4. 屏蔽词、历史记录、会话刷新等横切规则各只有**一个**落点。
5. 保持 UI 与交互完全不变，可随时回滚。

### 非目标

- 不改 UI 结构、配色、导航。
- 不引入 Hilt/Koin（手动 `AppContainer` 足够，类少且生命周期简单）。
- 不拆 Gradle 多模块（先包边界，等边界稳定再拆，避免构建成本）。
- 不重写所有 49 个接口方法，按纵切迁移。
- 不对 Supporting/Generic 子域做全套 DDD。

### 约束

| 约束 | 验证方式 |
|---|---|
| 站点接口不可改，Discuz 语义必须服从 | 契约测试用真实响应样本 |
| 最低 API 26、Compose，无协程外部框架 | 构建通过 |
| 迁移期 UI 不感知 | 每步都可 `assembleDebug` + 手动冒烟 |
| 无服务端配合，错误只能从 HTTP/HTML/messageval 推断 | 错误映射表单测 |

### 风险

| 风险 | 缓解 |
|---|---|
| HTML 抓取页改版（最大风险） | 每个 parser 存 fixture + 失败时返回 `Protocol` 错误而非崩溃 |
| 重构期功能回归 | `Repo` 先做门面转发，屏幕逐个迁移，随时可切回 |
| 过度建模拖慢交付 | 只对 2 个聚合建模，其余 DTO→模型 一层映射 |
| 全局单例改造引发初始化顺序问题 | `AppContainer` 在 `YcooApp.onCreate` 一次性装配 |

---

## 3. 阶段 3｜子域分类

| 能力 | 分类 | 理由 |
|---|---|---|
| 内容聚合与阅读（版块流、帖子、楼层、正文渲染数据） | **Core** | 客户端唯一差异化：阅读体验 + 列表聚合质量 |
| 线路容灾（镜像探测、会话跨域保持） | **Core** | 站点被墙是常态，这是可用性护城河 |
| 身份（登录、Cookie、会话公共字段） | Supporting | 必要但无差异化，Discuz 语义强 |
| 付费解锁（购买、附件权限） | Supporting | 唯一有真实不变量的业务点 |
| 发现（七日榜、导读、搜索、排行） | Supporting | 全是抓网页，价值在展示 |
| 消息（私信、提醒、公共消息） | Supporting | CRUD 型 |
| 互动（收藏、点赞、关注、签到） | Supporting | CRUD 型，多为「提交→看文案」 |
| **Discuz 协议适配**（mobile JSON / HTML / 表单 / 上传） | **Generic** | 最脏但价值最低，**不做领域建模，只做薄适配 + 测试** |
| 本地库（历史、下载清单、屏蔽词） | Generic | 纯存储 |
| 网络底座（OkHttp、CookieJar、镜像） | Generic | 基础设施 |

**核心域声明**：Core 只有「内容 + 容灾」两块，占比 < 1/3，符合约束。
**推论**：Generic 的 1700 行里大部分不该套 DDD——它们需要的是**清晰的边界 + fixture 测试**，不是聚合和领域事件。

---

## 4. 阶段 4｜限界上下文

| 上下文 | 职责 | 拥有的数据 | 不负责 |
|---|---|---|---|
| **Content** | 版块、主题、楼层、附件、可见性 | Thread/Post/Forum 模型、分页游标 | 登录、支付、消息 |
| **Identity** | 登录态、Cookie、formhash、用户组权限 | `Session` 只读快照 | 用户资料内容 |
| **Commerce** | 付费主题购买、解锁状态 | `ThreadAccess`、购买结果 | 星币充值（WebView 外链） |
| **Discovery** | 首页导读、榜单、搜索、签到排行 | 只读列表模型 | 帖子详情 |
| **Messaging** | 私信、提醒、公共消息 | 消息线程模型 | 推送 |
| **Library** | 历史、下载、屏蔽词 | 本地记录 | 远端内容 |

### 通用语言（词汇表节选）

| 术语 | 定义 | 反术语 / 禁止叫法 |
|---|---|---|
| 线路（Line） | 指向同一后端的镜像域名 | Mirror、Host、BaseUrl |
| 模块接口（Module） | `api/mobile/index.php?module=xxx` 的 JSON 端点 | Api、接口 |
| 页面抓取（Scraper） | 解析某个 Discuz 页面 HTML 的适配器 | Parser 混用、Repo |
| 信封（Envelope） | `{Variables, Message}` 外层结构 | Result、Response |
| 楼层（Post） | 主题下的一个回复单元，有 position | 回复、评论 |
| 付费主题（PaidThread） | `price > 0` 的主题 | 收费帖、VIP 帖 |
| 解锁（Unlock） | 已购买，正文与附件可访问 | 购买成功（那是结果不是状态） |
| 屏蔽策略（BlockPolicy） | 按关键词隐藏内容 | 过滤器、黑名单 |
| 会话快照（Session） | 每次响应公共字段的只读投影 | 登录状态、Token |

**反术语清理**：`Repo`、`Api`、`Manager`、`Helper` 全部改名（`DiscuzClient`、`ThreadRepository`、`BlockPolicy`、`HtmlScraper`）。

**ADR-001**：对上游 Discuz 采用 **Conformist + ACL**。理由：接口语义不可谈判，但必须在 ACL 内翻译，禁止 `Variables`、`messageval`、`formhash` 越过边界。
**ADR-002**：线路属于基础设施，不是领域概念；`BASE` 不得出现在 domain/UI。
**ADR-003**：付费状态以服务端为准，客户端只做展示与请求前置校验，不自行判定「已购买」。

---

## 5. 阶段 5｜上下文映射

```
UI (Compose)
   │ 只依赖 domain 端口
   ▼
domain (Content / Identity / Commerce / Discovery / Messaging / Library)
   │ 端口实现
   ▼
data.repository ──► data.remote.discuz（DiscuzClient / MirrorRegistry / CookieStore）
                     ├─ mobile/*Api      JSON 模块
                     ├─ html/*Scraper    HTML 页面
                     └─ action/*Action   formhash 表单
                     │
                     ▼
                 Discuz 站点（上游，Conformist）
```

| 关系 | 模式 | 理由 |
|---|---|---|
| Client → Discuz | Conformist + ACL | 语义不可改，翻译集中在 `data/remote` |
| 线路 ↔ 会话 | Shared Kernel（Cookie 域规则） | 同一后端，必须共享 Cookie；规则只允许 `MirrorRegistry` 定义一次 |
| Commerce → Content | Customer-Supplier | 解锁后 Content 才可展示正文/附件 |
| Discovery → Content | 只读引用（传 `Tid`） | 榜单只持 ID 与标题快照，不回查整帖 |

**失败模式**（每条都映射到 `AppError`）：

| 上游表现 | 客户端判定 | AppError |
|---|---|---|
| 超时 / DNS 失败 | IOException 子类 | `Network` / `Timeout` |
| HTTP 404 或 HTML 错误页 | 非 JSON / 404 | `NotFound` |
| `messageval = to_login / login_before_enter_home` | 信封 Message | `Unauthenticated` |
| `forum_group_noallowed` | 同上 | `Forbidden` |
| `thread_pay_error` / `price > 0 且未 payed` | 同上 / 附件字段 | `PaymentRequired(price)` |
| `post_flood_ctrl` | 同上 | `RateLimited(retryAfter?)` |
| JSON 结构突变 | 反序列化失败 | `Protocol(reason)` |

---

## 6. 阶段 6｜只做两个聚合

> 其余全部是**只读模型 + 值对象**，不硬造实体行为。

### 6.1 `ComposeDraft`（聚合根，客户端唯一有真实行为的地方）

| 不变量 | 违反时 |
|---|---|
| 标题去空白后 1..80 字 | 提交按钮禁用 + 提示 |
| 正文去空白后非空 | 同上 |
| 选择版块后才可取上传凭证 | 上传入口禁用 |
| `typeid` 必选时未选不可提交 | 提交按钮禁用 |
| 附件必须 `uploaded(aid)` 完成才能计入提交 | 提交时过滤未完成项 |

- 命令：`setTitle`、`setBody`、`attach(Uploaded)`、`removeAttachment`、`submit(): ComposeOutcome`
- 每条不变量对应一个单测（纯 Kotlin，无 Android）。
- 这是唯一值得写「聚合 + 工厂」的地方；工厂负责从编辑态恢复草稿。

### 6.2 `ThreadAccess`（值对象 + Specification）

```
Free
Locked(price: Price[, reason: LoginRequired | InsufficientCredits])
Unlocked(purchasedAt?)
```

不变量：`Locked` 状态下不得请求附件字节、不得渲染正文。
（服务端仍是最终裁判；客户端只做前置拦截和展示。）

### 6.3 只读模型（不做聚合）

`ForumSummary`、`ThreadSummary`、`PostView`、`AttachmentRef`、`Session`、`Page<T>`；
ID 用 `@JvmInline value class`：`Tid`、`Uid`、`Fid`、`Pid`（防止 `tid/uid/fid` 互相传错——现网 `ThreadItem.authorid` 与 `Space.uid` 都是裸 `String`）。

### 6.4 主题与楼层的边界

主题 20 楼一页、可能上千楼，**不能**做成一个聚合。`ThreadSummary` 与 `PostView` 分离，跨页一致性交给服务端；客户端只在单页内保证 position 去重。

---

## 7. 目标结构

```
net.ycoo.forum
├── core/
│   ├── error/AppError.kt            # sealed：Network/Timeout/Unauthenticated/Forbidden/
│   │                                #         NotFound/PaymentRequired/RateLimited/Protocol
│   ├── model/                       # Tid/Uid/Fid/Pid, Price, EpochSeconds, Page<T>
│   └── result/AppResult.kt          # 统一 Ok/Err 载体
├── domain/
│   ├── content/                     # ThreadRepository, ForumRepository, ContentUseCases, BlockPolicy
│   ├── identity/                    # SessionRepository, LoginUseCase
│   ├── commerce/                    # UnlockRepository, UnlockOutcome, ThreadAccess
│   ├── discovery/                   # GuideRepository, RankingRepository, SearchRepository, SignRepository
│   ├── messaging/                   # PmRepository, NoticeRepository
│   └── library/                     # HistoryRepository, DownloadRepository, BlocklistRepository
├── data/
│   ├── remote/
│   │   ├── discuz/                  # DiscuzClient, MirrorRegistry, CookieStore, Envelope
│   │   ├── mobile/                  # ForumApi, ThreadApi, AccountApi, MessageApi, MiscApi
│   │   ├── html/                    # GuideScraper, RankScraper, SearchScraper,
│   │   │                            #   SignScraper, SpacecpScraper, UploadScraper
│   │   ├── action/                  # PayAction, FollowAction, LoginAction（formhash 表单）
│   │   ├── dto/                     # 仅 wire 结构，S/L 容错保留
│   │   └── mapper/                  # DTO/HTML → core.model
│   ├── local/                       # PrefsHistory, PrefsDownload, PrefsBlocklist
│   └── repository/                  # 端口实现（组合 remote + local + 缓存）
├── di/AppContainer.kt               # 手动装配
└── ui/                              # 不动（仅删 12 处 Api.BASE 拼接）
```

### 旧文件去向

| 旧 | 新 |
|---|---|
| `Api.kt` | `data/remote/discuz/DiscuzClient`（HTTP/Cookie/UA/线路）+ `Envelope` + `Messages→ErrorMapper` |
| `Models.kt` | `data/remote/dto/*` + `data/remote/mapper/*` → `core/model/*` |
| `Repo.kt` | 拆到 `mobile/*Api`、`html/*Scraper`、`action/*Action`、`data/repository/*`；**旧 `Repo` 暂留为门面** |
| `Session.kt` | `domain/identity/SessionRepository`（`StateFlow<Session>`），`DiscuzClient` 只产信封，不再偷改 |
| `Mirrors.kt` | `MirrorRegistry`（唯一线路真相，含 Cookie 域集合） |
| `Cookies.kt` | `CookieStore`（Android 平台实现，WebView 同步保留） |
| `Blocklist/History/DownloadStore` | `data/local/*` + `domain/library/*` 端口；过滤移到 `BlockPolicy` |
| `ui/Paged.kt` | 保留 UI 状态壳，去重/越界规则下沉到 `DiscuzPager` |

---

## 8. 改造动作（按依赖顺序）

1. **先立底座**：`DiscuzClient` + `MirrorRegistry` + `CookieStore`；删掉 `Api` 的 `@Volatile BASE` 与 `Mirrors.probeClient` 重复 client；UA 版本号从 `BuildConfig` 取。
2. **错误模型**：`AppError` + `ErrorMapper`（HTTP、`messageval`、非 JSON、HTML 错误页）；把 `ui/Common.kt:51 friendly()` 的逻辑并进来，UI 只做 `error.toUiText()`。
3. **DTO 隔离**：`Models.kt` 改名 `dto`，加 `mapper`；先映射 3 个高频模型（`ThreadSummary`、`PostView`、`ForumSummary`）。
4. **端口化**：`ThreadRepository`/`ForumRepository` 接口 + 实现；`Repo` 改门面转发（strangler），UI 零改动先跑通。
5. **副作用显式化**：`BlockPolicy` 从 6 处收敛到 1 处（UseCase 层调用）；`History.record` 由 `LoadThreadUseCase` 调；`Session.update` 由 `IdentityRepository` 消费信封时统一处理。
6. **HTML 抽离**：14 处 `Jsoup.parse` 归入 6 个 Scraper，每个带 1 主 + 1 异常 fixture；解析失败返回 `Protocol`，不抛裸异常。
7. **分页下沉**：`DiscuzPager` 处理「越界返回第 1 页」与去重；`ui/Paged` 只保留加载状态。
8. **清 UI 越界**：12 处 `Api.BASE + ...` 改为领域模型给出的 `webUrl` / `attachmentUrl`；`Repo.uploadHash` 改为按 `fid` 键控或移除。
9. **文案归位**：`spacecp/buyThread/followUser/...` 返回 sealed `Outcome`，中文只在 UI 映射表。

---

## 9. 阶段 9｜实现闸门与纵切

### 纵切顺序（每刀都可独立合并）

| 纵切 | 范围 | 验收 | 预估 |
|---|---|---|---|
| **S1 版块** | `ForumIndex`/`ForumDisplay`：DTO→模型、`ForumRepository`、错误映射、`ForumVm` 注入端口 | 单测覆盖 mapper + 错误映射；UI 无感 | 3–5 天 |
| **S2 帖子** | `viewThread`：Post/Attachment、`ThreadAccess`、付费解锁、附件下载、历史记录 | `ThreadAccess` 不变量测试；附件不越权请求 | 4–6 天 |
| **S3 首页导读** | `guideThreads`/榜单/搜索（HTML） | 每个 Scraper 有 fixture；改版只改 parser | 3–5 天 |
| **S4 清理** | 消息/签到/关注、本地库、删旧 `Repo` | `data` 中无 `Jsoup` 残留；UI 无 `Api.BASE` | 2–3 天 |

### 阶段 9 硬标准自答

| 问题 | 回答 |
|---|---|
| 每个聚合保护哪条不变量？ | `ComposeDraft`：标题/正文/附件完成度；`ThreadAccess`：未解锁不可取附件 |
| 不变量有会挂的测试？ | 有：`ComposeDraftTest`（5 条）、`ThreadAccessTest`（3 条） |
| 一条规则变更改几处？ | 屏蔽词：6 → 1；线路：2 → 1；错误文案：N → 1 |
| 首个可运行纵切多久？ | S1 ≤ 5 天 |
| 边界是否对齐真实边界？ | 是：UI / domain / data 三层 + 6 个上下文 |
| 是否核心域？ | 只有 Content/容灾 + Commerce 走完整建模，其余走端口 |

### 可衡量退出标准

- `domain/` 与 `core/` 的 import 中无 `android.*`、`okhttp3.*`、`org.jsoup.*`、`kotlinx.serialization.*`（可用 lint 规则或单测断言）。
- `data/remote` 之外 `Jsoup` 出现次数 = 0；`Api.BASE` 在 `ui/` 出现次数 = 0。
- 数据层返回中文字面量 = 0（仅 `ErrorMapper` 与 UI 映射表允许）。
- 6 个 Scraper 各有 ≥2 个 fixture 测试；mapper 覆盖率 ≥ 90%。
- 任意一次站点字段改名，改动文件 ≤ 2。

---

## 10. 明确不做

1. **不全量 DDD**：Supporting/Generic 只做端口 + 模型映射，不造聚合、领域事件、仓储工厂。
2. **不引 DI 框架**：`AppContainer` 手动装配（约 40 行），比引入 Hilt 的编译与学习成本低。
3. **不拆多模块**：包边界稳定一个版本后，再评估 `:core`/`:data` 拆分。
4. **不动 UI**：只删 URL 拼接与 `friendly()` 的重复实现。
5. **不为「纯净」重写接口**：旧 `Repo` 保留为门面，直到最后一个屏幕迁移完成。

---

## 11. 下一步

最小可执行动作：**S1 版块纵切**——建 `core/error` + `core/model` + `data/remote/discuz` + `ForumRepository`，
用现有 `Repo.forumDisplay` 的真实响应做 fixture，把 `ForumScreen` 的 ViewModel 切到端口上，其余屏幕不动。

---

# S1 实施记录（版块纵切，2026-12-05）

第一刀已落地：**社区页 + 版块页** 走通「UI → ViewModel → 端口 → DiscuzClient → DTO → mapper → 领域模型」。

## 新增（新架构）

```
core/error/AppError.kt          类型化错误（Network/Timeout/Unauthenticated/Forbidden/
                                NotFound/PaymentRequired/RateLimited/Protocol/Unknown）
core/result/AppResult.kt        Ok/Err + appRun{}（把 AppError 收进结果）
core/model/Ids.kt               Tid/Fid/Uid/Pid 值对象
core/model/Page.kt              Page<T>
core/model/Content.kt           ForumSummary/CategoryView/ForumIndexView/ThreadSummary/
                                ForumType/ForumPageView/ForumSort
domain/content/ForumRepository.kt   端口（UI 只认它）
domain/content/BlockPolicy.kt       屏蔽策略端口（把散落 6 处收敛为概念）
data/remote/discuz/DiscuzClient.kt  协议适配：拼 URL、发请求、拆信封、错误映射；与旧 Api 共享 OkHttpClient/Cookie
data/remote/discuz/Envelope.kt      {Variables,Message} 信封 + 容错 decode/list
data/remote/discuz/ErrorMapper.kt   messageval/异常 → AppError
data/remote/dto/Loose.kt            wire 容错序列化（LooseString/LooseList/LooseStringMap）
data/remote/dto/ForumDto.kt         版块浏览 DTO（字段名只活在这里）
data/remote/mapper/ForumMapper.kt   DTO → 领域模型（数字/URL/布尔归一）
data/repository/ForumRepositoryImpl.kt  组合 client + mapper + blockPolicy
data/local/BlocklistPolicy.kt       BlockPolicy 的迁移期实现（复用旧 Blocklist prefs）
di/AppContainer.kt                  手动装配
```

## 改动（UI 只换类型，布局不变）

- `ForumsScreen.kt`：`ForumsVm` 改为注入 `ForumRepository`；`ForumRow` 接收 `ForumSummary`。
- `ForumScreen.kt`：`ForumVm` 注入端口；`ForumSort` 取代 `ThreadSort`；`canPost` 取代 `perm`；列表 `Paged<ThreadSummary>`。
- `ThreadRow.kt`：`ThreadCard/ThreadRow` 改用 `ThreadSummary`——**图片不再拼 `Api.BASE`、数字不再 `toIntSafe`**；加 `ThreadItem.toSummary()` 兼容旧「我的主题」页。
- `MyLists.kt`：一行改为 `ThreadRow(row.t.toSummary())`。
- `YcooApp.kt`：`onCreate` 增加 `AppContainer.init(this)`。

## 测试（纯 JVM，无 Android 依赖）

- `ForumMapperTest`：数字/字符串混入、icon 绝对化、置顶/精华/悬赏标记、空附件过滤、时间兜底，4 例。
- `ErrorMapperTest`：登录/权限/不存在/付费/限流/未知/网络异常映射，4 例。

运行：`./gradlew testDebugUnitTest`；构建：`./gradlew assembleDebug`。

## 已验证 / 未验证

- 已验证：括号配平、符号引用与调用点核对、新旧链路共享会话（同一 OkHttpClient/Cookie）。
- 未验证：**未在本沙箱编译**（无 Android SDK / JDK）。请在本地 `./gradlew assembleDebug` 与 `testDebugUnitTest` 跑一遍。
- 已知行为差异：无。渲染字段、过滤规则、发帖权限判定均与旧实现等价。

## 可量化退出门槛（S1 自查）

| 项 | 现状 |
|---|---|
| 版块浏览不经 `Repo` | ✅ 两个屏幕均走 `ForumRepository` |
| 版块浏览 UI 不拼 `Api.BASE` | ⚠️ 仅剩「用网页打开 / 用浏览器打开」的分享链接（非数据，属导航），可留待 S4 |
| 数字不再以 String 进 UI | ✅ `ThreadSummary`/`ForumSummary` 全为 Int |
| 图片 URL 在 mapper 解析 | ✅ `imageUrls` 已是绝对地址 |
| 规则散落收敛 | ✅ 屏蔽走 `BlockPolicy` 端口（6 处 → 1 处调用点） |
| 错误可判定 | ✅ `AppError` 类型化，VM 取 `userMessage` |

## 下一步（S1b / S2）

- S1b：把 `ForumScreen` 里剩余的 `Repo.favForum` 抽成 `ForumRepository.favorite(fid): AppResult<Unit>`；`MirrorRegistry` 接管线路与 Cookie 域集合。
- S2：帖子详情纵切——Post/Attachment、`ThreadAccess` 值对象、付费解锁、附件下载，配套不变量测试。

---

# S2 实施记录（帖子详情纵切 + 线路单一真相，2026-12-05）

## 新增

```
core/model/Thread.kt                 ThreadInfoView / PostView / AttachmentRef / ThreadAccess / ThreadPageView
domain/content/ThreadRepository.kt   帖子详情端口
domain/content/AttachmentRepository.kt  附件端口（在发请求前强制访问控制）
domain/commerce/UnlockRepository.kt  UnlockOutcome = Purchased | AlreadyOwned
domain/library/BrowsingHistory.kt    浏览历史端口（副作用显式化）
domain/identity/SessionGate.kt       登录态 / formhash 窄接口
data/remote/dto/ThreadDto.kt         ThreadInfoDto / PostDto / AttachmentDto / CommonDto
data/remote/mapper/ThreadMapper.kt   wire → 领域；Locked 时清空附件并标记占位楼层
data/remote/discuz/MirrorRegistry.kt **线路与 Cookie 域名的唯一真相**
data/remote/discuz/AttachmentFetcher.kt  Discuz 签名 aid 的三段式抓取
data/remote/action/PayAction.kt      购买表单 → sealed Outcome
data/repository/ThreadRepositoryImpl.kt / AttachmentRepositoryImpl.kt / UnlockRepositoryImpl.kt
data/local/HistoryRecorder.kt / SessionGateImpl.kt
```

## 改动

- `DiscuzClient`：新增 `getBytes`；把「每次响应刷新会话」从 `Api.mobile` 内部的隐藏副作用改为**构造参数注入的 `onCommon` 回调**（装配图上可见）。
- `ThreadScreen`：改用 `PostView` / `ThreadInfoView` / `AttachmentRef`；`isPaywallPlaceholder` 取代 UI 里的 `msg.startsWith("付费主题")`；附件「打开」用模型自带的绝对 URL（少一处 `Api.BASE`）。
- `ForumScreen`：收藏走 `ForumRepository.favorite`；`ForumScreen` 彻底不再 import `Repo`。
- `Mirrors` / `Cookies.MIRROR_HOSTS`：都改为从 `MirrorRegistry` 派生，删掉手抄的第二份域名表。

## 不变量与测试（本轮真正新增的价值）

| 不变量 | 测试 | 结果 |
|---|---|---|
| Locked ⇒ 不取附件字节（且**不发请求**） | `AttachmentRepositoryImplTest.locked_thread_never_touches_the_network`（计数假实现证伪） | 3 例 |
| Locked ⇒ 模型层附件/图片为空 | `ThreadMapperTest.locked_post_strips_all_attachments_at_model_level` | 3 例 |
| 付费判定只在 price>0 时生效 | `ThreadAccessTest.free_thread_with_placeholder_text_stays_free` | 6 例 |
| 正文已引用的图片不重复追加 | `ThreadMapperTest.unlocked_post_keeps_attachments_and_dedups_referenced_images` | 同上 |

## CI 验证（真实构建，非本地推断）

run `47515345861`：**26 tests / 0 failures**，`testDebugUnitTest` 与 `assembleDebug` 均 BUILD SUCCESSFUL，APK 18.3 MB。

| 测试类 | 用例 |
|---|---|
| ThreadAccessTest | 6 |
| UtilTest | 6 |
| ErrorMapperTest | 4 |
| ForumMapperTest | 4 |
| ThreadMapperTest | 3 |
| AttachmentRepositoryImplTest | 3 |

## 阶段 9 自查：「这周哪个决定因为建模变了？」

1. **附件下载多了一道门禁**：以前 UI 直接调 `Repo.fetchAttachment`，锁没锁都能发请求；现在端口签名要求传 `ThreadAccess`，Locked 直接抛 `PaymentRequired`，编译器逼着你把访问状态带过来。
2. **付费判定从 UI 移入模型**：`isPaywallPlaceholder` 由 mapper 依据 `ThreadAccess` 产出，UI 不再解析正文字符串。
3. **会话刷新从隐藏副作用变成显式依赖**：`DiscuzClient(onCommon = ...)`，任何新端点都不会再"意外"漏掉登录态更新。
4. **加一条线路只改一处**：`MirrorRegistry.lines`，Cookie 域集合自动跟随。

## 下一步

- **S3**：首页导读 / 榜单 / 搜索（HTML Scraper 拆分，14 处 `Jsoup` → 6 个 scraper + fixture 测试）。
- **S4**：互动（收藏/点赞/关注/签到）改走 `Outcome`，本地库端口化，删除旧 `Repo` 与 `Api`。
- 待清理：`ComposeScreen` 仍用 `Repo.forumDisplay`；`ThreadScreen` 的点赞/收藏/回复仍走旧 `Repo`（S3/S4 一并收口）。

---

# S3 实施记录（发现纵切：导读 / 榜单 / 搜索 / 他人回复，2026-12-05）

## 核心思路：抓取与解析分离

把 HTML 抓取拆成三层：
1. **抓**：`DiscuzClient.getText(url)`（网络、错误、Cookie）。
2. **解析**：`data/remote/html/*Scraper` —— **纯函数 `parse(html, base)`，不发请求**，所以能用 fixture 离线测。
3. **规则**：`DiscoveryRepositoryImpl` 应用屏蔽词（`BlockPolicy`）。

## 新增

```
core/model/Discovery.kt            GuideThreadView / RankItemView / SearchHitView / SearchResultView / UserReplyView
domain/discovery/DiscoveryRepository.kt   guide / hotRanking / search / userReplies
data/remote/html/Html.kt           ElementClean / PUA / guideForum / absUrl（去图标、相对转绝对）
data/remote/html/GuideScraper.kt   首页导读 li.forumlist_li
data/remote/html/RankScraper.kt    parseSeven / parseWeek / parseHot
data/remote/html/SearchScraper.kt  xunsearch dl.result-list
data/remote/html/UserReplyScraper.kt  空间回复 .mmlist_li_box
data/repository/DiscoveryRepositoryImpl.kt  抓取 + 解析 + 屏蔽
```

## 改动

- `HomeScreen`：`HomeVm` 注入 `DiscoveryRepository`；`GuideCard` 收 `GuideThreadView`（图片已是绝对 URL，不再拼 base）。
- `SearchScreen`：`SearchVm` 注入端口，`SearchHitView` 取代 `SearchHit`。
- 删除 `HomeVm` 里两个从未被赋值的 `forums`/`tidForum` 死字段。

## 关键点：fixture 测试真的抓到了行为

S3 第一次 CI：`35 tests, 1 failed`——`SearchScraperTest` 的 pid 断言失败。排查发现 **fixture 用了 `&amp;pid=666`，而真实 Discuz 搜索链接的 pid 是 `#pid666` 锚点形式**（这正是原 `Regex("pid(\\d+)")` 不带 `=` 的原因）。测试逼我把 fixture 改成真实格式，而不是想当然。这正是这层测试的价值：**它守的是「scraper 与真实页面的契约」，不是「我猜的页面长什么样」**。

> 顺带发现原实现里 `pid(\d+)` 对 `&pid=666` 永远取空——因为真实页面用 `#pid666`。测试把这个隐含假设显式化了。

## CI 验证

run `47516841370`：**35 tests / 0 failures**，`assembleDebug` BUILD SUCCESSFUL。

| 测试类 | 用例 | 说明 |
|---|---|---|
| ThreadAccessTest | 6 | |
| UtilTest | 6 | |
| ErrorMapperTest | 4 | |
| ForumMapperTest | 4 | |
| ThreadMapperTest | 3 | |
| AttachmentRepositoryImplTest | 3 | |
| **GuideScraperTest** | 2 | 全字段解析、空页面 |
| **RankScraperTest** | 4 | 七日榜/周榜/热帖兜底 + 过滤无人在看 |
| **SearchScraperTest** | 2 | 字段解析、无结果 |
| **UserReplyScraperTest** | 1 | 回复行 |

HTML 抓取测试从 0 → 9 个，全部离线 fixture，站点改版时它们先红。

## 剩余（S4）

- 互动（点赞/收藏/关注/签到/发帖）改 `Outcome`，`ComposeScreen` 与 `ThreadScreen` 的旧 `Repo` 调用收口。
- `SignScraper`（签到页）与 `spacecp`（关注/拉黑）HTML 抽离。
- 删除旧 `Repo.kt`（633 行）与 `Api.mobile`，`Mirrors`/`Session` 迁移到新底座。

---

# S4 实施记录（互动 / 签到 / 账号 / 我的内容 / 发帖，旧层删除，2026-12-05）

## 新增端口（5 个）

```
domain/identity/AccountRepository      login / logout / refreshSession / profile / perm
domain/interaction/InteractionRepository  like / favorite / unfavorite / follow / addFriend / block
domain/library/MyContentRepository     myThreads / myFavorites / notifications / messages / sendMessage
domain/wellbeing/SignRepository        info / sign / rank / creditRank
domain/content/ComposeRepository       smilies / uploadImage / reply / newThread
```

## 新增适配

```
core/model/Account.kt            ProfileView / PermView / SmileyView / UploadResultView / LoginResult
core/model/Library.kt            FavoriteView / NoteView / MessageView / PublicMessageView / SignInfoView / SignRankView / RankUserView
data/remote/dto/AccountDto.kt    SpaceDto / FavDto / NoteDto / PmDto / PublicPmDto / SmileyDto
data/remote/mapper/AccountMapper.kt
data/remote/html/SignScraper.kt       签到状态 / 签到排行 / 积分排行（纯函数）
data/remote/html/SpacecpScraper.kt    关注·好友·拉黑的返回语义化（Success/Message/Denied/Noop）
data/remote/action/InteractionActions.kt  点赞/收藏/关注 → ActionResult
data/remote/action/ComposeActions.kt      发帖/回复/上传（上传凭证按 fid 缓存）
data/repository/{Account,Interaction,MyContent,Sign,Compose}RepositoryImpl.kt
```

## 删除（strangler 收割）

- **`data/Repo.kt`（633 行）** — 全部 49 个方法已迁移或淘汰，文件删除。
- **`data/Models.kt`（303 行）** — DTO 全部搬迁到 `data/remote/dto`，与领域模型彻底分离。
- `Api.kt` 从 180 行**瘦到 96 行**：只剩网络底座（client / cookie / BASE / getText / getBytes / abs / 线路切换），
  不再有任何接口语义。`ApiException`、`MobileResult`、`Messages` 一并消失。
- `ThreadRow.kt` 的 `ThreadItem.toSummary()` 兼容层删除（MyLists 已直接用 `ThreadSummary`）。

## 关键设计决定

1. **登出副作用显式化**：`AccountRepositoryImpl(onLoggedOut = { cookies.clear(); Session.reset() })`
   —— 清 Cookie 这种副作用不再藏在仓库内部。
2. **上传凭证按 fid 分键**：原实现 `private var uploadHash` 是全局单值，A 版块取的 hash 会被 B 版块复用 → 上传失败。
   现在 `authCache: HashMap<fid, (uid, hash)>`。
3. **ActionResult 取代中文串**：`Done / AlreadyDone / NotAvailable`，UI 用 `actionText()` 一次性映射文案。
4. **签到解析进 scraper**：`SignScraper.parseInfo/parseRank` + `CreditRankScraper`，全部 fixture 可测。
5. **Api 只剩底座**：`Api` 这个名字保留是为了少改 12 处 `Api.BASE`（分享/网页打开链接），但它已经没有任何业务方法。

## CI 验证

run `47519563151`：**47 tests / 0 failures**，`assembleDebug` BUILD SUCCESSFUL。

| 测试类 | 用例 |
|---|---|
| ThreadAccessTest | 6 |
| UtilTest | 6 |
| ErrorMapperTest | 4 |
| **SignScraperTest** | 5 |
| **SpacecpScraperTest** | 4 |
| GuideScraperTest | 2 |
| RankScraperTest | 4 |
| SearchScraperTest | 2 |
| UserReplyScraperTest | 1 |
| **AccountMapperTest** | 3 |
| ForumMapperTest | 4 |
| ThreadMapperTest | 3 |
| AttachmentRepositoryImplTest | 3 |

> 两次 CI 失败都被抓住：`RankUserView.uid` 是值对象，UI 里直接传给 `Routes.user(String)` 类型不匹配；
> `MessageView` 的日期字段改名后 MyLists 漏改。都是编译器在真实构建里挡下的，不是靠我肉眼。

## 重构后结构

| 层 | 文件 | 行数 |
|---|---|---|
| core | 9 | 421 |
| domain | 13 | 242 |
| data | 44 | 2582 |
| ui | 31 | 5244 |
| di | 1 | 107 |
| **合计** | 98 | **8656** |

对比重构前：`data/` 1702 行、26 个文件，集中在一个 633 行的 `Repo` + 303 行的 `Models` 里；
现在按协议类型分散到 44 个文件，最大单文件不超过 200 行。

## 四刀汇总

| 纵切 | 交付 | 测试增量 |
|---|---|---|
| S1 版块 | ForumRepository + DiscuzClient + mapper | +8 |
| S2 帖子详情 | ThreadAccess 不变量 + 附件门禁 + 解锁 | +12 |
| S3 发现 | 4 个纯 scraper（导读/榜单/搜索/回复） | +9 |
| S4 互动收尾 | 5 个端口 + 删除 Repo/Models | +12 |

## 仍未做（明确记录）

- `data/{Blocklist,History,DownloadStore,Files}.kt` 仍是旧式 `object` + SharedPreferences，已被 `BlocklistPolicy` /
  `HistoryRecorder` 包住，但可以直接搬到 `data/local` 并私有化。
- `Api` 的 Cookie/线路职责可以进一步拆为 `CookieStore` + `MirrorRegistry`（后者已存在，`Cookies.MIRROR_HOSTS` 已派生）。
- `Mirrors.probeClient` 与 `Api.client` 仍是两个 OkHttpClient。
- `ui/screens/` 里 9 处 `Api.BASE` 拼接（网页打开/分享链接），可改为领域模型提供 `webUrl`。

---

# S5 实施记录（本地存储端口化 / 单 OkHttp / SiteLinks，2026-12-05）

## 1. 本地存储从 `object` + 全局 `init(ctx)` 改为实例化端口

旧实现 `data/{History,DownloadStore,Blocklist}.kt` 是 `object`，靠 `YcooApp.onCreate` 里的
`History.init(this)` 之类往静态字段塞 Context——测试不可构造、生命周期隐式、多进程会踩坑。

现在：

```
domain/library/LocalStores.kt        HistoryStore / DownloadRepository / BlocklistRepository 端口
data/local/PrefsHistoryStore.kt      SharedPreferences 实现（构造期注入 Context）
data/local/PrefsDownloadRepository.kt
data/local/PrefsBlocklistRepository.kt
```

- 三个旧 `object` 文件**删除**；`YcooApp` 里的三行 `init` 也删除。
- `BlocklistPolicy` 改为委托 `BlocklistRepository`（「内容过滤」与「屏蔽设置页」共享同一实例，不再依赖全局单例）。
- `HistoryRecorder` 改为委托 `HistoryStore`。
- `Files.saveBytes` 返回领域 `DownloadItem`（不再返回 `DownloadStore.Item`）。
- `ToolScreens`（历史/下载/屏蔽三个页面）改走 `AppContainer.{historyStore,downloadRepository,blocklistRepository}`。

## 2. 单 OkHttpClient

`Mirrors` 原来自己 `OkHttpClient.Builder()` 建了一份探测专用 client（连接池重复）。
现在 `Api.probeClient = client.newBuilder().connectTimeout(6).readTimeout(8).build()`——
**复用同一连接池与 Cookie**，只缩短超时。

## 3. SiteLinks：UI 不再拼 `Api.BASE`

```
domain/identity/SiteLinks.kt       forumWeb/forumExternal/threadWeb/threadShare/loginWeb/registerWeb/rechargeWeb
data/local/SiteLinksImpl.kt        基于当前线路生成
```

UI 里 9 处 `Api.BASE + "..."` 全部替换为 `AppContainer.siteLinks.xxx(...)`。
现在 `ui/` 中已无 `Api.BASE`（唯一一处是注释）。

> 仍保留在 UI 的 `Api` 调用是真正的平台/基础设施操作：`Api.getBytes`（图片查看原始字节）、
> `Api.switchBase`（线路切换面板）、`Api.cookies`（WebView Cookie 同步）——这些不属于数据业务，保留即合理。

## CI 验证

run `47520309256`：**48 tests / 0 failures**，`assembleDebug` BUILD SUCCESSFUL。

新增 `SiteLinksImplTest`（7 条链接随 BASE 变化），测试总数 47 → 48。

## 重构后结构

| 层 | 文件 | 行数 |
|---|---|---|
| core | 9 | 427 |
| domain | 15 | 284 |
| data | 45 | 2570 |
| ui | 31 | 5242 |
| di | 1 | 131 |
| **合计** | 101 | **8654** |

`data/` 顶层现在只剩 6 个文件：`Api`（网络底座）、`Cookies`（CookieJar）、`Files`（文件保存）、
`Mirrors`（线路视图）、`Session`（会话快照）、`Util`（格式化工具）——**全部是基础设施**，没有一个业务接口。

## 剩余可选项（非阻塞）

- `data/Cookies.kt` 可下沉到 `data/remote/discuz/CookieStore`，与 `MirrorRegistry` 同层。
- `data/Files.kt` 的 `saveBytes` 可拆成「写文件」+「登记下载记录」两步，让副作用更清晰。
- UI 仍有 `Api.getBytes`（图片原图）可包成 `ImageFetcher` 端口。
