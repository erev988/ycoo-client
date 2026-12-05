package net.ycoo.forum.domain.library

/**
 * 浏览历史端口。把原先藏在 Repo.viewThread 里的 History.record 副作用显式化：
 * 由应用层（ViewModel / UseCase）决定何时记，而不是「读一次列表顺手写一次磁盘」。
 */
interface BrowsingHistory {
    fun record(tid: String, title: String)
}