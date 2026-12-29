package com.toonystank.slpostdirectory.ui.components

import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBars
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.outlined.Calculate
import androidx.compose.material.icons.outlined.FolderOpen
import androidx.compose.material.icons.outlined.Home
import androidx.compose.material.icons.outlined.Inventory2
import androidx.compose.material.icons.outlined.LocationOn
import androidx.compose.material.icons.outlined.Newspaper
import androidx.compose.material.icons.outlined.PersonOutline
import androidx.compose.material.icons.outlined.Tune
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.toonystank.slpostdirectory.data.AuthSessionState
import com.toonystank.slpostdirectory.data.StaffStationDto
import com.toonystank.slpostdirectory.i18n.LocalAppStrings
import com.toonystank.slpostdirectory.ui.theme.LocalLankaPostColors

enum class AppTab { HOME, RATES, BROWSE, TRACK, NEWS }

@Composable
fun MobileTopAppBar(
    currentTab: AppTab,
    isSubPage: Boolean,
    subPageTitle: String = "",
    currency: String,
    authSession: AuthSessionState = AuthSessionState(),
    staffStation: StaffStationDto? = null,
    onBack: () -> Unit,
    onLogoClick: () -> Unit,
    onSetCurrency: (String) -> Unit,
    onCycleLocale: () -> Unit,
    onOpenStaffStation: () -> Unit = {},
    onOpenAccountOrLogin: () -> Unit = {},
    onOpenMore: () -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current

    val title = when {
        isSubPage -> subPageTitle
        currentTab == AppTab.RATES -> strings.titleRates
        currentTab == AppTab.BROWSE -> strings.titleBrowse
        currentTab == AppTab.TRACK -> strings.titleTrack
        currentTab == AppTab.NEWS -> strings.titleNews
        else -> ""
    }

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background.copy(alpha = 0.94f))
            .windowInsetsPadding(WindowInsets.statusBars),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Row(
            modifier = Modifier
                .widthIn(max = 960.dp)
                .fillMaxWidth()
                .height(54.dp)
                .padding(horizontal = 14.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(6.dp),
        ) {
            if (!isSubPage && currentTab == AppTab.HOME) {
                StampLogo(
                    size = 30.dp,
                    modifier = Modifier.clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onLogoClick()
                    },
                )
                Spacer(modifier = Modifier.weight(1f))
            } else {
                if (isSubPage) {
                    Box(
                        modifier = Modifier
                            .size(36.dp)
                            .clip(CircleShape)
                            .background(colors.muted)
                            .clickable {
                                haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                onBack()
                            },
                        contentAlignment = Alignment.Center,
                    ) {
                        Icon(
                            imageVector = Icons.AutoMirrored.Filled.ArrowBack,
                            contentDescription = "Back",
                            tint = colors.foreground,
                            modifier = Modifier.size(18.dp),
                        )
                    }
                }
                Text(
                    text = title,
                    color = colors.foreground,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.ExtraBold,
                    letterSpacing = (-0.3).sp,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f),
                )
            }

            // Optional Staff Duty Station Origin Pill (matches Web Navbar)
            if (staffStation != null && !(!isSubPage && currentTab == AppTab.RATES)) {
                val shortLbl = staffStation.shortCode.ifBlank {
                    if (staffStation.name.length > 7) "${staffStation.name.take(6)}…" else staffStation.name
                }
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(colors.statusOpen.copy(alpha = 0.14f))
                        .border(1.dp, colors.statusOpen.copy(alpha = 0.45f), CircleShape)
                        .clickable {
                            haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                            onOpenStaffStation()
                        }
                        .padding(horizontal = 8.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(3.dp),
                ) {
                    Icon(Icons.Outlined.LocationOn, null, tint = colors.statusOpen, modifier = Modifier.size(13.dp))
                    Text(
                        text = shortLbl,
                        color = colors.statusOpen,
                        fontFamily = FontFamily.Monospace,
                        fontSize = 10.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                        maxLines = 1,
                    )
                }
            }

            // Segmented Currency Switcher matching Web ("Rs. LKR | $ USD") on Rates tab
            if (!isSubPage && currentTab == AppTab.RATES) {
                Row(
                    modifier = Modifier
                        .height(34.dp)
                        .clip(CircleShape)
                        .background(colors.card)
                        .border(BorderStroke(1.dp, colors.border), CircleShape)
                        .padding(3.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp),
                ) {
                    listOf("LKR" to "Rs. LKR", "USD" to "$ USD").forEach { (code, lbl) ->
                        val active = currency == code
                        Box(
                            modifier = Modifier
                                .height(28.dp)
                                .clip(CircleShape)
                                .background(if (active) colors.foreground else Color.Transparent)
                                .clickable {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSetCurrency(code)
                                }
                                .padding(horizontal = 8.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Text(
                                text = lbl,
                                color = if (active) colors.background else colors.mutedForeground,
                                fontFamily = FontFamily.Monospace,
                                fontSize = 10.sp,
                                fontWeight = FontWeight.ExtraBold,
                            )
                        }
                    }
                }
            }

            // Exact Web right-side order: [EN] -> [Settings] -> [Avatar]
            Box(
                modifier = Modifier
                    .height(34.dp)
                    .clip(CircleShape)
                    .background(colors.card)
                    .border(BorderStroke(1.dp, colors.border), CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onCycleLocale()
                    }
                    .padding(horizontal = 10.dp),
                contentAlignment = Alignment.Center,
            ) {
                Text(
                    text = strings.shortChip,
                    color = colors.foreground,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.ExtraBold,
                )
            }

            // More / Settings Sheet Button (before Avatar, matching Web)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(colors.card)
                    .border(BorderStroke(1.dp, colors.border), CircleShape)
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenMore()
                    },
                contentAlignment = Alignment.Center,
            ) {
                Icon(
                    imageVector = Icons.Outlined.Tune,
                    contentDescription = strings.moreTitle,
                    tint = colors.foreground,
                    modifier = Modifier.size(16.dp),
                )
            }

            // Account / Avatar Button (rightmost, matching Web)
            Box(
                modifier = Modifier
                    .size(34.dp)
                    .clip(CircleShape)
                    .background(if (authSession.isLoggedIn) colors.primary else colors.card)
                    .border(
                        BorderStroke(
                            if (authSession.isStaff) 1.8.dp else 1.dp,
                            if (authSession.isStaff) colors.secondary else colors.border,
                        ),
                        CircleShape,
                    )
                    .clickable {
                        haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                        onOpenAccountOrLogin()
                    },
                contentAlignment = Alignment.Center,
            ) {
                if (authSession.isLoggedIn) {
                    Text(
                        text = authSession.user?.name?.firstOrNull()?.uppercaseChar()?.toString() ?: "U",
                        color = Color.White,
                        fontSize = 12.5.sp,
                        fontWeight = FontWeight.ExtraBold,
                    )
                } else {
                    Icon(
                        imageVector = Icons.Outlined.PersonOutline,
                        contentDescription = "Sign In",
                        tint = colors.foreground,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
        }
        HorizontalDivider(thickness = 1.dp, color = colors.border.copy(alpha = 0.75f))
    }
}

