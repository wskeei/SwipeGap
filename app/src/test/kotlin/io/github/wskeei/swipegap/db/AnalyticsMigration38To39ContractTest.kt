package io.github.wskeei.swipegap.db

import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.int
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy

class AnalyticsMigration38To39ContractTest {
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
        assertTrue(
            source.contains(
                ".addMigrations(MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39)",
            ),
        )
        assertFalse(source.contains("fallbackToDestructiveMigration"))

        val executed = mutableListOf<String>()
        val type = SupportSQLiteDatabase::class.java
        val db = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
            assertEquals("execSQL", method.name)
            executed.add(args[0] as String)
            null
        } as SupportSQLiteDatabase

        MIGRATION_38_39.migrate(db)

        val newTables = setOf("focus_session_log", "rule_lifecycle_event")
        val after = schema(39)
        assertEquals(schema(38), after - newTables)

        val expectedSql = newTables.flatMap { name ->
            val entity = after.getValue(name)
            val indices = entity.getValue("indices").jsonArray
            (listOf(entity) + indices).map {
                it.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name)
            }
        }
        assertEquals(expectedSql.sorted(), executed.sorted())

        assertEquals(
            listOf(
                "id", "rule_id", "session_label", "is_manual",
                "started_at", "planned_end_at", "ended_at", "end_reason",
            ),
            after.getValue("focus_session_log").getValue("fields").jsonArray
                .map { it.jsonObject.getValue("columnName").jsonPrimitive.content },
        )
        assertEquals(
            listOf(
                "id", "rule_key", "rule_kind", "rule_label",
                "target_id", "action", "occurred_at",
            ),
            after.getValue("rule_lifecycle_event").getValue("fields").jsonArray
                .map { it.jsonObject.getValue("columnName").jsonPrimitive.content },
        )
    }
}
