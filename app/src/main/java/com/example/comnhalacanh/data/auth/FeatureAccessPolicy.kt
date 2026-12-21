package com.example.comnhalacanh.data.auth

enum class AppFeature(val requiresSignIn: Boolean = false) {
    Discover, RecipeDetails, LocalKitchen, OfflineNotebook,
    NotebookSync(true), AiChat(true), AccountProfile(true),
}

object FeatureAccessPolicy {
    fun allows(feature: AppFeature, accountId: String?): Boolean =
        !feature.requiresSignIn || !accountId.isNullOrBlank()
}
