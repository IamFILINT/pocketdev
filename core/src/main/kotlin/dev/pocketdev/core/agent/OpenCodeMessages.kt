package dev.pocketdev.core.agent

/**
 * The source of a file attachment. Either `inline` (bytes included) or `uri`
 * (server reads the file at the given URI). Matches OpenCode `PromptInput.FileSource`.
 */
data class PromptFileSource(
    val type: String, // "inline" or "uri"
    val uri: String? = null,
)

/** Optional mention metadata for an attachment. */
data class PromptMention(
    val start: Int,
    val end: Int,
    val text: String,
)

/**
 * A file attached to a prompt. Inline sources carry the data inline; URI sources
 * reference server-side or remote locations (`PromptInput.FileAttachment`).
 */
data class PromptFile(
    val uri: String,
    val source: PromptFileSource? = null,
    val name: String? = null,
    val description: String? = null,
    val mention: PromptMention? = null,
)

/** An agent attachment on a prompt (`AgentAttachment`). Uses `name` not `id`. */
data class PromptAgent(
    val name: String,
    val mention: PromptMention? = null,
)

/** A skill attachment on a prompt (`SkillAttachment`). */
data class PromptSkill(
    val id: String,
    val mention: PromptMention? = null,
)

/** One message in a session transcript, projected from the V2 server response. */
data class SessionMessage(
    val id: String,
    val type: String,
    val text: String?,
    val contentType: String? = null,
    val native: Map<String, Any>? = null,
    val timeCreated: Long? = null,
) {
    val isUser: Boolean get() = type == "user"
    val isAssistant: Boolean get() = type == "assistant"
}

/** One page of `GET /api/session/:sessionID/message`. */
data class MessagePage(
    val messages: List<SessionMessage>,
    val cursor: String? = null,
    val hasNext: Boolean = false,
    val hasPrevious: Boolean = false,
)