package net.ycoo.forum.di

import android.content.Context
import net.ycoo.forum.data.Api
import net.ycoo.forum.data.Session
import net.ycoo.forum.data.local.BlocklistPolicy
import net.ycoo.forum.data.local.PrefsBlocklistRepository
import net.ycoo.forum.data.local.PrefsDownloadRepository
import net.ycoo.forum.data.local.PrefsFeedPreference
import net.ycoo.forum.data.PrefsDraftStore
import net.ycoo.forum.domain.content.DraftStore
import net.ycoo.forum.data.local.PrefsHistoryStore
import net.ycoo.forum.data.local.SiteLinksImpl
import net.ycoo.forum.data.local.HistoryRecorder
import net.ycoo.forum.data.local.SessionGateImpl
import net.ycoo.forum.data.remote.action.ComposeActions
import net.ycoo.forum.data.remote.action.InteractionActions
import net.ycoo.forum.data.remote.action.PayAction
import net.ycoo.forum.data.remote.discuz.DiscuzAttachmentFetcher
import net.ycoo.forum.data.remote.discuz.DiscuzClient
import net.ycoo.forum.data.remote.dto.CommonDto
import net.ycoo.forum.data.remote.github.ApkUpdateInstaller
import net.ycoo.forum.data.remote.github.GitHubReleaseClient
import net.ycoo.forum.data.repository.AccountRepositoryImpl
import net.ycoo.forum.data.repository.AttachmentRepositoryImpl
import net.ycoo.forum.data.repository.ComposeRepositoryImpl
import net.ycoo.forum.data.repository.DiscoveryRepositoryImpl
import net.ycoo.forum.data.repository.ForumRepositoryImpl
import net.ycoo.forum.data.repository.InteractionRepositoryImpl
import net.ycoo.forum.data.repository.MyContentRepositoryImpl
import net.ycoo.forum.data.repository.SignRepositoryImpl
import net.ycoo.forum.data.repository.ThreadRepositoryImpl
import net.ycoo.forum.data.repository.BountyAnswerRepositoryImpl
import net.ycoo.forum.data.repository.UnlockRepositoryImpl
import net.ycoo.forum.domain.commerce.BountyAnswerRepository
import net.ycoo.forum.domain.commerce.UnlockRepository
import net.ycoo.forum.domain.content.AttachmentRepository
import net.ycoo.forum.domain.content.ComposeRepository
import net.ycoo.forum.domain.content.ForumRepository
import net.ycoo.forum.domain.content.ThreadRepository
import net.ycoo.forum.domain.discovery.DiscoveryRepository
import net.ycoo.forum.domain.discovery.FeedPreference
import net.ycoo.forum.domain.identity.AccountRepository
import net.ycoo.forum.domain.identity.SiteLinks
import net.ycoo.forum.domain.interaction.InteractionRepository
import net.ycoo.forum.domain.library.BlocklistRepository
import net.ycoo.forum.domain.library.DownloadRepository
import net.ycoo.forum.domain.library.HistoryStore
import net.ycoo.forum.domain.library.MyContentRepository
import net.ycoo.forum.domain.library.UpdateChecker
import net.ycoo.forum.domain.library.UpdateInstaller
import net.ycoo.forum.domain.wellbeing.SignRepository

/**
 * 手动依赖装配（不引 Hilt/Koin：类型少、生命周期简单）。
 *
 * 迁移期说明：DiscuzClient 复用旧 [Api] 的 OkHttpClient 与 Cookie，
 * 旧 Api 现在只剩「网络底座」职责（client / cookie / 线路 / URL 工具）。
 */
object AppContainer {

    private var _ready = false

    private var _forum: ForumRepository? = null
    private var _thread: ThreadRepository? = null
    private var _attachment: AttachmentRepository? = null
    private var _unlock: UnlockRepository? = null
    private var _bountyAnswer: BountyAnswerRepository? = null
    private var _discovery: DiscoveryRepository? = null
    private var _account: AccountRepository? = null
    private var _interaction: InteractionRepository? = null
    private var _content: MyContentRepository? = null
    private var _compose: ComposeRepository? = null
    private var _sign: SignRepository? = null
    private var _history: HistoryStore? = null
    private var _downloads: DownloadRepository? = null
    private var _blocklist: BlocklistRepository? = null
    private var _drafts: DraftStore? = null
    private var _siteLinks: SiteLinks? = null
    private var _feedPreference: FeedPreference? = null
    private var _updateChecker: UpdateChecker? = null
    private var _updateInstaller: UpdateInstaller? = null

