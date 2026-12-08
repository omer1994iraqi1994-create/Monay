package com.example

import android.app.Application
import com.example.data.local.EarnIraqDatabase
import com.example.data.local.SessionManager
import com.example.data.remote.NetworkMonitor
import com.example.data.remote.RemoteApiClientFactory
import com.example.data.repository.AdminRepository
import com.example.data.repository.EarnIraqRepository
import com.example.security.PasswordHasher
import com.example.security.RateLimiter

class EarnIraqApplication : Application() {
    val database: EarnIraqDatabase by lazy { EarnIraqDatabase.getInstance(this) }
    val sessionManager: SessionManager by lazy { SessionManager(this) }
    val networkMonitor: NetworkMonitor by lazy { NetworkMonitor(this) }
    val rateLimiter: RateLimiter by lazy { RateLimiter() }
    val remoteFactory: RemoteApiClientFactory by lazy { RemoteApiClientFactory() }
    val repository: EarnIraqRepository by lazy {
        EarnIraqRepository(database, rateLimiter, remoteFactory)
    }
    val adminRepository: AdminRepository by lazy {
        AdminRepository(database, repository)
    }
    val deviceFingerprintHash: String by lazy {
        PasswordHasher.computeDeviceFingerprintHash(this)
    }
}
