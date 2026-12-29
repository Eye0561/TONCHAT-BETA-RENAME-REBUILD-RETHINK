package com.example.data.ai

import android.util.Log
import com.example.data.local.MessageEntity
import com.example.data.local.MessageType
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.Schema
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import org.json.JSONObject
import java.util.Locale

private const val TAG = "GeminiAiRepo"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

class GeminiAiRepository {

    private val smartReplySchema = Schema.obj(
        properties = mapOf(
            "replies" to Schema.array(
                items = Schema.string(description = "Short natural chat reply under 45 characters"),
                description = "Up to 3 concise suggested replies to the recent chat context",
            ),
        ),
    )

    private fun smartReplyConfig(level: ThinkingLevel) = generationConfig {
        responseMimeType = "application/json"
        responseSchema = smartReplySchema
        maxOutputTokens = 4096
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primarySmartReplyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = smartReplyConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackSmartReplyModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = smartReplyConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun translateConfig(level: ThinkingLevel) = generationConfig {
        maxOutputTokens = 2048
        thinkingConfig = thinkingConfig {
            thinkingLevel = level
        }
    }

    private val primaryTranslateModel by lazy {
        Firebase.ai.generativeModel(
            modelName = PRIMARY_MODEL,
            generationConfig = translateConfig(ThinkingLevel.LOW),
        )
    }

    private val fallbackTranslateModel by lazy {
        Firebase.ai.generativeModel(
            modelName = FALLBACK_MODEL,
            generationConfig = translateConfig(ThinkingLevel.MINIMAL),
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T,
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; falling back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun generateSmartReplies(
        recentMessages: List<MessageEntity>,
        targetLanguageTag: String,
    ): Result<List<String>> {
        val relevant = recentMessages
            .filter { it.type != MessageType.SYSTEM }
            .takeLast(8)
        if (relevant.isEmpty()) {
            return Result.failure(IllegalStateException("Send or receive a message first to generate replies."))
        }

        val transcript = relevant.joinToString("\n") { msg ->
            val speaker = if (msg.isFromMe) "Me" else msg.senderName.ifBlank { "Contact" }
            val snippet = when (msg.type) {
                MessageType.IMAGE -> "[Photo]"
                MessageType.FILE -> "[File: ${msg.attachmentName.orEmpty()}]"
                MessageType.VOICE -> "[Voice note]"
                MessageType.STICKER -> "[Sticker: ${msg.stickerLabel.orEmpty().ifBlank { msg.body }}]"
                else -> cleanReplyBody(msg.body).replace("\n", " ").take(240)
            }
            "$speaker: $snippet"
        }
        val langTag = targetLanguageTag.ifBlank { Locale.getDefault().language.ifBlank { "en" } }
        val langName = Locale.forLanguageTag(langTag).getDisplayLanguage(Locale.ENGLISH).ifBlank { "English" }

        val prompt = buildString {
            appendLine("Suggest 3 short, natural replies for \"Me\" to send next in this chat.")
            appendLine("Rules:")
            appendLine("- Each reply must be under 45 characters.")
            appendLine("- Match the conversation's language (default to $langName if unclear).")
            appendLine("- Be varied, helpful, and conversational. Avoid emojis unless fitting.")
            appendLine()
            appendLine("Recent messages:")
            append(transcript)
        }

        return try {
            val rawJson = runWithFallback(
                primary = primarySmartReplyModel,
                fallback = fallbackSmartReplyModel,
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString()
            }
            if (rawJson.isBlank()) {
                return Result.failure(IllegalStateException("Model returned an empty response."))
            }
            val parsed = JSONObject(rawJson)
            val repliesArray = parsed.optJSONArray("replies")
                ?: return Result.failure(IllegalStateException("Smart reply response was missing suggestions."))
            val suggestions = buildList {
                for (i in 0 until repliesArray.length()) {
                    val item = repliesArray.optString(i).trim()
                    if (item.isNotBlank()) add(item.take(48))
                }
            }.distinct().take(3)

            if (suggestions.isEmpty()) {
                Result.failure(IllegalStateException("No reply suggestions were generated."))
            } else {
                Result.success(suggestions)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Smart reply generation timed out", e)
            Result.failure(IllegalStateException("Smart reply timed out. Please retry.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Smart reply generation failed", e)
            Result.failure(e)
        }
    }

    suspend fun translateMessage(
        text: String,
        targetLanguageTag: String,
    ): Result<String> {
        val cleaned = cleanReplyBody(text).trim()
        if (cleaned.isBlank()) {
            return Result.failure(IllegalStateException("Nothing to translate."))
        }
        val langTag = targetLanguageTag.ifBlank { Locale.getDefault().language.ifBlank { "en" } }
        val targetLangName = Locale.forLanguageTag(langTag)
            .getDisplayLanguage(Locale.ENGLISH)
            .ifBlank { "English" }

        val prompt = """
            Translate the following chat message into $targetLangName.
            Output ONLY the translated text without quotes, markdown, notes, or explanations.

            Message:
            $cleaned
        """.trimIndent()

        return try {
            val translated = runWithFallback(
                primary = primaryTranslateModel,
                fallback = fallbackTranslateModel,
            ) { model ->
                val buffer = StringBuilder()
                model.generateContentStream(prompt).collect { chunk ->
                    val delta = chunk.text
                    if (!delta.isNullOrEmpty()) {
                        buffer.append(delta)
                    }
                }
                buffer.toString().trim()
            }
            if (translated.isBlank()) {
                Result.failure(IllegalStateException("Translator returned an empty response."))
            } else {
                Result.success(translated)
            }
        } catch (e: TimeoutCancellationException) {
            Log.e(TAG, "Message translation timed out", e)
            Result.failure(IllegalStateException("Translation timed out. Please retry.", e))
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Log.e(TAG, "Message translation failed", e)
            Result.failure(e)
        }
    }

    companion object {
        fun resolveLanguageDisplayName(languageTag: String): String {
            val tag = languageTag.ifBlank { Locale.getDefault().language.ifBlank { "en" } }
            return Locale.forLanguageTag(tag)
                .getDisplayLanguage(Locale.getDefault())
                .replaceFirstChar { if (it.isLowerCase()) it.titlecase(Locale.getDefault()) else it.toString() }
                .ifBlank { "English" }
        }

        private fun cleanReplyBody(raw: String): String {
            if (!raw.startsWith("↩ ")) return raw
            val newlineIdx = raw.indexOf('\n')
            if (newlineIdx <= 2) return raw
            return raw.substring(newlineIdx + 1)
        }
    }
}
