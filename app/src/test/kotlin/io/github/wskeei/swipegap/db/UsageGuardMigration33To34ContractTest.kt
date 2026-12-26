package io.github.wskeei.swipegap.db

import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.json.*
import org.junit.Assert.*
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy

class UsageGuardMigration33To34ContractTest {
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
        MIGRATION_33_34.migrate(db)
        val before = schema(33)
        val after = schema(34)
        assertEquals(before.keys + setOf("usage_guard_lock", "rule_usage_request_config"), after.keys)
        val expected = mutableListOf<String>()
        for ((name, entity) in after) {
            fun sql(value: JsonObject) = value.getValue("createSql").jsonPrimitive.content
                .replace("`", "").replace("\${TABLE_NAME}", name)
            val old = before[name]
            if (old == null) {
                expected += sql(entity)
            } else {
                if (name !in setOf("usage_guard_record", "usage_guard_app_profile")) assertEquals(old, entity)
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
        val backfill = "UPDATE usage_guard_record SET target_key = app_id WHERE target_key = ''"
        expected += backfill
        assertEquals(expected.sorted(), executed.sorted())
        assertTrue(executed.indexOf(backfill) > executed.indexOfFirst { it.contains("ADD COLUMN target_key") })
    }

    @Test
    fun accessibilityGuardChecksBothNewLockSources() {
        val sql = dbDir.resolve("DigitalSelfDisciplineLockDao.kt").readText()
        assertTrue(sql.contains("FROM usage_guard_lock WHERE is_locked = 1 AND lock_end_time > :nowEpochMs"))
        assertTrue(sql.contains("FROM usage_guard_app_profile WHERE lock_end_time > :nowEpochMs"))
    }
}
