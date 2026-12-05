@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.ui.text.font.FontWeight
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.components.SectionHeader
import net.ycoo.forum.ui.components.TagChip
import net.ycoo.forum.ui.theme.LocalYcooExtra
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import coil.compose.AsyncImage
import kotlinx.coroutines.launch
import net.ycoo.forum.core.model.ForumIndexView
import net.ycoo.forum.core.model.ForumSummary
import net.ycoo.forum.core.result.AppResult
import net.ycoo.forum.core.result.appRun
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.content.ForumRepository
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.Load
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.countText
import net.ycoo.forum.ui.components.SkeletonRows

class ForumsVm(private val repo: ForumRepository) : ViewModel() {
    var state by mutableStateOf<Load<ForumIndexView>>(Load.Loading); private set
    var refreshing by mutableStateOf(false); private set
    init { load() }
    fun load(pull: Boolean = false) {
        if (pull) refreshing = true else state = Load.Loading
        viewModelScope.launch {
            when (val r = appRun { repo.index() }) {
                is AppResult.Ok -> state = Load.Ok(r.value)
                is AppResult.Err -> if (!pull || state !is Load.Ok) state = Load.Err(r.error.userMessage)
            }
            refreshing = false
        }
    }
}

@Composable
fun ForumsScreen(
    nav: NavController,
    vm: ForumsVm = viewModel { ForumsVm(AppContainer.forumRepository) },
) {
    val extra = LocalYcooExtra.current
    Scaffold(
        containerColor = extra.background,
        topBar = {
            TopAppBar(
                title = { Text("社区", fontWeight = FontWeight.Bold) },
                actions = { IconButton(onClick = { nav.navigate(Routes.search()) }) { Icon(Icons.Default.Search, "搜索") } },
            )
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (val s = vm.state) {
                Load.Loading -> SkeletonRows(9, leadingCircle = false)
                is Load.Err -> ErrorBox(s.message, onRetry = { vm.load() })
                is Load.Ok -> PullToRefreshBox(isRefreshing = vm.refreshing, onRefresh = { vm.load(true) }) {
                    LazyColumn(
                        Modifier.fillMaxSize().background(extra.background),
                        contentPadding = PaddingValues(bottom = 16.dp),
                    ) {
                        for (cat in s.data.categories) {
                            item(key = "c" + cat.fid.value) {
                                SectionHeader(
                                    cat.name,
                                    modifier = Modifier.padding(start = 12.dp, end = 12.dp, top = 18.dp, bottom = 4.dp),
                                )
                            }
                            items(cat.forums, key = { "f" + it.fid.value }) { f ->
                                ForumRow(f) { nav.navigate(Routes.forum(f.fid.value, f.name)) }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ForumRow(f: ForumSummary, onClick: () -> Unit) {
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
        onClick = onClick,
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (f.iconUrl != null) AsyncImage(f.iconUrl, null, Modifier.size(42.dp).clip(RoundedCornerShape(12.dp)))
            else Surface(Modifier.size(42.dp), shape = RoundedCornerShape(12.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                Box(contentAlignment = Alignment.Center) { Text(f.name.take(1), color = MaterialTheme.colorScheme.onPrimaryContainer, fontWeight = FontWeight.Bold) }
            }
            Spacer(Modifier.width(12.dp))
            Column(Modifier.weight(1f)) {
                Text(f.name, style = MaterialTheme.typography.titleMedium)
                Text(
                    "主题 ${countText(f.threads.toString())} · 帖数 ${countText(f.posts.toString())}",
                    style = MaterialTheme.typography.labelSmall,
                    color = LocalYcooExtra.current.faint,
                )
            }
            if (f.todayPosts > 0) TagChip("今日 ${f.todayPosts}")
        }
    }
}
