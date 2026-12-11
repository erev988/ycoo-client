package net.ycoo.forum.core.model

/**
 * 主题类型（Discuz 的 `special` 字段）。
 *
 * 站点只有 0 和 3 实际出现过（实测 588 条列表记录：0 占 569，3 占 19，全部在悬赏问答版），
 * 但 Discuz 约定的取值一并映射出来，避免以后开投票/商品版块时又得改判定。
 */
enum class ThreadKind(val special: Int) {
    Normal(0),
    Poll(1),
    Goods(2),
    Bounty(3),
    Activity(4),
    Unknown(-1),
    ;

    /** 悬赏金额、投票选项、商品价格各有自己的字段语义，都不参与付费墙判定。 */
    val mayBePaywalled: Boolean get() = this == Normal || this == Unknown

    companion object {
        fun of(special: Int): ThreadKind = entries.firstOrNull { it.special == special } ?: Unknown
    }
}

/**
 * 帖子访问状态（值对象）。客户端唯一有真实不变量的业务点之一。
 *
 * 不变量：Locked 状态下不得渲染正文、不得取附件字节。
 * 最终裁判仍是服务端——这里只做前置拦截，避免无意义的请求与误导性展示。
 *
 * ## 为什么不再只看 price
 *
 * 站点的 `price` 字段是多义的：
 * - `special == 0` 且 `price > 0` → 真付费主题（星币购买）
 * - `special == 3` 且 `price` 任意 → **悬赏金额**，可以为负，与购买无关
 * - `price == -1` → 内部标记，不是价格
 *
 * 旧判定只要 `price > 0` 就当付费，于是悬赏问答区的帖子被标成「付费主题」，
 * 而网页端打开根本不需要购买。
 *
 * ## 三层判定
 *
 * 1. **类型**：只有 Normal 才可能收费；悬赏/投票/商品/活动一律 Free。
 * 2. **结算字段**：真付费主题一定带 `netprice`（实付金额），悬赏主题没有。
 *    这是服务端结构差异，不是猜文本。
 * 3. **正文占位**：真付费未购买时，正文被替换成「付费主题, 价格 N 星币」（13 字）。
 *    它只用来**确认**已由前两层判定的付费帖，用来决定 Locked 还是 Unlocked，
 *    不再单独决定「是不是付费」。
 */
sealed interface ThreadAccess {
    val allowsBody: Boolean
    val allowsAttachments: Boolean
    val kind: ThreadKind

    data class Free(override val kind: ThreadKind = ThreadKind.Normal) : ThreadAccess {
        override val allowsBody get() = true
        override val allowsAttachments get() = true
    }

    data class Locked(val price: Int, override val kind: ThreadKind = ThreadKind.Normal) : ThreadAccess {
        override val allowsBody get() = false
        override val allowsAttachments get() = false
    }

    data class Unlocked(val price: Int, override val kind: ThreadKind = ThreadKind.Normal) : ThreadAccess {
        override val allowsBody get() = true
        override val allowsAttachments get() = true
    }

    companion object {
        /** 服务端未购买时把正文换成这个占位（实测固定 13 字，中间是价格）。 */
        private val PAYWALL_BODY = Regex("""^付费主题\s*[,，]\s*价格\s*\d+\s*星币$""")

        /** 列表摘要里的占位，列表接口不分主题类型一律替换，**不能**用它判断付费。 */
        private const val LIST_PLACEHOLDER = "本内容购买后可见"

        /**
         * @param special      主题类型（Discuz special 字段）
         * @param price        主题 price 字段；悬赏帖这里是赏金，可正可负
         * @param netprice     实付金额字段是否出现；只有真付费主题才有
         * @param headMessage  楼主楼正文
         */
        fun of(
            special: Int,
            price: Int,
            netprice: Int?,
            headMessage: String,
        ): ThreadAccess {
            val kind = ThreadKind.of(special)

            // 第 1 层：非普通主题不收费
            if (!kind.mayBePaywalled) return Free(kind)
            // 价格 <= 0 不是付费（含 -1 这种内部标记）
            if (price <= 0) return Free(kind)

            // 第 2 层：没有结算字段就不是真付费——悬赏帖缺的正是这个
            if (netprice == null) return Free(kind)

            // 第 3 层：正文是占位文本说明还没买
            return if (isPaywallBody(headMessage)) Locked(price, kind) else Unlocked(price, kind)
        }

        /** 正文是否就是服务端的付费占位文本。 */
        fun isPaywallBody(message: String): Boolean =
            PAYWALL_BODY.matches(message.trim().replace("\u00A0", " ").trim())

        /**
         * 列表摘要是否被换成了「本内容购买后可见」。
         * 悬赏帖也会命中，所以**只能**用来抑制摘要展示，不能当作付费证据。
         */
        fun isListPlaceholder(summary: String): Boolean =
            summary.replace(" ", "").replace("\u00A0", "").contains(LIST_PLACEHOLDER)
    }
}

/** 列表卡片用的粗判定：只知道 special / price，不知道正文与 netprice。 */
fun threadMayBePaywalled(special: Int, price: Int): Boolean =
    ThreadKind.of(special).mayBePaywalled && price > 0

/**
 * 悬赏是否已结束（赏金已发放）。
 *
 * 实测结论：悬赏主题的 `price` 在发赏后变成负数（-6 到 -50），
 * 与网页版「悬赏已解决」逐条对应，fid=106 全 19 帖零例外。
 * 原始赏金要去 `special_reward.rewardprice` 取，那里不受结束状态影响。
 */
fun isBountySettled(special: Int, price: Int): Boolean =
    ThreadKind.of(special) == ThreadKind.Bounty && price < 0
