package com.example.ytmp3

/** 新しいものから max 個だけ覚える。あふれた古いものを返す(同じものをもう一度入れたら、いちばん新しい扱い) */
class NewestOnly<T>(private val max: Int) {
    private val items = LinkedHashSet<T>()

    @Synchronized
    fun push(item: T): List<T> {
        items.remove(item)
        items.add(item)
        val old = items.take((items.size - max).coerceAtLeast(0))
        items.removeAll(old.toSet())
        return old
    }
}
