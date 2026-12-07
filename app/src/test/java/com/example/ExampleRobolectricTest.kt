package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.ai.GeminiDirectRestClient
import com.example.ai.GeminiJsonSchema
import com.example.ai.configureAppCheck
import com.example.ai.ensureFirebaseInitialized
import com.example.data.repository.PasswordCryptoHelper
import com.google.firebase.FirebaseApp
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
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

  @Test
  fun `firebase default app initializes cleanly for AI services`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val app = ensureFirebaseInitialized(context)
    assertNotNull("Expected default FirebaseApp to be initialized", app)
    configureAppCheck(context, null)
    assertNotNull("FirebaseApp.getInstance() must succeed", FirebaseApp.getInstance())
  }

  @Test
  fun `gemini direct rest client validates keys builds schema payload and skips thought parts`() {
    assertFalse(GeminiDirectRestClient.isConfigured("GEMINI_API_KEY_PLACEHOLDER"))
    assertFalse(GeminiDirectRestClient.isConfigured("  "))
    assertFalse(GeminiDirectRestClient.isConfigured("short"))
    assertTrue(GeminiDirectRestClient.isConfigured("AIzaSyTestFakeKeyValue1234567890"))

    assertEquals(
      "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent",
      GeminiDirectRestClient.buildEndpointUrl("gemini-3.5-flash-lite")
    )

    val schema = GeminiJsonSchema.obj(
      properties = mapOf(
        "reply" to GeminiJsonSchema.string("Reply text"),
        "note" to GeminiJsonSchema.string("Optional note")
      ),
      optionalProperties = listOf("note")
    )
    val reqJson = JSONObject(
      GeminiDirectRestClient.buildRequestBody(
        systemPrompt = "System",
        userPrompt = "Hello",
        temperature = 0.4f,
        maxOutputTokens = 2048,
        responseSchema = schema,
        thinkingLevel = "MINIMAL"
      )
    )
    val genCfg = reqJson.getJSONObject("generationConfig")
    assertEquals("application/json", genCfg.getString("responseMimeType"))
    assertEquals("MINIMAL", genCfg.getJSONObject("thinkingConfig").getString("thinkingLevel"))
    assertEquals(1, genCfg.getJSONObject("responseSchema").getJSONArray("required").length())
    assertEquals("reply", genCfg.getJSONObject("responseSchema").getJSONArray("required").getString(0))

    val rawResponse = """
      {
        "candidates": [
          {
            "content": {
              "parts": [
                { "thought": true, "text": "internal thought should be skipped" },
                { "text": "{\"reply\":\"Aapka wallet balance ₹250 hai.\"}" }
              ]
            }
          }
        ]
      }
    """.trimIndent()
    assertEquals(
      """{"reply":"Aapka wallet balance ₹250 hai."}""",
      GeminiDirectRestClient.extractTextFromResponse(rawResponse)
    )

    val parsedErr = GeminiDirectRestClient.extractErrorMessage(
      403,
      """{"error":{"message":"API key not valid."}}"""
    )
    assertEquals("API key not valid.", parsedErr)
  }
}
