package com.majia.mjmattress

import android.app.Application
import android.content.Context
import com.majia.mjmattress.app.AppLanguage
import com.majia.mjmattress.app.AppNetwork
import com.majia.mjmattress.app.UserManager
import com.majia.mjmattress.log.MjLog
import com.majia.mjmattress.network.NetRepository
import com.majia.mjmattress.session.DeviceSession
import dagger.hilt.EntryPoint
import dagger.hilt.InstallIn
import dagger.hilt.android.EntryPointAccessors
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.components.SingletonComponent


@HiltAndroidApp
class KApplication : Application() {

    companion object {
        private lateinit var instance: KApplication
        fun getInstance(): KApplication {
            return instance
        }
    }


    override fun attachBaseContext(base: Context) {
        super.attachBaseContext(AppLanguage.wrap(base))
    }

    override fun onCreate() {
        super.onCreate()
        MjLog.install(this)
        AppNetwork.start(this)
        DeviceSession.initializeContext(this)
        val repository = EntryPointAccessors.fromApplication(this, RepositoryEntry::class.java).repository()
        UserManager.init(this, repository)
        instance = this
    }

    override fun onTerminate() {
        super.onTerminate()
        DeviceSession.disConnectAll()
    }
}

@EntryPoint
@InstallIn(SingletonComponent::class)
interface RepositoryEntry {
    fun repository(): NetRepository
}