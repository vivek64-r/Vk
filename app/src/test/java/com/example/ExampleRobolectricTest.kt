package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.repository.PasswordCryptoHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertEquals("yteem", appName)
  }

  @Test
  fun `password helper hashes and verifies passwords with random salt`() {
    val hash = PasswordCryptoHelper.hashPassword("123456Vk")
    assertTrue(PasswordCryptoHelper.verifyPassword("123456Vk", hash))
    assertFalse(PasswordCryptoHelper.verifyPassword("123456vk", hash))
    assertFalse(PasswordCryptoHelper.verifyPassword("wrongpass", hash))
  }
}
