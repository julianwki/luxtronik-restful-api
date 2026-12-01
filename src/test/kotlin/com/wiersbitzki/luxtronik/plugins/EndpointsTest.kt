package com.wiersbitzki.luxtronik.plugins

import com.ucasoft.ktor.simpleCache.cacheOutput
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import io.ktor.client.request.get
import io.ktor.client.statement.bodyAsText
import io.ktor.http.HttpStatusCode
import io.ktor.server.response.respondText
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.get
import io.ktor.server.routing.routing
import io.ktor.server.testing.ApplicationTestBuilder
import io.ktor.server.testing.testApplication
import kotlinx.coroutines.delay
import kotlinx.coroutines.withTimeout
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

class EndpointsTest : ShouldSpec({
    context("respondCatching") {
        should("respond with the result of the block") {
            testApplication {
                cachedRoute { call.respondText("ok") }
                client.get("/data").apply {
                    status shouldBe HttpStatusCode.OK
                    bodyAsText() shouldBe "ok"
                }
            }
        }

        should("respond with 500 if the block fails") {
            testApplication {
                cachedRoute { error("boom") }
                client.get("/data").status shouldBe HttpStatusCode.InternalServerError
            }
        }

        should("not cache an error response") {
            testApplication {
                var calls = 0
                cachedRoute {
                    if (calls++ == 0) error("boom")
                    call.respondText("ok")
                }
                client.get("/data").status shouldBe HttpStatusCode.InternalServerError
                client.get("/data").status shouldBe HttpStatusCode.OK
            }
        }

        should("still cache a successful response") {
            testApplication {
                var calls = 0
                cachedRoute { call.respondText("call ${++calls}") }
                client.get("/data").bodyAsText() shouldBe "call 1"
                client.get("/data").bodyAsText() shouldBe "call 1"
            }
        }

        should("respond with 500 on a timeout inside the block") {
            testApplication {
                cachedRoute { withTimeout(10.milliseconds) { delay(1.seconds) } }
                client.get("/data").status shouldBe HttpStatusCode.InternalServerError
            }
        }
    }
})

private fun ApplicationTestBuilder.cachedRoute(block: suspend RoutingContext.() -> Unit) {
    application {
        configureCaching()
        routing {
            cacheOutput(10.seconds) {
                get("/data") {
                    respondCatching { block() }
                }
            }
        }
    }
}
