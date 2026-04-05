package io.r2h.engine.security

import android.content.Context
import android.content.pm.PackageManager
import io.mockk.every
import io.mockk.mockk
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/**
 * Unit tests for [CallerValidator].
 *
 * Validates the caller resolution logic without a real Android runtime.
 * [android.os.Process.myUid] is not mockable on JVM, so only the UID-resolution
 * paths are exercised here. The self-call path is verified by integration tests.
 */
class CallerValidatorTest {

    private lateinit var packageManager: PackageManager
    private lateinit var context: Context
    private lateinit var validator: CallerValidator

    @Before
    fun setUp() {
        packageManager = mockk()
        context = mockk()
        every { context.packageManager } returns packageManager
        validator = CallerValidator(context)
    }

    @Test
    fun `validate returns Allowed when uid resolves to a known package`() {
        every { packageManager.getPackagesForUid(1234) } returns arrayOf("io.r2h.magician")
        val result = validator.validate(1234)
        assertTrue(result is ValidationResult.Allowed)
    }

    @Test
    fun `validate returns Denied when uid does not resolve to any package`() {
        every { packageManager.getPackagesForUid(9999) } returns null
        val result = validator.validate(9999)
        assertTrue(result is ValidationResult.Denied)
        assertFalse((result as ValidationResult.Denied).reason.isEmpty())
    }

    @Test
    fun `validate returns Denied when PackageManager throws`() {
        every { packageManager.getPackagesForUid(any()) } throws SecurityException("denied")
        val result = validator.validate(5555)
        assertTrue(result is ValidationResult.Denied)
    }

    @Test
    fun `validate returns Denied when package list is empty`() {
        every { packageManager.getPackagesForUid(any()) } returns emptyArray()
        val result = validator.validate(1111)
        assertTrue(result is ValidationResult.Denied)
    }
}
