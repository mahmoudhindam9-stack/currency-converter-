package com.example.widget

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Path
import android.graphics.RectF
import android.graphics.Typeface
import android.net.Uri
import android.os.Build
import android.util.TypedValue
import android.view.View
import android.widget.RemoteViews
import androidx.core.graphics.ColorUtils
import com.example.MainActivity
import com.example.R
import com.example.data.SavedConverterState
import com.example.domain.CurrencyCatalog
import com.example.domain.CurrencyMath
import com.example.domain.RateMode
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.max
import kotlin.math.roundToInt
import kotlin.math.sin

object WidgetRenderer {

    private data class WidgetPalette(
        val shellFill: Int,
        val shellBorder: Int,
        val cardFill: Int,
        val cardBorder: Int,
        val pillFill: Int,
        val pillBorder: Int,
        val textPrimary: Int,
        val textSecondary: Int,
        val autoColor: Int,
        val manualColor: Int,
        val emeraldPrimary: Int,
        val isDark: Boolean
    )

    private fun paletteFor(context: Context): WidgetPalette {
        val isDark = (context.resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK) ==
            Configuration.UI_MODE_NIGHT_YES
        return if (isDark) {
            WidgetPalette(
                shellFill = 0xFF0C1411.toInt(),
                shellBorder = 0xFF2D4038.toInt(),
                cardFill = 0xFF14201B.toInt(),
                cardBorder = 0xFF22332C.toInt(),
                pillFill = 0xFF182721.toInt(),
                pillBorder = 0xFF2D4038.toInt(),
                textPrimary = 0xFFE5EEEA.toInt(),
                textSecondary = 0xFF9FB2AA.toInt(),
                autoColor = 0xFF5FE0B8.toInt(),
                manualColor = 0xFFF0C45C.toInt(),
                emeraldPrimary = 0xFF66D6B4.toInt(),
                isDark = true
            )
        } else {
            WidgetPalette(
                shellFill = 0xFFF1F4F1.toInt(),
                shellBorder = 0xFFCDD6D1.toInt(),
                cardFill = 0xFFFFFFFF.toInt(),
                cardBorder = 0xFFDDE4E0.toInt(),
                pillFill = 0xFFF9FBFA.toInt(),
                pillBorder = 0xFFDDE4E0.toInt(),
                textPrimary = 0xFF10201A.toInt(),
                textSecondary = 0xFF4E625A.toInt(),
                autoColor = 0xFF0B7A5C.toInt(),
                manualColor = 0xFFB57A10.toInt(),
                emeraldPrimary = 0xFF0B5D49.toInt(),
                isDark = false
            )
        }
    }

