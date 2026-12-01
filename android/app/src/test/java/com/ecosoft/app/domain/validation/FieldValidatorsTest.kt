package com.ecosoft.app.domain.validation

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FieldValidatorsTest {

    @Test
    fun `email validation`() {
        assertNull(FieldValidators.validateEmail("ana@example.com"))
        assertNotNull(FieldValidators.validateEmail(""))
        assertNotNull(FieldValidators.validateEmail("sin-arroba"))
        assertNotNull(FieldValidators.validateEmail("a@b"))
    }

    @Test
    fun `password policy mirrors the server`() {
        assertNull(FieldValidators.validatePassword("unaClaveLarga1"))
        assertNotNull(FieldValidators.validatePassword("corta1a")) // <10
        assertNotNull(FieldValidators.validatePassword("sololetraslargas")) // no digit
        assertNotNull(FieldValidators.validatePassword("1234567890")) // no letter
        assertNotNull(FieldValidators.validatePassword("x".repeat(129) + "1")) // >128
    }

    @Test
    fun `display name bounds`() {
        assertNull(FieldValidators.validateDisplayName("Ana"))
        assertNotNull(FieldValidators.validateDisplayName("A"))
        assertNotNull(FieldValidators.validateDisplayName(" ".repeat(81)))
    }

    @Test
    fun `confirmation check`() {
        assertNull(FieldValidators.validateConfirmation("abc1", "abc1"))
        assertNotNull(FieldValidators.validateConfirmation("abc1", "abc2"))
    }

    @Test
    fun `checklist drives the live register feedback`() {
        val all = FieldValidators.passwordChecklist("unaClaveLarga1")
        assertTrue(all.allMet)
        val none = FieldValidators.passwordChecklist("")
        assertFalse(none.allMet)
        assertEquals(false, none.hasDigit)
        val partial = FieldValidators.passwordChecklist("abcdefghij")
        assertTrue(partial.longEnough)
        assertTrue(partial.hasLetter)
        assertFalse(partial.hasDigit)
    }
}
