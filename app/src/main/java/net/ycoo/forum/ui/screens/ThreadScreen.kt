@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import net.ycoo.forum.data.Files
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.Button
import androidx.compose.material3.ModalBottomSheet
import net.ycoo.forum.ui.Reactions
import androidx.compose.material.icons.outlined.ThumbUp
import androidx.compose.material.icons.outlined.StarBorder
import android.content.Intent
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Reply
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedCard
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import net.ycoo.forum.core.model.AttachmentRef
import net.ycoo.forum.core.model.PostView
import net.ycoo.forum.core.model.BountyAnswer
import net.ycoo.forum.core.model.BountyPayRequirement
import net.ycoo.forum.domain.commerce.BountyAnswerRepository
import net.ycoo.forum.domain.commerce.BountyPayOutcome
import net.ycoo.forum.core.model.ComposeDraft
import net.ycoo.forum.core.model.ThreadAccess
import net.ycoo.forum.core.model.isBountySettled
import net.ycoo.forum.core.model.ThreadInfoView
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.domain.content.ComposeRepository
import net.ycoo.forum.domain.interaction.ActionResult
import net.ycoo.forum.domain.interaction.InteractionRepository
import net.ycoo.forum.domain.library.MyContentRepository
import net.ycoo.forum.data.Session
import net.ycoo.forum.ui.EditSeed
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.commerce.UnlockOutcome
import net.ycoo.forum.domain.commerce.UnlockRepository
import net.ycoo.forum.domain.content.AttachmentRepository
import net.ycoo.forum.domain.content.ThreadRepository
import net.ycoo.forum.ui.Avatar
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.HtmlContent
import net.ycoo.forum.ui.ListFooter
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.OnNearEnd
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.components.YcooTextField
import net.ycoo.forum.ui.components.TagChip
import net.ycoo.forum.ui.theme.LocalYcooExtra
import net.ycoo.forum.ui.countText
import net.ycoo.forum.ui.decodeHtmlEntities
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.paged
import net.ycoo.forum.ui.rememberStorageWriteRequester
import net.ycoo.forum.ui.relTime
import net.ycoo.forum.ui.components.SkeletonFloorList
import net.ycoo.forum.ui.components.YcooSnackbarHost

