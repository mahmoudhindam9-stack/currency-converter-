package com.example.ui.components

import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.CurrencyMath
import com.example.domain.RateMode
import com.example.ui.theme.NumericRateStyle
import com.example.ui.theme.StatusAutoDark
import com.example.ui.theme.StatusAutoLight
import com.example.ui.theme.StatusManualDark
import com.example.ui.theme.StatusManualLight

@Composable
fun TopRateBar(
    baseCode: String,
    nonBaseCodes: List<String>,
    modes: Map<String, RateMode>,
    relativeRates: Map<String, String>,
    isRefreshing: Boolean,
    hasAnyAmount: Boolean,
    isDarkTheme: Boolean,
    onRatePillClicked: (String) -> Unit,
    onAddClicked: () -> Unit,
    onRefreshClicked: () -> Unit,
    onClearClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val autoColor = if (isDarkTheme) StatusAutoDark else StatusAutoLight
    val manualColor = if (isDarkTheme) StatusManualDark else StatusManualLight

    val infiniteTransition = rememberInfiniteTransition(label = "refresh_spin")
    val spinAngle by infiniteTransition.animateFloat(
        initialValue = 0f,
        targetValue = 360f,
        animationSpec = infiniteRepeatable(
            animation = tween(durationMillis = 800, easing = LinearEasing),
            repeatMode = RepeatMode.Restart
        ),
        label = "refresh_angle"
    )

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        // Minimal top app row: title + Clear / Refresh / Add icon buttons (zero explanatory copy)
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Text(
                text = stringResource(R.string.app_name),
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground,
                maxLines = 1
            )

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(2.dp)
            ) {
                if (hasAnyAmount) {
                    IconButton(
                        onClick = onClearClicked,
                        modifier = Modifier.testTag("clear_all_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Backspace,
                            contentDescription = stringResource(R.string.action_clear),
                            tint = MaterialTheme.colorScheme.error,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }

                IconButton(
                    onClick = onRefreshClicked,
                    enabled = !isRefreshing,
                    modifier = Modifier.testTag("refresh_rates_button")
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Refresh,
                        contentDescription = stringResource(R.string.action_refresh),
                        tint = MaterialTheme.colorScheme.primary,
                        modifier = Modifier
                            .size(22.dp)
                            .rotate(if (isRefreshing) spinAngle else 0f)
                    )
                }

                IconButton(
                    onClick = onAddClicked,
                    modifier = Modifier.testTag("add_currency_button")
                ) {
                    Box(
                        modifier = Modifier
                            .size(32.dp)
                            .clip(CircleShape)
                            .background(MaterialTheme.colorScheme.primary),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Add,
                            contentDescription = stringResource(R.string.action_add),
                            tint = MaterialTheme.colorScheme.onPrimary,
                            modifier = Modifier.size(20.dp)
                        )
                    }
                }
            }
        }

        // Compact clickable rate chips for every non-base currency
        if (nonBaseCodes.size <= 2) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                nonBaseCodes.forEach { code ->
                    val mode = modes[code] ?: RateMode.AUTO
                    RatePillCard(
                        baseCode = baseCode,
                        targetCode = code,
                        rateText = relativeRates[code].orEmpty(),
                        mode = mode,
                        badgeColor = if (mode == RateMode.AUTO) autoColor else manualColor,
                        onClick = { onRatePillClicked(code) },
                        modifier = Modifier.weight(1f)
                    )
                }
            }
        } else {
            LazyRow(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(end = 4.dp)
            ) {
                items(items = nonBaseCodes, key = { it }) { code ->
                    val mode = modes[code] ?: RateMode.AUTO
                    RatePillCard(
                        baseCode = baseCode,
                        targetCode = code,
                        rateText = relativeRates[code].orEmpty(),
                        mode = mode,
                        badgeColor = if (mode == RateMode.AUTO) autoColor else manualColor,
                        onClick = { onRatePillClicked(code) }
                    )
                }
            }
        }
    }
}

@Composable
private fun RatePillCard(
    baseCode: String,
    targetCode: String,
    rateText: String,
    mode: RateMode,
    badgeColor: Color,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val displayRate = if (rateText.isNotEmpty()) CurrencyMath.formatWithCommas(rateText) else "—"
    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(14.dp))
            .border(
                width = 1.dp,
                color = MaterialTheme.colorScheme.outlineVariant,
                shape = RoundedCornerShape(14.dp)
            )
            .clickable(onClick = onClick)
            .testTag("rate_pill_${targetCode.lowercase()}"),
        color = MaterialTheme.colorScheme.surfaceContainerLow,
        tonalElevation = 1.dp,
        shape = RoundedCornerShape(14.dp)
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 12.dp, vertical = 9.dp),
            verticalArrangement = Arrangement.spacedBy(2.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = "$baseCode/$targetCode",
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1
                )
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 5.dp, vertical = 1.dp)
                ) {
                    Text(
                        text = if (mode == RateMode.AUTO) {
                            stringResource(R.string.badge_auto)
                        } else {
                            stringResource(R.string.badge_manual)
                        },
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        maxLines = 1
                    )
                }
            }
            Text(
                text = displayRate,
                style = NumericRateStyle.copy(color = MaterialTheme.colorScheme.onSurface),
                maxLines = 1,
                overflow = TextOverflow.Ellipsis
            )
        }
    }
}
