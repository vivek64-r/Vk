package com.example.ui.components

import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.model.AppSettings
import com.example.data.model.AppUpdateEvaluator
import com.example.data.model.LiveCardTheme
import com.example.data.model.LiveHomeCard
import com.example.data.model.LiveHomeCardAction
import com.example.ui.theme.BluePrimary
import com.example.ui.theme.VipEmerald
import com.example.ui.theme.VipGoldBright
import com.example.ui.theme.VipObsidian
import com.example.ui.theme.VipObsidianMid

/**
 * Renders server-driven Live Offers, Promo Banners, and Custom Spotlight Cards published from
 * Admin's Live Update Studio. Updates immediately inside the app without an APK reinstall.
 */
@Composable
fun LiveDynamicContentSection(
    settings: AppSettings,
    onNavigateToTab: (Int) -> Unit,
    onOpenSupport: () -> Unit,
    onShowToast: (String) -> Unit
) {
    val flags = remember(settings.liveFeatureFlagsJson) { settings.parsedLiveFeatureFlags }
    val activeCards = remember(settings.liveHomeCardsJson) {
        settings.parsedLiveHomeCards.filter { it.active }
    }

    if ((!flags.showOffersCarousel && !flags.showCustomSpotlight) || activeCards.isEmpty()) {
        return
    }

    val context = LocalContext.current
    val handleCardAction: (LiveHomeCard) -> Unit = { card ->
        when (card.actionEnum) {
            LiveHomeCardAction.TASKS -> onNavigateToTab(0)
            LiveHomeCardAction.FEED -> onNavigateToTab(1)
            LiveHomeCardAction.CHAT -> onNavigateToTab(2)
            LiveHomeCardAction.WALLET -> onNavigateToTab(3)
            LiveHomeCardAction.SUPPORT -> onOpenSupport()
            LiveHomeCardAction.URL -> {
                val url = card.actionTarget.trim()
                if (AppUpdateEvaluator.isValidHttpsUrl(url)) {
                    val intent = Intent(Intent.ACTION_VIEW, Uri.parse(url)).apply {
                        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    }
                    val ok = runCatching { context.startActivity(intent); true }.getOrDefault(false)
                    if (!ok) onShowToast("Link open nahi ho saka.")
                } else {
                    onShowToast("Valid https:// link abhi set nahi hai.")
                }
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("live_dynamic_offers_section"),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.Bolt,
                    contentDescription = null,
                    tint = VipGoldBright,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "Live Offers & Highlights",
                    style = MaterialTheme.typography.titleSmall,
                    fontWeight = FontWeight.ExtraBold
                )
            }
            Surface(
                shape = RoundedCornerShape(99.dp),
                color = VipEmerald.copy(alpha = 0.14f)
            ) {
                Text(
                    text = "Live v${settings.liveBundleVersion}",
                    style = MaterialTheme.typography.labelSmall,
                    fontWeight = FontWeight.Bold,
                    color = VipEmerald,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                )
            }
        }

        if (activeCards.size == 1 || !flags.showOffersCarousel) {
            LivePromoSpotlightCard(
                card = activeCards.first(),
                onActionClick = { handleCardAction(activeCards.first()) },
                modifier = Modifier.fillMaxWidth()
            )
        } else {
            LazyRow(
                horizontalArrangement = Arrangement.spacedBy(10.dp),
                contentPadding = PaddingValues(end = 6.dp)
            ) {
                items(activeCards, key = { it.id }) { card ->
                    LivePromoSpotlightCard(
                        card = card,
                        onActionClick = { handleCardAction(card) },
                        modifier = Modifier.width(284.dp)
                    )
                }
            }
        }
    }
}

@Composable
private fun LivePromoSpotlightCard(
    card: LiveHomeCard,
    onActionClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val gradientColors = remember(card.colorTheme) { liveCardGradient(card.themeEnum) }

    Surface(
        shape = RoundedCornerShape(20.dp),
        color = Color.Transparent,
        shadowElevation = 4.dp,
        border = BorderStroke(1.dp, Color.White.copy(alpha = 0.22f)),
        modifier = modifier.testTag("live_home_card_${card.id}")
    ) {
        Box(
            modifier = Modifier
                .background(Brush.linearGradient(gradientColors))
                .padding(16.dp)
        ) {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                if (card.badgeText.isNotBlank()) {
                    Surface(
                        shape = RoundedCornerShape(99.dp),
                        color = Color.White.copy(alpha = 0.20f)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Filled.AutoAwesome,
                                contentDescription = null,
                                tint = VipGoldBright,
                                modifier = Modifier.size(12.dp)
                            )
                            Text(
                                text = card.badgeText.uppercase(),
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.ExtraBold,
                                color = Color.White
                            )
                        }
                    }
                }

                Text(
                    text = card.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = Color.White,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis
                )

                if (card.subtitle.isNotBlank()) {
                    Text(
                        text = card.subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.White.copy(alpha = 0.88f),
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis
                    )
                }

                if (card.ctaLabel.isNotBlank()) {
                    Spacer(Modifier.height(2.dp))
                    Button(
                        onClick = onActionClick,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = Color.White,
                            contentColor = VipObsidian
                        ),
                        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                        modifier = Modifier.minimumInteractiveComponentSize()
                    ) {
                        Text(
                            text = card.ctaLabel,
                            style = MaterialTheme.typography.labelLarge,
                            fontWeight = FontWeight.ExtraBold
                        )
                        Spacer(Modifier.width(6.dp))
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}

private fun liveCardGradient(theme: LiveCardTheme): List<Color> = when (theme) {
    LiveCardTheme.GOLD_VIP -> listOf(VipObsidian, VipObsidianMid, Color(0xFFB45309))
    LiveCardTheme.ROYAL_BLUE -> listOf(Color(0xFF0F172A), Color(0xFF1D4ED8), BluePrimary)
    LiveCardTheme.EMERALD -> listOf(Color(0xFF064E3B), Color(0xFF047857), VipEmerald)
    LiveCardTheme.SUNSET -> listOf(Color(0xFF881337), Color(0xFFDB2777), Color(0xFFF97316))
    LiveCardTheme.VIOLET -> listOf(Color(0xFF312E81), Color(0xFF6D28D9), Color(0xFFA855F7))
}
