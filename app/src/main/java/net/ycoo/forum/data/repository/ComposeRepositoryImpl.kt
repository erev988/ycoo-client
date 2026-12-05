package net.ycoo.forum.data.repository

import net.ycoo.forum.core.model.Pid
import net.ycoo.forum.core.model.SmileyView
import net.ycoo.forum.core.model.Tid
import net.ycoo.forum.core.model.UploadResultView
import net.ycoo.forum.data.remote.action.ComposeActions
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.dto.SmileyDto
import net.ycoo.forum.domain.content.ComposeRepository

class ComposeRepositoryImpl(
    private val client: DiscuzClient,
    private val actions: ComposeActions,
) : ComposeRepository {

    override suspend fun smilies(): List<List<SmileyView>> {
        val env = client.mobile("smiley")
        val groups = env.vars["smilies"] as? kotlinx.serialization.json.JsonArray ?: return emptyList()
        return groups.map { g ->
            val arr = g as? kotlinx.serialization.json.JsonArray ?: return@map emptyList()
            arr.mapNotNull { el ->
                runCatching { client.json.decodeFromJsonElement(SmileyDto.serializer(), el) }.getOrNull()
            }.map { SmileyView(it.code, client.base + "static/image/smiley/" + it.image) }
        }
    }

    override suspend fun uploadImage(fid: String, fileName: String, mime: String, bytes: ByteArray): UploadResultView =
        actions.uploadImage(fid, fileName, mime, bytes)

    override suspend fun reply(tid: String, message: String, replyPid: String?, attachIds: List<String>): Pid =
        actions.reply(tid, message, replyPid, attachIds)

    override suspend fun newThread(fid: String, subject: String, message: String, typeId: String?, attachIds: List<String>): Tid =
        actions.newThread(fid, subject, message, typeId, attachIds)

}