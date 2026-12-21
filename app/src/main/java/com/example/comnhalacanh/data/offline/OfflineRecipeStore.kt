package com.example.comnhalacanh.data.offline

import com.example.comnhalacanh.data.remote.KitchenJson
import com.example.comnhalacanh.domain.model.RecipeDetail
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.serialization.Serializable
import java.io.File
import java.io.FileOutputStream
import java.io.IOException
import java.security.MessageDigest

@Serializable
private data class OfflineRecipeEnvelope(val schemaVersion: Int = 1, val detail: RecipeDetail)

/** Protected downloads live separately from the bounded browsing cache. */
class OfflineRecipeStore(private val directory: File) {
    private val lock = Any()
    private val mutableRevision = MutableStateFlow(0L)
    val revision = mutableRevision.asStateFlow()

    private fun folder(id: String): File {
        require(Regex("[A-Za-z0-9][A-Za-z0-9_-]{0,127}").matches(id))
        return File(directory, id)
    }

    private fun asset(id: String, url: String): File {
        val key = MessageDigest.getInstance("SHA-256").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
        return File(folder(id), "$key.img")
    }

    fun original(id: String): RecipeDetail? = synchronized(lock) {
        val file = File(folder(id), "recipe.json")
        val backup = File(file.path + ".bak")
        if (backup.exists()) {
            if (file.exists() && !file.delete()) return@synchronized null
            if (!backup.renameTo(file)) return@synchronized null
        }
        if (!file.isFile) return@synchronized null
        runCatching {
            KitchenJson.decodeFromString<OfflineRecipeEnvelope>(file.readText()).also {
                require(it.schemaVersion == 1 && it.detail.id == id)
                requireCompleteRecipe(it.detail)
            }.detail
        }.getOrNull()
    }

    fun read(id: String): RecipeDetail? = synchronized(lock) {
        original(id)?.let { detail ->
            fun localized(url: String?): String? = url?.let { if (hasAsset(id, it)) asset(id, it).toURI().toString() else it }
            detail.copy(imageUrl = localized(detail.imageUrl), steps = detail.steps.map { it.copy(imageUrl = localized(it.imageUrl)) })
        }
    }

    fun isReady(id: String): Boolean = synchronized(lock) {
        original(id)?.let { detail -> imageUrls(detail).all { hasAsset(id, it) } } ?: false
    }

    fun hasAsset(id: String, url: String): Boolean = synchronized(lock) {
        asset(id, url).let { it.isFile && it.length() > 0 }
    }

    fun saveDetail(detail: RecipeDetail) = synchronized(lock) {
        requireCompleteRecipe(detail)
        val dir = folder(detail.id)
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Cannot create offline recipe folder")
        val file = File(dir, "recipe.json")
        val backup = File(file.path + ".bak")
        // Recover a previously interrupted replacement before starting another.
        if (backup.exists()) {
            if (file.exists() && !file.delete()) throw IOException("Cannot recover offline recipe")
            if (!backup.renameTo(file)) throw IOException("Cannot recover offline recipe backup")
        }
        val pending = File.createTempFile("recipe-", ".tmp", dir)
        try {
            val bytes = KitchenJson.encodeToString(OfflineRecipeEnvelope(detail = detail)).toByteArray()
            FileOutputStream(pending).use { it.write(bytes); it.fd.sync() }
            if (file.exists() && !file.renameTo(backup)) throw IOException("Cannot back up offline recipe")
            if (!pending.renameTo(file)) {
                backup.renameTo(file)
                throw IOException("Cannot save offline recipe")
            }
            if (backup.exists() && !backup.delete()) throw IOException("Cannot finish offline recipe save")
            mutableRevision.value++
        } finally { pending.delete() }
    }

    fun saveAsset(id: String, url: String, bytes: ByteArray) = synchronized(lock) {
        require(bytes.isNotEmpty())
        if (hasAsset(id, url)) return@synchronized
        val file = asset(id, url)
        val dir = file.parentFile!!
        if (!dir.isDirectory && !dir.mkdirs()) throw IOException("Cannot create offline image folder")
        val pending = File.createTempFile("image-", ".tmp", dir)
        try {
            FileOutputStream(pending).use { it.write(bytes); it.fd.sync() }
            if (file.exists() && !file.delete()) throw IOException("Cannot replace offline image")
            if (!pending.renameTo(file)) throw IOException("Cannot save offline image")
            mutableRevision.value++
        } finally { pending.delete() }
    }

    fun pruneExcept(ids: Set<String>) = synchronized(lock) {
        var changed = false
        directory.listFiles()?.filter { it.isDirectory && it.name !in ids }?.forEach { dir ->
            // Delete only direct recipe folders belonging to this account's store.
            check(dir.canonicalFile.parentFile == directory.canonicalFile)
            if (!dir.deleteRecursively()) throw IOException("Cannot remove offline recipe")
            changed = true
        }
        if (changed) mutableRevision.value++
    }

    fun pruneUnusedAssets(id: String) = synchronized(lock) {
        val detail = original(id) ?: return@synchronized
        val retained = imageUrls(detail).map { asset(id, it).name }.toSet()
        folder(id).listFiles()?.filter { it.isFile && it.extension == "img" && it.name !in retained }?.forEach { it.delete() }
    }

    companion object {
        fun imageUrls(detail: RecipeDetail): List<String> = (listOfNotNull(detail.imageUrl) + detail.steps.mapNotNull { it.imageUrl })
            .filter(String::isNotBlank).distinct()

        fun requireCompleteRecipe(detail: RecipeDetail) {
            require(detail.id.isNotBlank() && detail.title.isNotBlank())
            require(detail.selectedServings in 1..50 && detail.defaultServings in 1..50)
            require(detail.ingredients.isNotEmpty() && detail.steps.isNotEmpty() && detail.steps.all { it.instruction.isNotBlank() })
            require(detail.nutrition.servings == detail.selectedServings)
            require(detail.ingredients.all { it.quantity == null || (it.quantity.isFinite() && it.quantity >= 0) })
        }
    }
}
