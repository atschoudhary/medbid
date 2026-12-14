package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AddLocationAlt
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ErrorOutline
import androidx.compose.material.icons.filled.Info
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.LocalPharmacy
import androidx.compose.material.icons.filled.LocationCity
import androidx.compose.material.icons.filled.LocationOn
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material.icons.filled.Verified
import androidx.compose.material.icons.filled.WarningAmber
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.NavigationBarDefaults
import androidx.compose.material3.NavigationBarItemColors
import androidx.compose.material3.NavigationBarItemDefaults
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableLongStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.config.AppConfig
import com.example.data.model.City
import com.example.data.model.MarketplaceRules
import com.example.ui.theme.AmberWarning
import com.example.ui.theme.AmberWarningContainer
import com.example.ui.theme.ClinicalEmerald
import com.example.ui.theme.ClinicalEmeraldContainer
import com.example.ui.theme.CrimsonError
import com.example.ui.theme.CrimsonErrorContainer
import com.example.ui.theme.JetBrainsMonoFontFamily
import com.example.ui.theme.NavyContainer
import com.example.ui.theme.NavyPrimary
import com.example.ui.theme.OnAmberWarningContainer
import com.example.ui.theme.OnClinicalEmeraldContainer
import com.example.ui.theme.OnCrimsonErrorContainer
import com.example.ui.theme.OnNavyContainer
import com.example.ui.theme.OnTealContainer
import com.example.ui.theme.SurfaceBackground
import com.example.ui.theme.SurfaceTintSoft
import com.example.ui.theme.TealAccent
import com.example.ui.theme.TealContainer
import com.example.util.AttachmentHelper
import kotlinx.coroutines.delay

enum class Tone {
    PRIMARY,
    SUCCESS,
    WARNING,
    ERROR,
    NEUTRAL
}

@Composable
fun medBidNavItemColors(): NavigationBarItemColors = NavigationBarItemDefaults.colors(
    selectedIconColor = NavyPrimary,
    selectedTextColor = NavyPrimary,
    indicatorColor = TealContainer,
    unselectedIconColor = MaterialTheme.colorScheme.onSurfaceVariant,
    unselectedTextColor = MaterialTheme.colorScheme.onSurfaceVariant
)

@Composable
fun StartupTopBar(
    title: String,
    subtitle: String? = null,
    badgeLabel: String? = null,
    badgeTone: Tone = Tone.PRIMARY,
    trailingContent: (@Composable RowScope.() -> Unit)? = null
) {
    Surface(
        modifier = Modifier.fillMaxWidth(),
        color = MaterialTheme.colorScheme.surface
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 14.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Column(
                    modifier = Modifier.weight(1f),
                    verticalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            fontWeight = FontWeight.Bold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!badgeLabel.isNullOrBlank()) {
                            StatusPill(label = badgeLabel, tone = badgeTone)
                        }
                    }
                    if (!subtitle.isNullOrBlank()) {
                        Text(
                            text = subtitle,
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                if (trailingContent != null) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        content = trailingContent
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outline)
        }
    }
}

