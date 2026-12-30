package io.github.wskeei.swipegap.ui

import io.github.wskeei.swipegap.data.AppGroup

object AppBlockerEditorPolicy {
    fun canToggleGroup(group: AppGroup, globalLocked: Boolean, ruleLocked: Boolean): Boolean =
        !group.isCurrentlyLocked && !globalLocked && !ruleLocked

    fun editedGroup(
        current: AppGroup,
        name: String,
        packages: List<String>,
        globalLocked: Boolean,
        ruleLocked: Boolean,
    ): AppGroup? {
        val selected = packages.toSet()
        if (!canToggleGroup(current, globalLocked, ruleLocked)) {
            if (name != current.name || !current.getAppList().all { it in selected }) return null
            return current.withAppList(selected.toList())
        }
        return current.copy(name = name.trim()).withAppList(selected.toList())
    }

    fun removeDraftApp(draft: List<String>, saved: List<String>, packageName: String): List<String> =
        if (packageName in saved) draft else draft - packageName

    fun resolveGroupApps(
        existingApps: List<String>,
        pickedApps: List<String>,
        appendOnly: Boolean,
    ): List<String> {
        val normalizedPickedApps = pickedApps.distinct()
        return if (appendOnly) {
            (existingApps + normalizedPickedApps).distinct()
        } else {
            normalizedPickedApps
        }
    }

    fun shouldConsumeTopEdgeUpwardSwipe(
        firstVisibleItemIndex: Int,
        firstVisibleItemScrollOffset: Int,
        availableY: Float,
    ): Boolean {
        return firstVisibleItemIndex == 0 &&
            firstVisibleItemScrollOffset == 0 &&
            availableY < 0f
    }
}