private data class TabItemSpec(
    val tab: AppTab,
    val label: String,
    val icon: ImageVector,
)

@Composable
fun MobileBottomTabBar(
    currentTab: AppTab?,
    hasActiveParcel: Boolean,
    onSelectTab: (AppTab) -> Unit,
) {
    val colors = LocalLankaPostColors.current
    val strings = LocalAppStrings.current
    val haptic = LocalHapticFeedback.current

    val items = listOf(
        TabItemSpec(AppTab.HOME, strings.tabHome, Icons.Outlined.Home),
        TabItemSpec(AppTab.RATES, strings.tabRates, Icons.Outlined.Calculate),
        TabItemSpec(AppTab.BROWSE, strings.tabBrowse, Icons.Outlined.FolderOpen),
        TabItemSpec(AppTab.TRACK, strings.tabTrack, Icons.Outlined.Inventory2),
        TabItemSpec(AppTab.NEWS, strings.tabNews, Icons.Outlined.Newspaper),
    )

    Column(
        modifier = Modifier
            .fillMaxWidth()
            .background(colors.background.copy(alpha = 0.95f))
            .windowInsetsPadding(WindowInsets.navigationBars),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        HorizontalDivider(thickness = 1.dp, color = colors.border)
        val activeIndex = currentTab?.let { t -> items.indexOfFirst { it.tab == t } } ?: -1
        BoxWithConstraints(
            modifier = Modifier
                .widthIn(max = 640.dp)
                .fillMaxWidth()
                .height(62.dp)
                .padding(horizontal = 4.dp),
        ) {
            val slotWidth = maxWidth / items.size
            val pillWidth = 48.dp
            if (activeIndex >= 0) {
                val pillOffsetX by animateDpAsState(
                    targetValue = slotWidth * activeIndex + (slotWidth - pillWidth) / 2,
                    animationSpec = spring(dampingRatio = 0.72f, stiffness = 480f),
                    label = "slidingTabPill",
                )
                Box(
                    modifier = Modifier
                        .padding(top = 7.dp)
                        .graphicsLayer { translationX = pillOffsetX.toPx() }
                        .width(pillWidth)
                        .height(28.dp)
                        .clip(CircleShape)
                        .background(colors.secondary),
                )
            }

            Row(
                modifier = Modifier.fillMaxWidth().height(62.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                items.forEach { item ->
                    val active = currentTab == item.tab
                    val iconScale by animateFloatAsState(
                        targetValue = if (active) 1.08f else 1f,
                        animationSpec = spring(dampingRatio = 0.55f, stiffness = 500f),
                        label = "tabIconPop",
                    )
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null,
                                onClick = {
                                    haptic.performHapticFeedback(HapticFeedbackType.TextHandleMove)
                                    onSelectTab(item.tab)
                                },
                            )
                            .padding(vertical = 4.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(3.dp),
                    ) {
                        Box(
                            modifier = Modifier
                                .width(pillWidth)
                                .height(28.dp),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(
                                imageVector = item.icon,
                                contentDescription = item.label,
                                tint = if (active) colors.secondaryForeground else colors.mutedForeground,
                                modifier = Modifier
                                    .size(19.dp)
                                    .graphicsLayer {
                                        scaleX = iconScale
                                        scaleY = iconScale
                                    },
                            )
                            if (item.tab == AppTab.TRACK && hasActiveParcel) {
                                Box(
                                    modifier = Modifier
                                        .align(Alignment.TopEnd)
                                        .padding(top = 2.dp, end = 8.dp)
                                        .size(8.dp)
                                        .clip(CircleShape)
                                        .background(colors.primary)
                                        .border(1.5.dp, colors.background, CircleShape),
                                )
                            }
                        }
                        Text(
                            text = item.label,
                            color = if (active) colors.primary else colors.mutedForeground,
                            fontSize = 10.5.sp,
                            fontWeight = if (active) FontWeight.Bold else FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    }
                }
            }
        }
    }
}
