package io.github.wskeei.swipegap.a11y

import io.github.wskeei.swipegap.widget.WidgetRefreshCoordinator
import io.github.wskeei.swipegap.widget.RefreshScope
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.appScope
import io.github.wskeei.swipegap.data.PositiveReinforcementRepository
import io.github.wskeei.swipegap.service.PositiveReinforcementOverlayContract
import io.github.wskeei.swipegap.store.storeFlow
import io.github.wskeei.swipegap.util.LogUtils
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.time.ZoneId

object PositiveReinforcementDispatcher {
    fun dispatch(
        eventType: Int,
        targetKey: String,
        targetLabel: String,
        isGroupTarget: Boolean = false,
        usedDurationMs: Long = 0L,
        savedDurationMs: Long = 0L,
        plannedDurationMs: Long = 0L,
        occurredAt: Long = System.currentTimeMillis(),
        allowOverlay: Boolean = true,
        zoneId: ZoneId = ZoneId.systemDefault(),
    ) {
        appScope.launch(Dispatchers.IO) {
            try {
                val snapshot = withContext(NonCancellable) {
                    PositiveReinforcementRepository.recordAndBuildSnapshot(
                        eventType, targetKey, targetLabel, isGroupTarget,
                        usedDurationMs, savedDurationMs, plannedDurationMs, occurredAt, zoneId,
                    )
                }
                WidgetRefreshCoordinator.requestRefresh(RefreshScope.DAILY_RHYTHM, RefreshScope.GARDEN)
                if (storeFlow.value.enableDigitalGarden &&
                    io.github.wskeei.swipegap.util.DigitalGardenEngine.isGardenEvent(eventType)
                ) {
                    io.github.wskeei.swipegap.widget.DigitalGardenWidget.refreshAll(app)
                }
                if (allowOverlay && storeFlow.value.enablePositiveReinforcement) {
                    selfControlOverlayLauncher.launch(PositiveReinforcementOverlayContract.toIntent(app, snapshot))
                }
            } catch (error: Exception) {
                LogUtils.d(error::class.java.simpleName)
            }
        }
    }
}
