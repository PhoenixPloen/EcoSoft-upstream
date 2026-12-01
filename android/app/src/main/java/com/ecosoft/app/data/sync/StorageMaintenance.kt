package com.ecosoft.app.data.sync

import android.content.Context
import com.ecosoft.app.domain.repository.DraftRepository
import dagger.hilt.android.qualifiers.ApplicationContext
import java.io.File
import javax.inject.Inject
import javax.inject.Singleton
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * Local retention (§D6-T5): removes orphan images and SYNCED drafts older than
 * 7 days. Never touches NEEDS_REVIEW/RETRYABLE files.
 */
@Singleton
class StorageMaintenance @Inject constructor(
    @ApplicationContext private val context: Context,
    private val drafts: DraftRepository,
) {
    data class Stats(val usedBytes: Long, val fileCount: Int)

    suspend fun run() = withContext(Dispatchers.IO) {
        val directory = File(context.filesDir, "reports")
        if (!directory.exists()) return@withContext
        val all = drafts.all()
        val referenced = all.flatMap { listOf(it.imagePath, it.thumbPath) }.toSet()

        directory.listFiles()?.forEach { file ->
            if (file.isFile && file.absolutePath !in referenced) {
                runCatching { file.delete() }
            }
        }

        val cutoff = System.currentTimeMillis() - SYNCED_RETENTION_MS
        drafts.syncedOlderThan(cutoff).forEach { draft ->
            runCatching { File(draft.imagePath).delete() }
            runCatching { File(draft.thumbPath).delete() }
            drafts.delete(draft.clientUuid)
        }
    }

    fun stats(): Stats {
        val directory = File(context.filesDir, "reports")
        val files = directory.listFiles()?.filter { it.isFile }.orEmpty()
        return Stats(usedBytes = files.sumOf { it.length() }, fileCount = files.size)
    }

    companion object {
        const val SYNCED_RETENTION_MS = 7L * 24 * 60 * 60 * 1000
        const val WARN_BYTES = 200L * 1024 * 1024
        const val WARN_DRAFTS = 50
    }
}
