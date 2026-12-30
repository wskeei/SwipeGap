package io.github.wskeei.swipegap.ui

import org.junit.Assert.assertEquals
import io.github.wskeei.swipegap.data.AppGroup
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Test

class AppBlockerVmGroupEditorTest {
    @Test
    fun appendAppsModeStartsWithEmptyPickerSelectionAndExcludesExistingApps() {
        val config = AppBlockerVm.buildGroupPickerConfig(
            currentApps = listOf("video.app", "chat.app"),
            mode = AppBlockerVm.GroupEditorMode.AppendApps,
        )

        assertEquals(emptyList<String>(), config.initialSelection)
        assertEquals(setOf("video.app", "chat.app"), config.excludedApps)
    }

    @Test
    fun editModeAlsoExcludesExistingAppsFromPicker() {
        val config = AppBlockerVm.buildGroupPickerConfig(
            currentApps = listOf("video.app", "chat.app"),
            mode = AppBlockerVm.GroupEditorMode.Edit,
        )

        assertEquals(emptyList<String>(), config.initialSelection)
        assertEquals(setOf("video.app", "chat.app"), config.excludedApps)
    }

    @Test
    fun createModeKeepsSelectionEditable() {
        val config = AppBlockerVm.buildGroupPickerConfig(
            currentApps = listOf("video.app"),
            mode = AppBlockerVm.GroupEditorMode.Create,
        )

        assertEquals(listOf("video.app"), config.initialSelection)
        assertEquals(emptySet<String>(), config.excludedApps)
    }

    @Test
    fun lockedGroupsOnlyAcceptSupersetsAndKeepAllOtherFields() {
        for ((own, global, rule) in listOf(Triple(true, false, false), Triple(false, true, false), Triple(false, false, true))) {
            for (enabled in listOf(true, false)) {
                val group = AppGroup(
                    id = 7, name = "Group", enabled = enabled, orderIndex = 4,
                    isLocked = own, lockEndTime = if (own) Long.MAX_VALUE else 0,
                ).withAppList(listOf("one", "two"))
                val expanded = listOf("one", "two", "three")
                assertEquals(
                    group.withAppList(expanded),
                    AppBlockerEditorPolicy.editedGroup(group, group.name, expanded, global, rule),
                )
                assertNull(AppBlockerEditorPolicy.editedGroup(group, group.name, listOf("one", "three"), global, rule))
                assertNull(AppBlockerEditorPolicy.editedGroup(group, "Changed", expanded, global, rule))
                assertFalse(AppBlockerEditorPolicy.canToggleGroup(group, global, rule))
            }
        }
    }
}
