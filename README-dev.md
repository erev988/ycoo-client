# 源论坛 Android 客户端 · 开发手册

面向改代码的人。使用者请看 [README.md](README.md)。

上游是无法修改的 Discuz 论坛，数据层只做一件事：**把脏协议翻译成干净模型**。

- Kotlin 2.0 · Compose · Material3 · minSdk 26 / compileSdk 35 · JDK 17
- OkHttp · Jsoup · kotlinx.serialization · Coil · MIT

---

## 结构

```
core/      error/AppError   result/AppResult   model/（领域只读模型 + Tid/Fid/Uid/Pid）
domain/    端口 interface：content / identity / commerce / discovery（含 FeedPreference）/
           interaction / library / wellbeing
data/      Api Cookies Files Mirrors Session Util        基础设施（无业务）
           remote/discuz   DiscuzClient Envelope ErrorMapper MirrorRegistry SessionSignal
           remote/dto      仅 wire 结构，站点字段名只能出现在这里
           remote/mapper   DTO / HTML → 领域模型
           remote/html     纯函数 scraper
           remote/action   表单动作
           repository      端口实现
           local           SharedPreferences 实现
ui/        Compose 屏幕 / 主题 / 导航
di/        AppContainer 手动装配
```

**依赖方向**

```
ui ──► domain ◄── data        core 被全部依赖
```

- `core/`、`domain/` 不得出现 `android.*`、`okhttp3.*`、`org.jsoup.*`、`kotlinx.serialization.*`
- `ui/` 不得直接用 `data/`（例外：`Api.getBytes` 取图片原图、`Api.switchBase` 线路面板、`Api.cookies` WebView 同步、`Files` 文件保存）
- `ui/` 不得出现 `Api.BASE`，一律走 `SiteLinks`

---

## 约定

**1. 站点方言只活在 `dto` / `mapper`**

数字字符串转 Int、相对 URL 转绝对、`0/1` 转布尔，全部在 mapper 完成。领域模型和 UI 里不允许出现 `dbdateline`、`toIntSafe`、`Api.BASE` 拼接。

**2. 错误一律 `AppError`（sealed）**

```kotlin
AppError.Unauthenticated / Forbidden / NotFound / PaymentRequired(price)
AppError.RateLimited / Network / Timeout / Protocol / Unknown
```

`messageval` 与 IOException 的翻译集中在 `ErrorMapper`；UI 用 `Throwable.friendly()`。**禁止**抛 `RuntimeException("中文")`。

**3. 副作用走构造参数**

```kotlin
ThreadRepositoryImpl(client, blockPolicy, HistoryRecorder(historyRepo))
AccountRepositoryImpl(client, session, onLoggedOut = { cookies.clear(); Session.reset() })
```

不要在仓库方法体里直接 `History.record(...)` 或改 Session。

**4. 抓取与解析分离**

```kotlin
object GuideScraper { fun parse(html: String, base: String): List<GuideThreadView> }
```

scraper 是纯函数（不发请求），repository 负责「抓 → parse → 应用 BlockPolicy」。

**5. 只有不变量才建模**

只有 `ThreadAccess`（Free/Locked/Unlocked）是真的值对象业务。
其余是只读 data class，**不要**给 `ForumSummary` 之类加行为。

---

## 加东西

**新的 JSON 接口** — dto → mapper → core/model → domain 端口 → repository 实现 → AppContainer → mapper 测试

**新的 HTML 抓取** — `data/remote/html/XxxScraper.kt`（object + `parse(html, base)`）→ 先写 fixture 测试 → repository 里 `client.getText()` 后调用

**新的表单动作** — `remote/html/` 加返回解析器（收敛成 sealed）→ `remote/action/` 加动作类 → domain 端口 → repository 一行委托

**新的本地存储** — `domain/library/LocalStores.kt` 加 interface → `data/local/PrefsXxx.kt`（构造期注入 `Context`）→ AppContainer。
不要写 `object Xxx { fun init(ctx) }`，静态字段 + 启动注入无法测试。

---

## 构建

```bash
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
./gradlew :app:assembleRelease      # 未配 keystore 时回退 debug 签名
```

签名环境变量：`KEYSTORE_FILE` / `KEYSTORE_PASSWORD` / `KEY_ALIAS` / `KEY_PASSWORD`（四个齐且文件存在才启用 release 签名）。

---

