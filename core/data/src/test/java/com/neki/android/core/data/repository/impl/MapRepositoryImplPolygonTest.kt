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
import io.ktor.http.HttpStatusCode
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
import org.junit.Assert.assertTrue
import org.junit.Test

/**
 * polygon 조회가 새 서버(userLocation이 있을 때만 distance를 채우고 없으면 null)와
 * 기존 서버(userLocation을 400(D-01)으로 거절하고 distance 필드 없음) 양쪽에서 동작하는지 본다.
 */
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

    private val invalidParameterBody = """{"resultCode": "D-01", "message": "잘못된 요청입니다.", "data": null}"""

    private fun repository(handler: (requestBody: String) -> Pair<HttpStatusCode, String>): MapRepositoryImpl {
        val engine = MockEngine { request ->
            val requestBody = (request.body as TextContent).text
            requestBodies += requestBody
            val (status, content) = handler(requestBody)
            respond(
                content = content,
                status = status,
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

    // userLocation을 아는 새 서버
    private fun newServer(requestBody: String): Pair<HttpStatusCode, String> {
        val distanceField = if (requestBody.contains(USER_LOCATION_KEY)) """"distance": 1764,""" else """"distance": null,"""
        return HttpStatusCode.OK to items(distanceField)
    }

    // userLocation을 모르는 기존 서버
    private fun oldServer(requestBody: String): Pair<HttpStatusCode, String> =
        if (requestBody.contains(USER_LOCATION_KEY)) HttpStatusCode.BadRequest to invalidParameterBody
        else HttpStatusCode.OK to items(distanceField = "")

    private fun getPolygon(repository: MapRepositoryImpl, userLocation: Pair<Double, Double>?) = runBlocking {
        repository.getPhotoBoothsByPolygon(
            coordinates = listOf(127.0 to 37.45, 127.1 to 37.45, 127.0 to 37.45),
            brandIds = emptyList(),
            userLocation = userLocation,
        )
    }

    @Test
    fun `새 서버에 위치를 보내면 한 번만 요청하고 서버 거리를 받는다`() {
        val result = getPolygon(repository(::newServer), userLocation = 127.03 to 37.5)

        assertEquals(1764, result.getOrThrow().single().distance)
        assertEquals(1, requestBodies.size)
        val sentLocation = json.parseToJsonElement(requestBodies.single()).jsonObject.getValue("userLocation").jsonObject
        assertEquals(127.03, sentLocation.getValue("longitude").jsonPrimitive.double, 0.0)
        assertEquals(37.5, sentLocation.getValue("latitude").jsonPrimitive.double, 0.0)
    }

    @Test
    fun `새 서버에 위치를 보내지 않으면 distance가 null이어도 성공한다`() {
        val result = getPolygon(repository(::newServer), userLocation = null)

        assertEquals(0, result.getOrThrow().single().distance)
        assertEquals(1, requestBodies.size)
        assertFalse(requestBodies.single().contains(USER_LOCATION_KEY))
    }

    @Test
    fun `기존 서버가 위치를 거절하면 위치 없이 다시 요청해 성공한다`() {
        val result = getPolygon(repository(::oldServer), userLocation = 127.03 to 37.5)

        assertEquals(0, result.getOrThrow().single().distance)
        assertEquals(2, requestBodies.size)
        assertTrue(requestBodies[0].contains(USER_LOCATION_KEY))
        assertFalse(requestBodies[1].contains(USER_LOCATION_KEY))
    }

    @Test
    fun `위치 없이 보낸 요청이 400이면 다시 요청하지 않고 실패한다`() {
        val result = getPolygon(
            repository { HttpStatusCode.BadRequest to invalidParameterBody },
            userLocation = null,
        )

        assertTrue(result.isFailure)
        assertEquals(1, requestBodies.size)
    }

    @Test
    fun `400이 아닌 오류는 위치를 보냈어도 다시 요청하지 않고 실패한다`() {
        val result = getPolygon(
            repository { HttpStatusCode.Unauthorized to invalidParameterBody },
            userLocation = 127.03 to 37.5,
        )

        assertTrue(result.isFailure)
        assertEquals(1, requestBodies.size)
    }

    private companion object {
        const val USER_LOCATION_KEY = "\"userLocation\""
    }
}
