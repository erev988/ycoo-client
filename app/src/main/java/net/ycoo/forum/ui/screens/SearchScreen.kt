@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import net.ycoo.forum.ui.theme.LocalYcooExtra
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.components.YcooTextField
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.navigation.NavController
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import net.ycoo.forum.core.model.SearchHitView
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.discovery.DiscoveryRepository
import net.ycoo.forum.ui.EmptyBox
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.ListFooter
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.OnNearEnd
import net.ycoo.forum.ui.Placeholder
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.components.SkeletonThreadList

/** xunsearch 搜索：结果分页（去重按 tid+pid） */
class SearchVm(private val repo: DiscoveryRepository) : ViewModel() {
    var total by mutableStateOf(""); private set
    var query by mutableStateOf(""); private set
    val hits = androidx.compose.runtime.mutableStateListOf<SearchHitView>()
    var loading by mutableStateOf(false); private set
    var end by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var searched by mutableStateOf(false); private set
    private val seen = HashSet<String>()
    private var page = 0
    private var job: Job? = null

    fun search(q: String) {
        if (q.isBlank()) return
        job?.cancel()
        query = q; hits.clear(); seen.clear(); page = 0; end = false; error = null; searched = true; loading = true
        job = viewModelScope.launch {
            runCatching { repo.search(q, 1) }.onSuccess { r ->
                total = r.total
                r.hits.forEach { if (seen.add(it.tid.value + "_" + it.pid.value)) hits += it }
                page = 1; end = r.hits.isEmpty()
            }.onFailure { error = it.friendly() }
            loading = false
        }
    }

    fun loadMore() {
        if (loading || end || page == 0) return
        loading = true
        job = viewModelScope.launch {
            runCatching { repo.search(query, page + 1) }.onSuccess { r ->
                var added = 0
                r.hits.forEach { if (seen.add(it.tid.value + "_" + it.pid.value)) { hits += it; added++ } }
                page++
                if (added == 0 || r.hits.isEmpty()) end = true
            }.onFailure { error = it.friendly() }
            loading = false
        }
    }
}

@Composable
fun SearchScreen(nav: NavController, vm: SearchVm = androidx.lifecycle.viewmodel.compose.viewModel { SearchVm(AppContainer.discoveryRepository) }) {
    var text by rememberSaveable { mutableStateOf("") }
    val kb = LocalSoftwareKeyboardController.current
    var auto by rememberSaveable { mutableStateOf(false) }
    val extra = LocalYcooExtra.current

    Scaffold(
        topBar = {
            TopAppBar(
                navigationIcon = { IconButton(onClick = { nav.popBackStack() }) { Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回") } },
                title = {
                    YcooTextField(
                        value = text, onValueChange = { text = it }, singleLine = true,
                        placeholder = "搜索帖子",
                        modifier = Modifier.fillMaxWidth().padding(end = 4.dp),
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                        keyboardActions = KeyboardActions(onSearch = { kb?.hide(); vm.search(text) }),
                    )
                },
                actions = {
                    IconButton(onClick = { kb?.hide(); vm.search(text) }) { Icon(Icons.Default.Search, "搜索") }
                },
            )
        },
    ) { pad ->
        LazyColumn(Modifier.padding(pad).fillMaxSize(), state = rememberLazyListState().also { it.OnNearEnd { vm.loadMore() } }) {
            if (vm.searched && vm.total.isNotEmpty()) item { Text("约 ${vm.total} 条结果", Modifier.padding(16.dp, 8.dp), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
            when {
                vm.loading && vm.hits.isEmpty() -> item { SkeletonThreadList(3, showImages = false) }
                vm.error != null && vm.hits.isEmpty() -> item { ErrorBox(vm.error!!, onRetry = { vm.search(text) }) }
                !vm.searched -> item { Placeholder("输入关键词搜索帖子", Modifier.fillMaxWidth().height(240.dp)) }
                vm.hits.isEmpty() -> item { EmptyBox("没有找到相关帖子") }
                else -> {
                    items(vm.hits, key = { it.tid.value + "_" + it.pid.value }) { h ->
                        AppCard(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                            onClick = { nav.navigate(Routes.thread(h.tid.value)) },
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (h.forum.isNotBlank()) {
                                    Text(h.forum, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                                    Spacer(Modifier.width(8.dp))
                                }
                                if (h.author.isNotBlank()) {
                                    Text(h.author, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                                    Spacer(Modifier.width(8.dp))
                                }
                                Spacer(Modifier.weight(1f))
                                if (h.date.isNotBlank()) Text(h.date, style = MaterialTheme.typography.labelSmall, color = extra.faint, maxLines = 1)
                            }
                            Spacer(Modifier.height(6.dp))
                            Text(h.title.ifBlank { "(无标题)" }, style = MaterialTheme.typography.titleMedium, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            if (h.summary.isNotBlank()) {
                                Spacer(Modifier.height(5.dp))
                                Text(h.summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
                            }
                        }
                    }
                    item { ListFooter(vm.loading, vm.end, null) { vm.loadMore() } }
                }
            }
        }
    }
}
