package com.just4apps.picture

import android.content.Context
import android.net.Uri
import android.view.TextureView
import android.view.View
import androidx.annotation.OptIn
import androidx.annotation.VisibleForTesting
import androidx.core.view.isInvisible
import androidx.core.view.isVisible
import androidx.media3.common.C
import androidx.media3.common.MediaItem
import androidx.media3.common.PlaybackException
import androidx.media3.common.Player
import androidx.media3.common.Tracks
import androidx.media3.common.VideoSize
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.DefaultRenderersFactory
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.AspectRatioFrameLayout

/**
 * Plays one video at a time, on a page of the slideshow (pager_item.xml).
 * Its sound plays together with the sound of other apps.
 *
 * @param onEnded the video was played to its end. Not called for repeated videos.
 * @param onFailed the video can't be played, its page shows a still picture and a message
 */
@OptIn(UnstableApi::class)
class VideoSlidePlayer(
    private val context: Context,
    private val onEnded: () -> Unit,
    private val onFailed: () -> Unit
) : Player.Listener {

    @VisibleForTesting
    var player: ExoPlayer? = null
        private set

    // the page of the last played video
    var page: View? = null
        private set
    private var hasPicture = false

    val hasEnded: Boolean get() = player?.playbackState == Player.STATE_ENDED

    fun play(page: View, uri: Uri, isMuted: Boolean, isRepeated: Boolean) {
        stop()
        this.page = page
        showStillPicture(page, isUnplayable = false)

        val player = player ?: createPlayer().also { player = it }
        player.setVideoTextureView(page.findViewById<TextureView>(R.id.videoView))
        setSoundDisabled(player, isMuted)
        player.repeatMode = if (isRepeated) Player.REPEAT_MODE_ONE else Player.REPEAT_MODE_OFF
        player.setMediaItem(MediaItem.fromUri(uri))
        player.prepare()
        player.play()
    }

    fun stop() {
        hasPicture = false
        player?.stop()
        player?.clearMediaItems()
    }

    fun release() {
        player?.release()
        player = null
        page = null
    }

    private fun createPlayer(): ExoPlayer {
        val renderersFactory = DefaultRenderersFactory(context).setEnableDecoderFallback(true)
        return ExoPlayer.Builder(context, renderersFactory).build().also { it.addListener(this) }
    }

    private fun setSoundDisabled(player: ExoPlayer, isDisabled: Boolean) {
        player.trackSelectionParameters = player.trackSelectionParameters.buildUpon()
            .setTrackTypeDisabled(C.TRACK_TYPE_AUDIO, isDisabled)
            .build()
    }

    override fun onVideoSizeChanged(videoSize: VideoSize) {
        if (videoSize.width > 0 && videoSize.height > 0) {
            page?.findViewById<AspectRatioFrameLayout>(R.id.videoFrame)?.setAspectRatio(
                videoSize.width * videoSize.pixelWidthHeightRatio / videoSize.height
            )
        }
    }

    override fun onRenderedFirstFrame() {
        hasPicture = true
        page?.findViewById<View>(R.id.videoView)?.alpha = 1f
        page?.findViewById<View>(R.id.imageView)?.isInvisible = true
    }

    override fun onTracksChanged(tracks: Tracks) {
        // otherwise a video in an unsupported format would "play" without a picture
        if (!tracks.isEmpty && !tracks.isTypeSupported(C.TRACK_TYPE_VIDEO, true)) {
            fail()
        }
    }

    override fun onPlayerError(error: PlaybackException) = fail()

    override fun onPlaybackStateChanged(playbackState: Int) {
        if (playbackState == Player.STATE_ENDED) {
            if (hasPicture) onEnded() else fail()
        }
    }

    private fun fail() {
        stop()
        page?.let { showStillPicture(it, isUnplayable = true) }
        onFailed()
    }

    private fun showStillPicture(page: View, isUnplayable: Boolean) {
        // not hidden, because the player needs its surface
        page.findViewById<View>(R.id.videoView).alpha = 0f
        page.findViewById<View>(R.id.imageView).isVisible = true
        page.findViewById<View>(R.id.unplayableMessage).isVisible = isUnplayable
    }
}
