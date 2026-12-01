package com.wiersbitzki.luxtronik.plugins

import com.wiersbitzki.luxtronik.services.HeatingOffsetAdjustmentService
import io.ktor.server.application.Application
import io.ktor.util.logging.KtorSimpleLogger
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import org.koin.ktor.ext.inject
import java.time.LocalTime
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.toJavaDuration

fun Application.configureScheduling() {
    val logger = KtorSimpleLogger(this::class.simpleName!!)
    val heatingOffsetAdjustmentService by inject<HeatingOffsetAdjustmentService>()
    launch(Dispatchers.Default) {
        delay(1.minutes)
        while (true) {
            try {
                heatingOffsetAdjustmentService.adjust()
            } catch (e: Exception) {
                if (e is CancellationException) {
                    ensureActive()
                }
                logger.error("Scheduled task failed", e)
            }
            val now = LocalTime.now()
            val delayUntilNextRun = now.delayUntilNextRun()
            logger.info("Heating offset adjustment will run again at {}", now + delayUntilNextRun.toJavaDuration())
            delay(delayUntilNextRun)
        }
    }
}

internal fun LocalTime.delayUntilNextRun(interval: Duration = 15.minutes): Duration {
    val intervalNanos = interval.inWholeNanoseconds
    return (intervalNanos - this.toNanoOfDay() % intervalNanos).nanoseconds
}
