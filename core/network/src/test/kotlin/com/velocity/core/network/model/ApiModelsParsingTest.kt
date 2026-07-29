package com.velocity.core.network.model

import kotlinx.serialization.json.Json
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class ApiModelsParsingTest {
    private val json = Json { ignoreUnknownKeys = true }

    @Test
    fun `parses item details cast and seasons`() {
        val fixture = """
            {
              "status": true,
              "statusCode": 200,
              "subjectId": "subject-1",
              "data": {
                "subject": {
                  "subjectId": "subject-1",
                  "subjectType": 2,
                  "title": "Signal Zero",
                  "detailPath": "signal-zero-path",
                  "hasResource": true
                },
                "stars": [
                  {"staffId":"cast-1","name":"Jane Example","character":"Mara"}
                ],
                "resource": {
                  "seasons": [
                    {"se":1,"maxEp":8,"resolutions":[{"resolution":1080,"epNum":8}]}
                  ]
                }
              }
            }
        """.trimIndent()

        val response = json.decodeFromString<ItemDetailsResponse>(fixture)

        assertTrue(response.status)
        assertEquals("Jane Example", response.data?.stars?.single()?.name)
        assertEquals(8, response.data?.resource?.seasons?.single()?.maxEp)
    }

    @Test
    fun `parses resolver payload with string sizes`() {
        val fixture = """
            {
              "status": true,
              "statusCode": 200,
              "subjectId": "subject-1",
              "detailPath": "film-path",
              "data": {
                "downloads": {
                  "code": 0,
                  "data": {
                    "downloads": [
                      {"id":"source-1","url":"https://cdn.example/video.mp4?token=x","resolution":1080,"size":"123456"}
                    ],
                    "captions": [
                      {"id":"caption-1","lan":"en","lanName":"English","url":"https://cdn.example/en.srt?token=x","size":"123","delay":0}
                    ],
                    "hasResource": true
                  }
                }
              }
            }
        """.trimIndent()

        val response = json.decodeFromString<MediaResolution>(fixture)

        assertTrue(response.status)
        assertEquals(1080, response.data?.downloads?.data?.downloads?.single()?.resolution)
        assertEquals("en", response.data?.downloads?.data?.captions?.single()?.languageCode)
    }
}
