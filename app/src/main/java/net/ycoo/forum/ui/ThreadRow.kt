package net.ycoo.forum.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Image
import androidx.compose.material.icons.rounded.PushPin
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import net.ycoo.forum.core.model.Fid
import net.ycoo.forum.core.model.ThreadSummary
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.Uid
import net.ycoo.forum.ui.components.AppCard
import net.ycoo.forum.ui.components.TagChip
import net.ycoo.forum.ui.theme.LocalYcooExtra

/**
 * 帖子卡片（列表用）：作者行 → 标题 → 摘要 → 三图 → 状态标签 → 元数据。
 * 置顶 / 精华用高亮底卡片，突出处理。
 *
 * 只消费领域模型 [ThreadSummary]：图片已是绝对 URL、数字已是 Int，
 * UI 不再拼 Api.BASE、不再 toIntSafe。
 */
@Composable
fun ThreadCard(t: ThreadSummary, forumName: String? = null, onClick: () -> Unit) {
    val extra = LocalYcooExtra.current
    val highlight = t.isTop || t.isDigest
    val hasImg = t.imageUrls.isNotEmpty()
    AppCard(modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp), highlight = highlight, onClick = onClick) {
        // 作者行
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (t.author.isBlank()) {
                Box(
                    Modifier.size(24.dp).clip(RoundedCornerShape(50)).padding(0.dp),
                    contentAlignment = Alignment.Center,
                ) {
                    Icon(Icons.Rounded.PushPin, null, Modifier.size(15.dp), tint = MaterialTheme.colorScheme.primary)
                }
            } else {
                Avatar(t.authorId.value, 24.dp, t.author)
            }
            Spacer(Modifier.width(8.dp))
            Text(
                t.author.ifEmpty { "公告" },
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurface,
                maxLines = 1,
                modifier = Modifier.weight(1f),
            )
            if (!forumName.isNullOrBlank()) {
                Text(forumName, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, maxLines = 1)
                Spacer(Modifier.width(8.dp))
            }
            Text(relTime(t.postTime, t.postTimeText), style = MaterialTheme.typography.labelSmall, color = extra.faint, maxLines = 1)
        }

        Spacer(Modifier.height(7.dp))

        Text(
            decodeHtmlEntities(t.title),
            style = MaterialTheme.typography.titleMedium,
            color = MaterialTheme.colorScheme.onSurface,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )

        val summary = decodeHtmlEntities(t.summary).trim()
        if (summary.isNotEmpty()) {
            Spacer(Modifier.height(5.dp))
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }

        if (hasImg) {
            Spacer(Modifier.height(9.dp))
            ThreadImageRow(t.imageUrls.take(3))
        }

        // 状态标签
        val tags = buildList {
            if (t.isTop) add("置顶")
            if (t.isDigest) add("精华")
            if (t.special == 3) add(if (t.price > 0) "悬赏 ${t.price}" else "悬赏")
            if (t.special == 1) add("投票")
            if (t.special == 4) add("活动")
            if (t.special == 2) add("商品")
            if (t.price > 0 && t.special != 3) add("付费 ${t.price}")
            if (t.readPerm > 0) add("权限 ${t.readPerm}")
            if (hasImg && t.imageUrls.size > 1) add("图×${t.imageUrls.size}")
        }
        if (tags.isNotEmpty()) {
            Spacer(Modifier.height(9.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (tag in tags) TagChip(tag)
            }
        }

        Spacer(Modifier.height(9.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            val meta = buildList {
                if (t.replies > 0) add("${countText(t.replies.toString())} 回复")
                if (t.views > 0) add("${countText(t.views.toString())} 浏览")
            }
            Text(meta.joinToString(" · ").ifEmpty { "暂无回复" }, style = MaterialTheme.typography.labelSmall, color = extra.faint)
            Spacer(Modifier.weight(1f))
            if (hasImg) {
                Icon(Icons.Rounded.Image, null, Modifier.size(13.dp), tint = extra.faint)
            }
        }
    }
}

@Composable
fun ThreadRow(t: ThreadSummary, forumName: String? = null, onClick: () -> Unit) = ThreadCard(t, forumName, onClick)

/**
 * 帖子卡片图片行：
 * - 单图：按图片自身宽高比显示（只约束宽度比例、不限高），不留灰底条、不裁切；
 * - 多图（2~3）：等比方格，内容按 Fit 完整显示。
 * 都不做裁切放大，符合“可缩放不裁切”的要求。
 */
@Composable
fun ThreadImageRow(urls: List<String>, modifier: Modifier = Modifier, onImageClick: ((String) -> Unit)? = null) {
    val extra = LocalYcooExtra.current
    val list = urls.filter { it.isNotBlank() }.take(3)
    if (list.isEmpty()) return
    fun cell(u: String) = if (onImageClick != null) Modifier.clickable { onImageClick(u) } else Modifier
    if (list.size == 1) {
        val u = list[0]
        AsyncImage(
            model = u,
            contentDescription = null,
            contentScale = ContentScale.Fit,
            modifier = modifier.fillMaxWidth(0.62f)
                .clip(RoundedCornerShape(10.dp)).background(extra.sunken)
                .then(cell(u)),
        )
    } else {
        Row(modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            for (u in list) AsyncImage(
                model = u,
                contentDescription = null,
                contentScale = ContentScale.Fit,
                modifier = Modifier.weight(1f).aspectRatio(1f)
                    .clip(RoundedCornerShape(10.dp)).background(extra.sunken)
                    .then(cell(u)),
            )
        }
    }
}
