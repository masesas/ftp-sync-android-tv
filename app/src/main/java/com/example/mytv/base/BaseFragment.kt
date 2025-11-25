package com.example.mytv.base

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.viewbinding.ViewBinding
import com.example.mytv.MainApplication

typealias Inflate2<B> = (LayoutInflater, ViewGroup?, Boolean) -> B

abstract class BaseFragment<B : ViewBinding>(private val inflate: Inflate2<B>) : Fragment() {
	private var _binding: B? = null

	open val isReloadView = true
	val binding: B
		get() = _binding ?: error("Not found binding")

	override fun onCreateView(
		inflater: LayoutInflater, container: ViewGroup?, savedInstanceState: Bundle?
	): View? {
		if (!isReloadView && _binding != null) {
			return _binding?.root
		} else {
			_binding = inflate.invoke(inflater, container, false)
			initView()
			return _binding?.root
		}
	}

	fun isDestroyed(): Boolean = _binding == null

	override fun onDestroyView() {
		super.onDestroyView()
		if (isReloadView) {
			_binding = null
		}
	}

	open fun initView() {}

    val mainApplication: MainApplication
        get() = requireActivity().application as MainApplication

}
