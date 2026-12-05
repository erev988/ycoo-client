@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.outlined.RadioButtonUnchecked
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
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
import net.ycoo.forum.core.model.CategoryView
import net.ycoo.forum.core.model.FeedSource
import net.ycoo.forum.core.result.AppResult
import net.ycoo.forum.core.result.appRun
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.content.ForumRepository
import net.ycoo.forum.domain.discovery.FeedPreference
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.theme.LocalYcooExtra
import net.ycoo.forum.ui.components.SkeletonRows

/**
 * 首页信息源选择：勾选想要的版块作为「最新」的信息来源。
 * 不勾任何版块 = 全站新帖（默认）。
 */
class FeedSourceVm(
    private val forums: ForumRepository,
    private val pref: FeedPreference,
) : ViewModel() {
    var categories by mutableStateOf<List<CategoryView>>(emptyList()); private set
    var selected by mutableStateOf(pref.selected.value.map { it.fid }.toSet()); private set
    var loading by mutableStateOf(true); private set
    var error by mutableStateOf<String?>(null); private set

    private var loaded = false

    fun load() {
        if (loaded) return
        loaded = true
        viewModelScope.launch {
            when (val r = appRun { forums.index() }) {
                is AppResult.Ok -> categories = r.value.categories
                is AppResult.Err -> error = r.error.userMessage
            }
            loading = false
        }
    }

    fun toggle(fid: String) {
        selected = if (fid in selected) selected - fid else selected + fid
    }

    fun clearAll() { selected = emptySet() }

    fun retry() { error = null; loaded = false; loading = true; load() }

    fun save(onDone: () -> Unit) {
        val all = categories.flatMap { it.forums }
        val picked = all.filter { it.fid.value in selected }
            .map { FeedSource(it.fid.value, it.name) }
        pref.setSelected(picked)
        onDone()
    }
}

@Composable
fun FeedSourceScreen(
    nav: NavController,
    vm: FeedSourceVm = viewModel { FeedSourceVm(AppContainer.forumRepository, AppContainer.feedPreference) },
) {
    LaunchedEffect(Unit) { vm.load() }
    val extra = LocalYcooExtra.current
    val scope = rememberCoroutineScope()

    Scaffold(
        containerColor = extra.background,
        topBar = {
            BackBar(nav, "首页信息源") {
                if (vm.selected.isNotEmpty()) TextButton(onClick = { vm.clearAll() }) { Text("全站") }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(extra.background)) {
            when {
                vm.loading -> SkeletonRows(8, leadingCircle = false)
                vm.error != null -> ErrorBox(vm.error!!, onRetry = { vm.retry() })
                else -> Column(Modifier.fillMaxSize()) {
                    Text(
                        if (vm.selected.isEmpty()) "当前：全站新帖。勾选版块后只看这些版块。"
                        else "已选 ${vm.selected.size} 个版块",
                        style = MaterialTheme.typography.labelMedium,
                        color = extra.faint,
                        modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp),
                    )
                    LazyColumn(
                        modifier = Modifier.weight(1f),
                        contentPadding = PaddingValues(bottom = 12.dp),
                    ) {
                        for (cat in vm.categories) {
                            item(key = "c" + cat.fid.value) {
                                Text(
                                    cat.name,
                                    style = MaterialTheme.typography.labelLarge,
                                    fontWeight = FontWeight.Bold,
                                    color = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.padding(start = 16.dp, end = 16.dp, top = 14.dp, bottom = 4.dp),
                                )
                            }
                            items(cat.forums, key = { "f" + it.fid.value }) { f ->
                                FeedSourceRow(
                                    name = f.name,
                                    checked = f.fid.value in vm.selected,
                                    onToggle = { vm.toggle(f.fid.value) },
                                )
                            }
                        }
                    }
                    Row(
                        Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 12.dp),
                        horizontalArrangement = Arrangement.End,
                    ) {
                        Button(onClick = { vm.save { nav.popBackStack() } }) { Text("保存") }
                    }
                }
            }
        }
    }
}

@Composable
private fun FeedSourceRow(name: String, checked: Boolean, onToggle: () -> Unit) {
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 3.dp),
        onClick = onToggle,
        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 2.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
            Checkbox(checked = checked, onCheckedChange = { onToggle() })
            Spacer(Modifier.height(0.dp))
            Text(name, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.padding(start = 4.dp))
        }
    }
}
