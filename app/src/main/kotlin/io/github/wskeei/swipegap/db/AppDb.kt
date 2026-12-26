package io.github.wskeei.swipegap.db

import androidx.room.AutoMigration
import androidx.room.Database
import androidx.room.DeleteColumn
import androidx.room.RenameColumn
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.room.TypeConverter
import androidx.room.TypeConverters
import androidx.room.withTransaction
import androidx.room.migration.AutoMigrationSpec
import androidx.room.migration.Migration
import androidx.sqlite.db.SupportSQLiteDatabase
import io.github.wskeei.swipegap.app
import io.github.wskeei.swipegap.data.A11yEventLog
import io.github.wskeei.swipegap.data.ActionLog
import io.github.wskeei.swipegap.data.ActivityLog
import io.github.wskeei.swipegap.data.AppBlockerLock
import io.github.wskeei.swipegap.data.PositiveReinforcementDao
import io.github.wskeei.swipegap.data.PositiveReinforcementEvent
import io.github.wskeei.swipegap.data.AppConfig
import io.github.wskeei.swipegap.data.AppGroup
import io.github.wskeei.swipegap.data.UsageGuardAppProfile
import io.github.wskeei.swipegap.data.UsageGuardRecord
import io.github.wskeei.swipegap.data.UsageGuardLock
import io.github.wskeei.swipegap.data.RuleUsageRequestConfig
import io.github.wskeei.swipegap.data.UsageGuardTag
import io.github.wskeei.swipegap.data.AppVisitLog
import io.github.wskeei.swipegap.data.AppBlockerUsageLog
import io.github.wskeei.swipegap.data.AppBlockerUsageLogDao
import io.github.wskeei.swipegap.data.AppBlockerWindowOverride
import io.github.wskeei.swipegap.data.AppBlockerWindowOverrideDao
import io.github.wskeei.swipegap.data.BlockTimeRule
import io.github.wskeei.swipegap.data.BrowserConfig
import io.github.wskeei.swipegap.data.CategoryConfig
import io.github.wskeei.swipegap.data.ConstraintConfig
import io.github.wskeei.swipegap.data.FocusLock
import io.github.wskeei.swipegap.data.FocusRule
import io.github.wskeei.swipegap.data.FocusSession
import io.github.wskeei.swipegap.data.FocusSessionLog
import io.github.wskeei.swipegap.data.FocusSessionLogDao
import io.github.wskeei.swipegap.data.InterceptConfig
import io.github.wskeei.swipegap.data.RuleLifecycleEvent
import io.github.wskeei.swipegap.data.RuleLifecycleEventDao
import io.github.wskeei.swipegap.data.Snapshot
import io.github.wskeei.swipegap.data.SubsConfig
import io.github.wskeei.swipegap.data.SubsItem
import io.github.wskeei.swipegap.data.SelfControlAttempt
import io.github.wskeei.swipegap.data.SelfControlAttemptEvent
import io.github.wskeei.swipegap.data.UrlBlockRule
import io.github.wskeei.swipegap.data.WechatContact
import io.github.wskeei.swipegap.data.AppInstallLog
import io.github.wskeei.swipegap.data.MonitoredApp
import io.github.wskeei.swipegap.data.UrlRuleGroup
import io.github.wskeei.swipegap.data.UrlTimeRule
import io.github.wskeei.swipegap.data.UrlBlockerLock
import io.github.wskeei.swipegap.util.dbFolder
import io.github.wskeei.swipegap.util.json