class ThreadVm(
    private val repo: ThreadRepository,
    private val unlock: UnlockRepository,
    private val attachments: AttachmentRepository,
    private val interaction: InteractionRepository,
    private val compose: ComposeRepository,
    private val content: MyContentRepository,
    private val bountyAnswers: BountyAnswerRepository,
) : ViewModel() {
    var tid = ""; private set
    var info by mutableStateOf<ThreadInfoView?>(null); private set
    var access by mutableStateOf<ThreadAccess>(ThreadAccess.Free()); private set
    var reward by mutableStateOf<String?>(null); private set
    /** 悬赏最佳答案；unlocked=false 时 UI 不得渲染其正文 */
    var bestAnswer by mutableStateOf<BountyAnswer?>(null); private set
    /** 最佳答案需支付的星币数（0 = 不需支付 / 未知） */
    var answerPrice by mutableStateOf(0); private set
    var payingAnswer by mutableStateOf(false); private set
    private var payRequirement by mutableStateOf<BountyPayRequirement?>(null)
    var onlyAuthor by mutableStateOf(false); private set
    var reverse by mutableStateOf(false); private set
    var toast by mutableStateOf<String?>(null)
    var liked by mutableStateOf(false); private set
    var faved by mutableStateOf(false); private set

    val posts = paged<PostView>({ it.pid.value }) { page ->
        val r = repo.view(tid, page, if (onlyAuthor) info?.authorId?.value else null, reverse)
        if (page == 1) {
            info = r.thread
            reward = r.reward
            access = r.access
            bestAnswer = r.bestAnswer
            if (r.bestAnswer != null) resolveAnswerAccess()
        }
        r.posts.items to r.posts.hasMore
    }

    /**
     * 查询最佳答案是否仍需要付费，并据此决定能不能把它交给 UI。
     *
     * 移动接口不发支付标记，只能读帖子网页：仍带购买链接 = 未支付。
     * 查询失败时保持 unlocked=false——宁可让用户点一下付费入口，
     * 也不能因为网络问题直接把付费内容露出来。
     */
    private fun resolveAnswerAccess() = viewModelScope.launch {
        val req = runCatching { bountyAnswers.requirement(Tid(tid)) }.getOrNull()
        payRequirement = req
        answerPrice = req?.price ?: 0
        val unlocked = req != null && !req.needsPayment
        bestAnswer = bestAnswer?.copy(price = req?.price ?: 0, unlocked = unlocked)
    }

    /** 真实扣费：调用插件支付接口，成功后回读网页确认并刷新。 */
    fun payAnswer() = viewModelScope.launch {
        val req = payRequirement ?: return@launch
        val pid = req.pid?.value ?: bestAnswer?.pid?.value ?: return@launch
        val fh = req.formHash ?: return@launch
        if (payingAnswer) return@launch
        payingAnswer = true
        try {
            when (val out = bountyAnswers.pay(Tid(tid), pid, fh)) {
                is BountyPayOutcome.Unlocked -> {
                    toast = "支付成功，答案已解锁"
                    posts.refresh()
                }
                is BountyPayOutcome.AlreadyOwned -> {
                    toast = "答案已解锁"
                    posts.refresh()
                }
                is BountyPayOutcome.Failed -> toast = out.message
            }
        } catch (e: Throwable) {
            toast = e.friendly()
        } finally {
            payingAnswer = false
        }
    }

    fun start(id: String) {
        if (tid == id) return
        tid = id
        liked = Reactions.isLiked(id)
        faved = Reactions.isFaved(id)
        posts.refresh()
    }
    fun toggleAuthor() { onlyAuthor = !onlyAuthor; posts.refresh() }
    fun toggleReverse() { reverse = !reverse; posts.refresh() }

    fun like() {
        if (liked) { toast = "已点过赞"; return }
        viewModelScope.launch {
            toast = try {
                when (val r = interaction.like(Tid(tid))) {
                    is ActionResult.Done -> { liked = true; Reactions.setLiked(tid, true); r.message }
                    is ActionResult.AlreadyDone -> { liked = true; Reactions.setLiked(tid, true); r.message }
                    is ActionResult.NotAvailable -> r.message
                }
            } catch (e: Throwable) {
                e.friendly()
            }
        }
    }

    fun favorite() = viewModelScope.launch {
        if (faved) {
            // 取消收藏需要收藏 id（favid），先在我的收藏里找
            val favId = runCatching {
                content.myFavoriteThreads(1).firstOrNull { it.targetId == tid }?.favId
            }.getOrNull()
            if (favId != null) {
                runCatching { interaction.unfavorite(favId) }
                    .onSuccess { faved = false; Reactions.setFaved(tid, false); toast = "已取消收藏" }
                    .onFailure { toast = it.friendly() }
            } else {
                faved = false; Reactions.setFaved(tid, false); toast = "已取消收藏"
            }
        } else {
            toast = try {
                when (val r = interaction.favorite(Tid(tid))) {
                    is ActionResult.Done -> { faved = true; Reactions.setFaved(tid, true); r.message }
                    is ActionResult.AlreadyDone -> { faved = true; Reactions.setFaved(tid, true); r.message }
                    is ActionResult.NotAvailable -> r.message
                }
            } catch (e: Throwable) {
                e.friendly()
            }
        }
    }

    var buying by mutableStateOf(false); private set

    fun buy(onDone: () -> Unit) = viewModelScope.launch {
        if (buying) return@launch
        buying = true
        try {
            toast = when (val r = unlock.purchase(Tid(tid))) {
                is UnlockOutcome.Purchased -> r.message
                UnlockOutcome.AlreadyOwned -> "您已经购买过该主题"
            }
            posts.refresh(); onDone()
        } catch (e: Throwable) {
            toast = e.friendly()
        } finally {
            buying = false
        }
    }

    /** 取附件字节。未解锁的付费主题由 AttachmentRepository 在发请求前拦截。 */
    suspend fun download(attachment: AttachmentRef): ByteArray =
        attachments.fetch(Tid(tid), attachment, access)

    fun sendReply(text: String, done: () -> Unit) = viewModelScope.launch {
        if (text.isBlank()) { toast = "内容不能为空"; return@launch }
        runCatching {
            compose.reply(
                ComposeDraft(tid = tid, message = text.trim()),
                emptyList(),
            )
        }
            .onSuccess { toast = "回复成功"; done(); posts.refresh() }
            .onFailure { toast = it.friendly() }
    }
}

