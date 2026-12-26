package com.example.widget

import android.app.Activity
import android.appwidget.AppWidgetManager
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Opacity
import androidx.compose.material.icons.rounded.Refresh
import androidx.compose.material3.Button
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.R
import com.example.data.RatePreferencesRepository
import com.example.data.SavedConverterState
import com.example.domain.CurrencyCatalog
import com.example.domain.CurrencyMath
import com.example.domain.RateMode
import com.example.ui.components.CurrencyBadge
import com.example.ui.theme.MyApplicationTheme
import com.example.ui.theme.NumericAmountStyle
import com.example.ui.theme.NumericRateStyle
import com.example.ui.theme.StatusAutoDark
import com.example.ui.theme.StatusAutoLight
import com.example.ui.theme.StatusManualDark
import com.example.ui.theme.StatusManualLight
import kotlinx.coroutines.launch
import kotlin.math.roundToInt

class WidgetConfigureActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val appWidgetId = intent?.extras?.getInt(
            AppWidgetManager.EXTRA_APPWIDGET_ID,
            AppWidgetManager.INVALID_APPWIDGET_ID
        ) ?: AppWidgetManager.INVALID_APPWIDGET_ID

        // Cancel by default unless user taps Save
        setResult(Activity.RESULT_CANCELED, Intent().putExtra(AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId))

        val prefs = RatePreferencesRepository(applicationContext)

        setContent {
            MyApplicationTheme {
                val scope = rememberCoroutineScope()
                var savedState by remember { mutableStateOf<SavedConverterState?>(null) }
                var opacity by remember { mutableFloatStateOf(0.96f) }

                LaunchedEffect(Unit) {
                    val loaded = prefs.loadState()
                    savedState = loaded
                    opacity = loaded.widgetOpacity
                }

                val currentState = savedState
                if (currentState != null) {
                    val effectiveRates = remember(currentState) { prefs.effectiveRatesFor(currentState) }
                    LiveOpacityPreviewScreen(
                        state = currentState,
                        effectiveRates = effectiveRates,
                        opacity = opacity,
                        onOpacityChange = { opacity = it },
                        onCancel = { finish() },
                        onSave = {
                            scope.launch {
                                prefs.saveWidgetOpacity(opacity)
                                FxWidgetProvider.updateAllWidgetsNow(applicationContext)
                                val resultIntent = Intent().putExtra(
                                    AppWidgetManager.EXTRA_APPWIDGET_ID,
                                    appWidgetId
                                )
                                setResult(Activity.RESULT_OK, resultIntent)
                                finish()
                            }
                        }
                    )
                }
            }
        }
    }
}

