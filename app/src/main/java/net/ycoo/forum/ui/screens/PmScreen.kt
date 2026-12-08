@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.navigation.NavController
import kotlinx.coroutines.launch
import net.ycoo.forum.data.Session
import net.ycoo.forum.data.stripHtml
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.EmptyBox
import net.ycoo.forum.ui.ErrorBox
import net.ycoo.forum.ui.Load
import net.ycoo.forum.ui.LoadingBox
import net.ycoo.forum.core.model.MessageView
import net.ycoo.forum.di.AppContainer
import net.ycoo.forum.domain.identity.AccountRepository
import net.ycoo.forum.domain.library.MyContentRepository
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.relTime
import net.ycoo.forum.ui.components.SkeletonRows
import net.ycoo.forum.ui.components.YcooSnackbarHost

class PmVm(
    private val content: MyContentRepository,
    private val account: AccountRepository,
) : ViewModel() {
    var state by mutableStateOf<Load<List<MessageView>>>(Load.Loading); private set
    var sending by mutableStateOf(false); private set
    var toast by mutableStateOf<String?>(null)
    var canSend by mutableStateOf(true); private set

    private var loadedUid: String? = null

    /** 同一会话已加载成功时不重复请求；返回该页不会闪加载态。 */
    fun load(uid: String, force: Boolean = false) {
        if (!force && loadedUid == uid && state is Load.Ok) return
        loadedUid = uid
        if (state !is Load.Ok) state = Load.Loading
        viewModelScope.launch {
            state = runCatching { content.messageThread(uid) }.fold({ Load.Ok(it) }, { Load.Err(it.friendly()) })
            // 发私信权限看 group.allowsendpm（API.md §2.12）
            runCatching { canSend = account.perm().canSendPm }
        }
    }
    fun send(uid: String, text: String, onOk: () -> Unit) {
        if (text.isBlank() || sending) return
        sending = true
        viewModelScope.launch {
            runCatching { content.sendMessage(uid, text.trim()) }.onSuccess { onOk(); load(uid) }.onFailure { toast = it.friendly() }
            sending = false
        }
    }
}

@Composable
fun PmScreen(
    nav: NavController,
    uid: String,
    name: String,
    vm: PmVm = viewModel(key = "pm$uid") {
        PmVm(AppContainer.myContentRepository, AppContainer.accountRepository)
    },
) {
    LaunchedEffect(uid) { vm.load(uid) }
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
    var text by rememberSaveable { mutableStateOf("") }
    Scaffold(
        snackbarHost = { YcooSnackbarHost(snack) },
        topBar = { BackBar(nav, name.ifEmpty { "私信" }) },
        bottomBar = {
            Surface(tonalElevation = 3.dp) {
                if (!vm.canSend) {
                    Text(
                        "当前用户组没有发私信的权限",
                        Modifier.fillMaxWidth().navigationBarsPadding().padding(16.dp),
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else Row(
                    Modifier.fillMaxWidth().navigationBarsPadding().imePadding().padding(8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    OutlinedTextField(text, { text = it }, Modifier.weight(1f), placeholder = { Text("发私信") }, maxLines = 4)
                    IconButton(onClick = { vm.send(uid, text) { text = "" } }, enabled = !vm.sending) {
                        Icon(Icons.AutoMirrored.Filled.Send, "发送")
                    }
                }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad)) {
            when (val s = vm.state) {
                Load.Loading -> SkeletonRows(8)
                is Load.Err -> ErrorBox(s.message, onRetry = { vm.load(uid, force = true) })
                is Load.Ok -> if (s.data.isEmpty()) EmptyBox("还没有消息") else LazyColumn(
                    Modifier.fillMaxSize(), contentPadding = PaddingValues(12.dp), verticalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    itemsIndexed(s.data, key = { i, m -> m.pmid.ifEmpty { "i$i" } }) { _, m ->
                        val mine = m.fromUid.value == session.uid
                        Row(Modifier.fillMaxWidth(), horizontalArrangement = if (mine) Arrangement.End else Arrangement.Start) {
                            Surface(
                                color = if (mine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceVariant,
                                shape = RoundedCornerShape(12.dp), modifier = Modifier.widthIn(max = 300.dp),
                            ) {
                                Column(Modifier.padding(10.dp)) {
                                    Text(stripHtml(m.message))
                                    Text(relTime(m.dateText.toLongOrNull() ?: 0), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}
