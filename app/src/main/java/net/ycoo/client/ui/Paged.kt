package net.ycoo.client.ui

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch

/**
 * 通用分页列表。
 * fetch(page) 返回本页数据和“是否还有下一页”。
 * 按 key 去重：Discuz 页码越界会返回第 1 页（API.md §1.3 实测），整页都重复时视为到底。
 */
class Paged<T>(
    private val scope: kotlinx.coroutines.CoroutineScope,
    private val key: (T) -> String,
    private val fetch: suspend (page: Int) -> Pair<List<T>, Boolean>,
) {
    val items = mutableStateListOf<T>()
    var loading by mutableStateOf(false); private set
    var refreshing by mutableStateOf(false); private set
    var end by mutableStateOf(false); private set
    var error by mutableStateOf<String?>(null); private set
    var firstError by mutableStateOf<String?>(null); private set
    var loadedOnce by mutableStateOf(false); private set
    private var page = 0
    private val seen = HashSet<String>()
    private var job: Job? = null

    fun refresh() {
        job?.cancel()
        refreshing = loadedOnce
        job = scope.launch {
            loading = true; error = null; firstError = null
            runCatching { fetch(1) }.onSuccess { (list, more) ->
                items.clear(); seen.clear()
                list.forEach { if (seen.add(key(it))) items += it }
                page = 1; end = !more || list.isEmpty()
            }.onFailure { firstError = it.friendly() }
            loading = false; refreshing = false; loadedOnce = true
        }
    }

    fun loadMore() {
        if (loading || end || !loadedOnce || firstError != null) return
        job = scope.launch {
            loading = true; error = null
            runCatching { fetch(page + 1) }.onSuccess { (list, more) ->
                var added = 0
                list.forEach { if (seen.add(key(it))) { items += it; added++ } }
                page++
                if (!more || added == 0) end = true
            }.onFailure { error = it.friendly() }
            loading = false
        }
    }

    fun removeIf(p: (T) -> Boolean) { items.removeAll(p) }
}

/** 给 ViewModel 用的便捷构造 */
fun <T> ViewModel.paged(key: (T) -> String, fetch: suspend (Int) -> Pair<List<T>, Boolean>) = Paged(viewModelScope, key, fetch)
