package com.example.domain

import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.input.OffsetMapping
import androidx.compose.ui.text.input.TransformedText
import androidx.compose.ui.text.input.VisualTransformation
import java.math.BigDecimal
import java.math.MathContext
import java.math.RoundingMode

object CurrencyMath {
    private val MATH_CTX = MathContext(24, RoundingMode.HALF_UP)
    private const val MAX_INTEGER_DIGITS = 15
    private const val MAX_FRACTION_DIGITS = 6

    fun sanitizeNumericInput(raw: String, maxFractionDigits: Int = MAX_FRACTION_DIGITS): String {
        val sb = StringBuilder(raw.length)
        var hasDot = false
        var intDigits = 0
        var fracDigits = 0

        for (ch in raw) {
            val normalized = when (ch) {
                in '0'..'9' -> ch
                in '\u0660'..'\u0669' -> ('0' + (ch - '\u0660'))
                in '\u06F0'..'\u06F9' -> ('0' + (ch - '\u06F0'))
                '.', '\u066B' -> '.'
                else -> continue
            }

            if (normalized == '.') {
                if (!hasDot) {
                    if (sb.isEmpty()) {
                        sb.append('0')
                        intDigits = 1
                    }
                    sb.append('.')
                    hasDot = true
                }
            } else {
                if (!hasDot) {
                    if (intDigits < MAX_INTEGER_DIGITS) {
                        if (sb.length == 1 && sb[0] == '0') {
                            sb[0] = normalized
                        } else {
                            sb.append(normalized)
                            intDigits++
                        }
                    }
                } else if (fracDigits < maxFractionDigits) {
                    sb.append(normalized)
                    fracDigits++
                }
            }
        }
        return sb.toString()
    }

    fun parsePositiveDecimal(text: String): BigDecimal? {
        val cleaned = text.trim()
        if (cleaned.isEmpty() || cleaned == ".") return null
        val value = cleaned.toBigDecimalOrNull() ?: return null
        return if (value > BigDecimal.ZERO) value else null
    }

    fun parseNonNegativeDecimal(text: String): BigDecimal? {
        val cleaned = text.trim()
        if (cleaned.isEmpty() || cleaned == ".") return null
        val value = cleaned.toBigDecimalOrNull() ?: return null
        return if (value >= BigDecimal.ZERO) value else null
    }

    /**
     * Converts an amount from [sourceCode] to all [activeCodes] using USD-anchored rates (`ratePerUsd`).
     * Each entry in [ratesPerUsd] represents how many units of that currency equal 1 USD.
     */
    fun convertAll(
        sourceCode: String,
        sourceRawText: String,
        activeCodes: List<String>,
        ratesPerUsd: Map<String, String>
    ): Map<String, String> {
        val sanitized = sanitizeNumericInput(sourceRawText)
        if (sanitized.isEmpty()) {
            return activeCodes.associateWith { "" }
        }

        val amount = parseNonNegativeDecimal(sanitized)
            ?: return activeCodes.associateWith { code -> if (code == sourceCode) sanitized else "" }

        if (amount.compareTo(BigDecimal.ZERO) == 0) {
            return activeCodes.associateWith { code ->
                if (code == sourceCode) sanitized
                else if (parsePositiveDecimal(ratesPerUsd[code].orEmpty()) != null) "0"
                else ""
            }
        }

        val sourceRatePerUsd = parsePositiveDecimal(
            if (sourceCode == "USD") "1" else ratesPerUsd[sourceCode].orEmpty()
        )

        val usdAmount: BigDecimal? = sourceRatePerUsd?.let { rate ->
            if (sourceCode == "USD") amount else amount.divide(rate, MATH_CTX)
        }

        return activeCodes.associateWith { code ->
            if (code == sourceCode) {
                sanitized
            } else {
                val targetRate = parsePositiveDecimal(
                    if (code == "USD") "1" else ratesPerUsd[code].orEmpty()
                )
                if (usdAmount != null && targetRate != null) {
                    val result = if (code == "USD") usdAmount else usdAmount.multiply(targetRate, MATH_CTX)
                    formatConverted(result)
                } else {
                    ""
                }
            }
        }
    }

    /**
     * Computes how many units of [targetCode] equal 1 unit of [baseCode] using USD-anchored rates.
     */
    fun relativeRate(
        baseCode: String,
        targetCode: String,
        ratesPerUsd: Map<String, String>
    ): String {
        if (targetCode == baseCode) return "1"
        val baseRate = parsePositiveDecimal(
            if (baseCode == "USD") "1" else ratesPerUsd[baseCode].orEmpty()
        ) ?: return ""
        val targetRate = parsePositiveDecimal(
            if (targetCode == "USD") "1" else ratesPerUsd[targetCode].orEmpty()
        ) ?: return ""
        return formatRate(targetRate.divide(baseRate, MATH_CTX))
    }