    fun buildRemoteViews(
        context: Context,
        appWidgetId: Int,
        state: SavedConverterState,
        effectiveRates: Map<String, String>,
        widthDp: Int,
        heightDp: Int
    ): RemoteViews {
        val views = RemoteViews(context.packageName, R.layout.fx_widget_layout)
        val palette = paletteFor(context)
        val opacity = state.widgetOpacity.coerceIn(0.10f, 1.0f)

        val safeWidth = widthDp.coerceAtLeast(140)
        val safeHeight = heightDp.coerceAtLeast(110)

        val isNarrow = safeWidth < 210
        val isVeryShort = safeHeight < 165
        val showRatePills = safeHeight >= 180 && !isNarrow
        val showSymbol = safeWidth >= 195
        val showHeaderTitle = safeWidth >= 175

        val activeCodes = state.activeCodes
        val baseCode = if ("USD" in activeCodes) "USD" else activeCodes.firstOrNull() ?: "USD"
        val nonBaseCodes = activeCodes.filter { it != baseCode }
        val hasAnyAmount = state.amounts.values.any { it.isNotEmpty() }
        val canRemove = activeCodes.size > 2

        // 1. Translucent outer widget shell with exact opacity & rounded corners
        val shellAlpha = (opacity * 255f).roundToInt().coerceIn(0, 255)
        val borderAlpha = ((opacity * 0.85f + 0.15f) * 200f).roundToInt().coerceIn(40, 220)
        val shellCornerDp = if (safeWidth < 190 || safeHeight < 150) 16f else 22f
        val shellBmp = drawRoundedRectBitmap(
            widthPx = 320,
            heightPx = 320,
            cornerRadiusPx = shellCornerDp * 1.4f,
            fillColor = ColorUtils.setAlphaComponent(palette.shellFill, shellAlpha),
            borderColor = ColorUtils.setAlphaComponent(palette.shellBorder, borderAlpha),
            borderWidthPx = 2.5f
        )
        views.setImageViewBitmap(R.id.widget_shell_bg, shellBmp)

        // Responsive outer padding
        val outerPadPx = dpToPx(context, if (isNarrow || isVeryShort) 7f else 10f)
        views.setViewPadding(R.id.widget_content, outerPadPx, outerPadPx, outerPadPx, outerPadPx)

        // 2. Header row styling & responsive sizing
        views.setTextColor(R.id.widget_title, palette.textPrimary)
        views.setTextViewTextSize(
            R.id.widget_title,
            TypedValue.COMPLEX_UNIT_SP,
            if (isNarrow) 12f else 15f
        )
        views.setViewVisibility(R.id.widget_title, if (showHeaderTitle) View.VISIBLE else View.GONE)
        views.setTextViewText(R.id.widget_title, if (safeWidth < 245) "FX" else context.getString(R.string.app_name))

        views.setViewVisibility(R.id.widget_btn_clear, if (hasAnyAmount) View.VISIBLE else View.GONE)

        // Scale header icons smoothly on resize (API 31+ uses setViewLayoutWidth/Height)
        val btnSizeDp = when {
            safeWidth < 190 || isVeryShort -> 26f
            safeWidth < 260 -> 29f
            else -> 32f
        }
        val btnIds = listOf(
            R.id.widget_btn_clear,
            R.id.widget_btn_opacity,
            R.id.widget_btn_refresh,
            R.id.widget_btn_add
        )
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            btnIds.forEach { id ->
                views.setViewLayoutWidth(id, btnSizeDp, TypedValue.COMPLEX_UNIT_DIP)
                views.setViewLayoutHeight(id, btnSizeDp, TypedValue.COMPLEX_UNIT_DIP)
            }
        }
        // Keep header button icons legible on dark theme
        if (palette.isDark) {
            views.setInt(R.id.widget_btn_opacity, "setColorFilter", palette.textSecondary)
            views.setInt(R.id.widget_btn_refresh, "setColorFilter", palette.emeraldPrimary)
            views.setInt(R.id.widget_btn_clear, "setColorFilter", 0xFFF18B7F.toInt())
        }

        // Header button PendingIntents
        views.setOnClickPendingIntent(R.id.widget_title, mainAppPendingIntent(context, appWidgetId))
        views.setOnClickPendingIntent(
            R.id.widget_btn_clear,
            broadcastPendingIntent(context, FxWidgetProvider.ACTION_CLEAR, appWidgetId, "clear")
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_opacity,
            configurePendingIntent(context, appWidgetId)
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_refresh,
            broadcastPendingIntent(context, FxWidgetProvider.ACTION_REFRESH, appWidgetId, "refresh")
        )
        views.setOnClickPendingIntent(
            R.id.widget_btn_add,
            actionOverlayPendingIntent(context, appWidgetId, WidgetActionActivity.MODE_ADD, "")
        )

