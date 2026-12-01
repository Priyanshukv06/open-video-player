package dev.anilbeesetti.nextplayer.feature.player.service.engine

import androidx.annotation.OptIn
import androidx.media3.common.C
import androidx.media3.common.Format
import androidx.media3.common.MimeTypes
import androidx.media3.common.util.UnstableApi
import androidx.media3.exoplayer.audio.AudioCapabilities
import androidx.media3.exoplayer.audio.AudioSink
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.mockito.Mockito.any
import org.mockito.Mockito.mock
import org.mockito.Mockito.`when`
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@OptIn(UnstableApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [33])
class AudioPassthroughTest {

    private val ac3 = Format.Builder()
        .setSampleMimeType(MimeTypes.AUDIO_AC3)
        .setChannelCount(6)
        .setSampleRate(48_000)
        .build()

    private val pcm = Format.Builder()
        .setSampleMimeType(MimeTypes.AUDIO_RAW)
        .setPcmEncoding(C.ENCODING_PCM_16BIT)
        .setChannelCount(2)
        .setSampleRate(48_000)
        .build()

    private val sink = mock(AudioSink::class.java).also {
        `when`(it.getFormatSupport(any())).thenReturn(AudioSink.SINK_FORMAT_SUPPORTED_DIRECTLY)
    }

    @Test
    fun encodedAudioIsDecodedWhenPassthroughIsOff() {
        val gatedSink = PassthroughSwitchAudioSink(sink) { false }

        assertFalse(gatedSink.supportsFormat(ac3))
        assertTrue(gatedSink.supportsFormat(pcm))
    }

    @Test
    fun encodedAudioPassesThroughWhenTheOutputTakesIt() {
        assertTrue(PassthroughSwitchAudioSink(sink) { true }.supportsFormat(ac3))
    }

    @Test
    fun mpvGetsOnlyTheEncodingsTheOutputTakes() {
        val capabilities = AudioCapabilities(
            intArrayOf(
                C.ENCODING_PCM_16BIT,
                C.ENCODING_AC3,
                C.ENCODING_DTS,
            ),
            8,
        )

        assertEquals(
            listOf(
                "ac3",
                "dts",
            ),
            capabilities.toMpvSpdifCodecs(),
        )
    }
}
