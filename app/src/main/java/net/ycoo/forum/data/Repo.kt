package net.ycoo.forum.data

import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull
import org.jsoup.Jsoup

data class ForumIndex(val categories: List<Category>, val forums: Map<String, Forum>)

data class ForumPage(
    val forum: Forum,
    val threads: List<ThreadItem>,
    val subForums: List<Forum>,
    val types: ThreadTypes?,
    val page: Int,
    val perPage: Int,
    val perm: GroupPerm?,
)

data class ThreadPage(
    val thread: ThreadInfo,
    val posts: List<Post>,
    val page: Int,
    val perPage: Int,
    val reward: String?,
)

data class SearchHit(val tid: String, val pid: String, val title: String, val summary: String, val author: String, val authorUid: String, val forum: String, val date: String)
data class SearchPage(val total: String, val hits: List<SearchHit>)

data class HotItem(val tid: String, val title: String, val extra: String)

data class SignInfo(val signed: Boolean, val level: String, val rank: String, val continuous: String, val total: String, val signUrl: String?)
data class SignRank(val user: String, val time: String, val detail: String)

data class RankUser(val uid: String, val name: String, val value: String)

data class UploadResult(val aid: String, val url: String)

/** 筛选/排序（API.md §2.5，均已实测） */
enum class ThreadSort(val label: String, val params: Map<String, String>) {
    Default("默认", emptyMap()),
    New("最新发表", mapOf("filter" to "author", "orderby" to "dateline")),
    Reply("最多回复", mapOf("filter" to "reply", "orderby" to "replies")),
    Views("最多浏览", mapOf("orderby" to "views")),
    Digest("精华", mapOf("filter" to "digest", "digest" to "1")),
}

object Repo {

    // ---------- 浏览 ----------

    suspend fun forumIndex(): ForumIndex {
        val r = Api.mobile("forumindex")
        val cats = r.list<Category>("catlist")
        val forums = (r.list<Forum>("forumlist")).associateBy { it.fid }
        return ForumIndex(cats, forums)
    }

    suspend fun forumDisplay(fid: String, page: Int, sort: ThreadSort = ThreadSort.Default, typeid: String? = null): ForumPage {
        val p = LinkedHashMap<String, String>()
        p["fid"] = fid; p["page"] = page.toString(); p["tpp"] = "20"
        p.putAll(sort.params)
        if (typeid != null) { p["filter"] = "typeid"; p["typeid"] = typeid }
        val r = Api.mobile("forumdisplay", p)
        return ForumPage(
            forum = r.decode<Forum>("forum") ?: Forum(fid = fid),
            threads = r.list<ThreadItem>("forum_threadlist"),
            subForums = r.list<Forum>("sublist"),
            types = r.decode<ThreadTypes>("threadtypes"),
            page = r.vars.str("page")?.toIntOrNull() ?: page,
            perPage = r.vars.str("tpp")?.toIntOrNull() ?: 20,
            perm = r.decode<GroupPerm>("group"),
        )
    }

    suspend fun newThreads(fids: List<String>, start: Int, limit: Int = 20): List<ThreadItem> {
        val r = Api.mobile("newthreads", mapOf("fids" to fids.joinToString(","), "start" to start.toString(), "limit" to limit.toString()))
        // 过滤掉接口混进来的空壳记录（只有 tid/fid、无标题），它们点开是 404（实测 2026-12）
        return r.list<ThreadItem>("data").filter { it.tid.isNotBlank() && it.subject.isNotBlank() }
    }

    /** 全部版块 fid（配合 newthreads 做全站最新信息流，API.md §2.7）。 */
    suspend fun allForumIds(): List<String> =
        Api.mobile("forumindex").list<Forum>("forumlist").map { it.fid }.filter { it.isNotEmpty() }

    /** 版块置顶公告（API.md §2.8）。日期为 Unix 秒。 */
    suspend fun topList(fid: String): List<ThreadItem> =
        Api.mobile("toplist", mapOf("fid" to fid)).list<ThreadItem>("forum_threadlist")

    /** 热门版块 + 各版块最新动态（API.md §2.4）。 */
    suspend fun hotForums(): List<HotForum> =
        Api.mobile("hotforum").list<HotForum>("data")

    /** 版块导航（发帖/浏览选版块用，API.md §2.3）。 */
    suspend fun forumNav(): List<NavForum> =
        Api.mobile("forumnav").list<NavForum>("forums")

    suspend fun viewThread(tid: String, page: Int, authorId: String? = null, reverse: Boolean = false): ThreadPage {
        val p = LinkedHashMap<String, String>()
        p["tid"] = tid; p["page"] = page.toString(); p["ppp"] = "20"
        if (authorId != null) p["authorid"] = authorId
        if (reverse) p["ordertype"] = "1"
        val r = Api.mobile("viewthread", p)
        val rawPosts = r.vars["postlist"] as? JsonArray ?: JsonArray(emptyList())
        val posts = rawPosts.mapNotNull { el ->
            val o = el as? JsonObject ?: return@mapNotNull null
            val post = Api.json.decodeFromJsonElement(Post.serializer(), o)
            // attachments 是 {aid: {...}}，游客时为 null（API.md §2.6）
            post.attachments = (o["attachments"] as? JsonObject)?.values?.mapNotNull {
                runCatching { Api.json.decodeFromJsonElement(Attachment.serializer(), it) }.getOrNull()
            } ?: emptyList()
            post.imagelist = (o["imagelist"] as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull } ?: emptyList()
            post
        }
        val reward = (r.vars["special_reward"] as? JsonObject)?.str("rewardprice")
        return ThreadPage(
            thread = r.decode<ThreadInfo>("thread") ?: ThreadInfo(tid = tid),
            posts = posts,
            page = page,
            perPage = r.vars.str("ppp")?.toIntOrNull() ?: 20,
            reward = reward,
        )
    }

