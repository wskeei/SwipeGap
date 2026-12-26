package io.github.wskeei.swipegap.db

import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy

class AppBlockerMigration36To37ContractTest {
    private val root = File("app").takeIf { it.resolve("schemas").exists() } ?: File(".")
    private val dbDir = root.resolve("src/main/kotlin/io/github/wskeei/swipegap/db")

    private fun schema(version: Int): Map<String, JsonObject> {
        val file = root.resolve("schemas/io.github.wskeei.swipegap.db.AppDb/$version.json")
        val db = Json.parseToJsonElement(file.readText()).jsonObject.getValue("database").jsonObject
        assertEquals(version, db.getValue("version").jsonPrimitive.int)
        return db.getValue("entities").jsonArray.map { it.jsonObject }
            .associateBy { it.getValue("tableName").jsonPrimitive.content }
    }

    @Test
    fun generatedSchemaDeltaMatchesExecutedSql() {
        val source = dbDir.resolve("AppDb.kt").readText()
        assertTrue(source.contains("version = 39,"))
        assertTrue(source.contains(".addMigrations(MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39)"))
        assertFalse(source.contains("fallbackToDestructiveMigration"))
        val executed = mutableListOf<String>()
        val type = SupportSQLiteDatabase::class.java
        val db = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
            assertEquals("execSQL", method.name)
            executed.add(args[0] as String)
            null
        } as SupportSQLiteDatabase
        MIGRATION_36_37.migrate(db)
        val before = schema(36)
        val after = schema(37)
        assertEquals(before.keys + setOf("app_blocker_usage_log", "app_blocker_window_override"), after.keys)
        val expected = mutableListOf<String>()
        for ((name, entity) in after) {
            fun sql(value: JsonObject) = value.getValue("createSql").jsonPrimitive.content
                .replace("`", "").replace("\${TABLE_NAME}", name)
            val old = before[name]
            if (old == null) {
                expected += sql(entity)
            } else {
                if (name != "block_time_rule") assertEquals(old, entity)
                val fields = old.getValue("fields").jsonArray
                assertEquals(fields.toList(), entity.getValue("fields").jsonArray.take(fields.size))
                for (field in entity.getValue("fields").jsonArray.drop(fields.size)) {
                    val column = field.jsonObject.getValue("columnName").jsonPrimitive.content
                    val definition = sql(entity).substringAfter(", $column ").substringBefore(",").removeSuffix(")")
                    expected += "ALTER TABLE $name ADD COLUMN $column $definition"
                }
            }
            val existing = old?.get("indices")?.jsonArray.orEmpty()
            val indices = entity["indices"]?.jsonArray.orEmpty()
            assertTrue(indices.containsAll(existing))
            indices.filterNot { it in existing }.forEach { expected += sql(it.jsonObject) }
        }
        assertEquals(expected.sorted(), executed.map { it.replace("`", "") }.sorted())
    }
}
