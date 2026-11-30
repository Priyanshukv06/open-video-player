package dev.anilbeesetti.nextplayer.youtube

import android.content.Intent
import android.net.Uri
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import dev.anilbeesetti.nextplayer.core.ui.R
import dev.anilbeesetti.nextplayer.core.ui.theme.NextPlayerTheme
import dev.anilbeesetti.nextplayer.feature.player.PlayerActivity
import dev.anilbeesetti.nextplayer.navigation.startPlayback

/**
 * Entry point for links pasted into Network Stream or shared from other apps (for example the
 * YouTube app's Share button). YouTube links are resolved to playable streams first; any other
 * web link goes straight to the player.
 */
class YoutubeLinkActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val link = linkFrom(intent)
        setContent {
            NextPlayerTheme(darkTheme = true) {
                var error by remember { mutableStateOf<String?>(null) }
                LaunchedEffect(link) {
                    when {
                        link == null -> error = getString(R.string.no_video_link)

                        !YoutubeLinks.isYoutube(link) -> {
                            startPlayback(uri = link)
                            finish()
                        }

                        else -> runCatching {
                            YoutubeResolver(applicationContext).resolve(link.toString())
                        }
                            .onSuccess { play(it) }
                            .onFailure {
                                error = getString(
                                    R.string.youtube_failed,
                                    it.message ?: it.javaClass.simpleName,
                                )
                            }
                    }
                }
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background,
                ) {
                    Column(
                        modifier = Modifier.fillMaxSize().padding(32.dp),
                        verticalArrangement = Arrangement.spacedBy(
                            16.dp,
                            Alignment.CenterVertically,
                        ),
                        horizontalAlignment = Alignment.CenterHorizontally,
                    ) {
                        val message = error
                        if (message == null) {
                            CircularProgressIndicator()
                            Text(text = stringResource(R.string.youtube_loading))
                        } else {
                            Text(
                                text = message,
                                textAlign = TextAlign.Center,
                            )
                            Button(onClick = ::finish) {
                                Text(text = stringResource(R.string.done))
                            }
                        }
                    }
                }
            }
        }
    }

    private fun play(playback: YoutubePlayback) {
        val intent = Intent(
            this,
            PlayerActivity::class.java,
        ).apply {
            action = Intent.ACTION_VIEW
            if (playback.mimeType !=
                null
            ) {
                setDataAndType(
                    playback.uri,
                    playback.mimeType,
                )
            } else {
                data = playback.uri
            }
            putExtra(
                "title",
                playback.title,
            )
            putExtra(
                "headers",
                playback.headers.flatMap {
                    listOf(
                        it.key,
                        it.value,
                    )
                }.toTypedArray(),
            )
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        startActivity(intent)
        finish()
    }

    private fun linkFrom(intent: Intent): Uri? = when (intent.action) {
        Intent.ACTION_SEND -> intent.getStringExtra(Intent.EXTRA_TEXT)?.let(YoutubeLinks::firstLink)
        else -> intent.data
    }
}
