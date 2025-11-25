package com.example.mytv.setting

import android.app.Activity
import android.os.Bundle
import android.widget.Toast
import com.example.mytv.BaseActivity
import com.example.mytv.databinding.ActivityActivationBinding
import com.example.mytv.storage

class ActivationActivity :
	BaseActivity<ActivityActivationBinding>(ActivityActivationBinding::inflate) {

		companion object {
			const val CODE_LENGTH = 8
		}

	override fun setupView(savedInstanceState: Bundle?) {
		super.setupView(savedInstanceState)

		binding.btnDone.setOnSingleClickListener {
			val code = binding.editTextText.text.toString()

			fun String.isActivate(): Boolean {
				return length >= 2 && takeLast(2).sumOf { if (it.isDigit()) { it.digitToInt() } else { 0 }} == 9
			}

			if (code.length >= CODE_LENGTH && code.isActivate()) {
				storage.isActivated = true
				setResult(RESULT_OK)
				finish()
			} else {
				setResult(Activity.RESULT_CANCELED)
				Toast.makeText(this, "Invalid code", Toast.LENGTH_SHORT).show()
			}
		}
	}
}