@Composable
private fun LiveOpacityPreviewScreen(
    state: SavedConverterState,
    effectiveRates: Map<String, String>,
    opacity: Float,
    onOpacityChange: (Float) -> Unit,
    onCancel: () -> Unit,
    onSave: () -> Unit
) {
    val isDark = isSystemInDarkTheme()
    val autoColor = if (isDark) StatusAutoDark else StatusAutoLight
    val manualColor = if (isDark) StatusManualDark else StatusManualLight

    val shellColor = MaterialTheme.colorScheme.background.copy(alpha = opacity)
    val cardColor = MaterialTheme.colorScheme.surface.copy(alpha = opacity)
    val pillColor = MaterialTheme.colorScheme.surfaceContainerLow.copy(alpha = opacity)
    val borderAlpha = (opacity * 0.85f + 0.15f).coerceIn(0.20f, 1.0f)
    val borderColor = MaterialTheme.colorScheme.outlineVariant.copy(alpha = borderAlpha)

    val baseCode = if ("USD" in state.activeCodes) "USD" else state.activeCodes.firstOrNull() ?: "USD"
    val nonBaseCodes = state.activeCodes.filter { it != baseCode }
    val cardCount = state.activeCodes.size.coerceAtLeast(1)
    val previewHeight = when (cardCount) {
        2 -> 250.dp
        3 -> 320.dp
        else -> 380.dp
    }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .windowInsetsPadding(WindowInsets.safeDrawing)
            .padding(horizontal = 18.dp, vertical = 20.dp)
    ) {
        // 1:1 live mirror preview of the widget floating right over the user's real wallpaper
        Box(
            modifier = Modifier
                .align(Alignment.Center)
                .padding(bottom = 110.dp)
                .widthIn(max = 420.dp)
                .fillMaxWidth()
                .height(previewHeight)
                .clip(RoundedCornerShape(24.dp))
                .background(shellColor)
                .border(1.5.dp, borderColor, RoundedCornerShape(24.dp))
                .padding(12.dp)
                .testTag("widget_live_preview")
        ) {
            Column(
                modifier = Modifier.fillMaxSize(),
                verticalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                // Header mirror
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.app_name),
                        style = MaterialTheme.typography.titleMedium,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Icon(
                            imageVector = Icons.Rounded.Opacity,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(18.dp)
                        )
                        Icon(
                            imageVector = Icons.Rounded.Refresh,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(19.dp)
                        )
                        Box(
                            modifier = Modifier
                                .size(26.dp)
                                .clip(CircleShape)
                                .background(MaterialTheme.colorScheme.primary),
                            contentAlignment = Alignment.Center
                        ) {
                            Icon(
                                imageVector = Icons.Rounded.Add,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onPrimary,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }

                // Rate pills mirror
                if (nonBaseCodes.isNotEmpty()) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        nonBaseCodes.take(2).forEach { code ->
                            val mode = state.modes[code] ?: RateMode.AUTO
                            val rel = CurrencyMath.relativeRate(baseCode, code, effectiveRates)
                            val modeColor = if (mode == RateMode.AUTO) autoColor else manualColor
                            Column(
                                modifier = Modifier
                                    .weight(1f)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(pillColor)
                                    .border(1.dp, borderColor, RoundedCornerShape(12.dp))
                                    .padding(horizontal = 8.dp, vertical = 5.dp)
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(4.dp)
                                ) {
                                    Text(
                                        text = "$baseCode/$code",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1
                                    )
                                    Text(
                                        text = if (mode == RateMode.AUTO) {
                                            stringResource(R.string.badge_auto)
                                        } else {
                                            stringResource(R.string.badge_manual)
                                        },
                                        style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                        color = modeColor,
                                        maxLines = 1
                                    )
                                }
                                Text(
                                    text = if (rel.isNotEmpty()) CurrencyMath.formatWithCommas(rel) else "—",
                                    style = NumericRateStyle.copy(
                                        fontSize = 13.sp,
                                        color = MaterialTheme.colorScheme.onSurface
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }
                        }
                    }
                }

                // Equal-height currency cards mirror
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .weight(1f),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    state.activeCodes.forEach { code ->
                        val info = CurrencyCatalog.get(code)
                        val isBase = code == baseCode
                        val mode = state.modes[code] ?: RateMode.AUTO
                        val rawVal = state.amounts[code].orEmpty()
                        val displayVal = if (rawVal.isEmpty()) "0" else CurrencyMath.formatWithCommas(rawVal)
                        val rel = if (isBase) "" else CurrencyMath.relativeRate(baseCode, code, effectiveRates)
                        val badgeColor = when {
                            isBase -> info.accentColor
                            mode == RateMode.AUTO -> autoColor
                            else -> manualColor
                        }
                        val badgeText = when {
                            isBase -> stringResource(R.string.badge_base)
                            mode == RateMode.AUTO -> stringResource(R.string.badge_auto) +
                                if (rel.isNotEmpty()) " · ${CurrencyMath.formatWithCommas(rel)}" else ""
                            else -> stringResource(R.string.badge_manual) +
                                if (rel.isNotEmpty()) " · ${CurrencyMath.formatWithCommas(rel)}" else ""
                        }

                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .weight(1f)
                                .clip(RoundedCornerShape(16.dp))
                                .background(cardColor)
                                .border(1.dp, borderColor, RoundedCornerShape(16.dp))
                                .padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    CurrencyBadge(code = code, size = 22.dp)
                                    Text(
                                        text = code,
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Box(
                                        modifier = Modifier
                                            .clip(RoundedCornerShape(5.dp))
                                            .background(badgeColor.copy(alpha = 0.14f))
                                            .padding(horizontal = 5.dp, vertical = 1.dp)
                                    ) {
                                        Text(
                                            text = badgeText,
                                            style = MaterialTheme.typography.labelSmall.copy(fontSize = 8.sp),
                                            color = badgeColor,
                                            maxLines = 1
                                        )
                                    }
                                }
                                if (state.activeCodes.size > 2) {
                                    Icon(
                                        imageVector = Icons.Rounded.Close,
                                        contentDescription = null,
                                        tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.6f),
                                        modifier = Modifier.size(14.dp)
                                    )
                                }
                            }

                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Text(
                                    text = displayVal,
                                    style = NumericAmountStyle.copy(
                                        fontSize = if (cardCount <= 2) 28.sp else 21.sp,
                                        color = if (rawVal.isEmpty()) {
                                            MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.35f)
                                        } else {
                                            MaterialTheme.colorScheme.onSurface
                                        }
                                    ),
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis,
                                    modifier = Modifier.weight(1f)
                                )
                                Text(
                                    text = info.symbol,
                                    style = MaterialTheme.typography.labelLarge,
                                    color = info.accentColor.copy(alpha = 0.78f)
                                )
                            }
                        }
                    }
                }
            }
        }

        // Bottom minimal floating opacity control dock (no explanatory text)
        Surface(
            shape = RoundedCornerShape(24.dp),
            color = MaterialTheme.colorScheme.surface.copy(alpha = 0.94f),
            tonalElevation = 8.dp,
            shadowElevation = 6.dp,
            modifier = Modifier
                .align(Alignment.BottomCenter)
                .widthIn(max = 460.dp)
                .fillMaxWidth()
                .border(
                    1.dp,
                    MaterialTheme.colorScheme.outlineVariant,
                    RoundedCornerShape(24.dp)
                )
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 18.dp, vertical = 14.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Text(
                        text = stringResource(R.string.label_opacity),
                        style = MaterialTheme.typography.titleSmall,
                        color = MaterialTheme.colorScheme.onSurface
                    )
                    Text(
                        text = "${(opacity * 100f).roundToInt()}%",
                        style = NumericRateStyle.copy(
                            fontSize = 15.sp,
                            fontWeight = FontWeight.Bold,
                            color = MaterialTheme.colorScheme.primary
                        )
                    )
                }

                Slider(
                    value = opacity,
                    onValueChange = onOpacityChange,
                    valueRange = 0.10f..1.0f,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("widget_opacity_slider")
                )

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.End,
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    TextButton(
                        onClick = onCancel,
                        modifier = Modifier.testTag("widget_opacity_cancel")
                    ) {
                        Text(stringResource(R.string.action_cancel))
                    }
                    Spacer(modifier = Modifier.width(8.dp))
                    Button(
                        onClick = onSave,
                        modifier = Modifier.testTag("widget_opacity_save")
                    ) {
                        Text(stringResource(R.string.action_save))
                    }
                }
            }
        }
    }
}