@Database(
    version = 39,
    entities = [
        SubsItem::class,
        Snapshot::class,
        SubsConfig::class,
        CategoryConfig::class,
        ActionLog::class,
        ActivityLog::class,
        AppConfig::class,
        AppVisitLog::class,
        A11yEventLog::class,
        FocusLock::class,
        InterceptConfig::class,
        ConstraintConfig::class,
        UrlBlockRule::class,
        BrowserConfig::class,
        FocusRule::class,
        FocusSession::class,
        FocusSessionLog::class,
        RuleLifecycleEvent::class,
        AppGroup::class,
        PositiveReinforcementEvent::class,
        AppBlockerUsageLog::class,
        AppBlockerWindowOverride::class,
        BlockTimeRule::class,
        AppBlockerLock::class,
        WechatContact::class,
        AppInstallLog::class,
        MonitoredApp::class,
        UrlRuleGroup::class,
        UrlTimeRule::class,
        UrlBlockerLock::class,
        UsageGuardAppProfile::class,
        UsageGuardLock::class,
        RuleUsageRequestConfig::class,
        UsageGuardTag::class,
        UsageGuardRecord::class,
        SelfControlAttempt::class,
        SelfControlAttemptEvent::class,
    ],
    autoMigrations = [
        AutoMigration(from = 1, to = 2),
        AutoMigration(from = 2, to = 3),
        AutoMigration(from = 3, to = 4),
        AutoMigration(from = 4, to = 5),
        AutoMigration(from = 5, to = 6),
        AutoMigration(from = 6, to = 7),
        AutoMigration(from = 7, to = 8, spec = ActivityLog.ActivityLogV2Spec::class),
        AutoMigration(from = 8, to = 9, spec = ActionLog.ActionLogSpec::class),
        AutoMigration(from = 9, to = 10, spec = Migration9To10Spec::class),
        AutoMigration(from = 10, to = 11, spec = Migration10To11Spec::class),
        AutoMigration(from = 11, to = 12),
        AutoMigration(from = 12, to = 13),
        AutoMigration(from = 13, to = 14),
        AutoMigration(from = 14, to = 15),
        AutoMigration(from = 15, to = 16),
        AutoMigration(from = 16, to = 17),
        AutoMigration(from = 17, to = 18),
        AutoMigration(from = 18, to = 19),
        AutoMigration(from = 19, to = 20),
        AutoMigration(from = 20, to = 21),
        AutoMigration(from = 21, to = 22),
        AutoMigration(from = 22, to = 23),
        AutoMigration(from = 23, to = 24),  // 添加 is_allow_mode 字段
        AutoMigration(from = 24, to = 25),  // 添加 shortcut_id 字段
        AutoMigration(from = 25, to = 26),  // 添加 app_install_log 和 monitored_app 表
        AutoMigration(from = 26, to = 27),  // 添加 url_rule_group, url_time_rule 表和 group_id 字段
        AutoMigration(from = 27, to = 28),  // 添加 url_blocker_lock 表
        AutoMigration(from = 28, to = 29),  // UrlBlockRule 添加 is_locked, lock_end_time 字段
        AutoMigration(from = 29, to = 30),  // 添加 usage_guard_* 表
        AutoMigration(from = 30, to = 31),  // 添加 self_control_attempt 表
        AutoMigration(from = 31, to = 32),  // 添加 self_control_attempt_event 表和申请时间索引
    ]
)
@TypeConverters(DbConverters::class)
abstract class AppDb : RoomDatabase() {
    abstract fun digitalSelfDisciplineLockDao(): DigitalSelfDisciplineLockDao
    abstract fun subsItemDao(): SubsItem.SubsItemDao
    abstract fun snapshotDao(): Snapshot.SnapshotDao
    abstract fun subsConfigDao(): SubsConfig.SubsConfigDao
    abstract fun appConfigDao(): AppConfig.AppConfigDao
    abstract fun categoryConfigDao(): CategoryConfig.CategoryConfigDao
    abstract fun actionLogDao(): ActionLog.ActionLogDao
    abstract fun activityLogDao(): ActivityLog.ActivityLogDao
    abstract fun appVisitLogDao(): AppVisitLog.AppLogDao
    abstract fun a11yEventLogDao(): A11yEventLog.A11yEventLogDao
    abstract fun interceptConfigDao(): InterceptConfig.InterceptConfigDao
    abstract fun constraintConfigDao(): ConstraintConfig.ConstraintConfigDao
    abstract fun urlBlockRuleDao(): UrlBlockRule.UrlBlockRuleDao
    abstract fun browserConfigDao(): BrowserConfig.BrowserConfigDao
    abstract fun focusRuleDao(): FocusRule.FocusRuleDao
    abstract fun focusSessionDao(): FocusSession.FocusSessionDao
    abstract fun focusSessionLogDao(): FocusSessionLogDao
    abstract fun ruleLifecycleEventDao(): RuleLifecycleEventDao
    abstract fun appGroupDao(): AppGroup.AppGroupDao
    abstract fun positiveReinforcementDao(): PositiveReinforcementDao
    abstract fun appBlockerUsageLogDao(): AppBlockerUsageLogDao
    abstract fun appBlockerWindowOverrideDao(): AppBlockerWindowOverrideDao
    abstract fun blockTimeRuleDao(): BlockTimeRule.BlockTimeRuleDao
    abstract fun appBlockerLockDao(): AppBlockerLock.AppBlockerLockDao
    abstract fun appInstallLogDao(): AppInstallLog.AppInstallLogDao
    abstract fun monitoredAppDao(): MonitoredApp.MonitoredAppDao
    abstract fun urlRuleGroupDao(): UrlRuleGroup.UrlRuleGroupDao
    abstract fun urlTimeRuleDao(): UrlTimeRule.UrlTimeRuleDao
    abstract fun urlBlockerLockDao(): UrlBlockerLock.UrlBlockerLockDao
    abstract fun usageGuardAppProfileDao(): UsageGuardAppProfile.UsageGuardAppProfileDao
    abstract fun usageGuardLockDao(): UsageGuardLock.UsageGuardLockDao
    abstract fun ruleUsageRequestConfigDao(): RuleUsageRequestConfig.RuleUsageRequestConfigDao
    abstract fun usageGuardTagDao(): UsageGuardTag.UsageGuardTagDao
    abstract fun usageGuardRecordDao(): UsageGuardRecord.UsageGuardRecordDao
    abstract fun selfControlAttemptDao(): SelfControlAttempt.SelfControlAttemptDao
}

