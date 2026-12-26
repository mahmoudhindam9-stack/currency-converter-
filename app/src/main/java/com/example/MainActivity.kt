package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.compose.runtime.DisposableEffect
import com.example.data.ExchangeRateRepository
import com.example.data.RatePreferencesRepository
import com.example.ui.ConverterScreen
import com.example.ui.ConverterViewModel
import com.example.ui.theme.MyApplicationTheme
import com.example.widget.FxWidgetProvider

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        val rateRepository = ExchangeRateRepository()
        val prefsRepository = RatePreferencesRepository(applicationContext)

        setContent {
            MyApplicationTheme {
                val converterViewModel: ConverterViewModel = viewModel(
                    factory = ConverterViewModel.Factory(
                        rateRepository = rateRepository,
                        prefsRepository = prefsRepository,
                        onDataSynced = { FxWidgetProvider.triggerUpdateAll(applicationContext) }
                    )
                )

                val lifecycleOwner = LocalLifecycleOwner.current
                DisposableEffect(lifecycleOwner) {
                    val observer = LifecycleEventObserver { _, event ->
                        if (event == Lifecycle.Event.ON_RESUME) {
                            converterViewModel.syncFromStorage()
                        }
                    }
                    lifecycleOwner.lifecycle.addObserver(observer)
                    onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
                }

                ConverterScreen(viewModel = converterViewModel)
            }
        }
    }
}
