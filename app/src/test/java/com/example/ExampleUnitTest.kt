package com.example

import com.example.data.model.AppTimestamp
import com.example.data.model.CreatorLevel
import com.example.data.model.CreatorLevelCalculator
import com.example.data.model.InstagramStoryRewardChart
import com.example.data.model.TaskLinkValidator
import com.example.data.model.TaskPlatform
import com.example.data.repository.PasswordCryptoHelper
import com.example.data.repository.SupabaseRestClient
import com.example.data.repository.SupabaseStorageHelper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class ExampleUnitTest {

  @Test
  fun identifierNormalizationAndPhoneMatchingWork() {
    assertTrue(PasswordCryptoHelper.identifiersMatch("vivek", "VIVEK"))
    assertTrue(PasswordCryptoHelper.identifiersMatch("98765 43210", "9876543210"))
    assertFalse(PasswordCryptoHelper.identifiersMatch("vivek", "otheruser"))
    assertEquals("9876543210", PasswordCryptoHelper.normalizePhone("98765-43210"))
  }

  @Test
  fun appTimestampParsesPostgresIsoTimestampsAndFormatsUtc() {
    val withMicros = AppTimestamp.parseIso("2026-12-05T07:15:02.123456+00:00")
    val withZulu = AppTimestamp.parseIso("2026-12-05T07:15:02Z")
    assertNotNull(withMicros)
    assertNotNull(withZulu)
    assertEquals(withZulu!!.seconds, withMicros!!.seconds)
    assertEquals("2026-12-05T07:15:02Z", withZulu.toIsoString())
    assertNull(AppTimestamp.parseIso(null))
    assertNull(AppTimestamp.parseIso("  "))
  }

  @Test
  fun supabaseRestUrlAndErrorParsing() {
    val url = SupabaseRestClient.buildRestUrl(
      baseUrl = "https://demo.supabase.co/",
      path = "yteem_posts",
      queryParams = listOf("order" to "pinned.desc,created_at.desc", "limit" to "50")
    )
    assertEquals(
      "https://demo.supabase.co/rest/v1/yteem_posts?order=pinned.desc%2Ccreated_at.desc&limit=50",
      url
    )

    val rpcMsg = SupabaseRestClient.extractPostgrestError(
      httpCode = 400,
      rawBody = """{"code":"P0001","message":"Invalid username/mobile number or password."}"""
    )
    assertEquals("Invalid username/mobile number or password.", rpcMsg)

    val missingTableMsg = SupabaseRestClient.extractPostgrestError(
      httpCode = 404,
      rawBody = """{"code":"PGRST205","message":"Could not find the table"}"""
    )
    assertTrue(missingTableMsg.contains("supabase_setup.sql"))
  }

  @Test
  fun supabaseStorageConfigAndUrlFormatting() {
    assertFalse(
      SupabaseStorageHelper.isConfigured(
        url = "SUPABASE_URL_PLACEHOLDER",
        anonKey = "SUPABASE_ANON_KEY_PLACEHOLDER"
      )
    )
    assertFalse(
      SupabaseStorageHelper.isConfigured(
        url = "https://YOUR_PROJECT.supabase.co",
        anonKey = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.testtoken"
      )
    )
    assertTrue(
      SupabaseStorageHelper.isConfigured(
        url = "https://abcdefghijklmno.supabase.co/",
        anonKey = "eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.validpayload.validsig"
      )
    )
    assertTrue(
      SupabaseStorageHelper.isConfigured(
        url = "https://abcdefghijklmno.supabase.co",
        anonKey = "sb_publishable_examplekey_1234567890abcd"
      )
    )
    assertTrue(
      SupabaseStorageHelper.isJwtKey("eyJhbGciOiJIUzI1NiIsInR5cCI6IkpXVCJ9.validpayload.validsig")
    )
    assertFalse(
      SupabaseStorageHelper.isJwtKey("sb_publishable_examplekey_1234567890abcd")
    )
    assertEquals("yteem-media", SupabaseStorageHelper.resolvedBucket("  "))
    assertEquals(
      "https://demo.supabase.co/storage/v1/object/yteem-media/posts/u1/img.jpg",
      SupabaseStorageHelper.buildUploadEndpoint(
        baseUrl = "https://demo.supabase.co/",
        bucket = "yteem-media",
        objectPath = "/posts/u1/img.jpg"
      )
    )
    assertEquals(
      "https://demo.supabase.co/storage/v1/object/public/yteem-media/posts/u1/img.jpg",
      SupabaseStorageHelper.buildPublicObjectUrl(
        baseUrl = "https://demo.supabase.co/",
        bucket = "yteem-media",
        objectPath = "posts/u1/img.jpg"
      )
    )
  }

  @Test
  fun instagramStoryRewardChartMatchesAllEightTiers() {
    assertEquals(15L, InstagramStoryRewardChart.rewardForFollowers(0))
    assertEquals(15L, InstagramStoryRewardChart.rewardForFollowers(500))
    assertEquals(25L, InstagramStoryRewardChart.rewardForFollowers(501))
    assertEquals(25L, InstagramStoryRewardChart.rewardForFollowers(1_000))
    assertEquals(100L, InstagramStoryRewardChart.rewardForFollowers(1_001))
    assertEquals(100L, InstagramStoryRewardChart.rewardForFollowers(5_000))
    assertEquals(500L, InstagramStoryRewardChart.rewardForFollowers(5_001))
    assertEquals(500L, InstagramStoryRewardChart.rewardForFollowers(10_000))
    assertEquals(1_000L, InstagramStoryRewardChart.rewardForFollowers(10_001))
    assertEquals(1_000L, InstagramStoryRewardChart.rewardForFollowers(50_000))
    assertEquals(10_000L, InstagramStoryRewardChart.rewardForFollowers(50_001))
    assertEquals(10_000L, InstagramStoryRewardChart.rewardForFollowers(100_000))
    assertEquals(35_000L, InstagramStoryRewardChart.rewardForFollowers(100_001))
    assertEquals(35_000L, InstagramStoryRewardChart.rewardForFollowers(500_000))
    assertEquals(50_000L, InstagramStoryRewardChart.rewardForFollowers(500_001))
    assertEquals(50_000L, InstagramStoryRewardChart.rewardForFollowers(1_000_000))
  }

  @Test
  fun taskLinkValidatorNormalizesDuplicatesAndValidatesPlatforms() {
    val a = TaskLinkValidator.normalizeLink("https://www.Instagram.com/reel/AbC123/?igsh=xyz")
    val b = TaskLinkValidator.normalizeLink("http://instagram.com/reel/AbC123/")
    assertEquals(a, b)
    assertNull(TaskLinkValidator.validatePlatformLink(TaskPlatform.YOUTUBE, "https://youtu.be/dQw4w9WgXcQ"))
    assertNotNull(TaskLinkValidator.validatePlatformLink(TaskPlatform.YOUTUBE, "https://instagram.com/reel/123"))
    assertNull(TaskLinkValidator.validatePlatformLink(TaskPlatform.INSTAGRAM, "https://www.instagram.com/stories/user/123"))
    assertNull(TaskLinkValidator.validatePlatformLink(TaskPlatform.FACEBOOK, "https://fb.watch/abc123/"))
    assertNotNull(TaskLinkValidator.validatePlatformLink(TaskPlatform.FACEBOOK, "https://youtube.com/watch?v=abc"))
  }

  @Test
  fun creatorLevelCalculatorEvaluatesAllFourTiers() {
    assertEquals(CreatorLevel.BRONZE, CreatorLevelCalculator.evaluate(0, 0).level)
    assertEquals(CreatorLevel.SILVER, CreatorLevelCalculator.evaluate(5, 500).level)
    assertEquals(CreatorLevel.GOLD, CreatorLevelCalculator.evaluate(15, 5_000).level)
    assertEquals(CreatorLevel.PLATINUM, CreatorLevelCalculator.evaluate(40, 25_000).level)
  }
}
