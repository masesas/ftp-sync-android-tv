package com.example.mytv.setting

import com.example.mytv.base.BaseFragment
import com.example.mytv.databinding.FragmentGoogleDriveBinding

class GoogleDriveFragment :
	BaseFragment<FragmentGoogleDriveBinding>(FragmentGoogleDriveBinding::inflate) {
	override fun initView() {
		super.initView()

        mainApplication.ftpConfigStorage.getSyncSetting().observe(this) {
            it?.let { path ->
                binding.tvEmail.text = path.dir
            } ?: run {
                binding.tvEmail.text = "Not selected"
            }
        }

		binding.btnChangePath.setOnSingleClickListener {
			val fr = ChangePathDialog()
			fr.show(childFragmentManager, "ChangePathDialog")
		}
	}
}