@Composable
fun ThreadScreen(
    nav: NavController,
    tid: String,
    vm: ThreadVm = viewModel(key = "thread$tid") {
        ThreadVm(
            AppContainer.threadRepository,
            AppContainer.unlockRepository,
            AppContainer.attachmentRepository,
            AppContainer.interactionRepository,
            AppContainer.composeRepository,
            AppContainer.myContentRepository,
            AppContainer.bountyAnswerRepository,
        )
    },
) {
    LaunchedEffect(tid) { vm.start(tid) }
    val session by Session.state.collectAsState()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm.toast) {
        // 展示结束后（或协程被取消时）再清空。
        // 不能先清空：Key 变成 null 会立刻取消本协程，提示就永远显示不出来。
        val msg = vm.toast ?: return@LaunchedEffect
        try {
            snack.showSnackbar(msg)
        } finally {
            // 期间若有新提示覆盖，不要误清掉新的那条
            if (vm.toast == msg) vm.toast = null
        }
    }
    val ctx = LocalContext.current
    val webUrl = AppContainer.siteLinks.threadWeb(tid)
    var menu by remember { mutableStateOf(false) }
    var showReply by remember { mutableStateOf(false) }
    var showBuy by remember { mutableStateOf(false) }
    // 悬赏答案支付确认：扣星币是不可逆的，必须先二次确认
    var showPayAnswer by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()

    fun attName(a: AttachmentRef): String {
        val raw = a.filename.ifBlank { a.path.substringAfterLast('/') }
        return if (raw.contains('.')) raw else raw + "." + a.path.substringAfterLast('.', "zip")
    }
    val ensureWrite = rememberStorageWriteRequester()
    fun downloadAtt(a: AttachmentRef) = ensureWrite { granted ->
        if (!granted) { vm.toast = "需要存储权限才能保存到下载目录"; return@ensureWrite }
        scope.launch {
            vm.toast = runCatching {
                val bytes = vm.download(a)
                val item = Files.saveBytes(ctx, attName(a), bytes)
                if (item != null) {
                    AppContainer.downloadRepository.add(item)
                    "已保存到 下载/源论坛/${item.name}"
                } else "保存失败"
            }.getOrElse { it.friendly() }
        }
    }
    fun importUrl(url: String) {
        scope.launch {
            vm.toast = runCatching {
                // 先试 Legado 的 URL 一键导入（公开 json 直接可用）
                if (Files.importByScheme(ctx, url)) {
                    "已发送到「阅读」，请在阅读里确认导入"
                } else {
                    val name = url.substringAfterLast('/').ifBlank { "source.json" }
                    val f = Files.downloadToCache(ctx, url, name)
                    if (Files.openWithReader(ctx, f)) "已发送到「阅读」，请在阅读里确认导入" else "没找到可导入的应用（需安装「阅读」）"
                }
            }.getOrElse { it.friendly() }
        }
    }
    fun importAtt(a: AttachmentRef) {
        scope.launch {
            vm.toast = runCatching {
                val bytes = vm.download(a)
                val f = Files.writeCache(ctx, attName(a), bytes)
                if (Files.openWithReader(ctx, f)) "已发送到「阅读」，请在阅读里确认导入" else "没找到可导入的应用（需安装「阅读」）"
            }.getOrElse { it.friendly() }
        }
    }
    val p = vm.posts
    val requireLogin: (() -> Unit) -> Unit = { action -> if (session.loggedIn) action() else nav.navigate(Routes.LOGIN) }

    // 从回复页返回后刷新
    val back = nav.currentBackStackEntry?.savedStateHandle
    val replied by (back?.getStateFlow("replied", false) ?: kotlinx.coroutines.flow.MutableStateFlow(false)).collectAsState()
    LaunchedEffect(replied) { if (replied) { back?.set("replied", false); vm.posts.refresh(); vm.toast = "回复成功" } }

    Scaffold(
        snackbarHost = { YcooSnackbarHost(snack) },
        topBar = {
            TopAppBar(
                title = { Text(vm.info?.subject?.let(::decodeHtmlEntities) ?: "帖子", maxLines = 1, overflow = TextOverflow.Ellipsis) },
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                actions = {
                    IconButton(onClick = { menu = true }) { Icon(Icons.Default.MoreVert, "更多") }
                    DropdownMenu(expanded = menu, onDismissRequest = { menu = false }) {
                        DropdownMenuItem(text = { Text(if (vm.onlyAuthor) "查看全部" else "只看楼主") }, onClick = { menu = false; vm.toggleAuthor() })
                        DropdownMenuItem(text = { Text(if (vm.reverse) "正序查看" else "倒序查看") }, onClick = { menu = false; vm.toggleReverse() })
                        DropdownMenuItem(text = { Text("收藏本帖") }, onClick = { menu = false; requireLogin { vm.favorite() } })
                        DropdownMenuItem(text = { Text("用网页打开") }, onClick = { menu = false; nav.navigate(Routes.web(webUrl, vm.info?.subject ?: "")) })
                        DropdownMenuItem(text = { Text("分享链接") }, onClick = {
                            menu = false
                            val i = Intent(Intent.ACTION_SEND).setType("text/plain")
                                .putExtra(Intent.EXTRA_TEXT, "${vm.info?.subject?.let(::decodeHtmlEntities) ?: ""} ${AppContainer.siteLinks.threadShare(tid)}")
                            ctx.startActivity(Intent.createChooser(i, "分享"))
                        })
                    }
                },
            )
        },
        bottomBar = {
            Surface(color = LocalYcooExtra.current.background) {
                Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().padding(horizontal = 12.dp, vertical = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Surface(
                        onClick = { requireLogin { showReply = true } },
                        shape = RoundedCornerShape(22.dp),
                        color = LocalYcooExtra.current.sunken,
                        modifier = Modifier.weight(1f).height(44.dp),
                    ) {
                        Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 16.dp)) {
                            Text(if (vm.info?.closed == true) "帖子已关闭" else "说点什么…", color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    Spacer(Modifier.width(6.dp))
                    IconButton(onClick = { requireLogin { vm.like() } }) {
                        Icon(
                            if (vm.liked) Icons.Filled.ThumbUp else Icons.Outlined.ThumbUp,
                            "点赞",
                            tint = if (vm.liked) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = { requireLogin { vm.favorite() } }) {
                        Icon(
                            if (vm.faved) Icons.Filled.Star else Icons.Outlined.StarBorder,
                            "收藏",
                            tint = if (vm.faved) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when {
                !p.loadedOnce && p.items.isEmpty() -> SkeletonFloorList()
                p.firstError != null && p.items.isEmpty() -> ErrorBox(p.firstError!!, onRetry = { p.refresh() }, extra = {
                    TextButton(onClick = { nav.navigate(Routes.web(webUrl)) }) { Text("用网页打开") }
                })
                else -> PullToRefreshBox(isRefreshing = p.refreshing, onRefresh = { p.refresh() }) {
                    val state = rememberLazyListState()
                    state.OnNearEnd { p.loadMore() }
                    LazyColumn(
                        state = state,
                        modifier = Modifier.fillMaxSize().background(LocalYcooExtra.current.background),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        vm.info?.let { info -> item(key = "head") { ThreadHeader(info, vm.reward, vm.access) } }
                        items(p.items, key = { it.pid.value }) { post ->
                            PostItem(
                                post = post,
                                isOwner = post.authorId.value == vm.info?.authorId?.value,
                                onUser = { nav.navigate(Routes.user(post.authorId.value)) },
                                onImage = { nav.navigate(Routes.image(it)) },
                                // 楼层内的「回复」= 引用该楼，走完整编辑页（底部快速回复不带引用）
                                onReply = {
                                    requireLogin {
                                        nav.navigate(Routes.reply(tid, post.pid.value, vm.info?.fid?.value.orEmpty()))
                                    }
                                },
                                canEdit = Session.state.value.uid.isNotEmpty() && post.authorId.value == Session.state.value.uid,
                                onEdit = {
                                    val fid = vm.info?.fid?.value.orEmpty()
                                    if (post.isPaywallPlaceholder) {
                                        vm.toast = "未购买的内容无法编辑"
                                    } else {
                                        // 首楼编辑要带标题（站点标题属于主题，不在楼层面）
                                        val isFirst = post.position == 1
                                        EditSeed.put(
                                            subject = if (isFirst) vm.info?.subject.orEmpty() else "",
                                            message = post.message,
                                        )
                                        nav.navigate(Routes.edit(tid, post.pid.value, fid))
                                    }
                                },
                                onLocked = { requireLogin { showReply = true } },
                                onPayWeb = { requireLogin { showBuy = true } },
                                onDownload = { downloadAtt(it) },
                                onImport = { importAtt(it) },
                                onImportUrl = { importUrl(it) },
                                answer = vm.bestAnswer?.takeIf { a -> a.pid.value == post.pid.value },
                                payLabel = vm.answerPrice.takeIf { it > 0 }?.let { "支付 $it 星币查看" },
                                paying = vm.payingAnswer,
                                onPay = { requireLogin { showPayAnswer = true } },
                            )
                        }
                        item { ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
                    }
                }
            }
        }
    }

    if (showBuy) {
        val priceTxt = (vm.info?.price ?: 0).takeIf { it > 0 }?.toString() ?: "?"
        AlertDialog(
            onDismissRequest = { showBuy = false },
            title = { Text("购买主题") },
            text = { Text("确认花费 $priceTxt 星币购买本主题？购买后可查看全部内容和附件。") },
            confirmButton = {
                TextButton(enabled = !vm.buying, onClick = { showBuy = false; vm.buy { } }) {
                    Text(if (vm.buying) "购买中…" else "确认购买")
                }
            },
            dismissButton = { TextButton(onClick = { showBuy = false }) { Text("取消") } },
        )
    }

    // 悬赏最佳答案支付：扣的是真实星币且不可逆，必须显式确认
    if (showPayAnswer) {
        val price = vm.answerPrice
        val author = vm.bestAnswer?.author?.ifBlank { "该用户" } ?: "该用户"
        AlertDialog(
            onDismissRequest = { if (!vm.payingAnswer) showPayAnswer = false },
            title = { Text("支付星币查看答案") },
            text = {
                Column {
                    Text(if (price > 0) "将花费 $price 星币查看 $author 的最佳答案。" else "确认支付后查看最佳答案。")
                    Spacer(Modifier.height(8.dp))
                    Text(
                        "星币一旦扣除无法退还，确定支付吗？",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
            },
            confirmButton = {
                TextButton(
                    enabled = !vm.payingAnswer,
                    onClick = { showPayAnswer = false; vm.payAnswer() },
                ) { Text(if (vm.payingAnswer) "支付中…" else if (price > 0) "确认支付 $price 星币" else "确认支付") }
            },
            dismissButton = {
                TextButton(enabled = !vm.payingAnswer, onClick = { showPayAnswer = false }) { Text("取消") }
            },
        )
    }

    if (showReply) {
        ModalBottomSheet(onDismissRequest = { showReply = false }) {
            Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, bottom = 24.dp)) {
                Text("回复帖子", style = MaterialTheme.typography.titleMedium)
                Spacer(Modifier.height(10.dp))
                YcooTextField(
                    value = replyText, onValueChange = { replyText = it },
                    placeholder = "说点什么…",
                    minLines = 4, modifier = Modifier.fillMaxWidth(),
                )
                Spacer(Modifier.height(12.dp))
                Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                    Button(
                        onClick = { vm.sendReply(replyText) { replyText = ""; showReply = false } },
                        enabled = replyText.isNotBlank(),
                    ) { Text("发送") }
                }
            }
        }
    }
}

@Composable
private fun ThreadHeader(info: ThreadInfoView, reward: String?, access: ThreadAccess) {
    val extra = LocalYcooExtra.current
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)) {
        Text(decodeHtmlEntities(info.subject), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${countText(info.views.toString())} 浏览 · ${countText(info.replies.toString())} 回复 · ${info.likes} 赞 · ${info.favTimes} 收藏",
                style = MaterialTheme.typography.labelMedium, color = extra.faint,
            )
        }
        // 悬赏：rewardprice 里是**原始赏金**，已解决后依然保留（price 会变负数）。
        // 付费只在 access 真判定为付费时显示——旧代码用 price>0 && special==0 猜，
        // 悬赏帖（special=3）会走到 price>0，与列表卡片的处理也不一致。
        if (reward != null || access is ThreadAccess.Locked || access is ThreadAccess.Unlocked) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (reward != null) {
                    // price<0 等价于悬赏已结束（赏金已发放），实测与网页「悬赏已解决」完全对应
                    val solved = isBountySettled(info.special, info.price)
                    TagChip(if (solved) "悬赏已解决 $reward" else "悬赏 $reward")
                }
                when (access) {
                    is ThreadAccess.Locked -> TagChip("付费主题 ${access.price} 星币")
                    is ThreadAccess.Unlocked -> TagChip("付费主题 ${access.price} 星币 · 已购买")
                    else -> Unit
                }
            }
        }
    }
}

