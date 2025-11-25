package com.example.mytv.setting

import android.os.Bundle
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.lifecycleScope
import com.example.mytv.ApiClient.getUserInfo
import com.example.mytv.base.BaseFragment
import com.example.mytv.databinding.FragmentAccountBinding
import com.example.mytv.ftp.ui.FtpConfigDialogFragment
import com.example.mytv.storage
import kotlinx.coroutines.launch

class AccountFragment : BaseFragment<FragmentAccountBinding>(FragmentAccountBinding::inflate) {

    lateinit var ftpDialog: FtpConfigDialogFragment

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        ftpDialog = FtpConfigDialogFragment(
            ftpConfigStorage = mainApplication.ftpConfigStorage,
            ftpSyncManager = mainApplication.ftpSyncManager
        )
    }

    private val email = MutableLiveData<String>(storage.email)
    override fun initView() {
        super.initView()
        mainApplication.ftpConfigStorage.getSyncSetting().observe(this) {
            it?.let { path ->
                binding.tvEmail.text = "last sync ${path.lastDownloadDateStr}"
            } ?: run {
                binding.tvEmail.text = "Not yet sync"
            }
        }

        binding.btnConnections.setOnClickListener {
            ftpDialog.show(childFragmentManager, "ftp_dialog")
        }

        email.observe(this) {
            //binding.tvEmail.text = it
        }

        if (storage.email.isEmpty()) {
            //getUser()
        }
    }

    private fun getUser() {
        lifecycleScope.launch {
            getUserInfo()?.let {
                storage.email = it
                email.postValue(it)
            }
        }
    }
}