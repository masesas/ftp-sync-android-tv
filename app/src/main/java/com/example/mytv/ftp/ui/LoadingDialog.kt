package com.example.mytv.ftp.ui

import android.app.AlertDialog
import android.content.Context
import android.view.LayoutInflater
import com.example.mytv.databinding.DialogLoadingBinding

object LoadingDialog {
    private var dialog: AlertDialog? = null
    private var _binding: DialogLoadingBinding? = null
    private val binding get() = _binding!!

    fun showLoadingDialog(context: Context, message: String = "Please a wait...") {
        if (dialog?.isShowing == true) return

        val builder = AlertDialog.Builder(context)
        _binding = DialogLoadingBinding.inflate(LayoutInflater.from(context))

        binding.tvLoadingMessage.text = message

        builder.setView(binding.root)
        builder.setCancelable(false)

        dialog = builder.create()
        dialog?.show()
    }

    fun dismissLoadingDialog() {
        if (dialog?.isShowing == true) {
            dialog?.dismiss()
            dialog = null
            _binding = null // Release the binding when the dialog is dismissed
        }
    }
}