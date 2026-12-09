package com.example.comnhalacanh.ui.ai

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.comnhalacanh.ui.home.normalizeSearch
import kotlinx.coroutines.delay

enum class AiTurnStatus { Pending, Complete, Unavailable }
enum class DemoReplyKind { Meal, Ingredients, Tips, Unavailable }
data class DemoReply(val kind: DemoReplyKind, val recipeIds: List<String> = emptyList())
data class AiTurn(val id: Int, val prompt: String, val status: AiTurnStatus, val fallback: Boolean = false)

/** Deterministic local examples, not an AI inference or a personalized recommendation. */
fun sampleAiReply(prompt: String, fallback: Boolean = false): DemoReply {
    val text = normalizeSearch(prompt)
    if (fallback || "hom nay" in text || "bua com" in text) {
        return DemoReply(DemoReplyKind.Meal, listOf("thit-kho-trung", "canh-rau-ngot"))
    }
    if ("meo" in text || "xanh gion" in text) return DemoReply(DemoReplyKind.Tips, listOf("rau-muong"))
    val ingredients = listOf(
        "thit-kho-trung" to listOf("thit", "heo", "trung"),
        "canh-rau-ngot" to listOf("rau ngot", "tom"),
        "rau-muong" to listOf("rau muong"),
        "dau-hu" to listOf("dau hu", "dau phu", "ca chua"),
    )
    val searchable = " " + text.replace(Regex("[^a-z0-9 ]"), " ").replace(Regex("\\s+"), " ") + " "
    val ids = ingredients.filter { (_, aliases) -> aliases.any { " $it " in searchable } }.map { it.first }
    return if (ids.isEmpty()) DemoReply(DemoReplyKind.Unavailable) else DemoReply(DemoReplyKind.Ingredients, ids)
}

@Stable
class AiConversation(draft: String = "", turns: List<AiTurn> = emptyList(), nextId: Int = 0) {
    var draft by mutableStateOf(draft)
        private set
    var turns by mutableStateOf(turns)
        private set
    private var nextId = nextId
    val pending: AiTurn? get() = turns.lastOrNull()?.takeIf { it.status == AiTurnStatus.Pending }
    val full: Boolean get() = turns.size >= MAX_TURNS
    val canSend: Boolean get() = draft.isNotBlank() && pending == null && !full

    fun edit(value: String) { draft = value.take(MAX_LENGTH) }
    fun send(prompt: String = draft) {
        if (pending != null || full || prompt.isBlank()) return
        turns = turns + AiTurn(nextId++, prompt.trim().take(MAX_LENGTH), AiTurnStatus.Pending)
        draft = ""
    }
    fun finish(id: Int) {
        val turn = pending?.takeIf { it.id == id } ?: return
        val reply = sampleAiReply(turn.prompt, turn.fallback)
        turns = turns.dropLast(1) + turn.copy(status = if (reply.kind == DemoReplyKind.Unavailable) AiTurnStatus.Unavailable else AiTurnStatus.Complete)
    }
    fun retry(id: Int) {
        val turn = turns.lastOrNull()?.takeIf { it.id == id && it.status == AiTurnStatus.Unavailable } ?: return
        turns = turns.dropLast(1) + turn.copy(status = AiTurnStatus.Pending, fallback = true)
    }
    fun reset() { turns = emptyList(); draft = "" }

    companion object {
        const val MAX_LENGTH = 500
        const val MAX_TURNS = 20
        // Bounded saved state; prompts and answers are never sent over a network.
        val Saver = listSaver<AiConversation, String>(
            save = { state -> listOf(state.draft, state.nextId.toString()) + state.turns.flatMap { listOf(it.id.toString(), it.prompt, it.status.name, it.fallback.toString()) } },
            restore = { values -> AiConversation(values[0], values.drop(2).chunked(4).map { AiTurn(it[0].toInt(), it[1], AiTurnStatus.valueOf(it[2]), it[3].toBoolean()) }, values[1].toInt()) },
        )
    }
}

@Composable
fun rememberAiConversation(): AiConversation {
    val state = rememberSaveable(saver = AiConversation.Saver) { AiConversation() }
    val pendingId = state.pending?.id
    LaunchedEffect(pendingId) {
        if (pendingId != null) {
            delay(800) // Local preview of the replying state; no simulated network request.
            state.finish(pendingId)
        }
    }
    return state
}
