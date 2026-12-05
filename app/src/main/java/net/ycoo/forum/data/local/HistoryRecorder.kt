package net.ycoo.forum.data.local

import net.ycoo.forum.domain.library.BrowsingHistory
import net.ycoo.forum.domain.library.HistoryStore

/** BrowsingHistory 适配：把「读帖子时记一笔」委托给历史存储。 */
class HistoryRecorder(private val store: HistoryStore) : BrowsingHistory {
    override fun record(tid: String, title: String) = store.record(tid, title)
}