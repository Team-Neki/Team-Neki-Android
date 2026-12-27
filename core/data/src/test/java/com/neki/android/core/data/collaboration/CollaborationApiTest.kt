package com.neki.android.core.data.collaboration

import androidx.paging.PagingSource
import com.neki.android.core.common.exception.CollaborationRequestException
import com.neki.android.core.data.paging.CollaborationPagingSource
import com.neki.android.core.data.remote.api.CollaborationService
import com.neki.android.core.data.remote.api.MapService
import com.neki.android.core.data.repository.impl.CollaborationRepositoryImpl
import com.neki.android.core.model.CollaborationQuery
import com.neki.android.core.model.CollaborationSourceType
import com.neki.android.core.model.CollaborationStatus
import com.neki.android.core.model.openCollaborationStatuses
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.MockRequestHandleScope
import io.ktor.client.engine.mock.respond
import io.ktor.client.engine.mock.toByteArray
import io.ktor.client.plugins.DefaultRequest
import io.ktor.client.plugins.ClientRequestException
import io.ktor.client.plugins.contentnegotiation.ContentNegotiation
import io.ktor.client.request.HttpRequestData
import io.ktor.client.request.header
import io.ktor.http.ContentType
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.encodedPath
import io.ktor.http.headersOf
import io.ktor.serialization.kotlinx.json.json
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test
import java.time.LocalDate

class CollaborationApiTest {
    @Test
    fun listSendsFixedPageSizeWithFiltersAndKeepsPaginationKeys() = runBlocking {
        mockClient { request ->
            if (request.url.encodedPath == "/api/photo-booths/brand") {
                return@mockClient respondJson(success("""[{"id":10,"name":"브랜드 10","code":"B10","imageUrl":"fallback-logo"}]"""))
            }
            assertEquals(HttpMethod.Post, request.method)
            assertEquals("/api/v1/collaborations", request.url.encodedPath)
            val body = request.jsonBody()
            val page = body.getValue("page").jsonPrimitive.int
            assertEquals(20, body.getValue("size").jsonPrimitive.int)
            val filters = body.getValue("filterGroup").jsonObject
            assertTrue(filters.getValue("brandFilter").toString().contains("\"brandId\":10"))
            assertTrue(filters.getValue("statusFilter").toString().contains("\"type\":\"END\""))
            assertTrue(filters.getValue("excludeCollaborationFilter").toString().contains("\"collaborationId\":40"))
            respondJson(success("""{"collaborations":[${listItem(page + 1)}],"hasNext":${page == 0}}"""))
        }.use { client ->
            val pagingSource = repository(client).createPagingSource(
                CollaborationQuery(setOf(10), setOf(CollaborationStatus.ENDED), 40),
            )
            val first = pagingSource.load(PagingSource.LoadParams.Refresh(null, 60, false)) as PagingSource.LoadResult.Page
            val next = pagingSource.load(PagingSource.LoadParams.Append(1, 60, false)) as PagingSource.LoadResult.Page
            assertEquals(1, first.nextKey)
            assertEquals(0, next.prevKey)
            assertNull(next.nextKey)
            assertEquals(listOf(1L, 2L), (first.data + next.data).map { it.id })
            assertEquals("fallback-logo", first.data.single().brand.imageUrl)
            assertEquals(CollaborationStatus.ENDED, first.data.single().status)
        }
    }

    @Test
    fun listSkipsOverlappingIdsWithoutEndingPagination() = runBlocking {
        mockClient { request ->
            val page = request.jsonBody().getValue("page").jsonPrimitive.int
            val ids = when (page) {
                0 -> listOf(1, 2, 2)
                1 -> listOf(2)
                else -> listOf(2, 3)
            }
            val rows = ids.joinToString(",") { listItem(it, logo = "logo") }
            respondJson(success("""{"collaborations":[$rows],"hasNext":${page < 2}}"""))
        }.use { client ->
            val source = repository(client).createPagingSource(CollaborationQuery())
            val first = source.load(PagingSource.LoadParams.Refresh(null, 20, false)) as PagingSource.LoadResult.Page
            val overlap = source.load(PagingSource.LoadParams.Append(1, 20, false)) as PagingSource.LoadResult.Page
            val last = source.load(PagingSource.LoadParams.Append(2, 20, false)) as PagingSource.LoadResult.Page

            assertEquals(listOf(1L, 2L), first.data.map { it.id })
            assertTrue(overlap.data.isEmpty())
            assertEquals(2, overlap.nextKey)
            assertEquals(listOf(3L), last.data.map { it.id })
            assertNull(last.nextKey)
        }
    }

