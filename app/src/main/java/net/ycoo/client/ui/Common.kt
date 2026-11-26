package net.ycoo.client.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import org.jsoup.parser.Parser
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/** 加载状态 */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ok<T>(val data: T) : Load<T>
    data class Err(val message: String) : Load<Nothing>
}

fun Throwable.friendly(): String = when (this) {
    is java.net.UnknownHostException -> "网络不可用"
    is java.net.SocketTimeoutException -> "连接超时，请重试"
    is javax.net.ssl.SSLException -> "安全连接失败，请重试"
    else -> message ?: javaClass.simpleName
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
fun ErrorBox(message: String, onRetry: (() -> Unit)?, modifier: Modifier = Modifier.fillMaxSize(), extra: (@Composable () -> Unit)? = null) {
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.Center, horizontalAlignment = Alignment.CenterHorizontally) {
        Text(message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
        if (onRetry != null) Button(onClick = onRetry, modifier = Modifier.padding(top = 12.dp)) { Text("重试") }
        extra?.invoke()
    }
}

@Composable
fun EmptyBox(text: String, modifier: Modifier = Modifier.fillMaxWidth().padding(32.dp)) {
    Box(modifier, contentAlignment = Alignment.Center) {
        Text(text, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

/** 列表底部：加载更多 / 到底了 / 出错重试 */
@Composable
fun ListFooter(loading: Boolean, end: Boolean, error: String?, onRetry: () -> Unit) {
    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
        when {
            error != null -> TextButton(onClick = onRetry) { Text("加载失败：$error，点此重试") }
            loading -> CircularProgressIndicator(Modifier.size(24.dp))
            end -> Text("没有更多了", color = MaterialTheme.colorScheme.onSurfaceVariant, style = MaterialTheme.typography.bodySmall)
        }
    }
}

/** 滑到距底部 threshold 条以内时触发加载 */
@Composable
fun LazyListState.OnNearEnd(threshold: Int = 4, onNearEnd: () -> Unit) {
    val near by remember {
        derivedStateOf {
            val info = layoutInfo
            val last = info.visibleItemsInfo.lastOrNull()?.index ?: 0
            info.totalItemsCount > 0 && last >= info.totalItemsCount - 1 - threshold
        }
    }
    LaunchedEffect(this) {
        snapshotFlow { near }.distinctUntilChanged().filter { it }.collect { onNearEnd() }
    }
}

@Composable
fun Avatar(uid: String, size: Dp = 36.dp) {
    AsyncImage(
        model = avatarUrl(uid),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(CircleShape),
    )
}

/** Discuz 头像地址：uc_server/avatar.php 会跳转到真实文件或默认头像 */
fun avatarUrl(uid: String, size: String = "middle") = "https://ycoo.net/uc_server/avatar.php?uid=$uid&size=$size"

private val fullFmt = SimpleDateFormat("yyyy-MM-dd HH:mm", Locale.CHINA)
private val dayFmt = SimpleDateFormat("MM-dd HH:mm", Locale.CHINA)
private val yearFmt = SimpleDateFormat("yyyy", Locale.CHINA)

/** 时间统一用 Unix 秒自己格式化（API.md §1.3：接口的日期字符串格式混乱） */
fun relTime(sec: Long, fallback: String = ""): String {
    if (sec <= 0) return decodeEntities(fallback)
    val ms = sec * 1000
    val diff = System.currentTimeMillis() - ms
    return when {
        diff < 0 -> dayFmt.format(Date(ms))
        diff < 60_000 -> "刚刚"
        diff < 3_600_000 -> "${diff / 60_000} 分钟前"
        diff < 86_400_000 -> "${diff / 3_600_000} 小时前"
        diff < 7 * 86_400_000L -> "${diff / 86_400_000} 天前"
        yearFmt.format(Date(ms)) == yearFmt.format(Date()) -> dayFmt.format(Date(ms))
        else -> fullFmt.format(Date(ms))
    }
}

fun decodeEntities(s: String): String = Parser.unescapeEntities(s, false).replace('\u00A0', ' ')

/** 剥掉 HTML 标签，用于用户组名、提醒等短文本 */
fun stripHtml(s: String): String = org.jsoup.Jsoup.parse(s).text()

fun countText(n: String): String {
    val v = n.toLongOrNull() ?: return n
    return if (v >= 10000) String.format(Locale.CHINA, "%.1f万", v / 10000.0) else v.toString()
}
