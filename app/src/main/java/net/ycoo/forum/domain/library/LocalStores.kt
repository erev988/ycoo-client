package net.ycoo.forum.domain.library

import net.ycoo.forum.core.model.DownloadItem
import net.ycoo.forum.core.model.HistoryItem

/** 浏览历史存储端口。 */
interface HistoryStore {
    fun list(): List<HistoryItem>
    fun record(tid: String, title: String)
    fun remove(tid: String)
    fun clear()
}

/** 下载记录存储端口（文件本体在系统下载目录，这里只记元信息）。 */
interface DownloadRepository {
    fun list(): List<DownloadItem>
    fun add(item: DownloadItem)
    fun remove(uri: String)
    fun clear()
}

/** 屏蔽词存储端口 + 判定。合并了原 Blocklist 的存储与 BlockPolicy 的判定。 */
interface BlocklistRepository {
    fun keywords(): List<String>
    fun add(keyword: String)
    fun remove(keyword: String)
    fun clear()
    fun blocks(text: String?): Boolean
}