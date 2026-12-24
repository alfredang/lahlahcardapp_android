package com.tertiaryinfotech.tapcard.util

import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Color
import android.graphics.Paint
import android.graphics.RectF
import androidx.core.content.FileProvider
import com.google.zxing.BarcodeFormat
import com.google.zxing.EncodeHintType
import com.google.zxing.qrcode.QRCodeWriter
import com.google.zxing.qrcode.decoder.ErrorCorrectionLevel
import com.tertiaryinfotech.tapcard.model.DigitalCard
import java.io.File
import java.io.FileOutputStream

/**
 * Builds the vCard (VCF) representation of a card, encodes it as a QR bitmap,
 * and shares it out of the app's private cache via FileProvider. The vCard is
 * the universal "save contact" payload — scanning the QR drops the contact
 * straight into iOS / Android / Google / Outlook address books.
 */
object VCard {

    /** RFC 6350 vCard 3.0 text for a card. */
    fun build(card: DigitalCard, countryCode: String = PhoneNumber.DEFAULT_COUNTRY_CODE): String = buildString {
        appendLine("BEGIN:VCARD")
        appendLine("VERSION:3.0")
        if (card.name.isNotBlank()) {
            appendLine("N:${card.name};;;")
            appendLine("FN:${card.name}")
        }
        if (card.company.isNotBlank()) appendLine("ORG:${card.company}")
        if (card.title.isNotBlank()) appendLine("TITLE:${card.title}")
        // International form so a contact saved by someone abroad still dials.
        if (card.phone.isNotBlank()) appendLine("TEL;TYPE=CELL:${PhoneNumber.international(card.phone, countryCode)}")
        if (card.whatsapp.isNotBlank() && card.whatsapp != card.phone) {
            appendLine("TEL;TYPE=CELL,WHATSAPP:${PhoneNumber.international(card.whatsapp, countryCode)}")
        }
        if (card.email.isNotBlank()) appendLine("EMAIL;TYPE=INTERNET:${card.email}")
        if (card.website.isNotBlank()) appendLine("URL:${normalizeUrl(card.website)}")
        if (card.address.isNotBlank()) appendLine("ADR;TYPE=WORK:;;${card.address};;;;")
        append("END:VCARD")
    }

    /**
     * Generates a square QR [Bitmap] encoding the card's vCard, with the LahLah Card
     * brand mark in the centre. Uses high error correction so the mark doesn't
     * break scannability.
     */
    fun qrBitmap(card: DigitalCard, size: Int = 720, branded: Boolean = true): Bitmap =
        qrBitmap(build(card), size, branded)

