package com.wiersbitzki.luxtronik.services

import com.ghgande.j2mod.modbus.procimg.SimpleRegister
import io.kotest.core.spec.style.ShouldSpec
import io.kotest.matchers.shouldBe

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
})
