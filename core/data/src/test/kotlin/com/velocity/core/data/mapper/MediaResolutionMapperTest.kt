package com.velocity.core.data.mapper

import com.velocity.core.domain.model.MediaFormat
import com.velocity.core.domain.model.SubtitleFormat
import com.velocity.core.network.model.CaptionDto
import com.velocity.core.network.model.MediaDownloadDto
import com.velocity.core.network.model.MediaPayloadDto
import com.velocity.core.network.model.MediaPayloadEnvelopeDto
import com.velocity.core.network.model.MediaResolution
import com.velocity.core.network.model.MediaResolutionDataDto
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Test

class MediaResolutionMapperTest {
    @Test
    fun `selects highest resolution mp4 and keeps srt captions`() {
        val response = MediaResolution(
            status = true,
            statusCode = 200,
            subjectId = "subject-1",
            detailPath = "movie-path",
            data = MediaResolutionDataDto(
                downloads = MediaPayloadEnvelopeDto(
                    data = MediaPayloadDto(
                        downloads = listOf(
                            download("720", 720, "https://cdn.example/720.mp4?t=2000000000"),
                            download("2160-hls", 2160, "https://cdn.example/2160.m3u8?t=2000000000"),
                            download("1080", 1080, "https://cdn.example/1080.mp4?t=2000000000"),
                        ),
                        captions = listOf(
                            CaptionDto(
                                id = "en",
                                languageCode = "en",
                                languageName = "English",
                                url = "https://cdn.example/en.srt?token=secret",
                                size = JsonPrimitive("1234"),
                            ),
                            CaptionDto(
                                id = "web-vtt",
                                languageCode = "fr",
                                languageName = "French",
                                url = "https://cdn.example/fr.vtt",
                            ),
                        ),
                    ),
                ),
            ),
        )

        val mapped = response.toDomainOrNull(nowEpochMilliseconds = 100L)

        assertNotNull(mapped)
        assertEquals(1080, mapped?.selectedSource?.resolutionHeight)
        assertEquals(MediaFormat.MP4, mapped?.selectedSource?.format)
        assertEquals(2_000_000_000L, mapped?.selectedSource?.expiresAtEpochSeconds)
        assertEquals(1, mapped?.subtitles?.size)
        assertEquals(SubtitleFormat.SRT, mapped?.subtitles?.single()?.format)
        assertTrue(mapped?.selectedSource?.url.toString()?.contains("secret") == false)
    }

    @Test
    fun `rejects payload without direct mp4 source`() {
        val response = MediaResolution(
            status = true,
            subjectId = "subject-1",
            detailPath = "movie-path",
            data = MediaResolutionDataDto(
                downloads = MediaPayloadEnvelopeDto(
                    data = MediaPayloadDto(
                        downloads = listOf(
                            download("hls", 1080, "https://cdn.example/master.m3u8"),
                        ),
                    ),
                ),
            ),
        )

        assertEquals(null, response.toDomainOrNull(nowEpochMilliseconds = 100L))
    }

    private fun download(id: String, resolution: Int, url: String) = MediaDownloadDto(
        id = id,
        resolution = resolution,
        url = url,
        size = JsonPrimitive("1000"),
    )
}
