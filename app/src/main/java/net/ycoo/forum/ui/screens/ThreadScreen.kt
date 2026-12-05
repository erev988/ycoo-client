@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import net.ycoo.forum.data.Files
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.Button
import androidx.compose.material3.OutlinedTextField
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
import androidx.compose.material.icons.filled.AttachFile
import androidx.compose.material.icons.filled.MoreVert
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.ThumbUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.BottomAppBar
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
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
import net.ycoo.forum.data.Api
import net.ycoo.forum.data.Attachment
import net.ycoo.forum.data.Post
import net.ycoo.forum.data.Repo
import net.ycoo.forum.data.Session
import net.ycoo.forum.data.ThreadInfo
import net.ycoo.forum.data.toIntSafe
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
import net.ycoo.forum.ui.relTime

class ThreadVm : ViewModel() {
    var tid = ""; private set
    var info by mutableStateOf<ThreadInfo?>(null); private set
    var reward by mutableStateOf<String?>(null); private set
    var onlyAuthor by mutableStateOf(false); private set
    var reverse by mutableStateOf(false); private set
    var toast by mutableStateOf<String?>(null)
    var liked by mutableStateOf(false); private set
    var faved by mutableStateOf(false); private set

    val posts = paged<Post>({ it.pid }) { page ->
        val r = Repo.viewThread(tid, page, if (onlyAuthor) info?.authorid else null, reverse)
        if (page == 1) { info = r.thread; reward = r.reward }
        val total = (r.thread.replies.toIntOrNull() ?: 0) + 1
        val more = r.posts.isNotEmpty() && page * r.perPage < total
        r.posts to more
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
            runCatching { Repo.recommend(tid) }
                .onSuccess { liked = true; Reactions.setLiked(tid, true); toast = "已点赞" }
                .onFailure {
                    val msg = it.message.orEmpty()
                    if (msg.contains("已经") || msg.contains("重复") || msg.contains("评价过")) {
                        liked = true; Reactions.setLiked(tid, true); toast = "已点过赞"
                    } else toast = it.friendly()
                }
        }
    }

    fun favorite() = viewModelScope.launch {
        if (faved) {
            val favid = runCatching { Repo.myFavThreads(1).firstOrNull { it.id == tid }?.favid }.getOrNull()
            if (favid != null) {
                runCatching { Repo.unFavorite(favid) }
                    .onSuccess { faved = false; Reactions.setFaved(tid, false); toast = "已取消收藏" }
                    .onFailure { toast = it.friendly() }
            } else {
                faved = false; Reactions.setFaved(tid, false); toast = "已取消收藏"
            }
        } else {
            runCatching { Repo.favThread(tid) }
                .onSuccess { faved = true; Reactions.setFaved(tid, true); toast = "已收藏" }
                .onFailure {
                    val msg = it.message.orEmpty()
                    if (msg.contains("已经") || msg.contains("收藏过")) { faved = true; Reactions.setFaved(tid, true); toast = "已收藏" }
                    else toast = it.friendly()
                }
        }
    }

    var buying by mutableStateOf(false); private set

    fun buy(onDone: () -> Unit) = viewModelScope.launch {
        if (buying) return@launch
        buying = true
        runCatching { Repo.buyThread(tid) }
            .onSuccess { toast = it; posts.refresh(); onDone() }
            .onFailure { toast = it.friendly() }
        buying = false
    }

    fun sendReply(text: String, done: () -> Unit) = viewModelScope.launch {
        if (text.isBlank()) { toast = "内容不能为空"; return@launch }
        runCatching { Repo.reply(tid, text.trim()) }
            .onSuccess { toast = "回复成功"; done(); posts.refresh() }
            .onFailure { toast = it.friendly() }
    }
}

