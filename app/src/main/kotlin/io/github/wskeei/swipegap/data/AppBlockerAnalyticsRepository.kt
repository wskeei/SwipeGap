package io.github.wskeei.swipegap.data

import android.os.SystemClock
import io.github.wskeei.swipegap.a11y.AppBlockerEngine
import io.github.wskeei.swipegap.db.DbSet
import io.github.wskeei.swipegap.util.AppBlockerAnalyticsPolicy
import io.github.wskeei.swipegap.util.DigitalSelfDisciplineReviewPolicy.Range
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.flowOn
import java.time.LocalDate
import java.time.ZoneId

object AppBlockerAnalyticsRepository {
    fun observeSnapshot(
        range: Range,
        today: LocalDate,
        zoneId: ZoneId,
        appNameResolver: (String) -> String? = { null },
    ) = combine(
        DbSet.appBlockerUsageLogDao.queryByDateRange(
            today.minusDays(range.days * 2 - 1).toString(), today.toString(),
        ),
        DbSet.appGroupDao.queryAll(),
        DbSet.blockTimeRuleDao.queryAll(),
        DbSet.appBlockerWindowOverrideDao.queryAll(),
        AppBlockerEngine.activeUsageSessionFlow.flatMapLatest { session ->
            flow {
                if (session == null) {
                    emit(emptyList())
                } else {
                    while (true) {
                        emit(session.logsAt(SystemClock.elapsedRealtime()))
                        delay(1_000)
                    }
                }
            }
        },
    ) { logs, groups, rules, overrides, live ->
        AppBlockerAnalyticsPolicy.snapshot(range, today, logs, groups, rules, live, overrides, zoneId, appNameResolver)
    }.flowOn(Dispatchers.Default)
}
