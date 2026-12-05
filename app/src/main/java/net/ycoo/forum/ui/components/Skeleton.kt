package net.ycoo.forum.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.ycoo.forum.ui.theme.LocalYcooExtra

/**
 * 扫光骨架屏：一条高光从左到右循环扫过占位块。
 * 用一个 Brush 在列表内共享，避免每块占位各建一条无限动画。
 */
@Composable
fun shimmerBrush(): Brush {
    val extra = LocalYcooExtra.current
    val transition = rememberInfiniteTransition(label = "skeleton")
    val x by transition.animateFloat(
        initialValue = -360f,
        targetValue = 1600f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1250, easing = LinearEasing)),
        label = "sweep",
    )
    return Brush.linearGradient(
        colors = listOf(extra.sunken, extra.cardHigh, extra.sunken),
        start = Offset(x, 0f),
        end = Offset(x + 360f, 260f),
    )
}

@Composable
fun SkeletonBox(
    modifier: Modifier,
    brush: Brush,
    shape: Shape = RoundedCornerShape(6.dp),
) {
    Box(modifier.background(brush, shape))
}

@Composable
private fun SkeletonCircle(size: Dp, brush: Brush) {
    Box(Modifier.size(size).background(brush, CircleShape))
}

/** 帖子卡片骨架（作者行 + 标题 + 摘要 + 三图 + 元数据） */
@Composable
fun SkeletonThreadCard(brush: Brush, showImages: Boolean = true) {
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkeletonCircle(24.dp, brush)
            Spacer(Modifier.width(8.dp))
            SkeletonBox(Modifier.width(78.dp).height(12.dp), brush)
            Spacer(Modifier.weight(1f))
            SkeletonBox(Modifier.width(52.dp).height(10.dp), brush)
        }
        Spacer(Modifier.height(10.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.92f).height(16.dp), brush)
        Spacer(Modifier.height(7.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.62f).height(16.dp), brush)
        Spacer(Modifier.height(9.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.88f).height(12.dp), brush)
        Spacer(Modifier.height(6.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.5f).height(12.dp), brush)
        if (showImages) {
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { SkeletonBox(Modifier.weight(1f).height(82.dp), brush, RoundedCornerShape(10.dp)) }
            }
        }
        Spacer(Modifier.height(11.dp))
        SkeletonBox(Modifier.width(96.dp).height(10.dp), brush)
    }
}

@Composable
fun SkeletonThreadList(count: Int = 5, showImages: Boolean = true) {
    val brush = shimmerBrush()
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        repeat(count) { SkeletonThreadCard(brush, showImages) }
    }
}

/** 首页导读卡片骨架（作者行 + 标题 + 摘要 + 图 + 元数据） */
@Composable
fun SkeletonGuideList(count: Int = 4) {
    val brush = shimmerBrush()
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        repeat(count) {
            AppCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SkeletonCircle(24.dp, brush)
                    Spacer(Modifier.width(8.dp))
                    SkeletonBox(Modifier.width(72.dp).height(12.dp), brush)
                    Spacer(Modifier.weight(1f))
                    SkeletonBox(Modifier.width(46.dp).height(10.dp), brush)
                    Spacer(Modifier.width(8.dp))
                    SkeletonBox(Modifier.width(38.dp).height(10.dp), brush)
                }
                Spacer(Modifier.height(10.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.9f).height(16.dp), brush)
                Spacer(Modifier.height(7.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.55f).height(16.dp), brush)
                Spacer(Modifier.height(10.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.7f).height(88.dp), brush, RoundedCornerShape(10.dp))
                Spacer(Modifier.height(11.dp))
                SkeletonBox(Modifier.width(84.dp).height(10.dp), brush)
            }
        }
    }
}

/** 帖子楼层骨架 */
@Composable
fun SkeletonFloorList(count: Int = 3) {
    val brush = shimmerBrush()
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        // 顶部主题信息
        SkeletonBox(Modifier.fillMaxWidth(0.85f).height(20.dp), brush)
        Spacer(Modifier.height(2.dp))
        SkeletonBox(Modifier.width(120.dp).height(11.dp), brush)
        Spacer(Modifier.height(6.dp))
        repeat(count) {
            AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SkeletonCircle(36.dp, brush)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        SkeletonBox(Modifier.width(76.dp).height(13.dp), brush)
                        Spacer(Modifier.height(6.dp))
                        SkeletonBox(Modifier.width(52.dp).height(10.dp), brush)
                    }
                    SkeletonBox(Modifier.width(30.dp).height(10.dp), brush)
                }
                Spacer(Modifier.height(14.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.94f).height(13.dp), brush)
                Spacer(Modifier.height(7.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.72f).height(13.dp), brush)
                Spacer(Modifier.height(7.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.45f).height(13.dp), brush)
            }
        }
    }
}

/** 通用列表行骨架（私信 / 版块 / 排行 / 设置类） */
@Composable
fun SkeletonRows(count: Int = 8, leadingCircle: Boolean = true) {
    val brush = shimmerBrush()
    Column(Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
        repeat(count) {
            AppCard(
                modifier = Modifier.fillMaxWidth().height(64.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (leadingCircle) SkeletonCircle(32.dp, brush) else SkeletonBox(Modifier.size(20.dp), brush)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        SkeletonBox(Modifier.fillMaxWidth(0.55f).height(13.dp), brush)
                        Spacer(Modifier.height(7.dp))
                        SkeletonBox(Modifier.fillMaxWidth(0.8f).height(11.dp), brush)
                    }
                    Spacer(Modifier.width(10.dp))
                    SkeletonBox(Modifier.width(34.dp).height(10.dp), brush)
                }
            }
        }
    }
}
