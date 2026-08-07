package com.velocity.core.domain.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class SignedMediaUrlTest {
    @Test
    fun `toString redacts signed URL`() {
        val url = SignedMediaUrl("https://cdn.example/video.mp4?token=secret")

        assertEquals("SignedMediaUrl([REDACTED])", url.toString())
        assertFalse(url.toString().contains("secret"))
    }
}
