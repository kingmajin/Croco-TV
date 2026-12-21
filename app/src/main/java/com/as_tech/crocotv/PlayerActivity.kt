package com.as_tech.crocotv

import android.app.AlertDialog
import android.net.Uri
import android.os.Bundle
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import android.util.Log
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.view.doOnLayout
import androidx.lifecycle.ViewModelProvider
import androidx.media3.common.MediaItem
import androidx.media3.common.MimeTypes
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.datasource.DefaultHttpDataSource
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.exoplayer.source.DefaultMediaSourceFactory
import androidx.media3.ui.AspectRatioFrameLayout
import androidx.media3.ui.PlayerView
import org.videolan.libvlc.LibVLC
import org.videolan.libvlc.Media
import org.videolan.libvlc.MediaPlayer as VlcMediaPlayer
import org.videolan.libvlc.util.VLCVideoLayout

class PlayerActivity : ComponentActivity() {
    private lateinit var model: ChannelViewModel
    private lateinit var channel: Channel
    private val mainHandler = Handler(Looper.getMainLooper())
    private var loadTimeout: Runnable? = null
    private var videoCheck: Runnable? = null
    private var failureDialog: AlertDialog? = null
    private var player: ExoPlayer? = null
    private var libVlc: LibVLC? = null
    private var vlcPlayer: VlcMediaPlayer? = null
    private var vlcLayout: VLCVideoLayout? = null
    private var useVlc by mutableStateOf(false)
    private var vlcSoftwareDecode = true
    private var streamIndex = 0
    private var attemptId = 0
    private var started = false
    private var resumeOnStart = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        val id = intent.getStringExtra(CHANNEL_ID) ?: run { finish(); return }
        model = ViewModelProvider(this, ChannelViewModel.Factory(ChannelRepository.get(this)))
            .get(ChannelViewModel::class.java)
        channel = model.channel(id) ?: run { finish(); return }

        val renderers = DefaultRenderersFactory(this).setEnableDecoderFallback(true)
        player = ExoPlayer.Builder(this, renderers).build().also { exo ->
            // Keep adaptive streams at a stable resolution to avoid decoder crop changes.
            // Streams with no 720p variant can still use their available resolution.
            exo.trackSelectionParameters = exo.trackSelectionParameters.buildUpon()
                .setMaxVideoSize(1280, 720)
                .setForceHighestSupportedBitrate(true)
                .build()
            exo.addListener(object : Player.Listener {
                override fun onPlaybackStateChanged(playbackState: Int) {
                    if (!useVlc && playbackState == Player.STATE_ENDED) {
                        advancePlayback("Media3 stream ended")
                    }
                }

                override fun onPlayerError(exception: PlaybackException) {
                    if (!useVlc) {
                        Log.e(TAG, "Media3 failed for ${channel.name}", exception)
                        advancePlayback("Media3 error")
                    }
                }
            })
        }

