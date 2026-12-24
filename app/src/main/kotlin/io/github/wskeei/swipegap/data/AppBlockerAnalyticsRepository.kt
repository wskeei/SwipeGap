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

object AppBlockerAnalyticsRepository {
    fun observeSnapshot(
        range: Range,
        today: LocalDate,
        appNameResolver: (String) -> String? = { null },
    ) = combine(
        DbSet.appBlockerUsageLogDao.queryByDateRange(
            today.minusDays(range.days * 2 - 1).toString(), today.toString(),
        ),
        DbSet.appGroupDao.queryAll(),
        DbSet.blockTimeRuleDao.queryAll(),
        DbSet.appBlockerWindowOverrideDao.queryAll().flatMapLatest { rows ->
            // Room does not invalidate a query simply because a timestamp has passed.
            flow {
                while (true) {
                    val now = System.currentTimeMillis()
                    val active = rows.filter { it.endedAt <= now && now < it.suppressedUntil }
                    emit(active)
                    val next = rows.asSequence().flatMap { sequenceOf(it.endedAt, it.suppressedUntil) }
                        .filter { it > now }.minOrNull() ?: break
                    delay((next - now).coerceAtLeast(1L))
                }
            }
        },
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
        AppBlockerAnalyticsPolicy.snapshot(range, today, logs, groups, rules, live, overrides, appNameResolver = appNameResolver)
    }.flowOn(Dispatchers.Default)
}
