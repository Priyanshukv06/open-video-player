package dev.anilbeesetti.nextplayer.feature.player.service.engine

import dev.anilbeesetti.nextplayer.core.model.PlaybackEngine
import org.junit.Assert.assertEquals
import org.junit.Test

class EngineChooserTest {

    @Test
    fun formatsMedia3CantOpenStartOnMpv() {
        listOf(
            "clip.wmv",
            "CLIP.RMVB",
            "song.rm",
            "theora.ogv",
        ).forEach { name ->
            assertEquals(
                name,
                PlaybackEngine.MPV,
                choose(fileNames = listOf(name)),
            )
        }
    }

    @Test
    fun everythingElseStartsOnMedia3() {
        listOf(
            "movie.mkv",
            "movie.mp4",
            "content-id-without-extension",
        ).forEach { name ->
            assertEquals(
                name,
                PlaybackEngine.MEDIA3,
                choose(fileNames = listOf(name)),
            )
        }
    }

    @Test
    fun subtitlesMedia3CantReadMoveTheFileToMpv() {
        assertEquals(
            PlaybackEngine.MPV,
            choose(
                fileNames = listOf("movie.mp4"),
                subtitleNames = listOf("movie.idx"),
            ),
        )
        assertEquals(
            PlaybackEngine.MEDIA3,
            choose(
                fileNames = listOf("movie.mp4"),
                subtitleNames = listOf("movie.srt"),
            ),
        )
    }

    @Test
    fun userChoicesWinOverTheFileType() {
        assertEquals(
            PlaybackEngine.MEDIA3,
            choose(
                fileNames = listOf("clip.wmv"),
                fileEngine = PlaybackEngine.MEDIA3,
            ),
        )
        assertEquals(
            PlaybackEngine.MPV,
            choose(
                fileNames = listOf("movie.mp4"),
                defaultEngine = PlaybackEngine.MPV,
            ),
        )
        assertEquals(
            PlaybackEngine.MEDIA3,
            choose(
                fileNames = listOf("movie.mp4"),
                fileEngine = PlaybackEngine.MEDIA3,
                defaultEngine = PlaybackEngine.MPV,
            ),
        )
    }

    private fun choose(
        fileNames: List<String>,
        subtitleNames: List<String> = emptyList(),
        fileEngine: PlaybackEngine? = null,
        defaultEngine: PlaybackEngine = PlaybackEngine.AUTO,
    ) = chooseEngine(
        fileNames = fileNames,
        subtitleNames = subtitleNames,
        fileEngine = fileEngine,
        defaultEngine = defaultEngine,
    )
}
