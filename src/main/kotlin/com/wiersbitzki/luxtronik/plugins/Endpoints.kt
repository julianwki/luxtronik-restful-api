package com.wiersbitzki.luxtronik.plugins

import com.ucasoft.ktor.simpleCache.cacheOutput
import com.wiersbitzki.luxtronik.services.*
import io.ktor.http.HttpStatusCode
import io.ktor.server.application.Application
import io.ktor.server.request.uri
import io.ktor.server.response.respond
import io.ktor.server.response.respondText
import io.ktor.server.routing.get
import io.ktor.server.routing.RoutingContext
import io.ktor.server.routing.post
import io.ktor.server.routing.route
import io.ktor.server.routing.routing
import io.ktor.util.logging.KtorSimpleLogger
import io.micrometer.prometheusmetrics.PrometheusMeterRegistry
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import org.koin.ktor.ext.inject
import kotlin.time.Duration.Companion.seconds

private val logger = KtorSimpleLogger("Endpoints")

fun Application.configureEndpoints() {
    val prometheusMeterRegistry by inject<PrometheusMeterRegistry>()
    val powerConsumptionService by inject<PowerConsumptionService>()
    val coefficientOfPerformanceService by inject<CoefficientOfPerformanceService>()
    val temperatureService by inject<TemperatureService>()
    val singleRegisterModbusService by inject<SingleRegisterModbusService>()
    val heatingOffsetAdjustmentService by inject<HeatingOffsetAdjustmentService>()
    routing {
        route("/metrics") {
            get {
                respondCatching {
                    call.respondText { prometheusMeterRegistry.scrape() }
                }
            }
        }
        route("/leistungsaufnahme") {
            cacheOutput(10.seconds) {
                get() {
                    respondCatching {
                        call.respond(powerConsumptionService.data())
                    }
                }
            }
        }
        route("/arbeitszahl") {
            cacheOutput(10.seconds) {
                get() {
                    respondCatching {
                        call.respond(coefficientOfPerformanceService.data())
                    }
                }
            }
        }
        route("/temperaturen") {
            cacheOutput(10.seconds) {
                get() {
                    respondCatching {
                        call.respond(temperatureService.data())
                    }
                }
            }
        }
        route("/warmwasserExtra") {
            val function = "Extra Warmwasser"
            val register = 10071
            get("status") {
                respondCatching {
                    singleRegisterModbusService.read(function, register)
                        .let { call.respondText(it.toString()) }
                }
            }
            post("an") {
                respondCatching {
                    singleRegisterModbusService.activate(function, register)
                    call.respond(HttpStatusCode.OK)
                }
            }
            post("aus") {
                respondCatching {
                    singleRegisterModbusService.deactivate(function, register)
                    call.respond(HttpStatusCode.OK)
                }
            }
        }
        route("/offsetHeizen") {
            get("status") {
                respondCatching {
                    heatingOffsetAdjustmentService.status()
                        .let { call.respondText(it.toString()) }
                }
            }
            post("reset") {
                respondCatching {
                    heatingOffsetAdjustmentService.reset()
                    call.respond(HttpStatusCode.OK)
                }
            }
        }
    }
}

/**
 * Runs [block] and responds with 500 if it fails.
 *
 * - The exception is logged, so failures are traceable.
 * - The status is set before responding, so `cacheOutput` does not cache the error response.
 * - A cancellation of the call itself is propagated; other cancellations (e.g. a `withTimeout`
 *   inside a service) are treated as errors.
 */
internal suspend fun RoutingContext.respondCatching(block: suspend () -> Unit) {
    try {
        block()
    } catch (e: Exception) {
        if (e is CancellationException) currentCoroutineContext().ensureActive()
        logger.warn("Request {} {} failed", call.request.local.method.value, call.request.uri, e)
        call.response.status(HttpStatusCode.InternalServerError)
        call.respond(HttpStatusCode.InternalServerError)
    }
}
