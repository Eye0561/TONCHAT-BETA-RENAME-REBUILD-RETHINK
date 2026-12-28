package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties

object StoryMediaType {
    const val TEXT_GRADIENT = "TEXT_GRADIENT"
    const val PHOTO = "PHOTO"
}

object StoryFontStyle {
    const val CLEAN = "clean"
    const val BOLD = "bold"
    const val MONO = "mono"
    const val SERIF = "serif"

    val all = listOf(CLEAN, BOLD, MONO, SERIF)
}

object StoryTextAlign {
    const val LEFT = "left"
    const val CENTER = "center"
    const val RIGHT = "right"

    val all = listOf(LEFT, CENTER, RIGHT)
}

@Keep
@IgnoreExtraProperties
data class StoryItem(
    val id: String = "",
    val authorUid: String = "",
    val authorName: String = "",
    val authorAvatarColorIndex: Int = 0,
    val authorBorderId: String = "classic",
    val authorBadges: List<String> = emptyList(),
    val text: String = "",
    val mediaType: String = StoryMediaType.TEXT_GRADIENT,
    val gradientIndex: Int = 0,
    val fontStyle: String = StoryFontStyle.CLEAN,
    val textAlign: String = StoryTextAlign.CENTER,
    val mediaBase64: String? = null,
    val viewersList: List<String> = emptyList(),
    val reactions: Map<String, String> = emptyMap(),
    val viewerTimestamps: Map<String, Long> = emptyMap(),
    val createdAtLong: Long = System.currentTimeMillis(),
    val expiresAtLong: Long = System.currentTimeMillis() + 86_400_000L,
) {
    @get:Exclude
    val storyId: String
        get() = id

    @get:Exclude
    val textContent: String
        get() = text
}
