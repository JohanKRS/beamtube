package ytslim.data

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.async
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceTimeBy
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** Os vídeos pedidos antes de a tela do player precisar deles: no toque e, na TV, com o foco parado. */
@OptIn(ExperimentalCoroutinesApi::class)
class EarlyRequestsTest {
    /** Cada pedido ao "motor": o vídeo e se era um palpite. */
    private val requests = mutableListOf<Pair<String, Boolean>>()

    /** As respostas que o teste segura (o pedido fica em andamento até o teste soltar). */
    private val held = HashMap<String, CompletableDeferred<String>>()

    private fun TestScope.early(kept: Int = 3, allowGuess: suspend () -> Boolean = { true }) = EarlyRequests(
        // Como o AppScope: um pedido que falha não derruba os outros.
        scope = CoroutineScope(backgroundScope.coroutineContext + SupervisorJob(backgroundScope.coroutineContext[Job])),
        now = { testScheduler.currentTime },
        maxAgeMs = MAX_AGE_MS,
        kept = kept,
        dwellMs = DWELL_MS,
        pauseMs = PAUSE_MS,
        canGuess = allowGuess,
        usable = { it.startsWith("ok") },
        request = { id, guess ->
            requests += id to guess
            held[id]?.await() ?: "ok $id"
        },
    )

    @Test
    fun theNetworkIsCheckedOnlyAfterTheFocusHasSettled() = runTest {
        var checks = 0
        val early = early { checks++; false }
        repeat(40) {
            early.focused("v$it")
            advanceTimeBy(DWELL_MS / 10)
        }
        assertEquals(0, checks)
        advanceTimeBy(DWELL_MS)
        assertEquals(1, checks)
        assertTrue(requests.isEmpty())
        assertNull(early.take("v39"))
        early.asked("v39")
        assertEquals("ok v39", early.take("v39"))
        assertEquals(listOf("v39" to false), requests)
        assertEquals(1, checks)
    }

    @Test
    fun missingInternetIsNotAFailedGuessAndDoesNotStartTheFiveMinutePause() = runTest {
        var online = false
        val early = early { online }
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        assertTrue(requests.isEmpty())
        early.unfocused("a")
        early.focused("b")
        online = true
        advanceTimeBy(DWELL_MS + 1)
        assertEquals(listOf("b" to true), requests)
        assertEquals("ok b", early.take("b"))
    }

    @Test
    fun anOkDoesNotWaitForAConnectivityCheck() = runTest {
        val check = CompletableDeferred<Boolean>()
        val early = early { check.await() }
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        early.asked("b")
        assertEquals("ok b", early.take("b"))
        check.complete(true)
        runCurrent()
        assertEquals(listOf("b" to false), requests)
    }

    @Test
    fun movingAwayWhileCheckingConnectivityCancelsTheGuess() = runTest {
        val check = CompletableDeferred<Boolean>()
        val early = early { check.await() }
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        early.unfocused("a")
        check.complete(true)
        runCurrent()
        assertTrue(requests.isEmpty())
    }

    @Test
    fun returningToAnAlreadyPreparedVideoDoesNotQueryTheNetworkAgain() = runTest {
        var checks = 0
        val early = early { checks++; true }
        early.focused("v")
        advanceTimeBy(DWELL_MS + 1)
        early.unfocused("v")
        early.focused("v")
        advanceTimeBy(DWELL_MS + 1)
        assertEquals(1, checks)
        assertEquals("ok v", early.take("v"))
        assertEquals(listOf("v" to true), requests)
    }

    @Test
    fun aVideoAskedOnTheTapIsNotAskedAgainByThePlayer() = runTest {
        val early = early()
        early.asked("a")
        runCurrent()
        assertEquals("ok a", early.take("a"))
        assertEquals(listOf("a" to false), requests)
        // Vale uma vez: depois de um erro do player, o vídeo é pedido de novo.
        assertNull(early.take("a"))
    }

    @Test
    fun focusRestingOnACardAsksForTheVideoBeforeTheOk() = runTest {
        val early = early()
        early.focused("a")
        advanceTimeBy(DWELL_MS - 1)
        runCurrent()
        assertTrue(requests.isEmpty())
        advanceTimeBy(2)
        runCurrent()
        assertEquals(listOf("a" to true), requests)
        // O OK aproveita o que já foi pedido.
        early.asked("a")
        runCurrent()
        assertEquals("ok a", early.take("a"))
        assertEquals(1, requests.size)
    }

    @Test
    fun focusPassingThroughCardsAsksForNothing() = runTest {
        val early = early()
        for (id in listOf("a", "b", "c")) {
            early.focused(id)
            advanceTimeBy(DWELL_MS / 2)
            early.unfocused(id)
        }
        advanceTimeBy(DWELL_MS * 3)
        runCurrent()
        assertTrue(requests.isEmpty())
    }

    @Test
    fun onlyOneGuessRunsAtATime() = runTest {
        val early = early()
        held["a"] = CompletableDeferred()
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        // O foco foi para outro card com o palpite de "a" ainda em andamento: "b" espera.
        early.unfocused("a")
        early.focused("b")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        assertEquals(listOf("a" to true), requests)
        held.getValue("a").complete("ok a")
        runCurrent()
        assertEquals(listOf("a" to true, "b" to true), requests)
    }

    @Test
    fun theOkDoesNotWaitBehindTheDwell() = runTest {
        val early = early()
        early.focused("a")
        advanceTimeBy(DWELL_MS / 2)
        early.asked("a")
        runCurrent()
        assertEquals(listOf("a" to false), requests)
        advanceTimeBy(DWELL_MS * 2)
        runCurrent()
        assertEquals(1, requests.size)
    }

