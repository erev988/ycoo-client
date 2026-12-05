package net.ycoo.forum.data.remote.mapper

import net.ycoo.forum.core.model.FavoriteView
import net.ycoo.forum.core.model.MessageView
import net.ycoo.forum.core.model.NoteView
import net.ycoo.forum.core.model.PermView
import net.ycoo.forum.core.model.ProfileView
import net.ycoo.forum.core.model.PublicMessageView
import net.ycoo.forum.core.model.Uid
import net.ycoo.forum.data.remote.dto.FavDto
import net.ycoo.forum.data.remote.dto.GroupPermDto
import net.ycoo.forum.data.remote.dto.NoteDto
import net.ycoo.forum.data.remote.dto.PmDto
import net.ycoo.forum.data.remote.dto.PublicPmDto
import net.ycoo.forum.data.remote.dto.SpaceDto

class AccountMapper {

    fun profile(d: SpaceDto): ProfileView = ProfileView(
        uid = Uid(d.uid),
        username = d.username,
        credits = d.credits.toIntSafe(),
        exp = d.extcredits2.toIntSafe(),
        contribution = d.extcredits3.toIntSafe(),
        coins = d.extcredits4.toIntSafe(),
        posts = d.posts.toIntSafe(),
        threads = d.threads.toIntSafe(),
        digests = d.digestposts.toIntSafe(),
        followers = d.follower.toIntSafe(),
        following = d.following.toIntSafe(),
        friends = d.friends.toIntSafe(),
        bio = d.bio,
        groupTitle = d.group?.grouptitle.orEmpty(),
        regDateText = d.regdate,
        lastVisitText = d.lastvisit,
        onlineTime = d.oltime.toIntSafe(),
    )

    fun perm(d: GroupPermDto): PermView = PermView(
        canPost = d.allowpost != "0",
        canReply = d.allowreply != "0",
        canSendPm = d.allowsendpm != "0",
    )

    fun favorite(d: FavDto): FavoriteView = FavoriteView(
        favId = d.favid,
        targetId = d.id,
        targetType = d.idtype,
        title = d.title,
        dateText = d.dateline,
        replies = d.replies,
        author = d.author,
    )

    fun note(d: NoteDto): NoteView = NoteView(
        id = d.id,
        type = d.type,
        isNew = d.new != "0" && d.new.isNotEmpty(),
        note = d.note,
        dateText = d.dateline,
        authorId = Uid(d.authorid),
        author = d.author,
    )

    fun message(d: PmDto): MessageView = MessageView(
        plid = d.plid,
        pmid = d.pmid,
        toUid = Uid(d.touid),
        toUsername = d.tousername,
        fromUid = Uid(d.msgfromid),
        fromUsername = d.msgfrom,
        message = d.message,
        subject = d.subject,
        dateText = d.dateline,
        lastDateText = d.lastdateline,
        isNew = d.isnew != "0" && d.isnew.isNotEmpty(),
        count = d.pmnum.toIntSafe(),
    )

    fun publicMessage(d: PublicPmDto): PublicMessageView = PublicMessageView(
        id = d.id,
        author = d.author,
        authorId = Uid(d.authorid),
        dateText = d.dateline,
        message = d.message,
    )

    private fun String.toIntSafe(): Int = toIntOrNull() ?: 0
}