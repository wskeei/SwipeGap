-- Compare like-for-like release traces. Missing signals are NULL, never a measured zero.
WITH app AS (
    SELECT upid FROM process WHERE name = 'io.github.wskeei.swipegap'
), threads AS (
    SELECT utid FROM thread JOIN app USING (upid)
), frames AS (
    SELECT dur, ROW_NUMBER() OVER (ORDER BY dur) AS position, COUNT(*) OVER () AS total
    FROM actual_frame_timeline_slice JOIN app USING (upid)
    WHERE dur > 0
), binder AS (
    SELECT COUNT(*) AS calls FROM slice
    JOIN thread_track ON slice.track_id = thread_track.id
    JOIN threads USING (utid)
    WHERE slice.name IN ('binder transaction', 'binder transaction async')
)
SELECT
    (SELECT COUNT(*) FROM app) AS processes,
    (SELECT (end_ts - start_ts) / 1e9 FROM trace_bounds) AS trace_seconds,
    (SELECT SUM(dur) / 1e6 FROM sched JOIN threads USING (utid) WHERE dur > 0) AS cpu_ms,
    (SELECT NULLIF(calls, 0) FROM binder) AS outgoing_binder_slices,
    COUNT(*) AS frames,
    MIN(CASE WHEN position * 100 >= total * 95 THEN dur END) / 1e6 AS frame_p95_ms,
    AVG(CASE WHEN dur > 8333333 THEN 100.0 ELSE 0.0 END) AS over_120hz_budget_pct
FROM frames;
