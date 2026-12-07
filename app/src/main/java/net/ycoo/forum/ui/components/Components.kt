package net.ycoo.forum.ui.components

import androidx.compose.animation.fadeOut
import androidx.compose.animation.fadeIn
import androidx.compose.animation.shrinkHorizontally
import androidx.compose.animation.expandHorizontally
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.runtime.remember
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsFocusedAsState
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.draw.clip
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import net.ycoo.forum.ui.theme.LocalYcooExtra
import androidx.compose.runtime.setValue

/**
 * 设计系统主卡片：大圆角、暖色分层、细描边、可点。
 * highlight=true 用更暖的高亮底（置顶 / 精华 / 强调块）。
 */
@Composable
fun AppCard(
    modifier: Modifier = Modifier,
    highlight: Boolean = false,
    onClick: (() -> Unit)? = null,
    contentPadding: androidx.compose.foundation.layout.PaddingValues = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 14.dp),
    content: @Composable ColumnScope.() -> Unit,
) {
    val extra = LocalYcooExtra.current
    val bg = if (highlight) extra.cardHigh else extra.card
    val shape = RoundedCornerShape(18.dp)
    val border = BorderStroke(1.dp, extra.hairline)
    val base = modifier.then(Modifier)
    if (onClick != null) {
        Surface(onClick = onClick, shape = shape, color = bg, border = border, tonalElevation = 0.dp, shadowElevation = 1.dp, modifier = base) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    } else {
        Surface(shape = shape, color = bg, border = border, tonalElevation = 0.dp, shadowElevation = 1.dp, modifier = base) {
            Column(Modifier.padding(contentPadding), content = content)
        }
    }
}

/** 小号状态标签（置顶/精华/悬赏/付费/图片/热） */
@Composable
fun TagChip(
    text: String,
    modifier: Modifier = Modifier,
    container: Color? = null,
    content: Color? = null,
) {
    val extra = LocalYcooExtra.current
    val c = container ?: extra.amberContainerSafe()
    val fg = content ?: extra.onAmberSafe()
    Text(
        text = text,
        style = MaterialTheme.typography.labelSmall,
        fontWeight = FontWeight.Medium,
        color = fg,
        maxLines = 1,
        modifier = modifier
            .background(c, RoundedCornerShape(6.dp))
            .padding(horizontal = 6.dp, vertical = 2.dp),
    )
}

// 便捷：容器色没单独存时退化到 sunken / amberSoft
private fun net.ycoo.forum.ui.theme.YcooExtra.amberContainerSafe(): Color = amber.copy(alpha = 0.16f)
private fun net.ycoo.forum.ui.theme.YcooExtra.onAmberSafe(): Color = amberSoft

