package net.ycoo.forum.ui

/**
 * 编辑页的初始内容暂存。
 *
 * 为什么不放路由参数：正文可能有几千字，塞进 URL 会超长并被转义得面目全非，
 * 还会进 back stack 快照。这里只在跳转前放一份，编辑页取走即清空。
 */
object EditSeed {
    data class Seed(val subject: String, val message: String)

    @Volatile
    private var seed: Seed? = null

    fun put(subject: String, message: String) {
        seed = Seed(subject, message)
    }

    /** 取出并清空（只应被消费一次，避免返回后又填回去）。 */
    fun take(): Seed? = seed.also { seed = null }
}
