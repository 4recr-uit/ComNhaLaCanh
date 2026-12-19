package com.example.comnhalacanh.data

import android.content.SharedPreferences
import androidx.compose.runtime.saveable.Saver
import androidx.core.content.edit
import com.example.comnhalacanh.ui.fridge.PantryItem
import com.example.comnhalacanh.ui.profile.TastePreferences

/** Small, device-only guest snapshot. History, credentials and drafts stay out of this store. */
data class GuestKitchen(
    val items: List<PantryItem> = emptyList(),
    val servings: Int = 2,
    val maxMinutes: Int = 0,
    val savedIds: List<String> = emptyList(),
    val tastes: TastePreferences = TastePreferences(),
) {
    private fun encode(): String = LegacyKitchenMigrator.encodeV2Json(this)

    fun persist(preferences: SharedPreferences?) {
        if (preferences == null) return
        val encoded = encode()
        preferences.edit {
            putInt(KEY_SCHEMA_VERSION, LegacyKitchenMigrator.CURRENT_VERSION)
            putString(KEY_V2, encoded)
        }
    }

    companion object {
        const val STORE = "guest_kitchen"
        internal const val KEY_V1 = "kitchen_v1"
        internal const val KEY_V1_BACKUP = "kitchen_v1_backup"
        internal const val KEY_V2 = "kitchen_v2"
        internal const val KEY_SCHEMA_VERSION = "kitchen_schema_version"

        val StateSaver = Saver<GuestKitchen, String>(
            save = { it.encode() },
            restore = { decode(it) },
        )

        fun load(preferences: SharedPreferences?): GuestKitchen {
            if (preferences == null) return GuestKitchen()

            val rawV2 = preferences.getString(KEY_V2, null)
            if (!rawV2.isNullOrBlank()) {
                LegacyKitchenMigrator.decodeV2Json(rawV2)?.let { return it }
            }

            val rawV1 = preferences.getString(KEY_V1, null)
                ?: preferences.getString(KEY_V1_BACKUP, null)
                ?: return GuestKitchen()

            val migrated = LegacyKitchenMigrator.migrateV1Json(rawV1) ?: return GuestKitchen()
            val encodedV2 = LegacyKitchenMigrator.encodeV2Json(migrated)

            val committed = preferences.edit()
                .putString(KEY_V1_BACKUP, rawV1)
                .putInt(KEY_SCHEMA_VERSION, LegacyKitchenMigrator.CURRENT_VERSION)
                .putString(KEY_V2, encodedV2)
                .commit()

            if (committed) {
                val verified = preferences.getString(KEY_V2, null)
                    ?.let(LegacyKitchenMigrator::decodeV2Json)
                if (verified != null) {
                    preferences.edit { remove(KEY_V1) }
                    return verified
                }
            }
            return migrated
        }

        internal fun decode(data: String): GuestKitchen =
            LegacyKitchenMigrator.decodeV2Json(data)
                ?: LegacyKitchenMigrator.migrateV1Json(data)
                ?: GuestKitchen()
    }
}
