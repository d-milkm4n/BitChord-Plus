package com.music.bitchord.playback.karaoke

import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.math.sin
import kotlin.random.Random

class StemCacheTest {

    @Test
    fun `packed stems round trip losslessly, extremes included`() {
        val samples = 44_100
        val pcm = ShortArray(samples * StemPcm.STRIDE)
        val random = Random(7)
        for (i in pcm.indices) {
            pcm[i] = when (i % 997) {
                0 -> Short.MAX_VALUE
                1 -> Short.MIN_VALUE
                else -> (sin(i * 0.01) * 20_000 + random.nextInt(-500, 500)).toInt().toShort()
            }
        }
        val packed = StemCache.encode(pcm, samples)
        assertArrayEquals(pcm, StemCache.decode(packed, samples))
        // Correlated audio packs well below the raw int16 size.
        assertTrue(packed.size < pcm.size * 2)
    }

    @Test
    fun `cache key separates renditions durations and models`() {
        val base = StemCache.keyForMaterial("song", "rendition-a", 180.0, "stems.onnx")
        assertNotEquals(base, StemCache.keyForMaterial("song", "rendition-b", 180.0, "stems.onnx"))
        assertNotEquals(base, StemCache.keyForMaterial("song", "rendition-a", 181.0, "stems.onnx"))
        assertNotEquals(base, StemCache.keyForMaterial("song", "rendition-a", 180.0, "other.onnx"))
        assertNotEquals(base, StemCache.keyForMaterial("other", "rendition-a", 180.0, "stems.onnx"))
    }
}
