package com.northfield.leasehawk

import android.app.Application
import android.content.Context
import com.northfield.leasehawk.data.ai.FirebaseLeaseAiRepository
import com.northfield.leasehawk.data.ai.LeaseAiRepository
import com.northfield.leasehawk.data.billing.EntitlementRepository
import com.northfield.leasehawk.data.billing.PlayBillingEntitlementRepository
import com.northfield.leasehawk.data.db.LeaseDatabase
import com.northfield.leasehawk.data.db.LeaseRepository
import com.northfield.leasehawk.data.db.RoomLeaseRepository
import com.northfield.leasehawk.data.export.LeaseDossierExporter
import com.northfield.leasehawk.data.ocr.LeaseDocumentExtractor
import com.northfield.leasehawk.data.prefs.DataStorePreferencesRepository
import com.northfield.leasehawk.data.prefs.PreferencesRepository
import com.northfield.leasehawk.data.sync.CloudSyncRepository
import com.northfield.leasehawk.data.sync.FirebaseCloudSyncRepository
import com.northfield.leasehawk.widget.LeaseRenewalWidget

class AppContainer(private val appContext: Context) {
    val database: LeaseDatabase by lazy { LeaseDatabase.getInstance(appContext) }
    val leaseRepository: LeaseRepository by lazy { RoomLeaseRepository(database.leaseDao()) }
    val preferencesRepository: PreferencesRepository by lazy { DataStorePreferencesRepository(appContext) }
    val entitlementRepository: EntitlementRepository by lazy {
        PlayBillingEntitlementRepository(appContext, preferencesRepository)
    }
    val aiRepository: LeaseAiRepository by lazy { FirebaseLeaseAiRepository(appContext) }
    val cloudSyncRepository: CloudSyncRepository by lazy {
        FirebaseCloudSyncRepository(appContext, preferencesRepository)
    }
    val documentExtractor: LeaseDocumentExtractor by lazy { LeaseDocumentExtractor(appContext) }
    val dossierExporter: LeaseDossierExporter by lazy { LeaseDossierExporter(appContext) }

    suspend fun refreshWidgets() {
        LeaseRenewalWidget.requestUpdateAll(appContext)
    }
}

class LeaseHawkApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
    }
}
