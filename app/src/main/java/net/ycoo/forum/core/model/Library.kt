package net.ycoo.forum.core.model

/** 我的内容 / 消息（Library + Messaging）的只读模型。 */

data class FavoriteView(
    val favId: String,
    /** 被收藏对象的 id：帖子是 tid，版块是 fid */
    val targetId: String,
    val targetType: String,
    val title: String,
    val dateText: String,
    val replies: String,
    val author: String,
)

data class NoteView(
    val id: String,
    val type: String,
    val isNew: Boolean,
    val note: String,
    val dateText: String,
    val authorId: Uid,
    val author: String,
)

data class MessageView(
    val plid: String,
    val pmid: String,
    val toUid: Uid,
    val toUsername: String,
    val fromUid: Uid,
    val fromUsername: String,
    val message: String,
    val subject: String,
    val dateText: String,
    val lastDateText: String,
    val isNew: Boolean,
    val count: Int,
)

data class PublicMessageView(
    val id: String,
    val author: String,
    val authorId: Uid,
    val dateText: String,
    val message: String,
)

/** 签到状态。 */
data class SignInfoView(
    val signed: Boolean,
    val level: String,
    val rank: String,
    val continuous: String,
    val total: String,
    /** 签到请求链接（服务端给定的 formhash 链接）；取不到时为 null */
    val signUrl: String?,
)

data class SignRankView(val user: String, val time: String, val detail: String)

data class RankUserView(val uid: Uid, val name: String, val value: String)

/** 浏览历史条目。 */
data class HistoryItem(val tid: String, val title: String, val time: Long)

/** 已下载文件记录（文件本身在系统「下载/源论坛」目录）。 */
data class DownloadItem(val name: String, val uri: String, val size: Long, val time: Long, val kind: String)