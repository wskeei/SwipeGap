package io.github.wskeei.swipegap.data

/** Minimal input to garden generation. No target identifiers or labels. */
interface GardenEvent {
    val id: Long
    val eventType: Int
    val usedDurationMs: Long
    val savedDurationMs: Long
    val localDate: String
    val occurredAt: Long

    /**
     * Privacy-safe focus species category code (never raw user labels or app identifiers).
     * Defaults to [FOCUS_CATEGORY_GENERAL] for backward compatibility.
     */
    val focusCategory: Int
        get() = FOCUS_CATEGORY_GENERAL

    companion object {
        const val TYPE_APP_BLOCKER_EARLY_END = 1
        const val TYPE_USAGE_GUARD_APP_EARLY_EXIT = 2
        const val TYPE_USAGE_GUARD_RULE_EARLY_EXIT = 3
        const val TYPE_USAGE_GUARD_REQUEST_RESISTED = 4
        const val TYPE_RULE_REQUEST_RESISTED = 5
        const val TYPE_FOCUS_SESSION_COMPLETED = 6
        const val TYPE_FOCUS_MODE_ENTERED = 7
        const val TYPE_SLEEP_MODE_ENTERED = 8

        const val FOCUS_CATEGORY_GENERAL = 0
        const val FOCUS_CATEGORY_DEEP_WORK = 1
        const val FOCUS_CATEGORY_STUDY = 2
        const val FOCUS_CATEGORY_CREATIVE = 3
        const val FOCUS_CATEGORY_MINDFUL = 4

        /**
         * Maps a focus rule or session label plus duration into an anonymous botanical category
         * so different types of focus grow distinct plants without storing raw labels in artwork.
         */
        fun classifyFocusCategory(label: String, durationMs: Long): Int {
            val lower = label.trim().lowercase()
            return when {
                lower.containsAny(
                    "读", "书", "学", "课", "笔记", "复习", "考研", "背词", "论文",
                    "read", "study", "book", "learn", "course", "note", "exam",
                ) -> FOCUS_CATEGORY_STUDY

                lower.containsAny(
                    "写", "画", "设计", "创作", "音乐", "剪辑", "摄影", "排练",
                    "write", "draw", "design", "create", "creative", "music", "art", "edit",
                ) -> FOCUS_CATEGORY_CREATIVE

                lower.containsAny(
                    "冥想", "复盘", "休整", "放松", "散步", "正念", "呼吸", "睡前", "静心",
                    "meditat", "mindful", "reflect", "review", "rest", "calm", "breath", "journal",
                ) -> FOCUS_CATEGORY_MINDFUL

                lower.containsAny(
                    "深度", "工作", "代码", "开发", "编程", "研究", "项目", "专注工作",
                    "deep", "work", "code", "dev", "build", "research", "project", "ship",
                ) || durationMs >= 45L * 60_000L -> FOCUS_CATEGORY_DEEP_WORK

                else -> FOCUS_CATEGORY_GENERAL
            }
        }

        private fun String.containsAny(vararg keywords: String): Boolean =
            keywords.any { this.contains(it) }
    }
}
