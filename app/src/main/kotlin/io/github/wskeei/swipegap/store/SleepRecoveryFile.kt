package io.github.wskeei.swipegap.store

import android.util.AtomicFile
import io.github.wskeei.swipegap.app
import kotlinx.serialization.KSerializer
import kotlinx.serialization.json.Json
import java.io.FileNotFoundException

// Access serialized by SleepNativeShield's mutex. Never export or back up recovery data.
internal class SleepRecoveryFile<T>(name: String, private val serializer: KSerializer<T>) {
    private val file = AtomicFile(app.noBackupFilesDir.resolve(name))

    fun read(): T? {
        val input = try {
            file.openRead()
        } catch (missing: FileNotFoundException) {
            if (file.baseFile.exists()) throw missing
            return null
        }
        return input.bufferedReader().use { Json.decodeFromString(serializer, it.readText()) }
    }

    fun save(value: T) {
        val output = file.startWrite()
        try {
            output.write(Json.encodeToString(serializer, value).toByteArray())
            output.fd.sync()
            file.finishWrite(output)
        } catch (error: Throwable) {
            file.failWrite(output)
            throw error
        }
        check(read() == value)
    }

    fun clear() {
        file.delete()
        check(read() == null)
    }
}