## 坑

**会话快照只在响应带 `member_uid` 时覆盖**（`SessionSignal`）

`CommonDto` 全字段有默认值，任何 JSON 都能解析成功。动作接口（recommend / favthread / sendreply）只回 `{"Message":{...}}`，把它当快照会让 `uid` 变成 `"0"` → **点个赞就把自己登出**。

```kotlin
when {
    SessionSignal.carriesSession(vars) -> onCommon(...)
    SessionSignal.isAuthFailure(mv)    -> onSessionExpired()
}
```

不变量：登录态只允许被「带会话字段的响应」或「明确鉴权失败」改变。`SessionSignalTest` 守着。

**ViewModel 必须带 factory**

全部 VM 靠构造注入依赖、无无参构造。无 factory 的 `viewModel()` 会抛 `InstantiationException`，表现是**进程直接闪退**。

```kotlin
val vm: MyListVm = viewModel(key = "msg_$kind") {
    MyListVm(AppContainer.myContentRepository, AppContainer.interactionRepository)
}
```

**深色页面要同时改顶栏配色**

`Scaffold(containerColor = Color.Black)` 只改内容底色，`TopAppBar` 仍是浅色。图标 tint 写死白色 → 白底白图标。

```kotlin
BackBar(nav, "图片", colors = TopAppBarDefaults.topAppBarColors(
    containerColor = Color.Black, titleContentColor = Color.White,
    navigationIconContentColor = Color.White, actionIconContentColor = Color.White,
)) { ... }
```

`TopAppBarColors` 是实验 API，调用方文件需 `@file:OptIn(ExperimentalMaterial3Api::class)`。

**线路与 Cookie 单一真相**

`MirrorRegistry.lines` 是唯一来源，`Mirrors.all` 与 `Cookies.MIRROR_HOSTS` 都从它派生。加线路只改一处。
全部镜像指向同一后端，`PersistentCookieJar` 对镜像域名下发全部 Cookie，切线路不掉登录。
新镜像必须确认指向同一后端，否则会泄露登录态。

**上传凭证按 fid 隔离**

```kotlin
private val authCache = HashMap<String, Pair<String, String>>()  // 不能是全局单值
```

**附件 aid 带签名**

纯数字 aid 会被拒。`DiscuzAttachmentFetcher` 三段降级：直链路径 → 帖子页里的签名链接 → 纯 aid，并检测 HTML 错误页。

**分页：越界返回第 1 页 + 屏蔽词会清空整页**

两件事都会让「到底」判错：

1. Discuz 页码越界返回**第 1 页**→ `ui/Paged.kt` 按 key 去重，整页重复视为到底
2. 屏蔽词可能把一整页过滤成空 → **必须用过滤前的条数判断** `hasMore`

```kotlin
val raw = env.list<ThreadItemDto>("forum_threadlist")   // 过滤前
val kept = raw.filterNot { blockPolicy.blocks(it.subject) }
Page(kept, curPage, perPage, hasMorePages(raw.size, curPage, perPage, total))
```

`hasMorePages` 在 `core/model/Page.kt`，`PageTest` 守着。首页信息流返回 `FeedPage(items, hasMore)`，同样由 data 层给结论。

**WAF 按 TLS 指纹拦 Python**

站点对 `python-urllib` 直接返回 503 或空体，curl / OkHttp 正常。排查登录问题时先怀疑这点，不是密码错也不是限流。
`tools/site.sh` 全部走 curl。

**其它**

- 明文流量已关（`usesCleartextTraffic="false"`），新线路必须 HTTPS
- 保存文件：Android 10+ 走 MediaStore 不要权限；8.0–9 走传统路径，清单按 `maxSdkVersion=28` 声明了 `WRITE_EXTERNAL_STORAGE`，
  UI 用 `rememberStorageWriteRequester()`（`ui/StoragePermission.kt`）先申请再保存
- `AppContainer.init` 必须在 `Api.init` 之后、任何 ViewModel 创建之前

---

## 测试

124 个 JVM 单测，无 Android 依赖。25 个测试文件，覆盖 mapper 翻译、scraper（含引用块与表单抓取）、
错误映射、访问不变量、会话信号、分页判定、BBCode 编辑器、引用块拆分。

**fixture 三个坑**