    suspend fun profile(uid: String?): Space {
        val r = Api.mobile("profile", if (uid != null) mapOf("uid" to uid) else emptyMap())
        return r.decode<Space>("space") ?: Space(uid = uid ?: "")
    }

    suspend fun smilies(): List<List<Smiley>> {
        val r = Api.mobile("smiley")
        val arr = r.vars["smilies"] as? JsonArray ?: return emptyList()
        return arr.map { g -> (g as? JsonArray)?.mapNotNull { runCatching { Api.json.decodeFromJsonElement(Smiley.serializer(), it) }.getOrNull() } ?: emptyList() }
    }

    /** xunsearch 插件搜索（API.md §3.3）。kind: 空=全文；title=标题；user=用户名 */
    suspend fun search(q: String, page: Int, kind: String = ""): SearchPage {
        val f = when (kind) { "title" -> "&f=title"; "user" -> "&f=author"; else -> "" }
        val html = Api.getText("plugin.php?id=twpx_xunsearch&q=${Api.enc(q)}&s=relevance&syn=yes$f&mod=forum&searchsubmit=yes&mobile=2&page=$page")
        val doc = Jsoup.parse(html, Api.BASE)
        val total = doc.selectFirst("p:contains(项符合查询结果) b")?.text() ?: "0"
        val hits = ArrayList<SearchHit>()
        val dl = doc.selectFirst("dl.result-list") ?: return SearchPage(total, hits)
        val dts = dl.select("> dt"); val dds = dl.select("> dd")
        for (i in dts.indices) {
            val a = dts[i].selectFirst("a[href*=tid=]") ?: continue
            val href = a.attr("href")
            val tid = Regex("tid=(\\d+)").find(href)?.groupValues?.get(1) ?: continue
            val pid = Regex("pid(\\d+)").find(href)?.groupValues?.get(1) ?: ""
            val h4 = a.selectFirst("h4")
            h4?.select("small")?.remove()
            val title = (h4?.text() ?: a.text()).replace(Regex("^\\d+\\s+"), "")
            val dd = dds.getOrNull(i)
            val info = dd?.selectFirst("p.field-info")
            val summary = dd?.select("p")?.firstOrNull { !it.hasClass("field-info") && it.select("img").isEmpty() }?.text().orEmpty()
            val authorA = info?.selectFirst("a[href*=uid=]")
            hits += SearchHit(
                tid = tid, pid = pid, title = title, summary = summary.take(140),
                author = authorA?.text().orEmpty(),
                authorUid = Regex("uid=(\\d+)").find(authorA?.attr("href").orEmpty())?.groupValues?.get(1).orEmpty(),
                forum = info?.selectFirst("a[href*=fid=]")?.text().orEmpty(),
                date = info?.selectFirst("span")?.text()?.removePrefix("发帖时间:")?.trim().orEmpty(),
            )
        }
        return SearchPage(total, hits)
    }

    /** 首页热门榜：comiis_app_portal pid=28（API.md §3.1） */
    /** 首页「七日排行榜」：comiis_app_portal pid=28 的 .comiis_mh_list19 列表（15 条，取前 10） */
    suspend fun rankSeven(): List<HotItem> {
        val raw = Api.getText("plugin.php?id=comiis_app_portal&pid=28&istab=yes&inajax=1")
        val html = raw.substringAfter("<![CDATA[", raw).substringBeforeLast("]]>")
        val doc = Jsoup.parse(html, Api.BASE)
        val out = LinkedHashMap<String, HotItem>()
        for (li in doc.select(".comiis_mh_list19 li")) {
            val a = li.selectFirst("a[href*=thread-]") ?: continue
            val tid = Regex("thread-(\\d+)-").find(a.attr("href"))?.groupValues?.get(1) ?: continue
            val extra = li.selectFirst(".f_d")?.text()?.trim().orEmpty()
            if (extra.isBlank() || !extra.contains("人在看")) continue
            // 标题里可能带序号和"N人在看"，去掉，避免与右侧计数重复
            val title = ElementClean(a)
                .replace(Regex("[\\d,，]+\\s*人在看"), "")
                .replace(Regex("^\\s*\\d+[.、]?\\s*"), "")
                .trim()
            if (title.isBlank()) continue
            out[tid] = HotItem(tid, title, extra)
        }
        return out.values.toList()
    }

