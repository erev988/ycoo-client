package net.ycoo.forum.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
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
import androidx.compose.runtime.State
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import net.ycoo.forum.ui.theme.LocalYcooExtra

/**
 * 扫光骨架屏。
 *
 * 动画进度是 [State]，只在 **绘制阶段** 读取（drawBehind），
 * 因此每帧只重绘、不触发重组/重新布局——列表里放几十块占位也不卡。
 * 同屏共用一个进度即可，不必每块各建一条动画。
 */
@Composable
fun rememberShimmer(): State<Float> {
    val transition = rememberInfiniteTransition(label = "skeleton")
    return transition.animateFloat(
        initialValue = 0f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(durationMillis = 1250, easing = LinearEasing)),
        label = "sweep",
    )
}

@Composable
fun SkeletonBox(
    modifier: Modifier,
    progress: State<Float>,
    shape: Shape = RoundedCornerShape(6.dp),
) {
    val extra = LocalYcooExtra.current
    val base = extra.sunken
    val high = extra.cardHigh
    Box(
        modifier
            .clip(shape)
            .drawBehind {
                val w = size.width.coerceAtLeast(1f)
                val h = size.height.coerceAtLeast(1f)
                val band = (w * 0.75f).coerceAtLeast(48f)
                val start = -band + progress.value * (w + band * 2f)
                drawRect(
                    brush = Brush.linearGradient(
                        colors = listOf(base, high, base),
                        start = Offset(start, 0f),
                        end = Offset(start + band, h),
                    ),
                )
            },
    )
}

@Composable
private fun SkeletonCircle(size: Dp, progress: State<Float>) {
    SkeletonBox(Modifier.size(size), progress, CircleShape)
}

/** 帖子卡片骨架（作者行 + 标题 + 摘要 + 三图 + 元数据） */
@Composable
fun SkeletonThreadCard(progress: State<Float>, showImages: Boolean = true) {
    AppCard(
        modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
        contentPadding = PaddingValues(16.dp),
    ) {
        Row(verticalAlignment = Alignment.CenterVertically) {
            SkeletonCircle(24.dp, progress)
            Spacer(Modifier.width(8.dp))
            SkeletonBox(Modifier.width(78.dp).height(12.dp), progress)
            Spacer(Modifier.weight(1f))
            SkeletonBox(Modifier.width(52.dp).height(10.dp), progress)
        }
        Spacer(Modifier.height(10.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.92f).height(16.dp), progress)
        Spacer(Modifier.height(7.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.62f).height(16.dp), progress)
        Spacer(Modifier.height(9.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.88f).height(12.dp), progress)
        Spacer(Modifier.height(6.dp))
        SkeletonBox(Modifier.fillMaxWidth(0.5f).height(12.dp), progress)
        if (showImages) {
            Spacer(Modifier.height(11.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                repeat(3) { SkeletonBox(Modifier.weight(1f).height(82.dp), progress, RoundedCornerShape(10.dp)) }
            }
        }
        Spacer(Modifier.height(11.dp))
        SkeletonBox(Modifier.width(96.dp).height(10.dp), progress)
    }
}

@Composable
fun SkeletonThreadList(count: Int = 5, showImages: Boolean = true) {
    val progress = rememberShimmer()
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        repeat(count) { SkeletonThreadCard(progress, showImages) }
    }
}

/** 首页导读卡片骨架 */
@Composable
fun SkeletonGuideList(count: Int = 4) {
    val progress = rememberShimmer()
    Column(Modifier.fillMaxWidth().padding(top = 4.dp)) {
        repeat(count) {
            AppCard(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 5.dp),
                contentPadding = PaddingValues(16.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SkeletonCircle(24.dp, progress)
                    Spacer(Modifier.width(8.dp))
                    SkeletonBox(Modifier.width(72.dp).height(12.dp), progress)
                    Spacer(Modifier.weight(1f))
                    SkeletonBox(Modifier.width(46.dp).height(10.dp), progress)
                    Spacer(Modifier.width(8.dp))
                    SkeletonBox(Modifier.width(38.dp).height(10.dp), progress)
                }
                Spacer(Modifier.height(10.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.9f).height(16.dp), progress)
                Spacer(Modifier.height(7.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.55f).height(16.dp), progress)
                Spacer(Modifier.height(10.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.7f).height(88.dp), progress, RoundedCornerShape(10.dp))
                Spacer(Modifier.height(11.dp))
                SkeletonBox(Modifier.width(84.dp).height(10.dp), progress)
            }
        }
    }
}

