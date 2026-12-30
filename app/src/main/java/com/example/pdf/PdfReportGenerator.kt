package com.example.pdf

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import com.example.model.AppType
import com.example.model.DateFilter
import com.example.model.FormatUtils
import com.example.viewmodel.LedgerSummary
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.IOException
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

object PdfReportGenerator {
    private const val PAGE_WIDTH = 595 // A4 width in pt
    private const val PAGE_HEIGHT = 842 // A4 height in pt
    private const val MARGIN_H = 36f
    private const val CONTENT_WIDTH = PAGE_WIDTH - (MARGIN_H * 2)
    private const val FOOTER_Y = PAGE_HEIGHT - 28f
    private const val MAX_BODY_Y = PAGE_HEIGHT - 54f

    // Brand & neutral palette
    private const val COLOR_BRAND_DARK = 0xFF055A43.toInt()
    private const val COLOR_BRAND_MID = 0xFF0A8562.toInt()
    private const val COLOR_BRAND_SOFT = 0xFFE6F4EF.toInt()
    private const val COLOR_TEXT_PRIMARY = 0xFF111B18.toInt()
    private const val COLOR_TEXT_SECONDARY = 0xFF52635D.toInt()
    private const val COLOR_TEXT_MUTED = 0xFF7B8B85.toInt()
    private const val COLOR_BORDER = 0xFFD4DDD9.toInt()
    private const val COLOR_ROW_ALT = 0xFFF4F7F6.toInt()
    private const val COLOR_SURFACE_SUBTLE = 0xFFF8FAF9.toInt()
    private const val COLOR_POSITIVE = 0xFF057054.toInt()
    private const val COLOR_EXPENSE = 0xFFC81E1E.toInt()
    private const val COLOR_EXPENSE_SOFT = 0xFFFEE2E2.toInt()
    private const val COLOR_AMBER = 0xFFB45309.toInt()
    private const val COLOR_AMBER_SOFT = 0xFFFEF3C7.toInt()

    private val fileDateFormat = SimpleDateFormat("yyyy-MM-dd", Locale.US)
    private val generatedDateFormat = SimpleDateFormat("MMM dd, yyyy · hh:mm a", Locale.US)
    private val rowDateFormat = SimpleDateFormat("MMM dd, HH:mm", Locale.US)

    fun suggestFileName(filter: DateFilter): String {
        val period = filter.label.replace(" ", "")
        val date = fileDateFormat.format(Date())
        return "AnilRideCalc_${period}_$date.pdf"
    }

    fun suggestFileName(summary: LedgerSummary): String {
        return if (summary.filter == DateFilter.TODAY) {
            val date = fileDateFormat.format(Date(summary.selectedDayMillis))
            "AnilRideCalc_Day_$date.pdf"
        } else {
            suggestFileName(summary.filter)
        }
    }