1. 真实 href 是 `&amp;`，Jsoup 解析后变 `&`，fixture 必须写 `&amp;`
2. 搜索结果的 pid 是 `#pid666` 锚点形式，正则不能带 `=`（`Regex("pid(\\d+)")`）
3. **fixture 必须用真实抓包结构**——想当然写的结构会让测试通过、线上全错

原则：能离线测的逻辑不放需要联网的地方。不测 `DiscuzClient` 真实网络。

---

## CI

| 工作流 | 触发 | 内容 |
|---|---|---|
| `android-ci.yml` | push / PR / 手动 | `testDebugUnitTest` → `assembleDebug`，上传 APK 与报告 |
| `build.yml` | push main、`v*` tag、手动 | release 构建，打 tag 或手动触发时发 Release |

**`build.yml` 不上传 artifact**：Pongo 账号 Actions 存储配额耗尽会导致发版失败，只跑 `assembleRelease` 并发 Release。

**不要用 `android-actions/setup-android`**：它固定的 cmdline-tools 版本与 runner 镜像内置的冲突，`--licenses` 退出码 1。直接用预装路径：

```yaml
env:
  ANDROID_SDK_ROOT: /usr/local/lib/android/sdk
```

Release Secrets：`KEYSTORE_BASE64`、`KEYSTORE_PASSWORD`、`KEY_ALIAS`、`KEY_PASSWORD`。

### 推送仓库

`ghpush.py` 逐文件调 API，183 个文件要几分钟，容易被中断。**优先用 git 直接推**：

```bash
git push "https://x-access-token:$TOKEN@github.com/owner/repo.git" HEAD:main --force
```

约 14 秒完成。远端历史与本地不一致时用 `--force`（仓库内容以本地为准）。

---

## 审查清单

- [ ] `core/` `domain/` 无 android / okhttp / jsoup / serialization
- [ ] 新站点字段名只在 `dto`
- [ ] 相对 URL 在 mapper 转绝对；UI 无 `Api.BASE`
- [ ] 新错误是 `AppError` 子类
- [ ] 新副作用是构造参数
- [ ] 新 HTML 解析是纯函数 + fixture 测试（fixture 用**真实抓包结构**）
- [ ] 分页 `hasMore` 用**过滤前**条数（`hasMorePages`），不要在 UI 用 `isNotEmpty()` 推断
- [ ] 新存储端口构造期注入 `Context`
- [ ] 每处 `viewModel(...)` 都带 factory
- [ ] 未新增「刷新会话」的调用点；改了 `parseEnvelope` 就跑 `SessionSignalTest`
- [ ] 深色页面顶栏配色与图标 tint 一致
- [ ] 动了 `ui/screens/*` 就把 tab 和入口实际点一遍（闪退编译期不报）
- [ ] 改了解析路径就在**真实数据**上验证（fixture 过了不代表真实结构对）
- [ ] 本地 `testDebugUnitTest` + `assembleDebug` 通过

---

## 帖子访问判定（ThreadAccess）

站点的 `price` 字段是**多义**的，不能单看它就下结论：

| `special` | `price` | 实际含义 |
|---|---|---|
| 0 普通 | `> 0` | 真付费主题（星币购买） |
| 0 普通 | `-1` | 内部标记，不是价格 |
| 3 悬赏 | 任意（可负） | **赏金**，与购买无关 |

因此 `core/model/ThreadAccess.kt` 用三层判定，前一层能定性就不看后面：

1. **类型**：只有 `Normal`/`Unknown` 可能收费；悬赏、投票、商品、活动一律 `Free`
2. **结算字段**：真付费主题必带 `netprice`（实付金额），悬赏主题缺这个字段 → 缺失即 `Free`
3. **正文占位**：正文匹配 `付费主题, 价格 N 星币` 才是 `Locked`，否则 `Unlocked`（已购买）

列表卡片只有 `special`/`price`，用粗糙的 `threadMayBePaywalled()` 只能说「可能收费」，
**唯一结论由详情页给出**。

两个别踩的坑：

- **列表摘要不可信**：`forumdisplay` 会把真付费帖与悬赏帖的 `message` 一律换成
  `**** 本内容购买后可见 ****`，悬赏帖打开后正文其实完整。所以 `isListPlaceholder()`
  只能用来抑制摘要展示，绝不能当付费证据。
- **隐藏内容文案不要写死原因**：正文里 `<div class="locked">` 的原因是回复可见。

