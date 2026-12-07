package com.example.clamhustel

import android.app.Application
import com.example.clamhustel.core.designsystem.network.ConnectivityMonitor
import com.example.clamhustel.core.notifications.AppNotificationChannels
import com.example.clamhustel.core.offline.AppSyncWorker
import com.example.clamhustel.core.offline.OfflineSyncCoordinator
import com.example.clamhustel.feature.study.data.StudySyncWorker
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class ClamHustleApplication : Application() {

    @Inject
    lateinit var connectivityMonitor: ConnectivityMonitor

    @Inject
    lateinit var offlineSyncCoordinator: OfflineSyncCoordinator

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override fun onCreate() {
        super.onCreate()
        AppNotificationChannels.ensureAll(this)
        AppSyncWorker.enqueuePeriodic(this)
        StudySyncWorker.enqueuePeriodic(this)

        appScope.launch {
            connectivityMonitor.isConnected
                .distinctUntilChanged()
                .filter { it }
                .collect {
                    offlineSyncCoordinator.syncAll()
                }
        }
    }
}
