@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import net.ycoo.forum.data.UserReply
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
import net.ycoo.forum.data.Repo
import net.ycoo.forum.data.SearchHit
import net.ycoo.forum.data.Session
import net.ycoo.forum.data.Space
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

/** 用户帖子（按作者搜索）分页 */
class UserPostsVm : ViewModel() {
    var query by mutableStateOf(""); private set
    val list = paged<SearchHit>({ it.tid + "_" + it.pid }) { page ->
        if (query.isBlank()) return@paged emptyList<SearchHit>() to false
        val r = Repo.search(query, page, "user")
        r.hits to r.hits.isNotEmpty()
    }
    fun start(username: String) {
        if (query == username) return
        query = username
        if (username.isNotBlank()) list.refresh()
    }
}

@Composable
fun ProfileScreen(nav: NavController, uid: String) {
    var space by remember(uid) { mutableStateOf<Space?>(null) }
    var error by remember(uid) { mutableStateOf<String?>(null) }
    var loading by remember(uid) { mutableStateOf(true) }
    var reload by remember { mutableStateOf(0) }
    var tab by remember { mutableIntStateOf(0) }
    val session by Session.state.collectAsState()
    val extra = LocalYcooExtra.current
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()

    LaunchedEffect(uid, reload) {
        loading = true; error = null
        runCatching { Repo.profile(uid.ifBlank { null }) }
            .onSuccess { space = it }
            .onFailure { error = it.friendly() }
        loading = false
    }

    Scaffold(containerColor = extra.background, snackbarHost = { SnackbarHost(snack) }, topBar = { BackBar(nav, "用户资料") }) { pad ->
        when {
            loading -> LoadingBox(Modifier.padding(pad))
            error != null -> ErrorBox(error!!, onRetry = { reload++ }, modifier = Modifier.padding(pad))
            space != null -> {
                val s = space!!
                Column(Modifier.padding(pad).fillMaxSize()) {
                    // 资料头卡片
                    AppCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), contentPadding = PaddingValues(16.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Avatar(s.uid, 60.dp, s.username)
                            Spacer(Modifier.width(16.dp))
                            Column(Modifier.weight(1f)) {
                                Text(s.username.ifBlank { "用户 ${s.uid}" }, style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                                val group = stripHtml(s.group?.grouptitle.orEmpty())
                                if (group.isNotEmpty()) Text(group, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.bodyMedium)
                                Text("UID: ${s.uid}", style = MaterialTheme.typography.labelSmall, color = extra.faint)
                            }
                        }
                        if (s.bio.isNotBlank()) { Spacer(Modifier.height(8.dp)); Text(stripHtml(s.bio), style = MaterialTheme.typography.bodyMedium) }
                        if (session.loggedIn && session.uid != s.uid) {
                            Spacer(Modifier.height(12.dp))
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                val spaceUrl = Api.BASE + "home.php?mod=space&uid=${s.uid}&mobile=2"
                                ActionBtn(Icons.Default.Star, "关注", Modifier.weight(1f)) { nav.navigate(Routes.web(spaceUrl, "关注 / 收听")) }
                                ActionBtn(Icons.Default.PersonAdd, "加好友", Modifier.weight(1f)) { nav.navigate(Routes.web(spaceUrl, "加好友")) }
                                ActionBtn(Icons.Default.Block, "拉黑", Modifier.weight(1f)) { nav.navigate(Routes.web(spaceUrl, "拉黑")) }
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
                            InfoCard("积分", listOf("总积分" to s.credits, "经验" to s.extcredits2, "贡献" to s.extcredits3, "星币" to s.extcredits4))
                            Spacer(Modifier.height(8.dp))
                            InfoCard("统计", buildList {
                                add("发帖数" to s.posts); add("主题数" to s.threads); add("精华帖" to s.digestposts)
                                add("在线时长" to "${s.oltime} 小时"); if (s.regdate.isNotBlank()) add("注册时间" to s.regdate)
                                add("粉丝" to s.follower); add("关注" to s.following)
                            })
                            Spacer(Modifier.height(16.dp))
                        }
                    } else if (tab == 1) {
                        val vm: UserPostsVm = androidx.lifecycle.viewmodel.compose.viewModel(key = "up${s.uid}")
                        LaunchedEffect(s.uid) { vm.start(s.username) }
                        UserPosts(nav, vm, Modifier.weight(1f))
                    } else {
                        val rvm: UserRepliesVm = androidx.lifecycle.viewmodel.compose.viewModel(key = "ur${s.uid}")
                        LaunchedEffect(s.uid) { rvm.start(s.uid) }
                        UserReplies(nav, rvm, Modifier.weight(1f))
                    }
                }
            }
        }
    }
}


class UserRepliesVm : ViewModel() {
    var uid = ""; private set
    val list = paged<UserReply>({ it.tid + it.time + it.title }) { page ->
        val r = Repo.userReplies(uid, page)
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
        !p.loadedOnce -> LoadingBox(modifier)
        p.firstError != null && p.items.isEmpty() -> ErrorBox(p.firstError!!, onRetry = { p.refresh() }, modifier = modifier)
        p.items.isEmpty() -> EmptyBox("还没有发表过帖子", modifier)
        else -> LazyColumn(state = state, modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(p.items, key = { it.tid + "_" + it.pid }) { h ->
                AppCard(
                    Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                    onClick = { nav.navigate(Routes.thread(h.tid)) },
                ) {
                    Text(h.title.ifBlank { "(无标题)" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (h.summary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(h.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    Spacer(Modifier.height(4.dp))
                    Text(listOf(h.forum, h.date).filter { it.isNotBlank() }.joinToString(" · "), style = MaterialTheme.typography.labelSmall, color = LocalYcooExtra.current.faint)
                }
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
        !p.loadedOnce -> LoadingBox(modifier)
        p.firstError != null && p.items.isEmpty() -> ErrorBox(p.firstError!!, onRetry = { p.refresh() }, modifier = modifier)
        p.items.isEmpty() -> EmptyBox("还没有回复过帖子", modifier)
        else -> LazyColumn(state = state, modifier = modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
            items(p.items, key = { it.tid + it.time + it.title }) { r ->
                AppCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), onClick = { nav.navigate(Routes.thread(r.tid)) }) {
                    Text(r.title.ifBlank { "(无标题)" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Medium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    if (r.summary.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(r.summary, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                    }
                    if (r.time.isNotBlank()) {
                        Spacer(Modifier.height(4.dp))
                        Text(r.time, style = MaterialTheme.typography.labelSmall, color = LocalYcooExtra.current.faint)
                    }
                }
            }
            item { net.ycoo.forum.ui.ListFooter(p.loading, p.end, p.error) { p.loadMore() } }
        }
    }
}
