package com.mahadigiweb.rakshak.engine

import android.content.Context
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.pdf.PdfDocument
import com.mahadigiweb.rakshak.data.local.ScanReportEntity
import java.io.File
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

class PdfReportGenerator(private val context: Context) {

    fun exportReportPdf(report: ScanReportEntity): File {
        val pdf = PdfDocument()
        val pageInfo = PdfDocument.PageInfo.Builder(595, 842, 1).create()
        val page = pdf.startPage(pageInfo)
        val canvas: Canvas = page.canvas

        val titlePaint = Paint().apply {
            color = Color.rgb(15, 23, 42)
            textSize = 20f
            isFakeBoldText = true
        }
        val subtitlePaint = Paint().apply {
            color = Color.rgb(37, 99, 235)
            textSize = 12f
            isFakeBoldText = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(51, 65, 85)
            textSize = 11f
        }

        val formatter = SimpleDateFormat("yyyy-MM-dd HH:mm:ss", Locale.US)
        var y = 56f

        canvas.drawText("RAKSHAK – THE PROTECTOR", 44f, y, titlePaint)
        y += 20f
        canvas.drawText("Security Inspection Report · Developed by MahaDigiweb (9011133698)", 44f, y, subtitlePaint)
        y += 32f

        val lines = listOf(
            "Report ID: #${report.id}",
            "Scan Type: ${report.scanType}",
            "Started: ${formatter.format(Date(report.startedAtEpochMs))}",
            "Completed: ${formatter.format(Date(report.completedAtEpochMs))}",
            "Files Inspected: ${report.filesInspected}",
            "Applications Analyzed: ${report.appsAnalyzed}",
            "Threats Detected: ${report.threatsDetected}",
            "Highest Severity: ${report.highestSeverity}",
            "",
            "Summary:",
            report.summaryNotes,
            "",
            "Recommended Actions:",
            report.recommendedActions,
            "",
            "Disclosure: Android sandboxing limits system-wide scanning. No antivirus guarantees 100% detection."
        )

        for (line in lines) {
            canvas.drawText(line.take(92), 44f, y, bodyPaint)
            y += 18f
        }

        pdf.finishPage(page)

        val reportsDir = File(context.filesDir, "reports").apply { if (!exists()) mkdirs() }
        val outputFile = File(reportsDir, "rakshak_report_${report.id}.pdf")
        outputFile.outputStream().use { pdf.writeTo(it) }
        pdf.close()
        return outputFile
    }
}