        // 3. Compact Rate Pills Row
        views.removeAllViews(R.id.widget_rates_row)
        if (showRatePills && nonBaseCodes.isNotEmpty()) {
            views.setViewVisibility(R.id.widget_rates_row, View.VISIBLE)
            val maxPills = if (safeWidth >= 320) 3 else 2
            val pillBgBmp = drawRoundedRectBitmap(
                widthPx = 220,
                heightPx = 80,
                cornerRadiusPx = 18f,
                fillColor = ColorUtils.setAlphaComponent(palette.pillFill, shellAlpha),
                borderColor = ColorUtils.setAlphaComponent(palette.pillBorder, borderAlpha),
                borderWidthPx = 2f
            )

            nonBaseCodes.take(maxPills).forEach { code ->
                val pillView = RemoteViews(context.packageName, R.layout.fx_widget_rate_pill)
                val mode = state.modes[code] ?: RateMode.AUTO
                val relative = CurrencyMath.relativeRate(baseCode, code, effectiveRates)
                val displayRate = if (relative.isNotEmpty()) CurrencyMath.formatWithCommas(relative) else "—"
                val modeColor = if (mode == RateMode.AUTO) palette.autoColor else palette.manualColor

                pillView.setImageViewBitmap(R.id.rate_pill_bg, pillBgBmp)
                pillView.setTextViewText(R.id.rate_pill_pair, "$baseCode/$code")
                pillView.setTextColor(R.id.rate_pill_pair, palette.textSecondary)
                pillView.setTextViewText(
                    R.id.rate_pill_mode,
                    if (mode == RateMode.AUTO) context.getString(R.string.badge_auto)
                    else context.getString(R.string.badge_manual)
                )
                pillView.setTextColor(R.id.rate_pill_mode, modeColor)
                pillView.setTextViewText(R.id.rate_pill_value, displayRate)
                pillView.setTextColor(R.id.rate_pill_value, palette.textPrimary)
                pillView.setOnClickPendingIntent(
                    R.id.rate_pill_root,
                    actionOverlayPendingIntent(context, appWidgetId, WidgetActionActivity.MODE_RATE, code)
                )
                views.addView(R.id.widget_rates_row, pillView)
            }
        } else {
            views.setViewVisibility(R.id.widget_rates_row, View.GONE)
        }

        // 4. Dynamic Equal-Height Currency Cards (fills 100% of remaining space!)
        views.removeAllViews(R.id.widget_cards_container)
        val availableCardsHeightDp = (safeHeight - 48 - if (showRatePills) 44 else 0).coerceAtLeast(60)
        val cardCount = activeCodes.size.coerceAtLeast(1)
        val perCardHeightDp = availableCardsHeightDp / cardCount

        // Compute card visual fill slightly crisper than outer shell at low opacity
        val cardAlpha = (opacity * 255f).roundToInt().coerceIn(18, 255)
        val cardCornerPx = if (perCardHeightDp < 58) 18f else 26f
        val flagSizePx = dpToPx(context, if (perCardHeightDp < 56 || isNarrow) 18f else 22f).coerceAtLeast(32)

        activeCodes.forEach { code ->
            val cardView = RemoteViews(context.packageName, R.layout.fx_widget_card_item)
            val info = CurrencyCatalog.get(code)
            val isBase = code == baseCode
            val mode = state.modes[code] ?: RateMode.AUTO
            val isSource = state.activeSourceCode == code
            val rawAmount = state.amounts[code].orEmpty()
            val formattedAmount = if (rawAmount.isEmpty()) "0" else CurrencyMath.formatWithCommas(rawAmount)

            val borderColor = if (isSource) {
                ColorUtils.setAlphaComponent(info.accentColor.toArgbInt(), borderAlpha.coerceAtLeast(160))
            } else {
                ColorUtils.setAlphaComponent(palette.cardBorder, borderAlpha)
            }
            val cardBgBmp = drawRoundedRectBitmap(
                widthPx = 320,
                heightPx = 140,
                cornerRadiusPx = cardCornerPx,
                fillColor = ColorUtils.setAlphaComponent(palette.cardFill, cardAlpha),
                borderColor = borderColor,
                borderWidthPx = if (isSource) 3.5f else 2f
            )
            cardView.setImageViewBitmap(R.id.card_bg, cardBgBmp)

            // Responsive inner card padding
            val padH = dpToPx(context, if (isNarrow) 7f else 10f)
            val padV = dpToPx(context, if (perCardHeightDp < 56) 2f else 5f)
            cardView.setViewPadding(R.id.card_content, padH, padV, dpToPx(context, 4f), padV)

            // Circular flag/monogram badge bitmap matching Compose CurrencyBadge
            cardView.setImageViewBitmap(R.id.card_flag, drawCurrencyBadgeBitmap(code, flagSizePx))
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val badgeDp = if (perCardHeightDp < 56 || isNarrow) 18f else 22f
                cardView.setViewLayoutWidth(R.id.card_flag, badgeDp, TypedValue.COMPLEX_UNIT_DIP)
                cardView.setViewLayoutHeight(R.id.card_flag, badgeDp, TypedValue.COMPLEX_UNIT_DIP)
            }