/**
 * Explicitly adds the nullable observability/rhythm columns for the 32 -> 33 upgrade.
 *
 * Room 2.8.4's KSP auto-migration processor cannot resolve this combination of newly added
 * nullable columns and the existing entity graph, so keep the same non-destructive schema change
 * explicit and executable at runtime.
 */
val MIGRATION_32_33 = object : Migration(32, 33) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE action_log ADD COLUMN outcome INTEGER NOT NULL DEFAULT 1")
        db.execSQL("ALTER TABLE action_log ADD COLUMN matched_at INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE action_log ADD COLUMN subs_name_snapshot TEXT")
        db.execSQL("ALTER TABLE action_log ADD COLUMN group_name_snapshot TEXT")
        db.execSQL("ALTER TABLE action_log ADD COLUMN rule_name_snapshot TEXT")
        db.execSQL("ALTER TABLE usage_guard_record ADD COLUMN last_usage_ended_at INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE usage_guard_record ADD COLUMN request_gap_ms INTEGER DEFAULT NULL")
    }
}

@RenameColumn(
    tableName = "subs_config",
    fromColumnName = "subs_item_id",
    toColumnName = "subs_id"
)
@RenameColumn(
    tableName = "category_config",
    fromColumnName = "subs_item_id",
    toColumnName = "subs_id"
)
class Migration9To10Spec : AutoMigrationSpec

@DeleteColumn(
    tableName = "snapshot",
    columnName = "app_name"
)
@DeleteColumn(
    tableName = "snapshot",
    columnName = "app_version_code"
)
@DeleteColumn(
    tableName = "snapshot",
    columnName = "app_version_name"
)
class Migration10To11Spec : AutoMigrationSpec

@Suppress("unused")
class DbConverters {
    @TypeConverter
    fun fromListStringToString(list: List<String>): String {
        return json.encodeToString(list)
    }

    @TypeConverter
    fun fromStringToList(value: String): List<String> {
        if (value.isEmpty()) return emptyList()
        return try {
            json.decodeFromString(value)
        } catch (_: Exception) {
            emptyList()
        }
    }
}

