package net.ycoo.forum.ui

import android.content.Context
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import coil.compose.SubcomposeAsyncImage
import coil.compose.SubcomposeAsyncImageContent
import net.ycoo.forum.ui.theme.LocalYcooExtra

/** 头像。加载失败或无头像（SVG 解码失败）时回退到首字圆形块。 */
@Composable
fun Avatar(uid: String, size: Dp = 36.dp, name: String? = null) {
    val extra = LocalYcooExtra.current
    val letter = (name ?: "").firstOrNull()?.toString() ?: "·"
    SubcomposeAsyncImage(
        model = avatarUrl(uid),
        contentDescription = null,
        contentScale = ContentScale.Crop,
        modifier = Modifier.size(size).clip(CircleShape),
        loading = { FallbackAvatar(letter, extra.amber.copy(alpha = 0.16f), extra.amberSoft) },
        error = { FallbackAvatar(letter, extra.amber.copy(alpha = 0.16f), extra.amberSoft) },
        success = { SubcomposeAsyncImageContent() },
    )
}

@Composable
private fun FallbackAvatar(letter: String, bg: Color, fg: Color) {
    Box(Modifier.fillMaxSize().background(bg), contentAlignment = Alignment.Center) {
        Text(letter, color = fg, fontWeight = FontWeight.Bold)
    }
}

/** Discuz 头像地址：uc_server/avatar.php 会 302 到真实文件或 noavatar.svg */
fun avatarUrl(uid: String, size: String = "middle") = "https://ycoo.net/uc_server/avatar.php?uid=$uid&size=$size"

/** 点赞 / 收藏 的本地状态存储（站点无"我是否已赞"字段，靠本地记忆 + 取消收藏接口）。 */
object Reactions {
    private const val SP = "ycoo_reactions"
    private var prefs: android.content.SharedPreferences? = null

    fun init(context: Context) {
        prefs = context.applicationContext.getSharedPreferences(SP, Context.MODE_PRIVATE)
    }

    fun isLiked(tid: String) = prefs?.getStringSet("liked", emptySet())?.contains(tid) == true
    fun isFaved(tid: String) = prefs?.getStringSet("faved", emptySet())?.contains(tid) == true

    fun setLiked(tid: String, v: Boolean) = toggle("liked", tid, v)
    fun setFaved(tid: String, v: Boolean) = toggle("faved", tid, v)

    private fun toggle(key: String, tid: String, add: Boolean) {
        val p = prefs ?: return
        val cur = p.getStringSet(key, emptySet())!!.toMutableSet()
        if (add) cur.add(tid) else cur.remove(tid)
        p.edit().putStringSet(key, cur).apply()
    }
}
