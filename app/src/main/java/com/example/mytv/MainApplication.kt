package com.example.mytv

import android.app.Activity
import android.app.Application
import android.content.pm.PackageManager
import androidx.work.Configuration
import com.example.mytv.base.NetworkConnectionManager
import com.example.mytv.ftp.config.FtpClientWrapper
import com.example.mytv.ftp.config.FtpConfigStorage
import com.example.mytv.ftp.infrastructure.FtpClientWrapperImpl
import com.example.mytv.ftp.infrastructure.FtpConfigStorageImpl
import com.example.mytv.ftp.infrastructure.FtpSyncManager
import com.example.mytv.ftp.infrastructure.FtpWorkerFactory

class MainApplication : Application(), Configuration.Provider {
    lateinit var ftpSyncManager: FtpSyncManager
    lateinit var ftpConfigStorage: FtpConfigStorage
    lateinit var ftpClientWrapper: FtpClientWrapper

	val activityCallbacks by lazy { ActivityLifecycleCallbacks() }
	val storage: Storage by lazy { Storage(instance) }

	companion object {
		private lateinit var _instance: MainApplication
		val instance: MainApplication
			get() = _instance
	}

	override fun onCreate() {
        ftpConfigStorage = FtpConfigStorageImpl(applicationContext)
        ftpClientWrapper = FtpClientWrapperImpl(ftpConfigStorage)
        ftpSyncManager = FtpSyncManager(
            context = applicationContext,
            storage = ftpConfigStorage,
        )

		_instance = this
		super.onCreate()
		registerActivityLifecycleCallbacks(activityCallbacks)
		NetworkConnectionManager.shared.registerForNetworkUpdates(this)
	}

	override fun onTerminate() {
		unregisterActivityLifecycleCallbacks(activityCallbacks)
		super.onTerminate()
	}

    override fun getWorkManagerConfiguration(): Configuration {
        return Configuration.Builder()
            .setWorkerFactory(FtpWorkerFactory(
                storage = ftpConfigStorage,
                ftpClient = ftpClientWrapper
            ))
            .build()
    }
}

fun isAndroidTV(): Boolean {
	val pm = MainApplication.instance.packageManager
	val hasFeature = pm.hasSystemFeature(PackageManager.FEATURE_LEANBACK)
	return hasFeature
}

val storage: Storage
	get() = MainApplication.instance.storage

fun activeActivity(): Activity? =
	MainApplication.instance.activityCallbacks.getActiveActivity()