/** 七日排行榜骨架 */
@Composable
fun SkeletonRankCard(count: Int = 6) {
    val progress = rememberShimmer()
    AppCard(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp),
        contentPadding = PaddingValues(vertical = 4.dp),
    ) {
        repeat(count) {
            Row(
                Modifier.fillMaxWidth().padding(horizontal = 14.dp, vertical = 11.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                SkeletonBox(Modifier.size(20.dp), progress, RoundedCornerShape(6.dp))
                Spacer(Modifier.width(10.dp))
                SkeletonBox(Modifier.weight(1f).height(13.dp), progress)
                Spacer(Modifier.width(10.dp))
                SkeletonBox(Modifier.width(42.dp).height(10.dp), progress)
            }
        }
    }
}

/** 帖子楼层骨架 */
@Composable
fun SkeletonFloorList(count: Int = 3) {
    val progress = rememberShimmer()
    Column(Modifier.fillMaxWidth().padding(12.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        SkeletonBox(Modifier.fillMaxWidth(0.85f).height(20.dp), progress)
        Spacer(Modifier.height(2.dp))
        SkeletonBox(Modifier.width(120.dp).height(11.dp), progress)
        Spacer(Modifier.height(6.dp))
        repeat(count) {
            AppCard(Modifier.fillMaxWidth(), contentPadding = PaddingValues(16.dp)) {
                Row(verticalAlignment = Alignment.CenterVertically) {
                    SkeletonCircle(36.dp, progress)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        SkeletonBox(Modifier.width(76.dp).height(13.dp), progress)
                        Spacer(Modifier.height(6.dp))
                        SkeletonBox(Modifier.width(52.dp).height(10.dp), progress)
                    }
                    SkeletonBox(Modifier.width(30.dp).height(10.dp), progress)
                }
                Spacer(Modifier.height(14.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.94f).height(13.dp), progress)
                Spacer(Modifier.height(7.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.72f).height(13.dp), progress)
                Spacer(Modifier.height(7.dp))
                SkeletonBox(Modifier.fillMaxWidth(0.45f).height(13.dp), progress)
            }
        }
    }
}

/** 通用列表行骨架（私信 / 版块 / 排行 / 设置类） */
@Composable
fun SkeletonRows(count: Int = 8, leadingCircle: Boolean = true) {
    val progress = rememberShimmer()
    Column(
        Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 8.dp),
        verticalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        repeat(count) {
            AppCard(
                modifier = Modifier.fillMaxWidth().height(64.dp),
                contentPadding = PaddingValues(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    if (leadingCircle) SkeletonCircle(32.dp, progress)
                    else SkeletonBox(Modifier.size(20.dp), progress)
                    Spacer(Modifier.width(12.dp))
                    Column(Modifier.weight(1f)) {
                        SkeletonBox(Modifier.fillMaxWidth(0.55f).height(13.dp), progress)
                        Spacer(Modifier.height(7.dp))
                        SkeletonBox(Modifier.fillMaxWidth(0.8f).height(11.dp), progress)
                    }
                    Spacer(Modifier.width(10.dp))
                    SkeletonBox(Modifier.width(34.dp).height(10.dp), progress)
                }
            }
        }
    }
}

/** 列表底部加载更多：一条扫光细条 */
@Composable
fun SkeletonLoadingBar() {
    val progress = rememberShimmer()
    Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
        SkeletonBox(Modifier.width(96.dp).height(10.dp), progress, RoundedCornerShape(5.dp))
    }
}