    /** 首页「七日排行」：misc.php?mod=ranklist&type=thread&view=replies&orderby=week（实测 2026-12） */
    suspend fun rankWeek(): List<HotItem> {
        val out = LinkedHashMap<String, HotItem>()
        for (ob in listOf("week", "thismonth")) {
            runCatching {
                val doc = Jsoup.parse(Api.getText("misc.php?mod=ranklist&type=thread&view=replies&orderby=$ob&mobile=2"), Api.BASE)
                val links = doc.select(".comiis_ranklist_box_all a[href*=thread-], .comiis_ranklist_box a[href*=thread-]").ifEmpty { doc.select("a[href*=thread-]") }
                for (a in links) {
                    val tid = Regex("thread-(\\d+)-").find(a.attr("href"))?.groupValues?.get(1) ?: continue
                    val t = ElementClean(a)
                    if (t.isBlank() || t.length <= 1 || t.contains("签到")) continue
                    if (tid !in out) out[tid] = HotItem(tid, t, "")
                }
            }
            if (out.isNotEmpty()) break
        }
        if (out.isEmpty()) return hotList()
        return out.values.take(20).toList()
    }

    suspend fun hotList(): List<HotItem> {
        val raw = Api.getText("plugin.php?id=comiis_app_portal&pid=28&istab=yes&inajax=1")
        val html = raw.substringAfter("<![CDATA[", raw).substringBeforeLast("]]>")
        val doc = Jsoup.parse(html, Api.BASE)
        val out = LinkedHashMap<String, HotItem>()
        for (a in doc.select("a[href*=thread-], a[href*=tid=]")) {
            val href = a.attr("href")
            val tid = Regex("thread-(\\d+)-").find(href)?.groupValues?.get(1)
                ?: Regex("tid=(\\d+)").find(href)?.groupValues?.get(1) ?: continue
            if (tid in out) continue
            val title = a.attr("title").ifBlank { a.text() }.trim()
            if (title.isBlank()) continue
            val extra = Regex("(\\d+)人在看").find(a.text())?.value.orEmpty()
            out[tid] = HotItem(tid, title, extra)
        }
        return out.values.toList()
    }

    /** 用户积分排行（实测 2026-11） */
    suspend fun rankUsers(): List<RankUser> {
        val doc = Jsoup.parse(Api.getText("misc.php?mod=ranklist&type=member&view=credit&mobile=2"), Api.BASE)
        val out = LinkedHashMap<String, RankUser>()
        for (a in doc.select("li > a[href*=uid=]")) {
            val uid = Regex("uid=(\\d+)").find(a.attr("href"))?.groupValues?.get(1) ?: continue
            // 前三名：h2 + .user_txt；第 4 名起：.user_tit + span.y（实测两种布局）
            val name = (a.selectFirst("h2") ?: a.selectFirst(".user_tit"))?.text()?.trim().orEmpty()
            val v = (a.selectFirst(".user_txt") ?: a.selectFirst("span.y"))?.text()?.trim().orEmpty()
            if (name.isEmpty() || v.isEmpty()) continue
            if (uid !in out) out[uid] = RankUser(uid, name, v.replace("积分", " 积分"))
        }
        return out.values.toList()
    }

    // ---------- 账号 ----------

    /** 移动接口登录：成功时返回空响应，只能靠 profile 确认（API.md §2.11 实测） */
    suspend fun login(username: String, password: String, questionId: String = "0", answer: String = ""): SessionState {
        val form = mutableMapOf("username" to username, "password" to password)
        if (questionId != "0") { form["questionid"] = questionId; form["answer"] = answer }
        val text = Api.postForm(Api.MOBILE + "login&loginsubmit=yes&loginfield=auto", form)
        val t = text.trimStart()
        if (t.startsWith("{")) {
            val root = Api.json.parseToJsonElement(t) as JsonObject
            val mv = (root["Message"] as? JsonObject)?.str("messageval")
            if (mv != null && !mv.contains("succeed")) throw ApiException(Messages.text(mv), mv)
        }
        runCatching { Api.mobile("profile") }
        if (!Session.current.loggedIn) throw ApiException("登录失败，请检查用户名、密码或安全提问")
        return Session.current
    }

    /** 刷新登录状态（启动时调用） */
    suspend fun refreshSession() { runCatching { Api.mobile("forumindex") } }

    suspend fun logout() {
        val fh = Session.current.formhash
        runCatching { Api.getText("member.php?mod=logging&action=logout&formhash=$fh&mobile=2") }
        Api.cookies.clear()
        Session.reset()
    }

    private suspend fun formhash(): String {
        if (Session.current.formhash.isEmpty()) Api.mobile("forumindex")
        return Session.current.formhash
    }

    suspend fun reply(tid: String, message: String, replyPid: String? = null, attachIds: List<String> = emptyList()): String {
        val form = linkedMapOf("formhash" to formhash(), "message" to message)
        if (replyPid != null) form["reppid"] = replyPid
        attachIds.forEach { form["attachnew[$it][description]"] = "" }
        val r = Api.mobile("sendreply", mapOf("tid" to tid, "replysubmit" to "yes"), post = form)
        return r.vars.str("pid").orEmpty()
    }

    suspend fun newThread(fid: String, subject: String, message: String, typeid: String?, attachIds: List<String>): String {
        val form = linkedMapOf("formhash" to formhash(), "subject" to subject, "message" to message, "allownoticeauthor" to "1")
        if (typeid != null) form["typeid"] = typeid
        attachIds.forEach { form["attachnew[$it][description]"] = "" }
        val r = Api.mobile("newthread", mapOf("fid" to fid, "topicsubmit" to "yes"), post = form)
        return r.vars.str("tid") ?: throw ApiException("发帖失败")
    }

