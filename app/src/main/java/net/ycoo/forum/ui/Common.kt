package net.ycoo.forum.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarColors
import androidx.compose.material3.TopAppBarDefaults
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.navigation.NavController
import coil.compose.AsyncImage
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import net.ycoo.forum.ui.components.SkeletonBox
import net.ycoo.forum.ui.components.shimmerBrush
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.width

/** 加载状态 */
sealed interface Load<out T> {
    data object Loading : Load<Nothing>
    data class Ok<T>(val data: T) : Load<T>
    data class Err(val message: String) : Load<Nothing>
}

/** 异常 → 用户能看懂的中文 */
fun Throwable.friendly(): String = when (this) {
    is net.ycoo.forum.core.error.AppError -> userMessage
    is java.net.UnknownHostException -> "网络不可用，请检查网络"
    is java.net.SocketTimeoutException -> "连接超时，请重试"
    is javax.net.ssl.SSLException -> "安全连接失败，请重试"
    else -> message ?: javaClass.simpleName
}

/** 简易 HTML 实体解码（用于偶尔残留在纯文本字段里的 &amp; 等） */
fun decodeHtmlEntities(s: String): String = decodeEntitiesFully(s)

/** 反复解码 HTML 实体，处理 &amp;quot; 这类双重转义（最多 4 轮）。 */
fun decodeEntitiesFully(input: String): String {
    var cur = input
    repeat(4) {
        val next = runCatching { org.jsoup.parser.Parser.unescapeEntities(cur, false) }.getOrDefault(cur)
        if (next == cur) return cur.replace('\u00A0', ' ')
        cur = next
    }
    return cur.replace('\u00A0', ' ')
}

@Composable
fun Placeholder(text: String, modifier: Modifier = Modifier) {
    Box(modifier.fillMaxSize().padding(24.dp), contentAlignment = Alignment.Center) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
    }
}

@Composable
fun LoadingBox(modifier: Modifier = Modifier.fillMaxSize()) {
    Box(modifier, contentAlignment = Alignment.Center) { CircularProgressIndicator() }
}

@Composable
fun ErrorBox(
    message: String,
    onRetry: (() -> Unit)?,
    modifier: Modifier = Modifier.fillMaxSize(),
    extra: (@Composable () -> Unit)? = null,
) {
    Column(
        modifier.padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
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
            loading -> SkeletonBox(
                Modifier.width(96.dp).height(10.dp),
                shimmerBrush(),
                RoundedCornerShape(5.dp),
            )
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


@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun BackBar(
    nav: NavController,
    title: String,
    colors: TopAppBarColors = TopAppBarDefaults.topAppBarColors(),
    actions: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit = {},
) {
    TopAppBar(
        title = { Text(title, maxLines = 1, overflow = TextOverflow.Ellipsis) },
        navigationIcon = {
            IconButton(onClick = { nav.popBackStack() }) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, "返回")
            }
        },
        colors = colors,
        actions = actions,
    )
}
