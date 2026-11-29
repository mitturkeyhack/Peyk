package com.erkam.peyk.data

import com.erkam.peyk.PeykApp
import kotlinx.serialization.KSerializer
import java.io.File

/**
 * Telefona küçük JSON dosyaları yazan önbellek.
 * Uygulama açılır açılmaz son görülen sohbet listesi ve mesajlar buradan gösterilir,
 * internetten gelen güncel veri gelince yerine konur.
 */
object LocalCache {
    private val dir: File by lazy { File(PeykApp.instance.filesDir, "cache").apply { mkdirs() } }

    private fun file(name: String) = File(dir, name.replace(Regex("[^A-Za-z0-9_.-]"), "_"))

    fun <T> read(name: String, serializer: KSerializer<T>): T? = runCatching {
        val f = file(name)
        if (!f.exists()) null else Backend.json.decodeFromString(serializer, f.readText())
    }.getOrNull()

    /** Önce geçici dosyaya yazar, sonra adını değiştirir: yarım dosya kalmaz. */
    fun <T> write(name: String, serializer: KSerializer<T>, value: T) {
        runCatching {
            val f = file(name)
            val tmp = File(dir, f.name + ".tmp")
            tmp.writeText(Backend.json.encodeToString(serializer, value))
            if (!tmp.renameTo(f)) { f.delete(); tmp.renameTo(f) }
        }
    }

    fun remove(name: String) { runCatching { file(name).delete() } }

    fun clearAll() { runCatching { dir.listFiles()?.forEach { it.delete() } } }
}
