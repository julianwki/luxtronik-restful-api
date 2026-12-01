package com.wiersbitzki.luxtronik.services

import com.ghgande.j2mod.modbus.procimg.SimpleRegister
import io.kotest.assertions.throwables.shouldThrow
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.comparables.shouldBeEqualComparingTo
import io.kotest.matchers.shouldBe
import io.ktor.server.config.ApplicationConfig
import io.ktor.server.config.MapApplicationConfig
import java.math.BigDecimal

class HeatingOffsetAdjustmentServiceTest : ShouldSpec({
    context("toSignedInt16") {
        listOf(
            0x0000 to 0,
            0x0032 to 50,
            0x7FFF to 32767,
            0x8000 to -32768,
            0xFFCE to -50,
            0xFFF1 to -15,
            0xFFFF to -1,
        ).forEach { (raw, expected) ->
            should("decode 0x%04X as %d".format(raw, expected)) {
                raw.toSignedInt16() shouldBe expected
            }
        }

        should("decode an outdoor temperature of -5.0 °C as read by j2mod") {
            val register = SimpleRegister(0xFF.toByte(), 0xCE.toByte())
            register.value shouldBe 65486
            register.value.toSignedInt16() shouldBe -50
        }

        should("read back a negative offset as it was written") {
            listOf(-200, -15, -5, 0, 5, 15, 200).forEach { offset ->
                SimpleRegister(offset).value.toSignedInt16() shouldBe offset
            }
        }
    }

    context("calculateOffset") {
        listOf(
            Triple("5.3", "4.0", "1.0"),
            Triple("4.0", "5.3", "-1.0"),
            Triple("5.0", "4.6", "0"),
            Triple("4.6", "5.0", "0"),
            Triple("6.5", "5.0", "1.5"),
            Triple("-3.0", "2.6", "-5.5"),
            Triple("2.0", "2.0", "0"),
        ).forEach { (local, forecast, expected) ->
            should("truncate $local − $forecast toward zero to $expected") {
                calculateOffset(BigDecimal(local), BigDecimal(forecast)) shouldBeEqualComparingTo BigDecimal(expected)
            }
        }
    }

    context("isPlausibleOffset") {
        val range = BigDecimal("-2.0")..BigDecimal("10.0")
        listOf(
            "0" to true,
            "-1.5" to true,
            "-2" to true,
            "-2.0" to true,
            "9.5" to true,
            "10" to true,
            "10.0" to true,
            "-2.5" to false,
            "-5.0" to false,
            "10.5" to false,
            "6553.5" to false,
        ).forEach { (offset, expected) ->
            should("treat $offset with a range of $range as ${if (expected) "plausible" else "implausible"}") {
                isPlausibleOffset(BigDecimal(offset), range) shouldBe expected
            }
        }

        should("ignore the scale of the limits") {
            isPlausibleOffset(BigDecimal("10.0"), BigDecimal("-2")..BigDecimal("10")) shouldBe true
            isPlausibleOffset(BigDecimal("-2"), BigDecimal("-2.00")..BigDecimal("10.00")) shouldBe true
        }
    }

    context("Config") {
        fun applicationConfig(minOffset: String = "-2.0", maxOffset: String = "5.0") = MapApplicationConfig(
            "service.heatingOffsetAdjustment.longitude" to "10.0",
            "service.heatingOffsetAdjustment.latitude" to "53.0",
            "service.heatingOffsetAdjustment.timezone" to "Europe/Berlin",
            "service.heatingOffsetAdjustment.active" to "false",
            "service.heatingOffsetAdjustment.temperature" to "all",
            "service.heatingOffsetAdjustment.minOffset" to minOffset,
            "service.heatingOffsetAdjustment.maxOffset" to maxOffset,
        )

        should("read minOffset and maxOffset") {
            HeatingOffsetAdjustmentService.Config(applicationConfig("-1.5", "7.5")).apply {
                minOffset shouldBeEqualComparingTo BigDecimal("-1.5")
                maxOffset shouldBeEqualComparingTo BigDecimal("7.5")
            }
        }

        should("combine minOffset and maxOffset into offsetRange") {
            HeatingOffsetAdjustmentService.Config(applicationConfig("-1.5", "7.5")).offsetRange.apply {
                start shouldBeEqualComparingTo BigDecimal("-1.5")
                endInclusive shouldBeEqualComparingTo BigDecimal("7.5")
            }
        }

        should("default to -2.0..5.0 K in application.yaml") {
            HeatingOffsetAdjustmentService.Config(ApplicationConfig("application.yaml")).apply {
                minOffset shouldBeEqualComparingTo BigDecimal("-2.0")
                maxOffset shouldBeEqualComparingTo BigDecimal("5.0")
            }
        }

        should("accept limits within the register range") {
            listOf("-20.0" to "0", "0" to "20.0").forEach { (min, max) ->
                HeatingOffsetAdjustmentService.Config(applicationConfig(min, max)).apply {
                    minOffset shouldBeEqualComparingTo BigDecimal(min)
                    maxOffset shouldBeEqualComparingTo BigDecimal(max)
                }
            }
        }

        should("reject minOffset outside of -20..0 K") {
            listOf("-20.5", "0.5").forEach {
                shouldThrow<IllegalArgumentException> { HeatingOffsetAdjustmentService.Config(applicationConfig(minOffset = it)) }
            }
        }

        should("reject maxOffset outside of 0..20 K") {
            listOf("-0.5", "20.5").forEach {
                shouldThrow<IllegalArgumentException> { HeatingOffsetAdjustmentService.Config(applicationConfig(maxOffset = it)) }
            }
        }
    }
})
