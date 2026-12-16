package com.example.comnhalacanh.ui.ai

import androidx.compose.runtime.*
import androidx.compose.runtime.saveable.listSaver
import androidx.compose.runtime.saveable.rememberSaveable
import com.example.comnhalacanh.ui.home.normalizeSearch
import kotlinx.coroutines.delay

enum class AiTurnStatus { Pending, Complete, Unavailable }
enum class DemoReplyKind { Meal, Ingredients, Tips, Unavailable }
data class DemoReply(val kind: DemoReplyKind, val recipeIds: List<String> = emptyList(), val text: String? = null)
data class AiTurn(
    val id: Int, val prompt: String, val status: AiTurnStatus,
    val fallback: Boolean = false, val reply: DemoReply = sampleAiReply(prompt, fallback),
)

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
    fun send(prompt: String = draft, reply: DemoReply = sampleAiReply(prompt)) {
        if (pending != null || full || prompt.isBlank()) return
        turns = turns + AiTurn(nextId++, prompt.trim().take(MAX_LENGTH), AiTurnStatus.Pending, reply = reply)
        draft = ""
    }
    fun finish(id: Int) {
        val turn = pending?.takeIf { it.id == id } ?: return
        turns = turns.dropLast(1) + turn.copy(status = if (turn.reply.kind == DemoReplyKind.Unavailable) AiTurnStatus.Unavailable else AiTurnStatus.Complete)
    }
    fun retry(id: Int, reply: DemoReply = sampleAiReply("", fallback = true)) {
        val turn = turns.lastOrNull()?.takeIf { it.id == id && it.status == AiTurnStatus.Unavailable } ?: return
        turns = turns.dropLast(1) + turn.copy(status = AiTurnStatus.Pending, fallback = true, reply = reply)
    }
    fun reset() { turns = emptyList(); draft = "" }

    companion object {
        const val MAX_LENGTH = 500
        const val MAX_TURNS = 20
        // Bounded saved state; prompts and answers are never sent over a network.
        val Saver = listSaver<AiConversation, String>(
            save = { state ->
                listOf(state.draft, state.nextId.toString()) + state.turns.flatMap { turn ->
                    listOf(turn.id.toString(), turn.prompt, turn.status.name, turn.fallback.toString(),
                        turn.reply.kind.name, turn.reply.recipeIds.joinToString(","), turn.reply.text.orEmpty())
                }
            },
            restore = { values ->
                val turns = values.drop(2).chunked(7).map {
                    val reply = DemoReply(DemoReplyKind.valueOf(it[4]), it[5].split(',').filter(String::isNotBlank), it[6].ifBlank { null })
                    AiTurn(it[0].toInt(), it[1], AiTurnStatus.valueOf(it[2]), it[3].toBoolean(), reply)
                }
                AiConversation(values[0], turns, values[1].toInt())
            },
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
