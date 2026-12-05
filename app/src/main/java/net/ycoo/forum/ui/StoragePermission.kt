package net.ycoo.forum.ui

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.platform.LocalContext
import androidx.core.content.ContextCompat

/**
 * 保存到系统「下载」目录前的写入权限申请。
 *
 * - Android 10+（API 29）走 MediaStore，无需任何存储权限，直接放行
 * - Android 8.0–9（API 26–28）走传统外部存储路径，需要 WRITE_EXTERNAL_STORAGE
 *   （清单里已按 `maxSdkVersion=28` 声明，29+ 不会索要）
 *
 * 返回一个函数：调用它并给回调，回调收到是否已获授权。
 */
@Composable
fun rememberStorageWriteRequester(): ((Boolean) -> Unit) -> Unit {
    val context = LocalContext.current
    var pending by remember { mutableStateOf<((Boolean) -> Unit)?>(null) }

    val launcher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        val cb = pending
        pending = null
        cb?.invoke(granted)
    }

    return { onResult ->
        val alreadyOk = Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q ||
            ContextCompat.checkSelfPermission(
                context, Manifest.permission.WRITE_EXTERNAL_STORAGE
            ) == PackageManager.PERMISSION_GRANTED

        if (alreadyOk) {
            onResult(true)
        } else {
            pending = onResult
            launcher.launch(Manifest.permission.WRITE_EXTERNAL_STORAGE)
        }
    }
}