package com.example.mytv.setting

import android.content.Context
import android.util.AttributeSet
import android.widget.ImageView
import androidx.annotation.AttrRes
import com.example.mytv.R
import com.example.mytv.isAndroidTV

class CImageButton : ImageView {

	constructor(context: Context) : super(context) {
		initView(null)
	}

	constructor(context: Context, attrs: AttributeSet?) : super(context, attrs) {
		initView(attrs)
	}

	constructor(
		context: Context, attrs: AttributeSet?, @AttrRes defStyleAttr: Int
	) : super(context, attrs, defStyleAttr) {
		initView(attrs)
	}

	var onFocusChange: ((Boolean) -> Unit)? = null

	private fun initView(attrs: AttributeSet?) {
		isFocusable = isAndroidTV()
		setPadding(16, 16, 16, 16)
		if (isAndroidTV()) {
			setBackgroundResource(R.drawable.view_background)
			setOnFocusChangeListener { v, hasFocus ->
				onFocusChange?.invoke(hasFocus)
				setBackgroundResource(if (hasFocus) R.drawable.view_background_focused else R.drawable.view_background)
			}
		} else {
			setBackgroundResource(R.drawable.view_background_focused)
		}
	}
}