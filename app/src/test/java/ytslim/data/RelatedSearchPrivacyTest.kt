package ytslim.data

import java.io.IOException
import java.lang.reflect.Proxy
import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import kotlinx.coroutines.runBlocking
import okhttp3.Authenticator
import okhttp3.CookieJar
import okhttp3.MediaType
import okhttp3.Protocol
import okhttp3.Request
import okhttp3.Response
import okhttp3.ResponseBody
import okio.Buffer
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

/** Intercepta o pedido já preparado para a rede. Sem conta, sem acesso à rede e sem gravar o termo. */
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class RelatedSearchPrivacyTest {
    private val requests = ArrayList<Request>()
    private val first = """
        {"contents":{"sectionListRenderer":{"contents":[{"shelfRenderer":{"content":{
            "horizontalListRenderer":{"items":[],"continuations":[{"nextContinuationData":{"continuation":"next-1"}}]}
        }}}]}}}
    """.trimIndent()
    private val next = """
        {"continuationContents":{"horizontalListContinuation":{
            "items":[],"continuations":[{"nextContinuationData":{"continuation":"next-2"}}]
        }}}
    """.trimIndent()

    private fun client(code: Int = 200, videos: Boolean = false): RelatedSearchClient {
        val intercepted = RelatedSearchClient.guestClient().newBuilder().addInterceptor { chain ->
            val request = chain.request()
            requests.add(request)
            val page = if (requests.size == 1) first else next
            val reply = if (videos) page.replace(
                """"items":[]""",
                """"items":[{"videoRenderer":{"videoId":"example-00${requests.size}","title":{"simpleText":"Lua ${requests.size}"}}}]""",
            ) else page
            Response.Builder().request(request).protocol(Protocol.HTTP_2).code(code).message("fixture")
                .body(ResponseBody.create(MediaType.get("application/json"), reply))
                .header("Set-Cookie", "session=ignore; Path=/")
                .build()
        }.build()
        return RelatedSearchClient(intercepted)
    }

    private fun read(request: Request): JSONObject {
        assertTrue(request.isHttps)
        assertEquals("www.youtube.com", request.url().host())
        assertEquals("/youtubei/v1/search", request.url().encodedPath())
        assertEquals(setOf("key", "prettyPrint"), request.url().queryParameterNames())
        assertEquals("POST", request.method())
        assertEquals(setOf("User-Agent", "Referer"), request.headers().names())
        for (name in listOf("Authorization", "Cookie", "X-Goog-Visitor-Id", "X-Goog-AuthUser", "X-Goog-PageId")) {
            assertNull(name, request.header(name))
        }
        val bytes = Buffer()
        checkNotNull(request.body()).writeTo(bytes)
        val body = JSONObject(bytes.readUtf8())
        val context = body.getJSONObject("context")
        assertEquals(setOf("client", "user"), context.keys().asSequence().toSet())
        val client = context.getJSONObject("client")
        assertTrue(client.optString("visitorData").isEmpty())
        assertFalse(client.has("deviceId"))
        val user = context.getJSONObject("user")
        assertEquals(setOf("enableSafetyMode", "lockedSafetyMode"), user.keys().asSequence().toSet())
        return body
    }

    @Test
    fun theTransportDoesNotInheritAccountStateOrAcceptRedirects() {
        val client = RelatedSearchClient.guestClient()
        assertSame(CookieJar.NO_COOKIES, client.cookieJar())
        assertSame(Authenticator.NONE, client.authenticator())
        assertFalse(client.followRedirects())
        assertTrue(client.networkInterceptors().isEmpty())
    }

    @Test
    fun filteredTitleAndContinuationStayOutOfTheAccount() = runBlocking {
        val client = client()
        val title = "Sol \"azul\"\n星"
        val filters = SearchFilters(sort = SortBy.DATE, duration = SearchDuration.UNDER_4, beforeYear = 2024)
        val page = SearchRepository.forRelated(TitleSearch(title, filters), client)
        assertEquals("next-1", page.next?.nextPageKey)
        val related = RelatedVideos.Page("id", VideoPage(emptyList(), page.next), null, title, true)
        val more = RelatedVideos.nextPage(
            related, { SearchRepository.moreRelated(it, client) }, { error("continuou com a conta") },
        )
        assertEquals("next-2", more.next?.nextPageKey)
        assertEquals(2, requests.size)
        val body = read(requests[0])
        assertEquals("$title before:2024-01-01", body.getString("query"))
        assertEquals(SearchParams.of(filters.copy(type = ResultType.VIDEO)), body.getString("params"))
        assertFalse(body.has("continuation"))
        val follow = read(requests[1])
        assertEquals("next-1", follow.getString("continuation"))
        assertFalse(follow.has("query"))
        assertFalse(follow.has("params"))
    }

    @Test
    fun videoTitlesAndIdsSurviveBothPagesIncludingFiltersFromTheMenu() = runBlocking {
        val client = client(videos = true)
        val response = SearchRepository.forRelated(TitleSearch("Lua", SearchFilters(sort = SortBy.DATE)), client)
        val video = (response.items.single() as SearchItem.VideoItem).video
        assertEquals("example-001", video.id)
        assertEquals("Lua 1", video.title)
        val page = RelatedVideos.Page("original", VideoPage(listOf(video), response.next), null, "Lua", true)
        val next = RelatedVideos.nextPage(
            page, { SearchRepository.moreRelated(it, client) }, { error("usou a sessão da conta") },
        )
        assertEquals("example-002", next.videos.single().id)
        assertEquals("Lua 2", next.videos.single().title)
        assertEquals("next-2", next.next?.nextPageKey)
        assertEquals(2, requests.size)
        assertTrue(read(requests[0]).has("params"))
        assertEquals("next-1", read(requests[1]).getString("continuation"))
    }

    @Test
    fun aPublicErrorDoesNotRetryWithTheAccountOrSendTheQueryAsAHeader() = runBlocking {
        val client = client(403)
        val failure = runCatching {
            SearchRepository.forRelated(TitleSearch("satélites artificiais", SearchFilters()), client)
        }.exceptionOrNull()
        assertTrue(failure is IOException)
        assertEquals("satélites artificiais", read(requests.single()).getString("query"))
    }

    @Test
    fun evenAnIncorrectOriginFlagCannotSendASearchCursorThroughTheAccount() = runBlocking {
        val page = SearchRepository.forRelated(TitleSearch("lua", SearchFilters()), client())
        val related = RelatedVideos.Page("id", VideoPage(emptyList(), page.next), null, "lua", false)
        var called = 0
        RelatedVideos.nextPage(related, {
            assertEquals("next-1", it)
            called++
            VideoPage(emptyList(), null)
        }, { error("continuou com a conta") })
        assertEquals(1, called)
    }

    @Test
    fun onlyTheNativeWatchShelfUsesTheOriginalContinuation() = runBlocking {
        val native = Proxy.newProxyInstance(
            MediaGroup::class.java.classLoader, arrayOf(MediaGroup::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "getType" -> 0
                "getNextPageKey" -> "native"
                else -> error(method.name)
            }
        } as MediaGroup
        val page = VideoPage(emptyList(), native)
        val related = RelatedVideos.Page("id", page, null, "lua", false)
        val more = RelatedVideos.nextPage(related, { error("fez uma busca") }, { it })
        assertSame(page, more)
    }

    @Test
    fun noContinuationDoesNotTouchEitherClient() = runBlocking {
        for (origin in listOf(true, false)) {
            val page = RelatedVideos.Page("id", VideoPage(emptyList(), null), null, "lua", origin)
            val more = RelatedVideos.nextPage(page, { error("buscou") }, { error("continuou") })
            assertFalse(more.hasMore)
        }
    }
}