        setContent {
            Box(Modifier.fillMaxSize().background(Color.Black)) {
                if (useVlc) {
                    AndroidView(
                        factory = { context ->
                            VLCVideoLayout(context).apply {
                                vlcLayout = this
                                doOnLayout { startVlc() }
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                } else {
                    AndroidView(
                        factory = { context ->
                            PlayerView(context).apply {
                                player = this@PlayerActivity.player
                                resizeMode = AspectRatioFrameLayout.RESIZE_MODE_FIT
                                useController = false
                                isFocusable = false
                            }
                        },
                        modifier = Modifier.fillMaxSize()
                    )
                }
            }
        }
        playMedia3Stream()
    }

    private fun onVideoStarted() {
        cancelLoadTimeout()
        if (!started) {
            started = true
            model.markWatched(channel.id)
        }
    }

    private fun advancePlayback(reason: String) {
        if (isFinishing || isDestroyed || failureDialog?.isShowing == true) return
        Log.w(TAG, "$reason for ${channel.name}, source $streamIndex; trying another playback path")
        attemptId++
        cancelLoadTimeout()
        cancelVideoCheck()
        if (!useVlc) {
            player?.stop()
            vlcSoftwareDecode = true
            useVlc = true
            // Composing VLCVideoLayout starts LibVLC when its surface is ready.
        } else {
            if (vlcSoftwareDecode) {
                // A stream may need VLC's hardware codec even when Media3's
                // hardware path and VLC's software path did not render it.
                releaseVlc(clearLayout = false)
                vlcSoftwareDecode = false
                startVlc()
            } else {
                releaseVlc()
                channel = model.channel(channel.id) ?: channel
                if (streamIndex + 1 < channel.streams.size) {
                    streamIndex++
                    useVlc = false
                    playMedia3Stream()
                } else {
                    useVlc = false
                    showFailureDialog()
                }
            }
        }
    }

    private fun scheduleLoadTimeout() {
        cancelLoadTimeout()
        val attempt = attemptId
        val timeout = Runnable {
            if (!isFinishing && !isDestroyed && attempt == attemptId) {
                advancePlayback("No video frame within 30 seconds")
            }
        }
        loadTimeout = timeout
        mainHandler.postDelayed(timeout, VIDEO_TIMEOUT_MS)
    }

    private fun cancelLoadTimeout() {
        loadTimeout?.let(mainHandler::removeCallbacks)
        loadTimeout = null
    }

    private fun startVideoCheck() {
        cancelVideoCheck()
        val attempt = attemptId
        var lastPictures = displayedPictures() ?: -1
        var lastProgress = SystemClock.elapsedRealtime()
        val check = object : Runnable {
            override fun run() {
                if (isFinishing || isDestroyed || attempt != attemptId) return
                val pictures = displayedPictures()
                if (pictures != null) {
                    val now = SystemClock.elapsedRealtime()
                    if (pictures != lastPictures) {
                        lastPictures = pictures
                        lastProgress = now
                        if (pictures > 0) onVideoStarted()
                    } else if (now - lastProgress >=
                        if (lastPictures > 0) VIDEO_STALL_TIMEOUT_MS else VIDEO_TIMEOUT_MS
                    ) {
                        advancePlayback("Video stopped at frame $pictures")
                        return
                    }
                }
                mainHandler.postDelayed(this, VIDEO_CHECK_INTERVAL_MS)
            }
        }
        videoCheck = check
        mainHandler.postDelayed(check, VIDEO_CHECK_INTERVAL_MS)
    }

    private fun displayedPictures(): Int? = if (useVlc) {
        val media = vlcPlayer?.media
        try {
            media?.stats?.displayedPictures
        } finally {
            media?.release()
        }
    } else {
        player?.videoDecoderCounters?.also { it.ensureUpdated() }
            ?.renderedOutputBufferCount
    }

    private fun cancelVideoCheck() {
        videoCheck?.let(mainHandler::removeCallbacks)
        videoCheck = null
    }

    private fun showFailureDialog() {
        if (isFinishing || isDestroyed || failureDialog?.isShowing == true) return
        player?.stop()
        failureDialog = AlertDialog.Builder(this)
            .setTitle("Channel did not load")
            .setMessage("This stream is unavailable right now. Please try again.")
            .setPositiveButton("Retry") { _, _ ->
                failureDialog = null
                channel = model.channel(channel.id) ?: channel
                streamIndex = 0
                useVlc = false
                playMedia3Stream()
            }
            .setNegativeButton("Close") { _, _ -> finish() }
            .setOnCancelListener { finish() }
            .show()
    }

    private fun startVlc() {
        if (isFinishing || isDestroyed || !useVlc || vlcPlayer != null) return
        val layout = vlcLayout ?: return
        val engine = LibVLC(this, arrayListOf())
        libVlc = engine
        vlcPlayer = VlcMediaPlayer(engine).also { vlc ->
            vlc.attachViews(layout, null, false, false)
            vlc.setEventListener { event ->
                mainHandler.post {
                    if (isFinishing || isDestroyed || !useVlc || vlcPlayer !== vlc) return@post
                    when (event.type) {
                        VlcMediaPlayer.Event.EncounteredError,
                        VlcMediaPlayer.Event.EndReached ->
                            advancePlayback("VLC event ${event.type}")
                    }
                }
            }
        }
        playVlcStream()
    }

    private fun playVlcStream() {
        val engine = libVlc ?: return
        val vlc = vlcPlayer ?: return
        val stream = channel.streams.getOrNull(streamIndex) ?: return
        attemptId++
        Log.d(TAG, "Trying VLC ${if (vlcSoftwareDecode) "software" else "hardware"} decoder for ${channel.name}, source $streamIndex: ${stream.url}")
        val media = Media(engine, Uri.parse(stream.url)).apply {
            setHWDecoderEnabled(!vlcSoftwareDecode, false)
            stream.userAgent?.let { addOption(":http-user-agent=$it") }
            stream.referrer?.let { addOption(":http-referrer=$it") }
        }
        vlc.media = media
        media.release()
        vlc.play()
        scheduleLoadTimeout()
        startVideoCheck()
    }

    private fun releaseVlc(clearLayout: Boolean = true) {
        vlcPlayer?.stop()
        vlcPlayer?.detachViews()
        vlcPlayer?.release()
        vlcPlayer = null
        libVlc?.release()
        libVlc = null
        if (clearLayout) vlcLayout = null
    }

    private fun playMedia3Stream() {
        val stream = channel.streams.getOrNull(streamIndex) ?: run {
            showFailureDialog()
            return
        }
        attemptId++
        Log.d(TAG, "Trying Media3 for ${channel.name}, source $streamIndex: ${stream.url}")
        val media = MediaItem.Builder().setUri(stream.url).apply {
            when {
                stream.url.contains(".m3u8", ignoreCase = true) ->
                    setMimeType(MimeTypes.APPLICATION_M3U8)
                stream.url.contains(".mpd", ignoreCase = true) ->
                    setMimeType(MimeTypes.APPLICATION_MPD)
            }
        }.build()
        val dataSource = DefaultHttpDataSource.Factory().setAllowCrossProtocolRedirects(true)
        stream.userAgent?.let(dataSource::setUserAgent)
        stream.referrer?.let {
            dataSource.setDefaultRequestProperties(mapOf("Referer" to it))
        }
        player?.apply {
            setMediaSource(DefaultMediaSourceFactory(dataSource).createMediaSource(media))
            prepare()
            playWhenReady = true
        }
        scheduleLoadTimeout()
        startVideoCheck()
    }

    override fun onStop() {
        cancelLoadTimeout()
        cancelVideoCheck()
        resumeOnStart = if (useVlc) vlcPlayer?.isPlaying == true else player?.playWhenReady == true
        if (useVlc) vlcPlayer?.pause() else player?.pause()
        super.onStop()
    }

    override fun onStart() {
        super.onStart()
        if (resumeOnStart) {
            if (useVlc) vlcPlayer?.play() else player?.play()
            startVideoCheck()
            resumeOnStart = false
        }
        if (::channel.isInitialized && !started) scheduleLoadTimeout()
    }

    override fun onDestroy() {
        attemptId++
        cancelLoadTimeout()
        cancelVideoCheck()
        failureDialog?.dismiss()
        failureDialog = null
        player?.release()
        player = null
        releaseVlc()
        super.onDestroy()
    }

    companion object {
        private const val TAG = "CrocoTVPlayer"
        private const val VIDEO_TIMEOUT_MS = 30_000L
        private const val VIDEO_STALL_TIMEOUT_MS = 20_000L
        private const val VIDEO_CHECK_INTERVAL_MS = 5_000L
    }
}
