package com.kaan.melo.download

import android.content.Context
import androidx.work.BackoffPolicy
import androidx.work.Constraints
import androidx.work.Data
import androidx.work.ExistingWorkPolicy
import androidx.work.NetworkType
import androidx.work.OneTimeWorkRequestBuilder
import androidx.work.WorkManager
import java.security.MessageDigest
import java.util.concurrent.TimeUnit
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

object DownloadScheduler {
    const val TAG_DOWNLOAD = "melo-download"

    /**
     * Returns true when an unfinished work item already exists for this URL.
     * KEEP remains the final race-safe guard against duplicate unique work.
     */
    suspend fun enqueue(
        context: Context,
        url: String,
        title: String,
        artist: String? = null
    ): Boolean = withContext(Dispatchers.IO) {
        val workManager = WorkManager.getInstance(context.applicationContext)
        val workName = uniqueWorkName(url)
        val alreadyActive = runCatching {
            workManager.getWorkInfosForUniqueWork(workName)
                .get(5, TimeUnit.SECONDS)
                .any { !it.state.isFinished }
        }.getOrDefault(false)

        val data = Data.Builder()
            .putString(DirectAudioDownloadWorker.KEY_URL, url)
            .putString(DirectAudioDownloadWorker.KEY_TITLE, title)
            .putString(DirectAudioDownloadWorker.KEY_ARTIST, artist)
            .build()

        val request = OneTimeWorkRequestBuilder<DirectAudioDownloadWorker>()
            .setInputData(data)
            .addTag(TAG_DOWNLOAD)
            .setConstraints(
                Constraints.Builder()
                    .setRequiredNetworkType(NetworkType.CONNECTED)
                    .build()
            )
            .setBackoffCriteria(BackoffPolicy.EXPONENTIAL, 30, TimeUnit.SECONDS)
            .build()

        workManager.enqueueUniqueWork(workName, ExistingWorkPolicy.KEEP, request)
        alreadyActive
    }

    /** Stable, deterministic unique-work key. Kept pure so it can be unit tested. */
    internal fun uniqueWorkName(url: String): String {
        val digest = MessageDigest.getInstance("SHA-256")
            .digest(url.trim().toByteArray(Charsets.UTF_8))
            .joinToString("") { byte -> "%02x".format(byte) }
        return "durka-download-$digest"
    }
}
