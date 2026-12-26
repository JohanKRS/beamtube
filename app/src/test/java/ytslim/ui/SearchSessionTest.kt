package ytslim.ui

import com.liskovsoft.mediaserviceinterfaces.data.MediaGroup
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collect
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertSame
import org.junit.Assert.assertTrue
import org.junit.Test
import ytslim.data.SearchFilters
import ytslim.data.SearchPage
import java.lang.reflect.Proxy

/** A rede simulada às vezes responde mesmo após o cancelamento. Nada depende da conta nem da internet. */
@OptIn(ExperimentalCoroutinesApi::class)
class SearchSessionTest {
    private val last = SearchPage(emptyList(), null)
    private fun withMore(): SearchPage {
        val type = MediaGroup::class.java
        return SearchPage(emptyList(), Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, _, _ -> null } as MediaGroup)
    }

    @Test
    fun onlyTheLastTextIsSearchedAndOneLetterClearsTheResults() = runTest {
        val calls = mutableListOf<String>()
        val session = SearchSession(backgroundScope)
        fun type(value: String) = session.type(value, null, { calls += "clear" }) { calls += it }
        type("te")
        advanceTimeBy(500)
        type("tes")
        advanceTimeBy(500)
        type("teste")
        advanceTimeBy(699)
        runCurrent()
        assertTrue(calls.isEmpty())
        advanceTimeBy(1)
        runCurrent()
        type("teste ")
        advanceTimeBy(800)
        type("t")
        assertEquals(listOf("teste", "clear"), calls)
    }

    @Test
    fun anOldFailureCannotReplaceTheNewResultsOrTheirPage() = runTest {
        val expected = withMore()
        val published = mutableListOf<String>()
        val session = SearchSession(backgroundScope, search = { query, _ ->
            if (query == "old") {
                withContext(NonCancellable) { delay(800) }
                error("late error")
            }
            expected
        }, more = { page ->
            assertSame(expected, page)
            last
        })
        fun load(input: String) = session.first(input, SearchFilters(), false, { input }) { published += it.getOrDefault("error") }
        load("old")
        runCurrent()
        load("new")
        advanceTimeBy(1_000)
        assertEquals(listOf("new"), published)
        assertTrue(session.canLoadMore)
        repeat(3) { session.next({ it }) { page, more ->
            assertSame(last, page)
            assertFalse(more)
            published += "page"
        } }
        runCurrent()
        assertEquals(listOf("new", "page"), published)
    }

    @Test
    fun canceledPreparationDoesNotChangeTheOldPaginationOrReplaceFocusedCards() = runTest {
        val original = withMore()
        val session = SearchSession(backgroundScope, search = { query, _ -> if (query == "old") original else last })
        val shown = mutableListOf<String>()
        session.first("old", SearchFilters(), true, { "old" }) { shown += it.getOrThrow() }
        runCurrent()
        session.first("new", SearchFilters(), true, {
            withContext(NonCancellable) { delay(400) }
            "new"
        }) { shown += it.getOrThrow() }
        runCurrent()
        assertFalse(session.canLoadMore)
        session.settle(hasResults = true)
        advanceTimeBy(600)
        assertTrue(session.canLoadMore)
        assertEquals(listOf("old"), shown)
        assertFalse(session.submit("old"))
        session.clear()
        assertTrue(session.submit("old"))
        assertFalse(session.canLoadMore)
    }

    @Test
    fun clearingWhileLoadingPublishesNeitherErrorNorPage() = runTest {
        val session = SearchSession(backgroundScope, search = { _, _ -> delay(500); withMore() })
        var published = false
        session.first("abc", SearchFilters(), true, { it }) { published = true }
        runCurrent()
        session.type("", null, {}, { error("empty query") })
        advanceTimeBy(2_000)
        assertFalse(published)
        assertFalse(session.canLoadMore)
    }

    @Test
    fun enteringFiltersBeforeTheFirstResultDoesNotCancelTheOnlyLookup() = runTest {
        val session = SearchSession(backgroundScope)
        var started = false
        session.type("ab", null, {}) { started = true }
        session.settle(hasResults = false)
        advanceTimeBy(800)
        assertTrue(started)
        session.type("abc", "ab", {}) { error("would move focused items") }
        session.settle(hasResults = true)
        advanceTimeBy(800)
    }

    @Test
    fun immediateFirstPageCannotHideTheNewPaginationJobFromClear() = runTest {
        val scope = CoroutineScope(backgroundScope.coroutineContext + UnconfinedTestDispatcher(testScheduler))
        val session = SearchSession(scope, search = { _, _ -> withMore() }, more = { delay(100); last })
        var published = false
        session.first("abc", SearchFilters(), false, { it }) {
            session.next({ it }) { _, _ -> published = true }
        }
        session.clear()
        advanceTimeBy(300)
        assertFalse(published)
        assertFalse(session.canLoadMore)
    }

    @Test
    fun failedPageKeepsTheContinuationUntilTheUserRetries() = runTest {
        val first = withMore()
        var calls = 0
        var errors = 0
        var completed = 0
        val session = SearchSession(backgroundScope, search = { _, _ -> first }, more = {
            assertSame(first, it)
            if (calls++ == 0) error("offline")
            last
        })
        session.first("abc", SearchFilters(), false, { it }) {}
        runCurrent()
        fun load() = session.next({ it }, onError = { errors++ }) { page, hasMore ->
            assertFalse(hasMore)
            assertSame(last, page)
            completed++
        }
        load()
        advanceTimeBy(1_000)
        assertTrue(session.canLoadMore)
        assertEquals(1, errors)
        assertEquals(1, calls)
        assertEquals(0, completed)
        load()
        runCurrent()
        assertEquals(2, calls)
        assertEquals(1, completed)
        assertFalse(session.canLoadMore)
    }

    @Test
    fun slowPageDoesNotOverwriteANewQuery() = runTest {
        val session = SearchSession(backgroundScope, search = { _, _ -> withMore() }, more = {
            withContext(NonCancellable) { delay(900) }
            last
        })
        val shown = mutableListOf<String>()
        session.first("one", SearchFilters(), false, { "one" }) { shown += it.getOrThrow() }
        runCurrent()
        session.next({ "old page" }) { page, _ -> shown += page }
        runCurrent()
        session.first("two", SearchFilters(), true, { "two" }) { shown += it.getOrThrow() }
        advanceTimeBy(1_000)
        assertTrue(session.canLoadMore)
        assertEquals(listOf("one", "two"), shown)
    }

    @Test
    fun aBlockedLookupTimesOutAndCannotReplaceTheRetry() = runTest {
        var calls = 0
        val states = mutableListOf<String>()
        val session = SearchSession(backgroundScope, search = { _, _ ->
            if (calls++ == 0) {
                withContext(NonCancellable) { delay(SearchSession.PAGE_MS + 2_000) }
                withMore()
            } else last
        })
        fun lookup() = session.first("teste", SearchFilters(), true, { it }) { result ->
            states += result.fold({ if (it === last) "new" else "stale" }, { it.pageError().name })
        }
        lookup()
        advanceTimeBy(SearchSession.PAGE_MS)
        assertTrue(states.isEmpty())
        runCurrent()
        assertEquals(listOf("TIMEOUT"), states)
        assertFalse(session.canLoadMore)
        assertTrue(session.submit("teste"))
        lookup()
        runCurrent()
        advanceTimeBy(3_000)
        assertEquals(listOf("TIMEOUT", "new"), states)
        assertFalse(session.canLoadMore)
    }

    @Test
    fun aPageTimeoutPreservesTheContinuationAndPublishesOnlyTheRetry() = runTest {
        val page = withMore()
        var calls = 0
        var failures = 0
        val appended = mutableListOf<SearchPage>()
        val session = SearchSession(backgroundScope, search = { _, _ -> page }, more = {
            assertSame(page, it)
            if (calls++ == 0) withContext(NonCancellable) { delay(SearchSession.PAGE_MS + 1_000) }
            last
        })
        fun more() = session.next({ it }, onError = { failures++ }) { result, _ -> appended += result }
        session.first("música", SearchFilters(), false, { it }) {}
        runCurrent()
        more()
        advanceTimeBy(SearchSession.PAGE_MS + 1)
        assertEquals(1, failures)
        assertTrue(session.canLoadMore)
        more()
        advanceTimeBy(2_000)
        assertEquals(2, calls)
        assertEquals(listOf(last), appended)
    }

    @Test
    fun blockedSuggestionsDoNotHoldUpTheNextText() = runTest {
        val session = SearchSession(backgroundScope, suggest = { value ->
            if (value == "old") withContext(NonCancellable) { delay(SearchSession.SUGGEST_MS * 2) }
            listOf(value)
        })
        backgroundScope.launch { session.suggestions.collect() }
        session.edit("old")
        advanceTimeBy(500)
        session.edit("new")
        advanceTimeBy(300)
        assertEquals(listOf("new"), session.suggestions.value)
        advanceTimeBy(SearchSession.SUGGEST_MS * 2)
        assertEquals(listOf("new"), session.suggestions.value)
    }

    @Test
    fun confirmingTheSameTextImmediatelyHidesSuggestions() = runTest {
        val requests = mutableListOf<String>()
        val session = SearchSession(backgroundScope, suggest = { value ->
            requests += value
            listOf(value, value)
        })
        backgroundScope.launch { session.suggestions.collect() }
        session.edit("a")
        advanceTimeBy(200)
        session.edit("ab")
        advanceTimeBy(300)
        assertEquals(listOf("ab"), requests)
        assertEquals(listOf("ab"), session.suggestions.value)
        session.submit("ab")
        runCurrent()
        assertTrue(session.suggestions.value.isEmpty())
    }
}
