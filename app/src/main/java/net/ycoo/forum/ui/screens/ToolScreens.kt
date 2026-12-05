@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import net.ycoo.forum.di.AppContainer
import android.content.Intent
import android.net.Uri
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Description
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import net.ycoo.forum.data.Files
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.EmptyBox
import net.ycoo.forum.ui.Routes
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.components.YcooTextField
import net.ycoo.forum.ui.theme.LocalYcooExtra
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val timeFmt = SimpleDateFormat("MM-dd HH:mm", Locale.getDefault())
private fun fmtTime(ms: Long): String = if (ms <= 0) "" else timeFmt.format(Date(ms))

/** 工具页分发：history / downloads / blocklist */
@Composable
fun ToolScreen(nav: NavController, kind: String) {
    when (kind) {
        "history" -> HistoryScreen(nav)
        "downloads" -> DownloadsScreen(nav)
        "blocklist" -> BlocklistScreen(nav)
    }
}

@Composable
fun HistoryScreen(nav: NavController) {
    val extra = LocalYcooExtra.current
    val history = AppContainer.historyStore
    var items by remember { mutableStateOf(history.list()) }
    Scaffold(
        containerColor = extra.background,
        topBar = {
            BackBar(nav, "浏览历史") {
                if (items.isNotEmpty()) TextButton(onClick = { history.clear(); items = history.list() }) { Text("清空") }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(extra.background)) {
            if (items.isEmpty()) {
                EmptyBox("还没有浏览记录")
            } else {
                LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(items, key = { it.tid }) { it ->
                        AppCard(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                            onClick = { nav.navigate(Routes.thread(it.tid)) },
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Column(Modifier.weight(1f)) {
                                    Text(
                                        it.title.ifBlank { "帖子 ${it.tid}" },
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 2, overflow = TextOverflow.Ellipsis,
                                    )
                                    Spacer(Modifier.height(3.dp))
                                    Text(fmtTime(it.time), style = MaterialTheme.typography.labelSmall, color = extra.faint)
                                }
                                IconButton(onClick = { history.remove(it.tid); items = history.list() }) {
                                    Icon(Icons.Default.DeleteOutline, "删除", tint = extra.faint)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

@Composable
fun DownloadsScreen(nav: NavController) {
    val ctx = LocalContext.current
    val extra = LocalYcooExtra.current
    val downloads = AppContainer.downloadRepository
    var items by remember { mutableStateOf(downloads.list()) }
    Scaffold(
        containerColor = extra.background,
        topBar = {
            BackBar(nav, "下载文件") {
                if (items.isNotEmpty()) TextButton(onClick = { downloads.clear(); items = downloads.list() }) { Text("清空") }
            }
        },
    ) { pad ->
        Box(Modifier.padding(pad).fillMaxSize().background(extra.background)) {
            if (items.isEmpty()) {
                EmptyBox("这里还没有文件。帖子附件保存、图片下载后会出现在这里。")
            } else {
                LazyColumn(contentPadding = PaddingValues(vertical = 8.dp)) {
                    items(items, key = { it.uri }) { it ->
                        AppCard(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp), contentPadding = PaddingValues(0.dp)) {
                            Row(
                                Modifier.fillMaxWidth().clickable {
                                    runCatching {
                                        val intent = Intent(Intent.ACTION_VIEW).apply {
                                            setDataAndType(Uri.parse(it.uri), Files.mimeOf(it.name))
                                            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_ACTIVITY_NEW_TASK)
                                        }
                                        ctx.startActivity(intent)
                                    }
                                }.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Icon(
                                    if (it.kind == "image") Icons.Default.Image else Icons.Default.Description,
                                    null, tint = MaterialTheme.colorScheme.primary,
                                )
                                Spacer(Modifier.width(12.dp))
                                Column(Modifier.weight(1f)) {
                                    Text(it.name, style = MaterialTheme.typography.bodyLarge, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Spacer(Modifier.height(3.dp))
                                    Text(
                                        "${fmtSize(it.size)} · ${fmtTime(it.time)}",
                                        style = MaterialTheme.typography.labelSmall, color = extra.faint,
                                    )
                                }
                                IconButton(onClick = { downloads.remove(it.uri); items = downloads.list() }) {
                                    Icon(Icons.Default.DeleteOutline, "移除记录", tint = extra.faint)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}

private fun fmtSize(n: Long): String = when {
    n >= 1024 * 1024 -> "%.1f MB".format(n / 1024.0 / 1024.0)
    n >= 1024 -> "%.0f KB".format(n / 1024.0)
    else -> "$n B"
}

@Composable
fun BlocklistScreen(nav: NavController) {
    val extra = LocalYcooExtra.current
    val blocklist = AppContainer.blocklistRepository
    var kws by remember { mutableStateOf(blocklist.keywords()) }
    var text by remember { mutableStateOf("") }
    fun add() {
        if (text.isNotBlank()) { blocklist.add(text); text = ""; kws = blocklist.keywords() }
    }
    Scaffold(containerColor = extra.background, topBar = { BackBar(nav, "关键词屏蔽") }) { pad ->
        Column(Modifier.padding(pad).fillMaxSize().background(extra.background)) {
            Row(Modifier.fillMaxWidth().padding(16.dp), verticalAlignment = Alignment.CenterVertically) {
                Box(Modifier.weight(1f)) {
                    YcooTextField(
                        value = text, onValueChange = { text = it }, singleLine = true,
                        placeholder = "输入要屏蔽的关键词",
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                        keyboardActions = KeyboardActions(onDone = { add() }),
                        modifier = Modifier.fillMaxWidth(),
                    )
                }
                Spacer(Modifier.width(8.dp))
                IconButton(onClick = { add() }, enabled = text.isNotBlank()) {
                    Icon(Icons.Default.Add, "添加", tint = MaterialTheme.colorScheme.primary)
                }
            }
            Text(
                "含这些关键词的帖子标题 / 摘要 / 回复会在列表中隐藏。",
                style = MaterialTheme.typography.labelSmall, color = extra.faint,
                modifier = Modifier.padding(horizontal = 16.dp),
            )
            Spacer(Modifier.height(8.dp))
            if (kws.isEmpty()) {
                Box(Modifier.fillMaxWidth().padding(top = 40.dp), contentAlignment = Alignment.Center) {
                    Text("尚未设置屏蔽词", color = extra.faint)
                }
            } else {
                LazyColumn(contentPadding = PaddingValues(vertical = 6.dp)) {
                    items(kws, key = { it }) { kw ->
                        AppCard(
                            Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 4.dp),
                            contentPadding = PaddingValues(horizontal = 14.dp, vertical = 10.dp),
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                Text(kw, style = MaterialTheme.typography.bodyLarge, modifier = Modifier.weight(1f))
                                IconButton(onClick = { blocklist.remove(kw); kws = blocklist.keywords() }) {
                                    Icon(Icons.Default.DeleteOutline, "删除", tint = MaterialTheme.colorScheme.error)
                                }
                            }
                        }
                    }
                    item { Spacer(Modifier.height(16.dp)) }
                }
            }
        }
    }
}
