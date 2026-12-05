package net.ycoo.forum.data.repository

import net.ycoo.forum.core.model.RankUserView
import net.ycoo.forum.core.model.SignInfoView
import net.ycoo.forum.core.model.SignRankView
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.html.CreditRankScraper
import net.ycoo.forum.data.remote.html.SignScraper
import net.ycoo.forum.domain.identity.SessionGate
import net.ycoo.forum.domain.wellbeing.SignRepository

class SignRepositoryImpl(
    private val client: DiscuzClient,
    private val session: SessionGate,
) : SignRepository {

    override suspend fun info(): SignInfoView =
        SignScraper.parseInfo(client.getText("plugin.php?id=k_misign:sign&mobile=2"), client.base)

    override suspend fun sign(): String {
        val info = info()
        val url = info.signUrl
            ?: "plugin.php?id=k_misign:sign&operation=qiandao&format=text&formhash=${session.ensureFormHash()}"
        val raw = client.getText(url)
        return SignScraper.cdataText(raw).ifBlank { "签到请求已发送" }
    }

    override suspend fun rank(op: String): List<SignRankView> {
        val raw = client.getText("plugin.php?id=k_misign:sign&operation=list&op=$op")
        val html = raw.substringAfter("<![CDATA[", raw).substringBeforeLast("]]>")
        return SignScraper.parseRank(html, client.base)
    }

    override suspend fun creditRank(): List<RankUserView> =
        CreditRankScraper.parse(client.getText("misc.php?mod=ranklist&type=member&view=credit&mobile=2"), client.base)
}