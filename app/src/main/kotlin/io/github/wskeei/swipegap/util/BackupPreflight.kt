package io.github.wskeei.swipegap.util

import java.io.File
import java.io.InputStream
import java.util.zip.CRC32
import java.util.zip.ZipFile
import kotlinx.coroutines.CancellationException

internal object BackupPreflight {
    const val maxZip = 32 * 1024 * 1024
    private const val maxEntry = 16 * 1024 * 1024
    private const val maxExpanded = 64 * 1024 * 1024

    fun read(input: InputStream, cache: File): Map<String, String> {
        val file = File.createTempFile("restore", ".zip", cache)
        try {
            file.outputStream().use { out ->
                val buffer = ByteArray(8192)
                var total = 0
                while (true) {
                    val count = input.read(buffer)
                    if (count < 0) break
                    total += count
                    require(total <= maxZip)
                    out.write(buffer, 0, count)
                }
            }
            return ZipFile(file).use { zip ->
                require(zip.size() in 1..2048)
                val names = mutableSetOf<String>()
                var remaining = maxExpanded
                buildMap {
                    for (entry in zip.entries()) {
                        val path = entry.name
                        require(names.add(path) && path.length <= 256)
                        require(!path.startsWith("/") && ".." !in path && '\\' !in path)
                        if (entry.isDirectory) continue
                        require(entry.size in 0L..minOf(maxEntry, remaining).toLong())
                        val data = ByteArray(entry.size.toInt())
                        zip.getInputStream(entry).use {
                            java.io.DataInputStream(it).readFully(data)
                            require(it.read() == -1)
                        }
                        require(CRC32().apply { update(data) }.value == entry.crc)
                        remaining -= data.size
                        put(path, data.decodeToString(throwOnInvalidSequence = true))
                    }
                    require("db.json" in keys || "store/store.json" in keys)
                }
            }
        } finally {
            file.delete()
        }
    }
}

internal class RestorePlan {
    private val actions = mutableListOf<suspend () -> Boolean>()
    val count get() = actions.size
    var failed = 0
    var skipped = 0
    var kept = 0
    var applied = 0
    var replaced = 0

    fun add(action: suspend () -> Boolean) {
        actions.add(action)
    }

    fun replace(exists: () -> Boolean = { true }, write: suspend () -> Unit) {
        add {
            val overwrites = exists()
            write()
            if (overwrites) replaced++
            true
        }
    }

    fun validate(block: () -> Unit) {
        try {
            block()
        } catch (e: CancellationException) {
            throw e
        } catch (_: Exception) {
            failed++
        }
    }

    suspend fun applyAll() {
        for (action in actions) {
            try {
                if (action()) applied++ else kept++
            } catch (e: CancellationException) {
                throw e
            } catch (_: Exception) {
                failed++
            }
        }
    }
}
