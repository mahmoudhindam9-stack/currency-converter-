package com.example

import androidx.compose.ui.text.AnnotatedString
import com.example.domain.CurrencyMath
import com.example.domain.CurrencyType
import com.example.domain.ThousandSeparatorVisualTransformation
import org.junit.Assert.assertEquals
import org.junit.Test

class CurrencyMathTest {

    @Test
    fun sanitizeArabicIndicDigitsAndDecimalSeparator() {
        assertEquals("1234.56", CurrencyMath.sanitizeNumericInput("١٢٣٤٫٥٦"))
        assertEquals("0.75", CurrencyMath.sanitizeNumericInput(".75"))
        assertEquals("5", CurrencyMath.sanitizeNumericInput("05"))
        assertEquals("1000.25", CurrencyMath.sanitizeNumericInput("1,000.25"))
    }

    @Test
    fun convertFromUsdToSspAndEgp() {
        val result = CurrencyMath.convertFrom(
            source = CurrencyType.USD,
            sourceRawText = "100",
            egpRateText = "50",
            sspRateText = "4500"
        )
        assertEquals("100", result.usd)
        assertEquals("450000", result.ssp)
        assertEquals("5000", result.egp)
    }

    @Test
    fun convertFromSspToUsdAndEgp() {
        val result = CurrencyMath.convertFrom(
            source = CurrencyType.SSP,
            sourceRawText = "9000",
            egpRateText = "50",
            sspRateText = "4500"
        )
        assertEquals("2", result.usd)
        assertEquals("9000", result.ssp)
        assertEquals("100", result.egp)
    }

    @Test
    fun convertFromEgpWhenSspRateMissing() {
        val result = CurrencyMath.convertFrom(
            source = CurrencyType.EGP,
            sourceRawText = "500",
            egpRateText = "50",
            sspRateText = ""
        )
        assertEquals("10", result.usd)
        assertEquals("", result.ssp)
        assertEquals("500", result.egp)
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
