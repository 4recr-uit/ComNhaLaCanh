package com.example.comnhalacanh.data.auth

import org.junit.Assert.*
import org.junit.Test

class FeatureAccessPolicyTest {
    @Test fun guestKeepsCookingAndOfflineFeaturesButCannotUseAccountFeatures() {
        val restricted = setOf(AppFeature.AiChat, AppFeature.NotebookSync, AppFeature.AccountProfile)
        for (feature in AppFeature.entries) {
            assertEquals(feature.name, feature !in restricted, FeatureAccessPolicy.allows(feature, null))
            assertEquals(feature.name, feature !in restricted, FeatureAccessPolicy.allows(feature, ""))
            assertTrue(feature.name, FeatureAccessPolicy.allows(feature, "account-a"))
        }
    }
}