val MIGRATION_33_34 = object : Migration(33, 34) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE usage_guard_app_profile ADD COLUMN daily_max_requests INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE usage_guard_app_profile ADD COLUMN daily_max_minutes INTEGER DEFAULT NULL")
        db.execSQL("ALTER TABLE usage_guard_app_profile ADD COLUMN lock_end_time INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE usage_guard_record ADD COLUMN target_key TEXT NOT NULL DEFAULT ''")
        db.execSQL("UPDATE usage_guard_record SET target_key = app_id WHERE target_key = ''")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_usage_guard_record_target_key_ended_at ON usage_guard_record (target_key, ended_at)")
        db.execSQL("CREATE INDEX IF NOT EXISTS index_usage_guard_record_target_key_requested_at ON usage_guard_record (target_key, requested_at)")
        db.execSQL("CREATE TABLE IF NOT EXISTS usage_guard_lock (id INTEGER NOT NULL, is_locked INTEGER NOT NULL, lock_end_time INTEGER NOT NULL, PRIMARY KEY(id))")
        db.execSQL("CREATE TABLE IF NOT EXISTS rule_usage_request_config (id INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, subs_id INTEGER NOT NULL, app_id TEXT NOT NULL DEFAULT '', group_key INTEGER NOT NULL, enabled INTEGER NOT NULL DEFAULT 0, grant_mode INTEGER NOT NULL DEFAULT -1, daily_max_requests INTEGER DEFAULT NULL, daily_max_minutes INTEGER DEFAULT NULL, updated_at INTEGER NOT NULL DEFAULT 0)")
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS index_rule_usage_request_config_subs_id_app_id_group_key ON rule_usage_request_config (subs_id, app_id, group_key)")
    }
}

val MIGRATION_34_35 = object : Migration(34, 35) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE usage_guard_app_profile ADD COLUMN request_window_mode INTEGER NOT NULL DEFAULT 0")
        db.execSQL("ALTER TABLE usage_guard_app_profile ADD COLUMN allowed_request_windows TEXT NOT NULL DEFAULT ''")
    }
}

val MIGRATION_35_36 = object : Migration(35, 36) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE self_control_attempt ADD COLUMN daily_open_count INTEGER")
    }
}

val MIGRATION_36_37 = object : Migration(36, 37) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("ALTER TABLE block_time_rule ADD COLUMN allowed_duration_minutes INTEGER NOT NULL DEFAULT 0")
        db.execSQL("CREATE TABLE IF NOT EXISTS `app_blocker_usage_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `target_type` INTEGER NOT NULL, `target_id` TEXT NOT NULL, `target_label` TEXT NOT NULL, `package_name` TEXT NOT NULL, `rule_id` INTEGER NOT NULL, `local_date` TEXT NOT NULL, `window_key` TEXT NOT NULL, `started_at` INTEGER NOT NULL, `ended_at` INTEGER NOT NULL, `duration_ms` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_blocker_usage_log_local_date_target_type_target_id` ON `app_blocker_usage_log` (`local_date`, `target_type`, `target_id`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_blocker_usage_log_target_type_target_id_window_key` ON `app_blocker_usage_log` (`target_type`, `target_id`, `window_key`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_blocker_usage_log_started_at` ON `app_blocker_usage_log` (`started_at`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `app_blocker_window_override` (`target_type` INTEGER NOT NULL, `target_id` TEXT NOT NULL, `rule_id` INTEGER NOT NULL, `window_key` TEXT NOT NULL, `ended_at` INTEGER NOT NULL, `suppressed_until` INTEGER NOT NULL, PRIMARY KEY(`target_type`, `target_id`, `rule_id`))")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_app_blocker_window_override_suppressed_until` ON `app_blocker_window_override` (`suppressed_until`)")
    }
}

val MIGRATION_37_38 = object : Migration(37, 38) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `positive_reinforcement_event` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `event_type` INTEGER NOT NULL, `target_key` TEXT NOT NULL, `target_label` TEXT NOT NULL, `used_duration_ms` INTEGER NOT NULL, `saved_duration_ms` INTEGER NOT NULL, `planned_duration_ms` INTEGER NOT NULL, `local_date` TEXT NOT NULL, `occurred_at` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_positive_reinforcement_event_occurred_at` ON `positive_reinforcement_event` (`occurred_at`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_positive_reinforcement_event_local_date` ON `positive_reinforcement_event` (`local_date`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_positive_reinforcement_event_event_type_occurred_at` ON `positive_reinforcement_event` (`event_type`, `occurred_at`)")
    }
}

