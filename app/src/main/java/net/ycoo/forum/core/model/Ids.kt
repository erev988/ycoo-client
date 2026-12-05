package net.ycoo.forum.core.model

/**
 * 强类型 ID。Discuz 里 tid / uid / fid / pid 全是裸字符串，极易互相传错
 * （例如 ThreadItem.authorid 与 Space.uid 同型）。用 value class 在编译期区分。
 * 运行时零开销；`.value` 取原始字符串。
 */
@JvmInline
value class Fid(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class Tid(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class Uid(val value: String) {
    override fun toString(): String = value
}

@JvmInline
value class Pid(val value: String) {
    override fun toString(): String = value
}
