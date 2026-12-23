package com.neki.android.core.data.repository.impl

import com.neki.android.core.data.remote.api.MapService
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.header
import io.ktor.client.request.url
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.content.TextContent
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.double
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

/** polygon 조회가 userLocation을 서버에 보내고, 서버가 userLocation이 있을 때만 distance를 채우는 응답을 처리하는지 본다. */
class MapRepositoryImplPolygonTest {

    // NetworkModule의 Json 설정과 같아야 실제 응답 파싱과 같은 결과를 본다
    private val json = Json {
        prettyPrint = true
        isLenient = true
        ignoreUnknownKeys = true
        explicitNulls = false
    }

    private val requestBodies = mutableListOf<String>()

    private fun items(distanceField: String): String = """
        {
          "resultCode": "S-01",
          "message": "ok",
          "data": {
            "items": [
              {
                "id": "source:LIFEFOURCUTS:1",
                "brandName": "인생네컷",
                "branchName": "신사점",
                "address": "서울 강남구",
                "longitude": 127.03,
                "latitude": 37.5,
                $distanceField
                "favorite": false
              }
            ]
          }
        }
    """.trimIndent()

    // userLocation이 있을 때만 distance를 채워 내려주는 서버
    private fun repository(): MapRepositoryImpl {
        val engine = MockEngine { request ->
            val requestBody = (request.body as TextContent).text
            requestBodies += requestBody
            val distanceField = if (requestBody.contains(USER_LOCATION_KEY)) """"distance": 1764,""" else """"distance": null,"""
            respond(
                content = items(distanceField),
                headers = headersOf(HttpHeaders.ContentType, "application/json"),
            )
        }
        val client = HttpClient(engine) {
            // NetworkModule의 DefaultRequest와 같이 요청 Content-Type을 JSON으로 둔다
            install(DefaultRequest) {
                url("http://localhost")
                header(HttpHeaders.ContentType, ContentType.Application.Json)
            }
            install(ContentNegotiation) { json(json) }
            expectSuccess = true
        }
        return MapRepositoryImpl(MapService(client))
    }

    private fun getPolygon(userLocation: Pair<Double, Double>?) = runBlocking {
        repository().getPhotoBoothsByPolygon(
            coordinates = listOf(127.0 to 37.45, 127.1 to 37.45, 127.0 to 37.45),
            brandIds = emptyList(),
            userLocation = userLocation,
        )
    }

    @Test
    fun `위치를 보내면 한 번만 요청하고 서버 거리를 받는다`() {
        val result = getPolygon(userLocation = 127.03 to 37.5)

        assertEquals(1764, result.getOrThrow().single().distance)
        assertEquals(1, requestBodies.size)
        val sentLocation = json.parseToJsonElement(requestBodies.single()).jsonObject.getValue("userLocation").jsonObject
        assertEquals(127.03, sentLocation.getValue("longitude").jsonPrimitive.double, 0.0)
        assertEquals(37.5, sentLocation.getValue("latitude").jsonPrimitive.double, 0.0)
    }

    @Test
    fun `위치를 보내지 않으면 distance가 null이어도 성공한다`() {
        val result = getPolygon(userLocation = null)

        assertEquals(0, result.getOrThrow().single().distance)
        assertEquals(1, requestBodies.size)
        assertFalse(requestBodies.single().contains(USER_LOCATION_KEY))
    }

    private companion object {
        const val USER_LOCATION_KEY = "\"userLocation\""
    }
}
