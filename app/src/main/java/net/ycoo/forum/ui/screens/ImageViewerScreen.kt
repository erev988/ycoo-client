@file:OptIn(ExperimentalMaterial3Api::class)

package net.ycoo.forum.ui.screens

import androidx.compose.material3.ExperimentalMaterial3Api
import net.ycoo.forum.di.AppContainer
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Download
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.unit.dp
import androidx.compose.ui.platform.LocalContext
import coil.compose.SubcomposeAsyncImage
import kotlinx.coroutines.launch
import net.ycoo.forum.data.Api
import net.ycoo.forum.data.Files
import net.ycoo.forum.ui.BackBar
import net.ycoo.forum.ui.friendly
import net.ycoo.forum.ui.rememberStorageWriteRequester
import androidx.navigation.NavController
import android.net.Uri
import net.ycoo.forum.ui.components.YcooSnackbarHost

/** 全屏图片查看：双指缩放、拖动、双击放大/复位、右上角下载。 */
@Composable
fun ImageViewerScreen(nav: NavController, url: String) {
    var scale by remember { mutableFloatStateOf(1f) }
    var offsetX by remember { mutableFloatStateOf(0f) }
    var offsetY by remember { mutableFloatStateOf(0f) }
    val ctx = LocalContext.current
    val snack = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    var downloading by remember { mutableStateOf(false) }

    val ensureWrite = rememberStorageWriteRequester()

    fun download() = ensureWrite { granted ->
        if (!granted) { scope.launch { snack.showSnackbar("需要存储权限才能保存到下载目录") }; return@ensureWrite }
        if (downloading) return@ensureWrite
        downloading = true
        scope.launch {
            val msg = runCatching {
                val bytes = Api.getBytes(url)
                val base = Uri.parse(url).lastPathSegment ?: "image"
                val name = if (base.contains('.')) base else "$base.jpg"
                val mime = when (name.substringAfterLast('.', "").lowercase()) {
                    "png" -> "image/png"; "webp" -> "image/webp"; "gif" -> "image/gif"
                    "svg" -> "image/svg+xml"; else -> "image/jpeg"
                }
                val item = Files.saveBytes(ctx, name, bytes, mime)
                if (item != null) {
                    AppContainer.downloadRepository.add(item)
                    "已保存到 下载/源论坛/${item.name}"
                } else "保存失败"
            }.getOrElse { it.friendly() }
            downloading = false
            snack.showSnackbar(msg)
        }
    }

    Scaffold(
        snackbarHost = { YcooSnackbarHost(snack) },
        topBar = {
            // 全屏黑底看图：顶栏也必须黑底白字，否则白图标压在浅色顶栏上几乎看不见
            BackBar(
                nav, "图片",
                colors = TopAppBarDefaults.topAppBarColors(
                    containerColor = Color.Black,
                    titleContentColor = Color.White,
                    navigationIconContentColor = Color.White,
                    actionIconContentColor = Color.White,
                ),
            ) {
                IconButton(onClick = { download() }, enabled = !downloading) {
                    if (downloading) {
                        CircularProgressIndicator(Modifier.padding(10.dp), strokeWidth = 2.dp, color = Color.White)
                    } else {
                        Icon(Icons.Default.Download, "下载")
                    }
                }
            }
        },
        containerColor = Color.Black,
    ) { pad ->
        Box(
            Modifier.padding(pad).fillMaxSize().background(Color.Black),
            contentAlignment = Alignment.Center,
        ) {
            SubcomposeAsyncImage(
                model = url,
                contentDescription = "图片",
                contentScale = ContentScale.Fit,
                loading = { Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator(color = Color.White) } },
                modifier = Modifier
                    .fillMaxSize()
                    .pointerInput(Unit) {
                        detectTapGestures(onDoubleTap = {
                            if (scale > 1f) { scale = 1f; offsetX = 0f; offsetY = 0f }
                            else scale = 2.5f
                        })
                    }
                    .pointerInput(Unit) {
                        detectTransformGestures { _, pan, zoom, _ ->
                            scale = (scale * zoom).coerceIn(1f, 6f)
                            if (scale > 1f) {
                                offsetX += pan.x
                                offsetY += pan.y
                            } else {
                                offsetX = 0f; offsetY = 0f
                            }
                        }
                    }
                    .graphicsLayer(
                        scaleX = scale,
                        scaleY = scale,
                        translationX = offsetX,
                        translationY = offsetY,
                    ),
            )
        }
    }
}