    suspend fun writeReportToUri(
        context: Context,
        uri: Uri,
        summary: LedgerSummary,
        driverName: String?,
        driverEmail: String?
    ): Result<Unit> = withContext(Dispatchers.IO) {
        try {
            val document = buildPdfDocument(
                summary = summary,
                driverName = driverName,
                driverEmail = driverEmail
            )
            try {
                val stream = context.contentResolver.openOutputStream(uri)
                    ?: throw IOException("Could not open selected destination for writing.")
                stream.use { output ->
                    document.writeTo(output)
                }
            } finally {
                document.close()
            }
            Result.success(Unit)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun buildPdfDocument(
        summary: LedgerSummary,
        driverName: String?,
        driverEmail: String?
    ): PdfDocument {
        val doc = PdfDocument()
        val generatedAt = generatedDateFormat.format(Date())
        val driverLabel = listOfNotNull(
            driverName?.takeIf { it.isNotBlank() },
            driverEmail?.takeIf { it.isNotBlank() }
        ).joinToString(" · ").ifBlank { "Anil RideCalc Driver" }

        val pages = mutableListOf<PdfDocument.Page>()

        fun startPage(isFirst: Boolean): Pair<PdfDocument.Page, Float> {
            val pageInfo = PdfDocument.PageInfo.Builder(PAGE_WIDTH, PAGE_HEIGHT, pages.size + 1).create()
            val page = doc.startPage(pageInfo)
            pages.add(page)
            val topY = if (isFirst) {
                drawFirstPageHeader(page.canvas, summary, driverLabel, generatedAt)
            } else {
                drawContinuationHeader(page.canvas, summary.periodLabel)
            }
            return page to topY
        }

        val initial = startPage(isFirst = true)
        var currentPage: PdfDocument.Page = initial.first
        var canvas: Canvas = currentPage.canvas
        var y: Float = initial.second

        fun finishCurrentAndStartNext(): Pair<PdfDocument.Page, Float> {
            drawFooter(currentPage.canvas, pages.size, driverEmail, generatedAt)
            doc.finishPage(currentPage)
            return startPage(isFirst = false)
        }

        // Ensure helper updates currentPage/canvas/y
        fun ensureSpace(needed: Float, onNewPage: (() -> Unit)? = null) {
            if (y + needed > MAX_BODY_Y) {
                val next = finishCurrentAndStartNext()
                currentPage = next.first
                canvas = next.second.let { currentPage.canvas }
                y = next.second
                onNewPage?.invoke()
            }
        }

        // KPI cards
        y = drawKpiGrid(canvas, y, summary)
        y += 14f

        // Profit allocation bar
        y = drawAllocationBarSection(canvas, y, summary)
        y += 16f

        // Platform breakdown table
        y = drawSectionTitle(canvas, y, "Platform Earnings Breakdown")
        y = drawPlatformTable(canvas, y, summary)
        y += 18f

        // Day-by-day summary when report spans multiple days
        if (summary.dailyGroups.size > 1) {
            ensureSpace(70f)
            y = drawSectionTitle(canvas, y, "Daily Breakdown (${summary.dailyGroups.size} days)")
            canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 19f, Paint().apply { color = COLOR_BRAND_SOFT })
            val dhb = y + 13f
            canvas.drawText("DATE", MARGIN_H + 6f, dhb, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true))
            canvas.drawText("TRIPS / EXP", MARGIN_H + 170f, dhb, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
            canvas.drawText("EARNED", MARGIN_H + 276f, dhb, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
            canvas.drawText("EXPENSES", MARGIN_H + 362f, dhb, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
            canvas.drawText("DUE", MARGIN_H + 438f, dhb, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
            canvas.drawText("DAY PROFIT", MARGIN_H + CONTENT_WIDTH - 6f, dhb, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
            y += 19f

            summary.dailyGroups.forEachIndexed { idx, group ->
                ensureSpace(20f)
                if (idx % 2 == 1) {
                    canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 19f, Paint().apply { color = COLOR_ROW_ALT })
                }
                val db = y + 13f
                canvas.drawText(group.label, MARGIN_H + 6f, db, bodyPaint(7.6f, COLOR_TEXT_PRIMARY, bold = true))
                canvas.drawText("${group.trips.size} / ${group.expenses.size}", MARGIN_H + 170f, db, monoPaint(7.4f, COLOR_TEXT_SECONDARY, align = Paint.Align.RIGHT))
                canvas.drawText(FormatUtils.formatAmount(group.totalEarning), MARGIN_H + 276f, db, monoPaint(7.5f, COLOR_POSITIVE, align = Paint.Align.RIGHT))
                canvas.drawText(FormatUtils.formatAmount(group.totalExpenses), MARGIN_H + 362f, db, monoPaint(7.5f, COLOR_EXPENSE, align = Paint.Align.RIGHT))
                canvas.drawText(FormatUtils.formatAmount(group.totalDueToApp), MARGIN_H + 438f, db, monoPaint(7.5f, if (group.totalDueToApp > 0) COLOR_AMBER else COLOR_TEXT_MUTED, align = Paint.Align.RIGHT))
                canvas.drawText(FormatUtils.formatAmount(group.dayProfit), MARGIN_H + CONTENT_WIDTH - 6f, db, monoPaint(7.6f, if (group.dayProfit >= 0) COLOR_BRAND_DARK else COLOR_EXPENSE, bold = true, align = Paint.Align.RIGHT))
                drawHorizontalLine(canvas, y + 19f, 0.5f, COLOR_BORDER)
                y += 19f
            }
            y += 16f
        }

        // Itemized Trips table
        ensureSpace(90f)
        y = drawSectionTitle(canvas, y, "Itemized Trips (${summary.filteredTrips.size})")
        if (summary.filteredTrips.isEmpty()) {
            y = drawEmptyNote(canvas, y, "No trips recorded during this period.")
        } else {
            y = drawTripTableHeader(canvas, y)
            summary.filteredTrips.forEachIndexed { idx, trip ->
                ensureSpace(22f) {
                    y = drawTripTableHeader(canvas, y)
                }
                val isAlt = idx % 2 == 1
                if (isAlt) {
                    val rowPaint = Paint().apply { color = COLOR_ROW_ALT }
                    canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 20f, rowPaint)
                }
                val textPaint = bodyPaint(7.6f, COLOR_TEXT_PRIMARY)
                val baseline = y + 13.5f

                canvas.drawText(formatRowDate(trip.effectiveMillis), MARGIN_H + 6f, baseline, bodyPaint(7.3f, COLOR_TEXT_SECONDARY))
                drawAppTag(canvas, MARGIN_H + 74f, y + 4.5f, trip.parsedAppType)
                val baseRef = trip.tripRef.ifBlank { trip.parsedPaymentMethod.displayName }
                val tags = buildList {
                    if (trip.discount > 0.0) add("-Disc ${FormatUtils.formatAmount(trip.discount)}")
                    if (trip.tip > 0.0) add("+Tip ${FormatUtils.formatAmount(trip.tip)}")
                }
                val refText = if (tags.isEmpty()) baseRef else "$baseRef (${tags.joinToString(", ")})"
                canvas.drawText(truncate(refText, 28), MARGIN_H + 128f, baseline, textPaint)
                canvas.drawText(FormatUtils.formatAmount(trip.customerPays.takeIf { it > 0 } ?: trip.fare), MARGIN_H + 308f, baseline, monoPaint(7.6f, COLOR_TEXT_PRIMARY, align = Paint.Align.RIGHT))
                canvas.drawText(FormatUtils.formatAmount(trip.totalDeductions), MARGIN_H + 368f, baseline, monoPaint(7.6f, COLOR_EXPENSE, align = Paint.Align.RIGHT))
                canvas.drawText(FormatUtils.formatAmount(trip.netEarning), MARGIN_H + 448f, baseline, monoPaint(7.6f, COLOR_POSITIVE, bold = true, align = Paint.Align.RIGHT))
                canvas.drawText(FormatUtils.formatAmount(trip.dueToApp), MARGIN_H + CONTENT_WIDTH - 6f, baseline, monoPaint(7.6f, if (trip.dueToApp > 0) COLOR_AMBER else COLOR_TEXT_MUTED, align = Paint.Align.RIGHT))

                drawHorizontalLine(canvas, y + 20f, 0.5f, COLOR_BORDER)
                y += 20f
            }
        }
        y += 18f

        // Itemized Expenses table
        ensureSpace(90f)
        y = drawSectionTitle(canvas, y, "Itemized Expenses (${summary.filteredExpenses.size})")
        if (summary.filteredExpenses.isEmpty()) {
            y = drawEmptyNote(canvas, y, "No expenses logged during this period.")
        } else {
            y = drawExpenseTableHeader(canvas, y)
            summary.filteredExpenses.forEachIndexed { idx, expense ->
                ensureSpace(22f) {
                    y = drawExpenseTableHeader(canvas, y)
                }
                if (idx % 2 == 1) {
                    val rowPaint = Paint().apply { color = COLOR_ROW_ALT }
                    canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 20f, rowPaint)
                }
                val baseline = y + 13.5f
                canvas.drawText(formatRowDate(expense.effectiveMillis), MARGIN_H + 6f, baseline, bodyPaint(7.3f, COLOR_TEXT_SECONDARY))
                canvas.drawText(expense.parsedCategory.displayName, MARGIN_H + 86f, baseline, bodyPaint(7.6f, COLOR_TEXT_PRIMARY, bold = true))
                canvas.drawText(expense.parsedScope.displayName, MARGIN_H + 178f, baseline, bodyPaint(7.6f, COLOR_TEXT_SECONDARY))
                canvas.drawText(truncate(expense.note.ifBlank { "—" }, 38), MARGIN_H + 244f, baseline, bodyPaint(7.6f, COLOR_TEXT_SECONDARY))
                canvas.drawText(
                    "- ${FormatUtils.formatAmount(expense.amount)}",
                    MARGIN_H + CONTENT_WIDTH - 6f,
                    baseline,
                    monoPaint(7.6f, COLOR_EXPENSE, bold = true, align = Paint.Align.RIGHT)
                )
                drawHorizontalLine(canvas, y + 20f, 0.5f, COLOR_BORDER)
                y += 20f
            }
            // Expenses subtotal row
            ensureSpace(24f)
            val subBg = Paint().apply { color = COLOR_EXPENSE_SOFT }
            canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 22f, subBg)
            canvas.drawText("Total Expenses", MARGIN_H + 6f, y + 14.5f, bodyPaint(8f, COLOR_EXPENSE, bold = true))
            canvas.drawText(
                "- NPR ${FormatUtils.formatAmount(summary.totalExpenses)}",
                MARGIN_H + CONTENT_WIDTH - 6f,
                y + 14.5f,
                monoPaint(8f, COLOR_EXPENSE, bold = true, align = Paint.Align.RIGHT)
            )
            y += 22f
        }
        y += 20f

        // Net Reconciliation Box
        ensureSpace(96f)
        drawSettlementBox(canvas, y, summary)

        // Draw footer on the final page (PdfDocument only keeps active canvas valid before finishPage)
        drawFooter(canvas, pages.size, driverEmail, generatedAt)
        doc.finishPage(currentPage)

        return doc
    }

    private fun drawFirstPageHeader(
        canvas: Canvas,
        summary: LedgerSummary,
        driverLabel: String,
        generatedAt: String
    ): Float {
        // Brand gradient banner
        val headerHeight = 96f
        val bgPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            shader = LinearGradient(
                0f, 0f, PAGE_WIDTH.toFloat(), headerHeight,
                COLOR_BRAND_DARK, COLOR_BRAND_MID, Shader.TileMode.CLAMP
            )
        }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), headerHeight, bgPaint)

        // Decorative translucent arc on top-right
        val decoPaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(26, 255, 255, 255)
        }
        canvas.drawCircle(PAGE_WIDTH - 40f, 18f, 74f, decoPaint)
        canvas.drawCircle(PAGE_WIDTH - 108f, 92f, 44f, decoPaint)

        // Logo badge ("AR")
        val badgeRect = RectF(MARGIN_H, 24f, MARGIN_H + 44f, 68f)
        val badgePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = Color.argb(48, 255, 255, 255) }
        canvas.drawRoundRect(badgeRect, 11f, 11f, badgePaint)
        val badgeText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        canvas.drawText("AR", badgeRect.centerX(), badgeRect.centerY() + 6f, badgeText)

        // Title & Subtitle
        val titlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 19f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        canvas.drawText("Anil RideCalc", MARGIN_H + 56f, 44f, titlePaint)

        val subtitlePaint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.argb(215, 255, 255, 255)
            textSize = 10.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        }
        canvas.drawText("Fare & Earnings Statement", MARGIN_H + 56f, 62f, subtitlePaint)

        // Period pill on right
        val pillText = "Period: ${summary.periodLabel}"
        val pillPaintText = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = Color.WHITE
            textSize = 9.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            textAlign = Paint.Align.CENTER
        }
        val pillWidth = pillPaintText.measureText(pillText) + 24f
        val pillRect = RectF(PAGE_WIDTH - MARGIN_H - pillWidth, 30f, PAGE_WIDTH - MARGIN_H, 54f)
        canvas.drawRoundRect(pillRect, 12f, 12f, badgePaint)
        canvas.drawText(pillText, pillRect.centerX(), pillRect.centerY() + 3.5f, pillPaintText)

        // Driver & meta strip right below header
        val stripBottom = headerHeight + 30f
        val stripPaint = Paint().apply { color = COLOR_SURFACE_SUBTLE }
        canvas.drawRect(0f, headerHeight, PAGE_WIDTH.toFloat(), stripBottom, stripPaint)
        drawHorizontalLine(canvas, stripBottom, 0.8f, COLOR_BORDER, fullWidth = true)

        canvas.drawText(
            "Account: ${truncate(driverLabel, 48)}",
            MARGIN_H,
            headerHeight + 19f,
            bodyPaint(8.5f, COLOR_TEXT_PRIMARY, bold = true)
        )
        canvas.drawText(
            "Currency: NPR   ·   Generated: $generatedAt",
            PAGE_WIDTH - MARGIN_H,
            headerHeight + 19f,
            bodyPaint(8f, COLOR_TEXT_SECONDARY, align = Paint.Align.RIGHT)
        )

        return stripBottom + 16f
    }

    private fun drawContinuationHeader(canvas: Canvas, periodLabel: String): Float {
        val barH = 38f
        val paint = Paint().apply { color = COLOR_BRAND_DARK }
        canvas.drawRect(0f, 0f, PAGE_WIDTH.toFloat(), barH, paint)
        canvas.drawText(
            "Anil RideCalc · Fare & Earnings ($periodLabel)",
            MARGIN_H,
            24f,
            bodyPaint(10f, Color.WHITE, bold = true)
        )
        canvas.drawText(
            "Continued",
            PAGE_WIDTH - MARGIN_H,
            24f,
            bodyPaint(9f, Color.argb(200, 255, 255, 255), align = Paint.Align.RIGHT)
        )
        return barH + 18f
    }

    private fun drawKpiGrid(canvas: Canvas, startY: Float, summary: LedgerSummary): Float {
        val gap = 10f
        val cardW = (CONTENT_WIDTH - gap * 3) / 4f
        val cardH = 60f
        val profitPositive = summary.takeHomeProfit >= 0.0

        drawKpiCard(
            canvas = canvas,
            rect = RectF(MARGIN_H, startY, MARGIN_H + cardW, startY + cardH),
            label = "TAKE-HOME PROFIT",
            value = "NPR ${FormatUtils.formatAmount(summary.takeHomeProfit)}",
            sub = "${summary.filteredTrips.size} trips · ${summary.filteredExpenses.size} exp",
            bgColor = if (profitPositive) COLOR_BRAND_SOFT else COLOR_EXPENSE_SOFT,
            borderColor = if (profitPositive) COLOR_BRAND_MID else COLOR_EXPENSE,
            valueColor = if (profitPositive) COLOR_BRAND_DARK else COLOR_EXPENSE
        )

        val x2 = MARGIN_H + (cardW + gap)
        drawKpiCard(
            canvas = canvas,
            rect = RectF(x2, startY, x2 + cardW, startY + cardH),
            label = "NET EARNINGS",
            value = "NPR ${FormatUtils.formatAmount(summary.totalNetEarning)}",
            sub = "After fees & taxes",
            bgColor = Color.WHITE,
            borderColor = COLOR_BORDER,
            valueColor = COLOR_POSITIVE
        )

        val x3 = MARGIN_H + (cardW + gap) * 2
        drawKpiCard(
            canvas = canvas,
            rect = RectF(x3, startY, x3 + cardW, startY + cardH),
            label = "EXPENSES",
            value = "NPR ${FormatUtils.formatAmount(summary.totalExpenses)}",
            sub = "Fuel, service & more",
            bgColor = Color.WHITE,
            borderColor = COLOR_BORDER,
            valueColor = COLOR_EXPENSE
        )

        val x4 = MARGIN_H + (cardW + gap) * 3
        drawKpiCard(
            canvas = canvas,
            rect = RectF(x4, startY, x4 + cardW, startY + cardH),
            label = "DUE TO APPS",
            value = "NPR ${FormatUtils.formatAmount(summary.totalDueToApp)}",
            sub = "Cash settlement",
            bgColor = COLOR_AMBER_SOFT,
            borderColor = 0xFFF59E0B.toInt(),
            valueColor = COLOR_AMBER
        )

        return startY + cardH
    }

    private fun drawKpiCard(
        canvas: Canvas,
        rect: RectF,
        label: String,
        value: String,
        sub: String,
        bgColor: Int,
        borderColor: Int,
        valueColor: Int
    ) {
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = bgColor }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = borderColor
            style = Paint.Style.STROKE
            strokeWidth = 0.8f
        }
        canvas.drawRoundRect(rect, 8f, 8f, fill)
        canvas.drawRoundRect(rect, 8f, 8f, stroke)

        canvas.drawText(label, rect.left + 10f, rect.top + 16f, bodyPaint(6.8f, COLOR_TEXT_SECONDARY, bold = true))
        val maxTextW = rect.width() - 20f
        var fontSize = 10.6f
        var valPaint = monoPaint(fontSize, valueColor, bold = true)
        while (valPaint.measureText(value) > maxTextW && fontSize > 6.5f) {
            fontSize -= 0.5f
            valPaint = monoPaint(fontSize, valueColor, bold = true)
        }
        canvas.drawText(value, rect.left + 10f, rect.top + 36f, valPaint)
        canvas.drawText(sub, rect.left + 10f, rect.top + 50f, bodyPaint(6.8f, COLOR_TEXT_MUTED))
    }

    private fun drawAllocationBarSection(canvas: Canvas, startY: Float, summary: LedgerSummary): Float {
        val boxRect = RectF(MARGIN_H, startY, MARGIN_H + CONTENT_WIDTH, startY + 46f)
        val fill = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE_SUBTLE }
        val stroke = Paint(Paint.ANTI_ALIAS_FLAG).apply {
            color = COLOR_BORDER
            style = Paint.Style.STROKE
            strokeWidth = 0.6f
        }
        canvas.drawRoundRect(boxRect, 8f, 8f, fill)
        canvas.drawRoundRect(boxRect, 8f, 8f, stroke)

        val profit = summary.takeHomeProfit.coerceAtLeast(0.0)
        val expenses = summary.totalExpenses.coerceAtLeast(0.0)
        val fees = summary.totalDeductions.coerceAtLeast(0.0)
        val total = (profit + expenses + fees).takeIf { it > 0.0 } ?: 1.0

        val barLeft = boxRect.left + 12f
        val barRight = boxRect.right - 12f
        val barW = barRight - barLeft
        val barTop = boxRect.top + 12f
        val barBottom = barTop + 10f

        canvas.drawRoundRect(
            RectF(barLeft, barTop, barRight, barBottom),
            5f, 5f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE2E8E5.toInt() }
        )

        var x = barLeft
        if (profit > 0) {
            val w = (profit / total).toFloat() * barW
            canvas.drawRect(x, barTop, x + w, barBottom, Paint().apply { color = COLOR_BRAND_MID })
            x += w
        }
        if (expenses > 0) {
            val w = (expenses / total).toFloat() * barW
            canvas.drawRect(x, barTop, x + w, barBottom, Paint().apply { color = COLOR_EXPENSE })
            x += w
        }
        if (fees > 0) {
            val w = (fees / total).toFloat() * barW
            canvas.drawRect(x, barTop, (x + w).coerceAtMost(barRight), barBottom, Paint().apply { color = 0xFFF59E0B.toInt() })
        }

        val legendY = boxRect.bottom - 10f
        var lx = barLeft
        lx = drawLegendItem(canvas, lx, legendY, COLOR_BRAND_MID, "Profit ${FormatUtils.formatPct(profit / total * 100)}")
        lx = drawLegendItem(canvas, lx + 20f, legendY, COLOR_EXPENSE, "Expenses ${FormatUtils.formatPct(expenses / total * 100)}")
        drawLegendItem(canvas, lx + 20f, legendY, 0xFFF59E0B.toInt(), "Fees & Tax ${FormatUtils.formatPct(fees / total * 100)}")

        return boxRect.bottom
    }

    private fun drawLegendItem(canvas: Canvas, x: Float, baselineY: Float, dotColor: Int, text: String): Float {
        canvas.drawCircle(x + 3.5f, baselineY - 2.5f, 3.2f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = dotColor })
        val paint = bodyPaint(7.6f, COLOR_TEXT_SECONDARY, bold = true)
        canvas.drawText(text, x + 10f, baselineY, paint)
        return x + 10f + paint.measureText(text)
    }

    private fun drawSectionTitle(canvas: Canvas, y: Float, title: String): Float {
        // Accent vertical bar
        canvas.drawRoundRect(
            RectF(MARGIN_H, y + 1f, MARGIN_H + 3.5f, y + 13f),
            2f, 2f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_BRAND_MID }
        )
        canvas.drawText(title, MARGIN_H + 9f, y + 11.5f, bodyPaint(10.5f, COLOR_TEXT_PRIMARY, bold = true))
        return y + 19f
    }

    private fun drawPlatformTable(canvas: Canvas, startY: Float, summary: LedgerSummary): Float {
        var y = startY
        // Header row
        canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 20f, Paint().apply { color = COLOR_BRAND_SOFT })
        val hb = y + 13.5f
        canvas.drawText("PLATFORM", MARGIN_H + 6f, hb, bodyPaint(7.2f, COLOR_BRAND_DARK, bold = true))
        canvas.drawText("TRIPS", MARGIN_H + 130f, hb, bodyPaint(7.2f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("GROSS FARE", MARGIN_H + 216f, hb, bodyPaint(7.2f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("FEES / TAX", MARGIN_H + 300f, hb, bodyPaint(7.2f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("SHARE", MARGIN_H + 349f, hb, bodyPaint(7.2f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.CENTER))
        canvas.drawText("NET EARNING", MARGIN_H + 452f, hb, bodyPaint(7.2f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("DUE TO APP", MARGIN_H + CONTENT_WIDTH - 6f, hb, bodyPaint(7.2f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
        y += 20f

        val maxNet = summary.appSummaries.maxOfOrNull { it.netEarning }?.coerceAtLeast(1.0) ?: 1.0
        summary.appSummaries.forEachIndexed { idx, appSum ->
            if (idx % 2 == 1) {
                canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 22f, Paint().apply { color = COLOR_ROW_ALT })
            }
            val b = y + 14.5f
            val accent = appColor(appSum.appType)
            canvas.drawCircle(MARGIN_H + 11f, y + 11f, 3.8f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent })
            canvas.drawText(appSum.appType.displayName, MARGIN_H + 20f, b, bodyPaint(8.2f, COLOR_TEXT_PRIMARY, bold = true))
            canvas.drawText(appSum.tripCount.toString(), MARGIN_H + 130f, b, monoPaint(8f, COLOR_TEXT_PRIMARY, align = Paint.Align.RIGHT))
            canvas.drawText(FormatUtils.formatAmount(appSum.grossFare), MARGIN_H + 216f, b, monoPaint(8f, COLOR_TEXT_SECONDARY, align = Paint.Align.RIGHT))
            canvas.drawText(FormatUtils.formatAmount(appSum.totalDeductions), MARGIN_H + 300f, b, monoPaint(8f, COLOR_EXPENSE, align = Paint.Align.RIGHT))

            // Inline mini bar
            val barL = MARGIN_H + 322f
            val barW = 54f
            canvas.drawRoundRect(
                RectF(barL, y + 8.5f, barL + barW, y + 13.5f), 2.5f, 2.5f,
                Paint(Paint.ANTI_ALIAS_FLAG).apply { color = 0xFFE2E8E5.toInt() }
            )
            val ratio = (appSum.netEarning / maxNet).toFloat().coerceIn(0f, 1f)
            if (ratio > 0f) {
                canvas.drawRoundRect(
                    RectF(barL, y + 8.5f, barL + barW * ratio, y + 13.5f), 2.5f, 2.5f,
                    Paint(Paint.ANTI_ALIAS_FLAG).apply { color = accent }
                )
            }

            canvas.drawText(FormatUtils.formatAmount(appSum.netEarning), MARGIN_H + 452f, b, monoPaint(8f, COLOR_POSITIVE, bold = true, align = Paint.Align.RIGHT))
            canvas.drawText(FormatUtils.formatAmount(appSum.dueToApp), MARGIN_H + CONTENT_WIDTH - 6f, b, monoPaint(8f, if (appSum.dueToApp > 0) COLOR_AMBER else COLOR_TEXT_MUTED, align = Paint.Align.RIGHT))
            drawHorizontalLine(canvas, y + 22f, 0.5f, COLOR_BORDER)
            y += 22f
        }

        // Totals row
        canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 22f, Paint().apply { color = COLOR_SURFACE_SUBTLE })
        val tb = y + 14.5f
        canvas.drawText("TOTAL", MARGIN_H + 6f, tb, bodyPaint(8f, COLOR_TEXT_PRIMARY, bold = true))
        canvas.drawText(summary.filteredTrips.size.toString(), MARGIN_H + 130f, tb, monoPaint(8f, COLOR_TEXT_PRIMARY, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText(FormatUtils.formatAmount(summary.totalGrossFare), MARGIN_H + 216f, tb, monoPaint(8f, COLOR_TEXT_PRIMARY, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText(FormatUtils.formatAmount(summary.totalDeductions), MARGIN_H + 300f, tb, monoPaint(8f, COLOR_EXPENSE, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText(FormatUtils.formatAmount(summary.totalNetEarning), MARGIN_H + 452f, tb, monoPaint(8f, COLOR_POSITIVE, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText(FormatUtils.formatAmount(summary.totalDueToApp), MARGIN_H + CONTENT_WIDTH - 6f, tb, monoPaint(8f, COLOR_AMBER, bold = true, align = Paint.Align.RIGHT))
        drawHorizontalLine(canvas, y + 22f, 0.9f, COLOR_BRAND_MID)
        return y + 22f
    }

    private fun drawTripTableHeader(canvas: Canvas, y: Float): Float {
        canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 19f, Paint().apply { color = COLOR_BRAND_SOFT })
        val b = y + 13f
        canvas.drawText("DATE / TIME", MARGIN_H + 6f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true))
        canvas.drawText("APP", MARGIN_H + 74f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true))
        canvas.drawText("REF / PAYMENT", MARGIN_H + 128f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true))
        canvas.drawText("PASS. PAID", MARGIN_H + 308f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("FEES/TAX", MARGIN_H + 368f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("NET EARNING", MARGIN_H + 448f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
        canvas.drawText("DUE", MARGIN_H + CONTENT_WIDTH - 6f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
        return y + 19f
    }

    private fun drawExpenseTableHeader(canvas: Canvas, y: Float): Float {
        canvas.drawRect(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 19f, Paint().apply { color = COLOR_BRAND_SOFT })
        val b = y + 13f
        canvas.drawText("DATE / TIME", MARGIN_H + 6f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true))
        canvas.drawText("CATEGORY", MARGIN_H + 86f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true))
        canvas.drawText("SCOPE", MARGIN_H + 178f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true))
        canvas.drawText("NOTE", MARGIN_H + 244f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true))
        canvas.drawText("AMOUNT (NPR)", MARGIN_H + CONTENT_WIDTH - 6f, b, bodyPaint(6.9f, COLOR_BRAND_DARK, bold = true, align = Paint.Align.RIGHT))
        return y + 19f
    }

    private fun drawSettlementBox(canvas: Canvas, y: Float, summary: LedgerSummary) {
        val rect = RectF(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 78f)
        canvas.drawRoundRect(rect, 10f, 10f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE_SUBTLE })
        canvas.drawRoundRect(
            rect, 10f, 10f,
            Paint(Paint.ANTI_ALIAS_FLAG).apply {
                color = COLOR_BORDER
                style = Paint.Style.STROKE
                strokeWidth = 0.8f
            }
        )

        canvas.drawText("Reconciliation Summary", rect.left + 14f, rect.top + 18f, bodyPaint(9.5f, COLOR_TEXT_PRIMARY, bold = true))
        canvas.drawText("Total Net Driver Earnings", rect.left + 14f, rect.top + 34f, bodyPaint(8.2f, COLOR_TEXT_SECONDARY))
        canvas.drawText("NPR ${FormatUtils.formatAmount(summary.totalNetEarning)}", rect.right - 14f, rect.top + 34f, monoPaint(8.2f, COLOR_POSITIVE, bold = true, align = Paint.Align.RIGHT))

        canvas.drawText("Less: Logged Operating Expenses", rect.left + 14f, rect.top + 48f, bodyPaint(8.2f, COLOR_TEXT_SECONDARY))
        canvas.drawText("- NPR ${FormatUtils.formatAmount(summary.totalExpenses)}", rect.right - 14f, rect.top + 48f, monoPaint(8.2f, COLOR_EXPENSE, align = Paint.Align.RIGHT))

        drawHorizontalLine(canvas, rect.top + 54f, 0.7f, COLOR_BORDER, left = rect.left + 14f, right = rect.right - 14f)

        val profitPositive = summary.takeHomeProfit >= 0.0
        canvas.drawText("Final Take-Home Profit", rect.left + 14f, rect.top + 69f, bodyPaint(9.5f, COLOR_TEXT_PRIMARY, bold = true))
        canvas.drawText(
            "NPR ${FormatUtils.formatAmount(summary.takeHomeProfit)}",
            rect.right - 14f,
            rect.top + 69f,
            monoPaint(10.5f, if (profitPositive) COLOR_BRAND_DARK else COLOR_EXPENSE, bold = true, align = Paint.Align.RIGHT)
        )
    }

    private fun drawEmptyNote(canvas: Canvas, y: Float, text: String): Float {
        val rect = RectF(MARGIN_H, y, MARGIN_H + CONTENT_WIDTH, y + 28f)
        canvas.drawRoundRect(rect, 6f, 6f, Paint(Paint.ANTI_ALIAS_FLAG).apply { color = COLOR_SURFACE_SUBTLE })
        canvas.drawText(text, rect.left + 12f, rect.top + 17.5f, bodyPaint(8f, COLOR_TEXT_MUTED))
        return rect.bottom
    }

    private fun drawAppTag(canvas: Canvas, x: Float, y: Float, appType: AppType) {
        val color = appColor(appType)
        val label = appType.displayName
        val labelPaint = bodyPaint(6.8f, color, bold = true, align = Paint.Align.CENTER)
        val w = (labelPaint.measureText(label) + 10f).coerceAtLeast(38f)
        val rect = RectF(x, y, x + w, y + 11f)
        val bgColor = Color.argb(32, Color.red(color), Color.green(color), Color.blue(color))
        canvas.drawRoundRect(rect, 4f, 4f, Paint(Paint.ANTI_ALIAS_FLAG).apply { this.color = bgColor })
        canvas.drawText(label, rect.centerX(), rect.centerY() + 2.4f, labelPaint)
    }

    private fun drawFooter(canvas: Canvas, pageNumber: Int, driverEmail: String?, generatedAt: String) {
        drawHorizontalLine(canvas, FOOTER_Y - 12f, 0.5f, COLOR_BORDER)
        val leftText = "Generated by Anil RideCalc" + (driverEmail?.takeIf { it.isNotBlank() }?.let { " · $it" } ?: "")
        canvas.drawText(leftText, MARGIN_H, FOOTER_Y, bodyPaint(7.2f, COLOR_TEXT_MUTED))
        canvas.drawText(
            "$generatedAt   ·   Page $pageNumber",
            PAGE_WIDTH - MARGIN_H,
            FOOTER_Y,
            bodyPaint(7.2f, COLOR_TEXT_MUTED, align = Paint.Align.RIGHT)
        )
    }

    private fun drawHorizontalLine(
        canvas: Canvas,
        y: Float,
        strokeWidth: Float,
        color: Int,
        fullWidth: Boolean = false,
        left: Float = if (fullWidth) 0f else MARGIN_H,
        right: Float = if (fullWidth) PAGE_WIDTH.toFloat() else MARGIN_H + CONTENT_WIDTH
    ) {
        canvas.drawLine(
            left, y, right, y,
            Paint().apply {
                this.color = color
                this.strokeWidth = strokeWidth
            }
        )
    }

    private fun appColor(appType: AppType): Int = when (appType) {
        AppType.PATHAO -> 0xFFE11D48.toInt()
        AppType.INDRIVE -> 0xFF4D7C0F.toInt()
        AppType.UBER -> 0xFF18181B.toInt()
        AppType.HOMUCH -> 0xFF0369A1.toInt()
    }

    private fun bodyPaint(
        size: Float,
        color: Int,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        textAlign = align
        typeface = Typeface.create(Typeface.SANS_SERIF, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun monoPaint(
        size: Float,
        color: Int,
        bold: Boolean = false,
        align: Paint.Align = Paint.Align.LEFT
    ): Paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        this.color = color
        textSize = size
        textAlign = align
        typeface = Typeface.create(Typeface.MONOSPACE, if (bold) Typeface.BOLD else Typeface.NORMAL)
    }

    private fun formatRowDate(millis: Long): String =
        if (millis > 0L) rowDateFormat.format(Date(millis)) else "—"

    private fun truncate(text: String, maxChars: Int): String =
        if (text.length <= maxChars) text else text.take(maxChars - 1) + "…"
}