@Composable
fun StartupRoleHeroBanner(
    @DrawableRes illustrationRes: Int,
    illustrationDescription: String,
    badgeLabel: String,
    badgeTone: Tone = Tone.SUCCESS,
    badgeIcon: ImageVector = Icons.Filled.Verified,
    title: String,
    subtitle: String,
    primaryActionLabel: String? = null,
    primaryActionIcon: ImageVector? = null,
    primaryActionTag: String? = null,
    onPrimaryAction: (() -> Unit)? = null,
    secondaryActionLabel: String? = null,
    secondaryActionIcon: ImageVector? = null,
    secondaryActionTag: String? = null,
    onSecondaryAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(22.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(166.dp)
                    .clip(RoundedCornerShape(16.dp))
                    .background(SurfaceBackground)
            ) {
                Image(
                    painter = painterResource(id = illustrationRes),
                    contentDescription = illustrationDescription,
                    modifier = Modifier.fillMaxSize(),
                    contentScale = ContentScale.Crop
                )
                StatusPill(
                    label = badgeLabel,
                    tone = badgeTone,
                    icon = badgeIcon,
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )
            }
            Spacer(Modifier.height(14.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onSurface,
                fontWeight = FontWeight.Bold
            )
            Spacer(Modifier.height(4.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            if (primaryActionLabel != null && onPrimaryAction != null) {
                Spacer(Modifier.height(14.dp))
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Button(
                        onClick = onPrimaryAction,
                        modifier = Modifier
                            .weight(1f)
                            .height(48.dp)
                            .then(if (primaryActionTag != null) Modifier.testTag(primaryActionTag) else Modifier),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = MaterialTheme.colorScheme.primary
                        )
                    ) {
                        if (primaryActionIcon != null) {
                            Icon(primaryActionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                        }
                        Text(primaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    }
                    if (secondaryActionLabel != null && onSecondaryAction != null) {
                        OutlinedButton(
                            onClick = onSecondaryAction,
                            modifier = Modifier
                                .weight(1f)
                                .height(48.dp)
                                .then(if (secondaryActionTag != null) Modifier.testTag(secondaryActionTag) else Modifier)
                        ) {
                            if (secondaryActionIcon != null) {
                                Icon(secondaryActionIcon, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                            }
                            Text(secondaryActionLabel, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun MetricGridTile(
    label: String,
    value: String,
    icon: ImageVector,
    tone: Tone = Tone.PRIMARY,
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null
) {
    val (badgeBg, badgeFg) = when (tone) {
        Tone.SUCCESS -> TealContainer to TealAccent
        Tone.WARNING -> AmberWarningContainer to AmberWarning
        Tone.ERROR -> CrimsonErrorContainer to CrimsonError
        Tone.PRIMARY -> NavyContainer to NavyPrimary
        Tone.NEUTRAL -> MaterialTheme.colorScheme.surfaceVariant to MaterialTheme.colorScheme.onSurfaceVariant
    }
    MedBidCard(modifier = modifier, onClick = onClick) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Surface(
                modifier = Modifier.size(34.dp),
                shape = RoundedCornerShape(10.dp),
                color = badgeBg
            ) {
                Box(contentAlignment = Alignment.Center) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = badgeFg,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        Spacer(Modifier.height(10.dp))
        Text(
            text = value,
            style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Bold,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
        Spacer(Modifier.height(2.dp))
        Text(
            text = label,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis
        )
    }
}

@Composable
fun SectionHeaderRow(
    title: String,
    countBadge: String? = null,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            if (!countBadge.isNullOrBlank()) {
                Surface(
                    shape = RoundedCornerShape(999.dp),
                    color = SurfaceTintSoft,
                    border = BorderStroke(1.dp, TealContainer)
                ) {
                    Text(
                        text = countBadge,
                        style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                        color = OnTealContainer,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                    )
                }
            }
        }
        if (actionLabel != null && onAction != null) {
            OutlinedButton(onClick = onAction) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun IllustratedEmptyStateView(
    @DrawableRes illustrationRes: Int,
    illustrationDescription: String,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(20.dp),
        color = MaterialTheme.colorScheme.surface,
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Image(
                painter = painterResource(id = illustrationRes),
                contentDescription = illustrationDescription,
                modifier = Modifier
                    .fillMaxWidth()
                    .widthIn(max = 320.dp)
                    .height(144.dp)
                    .clip(RoundedCornerShape(14.dp)),
                contentScale = ContentScale.Crop
            )
            Spacer(Modifier.height(16.dp))
            Text(
                text = title,
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(Modifier.height(6.dp))
            Text(
                text = subtitle,
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                textAlign = TextAlign.Center
            )
            if (actionLabel != null && onAction != null) {
                Spacer(Modifier.height(16.dp))
                Button(
                    onClick = onAction,
                    modifier = Modifier
                        .height(48.dp)
                        .testTag("empty_state_action")
                ) {
                    Text(actionLabel)
                }
            }
        }
    }
}

@Composable
fun MedBidCard(
    modifier: Modifier = Modifier,
    onClick: (() -> Unit)? = null,
    content: @Composable ColumnScope.() -> Unit
) {
    val border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
    val colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface)
    if (onClick != null) {
        Card(
            onClick = onClick,
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = colors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    } else {
        Card(
            modifier = modifier.fillMaxWidth(),
            shape = MaterialTheme.shapes.medium,
            colors = colors,
            border = border,
            elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
        ) {
            Column(modifier = Modifier.padding(16.dp), content = content)
        }
    }
}

@Composable
fun StatusPill(
    label: String,
    tone: Tone = Tone.NEUTRAL,
    icon: ImageVector? = null,
    modifier: Modifier = Modifier
) {
    val (bg, fg, defaultIcon) = when (tone) {
        Tone.SUCCESS -> Triple(ClinicalEmeraldContainer, OnClinicalEmeraldContainer, Icons.Filled.CheckCircle)
        Tone.WARNING -> Triple(AmberWarningContainer, OnAmberWarningContainer, Icons.Filled.WarningAmber)
        Tone.ERROR -> Triple(CrimsonErrorContainer, OnCrimsonErrorContainer, Icons.Filled.ErrorOutline)
        Tone.PRIMARY -> Triple(NavyContainer, OnNavyContainer, Icons.Filled.Info)
        Tone.NEUTRAL -> Triple(MaterialTheme.colorScheme.surfaceVariant, MaterialTheme.colorScheme.onSurfaceVariant, Icons.Filled.Info)
    }
    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = icon ?: defaultIcon,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun VerifiedPharmacyBadge(modifier: Modifier = Modifier) {
    Surface(
        modifier = modifier,
        color = ClinicalEmeraldContainer,
        shape = RoundedCornerShape(999.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Verified,
                contentDescription = "Verified Pharmacy",
                tint = ClinicalEmerald,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = "Verified Pharmacy",
                style = MaterialTheme.typography.labelSmall,
                color = OnClinicalEmeraldContainer,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun CountdownTimerBadge(
    expiresAtMillis: Long,
    modifier: Modifier = Modifier
) {
    var now by remember { mutableLongStateOf(System.currentTimeMillis()) }
    LaunchedEffect(expiresAtMillis) {
        while (now < expiresAtMillis) {
            delay(1000L)
            now = System.currentTimeMillis()
        }
    }
    val expired = now >= expiresAtMillis
    val formatted = MarketplaceRules.formatCountdown(expiresAtMillis, now)
    val bg = if (expired) CrimsonErrorContainer else AmberWarningContainer
    val fg = if (expired) OnCrimsonErrorContainer else OnAmberWarningContainer

    Surface(
        modifier = modifier,
        color = bg,
        shape = RoundedCornerShape(8.dp)
    ) {
        Row(
            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Icon(
                imageVector = Icons.Filled.Schedule,
                contentDescription = null,
                tint = fg,
                modifier = Modifier.size(14.dp)
            )
            Text(
                text = if (expired) "Expired" else "Expires in $formatted",
                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                color = fg,
                fontWeight = FontWeight.SemiBold
            )
        }
    }
}

@Composable
fun PriceBreakdownCard(
    medicineSubtotalPkr: Long,
    deliveryFeePkr: Long,
    platformFeePkr: Long = 0L,
    grandTotalPkr: Long,
    modifier: Modifier = Modifier
) {
    MedBidCard(modifier = modifier) {
        Text(
            text = "Price Breakdown",
            style = MaterialTheme.typography.titleSmall,
            color = MaterialTheme.colorScheme.onSurface
        )
        Spacer(Modifier.height(10.dp))
        PriceRow("Medicines Subtotal", medicineSubtotalPkr)
        Spacer(Modifier.height(6.dp))
        PriceRow("Delivery Fee", deliveryFeePkr)
        if (platformFeePkr > 0L) {
            Spacer(Modifier.height(6.dp))
            PriceRow("Platform Fee", platformFeePkr)
        }
        HorizontalDivider(
            modifier = Modifier.padding(vertical = 10.dp),
            color = MaterialTheme.colorScheme.outline
        )
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "TOTAL",
                style = MaterialTheme.typography.titleMedium,
                fontWeight = FontWeight.Bold
            )
            Text(
                text = "${AppConfig.DEFAULT_CURRENCY_SYMBOL} $grandTotalPkr",
                style = MaterialTheme.typography.titleLarge.copy(fontFamily = JetBrainsMonoFontFamily),
                color = MaterialTheme.colorScheme.primary,
                fontWeight = FontWeight.Bold
            )
        }
    }
}

@Composable
fun PriceRow(label: String, amountPkr: Long) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        Text(
            text = "${AppConfig.DEFAULT_CURRENCY_SYMBOL} $amountPkr",
            style = MaterialTheme.typography.bodyMedium.copy(fontFamily = JetBrainsMonoFontFamily),
            color = MaterialTheme.colorScheme.onSurface,
            fontWeight = FontWeight.Medium
        )
    }
}

@Composable
fun OfflineStatusBanner(isOnline: Boolean) {
    if (!isOnline) {
        Surface(
            modifier = Modifier.fillMaxWidth(),
            color = AmberWarningContainer
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Icon(
                    imageVector = Icons.Filled.CloudOff,
                    contentDescription = "Offline",
                    tint = AmberWarning,
                    modifier = Modifier.size(18.dp)
                )
                Text(
                    text = "You're offline. Showing cached data.",
                    style = MaterialTheme.typography.labelMedium,
                    color = OnAmberWarningContainer
                )
            }
        }
    }
}

@Composable
fun EmptyStateView(
    icon: ImageVector,
    title: String,
    subtitle: String,
    actionLabel: String? = null,
    onAction: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Surface(
            modifier = Modifier.size(64.dp),
            shape = CircleShape,
            color = TealContainer
        ) {
            Box(contentAlignment = Alignment.Center) {
                Icon(
                    imageVector = icon,
                    contentDescription = null,
                    tint = TealAccent,
                    modifier = Modifier.size(30.dp)
                )
            }
        }
        Spacer(Modifier.height(16.dp))
        Text(
            text = title,
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            textAlign = TextAlign.Center
        )
        Spacer(Modifier.height(6.dp))
        Text(
            text = subtitle,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center
        )
        if (actionLabel != null && onAction != null) {
            Spacer(Modifier.height(16.dp))
            Button(
                onClick = onAction,
                modifier = Modifier.testTag("empty_state_action")
            ) {
                Text(actionLabel)
            }
        }
    }
}

@Composable
fun ErrorStateView(
    message: String,
    onRetry: (() -> Unit)? = null,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Icon(
            imageVector = Icons.Filled.ErrorOutline,
            contentDescription = "Error",
            tint = CrimsonError,
            modifier = Modifier.size(40.dp)
        )
        Spacer(Modifier.height(12.dp))
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurface,
            textAlign = TextAlign.Center
        )
        if (onRetry != null) {
            Spacer(Modifier.height(12.dp))
            OutlinedButton(onClick = onRetry) {
                Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(18.dp))
                Spacer(Modifier.width(6.dp))
                Text("Retry")
            }
        }
    }
}

@Composable
fun SkeletonLoadingList(count: Int = 3, modifier: Modifier = Modifier) {
    val transition = rememberInfiniteTransition(label = "skeleton")
    val alpha by transition.animateFloat(
        initialValue = 0.35f,
        targetValue = 0.75f,
        animationSpec = infiniteRepeatable(
            animation = tween(800, easing = LinearEasing),
            repeatMode = RepeatMode.Reverse
        ),
        label = "skeleton_alpha"
    )
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        repeat(count) {
            Surface(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(92.dp),
                shape = MaterialTheme.shapes.medium,
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = alpha),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
            ) {}
        }
    }
}

@Composable
fun Base64ImagePreview(
    base64: String?,
    fileName: String,
    modifier: Modifier = Modifier
) {
    val bitmap = remember(base64) { AttachmentHelper.decodePreviewBitmap(base64) }
    if (bitmap != null) {
        Image(
            bitmap = bitmap.asImageBitmap(),
            contentDescription = "Document preview: $fileName",
            modifier = modifier
                .fillMaxWidth()
                .height(200.dp)
                .clip(MaterialTheme.shapes.small),
            contentScale = ContentScale.Crop
        )
    } else {
        Surface(
            modifier = modifier
                .fillMaxWidth()
                .height(72.dp),
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surfaceVariant
        ) {
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Icon(Icons.Filled.Info, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                Text(
                    text = fileName,
                    style = MaterialTheme.typography.bodyMedium,
                    fontWeight = FontWeight.Medium
                )
            }
        }
    }
}

@Composable
fun LiveDeliveryMapCard(
    pharmacyName: String,
    pharmacyLat: Double,
    pharmacyLng: Double,
    destinationLabel: String,
    destinationLat: Double,
    destinationLng: Double,
    riderLat: Double?,
    riderLng: Double?,
    etaMinutes: Long?,
    riderName: String?,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val primaryColor = MaterialTheme.colorScheme.primary
    val emeraldColor = ClinicalEmerald
    val hasRider = riderLat != null && riderLng != null

    val mapMarkers = remember(
        pharmacyName,
        pharmacyLat,
        pharmacyLng,
        destinationLabel,
        destinationLat,
        destinationLng,
        riderLat,
        riderLng,
        riderName
    ) {
        buildList {
            add(MapPinMarker("pharmacy", pharmacyLat, pharmacyLng, pharmacyName, MapPinKind.PHARMACY))
            add(MapPinMarker("customer", destinationLat, destinationLng, destinationLabel, MapPinKind.CUSTOMER))
            if (riderLat != null && riderLng != null) {
                add(MapPinMarker("rider", riderLat, riderLng, riderName ?: "Rider", MapPinKind.RIDER))
            }
        }
    }

    val routePts = remember(pharmacyLat, pharmacyLng, riderLat, riderLng, destinationLat, destinationLng) {
        listOfNotNull(
            pharmacyLat to pharmacyLng,
            if (riderLat != null && riderLng != null) riderLat to riderLng else null,
            destinationLat to destinationLng
        )
    }

    MedBidCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "Live Delivery Map",
                    style = MaterialTheme.typography.titleMedium
                )
                Text(
                    text = if (riderName != null) "Rider: $riderName • ETA ${etaMinutes ?: 20} min"
                    else "Awaiting live GPS update",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            OutlinedButton(
                onClick = {
                    val lat = riderLat ?: destinationLat
                    val lng = riderLng ?: destinationLng
                    AppConfig.openMapsNavigation(context, lat, lng, destinationLabel)
                },
                modifier = Modifier.testTag("open_google_maps_button")
            ) {
                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                Spacer(Modifier.width(4.dp))
                Text("Maps")
            }
        }
        Spacer(Modifier.height(12.dp))
        Box(
            modifier = Modifier
                .fillMaxWidth()
                .height(210.dp)
                .clip(RoundedCornerShape(14.dp))
                .background(SurfaceTintSoft)
        ) {
            MedBidMapboxSurface(
                centerLat = riderLat ?: ((pharmacyLat + destinationLat) / 2.0),
                centerLng = riderLng ?: ((pharmacyLng + destinationLng) / 2.0),
                zoom = 13.0,
                markers = mapMarkers,
                routePoints = routePts,
                fitBoundsOnPoints = true,
                interactive = true,
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("live_delivery_mapbox")
            ) {
                MapboxSourceBadge(
                    modifier = Modifier
                        .align(Alignment.TopStart)
                        .padding(10.dp)
                )

                Surface(
                    modifier = Modifier
                        .align(Alignment.BottomStart)
                        .padding(10.dp),
                    color = Color.White.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.LocalPharmacy, contentDescription = null, tint = primaryColor, modifier = Modifier.size(13.dp))
                        Text(pharmacyName.take(18), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
                    }
                }

                if (riderLat != null && riderLng != null) {
                    Surface(
                        modifier = Modifier
                            .align(Alignment.BottomEnd)
                            .padding(10.dp),
                        color = AmberWarningContainer,
                        shape = RoundedCornerShape(999.dp)
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(4.dp)
                        ) {
                            Icon(Icons.Filled.TwoWheeler, contentDescription = null, tint = AmberWarning, modifier = Modifier.size(13.dp))
                            Text(
                                text = "${"%.4f".format(riderLat)}, ${"%.4f".format(riderLng)}",
                                style = MaterialTheme.typography.labelSmall.copy(fontFamily = JetBrainsMonoFontFamily),
                                color = OnAmberWarningContainer
                            )
                        }
                    }
                }

                Surface(
                    modifier = Modifier
                        .align(Alignment.TopEnd)
                        .padding(10.dp),
                    color = Color.White.copy(alpha = 0.94f),
                    shape = RoundedCornerShape(999.dp),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp)
                    ) {
                        Icon(Icons.Filled.LocationOn, contentDescription = null, tint = emeraldColor, modifier = Modifier.size(13.dp))
                        Text(destinationLabel.take(20), style = MaterialTheme.typography.labelSmall, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }
        Spacer(Modifier.height(8.dp))
        MapLegendStrip(showPharmacy = true, showCustomer = true, showRider = hasRider)
    }
}

@Composable
fun FlexibleCityField(
    selectedCity: City,
    cities: List<City>,
    onCitySelected: (City) -> Unit,
    label: String = "City (Changeable Anytime)",
    supportingText: String? = "Shared across customers & pharmacies. Search or enter any city.",
    testTag: String = "flexible_city_field",
    modifier: Modifier = Modifier
) {
    var showPicker by remember { mutableStateOf(false) }

    Column(modifier = modifier.fillMaxWidth()) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .testTag(testTag)
                .clickable { showPicker = true },
            shape = MaterialTheme.shapes.small,
            color = MaterialTheme.colorScheme.surface,
            border = BorderStroke(1.dp, MaterialTheme.colorScheme.outline)
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    Icon(
                        imageVector = Icons.Filled.LocationCity,
                        contentDescription = null,
                        tint = TealAccent,
                        modifier = Modifier.size(20.dp)
                    )
                    Column(modifier = Modifier.weight(1f)) {
                        Text(
                            text = label,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Text(
                            text = "${selectedCity.name} • ${selectedCity.province}",
                            style = MaterialTheme.typography.bodyLarge,
                            fontWeight = FontWeight.Medium,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                }
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(2.dp)
                ) {
                    Text(
                        text = "Change",
                        style = MaterialTheme.typography.labelMedium,
                        color = TealAccent,
                        fontWeight = FontWeight.SemiBold
                    )
                    Icon(
                        imageVector = Icons.Filled.KeyboardArrowDown,
                        contentDescription = "Choose city",
                        tint = TealAccent,
                        modifier = Modifier.size(18.dp)
                    )
                }
            }
        }
        if (!supportingText.isNullOrBlank()) {
            Spacer(Modifier.height(4.dp))
            Text(
                text = supportingText,
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }

    if (showPicker) {
        CityPickerDialog(
            selectedCity = selectedCity,
            cities = cities,
            onDismiss = { showPicker = false },
            onSelectCity = { chosen ->
                showPicker = false
                onCitySelected(chosen)
            }
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
fun CityPickerDialog(
    selectedCity: City?,
    cities: List<City>,
    title: String = "Select or Enter City",
    onDismiss: () -> Unit,
    onSelectCity: (City) -> Unit
) {
    var searchQuery by remember { mutableStateOf("") }
    var customMode by remember { mutableStateOf(false) }
    var customCityName by remember { mutableStateOf("") }
    var customProvince by remember { mutableStateOf(selectedCity?.province?.ifBlank { "Punjab" } ?: "Punjab") }

    val filteredCities = remember(searchQuery, cities) {
        val q = searchQuery.trim()
        if (q.isBlank()) cities
        else cities.filter {
            it.name.contains(q, ignoreCase = true) || it.province.contains(q, ignoreCase = true)
        }
    }
    val exactMatchExists = remember(searchQuery, cities) {
        val norm = MarketplaceRules.normalizeCityId(searchQuery)
        searchQuery.trim().length >= 2 && cities.any { it.id == norm || it.name.equals(searchQuery.trim(), ignoreCase = true) }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(title, fontWeight = FontWeight.Bold) },
        text = {
            Column(
                modifier = Modifier.fillMaxWidth(),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = {
                        searchQuery = it
                        if (customMode && customCityName.isBlank()) customCityName = it
                    },
                    label = { Text("Search city or province") },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("city_search_input")
                )

                if (customMode) {
                    Surface(
                        color = SurfaceTintSoft,
                        shape = MaterialTheme.shapes.small,
                        border = BorderStroke(1.dp, TealContainer)
                    ) {
                        Column(
                            modifier = Modifier.padding(12.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text(
                                text = "Add Custom City to Shared List",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold
                            )
                            OutlinedTextField(
                                value = customCityName,
                                onValueChange = { customCityName = it },
                                label = { Text("City Name (e.g. Kasur, Kohat, Gwadar)") },
                                singleLine = true,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .testTag("custom_city_name_input")
                            )
                            Text(
                                text = "Province / Territory",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                            FlowRow(
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalArrangement = Arrangement.spacedBy(4.dp)
                            ) {
                                AppConfig.PAKISTAN_PROVINCES.forEach { prov ->
                                    FilterChip(
                                        selected = customProvince == prov,
                                        onClick = { customProvince = prov },
                                        label = {
                                            Text(
                                                text = when (prov) {
                                                    "Islamabad Capital Territory" -> "ICT"
                                                    "Khyber Pakhtunkhwa" -> "KPK"
                                                    "Azad Jammu & Kashmir" -> "AJK"
                                                    "Gilgit-Baltistan" -> "GB"
                                                    else -> prov
                                                },
                                                style = MaterialTheme.typography.labelSmall
                                            )
                                        }
                                    )
                                }
                            }
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(
                                    onClick = { customMode = false },
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Text("Back to List")
                                }
                                Button(
                                    onClick = {
                                        if (customCityName.trim().length >= 2) {
                                            onSelectCity(
                                                MarketplaceRules.buildCustomCity(
                                                    name = customCityName,
                                                    province = customProvince
                                                )
                                            )
                                        }
                                    },
                                    enabled = customCityName.trim().length >= 2,
                                    modifier = Modifier
                                        .weight(1f)
                                        .testTag("confirm_custom_city_button")
                                ) {
                                    Text("Use City")
                                }
                            }
                        }
                    }
                } else {
                    LazyColumn(
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(max = 260.dp),
                        verticalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        items(filteredCities, key = { it.id }) { city ->
                            val isSelected = selectedCity?.id == city.id
                            Surface(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clickable { onSelectCity(city) },
                                shape = MaterialTheme.shapes.small,
                                color = if (isSelected) TealContainer else MaterialTheme.colorScheme.surface,
                                border = BorderStroke(
                                    1.dp,
                                    if (isSelected) TealAccent else MaterialTheme.colorScheme.outline
                                )
                            ) {
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(horizontal = 12.dp, vertical = 10.dp),
                                    horizontalArrangement = Arrangement.SpaceBetween,
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = city.name,
                                            style = MaterialTheme.typography.bodyMedium,
                                            fontWeight = if (isSelected) FontWeight.Bold else FontWeight.SemiBold
                                        )
                                        Text(
                                            text = city.province,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    if (isSelected) {
                                        Icon(
                                            imageVector = Icons.Filled.Check,
                                            contentDescription = "Selected",
                                            tint = TealAccent,
                                            modifier = Modifier.size(18.dp)
                                        )
                                    }
                                }
                            }
                        }
                    }

                    OutlinedButton(
                        onClick = {
                            if (!exactMatchExists && searchQuery.trim().length >= 2) {
                                customCityName = searchQuery.trim()
                            }
                            customMode = true
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("enter_custom_city_button")
                    ) {
                        Icon(Icons.Filled.AddLocationAlt, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(6.dp))
                        Text(
                            if (!exactMatchExists && searchQuery.trim().length >= 2) {
                                "Use custom city \"${searchQuery.trim()}\""
                            } else {
                                "Enter another city manually"
                            }
                        )
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) { Text("Close") }
        }
    )
}