            // Code + Rate Badge pill
            cardView.setTextViewText(R.id.card_code, info.code)
            cardView.setTextColor(R.id.card_code, palette.textPrimary)
            cardView.setTextViewTextSize(
                R.id.card_code,
                TypedValue.COMPLEX_UNIT_SP,
                if (isNarrow || perCardHeightDp < 56) 11f else 13f
            )

            if (isBase) {
                cardView.setTextViewText(R.id.card_rate_badge, context.getString(R.string.badge_base))
                cardView.setTextColor(R.id.card_rate_badge, info.accentColor.toArgbInt())
                cardView.setInt(
                    R.id.card_rate_badge,
                    "setBackgroundColor",
                    ColorUtils.setAlphaComponent(info.accentColor.toArgbInt(), 38)
                )
            } else {
                val relative = CurrencyMath.relativeRate(baseCode, code, effectiveRates)
                val badgeColor = if (mode == RateMode.AUTO) palette.autoColor else palette.manualColor
                val prefix = if (mode == RateMode.AUTO) {
                    context.getString(R.string.badge_auto)
                } else {
                    context.getString(R.string.badge_manual)
                }
                val label = if (!isNarrow && relative.isNotEmpty()) {
                    "$prefix · ${CurrencyMath.formatWithCommas(relative)}"
                } else {
                    prefix
                }
                cardView.setTextViewText(R.id.card_rate_badge, label)
                cardView.setTextColor(R.id.card_rate_badge, badgeColor)
                cardView.setInt(
                    R.id.card_rate_badge,
                    "setBackgroundColor",
                    ColorUtils.setAlphaComponent(badgeColor, 36)
                )
                cardView.setOnClickPendingIntent(
                    R.id.card_rate_badge,
                    actionOverlayPendingIntent(context, appWidgetId, WidgetActionActivity.MODE_RATE, code)
                )
            }

