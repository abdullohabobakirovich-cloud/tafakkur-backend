package com.tafakkur.backend.learning

import org.apache.pdfbox.pdmodel.PDDocument
import org.apache.pdfbox.pdmodel.PDPage
import org.apache.pdfbox.pdmodel.PDPageContentStream
import org.apache.pdfbox.pdmodel.common.PDRectangle
import org.apache.pdfbox.pdmodel.font.PDType0Font
import org.springframework.stereotype.Service
import java.io.ByteArrayOutputStream

data class CertificatePdfData(
    val certificateNo: String,
    val fullName: String,
    val bookTitle: String,
    val score: Int,
    val issuedAt: String
)

/** Sertifikatni o'z ichiga olgan haqiqiy PDF hujjat yaratadi (Kirill/Lotin uchun shrift ichiga kiritilgan). */
@Service
class CertificatePdfService {
    fun generate(data: CertificatePdfData): ByteArray {
        val document = PDDocument()
        val page = PDPage(PDRectangle.A4)
        document.addPage(page)

        val fontStream = this::class.java.getResourceAsStream("/fonts/DejaVuSans.ttf")
            ?: throw IllegalStateException("Sertifikat shrifti topilmadi: /fonts/DejaVuSans.ttf")
        val font = fontStream.use { PDType0Font.load(document, it) }

        val width = page.mediaBox.width
        val height = page.mediaBox.height
        val content = PDPageContentStream(document, page)

        fun centered(text: String, y: Float, size: Float) {
            val textWidth = font.getStringWidth(text) / 1000f * size
            content.beginText()
            content.setFont(font, size)
            content.newLineAtOffset((width - textWidth) / 2f, y)
            content.showText(text)
            content.endText()
        }

        fun wrap(text: String, size: Float, maxWidth: Float): List<String> {
            val lines = mutableListOf<String>()
            var current = ""
            text.split(Regex("\\s+")).filter { it.isNotBlank() }.forEach { word ->
                val candidate = if (current.isEmpty()) word else "$current $word"
                if (font.getStringWidth(candidate) / 1000f * size <= maxWidth) {
                    current = candidate
                } else {
                    if (current.isNotEmpty()) lines.add(current)
                    current = word
                }
            }
            if (current.isNotEmpty()) lines.add(current)
            return lines.ifEmpty { listOf("") }
        }

        fun centeredLines(text: String, startY: Float, size: Float, lineHeight: Float): Float {
            val lines = wrap(text, size, width - 120f)
            lines.forEachIndexed { index, line -> centered(line, startY - index * lineHeight, size) }
            return startY - lines.size * lineHeight
        }

        // Ramka
        content.setLineWidth(2f)
        content.setStrokingColor(0.08f, 0.35f, 0.65f)
        content.addRect(30f, 30f, width - 60f, height - 60f)
        content.stroke()
        content.setLineWidth(1f)
        content.setStrokingColor(0.45f, 0.65f, 0.85f)
        content.addRect(40f, 40f, width - 80f, height - 80f)
        content.stroke()

        content.setNonStrokingColor(0.08f, 0.28f, 0.52f)
        centered("TAFAKKUR", height - 105f, 26f)
        centered("SERTIFIKAT", height - 145f, 20f)

        content.setNonStrokingColor(0.15f, 0.15f, 0.15f)
        var y = centeredLines(
            "Ushbu sertifikat kitob bo'yicha tayyorlangan testni muvaffaqiyatli bajarganligi uchun berildi.",
            height - 200f, 12f, 20f
        )

        y -= 18f
        centered("Foydalanuvchi: ${data.fullName}", y, 14f)
        y -= 30f
        y = centeredLines("Kitob: ${data.bookTitle}", y, 14f, 22f) - 10f
        centered("Natija: ${data.score}%", y, 14f)
        y -= 30f
        centered("Sertifikat raqami: ${data.certificateNo}", y, 11f)
        y -= 20f
        centered("Berilgan sana: ${data.issuedAt}", y, 11f)

        content.setNonStrokingColor(0.35f, 0.35f, 0.35f)
        centered("Tafakkur — ta'lim ilovasi", 78f, 10f)

        content.close()
        val out = ByteArrayOutputStream()
        document.save(out)
        document.close()
        return out.toByteArray()
    }
}