    suspend fun recommend(tid: String) {
        Api.mobile("recommend", mapOf("tid" to tid, "hash" to formhash()))
    }

    suspend fun favThread(tid: String) {
        val fh = formhash()
        Api.mobile("favthread", mapOf("id" to tid, "favoritesubmit" to "yes", "formhash" to fh), post = mapOf("formhash" to fh))
    }

    suspend fun favForum(fid: String) {
        val fh = formhash()
        Api.mobile("favforum", mapOf("id" to fid, "favoritesubmit" to "yes", "formhash" to fh), post = mapOf("formhash" to fh))
    }

    suspend fun unFavorite(favid: String) {
        val text = Api.postForm(
            "home.php?mod=spacecp&ac=favorite&op=delete&favid=$favid&type=all&inajax=1",
            mapOf("formhash" to formhash(), "deletesubmit" to "true"),
        )
        if (!text.contains("操作成功")) throw ApiException("取消收藏失败")
    }

    suspend fun myThreads(page: Int, replies: Boolean): List<ThreadItem> {
        val p = mutableMapOf("page" to page.toString())
        if (replies) p["type"] = "reply"
        return Api.mobile("mythread", p).list<ThreadItem>("data")
    }

    suspend fun myFavThreads(page: Int): List<FavItem> = Api.mobile("myfavthread", mapOf("page" to page.toString())).list<FavItem>("list")
    suspend fun myFavForums(): List<FavItem> = Api.mobile("myfavforum").list<FavItem>("list")
    suspend fun notes(page: Int): List<NoteItem> = Api.mobile("mynotelist", mapOf("page" to page.toString())).list<NoteItem>("list")
    suspend fun pms(page: Int): List<PmItem> = Api.mobile("mypm", mapOf("page" to page.toString())).list<PmItem>("list")
    suspend fun pmView(touid: String): List<PmItem> = Api.mobile("mypm", mapOf("subop" to "view", "touid" to touid)).list<PmItem>("list")
    suspend fun publicPms(): List<PublicPm> = Api.mobile("publicpm").list<PublicPm>("list")

    suspend fun sendPm(touid: String, message: String) {
        Api.mobile("sendpm", mapOf("pmsubmit" to "yes", "touid" to touid), post = mapOf("formhash" to formhash(), "message" to message))
    }

    /** 当前用户组权限（forumindex 的 group 字段） */
    suspend fun myPerm(): GroupPerm? = Api.mobile("forumindex").decode<GroupPerm>("group")

    // ---------- 签到（k_misign，API.md §3.4） ----------

    suspend fun signInfo(): SignInfo {
        val html = Api.getText("plugin.php?id=k_misign:sign&mobile=2")
        val doc = Jsoup.parse(html, Api.BASE)
        doc.select("script,style").remove()
        val text = doc.text()
        fun grab(re: String) = Regex(re).find(text)?.groupValues?.get(1).orEmpty()
        val url = Regex("plugin\\.php\\?id=k_misign:sign&operation=qiandao&format=text&formhash=[0-9a-f]+").find(html)?.value
        return SignInfo(
            signed = text.contains("已签到") || text.contains("今日已签"),
            level = grab("签到等级\\s*(Lv\\.\\d+)"),
            rank = grab("今日排名\\s*(\\d+)"),
            continuous = grab("连续签到\\s*(\\d+)\\s*天"),
            total = grab("累计签到\\s*(\\d+)\\s*天"),
            signUrl = url,
        )
    }

    /** 返回服务器提示文字，例如“今日已签” */
    suspend fun sign(): String {
        val info = signInfo()
        val url = info.signUrl ?: "plugin.php?id=k_misign:sign&operation=qiandao&format=text&formhash=${formhash()}"
        val raw = Api.getText(url)
        val msg = raw.substringAfter("<![CDATA[", raw).substringBefore("]]>")
        return Jsoup.parse(msg).text().ifBlank { "签到请求已发送" }
    }

    /** 签到排行：每人一个 tbody，h4 里是 名字 / 时间 / 总天数，p 里是月天数和奖励（实测 2026-11） */
    suspend fun signRank(op: String = "today"): List<SignRank> {
        val raw = Api.getText("plugin.php?id=k_misign:sign&operation=list&op=$op")
        val html = raw.substringAfter("<![CDATA[", raw).substringBeforeLast("]]>")
        val doc = Jsoup.parse(html, Api.BASE)
        return doc.select("tbody[id^=autolist_]").mapNotNull { tb ->
            val h4 = tb.selectFirst("h4") ?: return@mapNotNull null
            val user = h4.selectFirst("a")?.text()?.trim().orEmpty()
            if (user.isEmpty()) return@mapNotNull null
            val spans = h4.select("span")
            val time = spans.firstOrNull { !it.hasClass("y") }?.text()?.replace('\u00A0', ' ')?.trim().orEmpty()
            val total = spans.firstOrNull { it.hasClass("y") }?.text()?.trim().orEmpty()
            val detail = listOf(total, tb.selectFirst("p")?.text()?.trim().orEmpty()).filter { it.isNotEmpty() }.joinToString(" · ")
            SignRank(user, time, detail)
        }
    }

