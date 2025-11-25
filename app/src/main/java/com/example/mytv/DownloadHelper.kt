package com.example.mytv

import android.app.DownloadManager
import android.content.BroadcastReceiver
import android.content.Context
import android.content.Context.RECEIVER_EXPORTED
import android.content.Intent
import android.content.IntentFilter
import android.net.Uri
import android.os.Build
import android.os.Environment
import android.util.Log
import android.widget.Toast
import com.example.mytv.base.isInternetAvailable
import com.example.mytv.setting.format
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.launch
import java.util.Date

object DownloadHelper {

	enum class DownloadState {
		Checking, Downloading, Downloaded, Error
	}

	class DownloadReceiver(private val downloaded: (Long) -> Unit) : BroadcastReceiver() {
		override fun onReceive(context: Context?, intent: Intent?) {
			val action = intent?.action

			if (DownloadManager.ACTION_DOWNLOAD_COMPLETE == action) {
				val downloadId = intent.getLongExtra(DownloadManager.EXTRA_DOWNLOAD_ID, -1)
				downloaded(downloadId)
			}
		}
	}

	var sharedState = MutableStateFlow(DownloadState.Checking)

	private val downloadingListId = mutableSetOf<Long>()

	private fun unregister() {
		MainApplication.instance.unregisterReceiver(receiver)
	}

	private val receiver = DownloadReceiver {
		downloadingListId.remove(it)
		if (downloadingListId.isEmpty()) {
			completion()
			unregister()
		}
	}

	private fun completion() {
		storage.downloadedList = remoteList
		sharedState.value = DownloadState.Downloaded
		autoSync()
	}

	private suspend fun downloadFile(
		downloadManager: DownloadManager, downloadUrl: String, name: String, mimeType: String
	): Long {
		LocalFileHelper.createFolder()
		val request = DownloadManager.Request(Uri.parse(downloadUrl))

		val headers = ApiClient.getHeaders()
		for (header in headers) {
			request.addRequestHeader(header.key, header.value)
		}

		request.setMimeType(mimeType)
		request.setDescription(name)

		request.setTitle(name)
		request.setDestinationInExternalPublicDir(Environment.DIRECTORY_DOCUMENTS, "/myTV/$name")

		return downloadManager.enqueue(request)
	}

	private val downloadManager: DownloadManager? by lazy {
		MainApplication.instance.getSystemService(Context.DOWNLOAD_SERVICE) as? DownloadManager
	}

	private var remoteList = ""
	private var isPending = false

	private var syncJob: Job? = null

	fun autoSync(force: Boolean = false, manualSync: Boolean = false) {
		try {
			tryAutoSync(force, manualSync)
		} catch (e: Throwable) {
			Log.e("APP LOG ERROR", e.toString())
			Toast.makeText(activeActivity(), e.toString(), Toast.LENGTH_SHORT).show()
 		} catch (e: Exception) {
			Log.e("APP LOG ERROR", e.toString())
			Toast.makeText(activeActivity(), e.toString(), Toast.LENGTH_SHORT).show()
		 }
	}

	fun tryAutoSync(force: Boolean = false, manualSync: Boolean = false) = synchronized(this) {
		if (!MainApplication.instance.isInternetAvailable()) return
		if (sharedState.value == DownloadState.Downloading) return
		if (manualSync) {
			isPending = false
			syncJob?.cancelChildren()
			syncJob?.cancel()
			syncJob = null
			CoroutineScope(Dispatchers.IO).launch { sync() }
			return
		}
		if (force) {
			isPending = false
			syncJob?.cancelChildren()
			syncJob?.cancel()
			syncJob = null
		}
		if (isPending) return
		if (!storage.needSync) return
		syncJob = CoroutineScope(Dispatchers.IO).launch {
			val nextSyncDate = storage.nextSyncDate
			if (nextSyncDate == null || nextSyncDate.before(Date())) {
				sync()
			} else {
				isPending = true
				val diff = nextSyncDate.time - Date().time
				delay(diff)
				isPending = false
				sync()
			}
		}
	}

	suspend fun sync() {
		try {
			storage.saveLastSync(Date())
			if (storage.folderID.trim().isEmpty()) {
				completion(); return
			}
			sharedState.value = DownloadState.Checking
			val driveFiles = ApiClient.getFile()
			remoteList = driveFiles.joinToString("||") { it.name }
			if (driveFiles.isEmpty()) {
				completion(); return
			}
			val localFiles = LocalFileHelper.getAllLocalFiles()?.toMutableList() ?: mutableListOf()
			for (index in (0 until localFiles.size).reversed()) {
				val file = localFiles[index]
				if (!driveFiles.any { it.name == file.name }) {
					try {
						file.delete()
						localFiles.removeAt(index)
					} catch (e: Exception) {
						Log.e("APP LOG ERROR", e.toString())
						Toast.makeText(activeActivity(), e.toString(), Toast.LENGTH_SHORT).show()
					}
				}
			}
			if (driveFiles.isEmpty()) {
				completion(); return
			}
			// check downloaded drive file
			for (index in (0 until driveFiles.size).reversed()) {
				val file = driveFiles[index]
				if (file.existsLocalFile()) {
					driveFiles.removeAt(index)
				}
			}

			if (driveFiles.isEmpty()) {
				completion(); return
			}
			sharedState.value = DownloadState.Downloading
			try {
				// download
				for (file in driveFiles) {
					val name = file.name
					downloadManager ?: return
					val id = downloadFile(
						downloadManager!!,
						"https://www.googleapis.com/drive/v3/files/${file.id}?alt=media",
						name,
						file.mimeType
					)
					downloadingListId.add(id)
				}

				val filter = IntentFilter(DownloadManager.ACTION_DOWNLOAD_COMPLETE)
				if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
					MainApplication.instance.registerReceiver(receiver, filter, RECEIVER_EXPORTED)
				} else {
					MainApplication.instance.registerReceiver(receiver, filter)
				}

			} catch (e: Exception) {
				Log.e("APP LOG ERROR", e.toString())
				completion(); return
			}
		} catch (e: Exception) {
			Log.e("APP LOG ERROR", e.toString())
			completion(); return
		}
	}
}