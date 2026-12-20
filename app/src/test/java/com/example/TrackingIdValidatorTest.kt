package com.example

import com.example.util.TrackingIdValidator
import com.example.util.ValidationError
import com.example.util.ValidationResult
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class TrackingIdValidatorTest {

    @Test
    fun `valid S10 IDs with whitespace and lowercase normalize and pass`() {
        val result = TrackingIdValidator.validate(TrackingIdValidator.normalize("  rr 123456789 bd "))
        assertTrue(result is ValidationResult.Valid)
        val valid = result as ValidationResult.Valid
        assertEquals("RR123456789BD", valid.normalizedId)
        assertEquals("RR", valid.servicePrefix)
        assertEquals("BD", valid.sendingCountryCode)
    }

    @Test
    fun `valid prefixes R L U C E pass`() {
        listOf("RA000000001BD", "LX987654321BD", "UA111222333BD", "CP555666777BD", "EE123123123BD")
            .forEach { id ->
                assertTrue("Expected $id to be valid", TrackingIdValidator.validate(id) is ValidationResult.Valid)
            }
    }

    @Test
    fun `empty input returns EMPTY error`() {
        val result = TrackingIdValidator.validate("   ")
        assertEquals(ValidationResult.Invalid(ValidationError.EMPTY), result)
    }

    @Test
    fun `short or long ID returns WRONG_LENGTH error`() {
        assertEquals(
            ValidationResult.Invalid(ValidationError.WRONG_LENGTH),
            TrackingIdValidator.validate("RR12345678BD")
        )
        assertEquals(
            ValidationResult.Invalid(ValidationError.WRONG_LENGTH),
            TrackingIdValidator.validate("RR1234567890BD")
        )
    }

    @Test
    fun `digits in prefix return INVALID_PREFIX_LETTERS`() {
        assertEquals(
            ValidationResult.Invalid(ValidationError.INVALID_PREFIX_LETTERS),
            TrackingIdValidator.validate("R1123456789BD")
        )
    }

    @Test
    fun `letters in middle 9 chars return INVALID_MIDDLE_DIGITS`() {
        assertEquals(
            ValidationResult.Invalid(ValidationError.INVALID_MIDDLE_DIGITS),
            TrackingIdValidator.validate("RR1234A6789BD")
        )
    }

    @Test
    fun `digits in suffix return INVALID_COUNTRY_SUFFIX`() {
        assertEquals(
            ValidationResult.Invalid(ValidationError.INVALID_COUNTRY_SUFFIX),
            TrackingIdValidator.validate("RR123456789B1")
        )
    }
}
