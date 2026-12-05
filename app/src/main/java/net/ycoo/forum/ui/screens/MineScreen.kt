package net.ycoo.forum.ui.screens

import net.ycoo.forum.ui.theme.LocalYcooExtra
import net.ycoo.forum.ui.components.SectionHeader
import net.ycoo.forum.ui.components.AppCard
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Tune
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.automirrored.filled.Article
import androidx.compose.material.icons.automirrored.filled.Comment
import androidx.compose.material.icons.filled.Bookmarks
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.Mail
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.EditCalendar
import androidx.compose.material.icons.filled.Leaderboard
import androidx.compose.material.icons.filled.MilitaryTech
import androidx.compose.material.icons.filled.TaskAlt
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.Payments
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Block
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import net.ycoo.forum.core.model.PermView
import net.ycoo.forum.core.model.ProfileView
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.identity.AccountRepository
import net.ycoo.forum.data.Session
import net.ycoo.forum.data.stripHtml
import net.ycoo.forum.ui.Avatar
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.friendly
import androidx.compose.material.icons.filled.SystemUpdate
import net.ycoo.forum.domain.library.UpdateChecker
import net.ycoo.forum.core.model.isNewerVersion
import net.ycoo.forum.core.model.UpdateInfo
import androidx.compose.ui.platform.LocalContext
import androidx.compose.foundation.layout.heightIn
import net.ycoo.forum.domain.library.UpdateInstaller
import androidx.compose.material3.LinearProgressIndicator
import net.ycoo.forum.ui.components.YcooSnackbarHost
import androidx.compose.runtime.DisposableEffect

class MineVm(
    private val account: AccountRepository,
    private val updates: UpdateChecker,
    private val installer: UpdateInstaller,
) : ViewModel() {
    var space by mutableStateOf<ProfileView?>(null); private set
    var perm by mutableStateOf<PermView?>(null); private set
    var loading by mutableStateOf(false); private set
    var toast by mutableStateOf<String?>(null)

    /** 检查更新状态 */
    var update by mutableStateOf<UpdateState>(UpdateState.Idle); private set

    fun checkUpdate(current: String) {
        if (update is UpdateState.Checking) return
        update = UpdateState.Checking
        viewModelScope.launch {
            runCatching { updates.latest() }.fold(
                { info ->
                    update = if (isNewerVersion(info.version, current)) UpdateState.Available(info)
                    else { toast = "已是最新版本 v$current"; UpdateState.Idle }
                },
                { e -> update = UpdateState.Idle; toast = e.friendly() },
            )
        }
    }

    fun dismissUpdate() { update = UpdateState.Idle }

    /** 应用内更新：下载 APK 并交给系统安装器 */
    fun downloadAndInstall(info: UpdateInfo) {
        if (update is UpdateState.Downloading) return
        update = UpdateState.Downloading(info, 0f)
        viewModelScope.launch {
            var lastPct = -1
            runCatching {
                installer.downloadAndInstall(info) { p ->
                    val pct = (p * 100).toInt()
                    if (pct != lastPct) {
                        lastPct = pct
                        update = UpdateState.Downloading(info, p)
                    }
                }
            }.onSuccess { update = UpdateState.Idle }
                .onFailure { update = UpdateState.Idle; toast = it.friendly() }
        }
    }

    fun load() {
        viewModelScope.launch {
            // Cookie 可能仍然有效，只是会话快照还没填充（例如刚启动或进程被回收后恢复）
            if (!Session.current.loggedIn) runCatching { account.refreshSession() }
            if (!Session.current.loggedIn) { space = null; perm = null; return@launch }
            loading = true
            runCatching { space = account.profile(null); perm = account.perm() }.onFailure { toast = it.friendly() }
            loading = false
        }
    }

    fun logout() = viewModelScope.launch {
        runCatching { account.logout() }
        space = null; perm = null
    }
}

/** 检查更新对话框状态 */
sealed interface UpdateState {
    data object Idle : UpdateState
    data object Checking : UpdateState
    data class Available(val info: UpdateInfo) : UpdateState
    data class Downloading(val info: UpdateInfo, val progress: Float) : UpdateState
}

