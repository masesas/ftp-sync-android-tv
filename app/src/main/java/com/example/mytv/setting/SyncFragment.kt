package com.example.mytv.setting

import android.view.View
import android.widget.AdapterView
import android.widget.ArrayAdapter
import com.example.mytv.AutoSyncTime
import com.example.mytv.AutoSyncTime.Companion.selectedPos
import com.example.mytv.R
import com.example.mytv.base.BaseFragment
import com.example.mytv.databinding.FragmentSyncBinding
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

fun Date.format(pattern: String): String {
    val formatter = SimpleDateFormat(pattern, Locale.getDefault())
    return formatter.format(this)
}

class SyncFragment : BaseFragment<FragmentSyncBinding>(FragmentSyncBinding::inflate) {
    override fun initView() {
        super.initView()
        //binding.swAutoSync.isChecked = storage.isAutoSync
        mainApplication.ftpConfigStorage.getSyncSetting().observe(this) {
            it?.let { setting ->
                val lastDownloadDate =
                    SimpleDateFormat("dd-MM-yyyy HH:mm").parse(setting.lastDownloadDateStr)
                binding.tvLast.text = setting.lastDownloadDateStr

                if (lastDownloadDate != null) {
                    val next = lastDownloadDate.time.plus(setting.syncMinutes * 60 * 1000)
                    binding.tvNext.text = SimpleDateFormat("dd-MM-yyyy HH:mm").format(Date(next))
                }

                binding.swAutoSync.isChecked = setting.isAutoSync
                binding.spinner.isEnabled = setting.isAutoSync

                val syncTimeStr = if (setting.syncMinutes <= 60) {
                    "${setting.syncMinutes}m"
                } else {
                    "${setting.syncMinutes / 60}h"
                }

                val syncTimePos = AutoSyncTime.list.indexOf(syncTimeStr)
                binding.spinner.setSelection(syncTimePos)
            } ?: run {
                binding.tvLast.text = "Not yet sync"
                binding.tvNext.text = "Not yet sync"
                binding.swAutoSync.isChecked = false
                binding.spinner.isEnabled = false
            }
        }

        /*(activity as? SettingActivity)?.apply {
            lastSyncTime.observe(this@SyncFragment) {
                this@SyncFragment.binding.tvLast.text = it?.format("yyyy/MM/dd HH:mm:ss") ?: "-"
            }

            nextSyncTime.observe(this@SyncFragment) {
                this@SyncFragment.binding.tvNext.text =
                    if (storage.isAutoSync) it?.format("yyyy/MM/dd HH:mm:ss") ?: "-" else "-"
            }
        }*/

        val adapter = ArrayAdapter(
            this.requireContext(),
            android.R.layout.simple_spinner_item, // Layout for the spinner
            AutoSyncTime.list
        )
        adapter.setDropDownViewResource(R.layout.item_synce_time)
        binding.spinner.adapter = adapter
        //updateUI(storage.isAutoSync)
        binding.swAutoSync.setOnCheckedChangeListener { buttonView, isChecked ->
            /* storage.isAutoSync = isChecked
             (activity as? SettingActivity)?.updateSyncTime()
             binding.spinner.isEnabled = isChecked
             */
            mainApplication.ftpConfigStorage.updateSyncSetting(
                isAutoSync = isChecked
            );
            updateUI(isChecked)
        }

        //binding.spinner.isEnabled = storage.isAutoSync

        //binding.spinner.setSelection(selectedPos)

        binding.btnBack.setOnSingleClickListener {
            //DownloadHelper.autoSync(manualSync = true)
            mainApplication.ftpSyncManager.triggerManualSync()
        }

        //binding.btnBack.visibility = if (!storage.isTutorial) View.VISIBLE else View.GONE

        binding.spinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(
                parent: AdapterView<*>,
                view: View?,
                position: Int,
                id: Long
            ) {
                val selectedOption = parent.getItemAtPosition(position).toString()
                /*storage.autoSyncTime = AutoSyncTime.get(selectedOption).time
                (activity as? SettingActivity)?.updateSyncTime()*/

                val isHours = selectedOption.lowercase().contains("h")
                val selectedInt = selectedOption.replace(
                    "\\D".toRegex(),
                    ""
                ).toInt()

                mainApplication.ftpConfigStorage.updateSyncSetting(
                    minutes = if(isHours) selectedInt * 60 else selectedInt
                );
            }

            override fun onNothingSelected(parent: AdapterView<*>) {
                // Handle the case when nothing is selected, if necessary
            }
        }
    }

    private fun updateUI(isChecked: Boolean) {
        binding.tvNext.visibility = if (isChecked) View.VISIBLE else View.GONE
        binding.textView2.visibility = if (isChecked) View.VISIBLE else View.GONE
        binding.textView4.visibility = if (isChecked) View.VISIBLE else View.GONE
        binding.spinner.visibility = if (isChecked) View.VISIBLE else View.GONE
    }
}