package net.ycoo.forum.ui

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.SpanStyle
import androidx.compose.ui.text.buildAnnotatedString
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.text.withStyle
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import net.ycoo.forum.data.Api
import net.ycoo.forum.data.ThreadItem
import net.ycoo.forum.data.toIntSafe

@Composable
fun ThreadRow(t: ThreadItem, forumName: String? = null, onClick: () -> Unit) {
    val primary = MaterialTheme.colorScheme.primary
    val accent = MaterialTheme.colorScheme.secondary
    Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 16.dp, vertical = 12.dp)) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            Avatar(t.authorid, 22.dp)
            Spacer(Modifier.width(8.dp))
            Text(t.author.ifEmpty { "匿名" }, style = MaterialTheme.typography.labelLarge, modifier = Modifier.weight(1f), maxLines = 1)
            Text(relTime(t.postTime, t.dateline), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Spacer(Modifier.height(6.dp))
        Text(
            buildAnnotatedString {
                fun tag(s: String, c: Color) = withStyle(SpanStyle(color = c, fontWeight = FontWeight.Bold)) { append("[$s] ") }
                if (t.isTop) tag("置顶", primary)
                if (t.isDigest) tag("精华", accent)
                when {
                    t.special == "3" -> tag("悬赏 ${t.price}", accent)
                    t.special == "1" -> tag("投票", primary)
                    t.price.toIntSafe() > 0 -> tag("付费 ${t.price}", accent)
                }
                if (t.readperm.toIntSafe() > 0) tag("阅读权限 ${t.readperm}", primary)
                append(decodeHtmlEntities(t.subject))
            },
            style = MaterialTheme.typography.titleMedium,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
        )
        val summary = decodeHtmlEntities(t.message).trim()
        if (summary.isNotEmpty()) {
            Spacer(Modifier.height(4.dp))
            Text(summary, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 2, overflow = TextOverflow.Ellipsis)
        }
        val imgs = t.attachmentImagePreviewList.take(3)
        if (imgs.isNotEmpty()) {
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                for (img in imgs) AsyncImage(
                    model = Api.BASE + "data/attachment/forum/" + img.attachment,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier.weight(1f).aspectRatio(1f).clip(RoundedCornerShape(6.dp)),
                )
                repeat(3 - imgs.size) { Spacer(Modifier.weight(1f)) }
            }
        }
        Spacer(Modifier.height(6.dp))
        Row(verticalAlignment = Alignment.CenterVertically) {
            if (!forumName.isNullOrEmpty()) {
                Text(forumName, style = MaterialTheme.typography.labelSmall, color = primary)
                Spacer(Modifier.width(12.dp))
            }
            Text("${countText(t.views)} 浏览 · ${countText(t.replies)} 回复", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
}
