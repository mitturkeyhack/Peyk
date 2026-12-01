package com.erkam.peyk.util

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.ImageDecoder
import android.net.Uri
import android.widget.Toast
import java.io.ByteArrayOutputStream

fun readImageBytes(c: Context, uri: Uri, maxSide: Int = 1600): ByteArray {
    val src = ImageDecoder.createSource(c.contentResolver, uri)
    val bmp = ImageDecoder.decodeBitmap(src) { decoder, info, _ ->
        val w = info.size.width
        val h = info.size.height
        val scale = maxOf(w, h).toFloat() / maxSide
        if (scale > 1f) decoder.setTargetSize((w / scale).toInt(), (h / scale).toInt())
        decoder.allocator = ImageDecoder.ALLOCATOR_SOFTWARE
    }
    val out = ByteArrayOutputStream()
    bmp.compress(Bitmap.CompressFormat.JPEG, 82, out)
    return out.toByteArray()
}

fun readBytes(c: Context, uri: Uri): ByteArray =
    c.contentResolver.openInputStream(uri)?.use { it.readBytes() } ?: ByteArray(0)

fun mimeOf(c: Context, uri: Uri): String = c.contentResolver.getType(uri) ?: "application/octet-stream"

fun shareText(c: Context, text: String) {
    val i = Intent(Intent.ACTION_SEND).setType("text/plain").putExtra(Intent.EXTRA_TEXT, text)
    c.startActivity(Intent.createChooser(i, "Paylaş").addFlags(Intent.FLAG_ACTIVITY_NEW_TASK))
}

fun copyText(c: Context, text: String) {
    val cm = c.getSystemService(ClipboardManager::class.java)
    cm.setPrimaryClip(ClipData.newPlainText("Peyk", text))
    toast(c, "Kopyalandı")
}

fun openUrl(c: Context, url: String, mime: String? = null) {
    val i = Intent(Intent.ACTION_VIEW).apply {
        if (mime != null) setDataAndType(Uri.parse(url), mime) else data = Uri.parse(url)
        addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    }
    runCatching { c.startActivity(i) }.onFailure { toast(c, "Açılamadı") }
}

fun toast(c: Context, text: String) = Toast.makeText(c, text, Toast.LENGTH_SHORT).show()

/** Telefonun şu an internet bağlantısı var mı? */
fun isOnline(c: Context): Boolean = runCatching {
    val cm = c.getSystemService(android.net.ConnectivityManager::class.java)
    val caps = cm.getNetworkCapabilities(cm.activeNetwork)
    caps != null && caps.hasCapability(android.net.NetworkCapabilities.NET_CAPABILITY_INTERNET)
}.getOrDefault(true)

/** İnternet yokken gösterilen tek, sade mesaj (sunucu adı / teknik hata yazılmaz). */
const val NO_INTERNET = "İnternet yok. Bağlanınca tekrar dene."

/** Hata internet kesintisinden mi geliyor? (DNS, bağlantı, zaman aşımı) */
fun Throwable.isNetwork(): Boolean {
    var t: Throwable? = this
    var depth = 0
    while (t != null && depth < 8) {
        if (t is java.io.IOException) return true
        val n = t::class.java.name
        if (n.contains("HttpRequestException") || n.contains("Timeout") || n.contains("UnresolvedAddress")) return true
        val m = t.message ?: ""
        if (listOf("Unable to resolve host", "Failed to connect", "Network is unreachable", "No address associated", "timed out", "timeout")
                .any { m.contains(it, ignoreCase = true) }) return true
        t = t.cause; depth++
    }
    return false
}

/** Kullanıcıya gösterilecek hata: internet yoksa NO_INTERNET, değilse verilen sade metin. Ayrıntı sadece loga yazılır. */
fun Throwable.friendly(fallback: String): String {
    android.util.Log.w("Peyk", fallback, this)
    return if (isNetwork()) NO_INTERNET else fallback
}
