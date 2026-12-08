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
    assertTrue(GeminiDirectRestClient.isConfigured("AQ.Ab8RN6TestFakeVertexExpressKey123456"))
    assertTrue(GeminiDirectRestClient.isVertexExpressKey("AQ.Ab8RN6TestFakeVertexExpressKey123456"))
    assertFalse(GeminiDirectRestClient.isVertexExpressKey("AIzaSyTestFakeKeyValue1234567890"))

    assertEquals(
      "https://generativelanguage.googleapis.com/v1beta/models/gemini-3.5-flash-lite:generateContent",
      GeminiDirectRestClient.buildEndpointUrl("gemini-3.5-flash-lite")
    )
    assertEquals(
      "https://aiplatform.googleapis.com/v1/publishers/google/models/gemini-2.5-flash:generateContent",
      GeminiDirectRestClient.buildEndpointUrl("gemini-2.5-flash", "AQ.Ab8RN6TestFakeVertexExpressKey123456")
    )
    assertEquals(
      listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-3.5-flash-lite", "gemini-2.5-flash", "gemini-2.5-flash-lite"),
      GeminiDirectRestClient.resolveCandidateModels("gemini-4-hydrogen", "AQ.Ab8RN6TestFakeVertexExpressKey123456")
    )
    assertFalse(
      GeminiDirectRestClient.resolveCandidateModels("gemini-4-hydrogen", "AIzaSyTestFakeKeyValue1234567890")
        .contains("gemini-2.0-flash")
    )

    val discovered = GeminiDirectRestClient.parseAndRankDiscoveredModels(
      """
      {
        "models": [
          { "name": "models/gemini-2.0-flash", "supportedGenerationMethods": ["generateContent"] },
          { "name": "models/text-embedding-004", "supportedGenerationMethods": ["embedContent"] },
          { "name": "models/gemini-2.5-flash", "supportedGenerationMethods": ["generateContent"] },
          { "name": "models/gemini-3.8-flash", "supportedGenerationMethods": ["generateContent"] },
          { "name": "models/gemini-4-hydrogen", "supportedGenerationMethods": ["generateContent"] }
        ]
      }
      """.trimIndent()
    )
    assertEquals(listOf("gemini-4-hydrogen", "gemini-3.8-flash", "gemini-2.5-flash"), discovered)

    GeminiDirectRestClient.updateRuntimeApiKey("AQ.Ab8RN6RuntimeAdminKeyValue123456789")
    assertEquals("AQ.Ab8RN6RuntimeAdminKeyValue123456789", GeminiDirectRestClient.resolvedApiKey())
    assertEquals("Admin Settings", GeminiDirectRestClient.activeKeySource())
    assertEquals("AQ.Ab8••••••••6789", GeminiDirectRestClient.maskKeyForDisplay("AQ.Ab8RN6RuntimeAdminKeyValue123456789"))
    GeminiDirectRestClient.updateRuntimeApiKey("")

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

    val fastReqJson = JSONObject(
      GeminiDirectRestClient.buildRequestBody(
        systemPrompt = "System",
        userPrompt = "Hi",
        temperature = 0.4f,
        maxOutputTokens = 1024,
        responseSchema = schema,
        thinkingLevel = null,
        thinkingBudget = 0
      )
    )
    assertEquals(
      0,
      fastReqJson.getJSONObject("generationConfig").getJSONObject("thinkingConfig").getInt("thinkingBudget")
    )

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

  @Test
  fun `hybrid live update evaluator and json codec enforce priority dismissal and validation`() {
    val flags = com.example.data.model.LiveFeatureFlags(
      showOffersCarousel = true,
      showCustomSpotlight = false,
      showStoryRewardChart = false,
      showReferralPromo = true,
      enableLiveContentSync = true
    )
    val encodedFlags = com.example.data.model.LiveUpdateConfigCodec.encodeFeatureFlags(flags)
    val decodedFlags = com.example.data.model.LiveUpdateConfigCodec.parseFeatureFlags(encodedFlags)
    assertEquals(flags, decodedFlags)

    val cards = listOf(
      com.example.data.model.LiveHomeCard(
        id = "c1",
        title = "Diwali Bonus Offer",
        subtitle = "Extra ₹50 on every verified reel today!",
        badgeText = "HOT OFFER",
        ctaLabel = "Open Tasks",
        actionType = com.example.data.model.LiveHomeCardAction.TASKS.name,
        colorTheme = com.example.data.model.LiveCardTheme.GOLD_VIP.name,
        active = true
      ),
      com.example.data.model.LiveHomeCard(
        id = "c2",
        title = "Official Guide",
        actionType = com.example.data.model.LiveHomeCardAction.URL.name,
        actionTarget = "https://yteem.app/guide",
        active = true
      )
    )
    val decodedCards = com.example.data.model.LiveUpdateConfigCodec.parseHomeCards(
      com.example.data.model.LiveUpdateConfigCodec.encodeHomeCards(cards)
    )
    assertEquals(2, decodedCards.size)
    assertEquals("Diwali Bonus Offer", decodedCards.first().title)

    // Invalid URL card is rejected; valid HTTPS card passes
    assertNotNull(
      com.example.data.model.LiveUpdateEvaluator.validateLiveCard(
        cards[1].copy(actionTarget = "http://insecure.example.com")
      )
    )
    assertEquals(null, com.example.data.model.LiveUpdateEvaluator.validateLiveCard(cards[1]))

    val settings = com.example.data.model.AppSettings(
      liveBundleVersion = 3,
      liveUpdateEnabled = true,
      liveFeatureFlagsJson = encodedFlags,
      updateEnabled = true,
      latestVersionCode = 5,
      latestVersionName = "5.0",
      updateDownloadUrl = "https://releases.yteem.app/v5.apk"
    )

    // 1. Live In-App Bundle takes priority over Major APK without overlapping popups
    val d1 = com.example.data.model.LiveUpdateEvaluator.evaluate(
      installedVersionCode = 2,
      appliedLiveBundleVersion = 2,
      settings = settings,
      dismissedLiveBundleInSession = null,
      dismissedApkVersionInSession = null
    )
    assertTrue(d1 is com.example.data.model.LiveUpdateDecision.ShowLiveBundleUpdate)

    // 2. Once Live Bundle is applied (v3 == v3), Major APK popup cleanly triggers next
    val d2 = com.example.data.model.LiveUpdateEvaluator.evaluate(
      installedVersionCode = 2,
      appliedLiveBundleVersion = 3,
      settings = settings,
      dismissedLiveBundleInSession = null,
      dismissedApkVersionInSession = null
    )
    assertTrue(d2 is com.example.data.model.LiveUpdateDecision.ShowMajorApkUpdate)

    // 3. Dismissing Live v3 suppresses v3, but Admin bumping to v4 re-triggers immediately
    val d3 = com.example.data.model.LiveUpdateEvaluator.evaluate(
      installedVersionCode = 5,
      appliedLiveBundleVersion = 2,
      settings = settings,
      dismissedLiveBundleInSession = 3,
      dismissedApkVersionInSession = null
    )
    assertTrue(d3 is com.example.data.model.LiveUpdateDecision.None)

    val d4 = com.example.data.model.LiveUpdateEvaluator.evaluate(
      installedVersionCode = 5,
      appliedLiveBundleVersion = 2,
      settings = settings.copy(liveBundleVersion = 4),
      dismissedLiveBundleInSession = 3,
      dismissedApkVersionInSession = null
    )
    assertTrue(d4 is com.example.data.model.LiveUpdateDecision.ShowLiveBundleUpdate)
  }
}
