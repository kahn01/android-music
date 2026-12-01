package com.kaan.melo.core.di

import android.content.Context
import androidx.work.WorkManager
import com.kaan.melo.data.LibraryRepository
import com.kaan.melo.data.local.MeloDatabase

/**
 * Small dependency container. Keeps application-scoped dependencies out of Activities
 * while avoiding a heavyweight DI framework for this app's current size.
 */
class AppContainer(context: Context) {
    val database: MeloDatabase = MeloDatabase.get(context.applicationContext)
    val libraryRepository: LibraryRepository by lazy { LibraryRepository(database) }
    val workManager: WorkManager by lazy { WorkManager.getInstance(context.applicationContext) }
}
