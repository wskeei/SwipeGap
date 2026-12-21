package io.github.wskeei.swipegap.db

import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File
import java.lang.reflect.Proxy

class UsageGuardMigration34To35ContractTest {
    private fun entities(version: Int) = File("app").takeIf { it.resolve("schemas").exists() }
        .let { it ?: File(".") }
        .resolve("schemas/io.github.wskeei.swipegap.db.AppDb/$version.json")
        .let { Json.parseToJsonElement(it.readText()).jsonObject.getValue("database").jsonObject }
        .also { assertEquals(version.toString(), it.getValue("version").jsonPrimitive.content) }
        .getValue("entities").jsonArray.map { it.jsonObject }
        .associateBy { it.getValue("tableName").jsonPrimitive.content }

    @Test
    fun migrationOnlyAddsDefaultedProfileColumns() {
        val statements = mutableListOf<String>()
        val type = SupportSQLiteDatabase::class.java
        val db = Proxy.newProxyInstance(type.classLoader, arrayOf(type)) { _, method, args ->
            assertEquals("execSQL", method.name)
            statements.add(args[0] as String)
            null
        } as SupportSQLiteDatabase
        MIGRATION_34_35.migrate(db)
        val table = "usage_guard_app_profile"
        assertEquals(
            listOf(
                "ALTER TABLE $table ADD COLUMN request_window_mode INTEGER NOT NULL DEFAULT 0",
                "ALTER TABLE $table ADD COLUMN allowed_request_windows TEXT NOT NULL DEFAULT ''",
            ),
            statements,
        )
        val before = entities(34)
        val after = entities(35)
        assertEquals(before - table, after - table)
        val fields = after.getValue(table).getValue("fields").jsonArray
        assertEquals(before.getValue(table).getValue("fields").jsonArray.toList(), fields.dropLast(2))
        assertEquals(listOf("request_window_mode", "allowed_request_windows"),
            fields.takeLast(2).map { it.jsonObject.getValue("columnName").jsonPrimitive.content })
        assertEquals(listOf("0", "''"),
            fields.takeLast(2).map { it.jsonObject.getValue("defaultValue").jsonPrimitive.content })
    }
}