    @Test
    fun pagingSourcePropagatesCancellation() = runBlocking {
        val source = CollaborationPagingSource(
            loadPage = { throw CancellationException("cancelled") },
            loadBrandImages = { emptyMap() },
        )

        try {
            source.load(PagingSource.LoadParams.Refresh(null, 20, false))
            fail("Cancellation must propagate to Paging")
        } catch (error: CancellationException) {
            assertEquals("cancelled", error.message)
        }
    }

    @Test
    fun filterKeepsServerOrderAndZeroCountBrandsWithLogoFallback() = runBlocking {
        mockClient { request ->
            when (request.url.encodedPath) {
                "/api/photo-booths/brand" -> respondJson(success("""
                    [
                      {"id":11,"name":"브랜드 11","code":"B11","imageUrl":"logo11"},
                      {"id":10,"name":"브랜드 10","code":"B10","imageUrl":null}
                    ]
                """.trimIndent()))
                "/api/v1/collaborations/filter" -> {
                    assertEquals(HttpMethod.Post, request.method)
                    val filters = request.jsonBody().getValue("filterGroup").jsonObject
                    assertFalse(filters.containsKey("brandFilter"))
                    assertEquals(
                        listOf("ONGOING", "UPCOMING"),
                        filters.getValue("statusFilter").jsonObject.getValue("statuses").jsonArray.map {
                            it.jsonObject.getValue("type").jsonPrimitive.content
                        },
                    )
                    respondJson(success("""
                        {
                          "brandFilter":[
                            {"id":10,"name":"브랜드 10","count":3},
                            {"id":11,"name":"브랜드 11","count":1},
                            {"id":12,"name":"빈 브랜드","count":0}
                          ],
                          "statusFilter":[{"type":"ONGOING","count":4},{"type":"UPCOMING","count":0},{"type":"END","count":0}]
                        }
                    """.trimIndent()))
                }
                else -> error("Unexpected path: ${request.url.encodedPath}")
            }
        }.use { client ->
            val filters = repository(client).filters(openCollaborationStatuses).getOrThrow()
            assertEquals(listOf(10L, 11L, 12L), filters.brands.map { it.id })
            assertEquals(listOf(null, "logo11", null), filters.brands.map { it.imageUrl })
            assertEquals(4, filters.statusCounts[CollaborationStatus.ONGOING])
            assertEquals(0, filters.statusCounts[CollaborationStatus.ENDED])
        }
    }

    @Test
    fun detailKeepsImageOrderParsesKoreanDateAndAllowsMissingFields() = runBlocking {
        mockClient { request ->
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("/api/v1/collaborations/42", request.url.encodedPath)
            respondJson(success("""
                {
                  "collaborationId":42,
                  "collaborationName":"겨울 프레임",
                  "collaborationImages":[{"imageUrl":"cover"},{"imageUrl":"preview"}],
                  "brandId":10,"brandName":"브랜드 10","brandImageUrl":"direct-logo",
                  "status":"UPCOMING","isNew":false,
                  "startDate":"2026-12-16T16:00:00Z","endDate":null,
                  "description":null,"sourceUrl":null,"sourceType":"INSTAGRAM"
                }
            """.trimIndent()))
        }.use { client ->
            val detail = requireNotNull(repository(client).detail(42).getOrThrow())
            assertEquals("cover", detail.summary.imageUrl)
            assertEquals(listOf("cover", "preview"), detail.imageUrls)
            assertEquals("direct-logo", detail.summary.brand.imageUrl)
            assertEquals(LocalDate.of(2026, 12, 17), detail.summary.startDate)
            assertEquals(CollaborationStatus.UPCOMING, detail.summary.status)
            assertNull(detail.summary.endDate)
            assertNull(detail.sourceUrl)
            assertTrue(detail.description.isEmpty())
            assertEquals(CollaborationSourceType.INSTAGRAM, detail.sourceType)
        }
    }