private val mineEntries = listOf(
    Triple(Icons.AutoMirrored.Filled.Article, "我的主题", "threads"),
    Triple(Icons.AutoMirrored.Filled.Comment, "我的回复", "replies"),
    Triple(Icons.Default.Star, "收藏的帖子", "favthreads"),
    Triple(Icons.Default.Bookmarks, "收藏的版块", "favforums"),
)


private val webEntries = listOf(
    Triple(Icons.Default.Payments, "星币充值", "credit"),
)

/** 工具箱：本地功能（历史 / 下载 / 屏蔽） */
private val toolEntries = listOf(
    Triple(Icons.Default.Tune, "首页信息源", "feed"),
    Triple(Icons.Default.History, "浏览历史", "history"),
    Triple(Icons.Default.Download, "下载文件", "downloads"),
    Triple(Icons.Default.Block, "关键词屏蔽", "blocklist"),
)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MineScreen(nav: NavController, vm: MineVm = viewModel { MineVm(AppContainer.accountRepository, AppContainer.updateChecker, AppContainer.updateInstaller) }) {
    val session by Session.state.collectAsState()
    val ctx = LocalContext.current
    val appVersion = remember {
        runCatching {
            ctx.packageManager.getPackageInfo(ctx.packageName, 0).versionName
        }.getOrNull().orEmpty().ifBlank { "0" }
    }
    LaunchedEffect(session.uid) { vm.load() }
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
    var confirmLogout by remember { mutableStateOf(false) }

    // 离开「我的」时清掉检查更新的弹窗状态，避免切回标签页后又弹一次
    DisposableEffect(Unit) {
        onDispose {
            if (vm.update !is UpdateState.Downloading) vm.dismissUpdate()
        }
    }

    Scaffold(
        containerColor = LocalYcooExtra.current.background,
        snackbarHost = { YcooSnackbarHost(snack) },
        topBar = { TopAppBar(title = { Text("我的", fontWeight = FontWeight.Bold) }) },
    ) { pad ->
        if (!session.loggedIn) {
            Column(
                Modifier.padding(pad).fillMaxSize().padding(32.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Center,
            ) {
                Icon(Icons.Default.AccountCircle, null, Modifier.size(72.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                Spacer(Modifier.height(12.dp))
                Text("登录后可回帖、发帖、收藏和签到")
                Spacer(Modifier.height(16.dp))
                Button(onClick = { nav.navigate(Routes.LOGIN) }) { Text("登录 / 注册") }
            }
            return@Scaffold
        }

        val extra = LocalYcooExtra.current
        Column(
            Modifier.padding(pad).fillMaxSize().background(extra.background).verticalScroll(rememberScrollState()).padding(bottom = 20.dp),
        ) {
            // 资料头卡片
            AppCard(
                modifier = Modifier.fillMaxWidth().padding(start = 12.dp, end = 12.dp, top = 10.dp),
                onClick = { nav.navigate(Routes.user(session.uid)) },
                contentPadding = PaddingValues(18.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    Avatar(session.uid, 60.dp, session.username)
                    Spacer(Modifier.width(16.dp))
                    Column(Modifier.weight(1f)) {
                        Text(session.username, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                        val group = stripHtml(vm.space?.groupTitle.orEmpty())
                        if (group.isNotEmpty()) Text(group, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                        vm.space?.let {
                            Text(
                                "积分 ${it.credits} · 星币 ${it.coins} · 经验 ${it.exp}",
                                style = MaterialTheme.typography.labelMedium,
                                color = extra.faint,
                            )
                        }
                    }
                    Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = extra.faint)
                }
            }

            SectionHeader("我的内容", modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 4.dp))
            MenuGroup {
                MenuRow(Icons.Default.AccountCircle, "个人主页") { nav.navigate(Routes.user(session.uid)) }
                mineEntries.forEach { e ->
                    MenuRow(e.first, e.second) { nav.navigate(Routes.myList(e.third)) }
                }
            }

            SectionHeader("签到 · 排行", modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 4.dp))
            MenuGroup {
                MenuRow(Icons.Default.EditCalendar, "每日签到") { nav.navigate("sign") }
                MenuRow(Icons.Default.Leaderboard, "积分排行") { nav.navigate("rank") }
            }

            SectionHeader("工具", modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 4.dp))
            MenuGroup {
                toolEntries.forEach { e ->
                    MenuRow(e.first, e.second) {
                        if (e.third == "feed") nav.navigate("feed") else nav.navigate(Routes.tool(e.third))
                    }
                }
            }

            SectionHeader("更多", modifier = Modifier.padding(start = 16.dp, end = 12.dp, top = 16.dp, bottom = 4.dp))
            MenuGroup {
                MenuRow(Icons.Default.Palette, "外观（配色 / 深色）") { nav.navigate("theme") }
                webEntries.forEach { e ->
                    MenuRow(e.first, e.second) { nav.navigate(Routes.more(e.third)) }
                }
                MenuRow(Icons.Default.SystemUpdate, "检查更新", trailing = "v$appVersion") { vm.checkUpdate(appVersion) }
            }

            Spacer(Modifier.height(12.dp))
            MenuGroup {
                MenuRow(Icons.AutoMirrored.Filled.ExitToApp, "退出登录", danger = true) { confirmLogout = true }
            }
        }
    }

    if (confirmLogout) {
        AlertDialog(
            onDismissRequest = { confirmLogout = false },
            title = { Text("退出登录？") },
            text = { Text("会清除本机保存的登录状态。") },
            confirmButton = { TextButton(onClick = { confirmLogout = false; vm.logout() }) { Text("退出") } },
            dismissButton = { TextButton(onClick = { confirmLogout = false }) { Text("取消") } },
        )
    }

    when (val u = vm.update) {
        is UpdateState.Checking -> AlertDialog(
            onDismissRequest = {},
            title = { Text("检查更新") },
            text = { Text("正在获取最新版本…") },
            confirmButton = {},
        )
        is UpdateState.Downloading -> AlertDialog(
            onDismissRequest = {},
            title = { Text("正在下载更新") },
            text = {
                Column {
                    LinearProgressIndicator(progress = { u.progress }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(10.dp))
                    Text(
                        "已下载 ${(u.progress * 100).toInt()}% · v${u.info.version}",
                        style = MaterialTheme.typography.bodySmall,
                        color = LocalYcooExtra.current.faint,
                    )
                }
            },
            confirmButton = {},
        )
        is UpdateState.Available -> {
            val info = u.info
            AlertDialog(
                onDismissRequest = { vm.dismissUpdate() },
                title = { Text("发现新版本 ${info.tag}") },
                text = {
                    Column(Modifier.heightIn(max = 320.dp).verticalScroll(rememberScrollState())) {
                        Text("当前版本 v$appVersion", style = MaterialTheme.typography.labelMedium, color = LocalYcooExtra.current.faint)
                        if (info.notes.isNotBlank()) {
                            Spacer(Modifier.height(8.dp))
                            Text(info.notes.take(1200), style = MaterialTheme.typography.bodySmall)
                        }
                    }
                },
                confirmButton = {
                    TextButton(onClick = { vm.downloadAndInstall(info) }) { Text("应用内更新") }
                },
                dismissButton = {
                    TextButton(onClick = {
                        vm.dismissUpdate()
                        nav.navigate(Routes.web(info.pageUrl, "检查更新"))
                    }) { Text("网页下载") }
                },
            )
        }
        else -> Unit
    }
}

@Composable
private fun MenuGroup(content: @Composable ColumnScope.() -> Unit) {
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        contentPadding = PaddingValues(vertical = 4.dp, horizontal = 0.dp),
    ) {
        Column(content = content)
    }
}

@Composable
private fun MenuRow(
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    label: String,
    danger: Boolean = false,
    trailing: String? = null,
    onClick: () -> Unit,
) {
    val extra = LocalYcooExtra.current
    val tint = if (danger) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurface
    Row(
        Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(icon, null, tint = tint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(14.dp))
        Text(label, style = MaterialTheme.typography.bodyLarge, color = tint, modifier = Modifier.weight(1f))
        if (!trailing.isNullOrBlank()) {
            Text(trailing, style = MaterialTheme.typography.labelMedium, color = extra.faint)
            Spacer(Modifier.width(6.dp))
        }
        Icon(Icons.AutoMirrored.Filled.KeyboardArrowRight, null, tint = extra.faint, modifier = Modifier.size(18.dp))
    }
}
