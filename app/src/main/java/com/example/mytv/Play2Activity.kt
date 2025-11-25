package com.example.mytv

import android.annotation.SuppressLint
import android.app.AlertDialog
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.os.Bundle
import android.util.AttributeSet
import android.util.Log
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.animation.Animation
import android.view.animation.AnimationUtils
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.Toast
import androidx.annotation.AnimRes
import androidx.annotation.AttrRes
import androidx.core.view.children
import androidx.fragment.app.FragmentActivity
import androidx.lifecycle.MutableLiveData
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView
import androidx.viewbinding.ViewBinding
import com.bumptech.glide.Glide
import com.example.mytv.databinding.ActivityPlayTBinding
import com.example.mytv.setting.ActivationActivity
import com.example.mytv.setting.SettingActivity
import com.example.mytv.setting.setOnSingleClickListener
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.cancelChildren
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch


typealias Inflate<B> = (LayoutInflater) -> B

abstract class BaseActivity<B : ViewBinding>(private val inflate: Inflate<B>) :
	FragmentActivity() {

	open val binding: B by lazy { inflate(layoutInflater) }

	override fun onCreate(savedInstanceState: Bundle?) {
		super.onCreate(savedInstanceState)
		setContentView(binding.root)
		setupView(savedInstanceState)
	}

	open fun setupView(savedInstanceState: Bundle?) {}

    val mainApplication: MainApplication
        get() = application as MainApplication
}

class Play2Activity : BasePermissionActivity<ActivityPlayTBinding>(ActivityPlayTBinding::inflate) {

	private var showSetting = MutableLiveData(false to false)
	private var showSettingJob: Job? = null

	override fun onPermissionGranted() {
		super.onPermissionGranted()
		DownloadHelper.autoSync()
	}

	override fun setupView(savedInstanceState: Bundle?) {
		super.setupView(savedInstanceState)
		showSetting.observe(this) { show ->
			val showButton = show.first
			val showShadown = show.second
			binding.btnSetting.visibility = if (showButton) View.VISIBLE else View.GONE
			if (showButton) {
				binding.btnSetting.requestFocus()
			} else {
				binding.btnSetting.clearFocus()
			}

			if (showShadown) {
				showSettingJob?.cancelChildren()
				showSettingJob?.cancel()
				showSettingJob = lifecycleScope.launch {
					delay(3000)
					showSetting.postValue(false to false)
				}
			} else {
				showSettingJob?.cancelChildren()
				showSettingJob?.cancel()
			}
		}

		binding.btnSetting.setOnSingleClickListener {
			startActivity(Intent(this, SettingActivity::class.java))
		}
		binding.container.setOnClickListener {
			if (showSetting.value?.first == true) {
				showSetting.postValue(false to false)
			} else {
				showSetting.postValue(true to true)
			}
		}

		startPlay(getLocalFile())
	}

	private fun getLocalFile(): List<PlayModel> {
		val data = getListPlay()
		if (data.isEmpty()) {
			binding.btnSetting.performClick()
			Toast.makeText(this, "No file to play", Toast.LENGTH_SHORT).show()
			finish()
		}
//		Log.d("Play2Activity", "getLocalFile: ${data}")
		return data
	}

	private fun startPlay(medias: List<PlayModel>) {
		var currentPresentIndex = 0
		fun play(index: Int) {
			medias.getOrNull(index)?.show {
				currentPresentIndex++
				if (currentPresentIndex > medias.size - 1) {
					DownloadHelper.autoSync()

					if (!storage.isActivated) {
						showAlertDialog()
					} else {
						startPlay(getLocalFile())
					}
				} else {
					play(currentPresentIndex)
				}
			}
		}

		play(currentPresentIndex)
	}

	override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
		super.onActivityResult(requestCode, resultCode, data)
		if (requestCode == 200 && resultCode == RESULT_OK) {
			startPlay(getLocalFile())
		} else {
			showAlertDialog()
		}
	}

	private fun showAlertDialog() {
		val alertDialog = AlertDialog.Builder(this)
			.setMessage("アクティベーションされていないためループ再生できません。こちらからアクティベートしてください。")
			.setPositiveButton("Activation") { dialog, which ->
				dialog.dismiss()
				startActivityForResult(
					Intent(this, ActivationActivity::class.java),
					200
				)
			}.setNegativeButton("Cancel") { dialog, which ->
				dialog.dismiss()
				this.finish()
			}
			.create()

		alertDialog.show()
	}

	fun FrameLayout.mAddView(view: PresentView, isFadeOut: Boolean = false) {
		addView(
			view.view,
			if (isFadeOut) childCount - 1 else childCount,
			FrameLayout.LayoutParams(MATCH_PARENT, MATCH_PARENT)
		)
	}

	fun PlayModel.show(completion: () -> Unit) {
		val view = getView(completion)
		when (animType) {
			AnimType.FADE_OUT -> {
				val last = binding.container.children.lastOrNull()
				binding.container.mAddView(view, true)
				last?.let { animType.anime(it) }
			}

			else -> {
				binding.container.mAddView(view)
				animType.anime(view.view)
			}
		}

		if (view.view is CImageView) {
			binding.container.isClickable = true
		} else {
			binding.container.isClickable = false
		}

		(view.view as? CPlayVideoView)?.onShowController = {
			showSetting.postValue(it to false)
		}

		if (binding.container.childCount > 3) {
			binding.container.removeViewAt(0)
		}
	}

	private fun PlayModel.getView(completion: () -> Unit): PresentView {
		return when (mediaType) {
			MediaType.PHOTO -> CImageView(this@Play2Activity).apply {
				src = this@getView
				onComplete = completion
			}

			MediaType.VIDEO -> CPlayVideoView(this@Play2Activity).apply {
				src = this@getView
				onComplete = completion
			}
		}
	}
}

