package com.example.data.model

import androidx.compose.runtime.Immutable

@Immutable
data class StoryVideo(
    val file: String? = null,
    val coverImage: String? = null,
    val thumbnail: String? = null,
    val durationSeconds: Int? = null,
    val title: String? = null
) {
    val bestPosterUrl: String
        get() = coverImage?.takeIf { it.isNotBlank() }
            ?: thumbnail?.takeIf { it.isNotBlank() }
            ?: ""
}

@Immutable
data class StoryItem(
    val id: String,
    val description: String? = null,
    val cleanDescription: String? = null,
    val image: String? = null,
    val createdAt: String? = null,
    val category: String? = null,
    val storyType: String? = null,
    val postId: String? = null,
    val commentCount: Int? = null,
    val video: StoryVideo? = null
) {
    val displayText: String
        get() = cleanDescription?.trim()?.takeIf { it.isNotBlank() }
            ?: description?.trim().orEmpty()

    val displayImageUrl: String
        get() = image?.takeIf { it.isNotBlank() }
            ?: video?.bestPosterUrl.orEmpty()

    val playableVideoUrl: String?
        get() = video?.file?.trim()?.takeIf { it.isNotBlank() }

    val hasVideo: Boolean
        get() = playableVideoUrl != null
}

@Immutable
data class StoryChip(
    val id: String,
    val title: String,
    val queryParams: Map<String, String> = emptyMap()
)

@Immutable
data class StoryFeedPage(
    val items: List<StoryItem> = emptyList(),
    val nextPage: String? = null,
    val liteMode: Boolean? = null
)

@Immutable
data class StoryUiState(
    val items: List<StoryItem> = emptyList(),
    val chips: List<StoryChip> = emptyList(),
    val selectedChipId: String? = null,
    val nextPageUrl: String? = null,
    val liteMode: Boolean? = null,
    val isLoading: Boolean = false,
    val isRefreshing: Boolean = false,
    val isLoadingMore: Boolean = false,
    val isLoadingChips: Boolean = false,
    val hasLoadedOnce: Boolean = false,
    val errorMessage: String? = null,
    val chipsErrorMessage: String? = null,
    val paginationErrorMessage: String? = null,
    val isScreenOpen: Boolean = false,
    val focusedStoryId: String? = null,
    val seenStoryIds: Set<String> = emptySet()
)
