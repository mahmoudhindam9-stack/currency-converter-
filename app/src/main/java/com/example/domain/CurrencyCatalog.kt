package com.example.domain

import androidx.compose.ui.graphics.Color

enum class RateMode {
    AUTO,
    MANUAL
}

data class CurrencyInfo(
    val code: String,
    val name: String,
    val symbol: String,
    val accentHex: Long,
    val badgeBgHex: Long = accentHex
) {
    val accentColor: Color get() = Color(accentHex)
    val badgeBgColor: Color get() = Color(badgeBgHex)
}

object CurrencyCatalog {
    val DEFAULT_ACTIVE_CODES = listOf("USD", "SSP", "EGP")

    val all: List<CurrencyInfo> = listOf(
        CurrencyInfo("USD", "US Dollar", "$", 0xFF0D6E52),
        CurrencyInfo("SSP", "South Sudanese Pound", "SSP", 0xFFB37A16),
        CurrencyInfo("EGP", "Egyptian Pound", "E£", 0xFFB22D32),
        CurrencyInfo("EUR", "Euro", "€", 0xFF1F4C99),
        CurrencyInfo("GBP", "British Pound", "£", 0xFF3E3B8F),
        CurrencyInfo("SAR", "Saudi Riyal", "SAR", 0xFF0B6B3A),
        CurrencyInfo("AED", "UAE Dirham", "AED", 0xFF166957),
        CurrencyInfo("KWD", "Kuwaiti Dinar", "KD", 0xFF0C7250),
        CurrencyInfo("QAR", "Qatari Riyal", "QAR", 0xFF8A1D3D),
        CurrencyInfo("BHD", "Bahraini Dinar", "BD", 0xFFC02A34),
        CurrencyInfo("OMR", "Omani Rial", "OMR", 0xFF9F2830),
        CurrencyInfo("JOD", "Jordanian Dinar", "JD", 0xFF1F5D4A),
        CurrencyInfo("SDG", "Sudanese Pound", "SDG", 0xFF9C4D1E),
        CurrencyInfo("TRY", "Turkish Lira", "₺", 0xFFC8282D),
        CurrencyInfo("CAD", "Canadian Dollar", "C$", 0xFFB72B2E),
        CurrencyInfo("AUD", "Australian Dollar", "A$", 0xFF1E4C86),
        CurrencyInfo("CHF", "Swiss Franc", "CHF", 0xFFBA2626),
        CurrencyInfo("JPY", "Japanese Yen", "¥", 0xFFAC2A3B),
        CurrencyInfo("CNY", "Chinese Yuan", "¥", 0xFFB82A25),
        CurrencyInfo("INR", "Indian Rupee", "₹", 0xFFC4641A),
        CurrencyInfo("KES", "Kenyan Shilling", "KSh", 0xFF1A683B),
        CurrencyInfo("UGX", "Ugandan Shilling", "USh", 0xFF9D6B12),
        CurrencyInfo("ETB", "Ethiopian Birr", "Br", 0xFF1D6E3E),
        CurrencyInfo("TZS", "Tanzanian Shilling", "TSh", 0xFF1A6E7A),
        CurrencyInfo("RWF", "Rwandan Franc", "RF", 0xFF1C6B9E),
        CurrencyInfo("ZAR", "South African Rand", "R", 0xFF0F6B4B),
        CurrencyInfo("NGN", "Nigerian Naira", "₦", 0xFF0B6E43),
        CurrencyInfo("MAD", "Moroccan Dirham", "MAD", 0xFFA6292E),
        CurrencyInfo("TND", "Tunisian Dinar", "DT", 0xFFB5262B),
        CurrencyInfo("DZD", "Algerian Dinar", "DA", 0xFF186B3A),
        CurrencyInfo("LYD", "Libyan Dinar", "LD", 0xFF28486B),
        CurrencyInfo("IQD", "Iraqi Dinar", "IQD", 0xFF96292F),
        CurrencyInfo("LBP", "Lebanese Pound", "L£", 0xFFB52931),
        CurrencyInfo("SYP", "Syrian Pound", "S£", 0xFF8C2A2E),
        CurrencyInfo("YER", "Yemeni Rial", "YER", 0xFFA82C2E),
        CurrencyInfo("PKR", "Pakistani Rupee", "₨", 0xFF14643E),
        CurrencyInfo("PHP", "Philippine Peso", "₱", 0xFF1D4E8F),
        CurrencyInfo("SGD", "Singapore Dollar", "S$", 0xFFB52B36),
        CurrencyInfo("HKD", "Hong Kong Dollar", "HK$", 0xFFAD2838),
        CurrencyInfo("KRW", "South Korean Won", "₩", 0xFF274A8A),
        CurrencyInfo("MYR", "Malaysian Ringgit", "RM", 0xFF21467F),
        CurrencyInfo("IDR", "Indonesian Rupiah", "Rp", 0xFFB82A2E),
        CurrencyInfo("THB", "Thai Baht", "฿", 0xFF2B467C),
        CurrencyInfo("BRL", "Brazilian Real", "R$", 0xFF11753F),
        CurrencyInfo("MXN", "Mexican Peso", "MX$", 0xFF0F6846),
        CurrencyInfo("NZD", "New Zealand Dollar", "NZ$", 0xFF1F4578),
        CurrencyInfo("SEK", "Swedish Krona", "kr", 0xFF1A5A96),
        CurrencyInfo("NOK", "Norwegian Krone", "kr", 0xFF204B80),
        CurrencyInfo("DKK", "Danish Krone", "kr", 0xFFB22930),
        CurrencyInfo("PLN", "Polish Zloty", "zł", 0xFFB8283B),
        CurrencyInfo("RUB", "Russian Ruble", "₽", 0xFF244D85)
    )

    private val byCode: Map<String, CurrencyInfo> = all.associateBy { it.code }

    fun get(code: String): CurrencyInfo {
        val upper = code.uppercase()
        return byCode[upper] ?: CurrencyInfo(upper, upper, upper, 0xFF0D6E52)
    }

    fun availableToAdd(activeCodes: List<String>, query: String): List<CurrencyInfo> {
        val activeSet = activeCodes.toSet()
        val trimmed = query.trim().lowercase()
        return all.filter { info ->
            info.code !in activeSet && (
                trimmed.isEmpty() ||
                    info.code.lowercase().contains(trimmed) ||
                    info.name.lowercase().contains(trimmed)
                )
        }
    }
}
