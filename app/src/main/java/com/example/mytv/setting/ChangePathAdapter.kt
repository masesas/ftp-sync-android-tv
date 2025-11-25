package com.example.mytv.setting

import android.view.LayoutInflater
import android.view.ViewGroup
import androidx.recyclerview.widget.RecyclerView
import androidx.viewbinding.ViewBinding
import com.example.mytv.DriveFile
import com.example.mytv.R
import com.example.mytv.databinding.ItemChosePathBinding
import com.example.mytv.isAndroidTV

class ChangePathAdapter(val onSelected: (DriveFile) -> Unit = {}) :
	RecyclerView.Adapter<BaseViewHolder<ItemChosePathBinding>>() {
	private var list = listOf<DriveFile>()
	override fun onCreateViewHolder(
		parent: ViewGroup,
		viewType: Int
	): BaseViewHolder<ItemChosePathBinding> {
		return BaseViewHolder(
			ItemChosePathBinding.inflate(
				LayoutInflater.from(parent.context),
				parent,
				false
			)
		).apply {
			binding.root.setOnSingleClickListener {
				onSelected(list[bindingAdapterPosition])
			}

			binding.root.isFocusable = isAndroidTV()

			binding.root.setOnFocusChangeListener { v, hasFocus ->
				v.setBackgroundResource(if (hasFocus) R.drawable.view_background_focused else R.drawable.view_background)
			}
		}
	}

	override fun getItemCount(): Int {
		return list.size
	}

	override fun onBindViewHolder(holder: BaseViewHolder<ItemChosePathBinding>, position: Int) {
		holder.binding.textView5.text = list.getOrNull(position)?.name
	}

	fun setupList(list: List<DriveFile>) {
		this.list = list
		notifyDataSetChanged()
	}
}

class BaseViewHolder<B : ViewBinding>(val binding: B) : RecyclerView.ViewHolder(binding.root)

