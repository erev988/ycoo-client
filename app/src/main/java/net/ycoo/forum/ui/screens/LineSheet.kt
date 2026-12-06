@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Check
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import net.ycoo.forum.data.Api
import net.ycoo.forum.data.MirrorLine
import net.ycoo.forum.data.Mirrors
import net.ycoo.forum.ui.theme.LocalYcooExtra
import androidx.compose.runtime.collectAsState

/**
 * 线路切换面板：列出全部镜像域名，进入时并行探测可用性与延迟，
 * 点选即刻切换（同一后端，登录态保留）。
 */
@Composable
fun LineSwitcherSheet(onDismiss: () -> Unit, onSwitched: (MirrorLine) -> Unit) {
    val extra = LocalYcooExtra.current
    val base by Api.baseFlow.collectAsState()
    var results by remember { mutableStateOf<Map<String, Long?>>(emptyMap()) }
    var probing by remember { mutableStateOf(true) }

    LaunchedEffect(Unit) {
        results = Mirrors.probeAll()
        probing = false
    }

    ModalBottomSheet(onDismissRequest = onDismiss) {
        Column(
            Modifier.fillMaxWidth().padding(start = 20.dp, end = 20.dp, bottom = 28.dp),
        ) {
            Text("切换线路", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
            Spacer(Modifier.height(4.dp))
            Text(
                "全部线路为同一后端，切换后登录状态自动保留。",
                style = MaterialTheme.typography.labelMedium, color = extra.faint,
            )
            Spacer(Modifier.height(14.dp))

            Mirrors.all.forEachIndexed { idx, line ->
                val reached = line.url in results
                val latency = results[line.url]
                val checking = probing && !reached
                val current = line.url.trimEnd('/') == base.trimEnd('/')

                Row(
                    Modifier.fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .clickable {
                            Api.switchBase(line.url)
                            onSwitched(line)
                        }
                        .padding(horizontal = 6.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    // 状态圆点
                    val dotColor = when {
                        checking -> extra.faint
                        latency != null -> MaterialTheme.colorScheme.primary
                        else -> MaterialTheme.colorScheme.error
                    }
                    if (checking) {
                        CircularProgressIndicator(Modifier.size(12.dp), strokeWidth = 2.dp, color = extra.faint)
                    } else {
                        androidx.compose.foundation.layout.Box(
                            Modifier.size(10.dp).clip(CircleShape).background(dotColor),
                        )
                    }
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Text(
                                line.name,
                                style = MaterialTheme.typography.bodyLarge,
                                fontWeight = if (current) FontWeight.Bold else FontWeight.Normal,
                                color = if (current) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurface,
                            )
                            if (current) {
                                Spacer(Modifier.width(8.dp))
                                Text("当前", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            }
                        }
                        Spacer(Modifier.height(2.dp))
                        Text(line.host, style = MaterialTheme.typography.labelSmall, color = extra.faint)
                    }
                    Spacer(Modifier.width(8.dp))
                    when {
                        checking -> Text("检测中", style = MaterialTheme.typography.labelSmall, color = extra.faint)
                        latency != null -> Text("${latency}ms", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.primary)
                        else -> Text("不可用", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                    if (current) {
                        Spacer(Modifier.width(6.dp))
                        Icon(Icons.Default.Check, "当前线路", Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                    }
                }
                if (idx != Mirrors.all.lastIndex) HorizontalDivider(color = extra.hairline)
            }

            Spacer(Modifier.height(10.dp))
            Text(
                "提示：若某线路不可用，换其他线路即可。线路列表来自官方发布页。",
                style = MaterialTheme.typography.labelSmall, color = extra.faint,
            )
        }
    }
}