            // Remove button (visible only when > 2 currencies remain)
            cardView.setViewVisibility(R.id.card_btn_remove, if (canRemove) View.VISIBLE else View.GONE)
            if (palette.isDark) {
                cardView.setInt(R.id.card_btn_remove, "setColorFilter", palette.textSecondary)
            }
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
                val rmDp = if (perCardHeightDp < 56 || isNarrow) 22f else 28f
                cardView.setViewLayoutWidth(R.id.card_btn_remove, rmDp, TypedValue.COMPLEX_UNIT_DIP)
                cardView.setViewLayoutHeight(R.id.card_btn_remove, rmDp, TypedValue.COMPLEX_UNIT_DIP)
            }
            cardView.setOnClickPendingIntent(
                R.id.card_btn_remove,
                broadcastPendingIntent(
                    context = context,
                    action = FxWidgetProvider.ACTION_REMOVE_CURRENCY,
                    appWidgetId = appWidgetId,
                    uniqueKey = "rm_$code",
                    extraCode = code
                )
            )

            // Responsive giant amount text
            val amountSizeSp = computeWidgetAmountSp(
                widthDp = safeWidth,
                perCardHeightDp = perCardHeightDp,
                charCount = formattedAmount.length
            )
            cardView.setTextViewText(R.id.card_amount, formattedAmount)
            cardView.setTextViewTextSize(R.id.card_amount, TypedValue.COMPLEX_UNIT_SP, amountSizeSp)
            cardView.setTextColor(
                R.id.card_amount,
                if (rawAmount.isEmpty()) {
                    ColorUtils.setAlphaComponent(palette.textSecondary, 110)
                } else {
                    palette.textPrimary
                }
            )

            // Currency symbol
            cardView.setViewVisibility(R.id.card_symbol, if (showSymbol) View.VISIBLE else View.GONE)
            cardView.setTextViewText(R.id.card_symbol, info.symbol)
            cardView.setTextColor(
                R.id.card_symbol,
                ColorUtils.setAlphaComponent(info.accentColor.toArgbInt(), 200)
            )
            cardView.setTextViewTextSize(
                R.id.card_symbol,
                TypedValue.COMPLEX_UNIT_SP,
                if (perCardHeightDp > 95) 16f else 12f
            )

            // Tapping anywhere on the card launches floating Amount Input Popup with live conversion
            cardView.setOnClickPendingIntent(
                R.id.card_root,
                actionOverlayPendingIntent(context, appWidgetId, WidgetActionActivity.MODE_AMOUNT, code)
            )

            views.addView(R.id.widget_cards_container, cardView)
        }

        return views
    }

    private fun computeWidgetAmountSp(widthDp: Int, perCardHeightDp: Int, charCount: Int): Float {
        val heightBase = when {
            perCardHeightDp >= 120 -> 34f
            perCardHeightDp >= 90 -> 28f
            perCardHeightDp >= 66 -> 22f
            perCardHeightDp >= 50 -> 18f
            else -> 15f
        }
        val widthFactor = when {
            widthDp < 180 -> 0.72f
            widthDp < 240 -> 0.85f
            else -> 1.0f
        }
        val lenFactor = when {
            charCount <= 7 -> 1.0f
            charCount <= 10 -> 0.86f
            charCount <= 13 -> 0.74f
            charCount <= 16 -> 0.62f
            else -> 0.54f
        }
        return (heightBase * widthFactor * lenFactor).coerceIn(11f, 36f)
    }

    private fun drawRoundedRectBitmap(
        widthPx: Int,
        heightPx: Int,
        cornerRadiusPx: Float,
        fillColor: Int,
        borderColor: Int,
        borderWidthPx: Float
    ): Bitmap {
        val bmp = Bitmap.createBitmap(widthPx, heightPx, Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val halfBorder = borderWidthPx / 2f
        val rect = RectF(halfBorder, halfBorder, widthPx - halfBorder, heightPx - halfBorder)
        val fillPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = fillColor
            style = Paint.Style.FILL
        }
        val strokePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = borderWidthPx
        }
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, fillPaint)
        canvas.drawRoundRect(rect, cornerRadiusPx, cornerRadiusPx, strokePaint)
        return bmp
    }

    private fun drawCurrencyBadgeBitmap(code: String, sizePx: Int): Bitmap {
        val upper = code.uppercase()
        val s = max(sizePx, 48).toFloat()
        val bmp = Bitmap.createBitmap(s.toInt(), s.toInt(), Bitmap.Config.ARGB_8888)
        val canvas = Canvas(bmp)
        val clip = Path().apply { addCircle(s / 2f, s / 2f, s / 2f - 1f, Path.Direction.CW) }
        canvas.save()
        canvas.clipPath(clip)

        val p = Paint(Paint.ANTI_ALIAS_FLAG)
        when (upper) {
            "USD" -> {
                val stripes = 7
                val sh = s / stripes
                for (i in 0 until stripes) {
                    p.color = if (i % 2 == 0) 0xFFB22234.toInt() else Color.WHITE
                    canvas.drawRect(0f, i * sh, s, (i + 1) * sh + 1f, p)
                }
                p.color = 0xFF1F3C88.toInt()
                canvas.drawRect(0f, 0f, s * 0.5f, sh * 4f, p)
                p.color = Color.WHITE
                for (r in 0..2) {
                    for (c in 0..2) {
                        canvas.drawCircle(s * (0.12f + c * 0.13f), s * (0.13f + r * 0.15f), s * 0.036f, p)
                    }
                }
            }

            "SSP" -> {
                p.color = 0xFF1A1A1A.toInt(); canvas.drawRect(0f, 0f, s, s * 0.30f, p)
                p.color = Color.WHITE; canvas.drawRect(0f, s * 0.30f, s, s * 0.35f, p)
                p.color = 0xFFDA121A.toInt(); canvas.drawRect(0f, s * 0.35f, s, s * 0.65f, p)
                p.color = Color.WHITE; canvas.drawRect(0f, s * 0.65f, s, s * 0.70f, p)
                p.color = 0xFF078930.toInt(); canvas.drawRect(0f, s * 0.70f, s, s, p)
                p.color = 0xFF0F47AF.toInt()
                val tri = Path().apply { moveTo(0f, 0f); lineTo(s * 0.52f, s * 0.5f); lineTo(0f, s); close() }
                canvas.drawPath(tri, p)
                p.color = 0xFFFCDD09.toInt()
                canvas.drawPath(starPath(s * 0.21f, s * 0.5f, s * 0.13f, s * 0.055f), p)
            }

            "EGP" -> {
                p.color = 0xFFCE1126.toInt(); canvas.drawRect(0f, 0f, s, s / 3f, p)
                p.color = Color.WHITE; canvas.drawRect(0f, s / 3f, s, s * 2f / 3f + 1f, p)
                p.color = 0xFF1A1A1A.toInt(); canvas.drawRect(0f, s * 2f / 3f, s, s, p)
                p.color = 0xFFC09300.toInt()
                val eagle = Path().apply {
                    moveTo(s * 0.50f, s * 0.39f)
                    lineTo(s * 0.59f, s * 0.45f)
                    lineTo(s * 0.56f, s * 0.59f)
                    lineTo(s * 0.50f, s * 0.62f)
                    lineTo(s * 0.44f, s * 0.59f)
                    lineTo(s * 0.41f, s * 0.45f)
                    close()
                }
                canvas.drawPath(eagle, p)
            }

            "EUR" -> {
                p.color = 0xFF003399.toInt(); canvas.drawRect(0f, 0f, s, s, p)
                p.color = 0xFFFFCC00.toInt()
                for (i in 0 until 12) {
                    val ang = i * (2.0 * PI / 12.0)
                    canvas.drawCircle(
                        s * 0.5f + (s * 0.28f * cos(ang)).toFloat(),
                        s * 0.5f + (s * 0.28f * sin(ang)).toFloat(),
                        s * 0.042f,
                        p
                    )
                }
            }

            "GBP" -> {
                p.color = 0xFF012169.toInt(); canvas.drawRect(0f, 0f, s, s, p)
                p.color = Color.WHITE; p.strokeWidth = s * 0.16f
                canvas.drawLine(0f, 0f, s, s, p); canvas.drawLine(s, 0f, 0f, s, p)
                p.color = 0xFFC8102E.toInt(); p.strokeWidth = s * 0.08f
                canvas.drawLine(0f, 0f, s, s, p); canvas.drawLine(s, 0f, 0f, s, p)
                p.color = Color.WHITE
                canvas.drawRect(0f, s * 0.36f, s, s * 0.64f, p)
                canvas.drawRect(s * 0.36f, 0f, s * 0.64f, s, p)
                p.color = 0xFFC8102E.toInt()
                canvas.drawRect(0f, s * 0.42f, s, s * 0.58f, p)
                canvas.drawRect(s * 0.42f, 0f, s * 0.58f, s, p)
            }

            "SAR" -> {
                p.color = 0xFF006C35.toInt(); canvas.drawRect(0f, 0f, s, s, p)
                p.color = Color.WHITE
                canvas.drawRect(s * 0.22f, s * 0.38f, s * 0.78f, s * 0.47f, p)
                canvas.drawRect(s * 0.26f, s * 0.57f, s * 0.74f, s * 0.63f, p)
            }

            "AED" -> {
                p.color = 0xFF00732F.toInt(); canvas.drawRect(s * 0.26f, 0f, s, s / 3f, p)
                p.color = Color.WHITE; canvas.drawRect(s * 0.26f, s / 3f, s, s * 2f / 3f + 1f, p)
                p.color = 0xFF1A1A1A.toInt(); canvas.drawRect(s * 0.26f, s * 2f / 3f, s, s, p)
                p.color = 0xFFFF0000.toInt(); canvas.drawRect(0f, 0f, s * 0.28f, s, p)
            }

            else -> {
                val info = CurrencyCatalog.get(upper)
                p.color = info.badgeBgColor.toArgbInt()
                canvas.drawRect(0f, 0f, s, s, p)
                p.color = Color.WHITE
                p.textAlign = Paint.Align.CENTER
                p.typeface = Typeface.DEFAULT_BOLD
                p.textSize = when {
                    info.symbol.length <= 1 -> s * 0.48f
                    info.symbol.length == 2 -> s * 0.36f
                    else -> s * 0.27f
                }
                val fm = p.fontMetrics
                val baseline = s / 2f - (fm.ascent + fm.descent) / 2f
                canvas.drawText(info.symbol, s / 2f, baseline, p)
            }
        }
        canvas.restore()

        val ring = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = 0x44FFFFFF
            style = Paint.Style.STROKE
            strokeWidth = 2f
        }
        canvas.drawCircle(s / 2f, s / 2f, s / 2f - 1.5f, ring)
        return bmp
    }

    private fun starPath(cx: Float, cy: Float, outerR: Float, innerR: Float): Path {
        val path = Path()
        for (i in 0 until 10) {
            val r = if (i % 2 == 0) outerR else innerR
            val ang = (i * PI / 5.0) - PI / 2.0
            val x = cx + (r * cos(ang)).toFloat()
            val y = cy + (r * sin(ang)).toFloat()
            if (i == 0) path.moveTo(x, y) else path.lineTo(x, y)
        }
        path.close()
        return path
    }

    private fun androidx.compose.ui.graphics.Color.toArgbInt(): Int {
        return Color.argb(
            (alpha * 255f).roundToInt(),
            (red * 255f).roundToInt(),
            (green * 255f).roundToInt(),
            (blue * 255f).roundToInt()
        )
    }

    private fun dpToPx(context: Context, dp: Float): Int {
        return (dp * context.resources.displayMetrics.density).roundToInt()
    }

    private fun mainAppPendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, MainActivity::class.java).apply {
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
        }
        return PendingIntent.getActivity(
            context,
            1000 + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun configurePendingIntent(context: Context, appWidgetId: Int): PendingIntent {
        val intent = Intent(context, WidgetConfigureActivity::class.java).apply {
            putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TASK
            data = Uri.parse("fxwidget://configure/$appWidgetId")
        }
        return PendingIntent.getActivity(
            context,
            2000 + appWidgetId,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun actionOverlayPendingIntent(
        context: Context,
        appWidgetId: Int,
        mode: String,
        code: String
    ): PendingIntent {
        val intent = Intent(context, WidgetActionActivity::class.java).apply {
            putExtra(WidgetActionActivity.EXTRA_MODE, mode)
            putExtra(WidgetActionActivity.EXTRA_CODE, code)
            flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP
            data = Uri.parse("fxwidget://action/$appWidgetId/$mode/$code")
        }
        val requestCode = ("$appWidgetId:$mode:$code").hashCode()
        return PendingIntent.getActivity(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }

    private fun broadcastPendingIntent(
        context: Context,
        action: String,
        appWidgetId: Int,
        uniqueKey: String,
        extraCode: String? = null
    ): PendingIntent {
        val intent = Intent(context, FxWidgetProvider::class.java).apply {
            this.action = action
            putExtra(android.appwidget.AppWidgetManager.EXTRA_APPWIDGET_ID, appWidgetId)
            if (extraCode != null) {
                putExtra(FxWidgetProvider.EXTRA_CURRENCY_CODE, extraCode)
            }
            data = Uri.parse("fxwidget://broadcast/$appWidgetId/$uniqueKey")
        }
        val requestCode = ("$appWidgetId:$action:$uniqueKey").hashCode()
        return PendingIntent.getBroadcast(
            context,
            requestCode,
            intent,
            PendingIntent.FLAG_UPDATE_CURRENT or PendingIntent.FLAG_IMMUTABLE
        )
    }
}