改动这一块必须同步 `ThreadAccessTest`（悬赏全 Free、真付费才 Locked 的不变量）。

---

## 悬赏最佳答案（单独收费）

悬赏问答版挂的插件 `asc_rewardthread_pay` 会在**采纳最佳答案后**对答案单独定价
（实测 3–30 星币不等，逐帖不同），繁星用户组免费。

⚠️ **移动接口 `viewthread` 返回的最佳答案正文是明文**，服务端没有执行这道拦截。
所以客户端必须自己把关，否则等于绕过站点收费。

做法：

1. **标记**：`special_reward.bestpost` 是对象（有最佳答案）或空数组（无答案）。
   取 `pid` 对应楼层打「最佳答案」角标。
2. **判定**：读帖子网页，仍带 `asc_rewardthread_pay:buy` 链接 = 未支付。
   `special_reward` 里**没有**任何支付标记字段，只能靠网页。
   解析在 `BountyPayScraper`（纯函数 + fixture 测试）。
3. **遮罩**：未解锁时 `BountyAnswer.unlocked=false`，UI 只渲染「需支付后查看」+ 金额按钮，
   **不渲染 `message`**。查询失败也保守当作未解锁。
4. **支付**：`plugin.php?id=asc_rewardthread_pay:buy&formhash=&act=pay&tid=&pid=`（GET）。
   扣费是真实操作，所以：不信任返回文案，支付后**回读网页**确认购买链接真的消失了；
   若仍存在则提示「支付未生效，勿重复支付」。

不要把它和主题售价混淆：那个走 `forum.php?mod=misc&action=pay`（见 `PayAction`），
参数和返回格式都不同，混用会扣错东西。

---

## 发帖 / 回复

正文用 **BBCode**（站点在 `htmlon=0` 下按 BBCode 解析），所以富文本工具栏的形态是
「在选区两侧插入标记」，而不是渲染一份富文本 DOM —— 后者容易与站点解析结果不一致，
草稿还原时也会丢格式。

- `core/model/BbCode.kt`：纯函数（`wrap` / `insert` / `prefixLines` + 具体格式），完整单测
- 再点一次同格式会取消标记（开关行为），光标保持在内容内
- `visibleLength()` 只算可见字符，标记不计入字数

### 引用回复：不能自己拼

站点的引用要提交三个隐藏域，**必须成套**：

| 字段 | 内容 |
|---|---|
| `noticeauthor` | 服务端生成的加密认证串（如 `89e5yk/PZLdZ...`） |
| `noticetrimstr` | 服务端渲染的 `[quote][size=2][url=...]...` 块 |
| `noticeauthormsg` | 被引用原文的纯文本 |

**`noticeauthor` 无法自行构造。** 自己拼 `uid|username` 或直接往正文里写 `[quote]`
都只会被当纯文本存进去，引用框不出现（已实测）。

正确做法与浏览器一致：

1. 打开带 `repquote=<pid>` 的回复页
2. 抓出三个隐藏域的值（HTML 实体要还原 `&amp;` → `&`）
3. 把它们连同正文一起提交

实现在 `ComposeActions.quoteForm()` + `QuoteFormScraper`，`FormFieldsScraper` 顺带抓 `formhash` / `posttime`。

### 两条提交路径

| 操作 | 路径 | 原因 |
|---|---|---|
| 发帖 | 移动接口 `module=newthread` | 返回结构化 `tid` |
| 回复 | 网页表单 `forum.php?mod=post&action=reply` | 移动接口带 `noticetrimstr`（内含 `&goto=`）时，Discuz 的 `discuz_application->init` 判定「请求中含有非法字符」直接 503 |
| 编辑 | 网页表单 `action=edit` | 移动接口没有编辑模块（`module=edittrade` → `module_not_exists`） |

网页路径必须带 `Referer`，否则同样报非法字符。结果判定在 `PostResultScraper`。

### 编辑

- 编辑页 **必须带 `pid`**，只给 `tid` 会显示「帖子不存在」
- 提交 action 是 `forum.php?mod=post&action=edit&extra=&editsubmit=yes&mobile=2`，
  `fid`/`tid`/`pid` 全在表单字段里，不放 query
- 入口在楼层右下角，只对自己的楼层显示
- 编辑成功后站点会加「本帖最后由 X 于 时间 编辑」
- 正文通过 `EditSeed`（`ui/EditSeed.kt`）一次性暂存传递，不走路由参数（正文可能几千字）