    // ---------- 上传（swfupload，API.md §2.12 实测） ----------

    private var uploadHash: Pair<String, String>? = null

    private suspend fun uploadAuth(fid: String, force: Boolean): Pair<String, String> {
        if (!force) uploadHash?.let { return it }
        val html = Api.getText("forum.php?mod=post&action=newthread&fid=$fid&mobile=2")
        val m = Regex("uploadformdata:\\{uid:\"(\\d+)\", hash:\"([0-9a-f]{32})\"\\}").find(html)
            ?: throw ApiException("取不到上传凭证，可能没有在这个版块上传的权限")
        return (m.groupValues[1] to m.groupValues[2]).also { uploadHash = it }
    }

    suspend fun uploadImage(fid: String, fileName: String, mime: String, bytes: ByteArray): UploadResult {
        for (attempt in 0..1) {
            val (uid, hash) = uploadAuth(fid, force = attempt > 0)
            val text = Api.postMultipart(
                "misc.php?mod=swfupload&action=swfupload&operation=upload&fid=$fid&inajax=1&simple=2",
                mapOf("uid" to uid, "hash" to hash), "Filedata", fileName, mime, bytes,
            ).trim()
            // DISCUZUPLOAD|0|0|aid|-1|path|name|0
            if (text.startsWith("DISCUZUPLOAD|")) {
                val parts = text.split("|")
                if (parts.getOrNull(1) == "0" && parts.size > 5) {
                    return UploadResult(parts[3], Api.BASE + "data/attachment/forum/" + parts[5])
                }
                throw ApiException("上传失败（错误码 ${parts.getOrNull(1)}）")
            }
            // 空响应 = hash 失效，重新取一次（实测）
        }
        throw ApiException("上传失败，服务器没有返回结果")
    }

    /**
     * tid -> 版块名 映射。
     * newthreads 返回项不含 fid，没法直接拿版块；导读页每条都带版块链接，
     * 解析一次做映射（实测 2026-12）。
     */
    suspend fun tidForumMap(): Map<String, String> {
        val out = HashMap<String, String>()
        runCatching {
            val doc = Jsoup.parse(Api.getText("forum.php?mod=guide&view=new&mobile=2"), Api.BASE)
            for (box in doc.select(".mmlist_li_box")) {
                val a = box.selectFirst("h2 a[href*=thread-]") ?: continue
                val tid = Regex("thread-(\\d+)-").find(a.attr("href"))?.groupValues?.get(1) ?: continue
                val forumA = box.parent()?.selectFirst("a[href*=forum-]")
                    ?: box.parent()?.previousElementSibling()?.selectFirst("a[href*=forum-]")
                val name = forumA?.text()?.trim().orEmpty()
                if (name.isNotEmpty()) out[tid] = name
            }
        }
        return out
    }

    // ---------- 关注 / 加好友 / 拉黑（spacecp 网页接口） ----------
    private suspend fun spacecp(ac: String, uid: String, extra: Map<String, String> = emptyMap(), op: String = "add"): String {
        val form = HashMap<String, String>()
        form["formhash"] = Session.current.formhash
        form["uid"] = uid
        form.putAll(extra)
        val html = Api.postForm(Api.BASE + "home.php?mod=spacecp&ac=$ac&op=$op&uid=$uid&inajax=1&mobile=2", form)
        if (html.contains("Access Denied")) return "站点未开放此功能"
        val body = html.substringAfter("<![CDATA[", html).substringBeforeLast("]]>").ifBlank { html }
        val doc = Jsoup.parse(body)
        val text = doc.text()
        val msg = doc.selectFirst(".alert_info, .alert_error, #messagetext")?.text()?.trim()
        if (!msg.isNullOrBlank()) return msg
        return when {
            text.contains("等待验证") || text.contains("请求已发送") || text.contains("已发送好友请求") -> "好友请求已发送，等待对方通过"
            text.contains("不能添加") || text.contains("不允许") || text.contains("已经") -> "无法添加（可能已是好友或在对方黑名单）"
            text.contains("访问权限") || text.contains("没有权限") -> "没有权限执行该操作"
            else -> if (ac == "friend") "好友请求已提交，可在「我的→好友」确认" else "已提交"
        }
    }

