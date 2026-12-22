package com.example.comnhalacanh.ui.ai

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.comnhalacanh.data.repository.ChatRepository
import com.example.comnhalacanh.data.repository.DefaultChatRepository
import com.example.comnhalacanh.data.repository.KitchenRepository
import com.example.comnhalacanh.domain.model.AppError
import com.example.comnhalacanh.domain.model.AppException
import com.example.comnhalacanh.domain.model.ChatCalculationSummary
import com.example.comnhalacanh.domain.model.ChatHistoryMessage
import com.example.comnhalacanh.domain.model.NutritionEstimate
import com.example.comnhalacanh.domain.model.RecipeSummary
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import java.util.UUID

enum class ChatTurnStatus { Pending, Complete, Unavailable }

@Immutable
data class ChatTurn(
    val id: Int,
    val turnId: String,
    val prompt: String,
    val status: ChatTurnStatus,
    val replyText: String = "",
    val recipes: List<RecipeSummary> = emptyList(),
    val calculation: ChatCalculationSummary? = null,
    val nutrition: NutritionEstimate? = null,
    val error: AppError? = null,
)

@Immutable
data class ChatUiState(
    val draft: String = "",
    val turns: List<ChatTurn> = emptyList(),
    val contextRecipeId: String? = null,
    val contextRecipeTitle: String? = null,
    val contextServings: Int? = null,
    val sessionId: Long = 0L,
) {
    val pending: ChatTurn? get() = turns.lastOrNull()?.takeIf { it.status == ChatTurnStatus.Pending }
    val full: Boolean get() = turns.size >= MAX_TURNS
    val canSend: Boolean get() = draft.isNotBlank() && pending == null && !full

    companion object {
        const val MAX_LENGTH = DefaultChatRepository.MAX_MESSAGE_LENGTH
        const val MAX_TURNS = 20
    }
}