    /** QR bitmap for any payload — a card link, a LinkedIn URL or vCard text. */
    fun qrBitmap(text: String, size: Int = 720, branded: Boolean = true, whatsapp: Boolean = false): Bitmap {
        val hints = mapOf(
            EncodeHintType.ERROR_CORRECTION to ErrorCorrectionLevel.H,
            EncodeHintType.MARGIN to 1,
        )
        // Encoding can throw (e.g. an unusually long card overflowing QR capacity).
        // If it does, degrade to a blank white square instead of crashing the screen.
        val matrix = runCatching {
            QRCodeWriter().encode(text, BarcodeFormat.QR_CODE, size, size, hints)
        }.getOrNull() ?: return blankBitmap(size)

        val bmp = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888)
        for (x in 0 until size) {
            for (y in 0 until size) {
                bmp.setPixel(x, y, if (matrix[x, y]) Color.BLACK else Color.WHITE)
            }
        }
        if (whatsapp) drawWhatsAppMark(bmp, size) else if (branded) drawBrandMark(bmp, size)
        return bmp
    }

    /**
     * WhatsApp's in-QR mark — an outlined speech bubble with a handset, black on
     * a white disc — so the WhatsApp QR looks like the code WhatsApp itself shows.
     */
    private fun drawWhatsAppMark(bmp: Bitmap, size: Int) {
        val canvas = Canvas(bmp)
        val c = size / 2f
        val s = size * 0.24f
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        paint.style = Paint.Style.FILL
        paint.color = Color.WHITE
        canvas.drawCircle(c, c, s / 2, paint)

        // Bubble: a ring with a small tail at the lower left.
        val r = s * 0.33f
        val stroke = s * 0.075f
        paint.color = Color.BLACK
        val tail = android.graphics.Path().apply {
            moveTo(c - r * 0.95f, c + r * 0.35f)
            lineTo(c - r * 1.18f, c + r * 1.18f)
            lineTo(c - r * 0.35f, c + r * 0.95f)
            close()
        }
        canvas.drawPath(tail, paint)
        canvas.drawCircle(c, c, r + stroke / 2, paint)
        paint.color = Color.WHITE
        canvas.drawCircle(c, c, r - stroke / 2, paint)

        // Handset: a curved bar with an earpiece and a mouthpiece.
        paint.color = Color.BLACK
        paint.style = Paint.Style.STROKE
        paint.strokeWidth = s * 0.085f
        paint.strokeCap = Paint.Cap.ROUND
        val h = r * 0.52f
        val cx = c + h * 0.3f
        val cy = c - h * 0.3f
        val rad = h * 1.05f
        canvas.drawArc(RectF(cx - rad, cy - rad, cx + rad, cy + rad), 100f, 70f, false, paint)
        paint.style = Paint.Style.FILL
        canvas.drawCircle(c + h * 0.11f, c + h * 0.73f, s * 0.065f, paint)
        canvas.drawCircle(c - h * 0.73f, c - h * 0.12f, s * 0.065f, paint)
    }

    /** Plain white square, used as a safe fallback when QR encoding fails. */
    private fun blankBitmap(size: Int): Bitmap =
        Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888).apply { eraseColor(Color.WHITE) }

    /** Draws the LahLah Card icon (ember ring, business card) in the centre of the QR. */
    private fun drawBrandMark(bmp: Bitmap, size: Int) {
        val canvas = Canvas(bmp)
        val c = size / 2f
        val badge = size * 0.22f
        val ink = Color.parseColor("#1C1B19")
        val ember = Color.parseColor("#E8743B")
        val paint = Paint(Paint.ANTI_ALIAS_FLAG)

        // White rounded backing so QR modules don't clash with the mark.
        paint.color = Color.WHITE
        canvas.drawRoundRect(
            RectF(c - badge / 2, c - badge / 2, c + badge / 2, c + badge / 2),
            badge * 0.28f, badge * 0.28f, paint,
        )

        // The icon's 1024 grid, scaled so its ring fits the backing.
        canvas.save()
        canvas.translate(c, c)
        canvas.scale(badge * 0.92f / 780f, badge * 0.92f / 780f)
        paint.style = Paint.Style.STROKE
        paint.color = ember
        paint.strokeWidth = 52f
        canvas.drawCircle(0f, 0f, 364f, paint)
        paint.color = ink
        paint.strokeWidth = 34f
        canvas.drawRoundRect(RectF(-246f, -160f, 246f, 160f), 56f, 56f, paint)
        paint.style = Paint.Style.FILL
        paint.color = ember
        canvas.drawCircle(-119f, -54f, 43f, paint)
        canvas.drawArc(RectF(-189f, 6f, -49f, 146f), 180f, 180f, true, paint)
        paint.color = ink
        canvas.drawRoundRect(RectF(-6f, -86f, 184f, -50f), 14f, 14f, paint)
        canvas.drawRoundRect(RectF(-6f, -16f, 130f, 16f), 14f, 14f, paint)
        canvas.drawRoundRect(RectF(-6f, 48f, 162f, 80f), 14f, 14f, paint)
        canvas.restore()
    }

    /** Writes the QR PNG to cache/share and opens the share sheet with it. */
    fun shareQr(
        context: Context,
        card: DigitalCard,
        payload: String = build(card),
        caption: String = "Scan to save my contact.",
        whatsapp: Boolean = false,
    ) {
        val dir = File(context.cacheDir, "share").apply { mkdirs() }
        val file = File(dir, "tapcard-qr-${card.id}.png")
        FileOutputStream(file).use { qrBitmap(payload, whatsapp = whatsapp).compress(Bitmap.CompressFormat.PNG, 100, it) }
        val uri = FileProvider.getUriForFile(context, "${context.packageName}.fileprovider", file)
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "image/png"
            putExtra(Intent.EXTRA_STREAM, uri)
            putExtra(Intent.EXTRA_SUBJECT, "${card.displayName} — digital business card")
            putExtra(Intent.EXTRA_TEXT, "$caption Powered by LahLah Card.")
            addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION)
        }
        context.launchSafely(
            Intent.createChooser(intent, "Share card").apply {
                addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            },
        )
    }

    /** Opens the system "add contact" sheet pre-filled from the card. */
    fun addToContacts(context: Context, card: DigitalCard) {
        val intent = Intent(Intent.ACTION_INSERT).apply {
            type = android.provider.ContactsContract.Contacts.CONTENT_TYPE
            putExtra(android.provider.ContactsContract.Intents.Insert.NAME, card.name)
            putExtra(android.provider.ContactsContract.Intents.Insert.COMPANY, card.company)
            putExtra(android.provider.ContactsContract.Intents.Insert.JOB_TITLE, card.title)
            putExtra(android.provider.ContactsContract.Intents.Insert.PHONE, card.phone)
            putExtra(android.provider.ContactsContract.Intents.Insert.EMAIL, card.email)
            putExtra(android.provider.ContactsContract.Intents.Insert.POSTAL, card.address)
            addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        }
        context.launchSafely(intent, "No contacts app available")
    }

    private fun normalizeUrl(url: String): String =
        if (url.startsWith("http", ignoreCase = true)) url else "https://$url"
}
