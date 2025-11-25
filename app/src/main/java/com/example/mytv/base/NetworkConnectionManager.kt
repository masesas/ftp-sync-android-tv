package com.example.mytv.base

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.os.Build
import com.example.mytv.MainApplication
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch

class NetworkConnectionManager private constructor() {

	companion object {
		val shared = NetworkConnectionManager()
	}

	var isAvailable = false

	val networkStateChange = MutableStateFlow(isAvailable)

	private val networkCallback = object : ConnectivityManager.NetworkCallback() {
		// network is available for use
		override fun onAvailable(network: Network) {
			super.onAvailable(network)
			isAvailable = true
			CoroutineScope(Dispatchers.Default).launch { networkStateChange.emit(isAvailable) }
		}

		// lost network connection
		override fun onLost(network: Network) {
			super.onLost(network)
			isAvailable = false
			CoroutineScope(Dispatchers.Default).launch { networkStateChange.emit(isAvailable) }
		}
	}

	private val networkRequest: NetworkRequest by lazy {
		NetworkRequest.Builder()
			.addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
			.addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
			.addTransportType(NetworkCapabilities.TRANSPORT_CELLULAR)
			.build()
	}

	fun registerForNetworkUpdates(application: MainApplication) {
		if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.M) {
			val connectivityManager =
				application.getSystemService(ConnectivityManager::class.java) as ConnectivityManager
			connectivityManager.requestNetwork(networkRequest, networkCallback)
		} else {

		}

	}
}

fun Context.isInternetAvailable(): Boolean {
	return NetworkConnectionManager.shared.isAvailable
}