    /**
     * Converts a user-entered rate expressed as "1 [baseCode] = [enteredRate] [targetCode]"
     * back into a USD-anchored rate ("1 USD = X [targetCode]").
     */
    fun toUsdRate(
        baseCode: String,
        enteredRateText: String,
        ratesPerUsd: Map<String, String>
    ): String {
        val entered = parsePositiveDecimal(enteredRateText) ?: return ""
        val baseRatePerUsd = parsePositiveDecimal(
            if (baseCode == "USD") "1" else ratesPerUsd[baseCode].orEmpty()
        ) ?: return ""
        return formatRate(entered.multiply(baseRatePerUsd, MATH_CTX), maxScale = 6)
    }

    fun formatConverted(value: BigDecimal): String {
        val absVal = value.abs()
        val scale = when {
            absVal >= BigDecimal.ONE -> 2
            absVal >= BigDecimal("0.01") -> 3
            absVal > BigDecimal.ZERO -> 4
            else -> 0
        }
        val rounded = value.setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (rounded.compareTo(BigDecimal.ZERO) == 0) "0" else rounded.toPlainString()
    }

    fun formatRate(value: BigDecimal, maxScale: Int = 4): String {
        val absVal = value.abs()
        val scale = when {
            absVal >= BigDecimal("100") -> minOf(2, maxScale)
            absVal >= BigDecimal.ONE -> minOf(4, maxScale)
            else -> minOf(6, maxScale)
        }
        val rounded = value.setScale(scale, RoundingMode.HALF_UP).stripTrailingZeros()
        return if (rounded.compareTo(BigDecimal.ZERO) == 0) "0" else rounded.toPlainString()
    }

    fun formatWithCommas(plain: String): String {
        if (plain.isEmpty()) return ""
        val dotIndex = plain.indexOf('.')
        val intPart = if (dotIndex >= 0) plain.substring(0, dotIndex) else plain
        val fracPart = if (dotIndex >= 0) plain.substring(dotIndex) else ""

        if (intPart.length <= 3) return plain
        val sb = StringBuilder(intPart.length + intPart.length / 3 + fracPart.length)
        val firstGroup = intPart.length % 3
        if (firstGroup > 0) {
            sb.append(intPart, 0, firstGroup)
            if (intPart.length > firstGroup) sb.append(',')
        }
        var i = firstGroup
        while (i < intPart.length) {
            sb.append(intPart, i, i + 3)
            i += 3
            if (i < intPart.length) sb.append(',')
        }
        sb.append(fracPart)
        return sb.toString()
    }
}

class ThousandSeparatorVisualTransformation : VisualTransformation {
    override fun filter(text: AnnotatedString): TransformedText {
        val original = text.text
        if (original.isEmpty()) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val dotIndex = original.indexOf('.')
        val intPart = if (dotIndex >= 0) original.substring(0, dotIndex) else original
        val fracPart = if (dotIndex >= 0) original.substring(dotIndex) else ""

        if (intPart.length <= 3) {
            return TransformedText(text, OffsetMapping.Identity)
        }

        val transformedBuilder = StringBuilder()
        val origToTrans = IntArray(original.length + 1)

        var transPos = 0
        for (origIdx in intPart.indices) {
            if (origIdx > 0 && (intPart.length - origIdx) % 3 == 0) {
                transformedBuilder.append(',')
                transPos++
            }
            origToTrans[origIdx] = transPos
            transformedBuilder.append(intPart[origIdx])
            transPos++
        }
        for (j in fracPart.indices) {
            val origIdx = intPart.length + j
            origToTrans[origIdx] = transPos
            transformedBuilder.append(fracPart[j])
            transPos++
        }
        origToTrans[original.length] = transPos

        val transformed = transformedBuilder.toString()
        val transToOrig = IntArray(transformed.length + 1)
        var origCursor = 0
        for (tIdx in transformed.indices) {
            transToOrig[tIdx] = origCursor
            if (transformed[tIdx] != ',') {
                origCursor++
            }
        }
        transToOrig[transformed.length] = original.length

        val mapping = object : OffsetMapping {
            override fun originalToTransformed(offset: Int): Int {
                return origToTrans[offset.coerceIn(0, original.length)]
            }

            override fun transformedToOriginal(offset: Int): Int {
                return transToOrig[offset.coerceIn(0, transformed.length)]
            }
        }

        return TransformedText(AnnotatedString(transformed), mapping)
    }
}
