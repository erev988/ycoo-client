@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarHost
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Block
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.Star
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import net.ycoo.forum.data.Api
import net.ycoo.forum.core.model.SearchHitView
import net.ycoo.forum.data.Session
import net.ycoo.forum.core.model.ProfileView
import net.ycoo.forum.core.model.UserReplyView
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.discovery.DiscoveryRepository
import net.ycoo.forum.domain.identity.AccountRepository
import net.ycoo.forum.domain.interaction.ActionResult
import net.ycoo.forum.domain.interaction.InteractionRepository
import net.ycoo.forum.data.stripHtml
import net.ycoo.forum.ui.Avatar
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.EmptyBox
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.OnNearEnd
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.components.PillTabs
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.paged
import net.ycoo.forum.ui.theme.LocalYcooExtra
import net.ycoo.forum.ui.components.SkeletonRows
import net.ycoo.forum.ui.components.SkeletonThreadList
import androidx.compose.foundation.layout.Box
import net.ycoo.forum.ui.components.YcooSnackbarHost
import net.ycoo.forum.core.model.UserThreadView
import androidx.compose.runtime.saveable.rememberSaveable
import net.ycoo.forum.ui.ThreadImageRow
import androidx.compose.material.icons.filled.StarBorder

/** 用户帖子（按作者搜索）分页 */
class UserPostsVm(private val discovery: DiscoveryRepository) : ViewModel() {
    var uid = ""; private set
    val list = paged<UserThreadView>({ it.tid.value }) { page ->
        if (uid.isBlank()) return@paged emptyList<UserThreadView>() to false
        val r = discovery.userThreads(uid, page)
        r to r.isNotEmpty()
    }
    fun start(u: String) {
        if (uid == u) return
        uid = u
        if (u.isNotBlank()) list.refresh()
    }
}

/**
 * 资料页数据放在 ViewModel 里：从帖子等二级页返回时页面会重组，
 * 若状态存在 composable 中会被重置成「加载中」并重新请求，出现骨架屏闪烁。
 */
class ProfileVm(private val account: AccountRepository) : ViewModel() {
    var space by mutableStateOf<ProfileView?>(null); private set
    var error by mutableStateOf<String?>(null); private set
    var loading by mutableStateOf(false); private set
    /** 是否已收听；null = 尚未确定 / 站点不支持 */
    var following by mutableStateOf<Boolean?>(null); private set
    private var loadedKey: String? = null

    /** force=true 用于「重试」；否则同一 uid 已有数据就直接复用。 */
    fun load(uid: String, force: Boolean = false) {
        val key = uid.ifBlank { "self" }
        if (!force && loadedKey == key && space != null) return
        if (loadedKey != key) following = null
        loading = true
        error = null
        viewModelScope.launch {
            runCatching { account.profile(uid.ifBlank { null }) }
                .onSuccess { space = it; loadedKey = key }
                .onFailure { error = it.friendly() }
            if (uid.isNotBlank()) {
                following = runCatching { account.isFollowing(uid) }.getOrNull()
            }
            loading = false
        }
    }

    /** 关注/取关后重新确认状态，并同步粉丝数。 */
    fun refreshFollowing(uid: String) {
        viewModelScope.launch {
            val now = runCatching { account.isFollowing(uid) }.getOrNull() ?: return@launch
            val was = following
            following = now
            if (was != null && was != now) {
                space = space?.let { s ->
                    s.copy(followers = (s.followers + if (now) 1 else -1).coerceAtLeast(0))
                }
            }
        }
    }
}

