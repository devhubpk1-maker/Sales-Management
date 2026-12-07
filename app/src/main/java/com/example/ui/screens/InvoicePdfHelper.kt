package com.example.ui.screens

import android.content.Context
import android.content.Intent
import android.graphics.Canvas
import android.graphics.DashPathEffect
import android.graphics.Paint
import android.graphics.RectF
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.os.Bundle
import android.os.CancellationSignal
import android.os.ParcelFileDescriptor
import android.print.PageRange
import android.print.PrintAttributes
import android.print.PrintDocumentAdapter
import android.print.PrintDocumentInfo
import android.print.PrintManager
import androidx.core.content.FileProvider
import com.example.data.formatRs
import java.io.File
import java.io.FileOutputStream
import java.io.OutputStream

data class InvoiceRenderData(
  val saleId: String,
  val invoiceNo: String,
  val dateDisplay: String,
  val customerDisplay: String,
  val phone: String?,
  val modelDisplay: String,
  val reseller: String?,
  val courier: String?,
  val trackingId: String?,
  val paymentText: String,
  val isPaid: Boolean,
  val totalAmountText: String,
  val notes: String?,
  val showBusinessCopy: Boolean,
  val costText: String?,
  val resellerPriceText: String?,
  val ourProfitText: String?,
  val isNegativeProfit: Boolean,
  val resellerProfitText: String?,
)

object InvoicePdfHelper {
  fun writePdfToStream(
    data: InvoiceRenderData,
    accentColorInt: Int,
    onAccentColorInt: Int,
    output: OutputStream,
  ) {
    val pdf = PdfDocument()
    try {
      // A5-like clean receipt proportions (420 x 620 pt)
      val pageWidth = 420
      val pageHeight = 620
      val pageInfo = PdfDocument.PageInfo.Builder(pageWidth, pageHeight, 1).create()
      val page = pdf.startPage(pageInfo)
      drawReceiptPage(page.canvas, pageWidth, pageHeight, data, accentColorInt, onAccentColorInt)
      pdf.finishPage(page)
      pdf.writeTo(output)
    } finally {
      pdf.close()
    }
  }

  internal fun drawReceiptPage(
    canvas: Canvas,
    width: Int,
    height: Int,
    data: InvoiceRenderData,
    accentColorInt: Int,
    onAccentColorInt: Int,
  ) {
    val bgPaint = Paint().apply { color = android.graphics.Color.WHITE }
    canvas.drawRect(0f, 0f, width.toFloat(), height.toFloat(), bgPaint)

    val margin = 28f
    val contentWidth = width - margin * 2f

    // Header band
    val headerTop = 28f
    val headerHeight = 72f
    val headerRect = RectF(margin, headerTop, width - margin, headerTop + headerHeight)
    val headerPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = accentColorInt
        style = Paint.Style.FILL
      }
    canvas.drawRoundRect(headerRect, 14f, 14f, headerPaint)

