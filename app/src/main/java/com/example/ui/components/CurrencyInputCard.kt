package com.example.ui.components

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.minimumInteractiveComponentSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.domain.CurrencyInfo
import com.example.domain.CurrencyMath
import com.example.domain.RateMode
import com.example.domain.ThousandSeparatorVisualTransformation
import com.example.ui.theme.NumericAmountStyle
import com.example.ui.theme.StatusAutoDark
import com.example.ui.theme.StatusAutoLight
import com.example.ui.theme.StatusManualDark
import com.example.ui.theme.StatusManualLight

@Composable
fun CurrencyInputCard(
    info: CurrencyInfo,
    isBase: Boolean,
    rateMode: RateMode,
    relativeRateText: String,
    value: String,
    isActiveSource: Boolean,
    canRemove: Boolean,
    isDarkTheme: Boolean,
    onValueChange: (String) -> Unit,
    onFocused: () -> Unit,
    onRateBadgeClicked: () -> Unit,
    onCopyClicked: (String) -> Unit,
    onRemoveClicked: () -> Unit,
    modifier: Modifier = Modifier
) {
    val focusRequester = remember { FocusRequester() }
    var isFocused by remember { mutableStateOf(false) }
    val visualTransformation = remember { ThousandSeparatorVisualTransformation() }
    val tapSource = remember { MutableInteractionSource() }

    val autoColor = if (isDarkTheme) StatusAutoDark else StatusAutoLight
    val manualColor = if (isDarkTheme) StatusManualDark else StatusManualLight
    val accent = info.accentColor

    val highlighted = isFocused || isActiveSource
    val borderColor by animateColorAsState(
        targetValue = if (highlighted) accent else MaterialTheme.colorScheme.outlineVariant,
        animationSpec = tween(180),
        label = "currency_card_border"
    )
    val bgTint by animateColorAsState(
        targetValue = if (isFocused) accent.copy(alpha = 0.06f) else Color.Transparent,
        animationSpec = tween(180),
        label = "currency_card_tint"
    )

    val tagPrefix = info.code.lowercase()

    Surface(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(22.dp))
            .border(
                width = if (highlighted) 2.dp else 1.dp,
                color = borderColor,
                shape = RoundedCornerShape(22.dp)
            )
            .clickable(interactionSource = tapSource, indication = null) {
                focusRequester.requestFocus()
            }
            .testTag("${tagPrefix}_card"),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = if (isFocused) 4.dp else 1.dp,
        shape = RoundedCornerShape(22.dp)
    ) {
        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .background(bgTint)
        ) {
            val isCompact = maxHeight < 118.dp
            val isSpacious = maxHeight > 220.dp
            val verticalPad = when {
                isCompact -> 6.dp
                isSpacious -> 18.dp
                else -> 12.dp
            }
            val displayedLength = CurrencyMath.formatWithCommas(value).length
            val amountFontSize = computeResponsiveFontSize(
                length = displayedLength,
                isCompact = isCompact,
                isSpacious = isSpacious
            )

            Column(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp, vertical = verticalPad),
                verticalArrangement = Arrangement.SpaceBetween
            ) {
                // Header row: Badge + Code + Name + Rate pill + Copy / Remove buttons
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        CurrencyBadge(
                            code = info.code,
                            size = when {
                                isCompact -> 26.dp
                                isSpacious -> 38.dp
                                else -> 32.dp
                            }
                        )

                        Column(verticalArrangement = Arrangement.Center) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(6.dp)
                            ) {
                                Text(
                                    text = info.code,
                                    style = if (isCompact) {
                                        MaterialTheme.typography.titleSmall
                                    } else {
                                        MaterialTheme.typography.titleMedium
                                    },
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1
                                )

                                if (isBase) {
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(accent.copy(alpha = 0.14f))
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                    ) {
                                        Text(
                                            text = stringResource(R.string.badge_base),
                                            style = MaterialTheme.typography.labelSmall,
                                            color = accent,
                                            maxLines = 1
                                        )
                                    }
                                } else {
                                    val pillColor = if (rateMode == RateMode.AUTO) autoColor else manualColor
                                    val rateLabel = buildString {
                                        append(
                                            if (rateMode == RateMode.AUTO) {
                                                stringResource(R.string.badge_auto)
                                            } else {
                                                stringResource(R.string.badge_manual)
                                            }
                                        )
                                        if (relativeRateText.isNotEmpty()) {
                                            append(" · ")
                                            append(CurrencyMath.formatWithCommas(relativeRateText))
                                        }
                                    }
                                    Box(
                                        modifier = Modifier
                                            .minimumInteractiveComponentSize()
                                            .clip(RoundedCornerShape(6.dp))
                                            .background(pillColor.copy(alpha = 0.14f))
                                            .clickable(onClick = onRateBadgeClicked)
                                            .padding(horizontal = 6.dp, vertical = 2.dp)
                                            .testTag("${tagPrefix}_rate_badge"),
                                        contentAlignment = Alignment.Center
                                    ) {
                                        Text(
                                            text = rateLabel,
                                            style = MaterialTheme.typography.labelSmall,
                                            color = pillColor,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                    }
                                }
                            }

                            if (!isCompact) {
                                Text(
                                    text = info.name,
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.CenterVertically) {
                        if (value.isNotEmpty()) {
                            IconButton(
                                onClick = { onCopyClicked(value) },
                                modifier = Modifier.testTag("${tagPrefix}_copy_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.ContentCopy,
                                    contentDescription = stringResource(R.string.action_copy),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.size(18.dp)
                                )
                            }
                        }

                        if (canRemove) {
                            IconButton(
                                onClick = onRemoveClicked,
                                modifier = Modifier.testTag("${tagPrefix}_remove_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Rounded.Close,
                                    contentDescription = stringResource(R.string.action_remove),
                                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.72f),
                                    modifier = Modifier.size(19.dp)
                                )
                            }
                        }
                    }
                }

                // Giant full-width numeric input field
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BasicTextField(
                        value = value,
                        onValueChange = onValueChange,
                        singleLine = true,
                        visualTransformation = visualTransformation,
                        textStyle = NumericAmountStyle.copy(
                            fontSize = amountFontSize,
                            lineHeight = (amountFontSize.value + 6f).sp,
                            color = if (value.isEmpty()) {
                                MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                            } else {
                                MaterialTheme.colorScheme.onSurface
                            },
                            textAlign = TextAlign.Start
                        ),
                        cursorBrush = SolidColor(accent),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .onFocusChanged { state ->
                                isFocused = state.isFocused
                                if (state.isFocused) onFocused()
                            }
                            .testTag("${tagPrefix}_amount_input"),
                        decorationBox = { innerTextField ->
                            Box(
                                modifier = Modifier.fillMaxWidth(),
                                contentAlignment = Alignment.CenterStart
                            ) {
                                if (value.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.zero_placeholder),
                                        style = NumericAmountStyle.copy(
                                            fontSize = amountFontSize,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.28f)
                                        ),
                                        maxLines = 1
                                    )
                                }
                                innerTextField()
                            }
                        }
                    )

                    if (!isCompact) {
                        Text(
                            text = info.symbol,
                            style = if (isSpacious) {
                                MaterialTheme.typography.titleLarge
                            } else {
                                MaterialTheme.typography.titleMedium
                            },
                            color = accent.copy(alpha = 0.72f),
                            maxLines = 1
                        )
                    }
                }
            }
        }
    }
}

private fun computeResponsiveFontSize(length: Int, isCompact: Boolean, isSpacious: Boolean): TextUnit {
    val base = when {
        isCompact -> 30f
        isSpacious -> 54f
        else -> 44f
    }
    return when {
        length <= 7 -> base.sp
        length <= 9 -> (base * 0.86f).sp
        length <= 12 -> (base * 0.72f).sp
        length <= 15 -> (base * 0.58f).sp
        length <= 18 -> (base * 0.49f).sp
        else -> (base * 0.42f).sp
    }
}
