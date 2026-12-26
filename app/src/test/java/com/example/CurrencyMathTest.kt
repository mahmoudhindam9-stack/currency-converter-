package com.example

import androidx.compose.ui.text.AnnotatedString
import com.example.domain.CurrencyCatalog
import com.example.domain.CurrencyMath
import com.example.domain.ThousandSeparatorVisualTransformation
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class CurrencyMathTest {

    @Test
    fun sanitizeNumericInputHandlesUnicodeDigitsAndSeparators() {
        assertEquals("1234.56", CurrencyMath.sanitizeNumericInput("١٢٣٤٫٥٦"))
        assertEquals("0.75", CurrencyMath.sanitizeNumericInput(".75"))
        assertEquals("5", CurrencyMath.sanitizeNumericInput("05"))
        assertEquals("1000.25", CurrencyMath.sanitizeNumericInput("1,000.25"))
    }

    @Test
    fun convertAllFromUsdToSspEgpAndEur() {
        val result = CurrencyMath.convertAll(
            sourceCode = "USD",
            sourceRawText = "100",
            activeCodes = listOf("USD", "SSP", "EGP", "EUR"),
            ratesPerUsd = mapOf(
                "USD" to "1",
                "SSP" to "4500",
                "EGP" to "50",
                "EUR" to "0.92"
            )
        )
        assertEquals("100", result["USD"])
        assertEquals("450000", result["SSP"])
        assertEquals("5000", result["EGP"])
        assertEquals("92", result["EUR"])
    }

    @Test
    fun convertAllWithoutUsdBaseWorksViaRelativeRates() {
        val rates = mapOf("EUR" to "0.9", "EGP" to "45")
        val result = CurrencyMath.convertAll(
            sourceCode = "EUR",
            sourceRawText = "10",
            activeCodes = listOf("EUR", "EGP"),
            ratesPerUsd = rates
        )
        assertEquals("10", result["EUR"])
        assertEquals("500", result["EGP"])
        assertEquals("50", CurrencyMath.relativeRate("EUR", "EGP", rates))
        assertEquals("45", CurrencyMath.toUsdRate("EUR", "50", rates))
    }

    @Test
    fun convertAllWhenTargetRateMissingReturnsEmptyForThatCurrency() {
        val result = CurrencyMath.convertAll(
            sourceCode = "EGP",
            sourceRawText = "500",
            activeCodes = listOf("USD", "SSP", "EGP"),
            ratesPerUsd = mapOf("USD" to "1", "EGP" to "50")
        )
        assertEquals("10", result["USD"])
        assertEquals("", result["SSP"])
        assertEquals("500", result["EGP"])
    }

    @Test
    fun catalogFiltersOutActiveCurrenciesAndSearches() {
        val available = CurrencyCatalog.availableToAdd(listOf("USD", "SSP", "EGP"), "euro")
        assertTrue(available.any { it.code == "EUR" })
        assertTrue(available.none { it.code == "USD" })
    }

    @Test
    fun visualTransformationMapsOffsetsSafely() {
        val vt = ThousandSeparatorVisualTransformation()
        val transformed = vt.filter(AnnotatedString("1234567.89"))
        assertEquals("1,234,567.89", transformed.text.text)
        assertEquals(0, transformed.offsetMapping.originalToTransformed(0))
        assertEquals(2, transformed.offsetMapping.originalToTransformed(1))
        assertEquals(12, transformed.offsetMapping.originalToTransformed(10))
        assertEquals(0, transformed.offsetMapping.transformedToOriginal(0))
        assertEquals(1, transformed.offsetMapping.transformedToOriginal(2))
        assertEquals(10, transformed.offsetMapping.transformedToOriginal(12))
    }
}
