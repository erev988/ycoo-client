package net.ycoo.forum.data.remote.dto

import kotlinx.serialization.Serializable

/** 账号 / 消息 / 签到相关的 wire DTO。 */

@Serializable
data class SpaceDto(
    val uid: S = "",
    val username: S = "",
    val credits: S = "0",
    val extcredits2: S = "0",
    val extcredits3: S = "0",
    val extcredits4: S = "0",
    val posts: S = "0",
    val threads: S = "0",
    val digestposts: S = "0",
    val regdate: S = "",
    val lastvisit: S = "",
    val oltime: S = "0",
    val follower: S = "0",
    val following: S = "0",
    val friends: S = "0",
    val bio: S = "",
    val group: GroupTitleDto? = null,
)

@Serializable
data class GroupTitleDto(val grouptitle: S = "")

@Serializable
data class SmileyDto(val code: S = "", val image: S = "")

@Serializable
data class FavDto(
    val favid: S = "",
    val id: S = "",
    val idtype: S = "",
    val title: S = "",
    val dateline: S = "",
    val replies: S = "0",
    val author: S = "",
)

@Serializable
data class NoteDto(
    val id: S = "",
    val type: S = "",
    val new: S = "0",
    val note: S = "",
    val dateline: S = "",
    val authorid: S = "",
    val author: S = "",
)

@Serializable
data class PmDto(
    val plid: S = "",
    val pmid: S = "",
    val touid: S = "",
    val tousername: S = "",
    val msgfromid: S = "",
    val msgfrom: S = "",
    val message: S = "",
    val subject: S = "",
    val dateline: S = "",
    val lastdateline: S = "",
    val isnew: S = "0",
    val pmnum: S = "0",
)

@Serializable
data class PublicPmDto(
    val id: S = "",
    val author: S = "",
    val authorid: S = "",
    val dateline: S = "",
    val message: S = "",
)

@Serializable
data class ThreadTypesDto2(
    val required: S = "0",
    @Serializable(with = LooseStringMap::class) val types: Map<String, String> = emptyMap(),
)