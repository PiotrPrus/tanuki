package dev.tanuki.feature.mergerequests.data

import dev.tanuki.core.domain.util.Result
import dev.tanuki.feature.mergerequests.domain.MergeError
import io.ktor.client.HttpClient
import io.ktor.client.engine.mock.MockEngine
import io.ktor.client.engine.mock.respond
import io.ktor.http.HttpHeaders
import io.ktor.http.HttpMethod
import io.ktor.http.HttpStatusCode
import io.ktor.http.headersOf
import kotlinx.coroutines.test.runTest
import kotlin.test.Test
import kotlin.test.assertEquals

class MergeTest {

    private fun repository(status: HttpStatusCode, body: String) = MergeRequestRepositoryImpl(
        HttpClient(
            MockEngine { respond(body, status, headersOf(HttpHeaders.ContentType, "application/json")) },
        ),
    )

    /** Behaves like a group with "require a commit SHA on the merge requests API" switched on. */
    @Test
    fun mergeSendsTheHeadCommitSha() = runTest {
        val engine = MockEngine { request ->
            if (request.url.parameters["sha"] == "abc123") {
                respond("{}", HttpStatusCode.OK)
            } else {
                respond("""{"message":"SHA must be provided when merging"}""", HttpStatusCode.BadRequest)
            }
        }

        val result = MergeRequestRepositoryImpl(HttpClient(engine)).merge(7, 1, "abc123")

        assertEquals(Result.Success(Unit), result)
        assertEquals(HttpMethod.Put, engine.requestHistory.single().method)
        assertEquals("/projects/7/merge_requests/1/merge", engine.requestHistory.single().url.encodedPath)
    }

    @Test
    fun refusedMergeCarriesGitLabsReason() = runTest {
        val result = repository(HttpStatusCode.Conflict, """{"message":"SHA does not match HEAD of source branch: def456"}""")
            .merge(7, 1, "abc123")

        assertEquals(Result.Failure(MergeError("SHA does not match HEAD of source branch: def456")), result)
    }

    @Test
    fun refusedMergeWithoutAReasonReportsTheStatus() = runTest {
        val result = repository(HttpStatusCode.BadGateway, "<html>oops</html>").merge(7, 1, "abc123")

        assertEquals(Result.Failure(MergeError("HTTP 502 Bad Gateway")), result)
    }
}