    /** 「我的-更多」按类型解析成原生行（标题+描述），供原生页面渲染 */
    suspend fun moreRows(kind: String): List<PageRow> {
        val path = when (kind) {
            "medal" -> "home.php?mod=medal&mobile=2"
            "task" -> "home.php?mod=task&mobile=2"
            "magic" -> "home.php?mod=magic&mobile=2"
            "group" -> "group.php?mod=index&mobile=2"
            "credit" -> "home.php?mod=spacecp&ac=plugin&op=credit&id=boan_buycredit:buycredit&mobile=2"
            else -> "home.php?mod=spacecp&mobile=2"
        }
        val doc = Jsoup.parse(Api.getText(path), Api.BASE)
        val out = ArrayList<PageRow>()
        fun add(t: String, d: String, href: String = "") {
            val tt = t.trim(); if (tt.length !in 2..60) return
            if (out.any { it.title == tt }) return
            out.add(PageRow(tt, d.trim(), href))
        }
        when (kind) {
            "medal" -> for (t in doc.select(".tit")) {
                add(ElementClean(t), t.parent()?.selectFirst(".txt, .f_d")?.let { ElementClean(it) }.orEmpty())
            }
            "task" -> for (t in doc.select(".post_tit")) {
                val row = t.closest("li") ?: t.parent()
                val title = ElementClean(t)
                val desc = row?.text()?.replace(title, "")?.trim()?.take(60).orEmpty()
                val apply = row?.select("a[href]")?.firstOrNull { it.attr("href").contains("do=apply") }?.attr("href")
                val id = row?.select("a[href]")?.firstOrNull { it.attr("href").contains("task") && it.attr("href").contains("id=") }?.attr("href")
                    ?.let { Regex("id=(\\d+)").find(it)?.groupValues?.get(1) }
                add(title, desc, apply ?: if (id != null) "home.php?mod=task&do=apply&id=$id&mobile=2" else "")
            }
            "magic" -> for (t in doc.select(".post_tit")) {
                val row = t.closest("li") ?: t.parent()
                val title = ElementClean(t)
                val desc = row?.text()?.replace(title, "")?.trim()?.take(60).orEmpty()
                val mid = row?.select("a[href]")?.firstOrNull { it.attr("href").contains("operation=buy") && it.attr("href").contains("mid=") }?.attr("href")
                    ?.let { Regex("mid=([A-Za-z0-9_:]+)").find(it)?.groupValues?.get(1) }
                add(title, desc, if (mid != null) "magicbuy:$mid" else "")
            }
            "group" -> for (t in doc.select(".comiis_tm")) {
                val row = t.closest("li") ?: t.parent()
                val join = row?.select("a[href]")?.firstOrNull { it.attr("href").contains("action=join") }?.attr("href")
                val fid = (join ?: row?.selectFirst("a[href^=forum-]")?.attr("href"))
                    ?.let { Regex("(?:fid=|forum-)(\\d+)").find(it)?.groupValues?.get(1) }
                add(ElementClean(t), "", if (fid != null) "groupjoin:$fid" else "")
            }
            else -> {
                for (a in doc.select("a[href*=mod=spacecp], a[href*=mod=task], a[href*=mod=medal], a[href*=mod=magic]")) add(ElementClean(a), "")
            }
        }
        if (out.isEmpty()) return pageRows(path)
        return out.take(60)
    }

    /** 「我的-更多」各功能页：抓页面里的条目链接，供原生列表渲染（不打开 WebView） */
    suspend fun pageRows(path: String): List<PageRow> {
        val doc = Jsoup.parse(Api.getText(path), Api.BASE)
        val out = LinkedHashMap<String, PageRow>()
        val keys = listOf("thread-", "mod=task", "mod=medal", "mod=magic", "mod=space", "group.php", "mod=spacecp", "plugin.php", "mod=follow")
        for (a in doc.select("a[href]")) {
            val href = a.attr("href")
            if (keys.none { href.contains(it) }) continue
            if (href.startsWith("javascript")) continue
            val t = ElementClean(a).replace(Regex("\\s+"), " ")
            if (t.length !in 2..40) continue
            if (t in out) continue
            out[t] = PageRow(t, "", href)
        }
        return out.values.take(80).toList()
    }

    /** 执行一个页面内的动作链接（自动补 formhash），返回站点提示或通用结果 */
    suspend fun runAction(url: String): String {
        var u = url.replace("&amp;", "&")
        if (u.startsWith("./")) u = u.substring(2)
        val full = if (u.startsWith("http")) u else Api.BASE + u.removePrefix("/")
        val withHash = if (full.contains("formhash=")) full else full + (if (full.contains("?")) "&" else "?") + "formhash=" + Session.current.formhash
        val html = runCatching { Api.getText(withHash) }.getOrNull().orEmpty()
        val body = html.substringAfter("<![CDATA[", html).substringBeforeLast("]]>").ifBlank { html }
        val text = Jsoup.parse(body).text()
        val msg = Jsoup.parse(body).selectFirst(".alert_info, .alert_error, #messagetext")?.text()?.trim()
        if (!msg.isNullOrBlank()) return msg
        return when {
            text.contains("成功") -> "操作成功"
            html.contains("Access Denied") -> "没有权限"
            else -> "已提交"
        }
    }

    /**
     * 取附件字节。Discuz 附件链接的 aid 带签名(base64)，纯数字 aid 会被拒；
     * 依次尝试：直链路径 → 帖子页里的真实带签名链接 → 纯 aid，遇到 HTML 报错页就换下一种。
     */
    suspend fun fetchAttachment(tid: String, aid: String, attachmentPath: String): ByteArray {
        val candidates = ArrayList<String>()
        if (attachmentPath.isNotBlank()) {
            val p = attachmentPath.trimStart('/').removePrefix("./")
            candidates += if (p.startsWith("data/")) p else "data/attachment/forum/$p"
        }
        runCatching {
            val html = Api.getText("forum.php?mod=viewthread&tid=$tid&page=1&mobile=2")
            val re = Regex("href=\"([^\"]*mod=attachment[^\"]*)\"")
            for (m in re.findAll(html)) {
                val href = m.groupValues[1].replace("&amp;", "&")
                val ap = Regex("[?&]aid=([^&\"]+)").find(href)?.groupValues?.get(1) ?: continue
                val decoded = runCatching {
                    String(android.util.Base64.decode(android.net.Uri.decode(ap), android.util.Base64.DEFAULT))
                }.getOrNull().orEmpty()
                if (decoded.substringBefore('|') == aid) { candidates += href; break }
            }
        }
        candidates += "forum.php?mod=attachment&aid=$aid"
        var last: ByteArray? = null
        for (u in candidates.distinct()) {
            val bytes = runCatching { Api.getBytes(u) }.getOrNull() ?: continue
            val head = String(bytes.copyOfRange(0, minOf(64, bytes.size)))
            val isHtml = head.trimStart().startsWith("<") || head.contains("html")
            if (!isHtml) return bytes
            last = bytes
        }
        last?.let { return it }
        throw ApiException("附件下载失败", "attach")
    }

