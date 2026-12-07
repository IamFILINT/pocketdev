package dev.pocketdev.core.agent

import dev.pocketdev.core.settings.AgentModelSelection

/**
 * Session operations PocketDev needs from a running OpenCode server.
 *
 * Extracted so UI coordinators can be exercised with fakes on the JVM or emulator
 * without a live agent; [OpenCodeApiClient] is the production implementation.
 */
interface OpenCodeSessionApi {

    /** `GET /api/session`. */
    fun listSessions(limit: Int = 50): List<OpenCodeSession>

    /** `POST /api/session`. */
    fun createSession(
        title: String? = null,
        model: AgentModelSelection? = null,
    ): OpenCodeSession

    /** `POST /api/session/{id}/model`. */
    fun switchModel(
        sessionId: String,
        model: AgentModelSelection,
    )

    /** `POST /api/session/{id}/prompt`. */
    fun prompt(sessionId: String, text: String): String

    /**
     * `POST /api/session/{id}/prompt` with full V2 payload.
     * @param id Optional client-generated message ID (server will assign if omitted).
     * @param files Optional file attachments.
     * @param agents Optional agent attachments.
     * @param skills Optional skill attachments.
     * @param metadata Optional arbitrary metadata.
     * @param delivery Delivery mode: "steer" (default), "schedule", or "fork".
     * @param resume Whether to resume execution after admitting the prompt (default true).
     */
    fun prompt(
        sessionId: String,
        text: String,
        id: String? = null,
        files: List<PromptFile>? = null,
        agents: List<PromptAgent>? = null,
        skills: List<PromptSkill>? = null,
        metadata: Map<String, Any>? = null,
        delivery: String? = null,
        resume: Boolean? = null,
    ): String

    /** `GET /api/session/{id}/message`. */
    fun listMessages(sessionId: String, cursor: String? = null, types: List<String>? = null): MessagePage

    /** `POST /api/session/{id}/permission/{requestID}/reply`. */
    fun replyPermission(sessionId: String, requestId: String, decision: PermissionDecision)

    /**
     * Streams `GET /api/event`, delivering each parsed event to [onEvent] until the
     * handler returns false or the server closes the stream. Blocking.
     */
    fun streamEvents(sessionId: String? = null, onEvent: (ServerSentEvent) -> Boolean): Int
}
