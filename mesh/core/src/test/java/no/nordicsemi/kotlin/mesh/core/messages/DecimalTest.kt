package no.nordicsemi.kotlin.mesh.core.messages

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class DecimalTest {

    @Test
    fun `parses signed numbers with and without a fraction`() {
        assertEquals(Decimal(1234, 2), "12.34".toDecimal())
        assertEquals(Decimal(-27315, 2), "-273.15".toDecimal())
        assertEquals(Decimal(5), "+5".toDecimal())
        assertEquals(Decimal(5, 1), ".5".toDecimal())
        assertEquals(Decimal(5), "5.".toDecimal())
    }

    @Test
    fun `rejects text which is not a number`() {
        listOf("", "-", ".", "1.2.3", "1e3", "abc", "1 2", "--1", "1,5", "1234567890123456789")
            .forEach { assertNull("$it".toDecimalOrNull(), "\"$it\"") }
    }

    @Test
    fun `numbers are equal regardless of trailing zeros`() {
        assertEquals(Decimal(1234, 2), Decimal(12340, 3))
        assertEquals(Decimal(1234, 2).hashCode(), Decimal(12340, 3).hashCode())
        assertEquals(Decimal(0), Decimal(0, 3))
    }

    @Test
    fun `compares numbers of different scales`() {
        assertTrue("0.5".toDecimal() < "0.55".toDecimal())
        assertTrue("-0.01".toDecimal() < Decimal.ZERO)
        assertTrue("655.34".toDecimal() in Decimal.ZERO.."655.34".toDecimal())
        assertFalse("655.35".toDecimal() in Decimal.ZERO.."655.34".toDecimal())
    }

    @Test
    fun `prints all digits without an exponent`() {
        assertEquals("0.005", Decimal(5, 3).toPlainString())
        assertEquals("-0.005", Decimal(-5, 3).toPlainString())
        assertEquals("12.30", Decimal(1230, 2).toPlainString())
        assertEquals("100", Decimal(100).toPlainString())
        assertEquals("0", Decimal(0, 3).stripTrailingZeros().toPlainString())
        assertEquals("0.125", Decimal(125, 3).stripTrailingZeros().toPlainString())
    }

    @Test
    fun `rounds halves away from zero`() {
        assertEquals("1.235", Decimal(12345, 4).roundTo(3).toPlainString())
        assertEquals("-1.235", Decimal(-12345, 4).roundTo(3).toPlainString())
        assertEquals("1.234", Decimal(12344, 4).roundTo(3).toPlainString())
        assertEquals("2", Decimal(15, 1).roundTo(0).toPlainString())
        assertEquals("1.500", Decimal(15, 1).roundTo(3).toPlainString())
    }

    @Test
    fun `multiplies by a resolution`() {
        assertEquals("12.34".toDecimal(), Decimal(1234) * "0.01".toDecimal())
        assertEquals("1022".toDecimal(), Decimal(65408) * "0.015625".toDecimal())
    }

    @Test
    fun `quotient drops the fraction towards zero`() {
        assertEquals(1234, "12.349".toDecimal().quotient("0.01".toDecimal()))
        assertEquals(-1234, "-12.349".toDecimal().quotient("0.01".toDecimal()))
        assertEquals(65408, "1022".toDecimal().quotient("0.015625".toDecimal()))
        assertEquals(-128, "-64".toDecimal().quotient("0.5".toDecimal()))
        assertEquals(16777213, "1677721.3".toDecimal().quotient("0.1".toDecimal()))
    }

    @Test
    fun `whole numbers have no fraction`() {
        assertTrue("3".toDecimal().isWhole)
        assertTrue("3.0".toDecimal().isWhole)
        assertFalse("3.1".toDecimal().isWhole)
    }

    @Test
    fun `converts to integers and doubles`() {
        assertEquals(12, "12.99".toDecimal().toInt())
        assertEquals(-12L, "-12.99".toDecimal().toLong())
        assertEquals(2.5, "2.5".toDecimal().toDouble())
    }
}
