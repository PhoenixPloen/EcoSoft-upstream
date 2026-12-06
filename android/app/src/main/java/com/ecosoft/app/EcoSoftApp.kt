package com.ecosoft.app

import android.app.Application
import androidx.hilt.work.HiltWorkerFactory
import androidx.work.Configuration
import com.ecosoft.app.data.push.PushRegistrar
import com.ecosoft.app.data.push.ReportNotifications
import com.ecosoft.app.data.sync.ConnectivityObserver
import com.ecosoft.app.data.sync.ReportSyncScheduler
import com.ecosoft.app.data.sync.StorageMaintenance
import com.ecosoft.app.domain.repository.DraftRepository
import org.osmdroid.config.Configuration as OsmConfiguration
import java.io.File
import dagger.hilt.android.HiltAndroidApp
import javax.inject.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

@HiltAndroidApp
class EcoSoftApp : Application(), Configuration.Provider {

    @Inject
    lateinit var workerFactory: HiltWorkerFactory

    @Inject
    lateinit var drafts: DraftRepository

    @Inject
    lateinit var scheduler: ReportSyncScheduler

    @Inject
    lateinit var storageMaintenance: StorageMaintenance

    @Inject
    lateinit var connectivity: ConnectivityObserver

    @Inject
    lateinit var pushRegistrar: PushRegistrar

    private val appScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    override val workManagerConfiguration: Configuration
        get() = Configuration.Builder()
            .setWorkerFactory(workerFactory)
            .build()

    override fun onCreate() {
        super.onCreate()
        // osmdroid: internal cache (no storage permission on API 26) and an
        // identifying User-Agent, as the OSM tile usage policy requires.
        OsmConfiguration.getInstance().apply {
            userAgentValue = "${BuildConfig.APPLICATION_ID}/${BuildConfig.VERSION_NAME}"
            osmdroidBasePath = File(filesDir, "osmdroid")
            osmdroidTileCache = File(osmdroidBasePath, "tiles")
        }
        appScope.launch {
            storageMaintenance.run()
            if (drafts.pendingCount() > 0) scheduler.forceRun()
        }
        appScope.launch {
            connectivity.isOnline.collect { online ->
                if (online && drafts.pendingCount() > 0) scheduler.enqueue()
            }
        }
        // D8: keep the FCM token registered for the active session (inert
        // without Firebase) and make sure the status channel exists for the
        // system settings screen.
        ReportNotifications.ensureChannel(this)
        appScope.launch { pushRegistrar.observe() }
    }
}