    /** 购买付费主题（实测：forum.php?mod=misc&action=pay&paysubmit=yes 返回「主题购买成功」） */
    suspend fun buyThread(tid: String): String {
        val fh = formhash()
        val text = Api.postForm(
            "forum.php?mod=misc&action=pay&paysubmit=yes&infloat=yes&inajax=1&mobile=2",
            mapOf("formhash" to fh, "referer" to (Api.BASE + "./"), "tid" to tid, "handlekey" to "", "paysubmit" to "提交"),
        )
        val body = text.substringAfter("<![CDATA[", text).substringBefore("]]>").ifBlank { text }
        val msg = runCatching { org.jsoup.Jsoup.parse(body).text() }.getOrDefault(body).trim()
        return when {
            msg.contains("成功") -> msg
            msg.contains("已经购买") || msg.contains("已购买") -> "您已经购买过该主题"
            msg.isBlank() -> "购买请求已提交"
            else -> throw ApiException(msg, "buy")
        }
    }

    /** 加入兴趣圈（fid）：POST formhash+fid+joinsubmit，实测返回成功页 */
    /** 购买道具：POST formhash/operation/mid/magicnum/operatesubmit（字段实测自购买页） */
    suspend fun buyMagic(mid: String): String {
        val form = mapOf(
            "formhash" to Session.current.formhash,
            "operation" to "buy",
            "mid" to mid,
            "magicnum" to "1",
            "operatesubmit" to "1",
        )
        val html = runCatching { Api.postForm(Api.BASE + "home.php?mod=magic&action=shop&operation=buy&mid=$mid&mobile=2", form) }.getOrNull().orEmpty()
        val text = Jsoup.parse(html).text()
        return when {
            text.contains("Access Denied") -> "没有权限"
            text.contains("不足") -> "星币不足"
            text.contains("成功") || text.contains("购买") -> "已购买"
            else -> "已提交"
        }
    }

    suspend fun joinGroup(fid: String): String {
        val form = mapOf("formhash" to Session.current.formhash, "fid" to fid, "joinsubmit" to "1")
        val html = runCatching { Api.postForm(Api.BASE + "forum.php?mod=group&action=join&fid=$fid&mobile=2", form) }.getOrNull().orEmpty()
        val text = Jsoup.parse(html).text()
        return when {
            text.contains("Access Denied") -> "没有权限"
            text.contains("已经加入") || text.contains("已加入") -> "已加入该圈子"
            text.contains("成功") || text.contains("加入") -> "已加入圈子"
            else -> "已提交"
        }
    }

    /** 关注/取消：资料页(do=profile)里有 ac=follow&op=add/del&hash=&fuid= 真实链接，原样请求即可 */
    suspend fun followUser(uid: String): String {
        val prof = Api.getText("home.php?mod=space&uid=$uid&do=profile&mobile=2")
        val m = Regex("href=\"([^\"]*ac=follow[^\"]*)\"", RegexOption.IGNORE_CASE).find(prof)
        val link = m?.groupValues?.get(1)?.replace("&amp;", "&") ?: return "该用户暂不支持关注"
        val isAdd = link.contains("op=add")
        val res = runCatching { Api.getText(link) }.getOrNull().orEmpty()
        return when {
            res.contains("Access Denied") -> "没有权限"
            else -> if (isAdd) "已收听" else "已取消收听"
        }
    }

    /** 关注/取消关注（开关式）：GET do=follow，再用「我的关注」列表确认状态 */
    suspend fun toggleFollow(uid: String): String {
        Api.getText("home.php?mod=follow&do=follow&uid=$uid&inajax=1&formhash=" + Session.current.formhash)
        val list = runCatching { Api.getText("home.php?mod=follow&do=following&uid=" + Session.current.uid + "&mobile=2") }.getOrNull().orEmpty()
        val following = list.contains("space-uid-$uid") || list.contains("uid=$uid")
        return if (following) "已收听" else "已取消收听"
    }

    /** 加好友请求 */
    suspend fun addFriend(uid: String): String {
        val form = mapOf("formhash" to Session.current.formhash, "uid" to uid)
        runCatching { Api.postForm(Api.BASE + "home.php?mod=spacecp&ac=friend&op=request&uid=$uid&inajax=1&mobile=2", form) }
        return "好友请求已发送"
    }