    @Test
    fun unfilteredListSendsEmptyFilterGroupAndSurfacesBadRequestMessage() = runBlocking {
        mockClient { request ->
            assertTrue(request.jsonBody().getValue("filterGroup").jsonObject.isEmpty())
            respondJson(failure("D-01", "잘못된 페이지입니다."), HttpStatusCode.BadRequest)
        }.use { client ->
            val pagingSource = repository(client).createPagingSource(CollaborationQuery())
            val result = pagingSource.load(PagingSource.LoadParams.Refresh(null, 20, false)) as PagingSource.LoadResult.Error
            assertTrue(result.throwable is CollaborationRequestException)
            assertEquals("잘못된 페이지입니다.", result.throwable.message)
        }
    }

    @Test
    fun detailMapsOnlyNotFoundToEmptyAndLeavesAuthenticationFailureToExistingClient() = runBlocking {
        mockClient { request ->
            when (request.url.encodedPath.substringAfterLast('/')) {
                "404" -> respondJson(failure("D-04", "없는 콜라보입니다."), HttpStatusCode.BadRequest)
                "405" -> respondJson(failure("D-04", "없는 콜라보입니다."), HttpStatusCode.NotFound)
                else -> respondJson(failure("D-998", "토큰이 올바르지 않습니다."), HttpStatusCode.Forbidden)
            }
        }.use { client ->
            val repository = repository(client)
            assertNull(repository.detail(404).getOrThrow())
            assertNull(repository.detail(405).getOrThrow())
            val failure = repository.detail(403).exceptionOrNull() as ClientRequestException
            assertEquals(HttpStatusCode.Forbidden, failure.response.status)
        }
    }

    @Test
    fun bannersUseDedicatedEndpointAndPreserveServerOrder() = runBlocking {
        mockClient { request ->
            assertEquals(HttpMethod.Get, request.method)
            assertEquals("/api/v1/collaborations/banners", request.url.encodedPath)
            val rows = listOf(listItem(24, logo = "logo"), listItem(12, isNew = true, logo = "logo"))
            respondJson(success("""{"collaborations":[${rows.joinToString(",")}]}"""))
        }.use { client ->
            val banners = repository(client).banners().getOrThrow()
            assertEquals(listOf(24L, 12L), banners.map { it.id })
            assertEquals(listOf(false, true), banners.map { it.isNew })
        }
    }

    @Test
    fun bannersAllowAnEmptyServerResponse() = runBlocking {
        mockClient {
            respondJson(success("""{"collaborations":[]}"""))
        }.use { client ->
            assertTrue(repository(client).banners().getOrThrow().isEmpty())
        }
    }

    private fun repository(client: HttpClient) = CollaborationRepositoryImpl(CollaborationService(client), MapService(client))

    private fun mockClient(handler: suspend MockRequestHandleScope.(HttpRequestData) -> io.ktor.client.request.HttpResponseData) =
        HttpClient(MockEngine(handler)) {
            expectSuccess = true
            install(DefaultRequest) { header(HttpHeaders.ContentType, ContentType.Application.Json) }
            install(ContentNegotiation) { json(Json { ignoreUnknownKeys = true }) }
        }

    private suspend fun HttpRequestData.jsonBody() = Json.parseToJsonElement(body.toByteArray().decodeToString()).jsonObject

    private fun MockRequestHandleScope.respondJson(body: String, status: HttpStatusCode = HttpStatusCode.OK) =
        respond(body, status, headersOf(HttpHeaders.ContentType, ContentType.Application.Json.toString()))

    private fun success(data: String) = """{"resultCode":"D-00","message":"OK","data":$data}"""

    private fun failure(code: String, message: String) = """{"resultCode":"$code","message":"$message","data":null}"""

    private fun listItem(id: Int, isNew: Boolean = false, logo: String? = null): String {
        val status = if (logo == null) "END" else "ONGOING"
        val imageUrl = logo?.let { "\"$it\"" } ?: "null"
        return """
            {"collaborationId":$id,"collaborationImageUrl":"poster","collaborationName":"콜라보",
             "brandId":10,"brandName":"브랜드 10","brandImageUrl":$imageUrl,"status":"$status",
             "startDate":"2026-12-16T09:00:00","endDate":null,"isNew":$isNew}
        """.trimIndent()
    }
}