@Composable
fun ThreadScreen(nav: NavController, tid: String, vm: ThreadVm = viewModel(key = "thread$tid")) {
    LaunchedEffect(tid) { vm.start(tid) }
    val session by Session.state.collectAsState()
    val snack = remember { SnackbarHostState() }
    LaunchedEffect(vm.toast) { vm.toast?.let { snack.showSnackbar(it); vm.toast = null } }
    val ctx = LocalContext.current
    val webUrl = Api.BASE + "forum.php?mod=viewthread&tid=$tid&mobile=2"
    var menu by remember { mutableStateOf(false) }
    var showReply by remember { mutableStateOf(false) }
    var showBuy by remember { mutableStateOf(false) }
    var replyText by remember { mutableStateOf("") }
    val scope = rememberCoroutineScope()
    fun attUrl(a: Attachment) = Api.BASE + "forum.php?mod=attachment&aid=" + a.aid
    fun attName(a: Attachment): String {
        val raw = a.filename.ifBlank { a.attachment.substringAfterLast('/') }
        return if (raw.contains('.')) raw else raw + "." + a.attachment.substringAfterLast('.', "zip")
    }
    fun downloadAtt(a: Attachment) {
        scope.launch {
            vm.toast = runCatching {
                val bytes = Repo.fetchAttachment(tid, a.aid, a.attachment)
                val item = Files.saveBytes(ctx, attName(a), bytes)
                if (item != null) {
                    net.ycoo.forum.data.DownloadStore.add(item.name, item.uri, item.size, item.kind)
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
    fun importAtt(a: Attachment) {
        scope.launch {
            vm.toast = runCatching {
                val bytes = Repo.fetchAttachment(tid, a.aid, a.attachment)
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
        snackbarHost = { SnackbarHost(snack) },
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
                                .putExtra(Intent.EXTRA_TEXT, "${vm.info?.subject?.let(::decodeHtmlEntities) ?: ""} ${Api.BASE}thread-$tid-1-1.html")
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
                            Text(if (vm.info?.closed == "1") "帖子已关闭" else "说点什么…", color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                !p.loadedOnce && p.items.isEmpty() -> LoadingBox()
                p.firstError != null && p.items.isEmpty() -> ErrorBox(p.firstError!!, onRetry = { p.refresh() }, extra = {
                    TextButton(onClick = { nav.navigate(Routes.web(webUrl)) }) { Text("用网页打开") }
                })
                else -> PullToRefreshBox(isRefreshing = p.refreshing, onRefresh = { p.refresh() }) {
                    val state = rememberLazyListState()
                    state.OnNearEnd { p.loadMore() }
                    LazyColumn(
                        state = state,
                        modifier = Modifier.fillMaxSize().background(LocalYcooExtra.current.background),
                        contentPadding = androidx.compose.foundation.layout.PaddingValues(bottom = 16.dp),
                    ) {
                        vm.info?.let { info -> item(key = "head") { ThreadHeader(info, vm.reward) } }
                        items(p.items, key = { it.pid }) { post ->
                            PostItem(
                                post = post,
                                isOwner = post.authorid == vm.info?.authorid,
                                onUser = { nav.navigate(Routes.user(post.authorid)) },
                                onImage = { nav.navigate(Routes.image(it)) },
                                onReply = { requireLogin { showReply = true } },
                                onLocked = { requireLogin { showReply = true } },
                                onPayWeb = { requireLogin { showBuy = true } },
                                onDownload = { downloadAtt(it) },
                                onImport = { importAtt(it) },
                                onImportUrl = { importUrl(it) },
                            )
                        }
                        item { ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
                    }
                }
            }
        }
    }

    if (showBuy) {
        val priceTxt = vm.info?.price?.takeIf { it.isNotBlank() && it != "0" } ?: "?"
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
private fun ThreadHeader(info: ThreadInfo, reward: String?) {
    val extra = LocalYcooExtra.current
    Column(Modifier.fillMaxWidth().padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 8.dp)) {
        Text(decodeHtmlEntities(info.subject), style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
        Spacer(Modifier.height(8.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            Text(
                "${countText(info.views)} 浏览 · ${countText(info.replies)} 回复 · ${info.recommend_add} 赞 · ${info.favtimes} 收藏",
                style = MaterialTheme.typography.labelMedium, color = extra.faint,
            )
        }
        if (reward != null || (info.price.toIntSafe() > 0 && info.special == "0")) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (reward != null) TagChip("悬赏 $reward")
                if (info.price.toIntSafe() > 0 && info.special == "0") TagChip("付费主题 ${info.price} 星币")
            }
        }
    }
}

private val floorNames = listOf("", "楼主", "沙发", "板凳", "地板")

@Composable
private fun PostItem(
    post: Post,
    isOwner: Boolean,
    onUser: () -> Unit,
    onImage: (String) -> Unit,
    onReply: () -> Unit,
    onLocked: () -> Unit,
    onPayWeb: () -> Unit,
    onDownload: (Attachment) -> Unit,
    onImport: (Attachment) -> Unit,
    onImportUrl: (String) -> Unit,
) {
    val uri = LocalUriHandler.current
    val extra = LocalYcooExtra.current
    val pos = post.position.toIntSafe()
    val isOp = pos == 1
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
        highlight = isOp,
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.clickable(onClick = onUser)) { Avatar(post.authorid, 34.dp, post.author) }
            Spacer(Modifier.width(10.dp))
            Column(Modifier.weight(1f).clickable(onClick = onUser)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Text(post.author.ifEmpty { "匿名" }, style = MaterialTheme.typography.titleSmall)
                    if (isOwner && !isOp) {
                        Spacer(Modifier.width(6.dp))
                        TagChip("楼主")
                    }
                }
                Text(relTime(post.dbdateline.toLongOrNull() ?: 0, post.dateline), style = MaterialTheme.typography.labelSmall, color = extra.faint)
            }
            Text(
                floorNames.getOrNull(pos)?.takeIf { it.isNotEmpty() } ?: "${pos}#",
                style = MaterialTheme.typography.labelMedium,
                color = if (isOp) MaterialTheme.colorScheme.primary else extra.faint,
            )
        }
        Spacer(Modifier.height(10.dp))
        val msg = post.message
        // 付费主题未解锁时，服务端返回的只是占位记录（附件为空壳/文件名空），不渲染附件与图片，避免误导
        val locked = msg.startsWith("付费主题")
        if (locked) {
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
        if (!locked) {
            // 正文未引用的图片（imagelist 中且不在 message 里）追加到正文后（API.md §2.12）
            val byAid = post.attachments.associateBy { it.aid }
            val extraImgs = post.imagelist.mapNotNull { byAid[it] }.filter { !msg.contains(it.attachment) }
            for (img in extraImgs) AsyncImage(
                model = img.fullUrl, contentDescription = img.filename, contentScale = ContentScale.FillWidth,
                modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp).clip(RoundedCornerShape(10.dp)).clickable { onImage(img.fullUrl) },
            )
            // 名称为空或没有真实路径的附件是占位/不可用记录，不展示
            val files = post.attachments.filter { !it.isImage && (it.filename.isNotBlank() || it.attachment.isNotBlank()) }
            for (f in files) AttachmentRow(f, onDownload = { onDownload(f) }, onImport = { onImport(f) }, onOpen = { uri.openUri(Api.BASE + "forum.php?mod=attachment&aid=" + f.aid) })
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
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
private fun AttachmentRow(a: Attachment, onDownload: () -> Unit, onImport: () -> Unit, onOpen: () -> Unit) {
    OutlinedCard(modifier = Modifier.fillMaxWidth().padding(vertical = 4.dp)) {
        Column(Modifier.padding(12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Default.AttachFile, null)
                Spacer(Modifier.width(8.dp))
                Column(Modifier.weight(1f)) {
                    Text(a.filename, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val price = a.price.toIntSafe()
                    Text(
                        a.attachsize + (if (price > 0) " · 售价 $price" else "") + " · 下载 ${a.downloads}",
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
