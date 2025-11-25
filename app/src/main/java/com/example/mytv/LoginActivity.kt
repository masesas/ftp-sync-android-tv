package com.example.mytv

import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Color
import android.net.Uri
import android.os.Bundle
import android.util.Log
import android.util.TypedValue
import android.view.View.GONE
import android.view.View.VISIBLE
import com.example.mytv.databinding.ActivityLoginBinding
import com.example.mytv.setting.SettingActivity
import com.example.mytv.setting.setOnSingleClickListener
import com.google.firebase.database.DataSnapshot
import com.google.firebase.database.DatabaseError
import com.google.firebase.database.ValueEventListener
import com.google.firebase.database.getValue
import com.google.firebase.database.ktx.database
import com.google.firebase.ktx.Firebase
import com.google.zxing.BarcodeFormat
import com.google.zxing.MultiFormatWriter
import com.google.zxing.WriterException
import java.util.Date

val Date.timeInSeconds: Long
	get() = time / 1000

class LoginActivity : BaseActivity<ActivityLoginBinding>(ActivityLoginBinding::inflate) {

	private fun next() {
		if (!storage.isTutorial) {
			startActivity(Intent(this, SyncActivity::class.java))
			finish()
		} else {
			startActivity(Intent(this, SettingActivity::class.java))
			finish()
		}
	}

	override fun setupView(savedInstanceState: Bundle?) {
		super.setupView(savedInstanceState)
		if (storage.isLogin) {
			next()
		} else {
			binding.btnLogin.visibility = if (!isAndroidTV()) VISIBLE else GONE
			binding.groupQR.visibility = if (isAndroidTV()) VISIBLE else GONE
			binding.btnLoginQR.visibility = if (!isAndroidTV()) VISIBLE else GONE

			binding.btnLoginQR.setOnSingleClickListener {
				if (binding.btnLogin.visibility == VISIBLE) {
					binding.btnLogin.visibility = GONE
					binding.groupQR.visibility = VISIBLE
					binding.btnLoginQR.text = "Login with QR"
				} else {
					binding.btnLogin.visibility = VISIBLE
					binding.groupQR.visibility = GONE
					binding.btnLoginQR.text = "Login with browser"
				}
			}

			binding.btnLogin.setOnSingleClickListener {
				try {
					val link = genCodeAndObserveValue()
					startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(link)))
				} catch (e: Exception) {
					Log.d("LoginActivity", "setupView: ${e.message}")
				}
			}

			val link = genCodeAndObserveValue()
			binding.imgQR.setImageBitmap(link.generateQRCode())
			binding.imgQR.setBackgroundColor(Color.WHITE)
		}
	}

	private fun genCodeAndObserveValue(): String {
		val code = Date().timeInSeconds.toString()
		val link = "https://tvsignage-87a9b.web.app?appid=${code}"
		val codeRef = Firebase.database.getReference(code)
		codeRef.addValueEventListener(object : ValueEventListener {
			override fun onDataChange(snapshot: DataSnapshot) {
				val value: String? = snapshot.getValue<String>()
				value?.let {
					storage.token = value
					next()
				}
			}

			override fun onCancelled(error: DatabaseError) {

			}
		})
		return link
	}

	private fun String.generateQRCode(): Bitmap? {
		return try {
			val multiFormatWriter = MultiFormatWriter()

			// Convert 1 dp to pixels
			val marginInDp = 4f
			val marginInPixels = TypedValue.applyDimension(
				TypedValue.COMPLEX_UNIT_DIP, marginInDp, this@LoginActivity.resources.displayMetrics
			).toInt()

			// Generate the BitMatrix with a size larger than the required size by twice the margin
			val qrCodeSize = 400 // Define your desired size for the QR code
			val bitMatrix =
				multiFormatWriter.encode(this, BarcodeFormat.QR_CODE, qrCodeSize, qrCodeSize)

			// Calculate the actual width and height of the QR code without padding
			val enclosingRectangle = bitMatrix.enclosingRectangle
			val qrWidth = enclosingRectangle[2]
			val qrHeight = enclosingRectangle[3]
			val startX = enclosingRectangle[0]
			val startY = enclosingRectangle[1]

			// Create a new Bitmap with the required size plus the margin
			val bitmap = Bitmap.createBitmap(
				qrWidth + 2 * marginInPixels,
				qrHeight + 2 * marginInPixels,
				Bitmap.Config.ARGB_8888
			)
			for (y in 0 until qrHeight) {
				for (x in 0 until qrWidth) {
					val color = if (bitMatrix.get(
							x + startX,
							y + startY
						)
					) 0xFF000000.toInt() else 0xFFFFFFFF.toInt()
					bitmap.setPixel(x + marginInPixels, y + marginInPixels, color)
				}
			}
			bitmap

		} catch (e: WriterException) {
			e.printStackTrace()
			null
		}
	}

}