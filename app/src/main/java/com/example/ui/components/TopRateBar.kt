package com.example.ui.components

import androidx.compose.animation.animateColorAsState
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
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Backspace
import androidx.compose.material.icons.rounded.Edit
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import com.example.R
import com.example.domain.ThousandSeparatorVisualTransformation
import com.example.ui.RateFetchStatus
import com.example.ui.theme.NumericRateStyle
import com.example.ui.theme.StatusAutoDark
import com.example.ui.theme.StatusAutoLight
import com.example.ui.theme.StatusErrorDark
import com.example.ui.theme.StatusErrorLight
import com.example.ui.theme.StatusManualDark
import com.example.ui.theme.StatusManualLight

@Composable
fun TopRateBar(
    egpRateText: String,
    sspRateText: String,
    egpIsManual: Boolean,
    rateFetchStatus: RateFetchStatus,
    hasAnyAmount: Boolean,
    isDarkTheme: Boolean,
    onEgpRateChanged: (String) -> Unit,
    onSspRateChanged: (String) -> Unit,
    onRefreshEgpRate: () -> Unit,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier
) {
    val autoColor = if (isDarkTheme) StatusAutoDark else StatusAutoLight
    val manualColor = if (isDarkTheme) StatusManualDark else StatusManualLight
    val errorColor = if (isDarkTheme) StatusErrorDark else StatusErrorLight

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(10.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Left/Start in RTL: USD -> EGP (Auto-updated + manually editable)
            RateInputTile(
                label = stringResource(R.string.rate_usd_egp_label),
                badgeText = if (egpIsManual) {
                    stringResource(R.string.rate_badge_manual)
                } else {
                    stringResource(R.string.rate_badge_auto)
                },
                badgeColor = if (egpIsManual) manualColor else autoColor,
                value = egpRateText,
                onValueChange = onEgpRateChanged,
                isLoading = rateFetchStatus is RateFetchStatus.Loading,
                showRefreshAction = true,
                onRefreshClick = onRefreshEgpRate,
                testTagInput = "egp_rate_input",
                modifier = Modifier.weight(1f)
            )

            // Second card: USD -> SSP (Always manual & saved)
            RateInputTile(
                label = stringResource(R.string.rate_usd_ssp_label),
                badgeText = stringResource(R.string.rate_badge_saved),
                badgeColor = manualColor,
                value = sspRateText,
                onValueChange = onSspRateChanged,
                isLoading = false,
                showRefreshAction = false,
                onRefreshClick = {},
                testTagInput = "ssp_rate_input",
                modifier = Modifier.weight(1f)
            )
        }

        // Thin compact status strip + Clear All trigger
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 4.dp),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically
        ) {
            val statusText = when (rateFetchStatus) {
                RateFetchStatus.Loading -> stringResource(R.string.status_updating)
                is RateFetchStatus.AutoSuccess -> stringResource(
                    R.string.status_auto_updated,
                    rateFetchStatus.formattedTime
                )
                RateFetchStatus.ManualOverride -> stringResource(R.string.status_manual_override)
                is RateFetchStatus.Error -> if (rateFetchStatus.hasCachedRate) {
                    stringResource(R.string.status_offline_fallback)
                } else {
                    stringResource(R.string.status_offline_default)
                }
                RateFetchStatus.Idle -> stringResource(R.string.rate_prefix) + " EGP / SSP"
            }

            val dotColor = when (rateFetchStatus) {
                is RateFetchStatus.AutoSuccess -> autoColor
                RateFetchStatus.ManualOverride -> manualColor
                is RateFetchStatus.Error -> errorColor
                RateFetchStatus.Loading -> MaterialTheme.colorScheme.primary
                RateFetchStatus.Idle -> MaterialTheme.colorScheme.onSurfaceVariant
            }

            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.weight(1f)
            ) {
                Box(
                    modifier = Modifier
                        .size(7.dp)
                        .clip(CircleShape)
                        .background(dotColor)
                )
                Text(
                    text = statusText,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Clear all button (keeps 48dp touch height without inflating visual height)
            if (hasAnyAmount) {
                Row(
                    modifier = Modifier
                        .minimumInteractiveComponentSize()
                        .clip(RoundedCornerShape(10.dp))
                        .clickable(onClick = onClearAll)
                        .padding(horizontal = 8.dp, vertical = 4.dp)
                        .testTag("clear_all_button"),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                ) {
                    Icon(
                        imageVector = Icons.Rounded.Backspace,
                        contentDescription = stringResource(R.string.action_clear_all_desc),
                        tint = MaterialTheme.colorScheme.error,
                        modifier = Modifier.size(14.dp)
                    )
                    Text(
                        text = stringResource(R.string.action_clear_all),
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.error
                    )
                }
            }
        }
    }
}

@Composable
private fun RateInputTile(
    label: String,
    badgeText: String,
    badgeColor: Color,
    value: String,
    onValueChange: (String) -> Unit,
    isLoading: Boolean,
    showRefreshAction: Boolean,
    onRefreshClick: () -> Unit,
    testTagInput: String,
    modifier: Modifier = Modifier
) {
    var isFocused by remember { mutableStateOf(false) }
    val visualTransformation = remember { ThousandSeparatorVisualTransformation() }

    val borderColor by animateColorAsState(
        targetValue = if (isFocused) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(180),
        label = "rate_tile_border"
    )
    val bgColor by animateColorAsState(
        targetValue = if (isFocused) {
            MaterialTheme.colorScheme.surface
        } else {
            MaterialTheme.colorScheme.surfaceContainerLow
        },
        animationSpec = tween(180),
        label = "rate_tile_bg"
    )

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

    Surface(
        modifier = modifier
            .clip(RoundedCornerShape(16.dp))
            .border(
                width = if (isFocused) 1.5.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(16.dp)
            ),
        color = bgColor,
        tonalElevation = if (isFocused) 3.dp else 1.dp,
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(start = 12.dp, end = 4.dp, top = 8.dp, bottom = 8.dp)
        ) {
            // Top label + tiny badge
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(end = 8.dp),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = label,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier.weight(1f)
                )
                Spacer(modifier = Modifier.width(4.dp))
                Box(
                    modifier = Modifier
                        .clip(RoundedCornerShape(6.dp))
                        .background(badgeColor.copy(alpha = 0.14f))
                        .padding(horizontal = 6.dp, vertical = 2.dp)
                ) {
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall,
                        color = badgeColor,
                        maxLines = 1
                    )
                }
            }

            Spacer(modifier = Modifier.height(2.dp))

            // Editable rate field + optional refresh icon button (full 48dp target)
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        visualTransformation = visualTransformation,
                        textStyle = NumericRateStyle.copy(
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(MaterialTheme.colorScheme.primary),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .onFocusChanged { isFocused = it.isFocused }
                            .testTag(testTagInput),
                        decorationBox = { innerTextField ->
                            Box(
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (value.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.rate_placeholder_enter),
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )
                }

                if (showRefreshAction) {
                    IconButton(
                        onClick = onRefreshClick,
                        enabled = !isLoading,
                        modifier = Modifier.testTag("refresh_egp_rate_button")
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = stringResource(R.string.action_refresh_rate),
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier
                                .size(20.dp)
                                .rotate(if (isLoading) spinAngle else 0f)
                        )
                    }
                } else {
                    // Subtle non-intrusive visual hint that SSP rate is always manual
                    Box(
                        modifier = Modifier
                            .size(48.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Edit,
                            contentDescription = null,
                            tint = badgeColor.copy(alpha = 0.7f),
                            modifier = Modifier.size(16.dp)
                        )
                    }
                }
            }
        }
    }
}