    @Test
    fun aGuessThatFailedIsAskedAgainForReal() = runTest {
        val early = early()
        held["a"] = CompletableDeferred<String>().apply { complete("unplayable") }
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        // O palpite não trouxe o vídeo: o OK pede de novo, e o player não recebe o palpite.
        early.asked("a")
        runCurrent()
        assertEquals(listOf("a" to true, "a" to false), requests)
        assertEquals("unplayable", early.take("a"))
    }

    @Test
    fun aGuessThatThrewIsNotAnAnswer() = runTest {
        val early = early()
        held["a"] = CompletableDeferred<String>().apply { completeExceptionally(IOException("no network")) }
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        assertNull(early.take("a"))
    }

    @Test
    fun afterAGuessFailsTheGuessesStopForAWhile() = runTest {
        val early = early()
        held["a"] = CompletableDeferred<String>().apply { complete("unplayable") }
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        early.unfocused("a")
        // O YouTube pode estar recusando pedidos: os outros cards não são adiantados.
        early.focused("b")
        advanceTimeBy(DWELL_MS * 3)
        runCurrent()
        early.unfocused("b")
        assertEquals(listOf("a" to true), requests)
        // O OK continua pedindo na hora.
        early.asked("b")
        runCurrent()
        assertEquals("ok b", early.take("b"))
        // Passado o tempo, os palpites voltam.
        advanceTimeBy(PAUSE_MS)
        early.focused("c")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        assertEquals(listOf("a" to true, "b" to false, "c" to true), requests)
    }

    @Test
    fun aGuessReplacedByOthersDoesNotStopTheGuesses() = runTest {
        val early = early(kept = 1)
        held["a"] = CompletableDeferred()
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        // O usuário abriu outro vídeo: o palpite de "a" sai da lista, cancelado. Não é falha.
        early.asked("b")
        runCurrent()
        early.focused("c")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        assertEquals(listOf("a" to true, "b" to false, "c" to true), requests)
    }

    @Test
    fun whatTheUserAskedForComesAsItIs() = runTest {
        val early = early()
        held["a"] = CompletableDeferred<String>().apply { complete("unplayable") }
        early.asked("a")
        runCurrent()
        // Um vídeo que não toca não é pedido duas vezes: o player mostra o motivo.
        assertEquals("unplayable", early.take("a"))
        assertEquals(1, requests.size)
    }

    @Test
    fun comingBackToARecentCardDoesNotAskAgain() = runTest {
        val early = early()
        for (id in listOf("a", "b")) {
            early.focused(id)
            advanceTimeBy(DWELL_MS + 1)
            runCurrent()
            early.unfocused(id)
        }
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        assertEquals(listOf("a" to true, "b" to true), requests)
        assertEquals("ok a", early.take("a"))
    }

    @Test
    fun anOldAnswerIsNotUsed() = runTest {
        val early = early()
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        advanceTimeBy(MAX_AGE_MS)
        assertNull(early.take("a"))
    }

    @Test
    fun onlyTheLastFewAreKept() = runTest {
        val early = early(kept = 2)
        for (id in listOf("a", "b", "c")) {
            early.focused(id)
            advanceTimeBy(DWELL_MS + 1)
            runCurrent()
            early.unfocused(id)
        }
        assertNull(early.take("a"))
        assertEquals("ok b", early.take("b"))
        assertEquals("ok c", early.take("c"))
    }

    @Test
    fun backFromThePlayerTheFocusOnTheSameCardIsNotAGuess() = runTest {
        val early = early()
        early.asked("a")
        runCurrent()
        assertEquals("ok a", early.take("a"))
        early.focused("a")
        advanceTimeBy(DWELL_MS * 2)
        runCurrent()
        assertEquals(listOf("a" to false), requests)
    }

    @Test
    fun leavingThePlayerCancelsItsPendingRequestEvenAfterTake() = runTest {
        val released = CompletableDeferred<Unit>()
        val early = EarlyRequests(
            scope = backgroundScope,
            now = { testScheduler.currentTime },
            maxAgeMs = MAX_AGE_MS, kept = 3, dwellMs = DWELL_MS, pauseMs = PAUSE_MS,
            usable = { _: String -> true },
            request = { id, _ ->
                try {
                    if (id == "old") kotlinx.coroutines.awaitCancellation()
                    id
                } finally {
                    if (id == "old") released.complete(Unit)
                }
            },
        )
        early.asked("old")
        val loading = async { early.take("old") }
        runCurrent()
        assertTrue(loading.isActive)
        loading.cancel()
        runCurrent()
        assertTrue(released.isCompleted)
        early.asked("new")
        assertEquals("new", early.take("new"))
    }

    @Test
    fun thePlayerWaitsForAGuessStillRunning() = runTest {
        val early = early()
        held["a"] = CompletableDeferred()
        early.focused("a")
        advanceTimeBy(DWELL_MS + 1)
        runCurrent()
        early.asked("a")
        val taken = async { early.take("a") }
        runCurrent()
        assertTrue(taken.isActive)
        held.getValue("a").complete("ok a")
        assertEquals("ok a", taken.await())
        assertEquals(1, requests.size)
    }

    private companion object {
        const val DWELL_MS = 600L
        const val MAX_AGE_MS = 60_000L
        const val PAUSE_MS = 300_000L
    }
}