class ChatViewModel(
    private val chatRepository: ChatRepository,
    private val kitchenRepository: KitchenRepository,
) : ViewModel() {

    private val _uiState = MutableStateFlow(ChatUiState())
    val uiState: StateFlow<ChatUiState> = _uiState.asStateFlow()

    private var nextTurnNum = 0
    private var activeJob: Job? = null

    fun editDraft(value: String) {
        _uiState.update { it.copy(draft = value.take(ChatUiState.MAX_LENGTH)) }
    }

    fun setRecipeContext(recipeId: String?, recipeTitle: String?, servings: Int?) {
        _uiState.update {
            it.copy(
                contextRecipeId = recipeId,
                contextRecipeTitle = recipeTitle,
                contextServings = servings,
            )
        }
    }

    fun clearRecipeContext() {
        _uiState.update {
            it.copy(
                contextRecipeId = null,
                contextRecipeTitle = null,
                contextServings = null,
            )
        }
    }

    fun send(prompt: String = _uiState.value.draft) {
        val current = _uiState.value
        val cleanPrompt = prompt.trim().take(ChatUiState.MAX_LENGTH)
        if (current.pending != null || current.full || cleanPrompt.isBlank()) return

        val turnId = UUID.randomUUID().toString()
        val turn = ChatTurn(
            id = nextTurnNum++,
            turnId = turnId,
            prompt = cleanPrompt,
            status = ChatTurnStatus.Pending,
        )
        val history = buildHistory(current.turns)
        val sessionId = current.sessionId

        _uiState.update {
            it.copy(
                turns = it.turns + turn,
                draft = if (prompt == it.draft || cleanPrompt == it.draft.trim()) "" else it.draft,
            )
        }

        launchChatRequest(
            sessionId = sessionId,
            turnId = turnId,
            prompt = cleanPrompt,
            recipeId = current.contextRecipeId,
            servings = current.contextServings ?: kitchenRepository.kitchen.value.servings,
            history = history,
        )
    }

    fun retry(id: Int) {
        val current = _uiState.value
        val target = current.turns.lastOrNull()?.takeIf { it.id == id && it.status == ChatTurnStatus.Unavailable }
            ?: return
        val newTurnId = UUID.randomUUID().toString()
        val updatedTurn = target.copy(
            turnId = newTurnId,
            status = ChatTurnStatus.Pending,
            replyText = "",
            error = null,
        )
        val history = buildHistory(current.turns.dropLast(1))
        val sessionId = current.sessionId

        _uiState.update {
            it.copy(turns = it.turns.dropLast(1) + updatedTurn)
        }

        launchChatRequest(
            sessionId = sessionId,
            turnId = newTurnId,
            prompt = target.prompt,
            recipeId = current.contextRecipeId,
            servings = current.contextServings ?: kitchenRepository.kitchen.value.servings,
            history = history,
        )
    }

    fun reset() {
        activeJob?.cancel()
        activeJob = null
        _uiState.update {
            ChatUiState(
                draft = "",
                turns = emptyList(),
                contextRecipeId = null,
                contextRecipeTitle = null,
                contextServings = null,
                sessionId = it.sessionId + 1L,
            )
        }
    }

    private fun launchChatRequest(
        sessionId: Long,
        turnId: String,
        prompt: String,
        recipeId: String?,
        servings: Int?,
        history: List<ChatHistoryMessage>,
    ) {
        activeJob?.cancel()
        activeJob = viewModelScope.launch {
            val kitchen = kitchenRepository.kitchen.value
            try {
                val reply = chatRepository.streamMessage(
                    turnId = turnId,
                    message = prompt,
                    recipeId = recipeId,
                    servings = servings,
                    pantry = kitchen.items,
                    taste = kitchen.tastes,
                    history = history,
                    onText = { text -> applyStreamTextIfCurrent(sessionId, turnId, text) },
                )
                applyReplyIfCurrent(sessionId, turnId, reply)
            } catch (ce: CancellationException) {
                throw ce
            } catch (e: AppException) {
                applyErrorIfCurrent(sessionId, turnId, e.error)
            }
        }
    }

    /** Shows partial text on the still-Pending turn; may run on a background thread (StateFlow.update is safe). */
    private fun applyStreamTextIfCurrent(sessionId: Long, turnId: String, text: String) {
        _uiState.update { state ->
            if (state.sessionId != sessionId) return@update state
            val index = state.turns.indexOfFirst { it.turnId == turnId && it.status == ChatTurnStatus.Pending }
            if (index < 0) return@update state
            state.copy(turns = state.turns.toMutableList().apply { set(index, state.turns[index].copy(replyText = text)) })
        }
    }

    private fun applyReplyIfCurrent(
        sessionId: Long,
        turnId: String,
        reply: com.example.comnhalacanh.domain.model.ChatReply,
    ) {
        _uiState.update { state ->
            if (state.sessionId != sessionId) return@update state
            val index = state.turns.indexOfFirst { it.turnId == turnId && it.status == ChatTurnStatus.Pending }
            if (index < 0) return@update state
            val updated = state.turns[index].copy(
                status = ChatTurnStatus.Complete,
                replyText = reply.reply,
                recipes = reply.recipes,
                calculation = reply.calculation,
                nutrition = reply.nutrition,
                error = null,
            )
            state.copy(turns = state.turns.toMutableList().apply { set(index, updated) })
        }
    }

    private fun applyErrorIfCurrent(
        sessionId: Long,
        turnId: String,
        error: AppError,
    ) {
        _uiState.update { state ->
            if (state.sessionId != sessionId) return@update state
            val index = state.turns.indexOfFirst { it.turnId == turnId && it.status == ChatTurnStatus.Pending }
            if (index < 0) return@update state
            val updated = state.turns[index].copy(
                status = ChatTurnStatus.Unavailable,
                replyText = "",
                error = error,
            )
            state.copy(turns = state.turns.toMutableList().apply { set(index, updated) })
        }
    }

    private fun buildHistory(turns: List<ChatTurn>): List<ChatHistoryMessage> {
        // Only completed turns enter history; system/503 errors are excluded.
        return turns
            .filter { it.status == ChatTurnStatus.Complete && it.replyText.isNotBlank() }
            .flatMap { turn ->
                listOf(
                    ChatHistoryMessage(role = "user", content = turn.prompt),
                    ChatHistoryMessage(role = "assistant", content = turn.replyText),
                )
            }
            .takeLast(DefaultChatRepository.MAX_HISTORY_ITEMS)
    }
}
