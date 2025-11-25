package com.example.mytv.player

import android.net.Uri
import android.os.Bundle
import android.os.FileObserver
import android.util.Log
import android.view.View
import androidx.lifecycle.lifecycleScope
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import com.example.mytv.base.BaseFragment
import com.example.mytv.databinding.FragmentVideoPlayerBinding
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.io.File

class VideoPlayerFragment :
    BaseFragment<FragmentVideoPlayerBinding>(FragmentVideoPlayerBinding::inflate) {

    private var player: ExoPlayer? = null
    private var fileObserver: FileObserver? = null
    private val downloadDir by lazy {
        File(requireContext().getExternalFilesDir(null), "ftp_download")
    }

    companion object {
        private const val TAG = "VideoPlayerFragment"
        private val VIDEO_EXTENSIONS = arrayOf("mp4", "mkv", "avi", "mov", "webm", "3gp")
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)
        initializePlayer()
        setupFileObserver()
        loadVideoPlaylist()
    }

    private fun initializePlayer() {
        player = ExoPlayer.Builder(requireContext())
            .setMediaSourceFactory(DefaultMediaSourceFactory(requireContext()))
            .build().apply {
            binding.playerView.player = this
            repeatMode = Player.REPEAT_MODE_ALL
            playWhenReady = true

            addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    when (playbackState) {
                        Player.STATE_ENDED -> {
                            Log.d(TAG, "Playback ended")
                        }

                        Player.STATE_READY -> {
                            Log.d(
                                TAG,
                                "Player ready, current item: $currentMediaItemIndex/$mediaItemCount"
                            )
                        }

                        Player.STATE_BUFFERING -> {
                            Log.d(TAG, "Buffering...")
                        }

                        Player.STATE_IDLE -> {
                            Log.d(TAG, "Player idle")
                        }
                    }
                }

                override fun onMediaItemTransition(mediaItem: MediaItem?, reason: Int) {
                    mediaItem?.let {
                        val reasonStr = when (reason) {
                            Player.MEDIA_ITEM_TRANSITION_REASON_REPEAT -> "REPEAT"
                            Player.MEDIA_ITEM_TRANSITION_REASON_AUTO -> "AUTO"
                            Player.MEDIA_ITEM_TRANSITION_REASON_SEEK -> "SEEK"
                            Player.MEDIA_ITEM_TRANSITION_REASON_PLAYLIST_CHANGED -> "PLAYLIST_CHANGED"
                            else -> "UNKNOWN"
                        }
                        Log.d(
                            TAG,
                            "Playing: ${it.mediaMetadata.title} (reason: $reasonStr, index: $currentMediaItemIndex)"
                        )
                    }
                }

                override fun onIsPlayingChanged(isPlaying: Boolean) {
                    Log.d(TAG, "Is playing: $isPlaying")
                }

                override fun onPlayerError(error: PlaybackException) {
                    super.onPlayerError(error)
                    Log.e(TAG, "TYPE_SOURCE: " + error.errorCodeName);
                    Log.e(TAG, "Error: ${error.message}")
                    player?.seekToNextMediaItem()
                    player?.prepare()
                }
            })
        }
    }

    private fun setupFileObserver() {
        if (!downloadDir.exists()) {
            downloadDir.mkdirs()
        }

        fileObserver =
            object : FileObserver(downloadDir, CREATE or DELETE or MOVED_TO or MOVED_FROM) {
                override fun onEvent(event: Int, path: String?) {
                    when (event) {
                        CREATE, MOVED_TO -> {
                            path?.let {
                                if (isVideoFile(it)) {
                                    Log.d(TAG, "New video detected: $it")
                                    lifecycleScope.launch {
                                        reloadPlaylist()
                                    }
                                }
                            }
                        }

                        DELETE, MOVED_FROM -> {
                            path?.let {
                                if (isVideoFile(it)) {
                                    Log.d(TAG, "Video removed: $it")
                                    lifecycleScope.launch {
                                        reloadPlaylist()
                                    }
                                }
                            }
                        }
                    }
                }
            }.apply {
                startWatching()
            }
    }

    private fun loadVideoPlaylist() {
        lifecycleScope.launch {
            val videoFiles = getVideoFiles()
            if (videoFiles.isNotEmpty()) {
                setPlaylist(videoFiles)
            } else {
                Log.w(TAG, "No video files found in ${downloadDir.absolutePath}")
            }
        }
    }

    private suspend fun reloadPlaylist() = withContext(Dispatchers.Main) {
        val currentPosition = player?.currentPosition ?: 0
        val videoFiles = getVideoFiles()

        if (videoFiles.isNotEmpty()) {
            setPlaylist(videoFiles)
            player?.seekTo(0, currentPosition)
        } else {
            player?.clearMediaItems()
        }
    }

    private suspend fun getVideoFiles(): List<File> = withContext(Dispatchers.IO) {
        if (!downloadDir.exists()) {
            return@withContext emptyList()
        }

        Log.i(TAG, "Checking for video files in ${downloadDir.absolutePath}")
        downloadDir.listFiles()?.let {
            for (dir in it) {
                Log.i(TAG, "found video files in ${dir.absolutePath} ${dir.name} ${dir.totalSpace}")
            }
        }


        downloadDir.listFiles()
            ?.filter { it.isFile && isVideoFile(it.name) }
            ?.sortedBy { it.lastModified() }
            ?: emptyList()
    }

    private fun setPlaylist(videoFiles: List<File>) {
        player?.apply {
            //stop()
            clearMediaItems()

            val mediaItems = videoFiles.map { file ->
                MediaItem.Builder()
                    .setUri(Uri.fromFile(file))
                    .setMediaMetadata(
                        androidx.media3.common.MediaMetadata.Builder()
                            .setTitle(file.name)
                            .build()
                    )
                    .build()
            }

            setMediaItems(mediaItems, true)
            prepare()

            Log.d(TAG, "Playlist loaded: ${videoFiles.size} videos, repeat mode: $repeatMode")
            videoFiles.forEachIndexed { index, file ->
                Log.d(TAG, "[$index] ${file.name} (modified: ${file.lastModified()})")
            }
        }
    }

    private fun isVideoFile(filename: String): Boolean {
        return VIDEO_EXTENSIONS.any { ext ->
            filename.endsWith(".$ext", ignoreCase = true)
        }
    }

    override fun onResume() {
        super.onResume()
        player?.playWhenReady = true
    }

    override fun onPause() {
        super.onPause()
        player?.playWhenReady = false
    }

    override fun onDestroyView() {
        super.onDestroyView()
        fileObserver?.stopWatching()
        fileObserver = null
        player?.release()
        player = null
    }
}
