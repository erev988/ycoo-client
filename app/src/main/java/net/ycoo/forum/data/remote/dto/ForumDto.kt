package net.ycoo.forum.data.remote.dto

import kotlinx.serialization.Serializable

/**
 * 版块浏览相关的 wire DTO：字段名与 Discuz 接口一一对应，只在这里出现。
 * 绝不外泄到 UI / 领域层。
 */

@Serializable
data class ForumDto(
    val fid: S = "",
    val name: S = "",
    val icon: S = "",
    val threads: S = "0",
    val posts: S = "0",
    val todayposts: S = "0",
    val description: S = "",
    val fup: S = "",
)

@Serializable
data class CategoryDto(
    val fid: S = "",
    val name: S = "",
    val forums: L<S> = emptyList(),
)

@Serializable
data class ImagePreviewDto(
    val attachment: S = "",
)

@Serializable
data class ThreadItemDto(
    val tid: S = "",
    val fid: S = "",
    val subject: S = "",
    val message: S = "",
    val author: S = "",
    val authorid: S = "",
    val dbdateline: S = "",
    val dateline: S = "",
    val views: S = "0",
    val replies: S = "0",
    val displayorder: S = "0",
    val digest: S = "0",
    val special: S = "0",
    val price: S = "0",
    val readperm: S = "0",
    val attachmentImagePreviewList: L<ImagePreviewDto> = emptyList(),
)

@Serializable
data class ThreadTypesDto(
    val required: S = "0",
    @Serializable(with = LooseStringMap::class) val types: Map<String, String> = emptyMap(),
)

@Serializable
data class GroupPermDto(
    val allowpost: S = "1",
    val allowreply: S = "1",
    val allowsendpm: S = "1",
)
