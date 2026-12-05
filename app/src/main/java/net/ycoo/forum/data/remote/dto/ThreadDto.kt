package net.ycoo.forum.data.remote.dto

import kotlinx.serialization.Serializable

/** 帖子详情 / 会话相关的 wire DTO。 */

@Serializable
data class ThreadInfoDto(
    val tid: S = "",
    val fid: S = "",
    val subject: S = "",
    val author: S = "",
    val authorid: S = "",
    val views: S = "0",
    val replies: S = "0",
    val recommend_add: S = "0",
    val favtimes: S = "0",
    val maxposition: S = "1",
    val special: S = "0",
    val price: S = "0",
    val closed: S = "0",
    val dateline: S = "",
)

@Serializable
data class AttachmentDto(
    val aid: S = "",
    val filename: S = "",
    val isimage: S = "0",
    val url: S = "",
    val attachment: S = "",
    val attachsize: S = "",
    val ext: S = "",
    val price: S = "0",
    val readperm: S = "0",
    val payed: S = "0",
    val downloads: S = "0",
)

@Serializable
data class PostDto(
    val pid: S = "",
    val tid: S = "",
    val first: S = "0",
    val author: S = "",
    val authorid: S = "",
    val dbdateline: S = "",
    val dateline: S = "",
    val message: S = "",
    val position: S = "",
    val groupid: S = "",
    val anonymous: S = "0",
)

/** 每个移动接口都带的公共字段（会话快照） */
@Serializable
data class CommonDto(
    val member_uid: S = "0",
    val member_username: S = "",
    val member_avatar: S = "",
    val groupid: S = "",
    val formhash: S = "",
    val notice: NoticeDto? = null,
)

@Serializable
data class NoticeDto(
    val newpush: S = "0",
    val newpm: S = "0",
    val newprompt: S = "0",
    val newmypost: S = "0",
)