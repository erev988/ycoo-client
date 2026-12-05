package net.ycoo.forum.domain.library

import net.ycoo.forum.core.model.UpdateInfo

/** 应用内更新：下载 APK 并交给系统安装器。 */
interface UpdateInstaller {
    /**
     * 下载 [info] 的 APK 并调起系统安装界面。
     * @param onProgress 0f..1f；总大小未知时按已下载字节给一个估算值（可能一直在 0）。
     */
    suspend fun downloadAndInstall(info: UpdateInfo, onProgress: (Float) -> Unit)
}