package com.example.mytv.setting

import android.view.View
import android.widget.Toast
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.lifecycleScope
import com.example.mytv.DriveFile
import com.example.mytv.DriveFile.Companion.root
import com.example.mytv.LocalFileHelper
import com.example.mytv.SyncActivity
import com.example.mytv.base.BaseDialogFragment
import com.example.mytv.databinding.DialogChangePathBinding
import com.example.mytv.ftp.model.FtpSyncSetting
import com.example.mytv.storage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.text.SimpleDateFormat
import java.util.Date

class ChangePathDialog :
    BaseDialogFragment<DialogChangePathBinding>(DialogChangePathBinding::inflate) {
    private val displayPath = MutableLiveData("root")
    private val currentData = MutableLiveData<List<DriveFile>>(emptyList())
    private val showProgress = MutableLiveData(false)

    private val adapter: ChangePathAdapter by lazy {
        ChangePathAdapter { selected ->
            mainApplication.ftpConfigStorage.saveSyncSetting(
                FtpSyncSetting(
                    dir = selected.name,
                    lastDownloadDateStr = SimpleDateFormat("dd-MM-yyyy HH:mm").format(Date())
                )
            )

            mainApplication.ftpSyncManager.triggerManualSync()
            dismiss()
            Toast.makeText(requireContext(), "Sync Started", Toast.LENGTH_SHORT).show()
        }
    }

    override fun setupView() {
        super.setupView()

        binding.recycler.apply {
            adapter = this@ChangePathDialog.adapter
        }

        currentData.observe(this) {
            adapter.setupList(it)
        }

        displayPath.observe(this) {
            binding.textView7.text = it
            binding.btnBack.visibility = if (it == "root") View.GONE else View.VISIBLE
        }
        showProgress.observe(this) {
            binding.progressView.visibility = if (it) View.VISIBLE else View.GONE
        }

        binding.btnSelect.setOnSingleClickListener {
            CoroutineScope(Dispatchers.Main).launch {
                val delete = LocalFileHelper.deleteAllFile()
                if (delete) {
                    storage.folderPath = displayPath.value ?: "root"
                    storage.folderID = pathID.lastOrNull()?.id ?: "root"
                    (activity as? SettingActivity)?.updatePath()
                    (activity as? SyncActivity)?.updatePath()
                    dismiss()
                }
            }
        }

        binding.btnBack.setOnSingleClickListener {
            pathID.removeLastOrNull()
            displayPath.postValue(pathID.joinToString("/") { it.name })
            pathID.lastOrNull()?.let {
                getFolder(it.id)
            }
        }

        getFolderFTP()
    }

    private var cacheData = mutableMapOf<String, List<DriveFile>>()
    private var pathID = mutableListOf(root)

    private fun getFolderFTP() {
        showProgress.postValue(true)
        lifecycleScope.launch {
            val dirs = mainApplication.ftpClientWrapper.listDirectory()
            val driveFiles = dirs.map {
                DriveFile(
                    kind = it.group,
                    id = it.name,
                    name = it.name,
                    mimeType = it.name,
                )
            }.toList()

            currentData.postValue(driveFiles)
            showProgress.postValue(false)

            withContext(Dispatchers.IO) {
                mainApplication.ftpClientWrapper.disconnect()
            }
        }
    }

    private fun getFolder(id: String = "root") {
        //showProgress.postValue(true)
        /*lifecycleScope.launch {
            if (cacheData.contains(id)) {
                cacheData[id]?.let {
                    currentData.postValue(it)
                }
                showProgress.postValue(false)
            } else {
                val data = ApiClient.getFolder(id)
                cacheData[id] = data
                currentData.postValue(data)
                showProgress.postValue(false)
            }
        }*/
    }
}