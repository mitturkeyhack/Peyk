package com.erkam.peyk

import android.content.Context
import android.os.Build
import org.json.JSONObject
import java.io.File
import java.net.HttpURLConnection
import java.net.URL

/** Çökme olursa kaydı saklar, sonraki açılışta sunucuya yollar. */
object CrashReporter {
    private fun file(c: Context) = File(c.filesDir, "son_hata.txt")

    fun install(c: Context) {
        val prev = Thread.getDefaultUncaughtExceptionHandler()
        Thread.setDefaultUncaughtExceptionHandler { t, e ->
            runCatching { file(c).writeText("[${t.name}] " + e.stackTraceToString().take(15000)) }
            prev?.uncaughtException(t, e)
        }
        Thread {
            runCatching {
                val f = file(c)
                if (!f.exists()) return@Thread
                val trace = f.readText()
                val body = JSONObject()
                    .put("version", BuildConfig.VERSION_NAME)
                    .put("device", "${Build.MANUFACTURER} ${Build.MODEL} / Android ${Build.VERSION.RELEASE}")
                    .put("trace", trace).toString()
                val conn = URL("${BuildConfig.SUPABASE_URL}/rest/v1/crash_logs").openConnection() as HttpURLConnection
                conn.requestMethod = "POST"
                conn.doOutput = true
                conn.connectTimeout = 10000
                conn.setRequestProperty("Content-Type", "application/json")
                conn.setRequestProperty("apikey", BuildConfig.SUPABASE_KEY)
                conn.setRequestProperty("Prefer", "return=minimal")
                conn.outputStream.use { it.write(body.toByteArray()) }
                if (conn.responseCode in 200..299) f.delete()
                conn.disconnect()
            }
        }.start()
    }
}
