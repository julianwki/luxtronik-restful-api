package com.wiersbitzki.luxtronik.plugins

import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe
import java.time.LocalTime
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.nanoseconds
import kotlin.time.Duration.Companion.seconds

class TaskSchedulingTest : ShouldSpec({
    context("delay until next run") {
        listOf(
            LocalTime.of(23, 45, 2) to 14.minutes + 58.seconds,
            LocalTime.of(23, 46) to 14.minutes,
            LocalTime.of(23, 59) to 1.minutes,
            LocalTime.of(23, 59, 59, 999_999_999) to 1.nanoseconds,
            LocalTime.MIDNIGHT to 15.minutes,
            LocalTime.of(12, 0) to 15.minutes,
            LocalTime.of(12, 14, 59, 999_000_000) to 1.milliseconds,
            LocalTime.of(12, 15, 0, 1) to 15.minutes - 1.nanoseconds,
        ).forEach { (now, expected) ->
            should("be $expected at $now") {
                now.delayUntilNextRun() shouldBe expected
            }
        }

        should("always be positive and at most 15 minutes") {
            (0L until 24 * 60 * 60 step 7)
                .map { LocalTime.ofSecondOfDay(it) }
                .forEach { now ->
                    val delay = now.delayUntilNextRun()
                    (delay > 0.nanoseconds && delay <= 15.minutes) shouldBe true
                }
        }

        should("respect a custom interval") {
            LocalTime.of(10, 7).delayUntilNextRun(5.minutes) shouldBe 3.minutes
        }
    }
})