interface PresentView {
	var onComplete: (() -> Unit)?
	val view: View
}

class CImageView : ImageView, PresentView {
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

	var src: PlayModel? = null
	override var onComplete: (() -> Unit)? = null
	override val view: View get() = this

	private var job: Job? = null

	private fun initView(attrs: AttributeSet?) {
		setBackgroundColor(Color.BLACK)
	}

	override fun onAttachedToWindow() {
		super.onAttachedToWindow()
		Glide.with(this.context).load(src?.getUrl()).into(this)
		job = CoroutineScope(Dispatchers.Main).launch {
			delay((src?.duration ?: 0) * 1000)
			onComplete?.invoke()
		}
	}

	override fun onDetachedFromWindow() {
		super.onDetachedFromWindow()
		job?.cancelChildren()
		job?.cancel()
		job = null
	}
}

class CPlayVideoView : PlayerView, PresentView {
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

	var onShowController: ((Boolean) -> Unit)? = null

	private var mPlayer: ExoPlayer? = null
	var src: PlayModel? = null
	override var onComplete: (() -> Unit)? = null
	override val view: View get() = this
	private var job: Job? = null

	private fun initView(attrs: AttributeSet?) {
		setBackgroundColor(Color.BLACK)
		isClickable = true
		isFocusable = true

		findViewById<View>(androidx.media3.ui.R.id.exo_settings).visibility =
			View.GONE
		findViewById<View>(androidx.media3.ui.R.id.exo_rew_with_amount).visibility =
			View.GONE
		findViewById<View>(androidx.media3.ui.R.id.exo_ffwd_with_amount).visibility =
			View.GONE

		findViewById<View>(androidx.media3.ui.R.id.exo_prev).visibility =
			View.GONE
		findViewById<View>(androidx.media3.ui.R.id.exo_next).visibility =
			View.GONE
	}

	private val listener = object : Player.Listener {
		override fun onPlayerError(error: PlaybackException) {
			super.onPlayerError(error)
			removeListener()
			onComplete?.invoke()
		}

		override fun onIsPlayingChanged(isPlaying: Boolean) {
			super.onIsPlayingChanged(isPlaying)
			onShowController?.invoke(!isPlaying)
		}

		@SuppressLint("UnsafeOptInUsageError")
		override fun onPlaybackStateChanged(playbackState: Int) {
			super.onPlaybackStateChanged(playbackState)
			val duration = src?.duration ?: -1

			if (playbackState == Player.STATE_READY) {
				this@CPlayVideoView.hideController()
			}

			if (duration < 0 && playbackState == Player.STATE_ENDED) {
				removeListener()
				mPlayer?.pause()
				onComplete?.invoke()
			}
		}
	}

	private fun removeListener() {
		try {
			isClickable = false
			isFocusable = false
			clearFocus()
			mPlayer?.removeListener(listener)
		} catch (e: Throwable) {

		} catch (e: Exception) {
		}
	}

	override fun onAttachedToWindow() {
		super.onAttachedToWindow()
		mPlayer = ExoPlayer.Builder(this.context).build()
		val mediaItem = MediaItem.Builder()
			.setUri(src?.getUrl())
			.setMediaId(src?.getUrl()!!)
			.build()

		mPlayer?.addListener(listener)
		mPlayer?.setMediaItem(mediaItem)
		this.player = mPlayer

		val duration = src?.duration ?: -1
		if (duration >= 0) {
			job = CoroutineScope(Dispatchers.Main).launch {
				delay((src?.duration ?: 0) * 1000)
				removeListener()
				mPlayer?.pause()
				onComplete?.invoke()
			}
		}

		mPlayer?.prepare()
		mPlayer?.play()
	}

	override fun onDetachedFromWindow() {
		super.onDetachedFromWindow()
		mPlayer?.pause()
		mPlayer?.stop()
		mPlayer?.release()
		mPlayer?.removeListener(listener)
		mPlayer = null

		job?.cancelChildren()
		job?.cancel()
		job = null
	}
}

enum class AnimType {
	FADE_IN, FADE_OUT, SLIDE_IN, SLIDE_OUT, NONE;

	@get:AnimRes
	val animeId: Int
		get() = when (this) {
			FADE_IN -> R.anim.fade_in
			FADE_OUT -> R.anim.fade_out
			SLIDE_OUT -> R.anim.slide_from_left_to_right
			SLIDE_IN -> R.anim.slide_from_right_to_left
			NONE -> R.anim.fade_in_min
		}


	fun anime(view: View) {
		when (this) {
			FADE_OUT -> {
				val animation = AnimationUtils.loadAnimation(view.context, animeId)

				// Set up the listener
				animation.setAnimationListener(object : Animation.AnimationListener {
					override fun onAnimationStart(animation: Animation?) {
					}

					override fun onAnimationEnd(animation: Animation?) {
						view.alpha = 0f
					}

					override fun onAnimationRepeat(animation: Animation?) {
					}
				})

				// Start the animation
				view.startAnimation(animation)
			}

			else -> view.startAnimation(AnimationUtils.loadAnimation(view.context, animeId))
		}
	}
}