    val brandPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = onAccentColorInt
        textSize = 18f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      }
    val subHeaderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = onAccentColorInt
        alpha = 215
        textSize = 11f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
      }
    val invPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = onAccentColorInt
        textSize = 13f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
    val datePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = onAccentColorInt
        alpha = 215
        textSize = 11f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
      }

    canvas.drawText("DEAL HEAVEN", margin + 18f, headerTop + 31f, brandPaint)
    canvas.drawText("Sheikhupura, Punjab", margin + 18f, headerTop + 50f, subHeaderPaint)
    canvas.drawText(data.invoiceNo, width - margin - 18f, headerTop + 31f, invPaint)
    canvas.drawText(data.dateDisplay, width - margin - 18f, headerTop + 50f, datePaint)

    val labelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF5B6168.toInt()
        textSize = 12f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
      }
    val valuePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF17191C.toInt()
        textSize = 12f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
    val monoPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF17191C.toInt()
        textSize = 11.5f
        typeface = Typeface.create(Typeface.MONOSPACE, Typeface.NORMAL)
        textAlign = Paint.Align.RIGHT
      }

    var y = headerTop + headerHeight + 28f
    val leftX = margin + 12f
    val rightX = width - margin - 12f

    fun drawRow(label: String, value: String, useMono: Boolean = false, customColor: Int? = null) {
      canvas.drawText(label, leftX, y, labelPaint)
      val p = if (useMono) Paint(monoPaint) else Paint(valuePaint)
      if (customColor != null) p.color = customColor
      canvas.drawText(value.take(36), rightX, y, p)
      y += 24f
    }

    drawRow("Customer", data.customerDisplay)
    data.phone?.takeIf { it.isNotBlank() }?.let { drawRow("Phone", it, useMono = true) }
    drawRow("Model", data.modelDisplay)
    data.reseller?.takeIf { it.isNotBlank() }?.let { drawRow("Reseller", it) }
    val trackingCombined =
      listOfNotNull(
        data.courier?.takeIf { it.isNotBlank() },
        data.trackingId?.takeIf { it.isNotBlank() },
      ).joinToString(" · ")
    if (trackingCombined.isNotBlank()) {
      drawRow("Tracking", trackingCombined, useMono = true)
    }
    drawRow(
      "Payment",
      data.paymentText,
      customColor = if (data.isPaid) 0xFF0B7A55.toInt() else 0xFFB42318.toInt(),
    )

    if (data.showBusinessCopy) {
      y += 4f
      val dashPaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFFC9B27A.toInt()
          strokeWidth = 1.2f
          pathEffect = DashPathEffect(floatArrayOf(8f, 6f), 0f)
        }
      canvas.drawLine(leftX, y, rightX, y, dashPaint)
      y += 22f

      val bizColor = 0xFF6B5212.toInt()
      val bizLabelPaint = Paint(labelPaint).apply { color = bizColor }
      val bizValuePaint = Paint(monoPaint).apply { color = bizColor }

      data.costText?.let {
        canvas.drawText("Cost", leftX, y, bizLabelPaint)
        canvas.drawText(it, rightX, y, bizValuePaint)
        y += 22f
      }
      data.resellerPriceText?.let {
        canvas.drawText("Their price to customer", leftX, y, bizLabelPaint)
        canvas.drawText(it, rightX, y, bizValuePaint)
        y += 22f
      }
      data.ourProfitText?.let {
        val profitColor = if (data.isNegativeProfit) 0xFFB42318.toInt() else 0xFF0B7A55.toInt()
        val pLabel = Paint(labelPaint).apply {
          color = profitColor
          typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        }
        val pVal = Paint(monoPaint).apply {
          color = profitColor
          typeface = Typeface.create(Typeface.MONOSPACE, Typeface.BOLD)
        }
        canvas.drawText("Our profit", leftX, y, pLabel)
        canvas.drawText(it, rightX, y, pVal)
        y += 22f
      }
      data.resellerProfitText?.let {
        canvas.drawText("Reseller profit", leftX, y, bizLabelPaint)
        canvas.drawText(it, rightX, y, bizValuePaint)
        y += 22f
      }
    }

    y += 6f
    val linePaint =
      Paint().apply {
        color = 0xFF17191C.toInt()
        strokeWidth = 2f
      }
    canvas.drawLine(leftX, y, rightX, y, linePaint)
    y += 28f

    val totalLabelPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF17191C.toInt()
        textSize = 15f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
      }
    val totalValuePaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF17191C.toInt()
        textSize = 22f
        typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
        textAlign = Paint.Align.RIGHT
      }
    canvas.drawText("Total", leftX, y, totalLabelPaint)
    canvas.drawText(data.totalAmountText, rightX, y, totalValuePaint)
    y += 28f

    data.notes?.takeIf { it.isNotBlank() }?.let { note ->
      val notePaint =
        Paint(Paint.ANTI_ALIAS_FLAG).apply {
          color = 0xFF5B6168.toInt()
          textSize = 11f
        }
      canvas.drawText("Note: ${note.take(54)}", leftX, y, notePaint)
    }

    val footerPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFF8C949C.toInt()
        textSize = 10f
        textAlign = Paint.Align.CENTER
      }
    canvas.drawText(
      if (data.showBusinessCopy) "Business Copy · Confidential"
      else "Thank you for choosing Deal Heaven · ${formatRs(0).replace("0", "").trim()}",
      width / 2f,
      height - 24f,
      footerPaint,
    )
    // Border around receipt
    val borderPaint =
      Paint(Paint.ANTI_ALIAS_FLAG).apply {
        color = 0xFFE2E6EA.toInt()
        style = Paint.Style.STROKE
        strokeWidth = 1f
      }
    canvas.drawRoundRect(
      RectF(margin, headerTop, width - margin, (y + 24f).coerceAtMost(height - 40f)),
      14f,
      14f,
      borderPaint,
    )
  }

  fun createPdfFile(
    context: Context,
    data: InvoiceRenderData,
    accentColorInt: Int,
    onAccentColorInt: Int,
  ): File {
    val dir = File(context.cacheDir, "invoices").apply { mkdirs() }
    val safeName = data.invoiceNo.replace(Regex("[^A-Za-z0-9._-]"), "_")
    val suffix = if (data.showBusinessCopy) "_business" else ""
    val file = File(dir, "DealHeaven_${safeName}$suffix.pdf")
    FileOutputStream(file).use { out ->
      writePdfToStream(data, accentColorInt, onAccentColorInt, out)
    }
    return file
  }

  fun sharePdf(
    context: Context,
    data: InvoiceRenderData,
    accentColorInt: Int,
    onAccentColorInt: Int,
  ): Result<Unit> {
    return runCatching {
      val file = createPdfFile(context, data, accentColorInt, onAccentColorInt)
      val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
      val sendIntent =
        Intent(Intent.ACTION_SEND).apply {
          type = "application/pdf"
          putExtra(Intent.EXTRA_STREAM, uri)
          putExtra(Intent.EXTRA_SUBJECT, "Deal Heaven Invoice ${data.invoiceNo}")
          putExtra(Intent.EXTRA_TEXT, "Invoice ${data.invoiceNo} · ${data.modelDisplay} · ${data.totalAmountText}")
          addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
      val chooser = Intent.createChooser(sendIntent, "Share invoice PDF").apply {
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
      }
      context.startActivity(chooser)
    }
  }

  fun printPdf(
    context: Context,
    data: InvoiceRenderData,
    accentColorInt: Int,
    onAccentColorInt: Int,
  ): Result<Unit> {
    return runCatching {
      val printManager =
        context.getSystemService(Context.PRINT_SERVICE) as? PrintManager
          ?: error("Print service unavailable.")
      val jobName = "DealHeaven_${data.invoiceNo}"
      val adapter =
        object : PrintDocumentAdapter() {
          override fun onLayout(
            oldAttributes: PrintAttributes?,
            newAttributes: PrintAttributes,
            cancellationSignal: CancellationSignal?,
            callback: LayoutResultCallback,
            extras: Bundle?,
          ) {
            if (cancellationSignal?.isCanceled == true) {
              callback.onLayoutCancelled()
              return
            }
            val info =
              PrintDocumentInfo.Builder("$jobName.pdf")
                .setContentType(PrintDocumentInfo.CONTENT_TYPE_DOCUMENT)
                .setPageCount(1)
                .build()
            callback.onLayoutFinished(info, true)
          }

          override fun onWrite(
            pages: Array<out PageRange>,
            destination: ParcelFileDescriptor,
            cancellationSignal: CancellationSignal?,
            callback: WriteResultCallback,
          ) {
            if (cancellationSignal?.isCanceled == true) {
              callback.onWriteCancelled()
              return
            }
            try {
              FileOutputStream(destination.fileDescriptor).use { out ->
                writePdfToStream(data, accentColorInt, onAccentColorInt, out)
              }
              callback.onWriteFinished(arrayOf(PageRange.ALL_PAGES))
            } catch (e: Exception) {
              callback.onWriteFailed(e.message)
            }
          }
        }
      printManager.print(jobName, adapter, PrintAttributes.Builder().build())
    }
  }
}
