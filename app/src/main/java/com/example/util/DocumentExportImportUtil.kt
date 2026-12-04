package com.example.util

import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.Paint
import android.graphics.Typeface
import android.graphics.pdf.PdfDocument
import android.net.Uri
import android.widget.Toast
import androidx.core.content.FileProvider
import com.example.data.model.GeneratedResume
import com.example.data.model.ResumeTemplate
import java.io.ByteArrayOutputStream
import java.io.File
import java.io.FileOutputStream
import java.util.zip.ZipEntry
import java.util.zip.ZipInputStream
import java.util.zip.ZipOutputStream

object DocumentExportImportUtil {

    private fun exportsDir(context: Context): File {
        val dir = File(context.cacheDir, "exports")
        if (!dir.exists()) dir.mkdirs()
        return dir
    }

    private fun safeFileName(title: String, ext: String): String {
        val clean = title.replace(Regex("[^a-zA-Z0-9_\\-]+"), "_").trim('_').ifBlank { "Resume" }.take(50)
        return "${clean}_${System.currentTimeMillis() % 10000}.$ext"
    }

    /**
     * Generates a real styled multi-page PDF using Android's PdfDocument API.
     */
    fun exportResumeToPdf(context: Context, resume: GeneratedResume): File {
        val template = ResumeTemplate.safeValueOf(resume.templateId)
        val accentInt = template.accentHex.toInt()
        val pdf = PdfDocument()
        val pageWidth = 595 // A4 pt
        val pageHeight = 842
        val margin = 44f
        val maxTextWidth = pageWidth - margin * 2

        val headerBgPaint = Paint().apply { color = accentInt; style = Paint.Style.FILL }
        val headerTitlePaint = Paint().apply {
            color = Color.WHITE
            textSize = 18f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val headerSubPaint = Paint().apply {
            color = Color.argb(225, 255, 255, 255)
            textSize = 10f
            isAntiAlias = true
        }
        val headingPaint = Paint().apply {
            color = accentInt
            textSize = 12.5f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.BOLD)
            isAntiAlias = true
        }
        val bodyPaint = Paint().apply {
            color = Color.rgb(30, 41, 59)
            textSize = 10f
            typeface = Typeface.create(Typeface.SANS_SERIF, Typeface.NORMAL)
            isAntiAlias = true
        }
        val dividerPaint = Paint().apply {
            color = Color.argb(70, Color.red(accentInt), Color.green(accentInt), Color.blue(accentInt))
            strokeWidth = 1f
        }

        var pageNum = 1
        var page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
        var canvas = page.canvas

        // Template top header band
        canvas.drawRect(0f, 0f, pageWidth.toFloat(), 76f, headerBgPaint)
        canvas.drawText(resume.title.take(56), margin, 36f, headerTitlePaint)
        canvas.drawText(
            "${template.label} Template  •  ${resume.versionLabel}  •  ATS Review: ${resume.atsScore}/100",
            margin,
            56f,
            headerSubPaint
        )

        var y = 104f

        val lines = resume.contentMarkdown.lines()
        for (rawLine in lines) {
            val trimmed = rawLine.trim()
            if (trimmed.isEmpty()) {
                y += 8f
                continue
            }
            val isHeading = trimmed.startsWith("#") || (trimmed.startsWith("**") && trimmed.endsWith("**") && trimmed.length < 60)
            val cleanLine = trimmed
                .removePrefix("### ")
                .removePrefix("## ")
                .removePrefix("# ")
                .replace("**", "")
                .replace("*", "")

            val paint = if (isHeading) headingPaint else bodyPaint
            val lineHeight = if (isHeading) 18f else 14f
            if (isHeading) y += 6f

            val wrapped = wrapText(cleanLine, paint, maxTextWidth)
            for (segment in wrapped) {
                if (y > pageHeight - 48f) {
                    pdf.finishPage(page)
                    pageNum++
                    page = pdf.startPage(PdfDocument.PageInfo.Builder(pageWidth, pageHeight, pageNum).create())
                    canvas = page.canvas
                    y = 48f
                }
                canvas.drawText(segment, margin, y, paint)
                y += lineHeight
            }
            if (isHeading) {
                canvas.drawLine(margin, y - 4f, pageWidth - margin, y - 4f, dividerPaint)
                y += 4f
            }
        }

        pdf.finishPage(page)
        val outFile = File(exportsDir(context), safeFileName(resume.title, "pdf"))
        FileOutputStream(outFile).use { pdf.writeTo(it) }
        pdf.close()
        return outFile
    }

