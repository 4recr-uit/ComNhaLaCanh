package com.example.comnhalacanh.ui.ai

import org.junit.Assert.*
import org.junit.Test

class AiConversationTest {
    @Test fun sendingRejectsBlankAndConcurrentMessages() {
        val state = AiConversation()
        state.send("  ")
        assertTrue(state.turns.isEmpty())
        state.edit("  Hôm nay nấu gì?  ")
        assertTrue(state.canSend)
        state.send()
        state.send("đậu hũ")
        assertEquals(1, state.turns.size)
        assertEquals("Hôm nay nấu gì?", state.turns.single().prompt)
        assertEquals("", state.draft)
        assertFalse(state.canSend)
        state.finish(state.pending!!.id)
        assertEquals(AiTurnStatus.Complete, state.turns.single().status)
    }

    @Test fun ingredientExamplesMatchVietnameseWithOrWithoutAccents() {
        assertEquals(listOf("dau-hu"), sampleAiReply("Tôi có ĐẬU HŨ, cà chua").recipeIds)
        assertEquals(listOf("canh-rau-ngot"), sampleAiReply("toi co rau ngot va tom").recipeIds)
        assertEquals(DemoReplyKind.Unavailable, sampleAiReply("Tôi có").kind)
        assertEquals(DemoReplyKind.Unavailable, sampleAiReply("tomato").kind)
        assertEquals(DemoReplyKind.Tips, sampleAiReply("Mẹo xào rau xanh giòn").kind)
        assertEquals(2, sampleAiReply("Hôm nay nấu gì?").recipeIds.size)
    }

    @Test fun retryReusesUnsupportedTurnWithExplicitSampleFallback() {
        val state = AiConversation()
        state.send("pizza")
        val id = state.pending!!.id
        state.finish(id)
        assertEquals(AiTurnStatus.Unavailable, state.turns.single().status)
        state.retry(id)
        assertTrue(state.pending!!.fallback)
        state.finish(id)
        assertEquals(1, state.turns.size)
        assertEquals(AiTurnStatus.Complete, state.turns.single().status)
        assertEquals(DemoReplyKind.Meal, sampleAiReply("pizza", state.turns.single().fallback).kind)
    }

    @Test fun resetCannotAttachStaleReplyToNewConversation() {
        val state = AiConversation()
        state.send("Hôm nay")
        val oldId = state.pending!!.id
        state.reset()
        state.send("đậu hũ")
        state.finish(oldId)
        assertNotEquals(oldId, state.pending!!.id)
        assertEquals(1, state.turns.size)
        assertEquals(AiTurnStatus.Pending, state.turns.single().status)
    }

    @Test fun savedStateSizeIsBoundedAndResetReopensComposer() {
        val state = AiConversation()
        state.edit("a".repeat(600))
        assertEquals(500, state.draft.length)
        repeat(AiConversation.MAX_TURNS) {
            state.send("Hôm nay")
            state.finish(state.pending!!.id)
        }
        state.send("extra")
        assertTrue(state.full)
        assertEquals(20, state.turns.size)
        state.reset()
        assertFalse(state.full)
        assertEquals("", state.draft)
        assertTrue(state.turns.isEmpty())
    }
}
