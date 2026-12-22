package com.example.comnhalacanh.data.remote.dto

import kotlinx.serialization.Serializable

/** Payload of an SSE `delta` event: text to append to the reply shown so far. */
@Serializable
data class ChatStreamDeltaDto(
    val text: String = "",
)