private val floorNames = listOf("", "楼主", "沙发", "板凳", "地板")

@Composable
private fun PostItem(
    post: PostView,
    isOwner: Boolean,
    onUser: () -> Unit,
    onImage: (String) -> Unit,
    onReply: () -> Unit,
    onLocked: () -> Unit,
    onPayWeb: () -> Unit,
    onDownload: (AttachmentRef) -> Unit,
    onImport: (AttachmentRef) -> Unit,
    onImportUrl: (String) -> Unit,
    /** 本人发的楼层才能编辑 */
    canEdit: Boolean = false,
    onEdit: () -> Unit = {},
    /** 该楼层是最佳答案时为对应的悬赏答案对象，用于标记 / 遮罩 */
    answer: BountyAnswer? = null,
    payLabel: String? = null,
    paying: Boolean = false,
    onPay: () -> Unit = {},
) {
    val uri = LocalUriHandler.current
    val extra = LocalYcooExtra.current
    val pos = post.position
    val isOp = pos == 1
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
        highlight = isOp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clickable(onClick = onUser)) { Avatar(post.authorId.value, 34.dp, post.author) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable(onClick = onUser)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(post.author.ifEmpty { "匿名" }, style = MaterialTheme.typography.titleSmall)
                    if (isOwner && !isOp) {
                        Spacer(Modifier.width(6.dp))
                        TagChip("楼主")
                    }
                    // 最佳答案楼：单独标出来，否则在一堆楼层里根本看不出来
                    if (answer != null) {
                        Spacer(Modifier.width(6.dp))
                        TagChip("最佳答案")
                    }
                }
                Text(relTime(post.postTime, post.timeText), style = MaterialTheme.typography.labelSmall, color = extra.faint)
            }
            Text(
                floorNames.getOrNull(pos)?.takeIf { it.isNotEmpty() } ?: "${pos}#",
                style = MaterialTheme.typography.labelMedium,
                color = if (isOp) MaterialTheme.colorScheme.primary else extra.faint,
            )
        }
        Spacer(Modifier.height(10.dp))
        val msg = post.message
        // 悬赏最佳答案未付费：**绝不渲染正文**。
        // 接口给的是明文，站点却在网页上单独收费，绕过它等于偷内容。
        if (answer != null && !answer.unlocked) {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(extra.sunken)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Icon(
                    Icons.Default.Lock, null,
                    Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.width(8.dp))
                Text(
                    "最佳答案需支付后查看",
                    style = MaterialTheme.typography.bodyMedium,
                    modifier = Modifier.weight(1f),
                )
                if (payLabel != null) {
                    Button(
                        enabled = !paying,
                        onClick = onPay,
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 6.dp),
                    ) { Text(if (paying) "支付中…" else payLabel) }
                }
            }
        } else if (post.isPaywallPlaceholder) {
            Row(
                Modifier.fillMaxWidth()
                    .clip(RoundedCornerShape(12.dp))
                    .background(extra.sunken)
                    .padding(12.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Text(stripHtmlLocal(msg), Modifier.weight(1f))
                TextButton(onClick = onPayWeb) { Text("去购买") }
            }
        } else {
            HtmlContent(msg, onImageClick = onImage, onLockedClick = onLocked)
            // 正文里直接贴的书源/订阅源 json 链接，给一个「导入阅读」
            val jsonUrls = msg.split(' ', '\n', '\t', '"', '<', '>', ')', '（', '）')
                .map { it.trim().trimEnd(',', '。', '，', ')', '」') }
                .filter { it.startsWith("http") && it.contains(".json") }
                .distinct().take(2)
            if (jsonUrls.isNotEmpty()) {
                Spacer(Modifier.height(4.dp))
                for (u in jsonUrls) {
                    Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                        Text(
                            u, style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1, overflow = TextOverflow.Ellipsis, modifier = Modifier.weight(1f),
                        )
                        TextButton(onClick = { onImportUrl(u) }) { Text("导入阅读") }
                    }
                }
            }
        }
        if (!post.isPaywallPlaceholder) {
            // 正文未引用的图片（imagelist 中且不在 message 里），mapper 已算好
            for (img in post.extraImages) AsyncImage(
                model = img.url, contentDescription = img.filename, contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp)).clickable { onImage(img.url) },
            )
            // 名称为空或没有真实路径的附件是占位/不可用记录，不展示
            val files = post.attachments.filter { !it.isImage && (it.filename.isNotBlank() || it.path.isNotBlank()) }
            for (f in files) AttachmentRow(f, onDownload = { onDownload(f) }, onImport = { onImport(f) }, onOpen = { uri.openUri(f.url) })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            if (canEdit) {
                TextButton(onClick = onEdit) {
                    Icon(Icons.Filled.Edit, null, Modifier.size(15.dp))
                    Spacer(Modifier.width(4.dp)); Text("编辑")
                }
            }
            TextButton(onClick = onReply) {
                Icon(Icons.AutoMirrored.Filled.Reply, null, Modifier.size(15.dp)); Spacer(Modifier.width(4.dp)); Text("回复")
            }
        }
    }
}

private fun stripHtmlLocal(s: String): String = runCatching {
    var prev = s; var cur = org.jsoup.Jsoup.parse(prev).text(); var i = 0
    while (cur != prev && i < 4) { prev = cur; cur = org.jsoup.Jsoup.parse(prev).text(); i++ }
    cur
}.getOrDefault(s)

@Composable
private fun AttachmentRow(a: AttachmentRef, onDownload: () -> Unit, onImport: () -> Unit, onOpen: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AttachFile, null)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.filename, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(
                        a.sizeText + (if (a.price > 0) " · 售价 ${a.price}" else "") + " · 下载 ${a.downloads}",
                        style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                TextButton(onClick = onOpen) { Text("打开") }
                TextButton(onClick = onDownload) { Text("下载") }
                TextButton(onClick = onImport) { Text("导入阅读") }
            }
        }
    }
}
