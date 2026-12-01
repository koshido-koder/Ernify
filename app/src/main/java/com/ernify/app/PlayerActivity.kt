package com.ernify.app

import android.app.Activity
import android.net.Uri
import android.os.Bundle
import android.widget.Toast
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.viewinterop.AndroidView
import androidx.media3.common.MediaItem
import androidx.media3.exoplayer.ExoPlayer
import androidx.media3.ui.PlayerView

/** Opens only a stream URL supplied by a licensed content provider/backend. */
class PlayerActivity : ComponentActivity() {
    private var player: ExoPlayer? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val streamUrl = intent.getStringExtra(EXTRA_STREAM_URL)
        if (streamUrl.isNullOrBlank() || !(streamUrl.startsWith("https://") || streamUrl.startsWith("http://"))) {
            Toast.makeText(this, "Видеоисточник не подключён", Toast.LENGTH_LONG).show()
            finish()
            return
        }
        player = ExoPlayer.Builder(this).build().apply {
            setMediaItem(MediaItem.fromUri(Uri.parse(streamUrl)))
            prepare()
            playWhenReady = true
        }
        setContent { PlayerScreen(player = player) }
    }

    override fun onStop() {
        player?.release()
        player = null
        super.onStop()
    }

    companion object {
    const val EXTRA_STREAM_URL = "com.ernify.app.STREAM_URL"
    const val EXTRA_TITLE = "com.ernify.app.STREAM_TITLE"
    }
}

@Composable
private fun PlayerScreen(player: ExoPlayer?) {
    AndroidView(
        modifier = Modifier.fillMaxSize(),
        factory = { context -> PlayerView(context).apply { this.player = player; useController = true } },
        update = { it.player = player }
    )
}
