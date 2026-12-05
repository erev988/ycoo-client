package net.ycoo.forum.core.model

/** 身份上下文（Identity）的只读模型。 */

data class ProfileView(
    val uid: Uid,
    val username: String,
    val credits: Int,
    val exp: Int,
    val contribution: Int,
    val coins: Int,
    val posts: Int,
    val threads: Int,
    val digests: Int,
    val followers: Int,
    val following: Int,
    val friends: Int,
    val bio: String,
    val groupTitle: String,
    val regDateText: String,
    val lastVisitText: String,
    val onlineTime: Int,
)

/** 当前用户组权限。 */
data class PermView(
    val canPost: Boolean,
    val canReply: Boolean,
    val canSendPm: Boolean,
)

/** 表情（正文编辑器用）。 */
data class SmileyView(val code: String, val imageUrl: String)

/** 上传结果。 */
data class UploadResultView(val aid: String, val url: String)

/** 登录结果。 */
data class LoginResult(val uid: Uid, val username: String)