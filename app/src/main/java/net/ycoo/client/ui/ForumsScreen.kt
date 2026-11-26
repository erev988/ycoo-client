@file:OptIn(ExperimentalMaterial3Api::class)
package net.ycoo.client.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.item
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.*
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil3.compose.AsyncImage
import kotlinx.coroutines.launch
import net.ycoo.client.data.Forum
import net.ycoo.client.data.ForumIndex
import net.ycoo.client.data.Repo
import net.ycoo.client.data.toIntSafe

class ForumsVm : ViewModel() {
    var state by mutableStateOf<Load<ForumIndex>>(Load.Loading); private set
    var refreshing by mutableStateOf(false); private set
    init { load() }
    fun load(pull: Boolean = false) {
        if (pull) refreshing = true else state = Load.Loading
        viewModelScope.launch {
            val r = runCatching { Repo.forumIndex() }
            r.onSuccess { state = Load.Ok(it) }.onFailure { if (!pull || state !is Load.Ok) state = Load.Err(it.friendly()) }
            refreshing = false
        }
    }
}

@Composable
fun ForumsScreen(nav: NavController, vm: ForumsVm = viewModel()) {
    Scaffold(topBar = {
        TopAppBar(title = { Text("社区") }, actions = {
            IconButton(onClick = { nav.navigate(Routes.search()) }) { Icon(Icons.Default.Search, "搜索") }
        })
    }) { pad ->
        Box(Modifier.padding(pad)) {
            when (val s = vm.state) {
                Load.Loading -> LoadingBox()
                is Load.Err -> ErrorBox(s.message, onRetry = { vm.load() })
                is Load.Ok -> PullToRefreshBox(isRefreshing = vm.refreshing, onRefresh = { vm.load(true) }) {
                    LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(bottom = 16.dp)) {
                        for (cat in s.data.categories) {
                            item(key = "c" + cat.fid) {
                                Text(cat.name, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 16.dp, top = 20.dp, bottom = 6.dp))
                            }
                            val forums = cat.forums.mapNotNull { s.data.forums[it] }
                            items(forums, key = { "f" + it.fid }) { f -> ForumRow(f) { nav.navigate(Routes.forum(f.fid)) } }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ForumRow(f: Forum, onClick: () -> Unit) {
    Row(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 10.dp), verticalAlignment = Alignment.CenterVertically) {
        if (f.icon.isNotEmpty()) AsyncImage(f.icon, null, Modifier.size(40.dp).clip(RoundedCornerShape(8.dp)))
        else Surface(Modifier.size(40.dp), shape = RoundedCornerShape(8.dp), color = MaterialTheme.colorScheme.primaryContainer) {
            Box(contentAlignment = Alignment.Center) { Text(f.name.take(1)) }
        }
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(f.name, style = MaterialTheme.typography.titleMedium)
            Text("主题 ${countText(f.threads)} · 帖数 ${countText(f.posts)}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        val today = f.todayposts.toIntSafe()
        if (today > 0) Badge(containerColor = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer) { Text("今日 $today") }
    }
}
