package com.sayanthrock.githubrock.ui.screens

import androidx.lifecycle.ViewModel
import com.sayanthrock.githubrock.data.feed.BookmarkStore
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.StateFlow
import javax.inject.Inject

/**
 * Shared Hilt ViewModel bridging [BookmarkStore] to Home, Explore,
 * Repositories, and Profile for the 2027 Hold-to-Book interaction and
 * Live Island updates.
 */
@HiltViewModel
class BookmarkActionViewModel @Inject constructor(
    private val bookmarkStore: BookmarkStore,
) : ViewModel() {
    val bookmarks: StateFlow<Set<String>> = bookmarkStore.bookmarks

    fun isBookmarked(fullName: String): Boolean = bookmarkStore.isBookmarked(fullName)

    fun setBookmarked(fullName: String, bookmarked: Boolean): Boolean =
        bookmarkStore.setBookmarked(fullName, bookmarked)

    fun toggle(fullName: String): Boolean = bookmarkStore.toggle(fullName)
}
