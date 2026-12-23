package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.data.ExchangeRateRepository
import com.example.data.RatePreferencesRepository
import com.example.ui.ConverterScreen
import com.example.ui.ConverterViewModel
import com.example.ui.theme.MyApplicationTheme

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
                        prefsRepository = prefsRepository
                    )
                )
                ConverterScreen(viewModel = converterViewModel)
            }
        }
    }
}
