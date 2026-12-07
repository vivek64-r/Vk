package com.example.data.model

import androidx.annotation.Keep
import org.json.JSONArray
import org.json.JSONObject

enum class LiveHomeCardAction(val label: String) {
    TASKS("Open Tasks"),
    FEED("Open Feed"),
    CHAT("Open Chat"),
    WALLET("Open Wallet"),
    SUPPORT("Open Support"),
    URL("Open HTTPS Link");

    companion object {
        fun fromRaw(raw: String?): LiveHomeCardAction =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: TASKS
    }
}

enum class LiveCardTheme(val label: String) {
    GOLD_VIP("VIP Gold"),
    ROYAL_BLUE("Royal Blue"),
    EMERALD("Emerald"),
    SUNSET("Sunset"),
    VIOLET("Violet");

    companion object {
        fun fromRaw(raw: String?): LiveCardTheme =
            entries.firstOrNull { it.name.equals(raw?.trim(), ignoreCase = true) } ?: GOLD_VIP
    }
}

@Keep
data class LiveHomeCard(
    val id: String = "",
    val title: String = "",
    val subtitle: String = "",
    val badgeText: String = "NEW",
    val ctaLabel: String = "Explore",
    val actionType: String = LiveHomeCardAction.TASKS.name,
    val actionTarget: String = "",
    val colorTheme: String = LiveCardTheme.GOLD_VIP.name,
    val active: Boolean = true
) {
    val actionEnum: LiveHomeCardAction get() = LiveHomeCardAction.fromRaw(actionType)
    val themeEnum: LiveCardTheme get() = LiveCardTheme.fromRaw(colorTheme)
}

@Keep
data class LiveFeatureFlags(
    val showOffersCarousel: Boolean = true,
    val showCustomSpotlight: Boolean = true,
    val showStoryRewardChart: Boolean = true,
    val showReferralPromo: Boolean = true,
    val enableLiveContentSync: Boolean = true
)

sealed interface LiveUpdateUiState {
    data object Idle : LiveUpdateUiState
    data class Syncing(
        val progress: Float,
        val activeStepIndex: Int,
        val completedSteps: Set<Int>,
        val statusMessage: String
    ) : LiveUpdateUiState
    data class Completed(
        val bundleVersion: Int,
        val summary: String
    ) : LiveUpdateUiState
    data class Error(
        val message: String
    ) : LiveUpdateUiState
}

sealed interface LiveUpdateDecision {
    data object None : LiveUpdateDecision
    data class ShowLiveBundleUpdate(
        val settings: AppSettings,
        val currentAppliedVersion: Int
    ) : LiveUpdateDecision
    data class ShowMajorApkUpdate(
        val settings: AppSettings
    ) : LiveUpdateDecision
}

object LiveUpdateConfigCodec {

    fun parseFeatureFlags(rawJson: String?): LiveFeatureFlags {
        val clean = rawJson?.trim().orEmpty()
        if (clean.isBlank() || clean == "{}") return LiveFeatureFlags()
        return runCatching {
            val obj = JSONObject(clean)
            LiveFeatureFlags(
                showOffersCarousel = obj.optBoolean("showOffersCarousel", true),
                showCustomSpotlight = obj.optBoolean("showCustomSpotlight", true),
                showStoryRewardChart = obj.optBoolean("showStoryRewardChart", true),
                showReferralPromo = obj.optBoolean("showReferralPromo", true),
                enableLiveContentSync = obj.optBoolean("enableLiveContentSync", true)
            )
        }.getOrElse { LiveFeatureFlags() }
    }

    fun encodeFeatureFlags(flags: LiveFeatureFlags): String = JSONObject().apply {
        put("showOffersCarousel", flags.showOffersCarousel)
        put("showCustomSpotlight", flags.showCustomSpotlight)
        put("showStoryRewardChart", flags.showStoryRewardChart)
        put("showReferralPromo", flags.showReferralPromo)
        put("enableLiveContentSync", flags.enableLiveContentSync)
    }.toString()

    fun parseHomeCards(rawJson: String?): List<LiveHomeCard> {
        val clean = rawJson?.trim().orEmpty()
        if (clean.isBlank() || clean == "[]") return emptyList()
        return runCatching {
            val arr = JSONArray(clean)
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.optJSONObject(i) ?: continue
                    val title = obj.optString("title", "").trim()
                    if (title.isBlank()) continue
                    add(
                        LiveHomeCard(
                            id = obj.optString("id", "card_$i").trim().ifBlank { "card_$i" },
                            title = title.take(90),
                            subtitle = obj.optString("subtitle", "").trim().take(220),
                            badgeText = obj.optString("badgeText", "LIVE").trim().take(24),
                            ctaLabel = obj.optString("ctaLabel", "Open").trim().take(28),
                            actionType = LiveHomeCardAction.fromRaw(obj.optString("actionType")).name,
                            actionTarget = obj.optString("actionTarget", "").trim().take(500),
                            colorTheme = LiveCardTheme.fromRaw(obj.optString("colorTheme")).name,
                            active = obj.optBoolean("active", true)
                        )
                    )
                }
            }.take(12)
        }.getOrElse { emptyList() }
    }

    fun encodeHomeCards(cards: List<LiveHomeCard>): String {
        val arr = JSONArray()
        cards.take(12).forEach { card ->
            arr.put(
                JSONObject().apply {
                    put("id", card.id.ifBlank { "card_${System.currentTimeMillis()}" })
                    put("title", card.title.trim().take(90))
                    put("subtitle", card.subtitle.trim().take(220))
                    put("badgeText", card.badgeText.trim().take(24))
                    put("ctaLabel", card.ctaLabel.trim().take(28))
                    put("actionType", card.actionEnum.name)
                    put("actionTarget", card.actionTarget.trim().take(500))
                    put("colorTheme", card.themeEnum.name)
                    put("active", card.active)
                }
            )
        }
        return arr.toString()
    }
}

object LiveUpdateEvaluator {

    fun validateLiveCard(card: LiveHomeCard): String? {
        if (card.title.trim().length < 2) {
            return "Card ka title kam se kam 2 letters ka hona chahiye."
        }
        if (card.actionEnum == LiveHomeCardAction.URL && !AppUpdateEvaluator.isValidHttpsUrl(card.actionTarget)) {
            return "URL action ke liye valid https:// link darj karein."
        }
        return null
    }

    fun evaluate(
        installedVersionCode: Int,
        appliedLiveBundleVersion: Int,
        settings: AppSettings,
        dismissedLiveBundleInSession: Int?,
        dismissedApkVersionInSession: Int?
    ): LiveUpdateDecision {
        val flags = settings.parsedLiveFeatureFlags
        val liveReady = settings.liveUpdateEnabled &&
            flags.enableLiveContentSync &&
            settings.liveBundleVersion > appliedLiveBundleVersion &&
            (dismissedLiveBundleInSession == null || dismissedLiveBundleInSession < settings.liveBundleVersion)

        if (liveReady) {
            return LiveUpdateDecision.ShowLiveBundleUpdate(
                settings = settings,
                currentAppliedVersion = appliedLiveBundleVersion
            )
        }

        val apkReady = AppUpdateEvaluator.shouldShowUpdatePopup(
            installedVersionCode = installedVersionCode,
            settings = settings,
            dismissedVersionCodeInSession = dismissedApkVersionInSession
        )
        if (apkReady) {
            return LiveUpdateDecision.ShowMajorApkUpdate(settings = settings)
        }

        return LiveUpdateDecision.None
    }
}
