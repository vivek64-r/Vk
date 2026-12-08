package com.example

import com.example.data.model.AiMode
import com.example.data.model.AppTimestamp
import com.example.data.model.BossMeetingScheduler
import com.example.data.model.BossRequestStatus
import com.example.data.model.BossRequestType
import com.example.data.model.CLAIM_COUNTDOWN_MS
import com.example.data.model.Conversation
import com.example.data.model.CreatorLevel
import com.example.data.model.CreatorLevelCalculator
import com.example.data.model.InstagramStoryRewardChart
import com.example.data.model.PayoutDetailsValidator
import com.example.data.model.PayoutMethod
import com.example.data.model.TaskLinkValidator
import com.example.data.model.TaskPlatform
import com.example.data.model.TaskSubmission
import com.example.data.model.WithdrawalRequest
import com.example.data.model.formatCountdownHms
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

  @Test
  fun fiveHourClaimCountdownAndUnlockCalculation() {
    assertEquals("05:00:00", formatCountdownHms(CLAIM_COUNTDOWN_MS))
    assertEquals("04:59:59", formatCountdownHms(CLAIM_COUNTDOWN_MS - 1000L))
    assertEquals("00:00:00", formatCountdownHms(0L))
    assertEquals("00:00:00", formatCountdownHms(-5000L))

    val created = AppTimestamp(seconds = 1_765_000_000L, nanoseconds = 0)
    val explicitUnlock = AppTimestamp(seconds = 1_765_018_000L, nanoseconds = 0)
    val subWithExplicit = TaskSubmission(createdAt = created, claimUnlockAt = explicitUnlock)
    assertEquals(1_765_018_000_000L, subWithExplicit.effectiveClaimUnlockMillis())

    val subWithFallback = TaskSubmission(createdAt = created, claimUnlockAt = null)
    assertEquals(1_765_000_000_000L + CLAIM_COUNTDOWN_MS, subWithFallback.effectiveClaimUnlockMillis())
  }

  @Test
  fun payoutDetailsValidationAndSummariesWork() {
    assertNull(PayoutDetailsValidator.validateUpiId("rahul.verma@okaxis"))
    assertNotNull(PayoutDetailsValidator.validateUpiId(""))
    assertNotNull(PayoutDetailsValidator.validateUpiId("rahulwithoutat"))

    assertNull(PayoutDetailsValidator.validateBankAccount("Rahul Kumar", "123456789012", "SBIN0001234"))
    assertNotNull(PayoutDetailsValidator.validateBankAccount("", "123456789012", "SBIN0001234"))
    assertNotNull(PayoutDetailsValidator.validateBankAccount("Rahul Kumar", "12345", "SBIN0001234"))
    assertNotNull(PayoutDetailsValidator.validateBankAccount("Rahul Kumar", "123456789012", "SBIN1001234"))
    assertEquals("SBIN0001234", PayoutDetailsValidator.normalizeIfscCode("sbin 0001234"))

    val upiWd = WithdrawalRequest(payoutMethod = PayoutMethod.UPI.name, upiId = "rahul@upi")
    assertEquals("UPI · rahul@upi", upiWd.userPayoutSummary())
    assertEquals("UPI: rahul@upi", upiWd.adminPayoutDetails())

    val bankWd = WithdrawalRequest(
      payoutMethod = PayoutMethod.BANK.name,
      bankAccountHolder = "Rahul Kumar",
      bankAccountNumber = "123456789012",
      bankIfscCode = "SBIN0001234"
    )
    assertEquals("Bank · ••••9012 · SBIN0001234", bankWd.userPayoutSummary())
    assertEquals("Bank: Rahul Kumar · A/C 123456789012 · IFSC SBIN0001234", bankWd.adminPayoutDetails())
  }

  @Test
  fun bossMeetingSchedulerGeneratesIstWindowAndBlocksConflicts() {
    // 2026-12-10 08:00 AM IST -> 02:30 UTC
    val morningIstMs = AppTimestamp.parseIso("2026-12-10T02:30:00Z")!!.toDate().time
    val allSlots = BossMeetingScheduler.generateAvailableSlotsForDate(
      dateIsoIst = "2026-12-10",
      startTimeHm = "10:10",
      endTimeHm = "16:00",
      durationMins = 15,
      bufferMins = 5,
      bookedRangesMillis = emptyList(),
      nowMillis = morningIstMs
    )
    // 10:10 to 16:00 = 350 mins; step = 20m, duration = 15m -> 17 slots (10:10..15:30 -> 15:45) + 15:50..16:05 exceeds 16:00 -> 17 slots
    assertEquals(17, allSlots.size)
    assertEquals("10:10 AM – 10:25 AM", allSlots.first().displayLabel)
    assertEquals("03:30 PM – 03:45 PM", allSlots.last().displayLabel)

    // Booking the first slot removes it from available list (zero double-booking!)
    val booked = allSlots.first()
    val remaining = BossMeetingScheduler.generateAvailableSlotsForDate(
      dateIsoIst = "2026-12-10",
      startTimeHm = "10:10",
      endTimeHm = "16:00",
      durationMins = 15,
      bufferMins = 5,
      bookedRangesMillis = listOf(booked.startMillis to booked.endMillis),
      nowMillis = morningIstMs
    )
    assertEquals(16, remaining.size)
    assertFalse(remaining.any { it.startIso == booked.startIso })
    assertEquals("10:30 AM – 10:45 AM", remaining.first().displayLabel)
  }

  @Test
  fun aiReplyCommitGuardRespectsToggleTakeoverAndNonce() {
    val activeConv = Conversation(
      memberUid = "u1",
      aiEnabled = true,
      aiMode = AiMode.AUTOMATIC.value,
      aiGenerationNonce = 5L
    )
    assertTrue(BossMeetingScheduler.canCommitAiReply(activeConv, expectedNonce = 5L))
    // Stale nonce (e.g. admin toggled or user sent newer message mid-generation) must be rejected
    assertFalse(BossMeetingScheduler.canCommitAiReply(activeConv, expectedNonce = 4L))
    // AI Disabled must be rejected immediately
    assertFalse(BossMeetingScheduler.canCommitAiReply(activeConv.copy(aiEnabled = false), expectedNonce = 5L))
    // Manual takeover must be rejected immediately
    assertFalse(BossMeetingScheduler.canCommitAiReply(activeConv.copy(aiMode = AiMode.HUMAN.value), expectedNonce = 5L))
    assertFalse(BossMeetingScheduler.canCommitAiReply(null, expectedNonce = 5L))
  }

  @Test
  fun bossRequestStatusLabelsAndTerminalChecksWork() {
    assertEquals("Meeting Confirmed", BossRequestStatus.CONFIRMED.displayFor(BossRequestType.MEETING))
    assertEquals("Call Accepted", BossRequestStatus.ACCEPTED.displayFor(BossRequestType.VOICE_CALL))
    assertEquals("Waiting for Boss", BossRequestStatus.WAITING_FOR_BOSS.displayFor(BossRequestType.DIRECT_CHAT))
    assertEquals("New", BossRequestStatus.PENDING.displayFor(BossRequestType.SUGGESTION))
    assertTrue(BossRequestStatus.RESOLVED.isTerminal)
    assertTrue(BossRequestStatus.COMPLETED.isTerminal)
    assertFalse(BossRequestStatus.WAITING_FOR_BOSS.isTerminal)
  }

  @Test
  fun adminRbacPolicyEnforcesRolePermissionsStrictly() {
    val superAdmin = com.example.data.model.UserProfile(
      uid = "a1", role = "ADMIN", adminRole = "SUPER_ADMIN"
    )
    val supportAdmin = com.example.data.model.UserProfile(
      uid = "a2", role = "ADMIN", adminRole = "SUPPORT_ADMIN"
    )
    val paymentAdmin = com.example.data.model.UserProfile(
      uid = "a3", role = "ADMIN", adminRole = "PAYMENT_ADMIN"
    )
    val regularMember = com.example.data.model.UserProfile(
      uid = "m1", role = "MEMBER", adminRole = "SUPER_ADMIN"
    )

    assertTrue(com.example.data.model.AdminRbacPolicy.hasPermission(superAdmin, com.example.data.model.AdminPermission.MANAGE_ADMIN_ROLES))
    assertTrue(com.example.data.model.AdminRbacPolicy.hasPermission(superAdmin, com.example.data.model.AdminPermission.VIEW_FINANCE))

    assertTrue(com.example.data.model.AdminRbacPolicy.hasPermission(supportAdmin, com.example.data.model.AdminPermission.VIEW_COMMUNICATION))
    assertFalse(com.example.data.model.AdminRbacPolicy.hasPermission(supportAdmin, com.example.data.model.AdminPermission.VIEW_FINANCE))
    assertFalse(com.example.data.model.AdminRbacPolicy.hasPermission(supportAdmin, com.example.data.model.AdminPermission.MANAGE_ADMIN_ROLES))

    assertTrue(com.example.data.model.AdminRbacPolicy.hasPermission(paymentAdmin, com.example.data.model.AdminPermission.MANAGE_FINANCE))
    assertFalse(com.example.data.model.AdminRbacPolicy.hasPermission(paymentAdmin, com.example.data.model.AdminPermission.MANAGE_TASKS))

    // Non-admin user must never receive admin permissions regardless of adminRole field
    assertFalse(com.example.data.model.AdminRbacPolicy.hasPermission(regularMember, com.example.data.model.AdminPermission.VIEW_DASHBOARD))
  }

  @Test
  fun dailyReportEngineComputesRealAnalyticsDeltasAndCsvEscaping() {
    val now = AppTimestamp.parseIso("2026-12-06T12:00:00Z")!!.toDate().time
    val start = now - 3_600_000L * 6
    val end = now + 3_600_000L * 6
    val inWindow = AppTimestamp(seconds = now / 1000L)
    val oldTs = AppTimestamp(seconds = (now - 86_400_000L * 10) / 1000L)

    val users = listOf(
      com.example.data.model.UserProfile(uid = "u1", fullName = "Asha", role = "MEMBER", status = "ACTIVE", joinedAt = inWindow, lastActiveAt = inWindow),
      com.example.data.model.UserProfile(uid = "u2", fullName = "Ravi", role = "MEMBER", status = "ACTIVE", joinedAt = oldTs, lastActiveAt = inWindow)
    )
    val submissions = listOf(
      TaskSubmission(id = "s1", creatorUid = "u1", platform = "INSTAGRAM", category = "STORY_TASK", status = "APPROVED", calculatedReward = 100L, createdAt = inWindow),
      TaskSubmission(id = "s2", creatorUid = "u2", platform = "YOUTUBE", category = "VIDEO_TASK", status = "PENDING", calculatedReward = 500L, createdAt = inWindow)
    )
    val transactions = listOf(
      com.example.data.model.WalletTransaction(id = "t1", memberUid = "u1", direction = "CREDIT", amount = 100L, createdAt = inWindow)
    )
    val withdrawals = listOf(
      WithdrawalRequest(id = "w1", memberUid = "u1", amount = 100L, status = "PENDING", createdAt = inWindow)
    )
    val bossRequests = listOf(
      com.example.data.model.BossRequest(id = "b1", memberUid = "u1", requestType = "COMPLAINT", status = "PENDING", createdAt = inWindow)
    )
    val conversations = listOf(
      Conversation(memberUid = "u1", updatedAt = inWindow, handoffStatus = "requested")
    )

    val report = com.example.data.model.DailyReportEngine.computeReport(
      periodLabel = "Today, \"Live\"",
      startMillis = start,
      endMillis = end,
      users = users,
      submissions = submissions,
      transactions = transactions,
      withdrawals = withdrawals,
      bossRequests = bossRequests,
      conversations = conversations,
      nowMillis = now
    )

    assertEquals(2, report.totalRegisteredUsers)
    assertEquals(1, report.newUsersInPeriod)
    assertEquals(2, report.totalSubmissionsInPeriod)
    assertEquals(1, report.approvedSubmissions)
    assertEquals(1, report.pendingSubmissions)
    assertEquals(100L, report.totalApprovedRewards)
    assertEquals(100L, report.totalWalletCredits)
    assertEquals(1, report.pendingWithdrawals)
    assertEquals(1, report.pendingComplaints)

    val csv = com.example.data.model.DailyReportEngine.toCsv(report)
    assertTrue(csv.contains("\"Today, \"\"Live\"\"\""))
    assertTrue(csv.contains("Finance,Approved Rewards (INR),100"))
  }

  @Test
  fun suspiciousScannerDetectsAdvisorySignalsWithoutAutoMutatingUsers() {
    val now = AppTimestamp(seconds = 1_765_000_000L)
    val users = listOf(
      com.example.data.model.UserProfile(uid = "u1", memberCode = "YT1001", status = "ACTIVE"),
      com.example.data.model.UserProfile(uid = "u2", memberCode = "YT1002", status = "ACTIVE")
    )
    val submissions = listOf(
      TaskSubmission(id = "s1", creatorUid = "u1", normalizedLink = "instagram.com/reel/dup1", status = "REJECTED", createdAt = now),
      TaskSubmission(id = "s2", creatorUid = "u2", normalizedLink = "instagram.com/reel/dup1", status = "PENDING", createdAt = now),
      TaskSubmission(id = "s3", creatorUid = "u1", normalizedLink = "instagram.com/reel/a", status = "REJECTED", createdAt = now),
      TaskSubmission(id = "s4", creatorUid = "u1", normalizedLink = "instagram.com/reel/b", status = "REJECTED", createdAt = now)
    )

    val signals = com.example.data.model.SuspiciousPatternScanner.scan(
      users = users,
      submissions = submissions,
      withdrawals = emptyList(),
      transactions = emptyList()
    )

    assertTrue(signals.any { it.signalType == "DUPLICATE_LINK" && it.severity == "HIGH" })
    assertTrue(signals.any { it.signalType == "REPEATED_REJECTIONS" && it.memberUid == "u1" })
    // Verify scanner never alters user statuses
    assertTrue(users.all { it.status == "ACTIVE" })
  }

  @Test
  fun autoFollowUpEvaluatorAndKnowledgeConflictDetectorWork() {
    val now = 1_765_100_000_000L
    val oldTs = AppTimestamp(seconds = (now - 30L * 3_600_000L) / 1000L)
    val pendingSub = TaskSubmission(id = "sub1", submissionCode = "SB1", creatorUid = "u1", campaignTitle = "Story", status = "PENDING", createdAt = oldTs)
    val approvedSub = TaskSubmission(id = "sub2", submissionCode = "SB2", creatorUid = "u1", campaignTitle = "Reel", status = "APPROVED", createdAt = oldTs)

    val candidates = com.example.data.model.AutoFollowUpEvaluator.evaluateCandidates(
      bossRequests = emptyList(),
      submissions = listOf(pendingSub, approvedSub),
      withdrawals = emptyList(),
      delayHours = 24,
      nowMillis = now
    )
    assertEquals(1, candidates.size)
    assertEquals("FU_TASK:sub1", candidates.first().dedupeKey)

    val resolvedIds = com.example.data.model.AutoFollowUpEvaluator.findResolvedFollowUpIds(
      existingFollowUps = listOf(
        com.example.data.model.AiFollowUp(id = "fu1", followupType = "TASK", refId = "sub2", status = "SCHEDULED"),
        com.example.data.model.AiFollowUp(id = "fu2", followupType = "TASK", refId = "sub1", status = "SCHEDULED")
      ),
      bossRequests = emptyList(),
      submissions = listOf(pendingSub, approvedSub),
      withdrawals = emptyList()
    )
    assertEquals(listOf("fu1"), resolvedIds)

    val existing = listOf(
      com.example.data.model.KnowledgeArticle(
        id = "k1",
        title = "Minimum Withdrawal Policy",
        category = "Rewards & Payouts",
        content = "Minimum withdrawal is ₹100.",
        status = "PUBLISHED"
      )
    )
    val warning = com.example.data.model.KnowledgeConflictDetector.detectConflict(
      candidateTitle = "Minimum Withdrawal Rule",
      candidateCategory = "Rewards & Payouts",
      candidateContent = "Minimum withdrawal is ₹250.",
      candidateId = "k2",
      existingArticles = existing
    )
    assertNotNull(warning)
    assertTrue(warning!!.contains("conflict", ignoreCase = true))
  }

  @Test
  fun appUpdateEvaluatorEnforcesVersionHttpsAndSessionDismissal() {
    val validUrl = "https://releases.yteem.app/yteem-v2.apk"
    assertTrue(com.example.data.model.AppUpdateEvaluator.isValidHttpsUrl(validUrl))
    assertFalse(com.example.data.model.AppUpdateEvaluator.isValidHttpsUrl("http://insecure.example.com/app.apk"))
    assertFalse(com.example.data.model.AppUpdateEvaluator.isValidHttpsUrl("javascript:alert(1)"))

    val activeUpdate = com.example.data.model.AppSettings(
      updateEnabled = true,
      latestVersionCode = 3,
      latestVersionName = "3.0",
      updateDownloadUrl = validUrl
    )

    // Shows for older installed build (v2 < v3)
    assertTrue(
      com.example.data.model.AppUpdateEvaluator.shouldShowUpdatePopup(
        installedVersionCode = 2,
        settings = activeUpdate,
        dismissedVersionCodeInSession = null
      )
    )
    // Suppressed after user taps Later for v3 in same session
    assertFalse(
      com.example.data.model.AppUpdateEvaluator.shouldShowUpdatePopup(
        installedVersionCode = 2,
        settings = activeUpdate,
        dismissedVersionCodeInSession = 3
      )
    )
    // Re-appears live if Admin publishes v4 during same session
    assertTrue(
      com.example.data.model.AppUpdateEvaluator.shouldShowUpdatePopup(
        installedVersionCode = 2,
        settings = activeUpdate.copy(latestVersionCode = 4, latestVersionName = "4.0"),
        dismissedVersionCodeInSession = 3
      )
    )
    // Never shows when already on latest version or toggle paused
    assertFalse(
      com.example.data.model.AppUpdateEvaluator.shouldShowUpdatePopup(
        installedVersionCode = 3,
        settings = activeUpdate,
        dismissedVersionCodeInSession = null
      )
    )
    assertFalse(
      com.example.data.model.AppUpdateEvaluator.shouldShowUpdatePopup(
        installedVersionCode = 2,
        settings = activeUpdate.copy(updateEnabled = false),
        dismissedVersionCodeInSession = null
      )
    )

    // Admin validation catches missing HTTPS link when live toggle is ON
    assertNotNull(
      com.example.data.model.AppUpdateEvaluator.validateAdminReleaseConfig(
        updateEnabled = true,
        versionCode = 3,
        versionName = "3.0",
        downloadUrl = "http://not-https.com/app.apk"
      )
    )
    assertNull(
      com.example.data.model.AppUpdateEvaluator.validateAdminReleaseConfig(
        updateEnabled = true,
        versionCode = 3,
        versionName = "3.0",
        downloadUrl = validUrl
      )
    )
  }

  @Test
  fun talkToBossFlowParsesTimeAndEnforcesTenToFourWindow() {
    val settings = com.example.data.model.AppSettings(
      bossMeetingStartTime = "10:10",
      bossMeetingEndTime = "16:00",
      bossMeetingDurationMins = 15,
      bossMeetingBufferMins = 5
    )
    val historyAskingTime = listOf(
      com.example.data.model.DirectMessage(id = "m1", senderRole = "MEMBER", text = "Talk to Boss"),
      com.example.data.model.DirectMessage(id = "m2", senderRole = "AI", text = "Haan dost! Kya aap hamare Boss se baat karna chahte hain?"),
      com.example.data.model.DirectMessage(id = "m3", senderRole = "MEMBER", text = "Haan"),
      com.example.data.model.DirectMessage(id = "m4", senderRole = "AI", text = "Badhiya dost! Aap kitne baje hamare Boss se baat karna chahte hain?")
    )

    // Morning 09:00 AM IST on 2026-12-10 -> 03:30 UTC
    val morningIstMs = AppTimestamp.parseIso("2026-12-10T03:30:00Z")!!.toDate().time

    // "2 baje" -> 14:00 IST -> INSIDE 10 AM - 4 PM -> books today 2026-12-10 at 14:00
    val twoPm = com.example.ai.TalkToBossFlowHelper.evaluateUserTime("2 baje", historyAskingTime, settings, morningIstMs)
    assertTrue(twoPm is com.example.ai.TalkToBossTimeDecision.InsideWindow)
    twoPm as com.example.ai.TalkToBossTimeDecision.InsideWindow
    assertEquals("2026-12-10", twoPm.bookingDateIsoIst)
    assertEquals("14:00", twoPm.bookingTime24h)
    assertFalse(twoPm.rolledToTomorrow)

    // "10 baje" -> inside 10 AM - 4 PM, aligns cleanly to server start 10:10
    val tenAm = com.example.ai.TalkToBossFlowHelper.evaluateUserTime("10 baje", historyAskingTime, settings, morningIstMs)
    assertTrue(tenAm is com.example.ai.TalkToBossTimeDecision.InsideWindow)
    tenAm as com.example.ai.TalkToBossTimeDecision.InsideWindow
    assertEquals("10:10", tenAm.bookingTime24h)

    // "4 baje" -> inside 10 AM - 4 PM, aligns to 15:45 so 15m meeting finishes at 16:00
    val fourPm = com.example.ai.TalkToBossFlowHelper.evaluateUserTime("4 baje", historyAskingTime, settings, morningIstMs)
    assertTrue(fourPm is com.example.ai.TalkToBossTimeDecision.InsideWindow)
    fourPm as com.example.ai.TalkToBossTimeDecision.InsideWindow
    assertEquals("15:45", fourPm.bookingTime24h)

    // "5 baje" -> OUTSIDE 10 AM - 4 PM (5:00 PM)
    val fivePm = com.example.ai.TalkToBossFlowHelper.evaluateUserTime("5 baje", historyAskingTime, settings, morningIstMs)
    assertTrue(fivePm is com.example.ai.TalkToBossTimeDecision.OutsideWindow)
    fivePm as com.example.ai.TalkToBossTimeDecision.OutsideWindow
    assertEquals("5:00 PM", fivePm.requestedTime.formatted12h())

    // "subah 9 baje" -> OUTSIDE 10 AM - 4 PM (9:00 AM)
    val nineAm = com.example.ai.TalkToBossFlowHelper.evaluateUserTime("subah 9 baje", historyAskingTime, settings, morningIstMs)
    assertTrue(nineAm is com.example.ai.TalkToBossTimeDecision.OutsideWindow)

    // "raat 8 baje" -> OUTSIDE 10 AM - 4 PM (8:00 PM)
    val eightPm = com.example.ai.TalkToBossFlowHelper.evaluateUserTime("raat 8 baje", historyAskingTime, settings, morningIstMs)
    assertTrue(eightPm is com.example.ai.TalkToBossTimeDecision.OutsideWindow)

    // Evening 06:00 PM IST on 2026-12-10 -> 12:30 UTC: "2 baje" automatically rolls to tomorrow 2026-12-11
    val eveningIstMs = AppTimestamp.parseIso("2026-12-10T12:30:00Z")!!.toDate().time
    val nextDayTwoPm = com.example.ai.TalkToBossFlowHelper.evaluateUserTime("2 baje", historyAskingTime, settings, eveningIstMs)
    assertTrue(nextDayTwoPm is com.example.ai.TalkToBossTimeDecision.InsideWindow)
    nextDayTwoPm as com.example.ai.TalkToBossTimeDecision.InsideWindow
    assertEquals("2026-12-11", nextDayTwoPm.bookingDateIsoIst)
    assertTrue(nextDayTwoPm.rolledToTomorrow)
  }
}
