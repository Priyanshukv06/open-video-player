package dev.anilbeesetti.nextplayer.core.media.cast

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Test

class CastMessageTest {

    @Test
    fun messagesSurviveARoundTrip() {
        val payload =
            """{"type":"LOAD","media":{"contentId":"http://192.168.1.9/ä.mp4"}}""" + "x".repeat(300)

        val decoded = decodeCastMessage(
            encodeCastMessage(
                source = "sender-0",
                destination = "receiver-0",
                namespace = "urn:x-cast:com.google.cast.media",
                payload = payload,
            ),
        )

        assertEquals(
            CastMessage(
                source = "sender-0",
                destination = "receiver-0",
                namespace = "urn:x-cast:com.google.cast.media",
                payload = payload,
            ),
            decoded,
        )
    }

    @Test
    fun framesMatchTheProtobufLayout() {
        val bytes = encodeCastMessage(
            source = "s",
            destination = "d",
            namespace = "n",
            payload = "p",
        )

        assertArrayEquals(
            byteArrayOf(
                0x08,
                0x00, // protocol_version = 0
                0x12,
                0x01,
                's'.code.toByte(),
                0x1A,
                0x01,
                'd'.code.toByte(),
                0x22,
                0x01,
                'n'.code.toByte(),
                0x28,
                0x00, // payload_type = STRING
                0x32,
                0x01,
                'p'.code.toByte(),
            ),
            bytes,
        )
    }
}
