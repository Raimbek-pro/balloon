package com.balloon.vault

import android.app.Application
import com.balloon.vault.data.local.BalloonDatabase
import com.balloon.vault.data.remote.GeminiApiClient
import com.balloon.vault.data.repository.BalloonRepository
import com.balloon.vault.data.security.SecureKeyStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class AppContainer(application: Application) {
    val applicationScope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    val database: BalloonDatabase by lazy { BalloonDatabase.getInstance(application) }
    val keyStore: SecureKeyStore by lazy { SecureKeyStore(application) }
    val apiClient: GeminiApiClient by lazy { GeminiApiClient() }
    val repository: BalloonRepository by lazy {
        BalloonRepository(
            dao = database.dao(),
            keyStore = keyStore,
            apiClient = apiClient
        )
    }
}

class BalloonApplication : Application() {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.applicationScope.launch {
            container.repository.initializeVault()
        }
    }
}
