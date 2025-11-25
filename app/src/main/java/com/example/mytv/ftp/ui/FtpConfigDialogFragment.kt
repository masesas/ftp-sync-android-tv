package com.example.mytv.ftp.ui

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.DialogFragment
import com.example.mytv.BuildConfig
import com.example.mytv.databinding.DialogFtpConfigBinding
import com.example.mytv.ftp.infrastructure.FtpConfigStorageImpl
import com.example.mytv.ftp.infrastructure.FtpSyncManager
import com.example.mytv.ftp.config.FtpConfigStorage
import com.example.mytv.ftp.model.FtpConfiguration

class FtpConfigDialogFragment(
    private val ftpSyncManager: FtpSyncManager,
    private val ftpConfigStorage: FtpConfigStorage
) : DialogFragment() {
    private lateinit var binding: DialogFtpConfigBinding

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val context = requireContext()
        isCancelable = false
    }

    override fun onCreateView(
        inflater: LayoutInflater, container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        binding = DialogFtpConfigBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        ftpSyncManager.storage.getConfig().value?.let {
            binding.etUrl.setText(it.serverUrl)
            binding.etUsername.setText(it.username)
            binding.etPassword.setText(it.password)
            binding.btnSave.requestFocus()
        } ?: run {
            if (BuildConfig.DEBUG) {
                binding.etUrl.setText("172.25.224.1")
                binding.etUsername.setText("ftp-android-tv")
                binding.etPassword.setText("1234567890")
            }
        }

        binding.btnSave.setOnClickListener {
            LoadingDialog.showLoadingDialog(requireContext())
            val url = binding.etUrl.text.toString().trim()
            val user = binding.etUsername.text.toString().trim()
            val pass = binding.etPassword.text.toString().trim()

            if (url.isEmpty() || user.isEmpty() || pass.isEmpty()) {
                Toast.makeText(context, "All fields are required.", Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }


            LoadingDialog.dismissLoadingDialog()
            Toast.makeText(context, "FTP sync configured and scheduled.", Toast.LENGTH_LONG).show()
            dismiss()
        }

        binding.btnCancel.setOnClickListener {
            dismiss()
        }
    }
}