@Composable
fun ProfileScreen(
    nav: NavController,
    uid: String,
    vm: ProfileVm = androidx.lifecycle.viewmodel.compose.viewModel(key = "profile_$uid") {
        ProfileVm(AppContainer.accountRepository)
    },
    interaction: InteractionRepository = AppContainer.interactionRepository,
) {
    val space = vm.space
    val error = vm.error
    val loading = vm.loading
    var tab by rememberSaveable(uid) { mutableIntStateOf(0) }
    val session by Session.state.collectAsState()
    val extra = LocalYcooExtra.current
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(uid) { vm.load(uid) }

    Scaffold(containerColor = extra.background, snackbarHost = { YcooSnackbarHost(snack) }, topBar = { BackBar(nav, "用户资料") }) { pad ->
        when {
            loading -> Box(Modifier.padding(pad).fillMaxSize()) { SkeletonRows(6) }
            error != null -> ErrorBox(error!!, onRetry = { vm.load(uid, force = true) }, modifier = Modifier.padding(pad))
            space != null -> {
                val s = space!!
                Column(Modifier.padding(pad).fillMaxSize()) {
                    // 资料头卡片
                    AppCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), contentPadding = PaddingValues(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(s.uid.value, 60.dp, s.username)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.username.ifBlank { "用户 ${s.uid.value}" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                val group = stripHtml(s.groupTitle)
                                if (group.isNotEmpty()) Text(group, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                                Text("UID: ${s.uid.value}", style = MaterialTheme.typography.labelSmall, color = extra.faint)
                            }
                        }
                        if (s.bio.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(stripHtml(s.bio), style = MaterialTheme.typography.bodyMedium) }
                        if (session.loggedIn && session.uid != s.uid.value) {
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val followingNow = vm.following == true
                                ActionBtn(
                                    if (followingNow) Icons.Default.Star else Icons.Default.StarBorder,
                                    if (followingNow) "已收听" else "关注",
                                    Modifier.weight(1f),
                                ) {
                                    scope.launch {
                                        val r = interaction.follow(s.uid)
                                        snack.showSnackbar(actionText(r))
                                        vm.refreshFollowing(s.uid.value)
                                    }
                                }
                                ActionBtn(Icons.Default.PersonAdd, "加好友", Modifier.weight(1f)) { scope.launch { snack.showSnackbar(actionText(interaction.addFriend(s.uid))) } }
                                ActionBtn(Icons.Default.Block, "拉黑", Modifier.weight(1f)) { scope.launch { snack.showSnackbar(actionText(interaction.block(s.uid))) } }
                            }
                        }
                    }

                    PillTabs(
                        items = listOf("资料", "帖子", "回复"),
                        selectedIndex = tab,
                        onSelect = { tab = it },
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 6.dp),
                    )

                    if (tab == 0) {
                        Column(Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 12.dp)) {
                            InfoCard("积分", listOf("总积分" to s.credits.toString(), "经验" to s.exp.toString(), "贡献" to s.contribution.toString(), "星币" to s.coins.toString()))
                            Spacer(Modifier.height(8.dp))
                            InfoCard("统计", buildList {
                                add("发帖数" to s.posts.toString()); add("主题数" to s.threads.toString()); add("精华帖" to s.digests.toString())
                                add("在线时长" to "${s.onlineTime} 小时"); if (s.regDateText.isNotBlank()) add("注册时间" to s.regDateText)
                                add("粉丝" to s.followers.toString()); add("关注" to s.following.toString())
                            })
                            Spacer(Modifier.height(16.dp))
                        }
                    } else if (tab == 1) {
                        val vm: UserPostsVm = androidx.lifecycle.viewmodel.compose.viewModel(key = "up${s.uid.value}") { UserPostsVm(AppContainer.discoveryRepository) }
                        LaunchedEffect(s.uid) { vm.start(s.uid.value) }
                        UserPosts(nav, vm, Modifier.weight(1f))
                    } else {
                        val rvm: UserRepliesVm = androidx.lifecycle.viewmodel.compose.viewModel(key = "ur${s.uid.value}") { UserRepliesVm(AppContainer.discoveryRepository) }
                        LaunchedEffect(s.uid) { rvm.start(s.uid.value) }
                        UserReplies(nav, rvm, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}


class UserRepliesVm(private val discovery: DiscoveryRepository) : ViewModel() {
    var uid = ""; private set
    val list = paged<UserReplyView>({ it.tid.value + it.time + it.title }) { page ->
        val r = discovery.userReplies(uid, page)
        r to r.isNotEmpty()
    }
    fun start(u: String) { if (uid == u) return; uid = u; list.refresh() }
}

@Composable
private fun ActionBtn(icon: androidx.compose.ui.graphics.vector.ImageVector, label: String, modifier: Modifier = Modifier, onClick: () -> Unit) {
    OutlinedButton(
        onClick = onClick,
        modifier = modifier,
        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 6.dp),
    ) {
        androidx.compose.material3.Icon(icon, null, Modifier.size(15.dp))
        Spacer(Modifier.width(3.dp))
        Text(label, style = MaterialTheme.typography.labelMedium, maxLines = 1)
    }
}

@Composable
private fun InfoCard(title: String, rows: List<Pair<String, String>>) {
    AppCard(Modifier.fillMaxWidth()) {
        Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary)
        Spacer(Modifier.height(8.dp))
        rows.forEachIndexed { i, (label, value) ->
            if (i > 0) HorizontalDivider(color = LocalYcooExtra.current.hairline, modifier = Modifier.padding(vertical = 8.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                Text(label, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text(value.ifBlank { "—" }, style = MaterialTheme.typography.bodyMedium, fontWeight = FontWeight.Medium)
            }
        }
    }
}

@Composable
private fun UserPosts(nav: NavController, vm: UserPostsVm, modifier: Modifier = Modifier) {
    val p = vm.list
    val state = rememberLazyListState()
    state.OnNearEnd { p.loadMore() }
    when {
        !p.loadedOnce -> Box(modifier) { SkeletonThreadList(3, showImages = false) }
        p.firstError != null && p.items.isEmpty() -> ErrorBox(p.firstError!!, onRetry = { p.refresh() }, modifier = modifier)
        p.items.isEmpty() -> EmptyBox("还没有发表过帖子", modifier)
        else -> LazyColumn(state = state, modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(p.items, key = { it.tid.value }) { h ->
                UserContentCard(
                    title = h.title,
                    summary = h.summary,
                    meta = listOf(h.forum, h.time).filter { it.isNotBlank() }.joinToString(" · "),
                    images = h.images,
                    onClick = { nav.navigate(Routes.thread(h.tid.value)) },
                )
            }
            item { net.ycoo.forum.ui.ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
        }
    }
}

@Composable
private fun UserReplies(nav: NavController, vm: UserRepliesVm, modifier: Modifier = Modifier) {
    val p = vm.list
    val state = rememberLazyListState()
    state.OnNearEnd { p.loadMore() }
    when {
        !p.loadedOnce -> Box(modifier) { SkeletonThreadList(3, showImages = false) }
        p.firstError != null && p.items.isEmpty() -> ErrorBox(p.firstError!!, onRetry = { p.refresh() }, modifier = modifier)
        p.items.isEmpty() -> EmptyBox("还没有回复过帖子", modifier)
        else -> LazyColumn(state = state, modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(p.items, key = { it.tid.value + it.time + it.title }) { r ->
                UserContentCard(
                    title = r.title,
                    summary = r.summary,
                    meta = r.time,
                    images = r.images,
                    onClick = { nav.navigate(Routes.thread(r.tid.value)) },
                )
            }
            item { net.ycoo.forum.ui.ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
        }
    }
}

/** 互动结果 → 提示文案（唯一允许把 ActionResult 转成文案的地方之一）。 */
private fun actionText(r: ActionResult): String = when (r) {
    is ActionResult.Done -> r.message.ifBlank { "已提交" }
    is ActionResult.AlreadyDone -> r.message
    is ActionResult.NotAvailable -> r.message
}

/**
 * 空间「帖子 / 回复」卡片：对齐首页信息流样式（标题 → 摘要 → 图片 → 元信息）。
 * 已经在对方空间里，所以不再重复显示作者。
 */
@Composable
private fun UserContentCard(
    title: String,
    summary: String,
    meta: String,
    images: List<String>,
    onClick: () -> Unit,
) {
    val extra = LocalYcooExtra.current
    AppCard(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        onClick = onClick,
    ) {
        Text(
            title.ifBlank { "(无标题)" },
            style = MaterialTheme.typography.titleSmall,
            fontWeight = FontWeight.Medium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        if (summary.isNotBlank()) {
            Spacer(Modifier.height(5.dp))
            Text(
                summary,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 2,
                overflow = TextOverflow.Ellipsis,
            )
        }
        if (images.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            ThreadImageRow(images)
        }
        if (meta.isNotBlank()) {
            Spacer(Modifier.height(8.dp))
            Text(meta, style = MaterialTheme.typography.labelSmall, color = extra.faint)
        }
    }
}
