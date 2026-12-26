package com.example.widget

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.RatePreferencesRepository
import com.example.data.SavedConverterState
import com.example.domain.CurrencyCatalog
import com.example.domain.CurrencyMath
import com.example.domain.RateMode
import com.example.domain.ThousandSeparatorVisualTransformation
import com.example.ui.components.AddCurrencyDialog
import com.example.ui.components.CurrencyBadge
import com.example.ui.components.EditRateDialog
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NumericAmountStyle
import com.example.ui.theme.NumericRateStyle
import kotlinx.coroutines.launch

class WidgetActionActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val initialMode = intent?.getStringExtra(EXTRA_MODE) ?: MODE_AMOUNT
        val initialCode = intent?.getStringExtra(EXTRA_CODE)?.uppercase().orEmpty()
        val prefs = RatePreferencesRepository(applicationContext)

        setContent {
            MyApplicationTheme {
                val scope = rememberCoroutineScope()
                var state by remember { mutableStateOf<SavedConverterState?>(null) }
                var mode by remember { mutableStateOf(initialMode) }
                var targetCode by remember { mutableStateOf(initialCode) }

                LaunchedEffect(Unit) {
                    state = prefs.loadState()
                }

                val currentState = state
                if (currentState != null) {
                    val effectiveRates = remember(currentState) { prefs.effectiveRatesFor(currentState) }
                    val baseCode = if ("USD" in currentState.activeCodes) "USD"
                    else currentState.activeCodes.firstOrNull() ?: "USD"

                    Box(
                        modifier = Modifier
                            .fillMaxSize()
                            .windowInsetsPadding(WindowInsets.safeDrawing)
                            .imePadding()
                            .clickable(
                                interactionSource = remember { MutableInteractionSource() },
                                indication = null
                            ) { finish() },
                        contentAlignment = Alignment.Center
                    ) {
                        when (mode) {
                            MODE_AMOUNT -> {
                                val resolvedCode = targetCode.takeIf { it in currentState.activeCodes }
                                    ?: currentState.activeCodes.first()
                                AmountOverlayPopup(
                                    code = resolvedCode,
                                    activeCodes = currentState.activeCodes,
                                    initialText = currentState.amounts[resolvedCode].orEmpty(),
                                    ratesPerUsd = effectiveRates,
                                    onClear = {
                                        scope.launch {
                                            val cleared = currentState.activeCodes.associateWith { "" }
                                            prefs.saveAmounts(cleared, null)
                                            FxWidgetProvider.updateAllWidgetsNow(applicationContext)
                                            finish()
                                        }
                                    },
                                    onDone = { enteredText ->
                                        scope.launch {
                                            val sanitized = CurrencyMath.sanitizeNumericInput(enteredText)
                                            if (sanitized.isEmpty()) {
                                                prefs.saveAmounts(currentState.activeCodes.associateWith { "" }, null)
                                            } else {
                                                val converted = CurrencyMath.convertAll(
                                                    sourceCode = resolvedCode,
                                                    sourceRawText = sanitized,
                                                    activeCodes = currentState.activeCodes,
                                                    ratesPerUsd = effectiveRates
                                                )
                                                prefs.saveAmounts(converted, resolvedCode)
                                            }
                                            FxWidgetProvider.updateAllWidgetsNow(applicationContext)
                                            finish()
                                        }
                                    }
                                )
                            }

                            MODE_ADD -> {
                                AddCurrencyDialog(
                                    activeCodes = currentState.activeCodes,
                                    onSelectCurrency = { newCode ->
                                        scope.launch {
                                            val upper = newCode.uppercase()
                                            if (upper in currentState.activeCodes) {
                                                finish()
                                                return@launch
                                            }
                                            val hasLive = currentState.cachedLiveRatesPerUsd[upper]?.isNotEmpty() == true
                                            val assignedMode = currentState.modes[upper]
                                                ?: if (hasLive) RateMode.AUTO else RateMode.MANUAL
                                            val updatedCodes = currentState.activeCodes + upper
                                            val updatedModes = currentState.modes + (upper to assignedMode)
                                            val nextState = currentState.copy(
                                                activeCodes = updatedCodes,
                                                modes = updatedModes
                                            )
                                            prefs.saveActiveCodes(updatedCodes)
                                            prefs.saveModes(updatedModes)

                                            val nextRates = prefs.effectiveRatesFor(nextState)
                                            val src = nextState.activeSourceCode
                                            if (src != null && src in updatedCodes) {
                                                val srcText = nextState.amounts[src].orEmpty()
                                                if (srcText.isNotEmpty()) {
                                                    val converted = CurrencyMath.convertAll(
                                                        src, srcText, updatedCodes, nextRates
                                                    )
                                                    prefs.saveAmounts(converted, src)
                                                }
                                            }
                                            FxWidgetProvider.updateAllWidgetsNow(applicationContext)

                                            val needsManualRate =
                                                (assignedMode == RateMode.MANUAL && nextState.manualRatesPerUsd[upper].isNullOrEmpty()) ||
                                                    (assignedMode == RateMode.AUTO && !hasLive)

                                            if (needsManualRate && upper != baseCode) {
                                                state = nextState
                                                targetCode = upper
                                                mode = MODE_RATE
                                            } else {
                                                finish()
                                            }
                                        }
                                    },
                                    onDismiss = { finish() }
                                )
                            }

                            MODE_RATE -> {
                                val resolvedCode = targetCode.takeIf { it.isNotEmpty() && it != baseCode }
                                    ?: currentState.activeCodes.firstOrNull { it != baseCode }
                                if (resolvedCode == null) {
                                    finish()
                                } else {
                                    val combinedLive = HashMap<String, String>(currentState.cachedLiveRatesPerUsd)
                                    val baseRate = if (baseCode == "USD") "1" else effectiveRates[baseCode].orEmpty()
                                    if (baseRate.isNotEmpty()) combinedLive[baseCode] = baseRate
                                    val liveRel = CurrencyMath.relativeRate(baseCode, resolvedCode, combinedLive)
                                    val curRel = CurrencyMath.relativeRate(baseCode, resolvedCode, effectiveRates)

                                    EditRateDialog(
                                        baseCode = baseCode,
                                        targetCode = resolvedCode,
                                        initialMode = currentState.modes[resolvedCode] ?: RateMode.AUTO,
                                        currentRelativeRate = curRel,
                                        liveRelativeRate = liveRel,
                                        onSave = { selectedMode, enteredRate ->
                                            scope.launch {
                                                val updatedModes = currentState.modes + (resolvedCode to selectedMode)
                                                val updatedManual = if (selectedMode == RateMode.MANUAL) {
                                                    val usdRate = CurrencyMath.toUsdRate(
                                                        baseCode = baseCode,
                                                        enteredRateText = CurrencyMath.sanitizeNumericInput(enteredRate, 6),
                                                        ratesPerUsd = effectiveRates
                                                    )
                                                    if (usdRate.isNotEmpty()) {
                                                        currentState.manualRatesPerUsd + (resolvedCode to usdRate)
                                                    } else {
                                                        currentState.manualRatesPerUsd - resolvedCode
                                                    }
                                                } else {
                                                    currentState.manualRatesPerUsd
                                                }
                                                val nextState = currentState.copy(
                                                    modes = updatedModes,
                                                    manualRatesPerUsd = updatedManual
                                                )
                                                prefs.saveModes(updatedModes)
                                                prefs.saveManualRates(updatedManual)

                                                val src = nextState.activeSourceCode
                                                if (src != null && src in nextState.activeCodes) {
                                                    val srcText = nextState.amounts[src].orEmpty()
                                                    if (srcText.isNotEmpty()) {
                                                        val converted = CurrencyMath.convertAll(
                                                            src,
                                                            srcText,
                                                            nextState.activeCodes,
                                                            prefs.effectiveRatesFor(nextState)
                                                        )
                                                        prefs.saveAmounts(converted, src)
                                                    }
                                                }
                                                FxWidgetProvider.updateAllWidgetsNow(applicationContext)
                                                finish()
                                            }
                                        },
                                        onDismiss = { finish() }
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    companion object {
        const val EXTRA_MODE = "extra_mode"
        const val EXTRA_CODE = "extra_code"
        const val MODE_AMOUNT = "amount"
        const val MODE_RATE = "rate"
        const val MODE_ADD = "add"
    }
}

@Composable
private fun AmountOverlayPopup(
    code: String,
    activeCodes: List<String>,
    initialText: String,
    ratesPerUsd: Map<String, String>,
    onClear: () -> Unit,
    onDone: (String) -> Unit
) {
    val info = remember(code) { CurrencyCatalog.get(code) }
    var text by remember(code) { mutableStateOf(initialText) }
    val focusRequester = remember { FocusRequester() }
    val visualTransformation = remember { ThousandSeparatorVisualTransformation() }

    val previewMap = remember(text, ratesPerUsd, activeCodes) {
        CurrencyMath.convertAll(
            sourceCode = code,
            sourceRawText = text,
            activeCodes = activeCodes,
            ratesPerUsd = ratesPerUsd
        )
    }

    LaunchedEffect(Unit) {
        focusRequester.requestFocus()
    }

    Surface(
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 8.dp,
        shadowElevation = 8.dp,
        modifier = Modifier
            .padding(horizontal = 18.dp)
            .fillMaxWidth()
            .clickable(
                interactionSource = remember { MutableInteractionSource() },
                indication = null
            ) {}
            .testTag("widget_amount_popup")
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(18.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                CurrencyBadge(code = code, size = 32.dp)
                Text(
                    text = "${info.code} · ${info.name}",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onSurface,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis
                )
            }

            // Focused numeric input field
            Box(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(
                        MaterialTheme.colorScheme.surfaceContainerLow,
                        RoundedCornerShape(16.dp)
                    )
                    .border(2.dp, info.accentColor, RoundedCornerShape(16.dp))
                    .padding(horizontal = 14.dp, vertical = 12.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    BasicTextField(
                        value = text,
                        onValueChange = { text = CurrencyMath.sanitizeNumericInput(it, 6) },
                        singleLine = true,
                        visualTransformation = visualTransformation,
                        textStyle = NumericAmountStyle.copy(
                            fontSize = 32.sp,
                            color = MaterialTheme.colorScheme.onSurface
                        ),
                        cursorBrush = SolidColor(info.accentColor),
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Decimal,
                            imeAction = ImeAction.Done
                        ),
                        keyboardActions = KeyboardActions(onDone = { onDone(text) }),
                        modifier = Modifier
                            .weight(1f)
                            .focusRequester(focusRequester)
                            .testTag("widget_amount_input"),
                        decorationBox = { inner ->
                            Box(contentAlignment = Alignment.CenterStart) {
                                if (text.isEmpty()) {
                                    Text(
                                        text = stringResource(R.string.zero_placeholder),
                                        style = NumericAmountStyle.copy(
                                            fontSize = 32.sp,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.30f)
                                        )
                                    )
                                }
                                inner()
                            }
                        }
                    )
                    Text(
                        text = info.symbol,
                        style = MaterialTheme.typography.titleMedium,
                        color = info.accentColor
                    )
                }
            }

            // Instant live conversion preview for all other currencies
            val others = activeCodes.filterNot { it == code }
            if (others.isNotEmpty() && text.isNotEmpty()) {
                HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    others.forEach { otherCode ->
                        val otherInfo = CurrencyCatalog.get(otherCode)
                        val converted = previewMap[otherCode].orEmpty()
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(8.dp)
                            ) {
                                CurrencyBadge(code = otherCode, size = 22.dp)
                                Text(
                                    text = otherCode,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Text(
                                text = if (converted.isNotEmpty()) {
                                    "${CurrencyMath.formatWithCommas(converted)} ${otherInfo.symbol}"
                                } else {
                                    "—"
                                },
                                style = NumericRateStyle.copy(
                                    color = MaterialTheme.colorScheme.onSurface
                                ),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                }
            }

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End,
                verticalAlignment = Alignment.CenterVertically
            ) {
                TextButton(
                    onClick = onClear,
                    modifier = Modifier.testTag("widget_amount_clear")
                ) {
                    Text(stringResource(R.string.action_clear))
                }
                Spacer(modifier = Modifier.width(8.dp))
                Button(
                    onClick = { onDone(text) },
                    modifier = Modifier.testTag("widget_amount_done")
                ) {
                    Text(stringResource(R.string.action_done))
                }
            }
        }
    }
}
