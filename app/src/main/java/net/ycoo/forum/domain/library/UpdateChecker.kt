package net.ycoo.forum.domain.library

import net.ycoo.forum.core.model.UpdateInfo

/** 检查更新端口（Library 上下文）：读取 GitHub Release。 */
interface UpdateChecker {
    suspend fun latest(): UpdateInfo
}
