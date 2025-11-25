package com.example.mytv.setting

import android.content.Intent
import android.graphics.Color
import com.example.mytv.base.BaseFragment
import com.example.mytv.databinding.FragmentActivationBinding
import com.example.mytv.storage

class ActivationFragment :
	BaseFragment<FragmentActivationBinding>(FragmentActivationBinding::inflate) {
	override fun initView() {
		super.initView()

		binding.btnActive.setOnSingleClickListener {
			activity?.let {
				startActivity(Intent(it, ActivationActivity::class.java))
			}
		}
	}

	override fun onResume() {
		super.onResume()
		binding.tvEmail.text = if (storage.isActivated) "Activated" else "Not Activated"
		binding.tvEmail.setTextColor(if (storage.isActivated) Color.GREEN else Color.RED)
		binding.btnActive.visibility = if (storage.isActivated) android.view.View.GONE else android.view.View.VISIBLE
	}
}