    private fun <T> ready(v: T?): T = v ?: error("AppContainer 尚未初始化，请在 Application.onCreate 调用 init()")

    val forumRepository: ForumRepository get() = ready(_forum)
    val threadRepository: ThreadRepository get() = ready(_thread)
    val attachmentRepository: AttachmentRepository get() = ready(_attachment)
    val unlockRepository: UnlockRepository get() = ready(_unlock)
    val bountyAnswerRepository: BountyAnswerRepository get() = ready(_bountyAnswer)
    val discoveryRepository: DiscoveryRepository get() = ready(_discovery)
    val accountRepository: AccountRepository get() = ready(_account)
    val interactionRepository: InteractionRepository get() = ready(_interaction)
    val myContentRepository: MyContentRepository get() = ready(_content)
    val composeRepository: ComposeRepository get() = ready(_compose)
    val signRepository: SignRepository get() = ready(_sign)
    val historyStore: HistoryStore get() = ready(_history)
    val downloadRepository: DownloadRepository get() = ready(_downloads)
    val blocklistRepository: BlocklistRepository get() = ready(_blocklist)
    val draftStore: DraftStore get() = ready(_drafts)
    val siteLinks: SiteLinks get() = ready(_siteLinks)
    val feedPreference: FeedPreference get() = ready(_feedPreference)
    val updateChecker: UpdateChecker get() = ready(_updateChecker)
    val updateInstaller: UpdateInstaller get() = ready(_updateInstaller)

    fun init(context: Context) {
        if (_ready) return
        _ready = true

        Api.init(context)

        // 会话公共字段：任何端点返回都写回登录态（替代原先藏在 Api.mobile 里的一行）
        val onCommon: (CommonDto) -> Unit = { c ->
            Session.update(
                uid = c.member_uid,
                username = c.member_username,
                avatar = c.member_avatar,
                groupId = c.groupid,
                formHash = c.formhash,
                newPm = c.notice?.newpm?.toIntOrNull() ?: 0,
                newPrompt = c.notice?.newprompt?.toIntOrNull() ?: 0,
            )
        }

        val client = DiscuzClient(
            http = Api.client,
            baseProvider = { Api.BASE },
            onCommon = onCommon,
            onSessionExpired = { Session.reset() },
        )
        val blocklistRepo = PrefsBlocklistRepository(context)
        val blockPolicy = BlocklistPolicy(blocklistRepo)
        val historyRepo = PrefsHistoryStore(context)
        _drafts = PrefsDraftStore(context)
        val downloadRepo = PrefsDownloadRepository(context)
        val session = SessionGateImpl(client)
        val interactionActions = InteractionActions(client, session)

        _history = historyRepo
        _downloads = downloadRepo
        _blocklist = blocklistRepo
        _siteLinks = SiteLinksImpl()
        _feedPreference = PrefsFeedPreference(context)

        _forum = ForumRepositoryImpl(client, blockPolicy, session)
        _thread = ThreadRepositoryImpl(client, blockPolicy, HistoryRecorder(historyRepo))
        _attachment = AttachmentRepositoryImpl(DiscuzAttachmentFetcher(client))
        _unlock = UnlockRepositoryImpl(PayAction(client, session::ensureFormHash))
        _bountyAnswer = BountyAnswerRepositoryImpl(client)
        _discovery = DiscoveryRepositoryImpl(client, blockPolicy)
        _account = AccountRepositoryImpl(client, session, onLoggedOut = {
            runCatching { Api.cookies.clear() }
            Session.reset()
        })
        _interaction = InteractionRepositoryImpl(interactionActions)
        _content = MyContentRepositoryImpl(client, session, blockPolicy)
        _compose = ComposeRepositoryImpl(client, ComposeActions(client, session))
        _sign = SignRepositoryImpl(client, session)
        _updateChecker = GitHubReleaseClient(Api.client)
        _updateInstaller = ApkUpdateInstaller(context.applicationContext, Api.client)
    }
}