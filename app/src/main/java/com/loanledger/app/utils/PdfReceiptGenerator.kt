package com.loanledger.app.utils

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import androidx.core.content.FileProvider
import com.loanledger.app.data.local.LoanEntity
import com.loanledger.app.data.local.PaymentEntity
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.*

object PdfReceiptGenerator {

    fun generatePaymentReceipt(
        context: Context,
        payment: PaymentEntity,
        loan: LoanEntity,
        lenderName: String,
        borrowerName: String
    ): Uri? {
        val pdfDocument = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create() // A4 Size
        val page = pdfDocument.startPage(pageInfo)
        val canvas: Canvas = page.canvas
        
        val paint = Paint().apply { isAntiAlias = true }
        val margin = 40f
        val pageWidth = 595f
        
        // 2. Navy Blue Header #1A3C5E
        paint.color = Color.parseColor("#1A3C5E")
        canvas.drawRect(0f, 0f, pageWidth, 80f, paint)
        
        // 3. Header Text (White)
        paint.color = Color.WHITE
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
        paint.textSize = 24f
        canvas.drawText("LoanLedger", margin, 45f, paint)
        
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 14f
        canvas.drawText("Payment Receipt", margin, 65f, paint)
        
        // Separator after header
        paint.color = Color.parseColor("#E0E0E0")
        paint.strokeWidth = 1f
        canvas.drawLine(margin, 100f, pageWidth - margin, 100f, paint)
        
        // 4. Content Start
        var currentY = 140f
        val rowHeight = 30f
        val labelX = margin
        val valueX = margin + 160f
        
        val dateFormat = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.getDefault())
        val receiptData = listOf(
            "Receipt Number" to payment.id.takeLast(8).uppercase(),
            "Date" to dateFormat.format(Date(payment.paymentDate)),
            "Lender Name" to lenderName,
            "Borrower Name" to borrowerName,
            "Loan Principal" to AmountFormatter.formatIndianCurrency(loan.principalAmount),
            "Amount Paid" to AmountFormatter.formatIndianCurrency(payment.amount),
            "Payment Mode" to payment.paymentMode,
            "Reference No" to (payment.referenceNumber ?: "N/A"),
            "Status" to "Confirmed"
        )
        
        // 5 & 7. Receipt details table
        receiptData.forEachIndexed { index, pair ->
            // Alternating Row Background #F5F5F5
            if (index % 2 != 0) {
                paint.color = Color.parseColor("#F5F5F5")
                canvas.drawRect(margin, currentY - 20f, pageWidth - margin, currentY + 10f, paint)
            }
            
            // Labels (Bold Black)
            paint.color = Color.BLACK
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
            paint.textSize = 13f
            canvas.drawText("${pair.first}:", labelX + 10f, currentY, paint)
            
            // Values (Normal Black)
            paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
            if (pair.first == "Status") {
                // 6. Confirmed Badge
                val badgeWidth = 75f
                val badgeHeight = 18f
                val badgePaint = Paint().apply { 
                    color = Color.parseColor("#2E7D32")
                    isAntiAlias = true
                }
                canvas.drawRoundRect(valueX + 10f, currentY - 14f, valueX + 10f + badgeWidth, currentY + 4f, 4f, 4f, badgePaint)
                
                paint.color = Color.WHITE
                paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.BOLD)
                paint.textSize = 9f
                paint.textAlign = Paint.Align.CENTER
                canvas.drawText("CONFIRMED", valueX + 10f + (badgeWidth / 2), currentY - 1f, paint)
                paint.textAlign = Paint.Align.LEFT
            } else {
                canvas.drawText(pair.second, valueX + 10f, currentY, paint)
            }
            
            currentY += rowHeight
        }
        
        // Footer separator
        currentY += 20f
        paint.color = Color.parseColor("#E0E0E0")
        canvas.drawLine(margin, currentY, pageWidth - margin, currentY, paint)
        
        // 7. Footer Text (Plain Grey)
        currentY += 40f
        paint.color = Color.parseColor("#757575")
        paint.typeface = Typeface.create(Typeface.DEFAULT, Typeface.NORMAL)
        paint.textSize = 11f
        paint.textAlign = Paint.Align.CENTER
        canvas.drawText("This is a system generated receipt from LoanLedger app", pageWidth / 2, currentY, paint)
        
        pdfDocument.finishPage(page)
        
        val file = File(context.getExternalFilesDir(null), "Receipt_${payment.id.takeLast(8)}.pdf")
        return try {
            val fos = FileOutputStream(file)
            pdfDocument.writeTo(fos)
            fos.close()
            pdfDocument.close()
            FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        } catch (e: Exception) {
            e.printStackTrace()
            pdfDocument.close()
            null
        }
    }
}