### 帖子选项

字段名对齐站点 `forum.php?mod=post` 表单实测值。**四个选项都已实测验证**：

| 选项 | 实现 | 实测结果 |
|---|---|---|
| 回复后可见 | 正文包**裸 `[hide]`**…`[/hide]` | 游客看到 `<div class="locked">` |
| 回帖仅作者见 | 表单 `hiddenreplies=1` | 控制**别人回复**只有作者可见 |
| 阅读权限 | 表单 `readperm=<档位值>` | 游客返回 `thread_nopermission` |
| 主题售价 | 表单 `price=<星币>` | 游客看到「付费主题, 价格 5 星币」 |

**两个容易搞错的地方：**

1. `hiddenreplies` 不是「隐藏正文」，而是「回帖仅作者可见」。
   它不会让首楼正文对游客隐藏——想隐藏正文必须用 `[hide]` 标签。
2. `[hide]` 是**裸标签**（不带 `=参数`）。站点编辑器工具栏 JS 的拼接规则是：
   不填积分和天数时默认回复可见；填了参数就变成「积分大于 N 可见」。
   同时传 `hiddenreplies=1` 会把 `[hide]` 效果弄没，两者不要混用。

`readperm` 是 `<select>` 固定档位（不限 / 童生 10 / 秀才 20 / 举人 30 /
进士 40 / 探花 50 / 榜眼 60），不是任意数字，客户端按档位给选项（`READ_PERM_TIERS`）。

### 引用块渲染

**站点引用块的实际标签是 `<div class="reply_wrap">`，不是 `<blockquote>`。**
只认 blockquote 时，引用块会被当作普通正文渲染，
屏幕上出现的是 `[quote][url=forum.php?mod=redirect` 这种残缺原文。
块级识别需同时兼容 `blockquote` / `.quote` / `.reply_wrap`。

结构是「作者行 + `<br>` + 被引正文」，`splitQuote()` 拆成 `header` 与 `text` 两段。

样式是极简左边框（无底色）：

- 2dp 左边框（`variant` 色），上下各留 4dp 内缩（不顶满，避免像表格边）
- 作者行 labelSmall + `faint` 色
- 被引正文 bodySmall + `variant` 色（比正文淡一档），最多 6 行

竖条与引用正文都用 `variant` 而不是点缀色：引用只是「转述别人的话」，
不该和点赞、发布这类主操作抢注意力。

不用底色块的原因：引用块底色与卡片白底只差约 4% 明度，铺在长回复里
反而变成一块脏色；早期还把作者行和正文用了同一个灰色，整块糊成一团。

`ParseHtmlQuoteTest` 用真实 `reply_wrap` 结构守着。

### 附件

图片与其他文件共用 `misc.php?mod=swfupload` 端点，差别只在正文引用方式：
图片 `[attachimg]aid[/attachimg]`，其他文件 `[attach]aid[/attach]`。

### 草稿

`PrefsDraftStore` 按 `thread:<fid>` / `reply:<tid>` 分键存 JSON，内容变更后 600ms 防抖写入，
发送成功才清除；退出时弹确认，可选「保留草稿」或「丢弃」。
引用三件套一并存，避免恢复后引用失效。

---

## 主题

`ui/theme/Color.kt` 定义 4 套 `PaletteColors`（SLATE / TEAL / BLUE / WARM），各有深浅两版。
`YcooExtra` 是设计系统的扩展色（`card` / `cardHigh` / `sunken` / `faint` / `variant` / `amber` / `hairline` / `quote*`），
组件通过 `LocalYcooExtra` 读取。

加新颜色优先复用已有语义色，不要再引入一个专门的近似色——早期引用色借用了 `amberSoft`（主操作点缀色），
语义是错的。

---

## 待改进

1. `data/Cookies.kt` 下沉到 `remote/discuz/CookieStore`
2. `Files.saveBytes` 拆成写文件 + 登记记录两步
3. UI 的 `Api.getBytes` 包成 `ImageFetcher` 端口
4. 引用块可点击跳到被引用楼层（现在只能看不能点）
5. `noticetrimstr` 与站点原生引用有细微差异（少「回复」前缀）

**不建议**：引 Hilt/Koin（`AppContainer` 够用）、拆 Gradle 多模块、给只读模型加行为。

---

MIT License。