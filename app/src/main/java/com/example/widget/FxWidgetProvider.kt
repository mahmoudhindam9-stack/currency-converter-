package com.example.widget

import android.appwidget.AppWidgetManager
import android.appwidget.AppWidgetProvider
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.os.Bundle
import com.example.data.ExchangeRateRepository
import com.example.data.RatePreferencesRepository
import com.example.domain.CurrencyMath
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

class FxWidgetProvider : AppWidgetProvider() {

    override fun onUpdate(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetIds: IntArray
    ) {
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgetsNow(context, appWidgetManager, appWidgetIds)
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onAppWidgetOptionsChanged(
        context: Context,
        appWidgetManager: AppWidgetManager,
        appWidgetId: Int,
        newOptions: Bundle
    ) {
        super.onAppWidgetOptionsChanged(context, appWidgetManager, appWidgetId, newOptions)
        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                updateWidgetsNow(context, appWidgetManager, intArrayOf(appWidgetId))
            } finally {
                pendingResult.finish()
            }
        }
    }

    override fun onReceive(context: Context, intent: Intent) {
        super.onReceive(context, intent)
        val action = intent.action ?: return
        if (action !in listOf(ACTION_REFRESH, ACTION_CLEAR, ACTION_REMOVE_CURRENCY)) return

        val pendingResult = goAsync()
        CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
            try {
                val prefs = RatePreferencesRepository(context.applicationContext)
                when (action) {
                    ACTION_REFRESH -> {
                        val repo = ExchangeRateRepository()
                        val result = repo.fetchAllUsdRates()
                        result.onSuccess { fetched ->
                            prefs.saveLiveRatesCache(fetched.ratesPerUsd, fetched.fetchedAtEpochMs)
                            // Recompute persisted amounts against updated rates
                            val state = prefs.loadState()
                            val activeSource = state.activeSourceCode
                            if (activeSource != null && activeSource in state.activeCodes) {
                                val srcText = state.amounts[activeSource].orEmpty()
                                if (srcText.isNotEmpty()) {
                                    val updated = CurrencyMath.convertAll(
                                        sourceCode = activeSource,
                                        sourceRawText = srcText,
                                        activeCodes = state.activeCodes,
                                        ratesPerUsd = prefs.effectiveRatesFor(state)
                                    )
                                    prefs.saveAmounts(updated, activeSource)
                                }
                            }
                        }
                    }

                    ACTION_CLEAR -> {
                        val state = prefs.loadState()
                        prefs.saveAmounts(state.activeCodes.associateWith { "" }, null)
                    }

                    ACTION_REMOVE_CURRENCY -> {
                        val code = intent.getStringExtra(EXTRA_CURRENCY_CODE)?.uppercase()
                        val state = prefs.loadState()
                        if (code != null && state.activeCodes.size > 2 && code in state.activeCodes) {
                            val newCodes = state.activeCodes.filterNot { it == code }
                            val newSource = if (state.activeSourceCode == code) null else state.activeSourceCode
                            val newAmounts = if (newSource == null) {
                                newCodes.associateWith { "" }
                            } else {
                                val nextState = state.copy(activeCodes = newCodes, activeSourceCode = newSource)
                                CurrencyMath.convertAll(
                                    sourceCode = newSource,
                                    sourceRawText = state.amounts[newSource].orEmpty(),
                                    activeCodes = newCodes,
                                    ratesPerUsd = prefs.effectiveRatesFor(nextState)
                                )
                            }
                            prefs.saveActiveCodes(newCodes)
                            prefs.saveAmounts(newAmounts, newSource)
                        }
                    }
                }
                updateAllWidgetsNow(context.applicationContext)
            } finally {
                pendingResult.finish()
            }
        }
    }

    companion object {
        const val ACTION_REFRESH = "com.example.widget.ACTION_REFRESH"
        const val ACTION_CLEAR = "com.example.widget.ACTION_CLEAR"
        const val ACTION_REMOVE_CURRENCY = "com.example.widget.ACTION_REMOVE_CURRENCY"
        const val EXTRA_CURRENCY_CODE = "extra_currency_code"

        fun triggerUpdateAll(context: Context) {
            CoroutineScope(SupervisorJob() + Dispatchers.IO).launch {
                updateAllWidgetsNow(context.applicationContext)
            }
        }

        suspend fun updateAllWidgetsNow(context: Context) {
            val manager = AppWidgetManager.getInstance(context)
            val component = ComponentName(context, FxWidgetProvider::class.java)
            val ids = manager.getAppWidgetIds(component)
            if (ids.isNotEmpty()) {
                updateWidgetsNow(context, manager, ids)
            }
        }

        suspend fun updateWidgetsNow(
            context: Context,
            manager: AppWidgetManager,
            appWidgetIds: IntArray
        ) {
            val prefs = RatePreferencesRepository(context.applicationContext)
            val state = prefs.loadState()
            val effectiveRates = prefs.effectiveRatesFor(state)

            val isLandscape = context.resources.configuration.orientation ==
                Configuration.ORIENTATION_LANDSCAPE

            for (id in appWidgetIds) {
                val options = manager.getAppWidgetOptions(id)
                val widthDp = if (isLandscape) {
                    options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_WIDTH, 280)
                } else {
                    options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_WIDTH, 260)
                }.takeIf { it > 0 } ?: 260

                val heightDp = if (isLandscape) {
                    options.getInt(AppWidgetManager.OPTION_APPWIDGET_MIN_HEIGHT, 200)
                } else {
                    options.getInt(AppWidgetManager.OPTION_APPWIDGET_MAX_HEIGHT, 260)
                }.takeIf { it > 0 } ?: 260

                val remoteViews = WidgetRenderer.buildRemoteViews(
                    context = context,
                    appWidgetId = id,
                    state = state,
                    effectiveRates = effectiveRates,
                    widthDp = widthDp,
                    heightDp = heightDp
                )
                manager.updateAppWidget(id, remoteViews)
            }
        }
    }
}