/** 章节标题：左侧标题 + 右侧可选动作 */
@Composable
fun SectionHeader(
    title: String,
    modifier: Modifier = Modifier,
    subtitle: String? = null,
    trailing: (@Composable () -> Unit)? = null,
) {
    val extra = LocalYcooExtra.current
    Row(
        modifier = modifier.padding(horizontal = 4.dp, vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(
            Modifier
                .size(width = 3.dp, height = 16.dp)
                .background(extra.amber, RoundedCornerShape(2.dp)),
        )
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(title, style = MaterialTheme.typography.titleMedium)
            if (!subtitle.isNullOrBlank()) {
                Text(subtitle, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        trailing?.invoke()
    }
}

/** 胶囊式分段 Tab（横向可滚动） */
@Composable
fun PillTabs(
    items: List<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    val extra = LocalYcooExtra.current
    Row(
        modifier = modifier.horizontalScroll(rememberScrollState()).padding(horizontal = 2.dp),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        items.forEachIndexed { i, label ->
            val selected = i == selectedIndex
            val bg = if (selected) MaterialTheme.colorScheme.primary else extra.sunken
            val fg = if (selected) MaterialTheme.colorScheme.onPrimary else MaterialTheme.colorScheme.onSurfaceVariant
            Text(
                text = label,
                style = MaterialTheme.typography.labelLarge,
                color = fg,
                maxLines = 1,
                modifier = Modifier
                    .background(bg, RoundedCornerShape(50))
                    .clickable { onSelect(i) }
                    .padding(horizontal = 14.dp, vertical = 7.dp),
            )
        }
    }
}

/** 悬浮胶囊底部导航项 */
data class CapsuleNavItem(val label: String, val icon: ImageVector)

/**
 * 悬浮胶囊式底部导航：整条浮在内容之上，圆角、带阴影、细描边。
 * 选中项展开成「图标+文字」的琥珀胶囊，未选中只留图标。
 */
@Composable
fun CapsuleNavigationBar(
    items: List<CapsuleNavItem>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
    /** 300ms 内点同一个 tab 的第二次点击（用于「双击首页回到顶部」）。 */
    onDoubleSelect: (Int) -> Unit = {},
) {
    val extra = LocalYcooExtra.current
    Surface(
        shape = RoundedCornerShape(30.dp),
        color = extra.card,
        border = BorderStroke(1.dp, extra.hairline),
        shadowElevation = 14.dp,
        tonalElevation = 0.dp,
        modifier = modifier,
    ) {
        Row(
            Modifier.fillMaxWidth().padding(horizontal = 10.dp, vertical = 7.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceEvenly,
        ) {
            items.forEachIndexed { i, item ->
                val selected = i == selectedIndex
                val bg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.primaryContainer else Color.Transparent,
                    animationSpec = spring(), label = "navbg",
                )
                val fg by animateColorAsState(
                    if (selected) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurfaceVariant,
                    label = "navfg",
                )
                val interaction = remember { MutableInteractionSource() }
                var lastClick by remember { androidx.compose.runtime.mutableLongStateOf(0L) }
                Row(
                    modifier = Modifier
                        .background(bg, RoundedCornerShape(50))
                        .clickable(interactionSource = interaction, indication = null) {
                            val now = android.os.SystemClock.uptimeMillis()
                            if (now - lastClick <= 300) {
                                lastClick = 0L
                                onDoubleSelect(i)
                            } else {
                                lastClick = now
                            }
                            onSelect(i)
                        }
                        .padding(horizontal = 12.dp, vertical = 9.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icon(item.icon, contentDescription = item.label, tint = fg, modifier = Modifier.size(22.dp))
                    AnimatedVisibility(
                        visible = selected,
                        enter = expandHorizontally() + fadeIn(),
                        exit = shrinkHorizontally() + fadeOut(),
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Spacer(Modifier.width(6.dp))
                            Text(item.label, style = MaterialTheme.typography.labelLarge, color = fg, maxLines = 1)
                        }
                    }
                }
            }
        }
    }
}

/**
 * 与主题统一风格的输入框：填充底 + 大圆角 + 细描边，聚焦时描边转主色。
 * singleLine=true 用于搜索栏（胶囊形），false 用于多行回复框。
 */
@Composable
fun YcooTextField(
    value: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    placeholder: String = "",
    singleLine: Boolean = false,
    minLines: Int = 1,
    minHeight: androidx.compose.ui.unit.Dp = if (singleLine) 46.dp else 120.dp,
    keyboardOptions: androidx.compose.foundation.text.KeyboardOptions = androidx.compose.foundation.text.KeyboardOptions.Default,
    keyboardActions: androidx.compose.foundation.text.KeyboardActions = androidx.compose.foundation.text.KeyboardActions.Default,
) {
    val extra = LocalYcooExtra.current
    val focus = remember { MutableInteractionSource() }
    val focused by focus.collectIsFocusedAsState()
    val shape = RoundedCornerShape(if (singleLine) 23.dp else 16.dp)
    val borderColor by animateColorAsState(
        if (focused) MaterialTheme.colorScheme.primary else extra.hairline,
        label = "tfBorder",
    )
    androidx.compose.foundation.text.BasicTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier,
        singleLine = singleLine,
        minLines = minLines,
        textStyle = MaterialTheme.typography.bodyLarge.copy(color = MaterialTheme.colorScheme.onSurface),
        cursorBrush = androidx.compose.ui.graphics.SolidColor(MaterialTheme.colorScheme.primary),
        interactionSource = focus,
        keyboardOptions = keyboardOptions,
        keyboardActions = keyboardActions,
        decorationBox = { inner ->
            androidx.compose.foundation.layout.Box(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = minHeight)
                    .clip(shape)
                    .background(extra.sunken)
                    .border(1.dp, borderColor, shape)
                    .padding(horizontal = 16.dp, vertical = if (singleLine) 0.dp else 14.dp),
                contentAlignment = if (singleLine) Alignment.CenterStart else Alignment.TopStart,
            ) {
                if (value.isEmpty()) {
                    Text(
                        placeholder,
                        style = MaterialTheme.typography.bodyLarge,
                        color = extra.faint,
                    )
                }
                inner()
            }
        },
    )
}