    /** 拉黑 */
    suspend fun blockUser(uid: String): String {
        val form = mapOf("formhash" to Session.current.formhash, "uid" to uid)
        runCatching { Api.postForm(Api.BASE + "home.php?mod=spacecp&ac=blacklist&op=add&uid=$uid&inajax=1&mobile=2", form) }
        return "已加入黑名单"
    }
    /**
     * 首页「最新」：直接解析导读页（forum.php?mod=guide&view=new）。
     * 每条都带版块名，避免 newthreads 无 fid 导致版块时有时无（实测 2026-12）。
     */
    suspend fun guideThreads(page: Int): List<GuideThread> {
        val html = Api.getText("forum.php?mod=guide&view=newthread&index=1&mobile=2&page=$page")
        val doc = Jsoup.parse(html, Api.BASE)
        // 每条 = li.forumlist_li：作者/时间在外层顶部，正文与图片在 .mmlist_li_box，版块与数据在底部
        return doc.select("li.forumlist_li").mapNotNull { li ->
            val box = li.selectFirst(".mmlist_li_box") ?: li
            val a = box.selectFirst("h2 a[href*=thread-]") ?: li.selectFirst("h2 a[href*=thread-]") ?: return@mapNotNull null
            val tid = Regex("thread-(\\d+)-").find(a.attr("href"))?.groupValues?.get(1) ?: return@mapNotNull null
            val title = ElementClean(a).ifBlank { return@mapNotNull null }
            val uid = li.selectFirst("a[href*=space][href*=uid=], a[href*=uid=]")
                ?.let { Regex("uid=(\\d+)").find(it.attr("href"))?.groupValues?.get(1) }.orEmpty()
            val nums = li.select(".comiis_xznalist_bottom span.comiis_tm").map { it.text().replace(PUA, "").trim() }
            GuideThread(
                tid = tid,
                title = title,
                summary = (box.selectFirst(".list_body") ?: box.selectFirst("a.f_b"))?.text()?.replace(PUA, "")?.trim().orEmpty(),
                forum = PUA.replace(li.selectFirst(".comiis_xznalist_bk a[href*=forum-]")?.text() ?: guideForum(box), "").trim(),
                author = li.selectFirst(".top_user")?.text()?.trim().orEmpty(),
                authorId = uid,
                time = li.selectFirst(".f_d")?.text()?.trim().orEmpty(),
                replies = nums.getOrNull(1)?.takeIf { it.isNotEmpty() } ?: "0",
                views = nums.getOrNull(2)?.takeIf { it.isNotEmpty() } ?: "0",
                images = box.select("img[src*=data/attachment]").mapNotNull { it.attr("src").takeIf { u -> u.isNotBlank() } }
                    .map { if (it.startsWith("http")) it else Api.BASE + it.removePrefix("./") }
                    .distinct().take(3),
            )
        }
    }


    /** 他人回复列表：解析空间回复页（home.php?mod=space&uid=&do=thread&type=reply），实测登录后可用 */
    suspend fun userReplies(uid: String, page: Int): List<UserReply> {
        val html = Api.getText("home.php?mod=space&uid=$uid&do=thread&view=me&type=reply&mobile=2&page=$page")
        val doc = Jsoup.parse(html, Api.BASE)
        return doc.select(".mmlist_li_box").mapNotNull { box ->
            val a = box.selectFirst("h2 a[href*=thread-]") ?: return@mapNotNull null
            val tid = Regex("thread-(\\d+)-").find(a.attr("href"))?.groupValues?.get(1) ?: return@mapNotNull null
            val title = ElementClean(a).ifBlank { return@mapNotNull null }
            UserReply(
                tid = tid,
                title = title,
                summary = box.selectFirst("a.f_b")?.text()?.replace(PUA, "")?.trim().orEmpty(),
                time = box.selectFirst(".f_d")?.text()?.trim().orEmpty(),
            )
        }
    }


}
/** 导读页条目（自带版块名，供首页最新流使用） */
data class GuideThread(
    val tid: String,
    val title: String,
    val summary: String,
    val forum: String,
    val author: String,
    val authorId: String = "",
    val time: String,
    val replies: String = "0",
    val views: String = "0",
    val images: List<String> = emptyList(),
)

/** 去掉导读/列表标题里的字体图标（私用区字符）与图标元素，避免显示成空白方块 */
private val PUA = Regex("[\\uE000-\\uF8FF]")
private fun cleanGuideText(src: String): String =
    PUA.replace(Jsoup.parse(src).text(), "").trim()

fun ElementClean(e: org.jsoup.nodes.Element): String {
    val c = e.clone()
    c.select("i, .comiis_font, .f_f, .bg_a, .bg_del").remove()
    return PUA.replace(c.text(), "").replace(Regex("\\s+"), " ").trim()
}

/** 他人回复列表条目 */
data class UserReply(val tid: String, val title: String, val summary: String, val time: String)
data class PageRow(val title: String, val desc: String, val href: String)

private fun guideForum(box: org.jsoup.nodes.Element): String {
    val scope = box.parent()
    val a = scope?.selectFirst("a[href*=forum-]")
        ?: box.previousElementSibling()?.selectFirst("a[href*=forum-]")
        ?: scope?.previousElementSibling()?.selectFirst("a[href*=forum-]")
    return a?.text()?.trim().orEmpty()
}