    private fun wrapText(text: String, paint: Paint, maxWidth: Float): List<String> {
        if (paint.measureText(text) <= maxWidth) return listOf(text)
        val words = text.split(" ")
        val result = mutableListOf<String>()
        var current = StringBuilder()
        for (word in words) {
            val candidate = if (current.isEmpty()) word else "$current $word"
            if (paint.measureText(candidate) <= maxWidth) {
                current = StringBuilder(candidate)
            } else {
                if (current.isNotEmpty()) result.add(current.toString())
                current = StringBuilder(word)
            }
        }
        if (current.isNotEmpty()) result.add(current.toString())
        return result
    }

    /**
     * Generates a valid standards-compliant OOXML .docx archive natively without heavy external dependencies.
     */
    fun exportResumeToDocx(context: Context, resume: GeneratedResume): File {
        val outFile = File(exportsDir(context), safeFileName(resume.title, "docx"))
        val paragraphsXml = buildString {
            append(docxParagraph(resume.title, bold = true, sizeHalfPt = 32))
            for (line in resume.contentMarkdown.lines()) {
                val trimmed = line.trim()
                if (trimmed.isBlank()) continue
                val isHeading = trimmed.startsWith("#")
                val clean = trimmed.removePrefix("### ").removePrefix("## ").removePrefix("# ").replace("**", "")
                append(docxParagraph(clean, bold = isHeading, sizeHalfPt = if (isHeading) 24 else 20))
            }
        }

        val contentTypes = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Types xmlns="http://schemas.openxmlformats.org/package/2006/content-types">
  <Default Extension="rels" ContentType="application/vnd.openxmlformats-package.relationships+xml"/>
  <Default Extension="xml" ContentType="application/xml"/>
  <Override PartName="/word/document.xml" ContentType="application/vnd.openxmlformats-officedocument.wordprocessingml.document.main+xml"/>
</Types>"""

        val rels = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<Relationships xmlns="http://schemas.openxmlformats.org/package/2006/relationships">
  <Relationship Id="rId1" Type="http://schemas.openxmlformats.org/officeDocument/2006/relationships/officeDocument" Target="word/document.xml"/>
</Relationships>"""

        val documentXml = """<?xml version="1.0" encoding="UTF-8" standalone="yes"?>
<w:document xmlns:w="http://schemas.openxmlformats.org/wordprocessingml/2006/main">
  <w:body>
    $paragraphsXml
  </w:body>
</w:document>"""

        ZipOutputStream(FileOutputStream(outFile)).use { zos ->
            fun addEntry(name: String, content: String) {
                zos.putNextEntry(ZipEntry(name))
                zos.write(content.toByteArray(Charsets.UTF_8))
                zos.closeEntry()
            }
            addEntry("[Content_Types].xml", contentTypes)
            addEntry("_rels/.rels", rels)
            addEntry("word/document.xml", documentXml)
        }
        return outFile
    }

    private fun docxParagraph(text: String, bold: Boolean, sizeHalfPt: Int): String {
        val escaped = text
            .replace("&", "&amp;")
            .replace("<", "&lt;")
            .replace(">", "&gt;")
            .replace("\"", "&quot;")
        val boldXml = if (bold) "<w:b/>" else ""
        return "<w:p><w:r><w:rPr>$boldXml<w:sz w:val=\"$sizeHalfPt\"/></w:rPr><w:t xml:space=\"preserve\">$escaped</w:t></w:r></w:p>"
    }

    fun exportTextFile(context: Context, title: String, content: String, ext: String = "txt"): File {
        val outFile = File(exportsDir(context), safeFileName(title, ext))
        outFile.writeText(content, Charsets.UTF_8)
        return outFile
    }

    fun shareFile(context: Context, file: File, mimeType: String, chooserTitle: String) {
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = mimeType
            putExtra(Intent.EXTRA_STREAM, uri)
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.startActivity(Intent.createChooser(intent, chooserTitle))
    }

