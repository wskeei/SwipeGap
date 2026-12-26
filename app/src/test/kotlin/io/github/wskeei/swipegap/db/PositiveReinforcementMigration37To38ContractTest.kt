package io.github.wskeei.swipegap.db

import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy

class PositiveReinforcementMigration37To38ContractTest {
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
        MIGRATION_37_38.migrate(db)
        val name = "positive_reinforcement_event"
        val after = schema(38)
        assertEquals(schema(37), after - name)
        val event = after.getValue(name)
        val indices = event.getValue("indices").jsonArray
        assertEquals(3, indices.size)
        val expected = (listOf(event) + indices).map {
            it.jsonObject.getValue("createSql").jsonPrimitive.content.replace("\${TABLE_NAME}", name)
        }
        assertEquals(expected.sorted(), executed.sorted())
        assertEquals(
            listOf(
                "id", "event_type", "target_key", "target_label", "used_duration_ms",
                "saved_duration_ms", "planned_duration_ms", "local_date", "occurred_at",
            ),
            event.getValue("fields").jsonArray.map { it.jsonObject.getValue("columnName").jsonPrimitive.content },
        )
    }
}
