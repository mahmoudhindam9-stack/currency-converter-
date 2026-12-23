package com.example.ui

import android.content.ClipData
import androidx.compose.foundation.background
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.platform.ClipEntry
import androidx.compose.ui.platform.LocalClipboard
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.R
import com.example.domain.CurrencyMath
import com.example.domain.CurrencyType
import com.example.ui.components.CurrencyInputCard
import com.example.ui.components.TopRateBar
import com.example.ui.theme.EgpAccent
import com.example.ui.theme.SspAccent
import com.example.ui.theme.UsdAccent
import kotlinx.coroutines.launch

@Composable
fun ConverterScreen(
    viewModel: ConverterViewModel,
    modifier: Modifier = Modifier
) {
    val uiState by viewModel.uiState.collectAsStateWithLifecycle()
    val snackbarHostState = remember { SnackbarHostState() }
    val coroutineScope = rememberCoroutineScope()
    val clipboard = LocalClipboard.current
    val isDarkTheme = isSystemInDarkTheme()

    val copiedFormat = stringResource(R.string.copied_snackbar)
    val onCopyValue: (String, String) -> Unit = { plainValue, code ->
        val formatted = CurrencyMath.formatWithCommas(plainValue)
        coroutineScope.launch {
            clipboard.setClipEntry(
                ClipEntry(ClipData.newPlainText(code, plainValue))
            )
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = String.format(copiedFormat, "$formatted $code"),
                duration = SnackbarDuration.Short
            )
        }
    }

    val backdropBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkTheme) 0.25f else 0.42f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
        )
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Rtl) {
        Scaffold(
            modifier = modifier.fillMaxSize(),
            containerColor = MaterialTheme.colorScheme.background,
            contentWindowInsets = WindowInsets(0, 0, 0, 0),
            snackbarHost = { SnackbarHost(hostState = snackbarHostState) }
        ) { innerPadding ->
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(backdropBrush)
                    .padding(innerPadding)
                    .windowInsetsPadding(WindowInsets.safeDrawing)
                    .imePadding(),
                contentAlignment = Alignment.TopCenter
            ) {
                // Single-page, ZERO-SCROLL layout: top bar + 3 equal weight(1f) full-width boxes
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TopRateBar(
                        egpRateText = uiState.egpRateText,
                        sspRateText = uiState.sspRateText,
                        egpIsManual = uiState.egpIsManual,
                        rateFetchStatus = uiState.rateFetchStatus,
                        hasAnyAmount = uiState.hasAnyAmount,
                        isDarkTheme = isDarkTheme,
                        onEgpRateChanged = viewModel::onEgpRateChanged,
                        onSspRateChanged = viewModel::onSspRateChanged,
                        onRefreshEgpRate = viewModel::onRefreshEgpRateClicked,
                        onClearAll = viewModel::clearAllAmounts
                    )

                    // Stacked 3 full-width currency boxes filling all remaining screen height
                    Box(
                        modifier = Modifier
                            .fillMaxWidth()
                            .weight(1f)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            CurrencyInputCard(
                                currency = CurrencyType.USD,
                                name = stringResource(R.string.currency_usd_name),
                                code = stringResource(R.string.currency_usd_code),
                                symbol = stringResource(R.string.currency_usd_symbol),
                                accentColor = if (isDarkTheme) MaterialTheme.colorScheme.primary else UsdAccent,
                                value = uiState.usdText,
                                isActiveSource = uiState.activeCurrency == CurrencyType.USD,
                                missingRateHint = null,
                                onValueChange = { viewModel.onAmountChanged(CurrencyType.USD, it) },
                                onFocused = { viewModel.onAmountFocused(CurrencyType.USD) },
                                onCopyClicked = { onCopyValue(it, "USD") },
                                onClearClicked = viewModel::clearAllAmounts,
                                modifier = Modifier.weight(1f)
                            )

                            CurrencyInputCard(
                                currency = CurrencyType.SSP,
                                name = stringResource(R.string.currency_ssp_name),
                                code = stringResource(R.string.currency_ssp_code),
                                symbol = stringResource(R.string.currency_ssp_symbol),
                                accentColor = if (isDarkTheme) MaterialTheme.colorScheme.secondary else SspAccent,
                                value = uiState.sspText,
                                isActiveSource = uiState.activeCurrency == CurrencyType.SSP,
                                missingRateHint = if (!uiState.hasValidSspRate) {
                                    stringResource(R.string.hint_enter_ssp_rate)
                                } else {
                                    null
                                },
                                onValueChange = { viewModel.onAmountChanged(CurrencyType.SSP, it) },
                                onFocused = { viewModel.onAmountFocused(CurrencyType.SSP) },
                                onCopyClicked = { onCopyValue(it, "SSP") },
                                onClearClicked = viewModel::clearAllAmounts,
                                modifier = Modifier.weight(1f)
                            )

                            CurrencyInputCard(
                                currency = CurrencyType.EGP,
                                name = stringResource(R.string.currency_egp_name),
                                code = stringResource(R.string.currency_egp_code),
                                symbol = stringResource(R.string.currency_egp_symbol),
                                accentColor = if (isDarkTheme) MaterialTheme.colorScheme.tertiary else EgpAccent,
                                value = uiState.egpText,
                                isActiveSource = uiState.activeCurrency == CurrencyType.EGP,
                                missingRateHint = if (!uiState.hasValidEgpRate) {
                                    stringResource(R.string.hint_enter_egp_rate)
                                } else {
                                    null
                                },
                                onValueChange = { viewModel.onAmountChanged(CurrencyType.EGP, it) },
                                onFocused = { viewModel.onAmountFocused(CurrencyType.EGP) },
                                onCopyClicked = { onCopyValue(it, "EGP") },
                                onClearClicked = viewModel::clearAllAmounts,
                                modifier = Modifier.weight(1f)
                            )
                        }

                        // Decorative vertical swap connector pills nestled cleanly over the gaps between cards
                        Column(
                            modifier = Modifier.fillMaxSize(),
                            verticalArrangement = Arrangement.SpaceEvenly,
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            ConnectorPip()
                            ConnectorPip()
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun ConnectorPip() {
    Surface(
        shape = CircleShape,
        color = MaterialTheme.colorScheme.surface,
        tonalElevation = 4.dp,
        shadowElevation = 2.dp,
        modifier = Modifier.size(26.dp)
    ) {
        Box(contentAlignment = Alignment.Center) {
            Icon(
                imageVector = Icons.Rounded.SwapVert,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.size(16.dp)
            )
        }
    }
}
