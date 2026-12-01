package com.kaan.melo.feature.downloads

import androidx.lifecycle.LiveData
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.work.WorkInfo
import androidx.work.WorkManager
import java.util.UUID

class DownloadViewModel(private val workManager: WorkManager) : ViewModel() {
    val jobs: LiveData<List<WorkInfo>> =
        workManager.getWorkInfosByTagLiveData(com.kaan.melo.download.DownloadScheduler.TAG_DOWNLOAD)

    fun cancel(workId: UUID) {
        workManager.cancelWorkById(workId)
    }
}

class DownloadViewModelFactory(
    private val workManager: WorkManager
) : ViewModelProvider.Factory {
    @Suppress("UNCHECKED_CAST")
    override fun <T : ViewModel> create(modelClass: Class<T>): T {
        require(modelClass.isAssignableFrom(DownloadViewModel::class.java))
        return DownloadViewModel(workManager) as T
    }
}
