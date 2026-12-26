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
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.SwapVert
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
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
import com.example.domain.CurrencyCatalog
import com.example.domain.CurrencyMath
import com.example.ui.components.AddCurrencyDialog
import com.example.ui.components.CurrencyInputCard
import com.example.ui.components.EditRateDialog
import com.example.ui.components.TopRateBar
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
    val removedFormat = stringResource(R.string.removed_snackbar)
    val undoLabel = stringResource(R.string.action_undo)

    val onCopyValue: (String, String) -> Unit = { plainValue, code ->
        val formatted = CurrencyMath.formatWithCommas(plainValue)
        coroutineScope.launch {
            clipboard.setClipEntry(ClipEntry(ClipData.newPlainText(code, plainValue)))
            snackbarHostState.currentSnackbarData?.dismiss()
            snackbarHostState.showSnackbar(
                message = String.format(copiedFormat, "$formatted $code"),
                duration = SnackbarDuration.Short
            )
        }
    }

    val onRemoveCurrency: (String) -> Unit = { code ->
        if (viewModel.removeCurrency(code)) {
            coroutineScope.launch {
                snackbarHostState.currentSnackbarData?.dismiss()
                val result = snackbarHostState.showSnackbar(
                    message = String.format(removedFormat, code),
                    actionLabel = undoLabel,
                    duration = SnackbarDuration.Short
                )
                if (result == SnackbarResult.ActionPerformed) {
                    viewModel.undoLastRemove()
                }
            }
        }
    }

    val relativeRates = remember(uiState.activeCodes, uiState.effectiveRatesPerUsd) {
        uiState.nonBaseCodes.associateWith { code -> uiState.displayRelativeRate(code) }
    }

    val backdropBrush = Brush.verticalGradient(
        colors = listOf(
            MaterialTheme.colorScheme.primaryContainer.copy(alpha = if (isDarkTheme) 0.25f else 0.42f),
            MaterialTheme.colorScheme.background,
            MaterialTheme.colorScheme.background
        )
    )

    CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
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
                Column(
                    modifier = Modifier
                        .fillMaxSize()
                        .widthIn(max = 600.dp)
                        .padding(horizontal = 14.dp, vertical = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(10.dp)
                ) {
                    TopRateBar(
                        baseCode = uiState.baseCode,
                        nonBaseCodes = uiState.nonBaseCodes,
                        modes = uiState.modes,
                        relativeRates = relativeRates,
                        isRefreshing = uiState.isRefreshing,
                        hasAnyAmount = uiState.hasAnyAmount,
                        isDarkTheme = isDarkTheme,
                        onRatePillClicked = viewModel::openEditRateDialog,
                        onAddClicked = viewModel::openAddCurrencyDialog,
                        onRefreshClicked = viewModel::onRefreshRatesClicked,
                        onClearClicked = viewModel::clearAllAmounts
                    )

                    // 2–5 currencies fill the full screen cleanly with zero scroll
                    if (uiState.activeCodes.size <= 5) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                        ) {
                            Column(
                                modifier = Modifier.fillMaxSize(),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                uiState.activeCodes.forEach { code ->
                                    val info = CurrencyCatalog.get(code)
                                    val isBase = code == uiState.baseCode
                                    CurrencyInputCard(
                                        info = info,
                                        isBase = isBase,
                                        rateMode = uiState.modeFor(code),
                                        relativeRateText = if (isBase) "" else relativeRates[code].orEmpty(),
                                        value = uiState.amounts[code].orEmpty(),
                                        isActiveSource = uiState.activeSourceCode == code,
                                        canRemove = uiState.canRemoveCurrency,
                                        isDarkTheme = isDarkTheme,
                                        onValueChange = { viewModel.onAmountChanged(code, it) },
                                        onFocused = { viewModel.onAmountFocused(code) },
                                        onRateBadgeClicked = { viewModel.openEditRateDialog(code) },
                                        onCopyClicked = { onCopyValue(it, code) },
                                        onRemoveClicked = { onRemoveCurrency(code) },
                                        modifier = Modifier.weight(1f)
                                    )
                                }
                            }

                            if (uiState.activeCodes.size in 2..4) {
                                Column(
                                    modifier = Modifier.fillMaxSize(),
                                    verticalArrangement = Arrangement.SpaceEvenly,
                                    horizontalAlignment = Alignment.CenterHorizontally
                                ) {
                                    repeat(uiState.activeCodes.size - 1) {
                                        ConnectorPip()
                                    }
                                }
                            }
                        }
                    } else {
                        // Seamless scrolling only when 6+ currencies are added so cards stay usable
                        LazyColumn(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f),
                            verticalArrangement = Arrangement.spacedBy(10.dp)
                        ) {
                            items(items = uiState.activeCodes, key = { it }) { code ->
                                val info = CurrencyCatalog.get(code)
                                val isBase = code == uiState.baseCode
                                CurrencyInputCard(
                                    info = info,
                                    isBase = isBase,
                                    rateMode = uiState.modeFor(code),
                                    relativeRateText = if (isBase) "" else relativeRates[code].orEmpty(),
                                    value = uiState.amounts[code].orEmpty(),
                                    isActiveSource = uiState.activeSourceCode == code,
                                    canRemove = uiState.canRemoveCurrency,
                                    isDarkTheme = isDarkTheme,
                                    onValueChange = { viewModel.onAmountChanged(code, it) },
                                    onFocused = { viewModel.onAmountFocused(code) },
                                    onRateBadgeClicked = { viewModel.openEditRateDialog(code) },
                                    onCopyClicked = { onCopyValue(it, code) },
                                    onRemoveClicked = { onRemoveCurrency(code) },
                                    modifier = Modifier.height(124.dp)
                                )
                            }
                        }
                    }
                }
            }
        }

        if (uiState.showAddDialog) {
            AddCurrencyDialog(
                activeCodes = uiState.activeCodes,
                onSelectCurrency = viewModel::addCurrency,
                onDismiss = viewModel::dismissAddCurrencyDialog
            )
        }

        val editCode = uiState.editingRateCode
        if (editCode != null && editCode != uiState.baseCode) {
            EditRateDialog(
                baseCode = uiState.baseCode,
                targetCode = editCode,
                initialMode = uiState.modeFor(editCode),
                currentRelativeRate = uiState.displayRelativeRate(editCode),
                liveRelativeRate = uiState.liveRelativeRate(editCode),
                onSave = { mode, rate -> viewModel.saveRateConfig(editCode, mode, rate) },
                onDismiss = viewModel::dismissEditRateDialog
            )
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
