package com.example.mytv

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.view.LayoutInflater
import android.view.ViewGroup
import android.widget.RelativeLayout
import android.widget.Toast
import androidx.annotation.MainThread
import androidx.core.app.ActivityCompat
import androidx.lifecycle.lifecycleScope
import androidx.viewbinding.ViewBinding
import com.example.mytv.databinding.ActivitySyncBinding
import com.example.mytv.databinding.ViewSyncingBinding
import com.example.mytv.setting.ChangePathDialog
import com.example.mytv.setting.SettingActivity
import com.example.mytv.setting.setOnSingleClickListener
import kotlinx.coroutines.launch
import java.util.concurrent.atomic.AtomicBoolean

infix fun Context.hasPermissions(permissions: Array<String>): Boolean = permissions.all {
	ActivityCompat.checkSelfPermission(this, it) == PackageManager.PERMISSION_GRANTED
}

abstract class BasePermissionActivity<B : ViewBinding>(inflate: Inflate<B>) :
	BaseActivity<B>(inflate) {

	private fun getPermission(): Boolean {

		return if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
			hasPermissions(
				arrayOf(
					android.Manifest.permission.READ_MEDIA_IMAGES,
					android.Manifest.permission.READ_MEDIA_VIDEO,
				)
			)
		} else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
			hasPermissions(
				arrayOf(
					android.Manifest.permission.READ_EXTERNAL_STORAGE,
				)
			)
		} else {
			hasPermissions(
				arrayOf(
					android.Manifest.permission.READ_EXTERNAL_STORAGE
				)
			)
		}
	}

	override fun setupView(savedInstanceState: Bundle?) {
		super.setupView(savedInstanceState)
		if (getPermission()) {
			onPermissionGranted()
		} else {
			requestPermissions()
		}
	}

	private fun requestPermissions() {
		ActivityCompat.requestPermissions(
			this,
			if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
				arrayOf(
					android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
					android.Manifest.permission.READ_MEDIA_IMAGES,
					android.Manifest.permission.READ_MEDIA_VIDEO,
					android.Manifest.permission.MANAGE_EXTERNAL_STORAGE,
				)
			} else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R) {
				arrayOf(
					android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
					android.Manifest.permission.READ_EXTERNAL_STORAGE,
					android.Manifest.permission.MANAGE_EXTERNAL_STORAGE,
				)
			} else {
				arrayOf(
					android.Manifest.permission.WRITE_EXTERNAL_STORAGE,
					android.Manifest.permission.READ_EXTERNAL_STORAGE,
				)
			},

			1
		)
	}

	open fun onPermissionGranted() {

	}

	override fun onRequestPermissionsResult(
		requestCode: Int,
		permissions: Array<out String>,
		grantResults: IntArray
	) {
		super.onRequestPermissionsResult(requestCode, permissions, grantResults)
		if (getPermission()) {
			onPermissionGranted()
		}
	}
}

class SyncActivity : BasePermissionActivity<ActivitySyncBinding>(ActivitySyncBinding::inflate) {

	private var btnPlayClick = AtomicBoolean(false)

	override fun setupView(savedInstanceState: Bundle?) {
		super.setupView(savedInstanceState)
		binding.btnPlay.requestFocus()
		lifecycleScope.launch {
			DownloadHelper.sharedState.collect {
				binding.root.showProgress(
					it == DownloadHelper.DownloadState.Downloading,
					layoutInflater
				)

				if (it == DownloadHelper.DownloadState.Downloaded && btnPlayClick.get()) {
					btnPlayClick.set(false)
					binding.btnPlay.performClick()
				}
			}
		}

		LocalFileHelper.createFolder()

		binding.btnPlay.setOnSingleClickListener {
			val hasFile = getListPlay().isNotEmpty()
			btnPlayClick.set(true)
			if (!storage.needSync) {
				ChangePathDialog().show(supportFragmentManager, "ChangePathDialog")
			} else if (hasFile) {
				btnPlayClick.set(false)
				startActivity(Intent(this, Play2Activity::class.java))
			} else {
				Toast.makeText(this, "No media to play", Toast.LENGTH_SHORT).show()
				checkAndSync()
			}
		}

		binding.btnSetting.setOnSingleClickListener {
			startActivity(Intent(this, SettingActivity::class.java))
		}

		binding.btnPlay.requestFocus()

	}

	fun updatePath() {
		DownloadHelper.autoSync(true, true)
	}

	private fun checkAndSync() {
		val hasFile = !LocalFileHelper.getAllLocalFiles().isNullOrEmpty()
		if (!hasFile || storage.downloadedList.trim().isEmpty()) DownloadHelper.autoSync(
			true,
			manualSync = true
		) else {
			DownloadHelper.autoSync(true)
		}
	}

	override fun onPermissionGranted() {
		super.onPermissionGranted()
		if (!storage.needSync) {
			ChangePathDialog().show(supportFragmentManager, "ChangePathDialog")
		} else {
			checkAndSync()
		}
	}
}

@MainThread
@Synchronized
fun ViewGroup.showProgress(isShow: Boolean, layoutInflater: LayoutInflater) {
	if (isShow) {
		if (this.findViewById<RelativeLayout>(R.id.progressView) != null) return
		val progressView = ViewSyncingBinding.inflate(layoutInflater)
		addView(
			progressView.root,
			ViewGroup.LayoutParams(
				ViewGroup.LayoutParams.MATCH_PARENT,
				ViewGroup.LayoutParams.MATCH_PARENT
			)
		)
	} else {
		this.findViewById<RelativeLayout>(R.id.progressView)?.let {
			this.removeView(it)
		}
	}
}