    /**
     * Opens the user's configured email client (Gmail or default mail app) with recipient, subject,
     * body, and attached customized CV after explicit user confirmation.
     */
    fun launchPreparedEmail(
        context: Context,
        recipient: String,
        subject: String,
        body: String,
        attachmentFile: File?
    ) {
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = if (attachmentFile != null) "application/pdf" else "message/rfc822"
            if (recipient.isNotBlank()) {
                putExtra(Intent.EXTRA_EMAIL, arrayOf(recipient.trim()))
            }
            putExtra(Intent.EXTRA_SUBJECT, subject)
            putExtra(Intent.EXTRA_TEXT, body)
            if (attachmentFile != null && attachmentFile.exists()) {
                val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", attachmentFile)
                putExtra(Intent.EXTRA_STREAM, uri)
                addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
        }
        try {
            context.startActivity(Intent.createChooser(intent, "Send Application Email"))
        } catch (_: Exception) {
            Toast.makeText(context, "No email application found on device.", Toast.LENGTH_LONG).show()
        }
    }

    fun openExternalUrl(context: Context, url: String) {
        val clean = url.trim()
        if (!clean.startsWith("http://") && !clean.startsWith("https://")) {
            Toast.makeText(context, "Invalid URL: $clean", Toast.LENGTH_SHORT).show()
            return
        }
        try {
            val intent = Intent(Intent.ACTION_VIEW, Uri.parse(clean))
            context.startActivity(intent)
        } catch (_: Exception) {
            Toast.makeText(context, "Could not open browser for URL.", Toast.LENGTH_SHORT).show()
        }
    }

    /**
     * Zero-permission Storage Access Framework (SAF) document text reader for DOCX, TXT, and PDF CVs.
     */
    fun extractTextFromDocumentUri(context: Context, uri: Uri): Result<String> {
        return try {
            val mime = context.contentResolver.getType(uri).orEmpty().lowercase()
            val bytes = context.contentResolver.openInputStream(uri)?.use { it.readBytes() }
                ?: return Result.failure(IllegalStateException("Could not open selected document."))

            val extracted = when {
                mime.contains("wordprocessingml") || uri.toString().lowercase().endsWith(".docx") -> {
                    extractDocxText(bytes)
                }
                mime.contains("pdf") || uri.toString().lowercase().endsWith(".pdf") -> {
                    extractReadablePdfText(bytes)
                }
                else -> {
                    bytes.toString(Charsets.UTF_8)
                }
            }.trim()

            if (extracted.length < 20) {
                Result.failure(
                    IllegalArgumentException(
                        "Limited selectable text detected in this file (scanned/compressed PDF). Paste your CV text directly or upload a DOCX/TXT CV."
                    )
                )
            } else {
                Result.success(extracted.take(18000))
            }
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    private fun extractDocxText(bytes: ByteArray): String {
        val sb = StringBuilder()
        ZipInputStream(bytes.inputStream()).use { zis ->
            var entry = zis.nextEntry
            while (entry != null) {
                if (entry.name == "word/document.xml") {
                    val out = ByteArrayOutputStream()
                    zis.copyTo(out)
                    val xml = out.toString(Charsets.UTF_8.name())
                    val text = xml
                        .replace(Regex("</w:p>"), "\n")
                        .replace(Regex("<[^>]+>"), " ")
                        .replace("&amp;", "&")
                        .replace("&lt;", "<")
                        .replace("&gt;", ">")
                        .replace(Regex("[ \\t]+"), " ")
                    sb.append(text)
                    break
                }
                entry = zis.nextEntry
            }
        }
        return sb.toString()
    }

    private fun extractReadablePdfText(bytes: ByteArray): String {
        val raw = bytes.toString(Charsets.ISO_8859_1)
        val matches = Regex("\\(([^()]{2,200})\\)").findAll(raw)
        val parts = matches.map { it.groupValues[1] }
            .map { it.replace("\\n", "\n").replace("\\(", "(").replace("\\)", ")") }
            .filter { str -> str.count { it.isLetterOrDigit() || it == ' ' || it == '@' || it == '.' } > str.length * 0.65 }
            .toList()
        return parts.joinToString(" ").replace(Regex("\\s{2,}"), " ")
    }
}
