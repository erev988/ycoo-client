@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.material3.Button
import androidx.compose.material3.Card
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.ListItem
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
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
import net.ycoo.forum.core.model.RankUserView
import net.ycoo.forum.core.model.SignInfoView
import net.ycoo.forum.core.model.SignRankView
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.wellbeing.SignRepository
import net.ycoo.forum.ui.Avatar
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.EmptyBox
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.Load
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.components.SkeletonRows
import net.ycoo.forum.ui.components.YcooSnackbarHost

class SignVm(private val sign: SignRepository) : ViewModel() {
    var info by mutableStateOf<SignInfoView?>(null); private set
    var op by mutableStateOf("today"); private set
    var rank by mutableStateOf<Load<List<SignRankView>>>(Load.Loading); private set
    var signing by mutableStateOf(false); private set
    var toast by mutableStateOf<String?>(null)

    fun load() {
        viewModelScope.launch { runCatching { info = sign.info() }.onFailure { toast = it.friendly() } }
        loadRank(op)
    }
    fun loadRank(o: String) {
        op = o; rank = Load.Loading
        viewModelScope.launch { rank = runCatching { sign.rank(o) }.fold({ Load.Ok(it) }, { Load.Err(it.friendly()) }) }
    }
    fun doSign() {
        if (signing) return; signing = true
        viewModelScope.launch {
            toast = runCatching { sign.sign() }.getOrElse { it.friendly() }
            runCatching { info = sign.info() }
            signing = false
        }
    }
}

@Composable
fun SignScreen(nav: NavController, vm: SignVm = viewModel { SignVm(AppContainer.signRepository) }) {
    LaunchedEffect(Unit) { vm.load() }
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
    Scaffold(snackbarHost = { YcooSnackbarHost(snack) }, topBar = { BackBar(nav, "签到") }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize()) {
            val s = vm.info
            Card(Modifier.fillMaxWidth().padding(16.dp)) {
                Row(Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    Column(Modifier.weight(1f)) {
                        Text(if (s?.signed == true) "今日已签到" else "今天还没签到", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.SemiBold)
                        if (s != null) {
                            val parts = listOfNotNull(
                                s.level.ifEmpty { null },
                                s.rank.ifEmpty { null }?.let { "今日排名 $it" },
                                s.continuous.ifEmpty { null }?.let { "连续 $it 天" },
                                s.total.ifEmpty { null }?.let { "累计 $it 天" },
                            )
                            if (parts.isNotEmpty()) Text(parts.joinToString(" · "), style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                    }
                    if (s?.signed == true) {
                        Text("已签到", style = MaterialTheme.typography.labelLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    } else {
                        Button(onClick = { vm.doSign() }, enabled = !vm.signing) { Text(if (vm.signing) "签到中…" else "签到") }
                    }
                }
            }
            Row(Modifier.padding(horizontal = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                for ((k, label) in listOf("today" to "今日", "month" to "本月", "zong" to "总排行")) {
                    FilterChip(selected = vm.op == k, onClick = { vm.loadRank(k) }, label = { Text(label) })
                }
            }
            when (val r = vm.rank) {
                Load.Loading -> SkeletonRows(8, leadingCircle = false)
                is Load.Err -> ErrorBox(r.message, onRetry = { vm.loadRank(vm.op) })
                is Load.Ok -> if (r.data.isEmpty()) EmptyBox("暂无数据") else LazyColumn {
                    itemsIndexed(r.data) { i, row ->
                        ListItem(
                            leadingContent = { Text("${i + 1}", Modifier.width(28.dp), fontWeight = FontWeight.Bold) },
                            headlineContent = { Text(row.user) },
                            supportingContent = { if (row.detail.isNotEmpty()) Text(row.detail) },
                            trailingContent = { Text(row.time, style = MaterialTheme.typography.labelSmall) },
                        )
                    }
                }
            }
        }
    }
}

class RankVm(private val sign: SignRepository) : ViewModel() {
    var state by mutableStateOf<Load<List<RankUserView>>>(Load.Loading); private set
    init { load() }
    fun load() {
        state = Load.Loading
        viewModelScope.launch { state = runCatching { sign.creditRank() }.fold({ Load.Ok(it) }, { Load.Err(it.friendly()) }) }
    }
}

@Composable
fun RankScreen(nav: NavController, vm: RankVm = viewModel { RankVm(AppContainer.signRepository) }) {
    Scaffold(topBar = { BackBar(nav, "积分排行") }) { pad ->
        Box(Modifier.padding(pad)) {
            when (val s = vm.state) {
                Load.Loading -> SkeletonRows(8, leadingCircle = false)
                is Load.Err -> ErrorBox(s.message, onRetry = { vm.load() })
                is Load.Ok -> if (s.data.isEmpty()) EmptyBox("暂无数据") else LazyColumn {
                    itemsIndexed(s.data, key = { _, u -> u.uid.value }) { i, u ->
                        ListItem(
                            leadingContent = { Row(verticalAlignment = Alignment.CenterVertically) { Text("${i + 1}", Modifier.width(28.dp), fontWeight = FontWeight.Bold); Avatar(u.uid.value, 36.dp) } },
                            headlineContent = { Text(u.name) },
                            trailingContent = { Text(u.value) },
                            modifier = Modifier.clickable { nav.navigate(Routes.user(u.uid.value)) },
                        )
                    }
                }
            }
        }
    }
}
