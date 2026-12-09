package com.elsewheremusic.app.ui.night

internal data class NightPageStack<T>(val entries: List<T> = emptyList()) {
  val top: T? get() = entries.lastOrNull()
  val previous: T? get() = entries.getOrNull(entries.lastIndex - 1)

  fun push(page: T): NightPageStack<T> =
    if (entries.isNotEmpty() && page == top) this else NightPageStack(entries + page)

  fun pop(): NightPageStack<T> =
    if (entries.isEmpty()) this else NightPageStack(entries.dropLast(1))
}

internal fun wrapTabIndex(index: Int, step: Int, tabCount: Int): Int =
  (index + step).mod(tabCount)