val MIGRATION_38_39 = object : Migration(38, 39) {
    override fun migrate(db: SupportSQLiteDatabase) {
        db.execSQL("CREATE TABLE IF NOT EXISTS `focus_session_log` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `rule_id` INTEGER, `session_label` TEXT NOT NULL, `is_manual` INTEGER NOT NULL, `started_at` INTEGER NOT NULL, `planned_end_at` INTEGER NOT NULL, `ended_at` INTEGER NOT NULL, `end_reason` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_session_log_started_at` ON `focus_session_log` (`started_at`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_session_log_ended_at` ON `focus_session_log` (`ended_at`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_focus_session_log_rule_id_started_at` ON `focus_session_log` (`rule_id`, `started_at`)")
        db.execSQL("CREATE TABLE IF NOT EXISTS `rule_lifecycle_event` (`id` INTEGER PRIMARY KEY AUTOINCREMENT NOT NULL, `rule_key` TEXT NOT NULL, `rule_kind` INTEGER NOT NULL, `rule_label` TEXT NOT NULL, `target_id` TEXT NOT NULL, `action` INTEGER NOT NULL, `occurred_at` INTEGER NOT NULL)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_rule_lifecycle_event_rule_key_occurred_at` ON `rule_lifecycle_event` (`rule_key`, `occurred_at`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_rule_lifecycle_event_action_occurred_at` ON `rule_lifecycle_event` (`action`, `occurred_at`)")
        db.execSQL("CREATE INDEX IF NOT EXISTS `index_rule_lifecycle_event_occurred_at` ON `rule_lifecycle_event` (`occurred_at`)")
    }
}

object DbSet {
    private val db by lazy {
        Room.databaseBuilder(
            app,
            AppDb::class.java,
            dbFolder.resolve("gkd.db").absolutePath
        ).addMigrations(MIGRATION_32_33, MIGRATION_33_34, MIGRATION_34_35, MIGRATION_35_36, MIGRATION_36_37, MIGRATION_37_38, MIGRATION_38_39)
            .build()
    }
    val subsItemDao get() = db.subsItemDao()
    val digitalSelfDisciplineLockDao get() = db.digitalSelfDisciplineLockDao()
    val subsConfigDao get() = db.subsConfigDao()
    val snapshotDao get() = db.snapshotDao()
    val actionLogDao get() = db.actionLogDao()
    val categoryConfigDao get() = db.categoryConfigDao()
    val activityLogDao get() = db.activityLogDao()
    val appConfigDao get() = db.appConfigDao()
    val appVisitLogDao get() = db.appVisitLogDao()
    val a11yEventLogDao get() = db.a11yEventLogDao()
    val interceptConfigDao get() = db.interceptConfigDao()
    val constraintConfigDao get() = db.constraintConfigDao()
    val urlBlockRuleDao get() = db.urlBlockRuleDao()
    val browserConfigDao get() = db.browserConfigDao()
    val focusRuleDao get() = db.focusRuleDao()
    val focusSessionDao get() = db.focusSessionDao()
    val focusSessionLogDao get() = db.focusSessionLogDao()
    val ruleLifecycleEventDao get() = db.ruleLifecycleEventDao()
    val appGroupDao get() = db.appGroupDao()
    val positiveReinforcementDao get() = db.positiveReinforcementDao()
    val appBlockerUsageLogDao get() = db.appBlockerUsageLogDao()
    val appBlockerWindowOverrideDao get() = db.appBlockerWindowOverrideDao()
    val blockTimeRuleDao get() = db.blockTimeRuleDao()
    val appBlockerLockDao get() = db.appBlockerLockDao()
    val appInstallLogDao get() = db.appInstallLogDao()
    val monitoredAppDao get() = db.monitoredAppDao()
    val urlRuleGroupDao get() = db.urlRuleGroupDao()
    val urlTimeRuleDao get() = db.urlTimeRuleDao()
    val urlBlockerLockDao get() = db.urlBlockerLockDao()
    val usageGuardAppProfileDao get() = db.usageGuardAppProfileDao()
    val usageGuardLockDao get() = db.usageGuardLockDao()
    val ruleUsageRequestConfigDao get() = db.ruleUsageRequestConfigDao()
    val usageGuardTagDao get() = db.usageGuardTagDao()
    val usageGuardRecordDao get() = db.usageGuardRecordDao()
    val selfControlAttemptDao get() = db.selfControlAttemptDao()

    suspend fun <T> withTransaction(block: suspend () -> T): T = db.withTransaction(block)
}
