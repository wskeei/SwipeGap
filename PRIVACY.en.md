# Privacy notes

[中文](PRIVACY.md) · [English guide](docs/guide.en.md)

These notes describe SwipeGap's implementation and permissions, not a guarantee about every Android device. Update both languages when the implementation changes.

Optional decision recording is off by default. The last 256 rows stay in memory until discarded, exported or the process exits. Rows contain local minute, relative times, remaining sleep and grant durations, flags such as call exceptions and lock state, and verdicts. They omit package and screen names, URLs, patterns, node text and reasons. Your chosen file provider may sync exported files. Timing can reveal routines, so review before sharing.

Home screen widgets and Quick Settings tiles may display aggregate activity, focus/sleep status, and the names of user-selected apps, app groups or focus rules. Anyone who can see the screen may see these details. Widget configuration (selected rule, app or group identifiers) is stored locally and not sent to network services. Widgets do not display request reasons, raw URLs, selectors or accessibility node text. Turning off Digital Garden hides live wallpaper artwork; wallpapers explicitly set as static images are managed by Android.

## What stays on your device

SwipeGap may process the installed-app list and foreground app, accessibility events and nodes, snapshots and subscription rule matches; app and URL blocking settings, focus sessions and automatic recovery settings; usage requests (app, reason, tag, duration, start and end), reviews, logs, crash information and debug exports.

When rule matching and either the Moments or Zhihu mini-program preset are enabled with the target app in the foreground, the accessibility service temporarily receives click events without event-coalescing delay. Automation mode also receives click events. The Moments preset checks the entry click locally, using the click time and window ID to identify a personal album within two seconds. It does not save or upload clicked text. The Zhihu preset checks the entry label locally and briefly associates its click time and target window ID. It verifies the mini-program's home navigation and may briefly open the target app’s menu to read the mini-program name and operator. This identification process does not store or upload these fields, clicked text, node trees or screenshots. Successful actions use the usual rule-trigger record.

Interval insights keep the action result and a snapshot of the subscription, group and rule names, the last confirmed end of usage and the unused interval calculated at request time. Ratios and rolling averages are calculated locally. The new fields do not include selector text, accessibility node text, actual URLs, URL patterns, screenshots, device IDs or duplicate request reasons. Reasons stay in the existing usage request record and can appear in reminders.

The request, timeout and app-blocking windows use Android's `FLAG_SECURE` to restrict screen capture. This cannot hide every system surface or recover content obscured by a window.

Sleep estimates are off by default. When enabled on a device with a secure screen lock, SwipeGap uses screen-off and unlock events it already receives. It does not request usage access for this feature, track which apps were used or save a full event stream. It temporarily keeps only the latest signal timestamps and morning candidates needed to finish an estimate, alongside the estimated date, bedtime and wake time, time zone, brief nighttime wake count, schedule goal, manual corrections and dismissed-date markers locally, outside system backups and app exports. Automatic entries cover up to 90 recent days. You can clear individual records or restore automatic estimates after a manual edit. Turning estimates off stops new observations but keeps existing records; clearing app data deletes them. Not using a phone is not proof of sleep. Brief nighttime use, delayed signals, restarts and process termination can produce inaccurate or missing times.

Sleep Mode can be started manually even with automatic estimates off. Private local settings include reminder and exit times, the call option, lock deadline, last reminder date and active session times and zone. Call handling checks the foreground app, default dialer and audio mode transiently without reading call content or saving numbers. Private local settings also keep a count of successful starts. Sleep Mode does not write daily sleep records.

Only when you start Sleep Guard with system Do Not Disturb enabled (on by default) and grant ACCESS_NOTIFICATION_POLICY does SwipeGap request Do Not Disturb and supported bedtime effects. Android 8–14 stores the original and intended filter and policy locally only if DND was off, leaves independently changed settings intact, and retains the journal until restoration is verified. On Android 15 and later, SwipeGap records the system rule it activated and verifies deactivation on exit.

Shizuku suspension is off by default. When enabled, SwipeGap checks installed apps and exemptions such as phone, SMS, home, keyboards, alarms and accessibility services locally for the current user. Authorized Shizuku pauses eligible third-party apps configured in enabled whole-app blocking rules only. Local storage excluded from backups and exports holds paused and pending package names, installed-app identity, current Shizuku user identity, session marker, start and expected end times until recovery is verified per app. These details are never uploaded. RECEIVE_BOOT_COMPLETED rechecks sleep status and retries recovery after reboot; app updates and an inexact alarm also trigger recovery. The no-backup directory also retains the first successful local mount's session authorization and the latest completed session's start, expected end and actual end times, preventing migrated or interrupted settings from activating new native restrictions. Android cannot guarantee timely recovery. If disconnected, reconnect Shizuku in the same mode, retry unfreezing and verify app and DND status before clearing data or uninstalling.

Automatic nap estimation is off by default and separate from overnight estimates. It reuses secure screen-off and unlock signals. Starting nap guard records its interval and offers a wake check-in even with estimates off. The local sleep file holds nap preferences, the last relevant screen-off timestamp and zone, check-in state and action time, date, start and end, zone, source and deletion markers. It is excluded from uploads, exports and system backups. Writes retain up to 90 days of estimates, guard intervals and deletion markers. Manual and confirmed naps remain until deleted or app data is cleared. Preview saves nothing. Neither a guard session nor phone inactivity proves sleep.

Morning check-in is on by default and can be disabled in Sleep Guard. Private settings retain the last Sleep Mode start and end. The sleep history file stores the switch and one day of temporary state including time zone, candidate bedtime, morning observation and action times, and whether screen-off is required. The next settlement after the window removes this temporary state. Confirmation saves a manual correction. Only enabled automatic estimates use the morning observation as a fallback. Silent reminders omit sleep times. Preview uses sample data and saves nothing.

These data support local matching, display, recovery and deliberate exports. Request reasons, screen text and URLs should not be uploaded as ordinary telemetry. The manifest allows system backups (`android:allowBackup="true"`); depending on Android, your device and settings, private app data may leave the device for your backup destination. This is separate from uploads by SwipeGap.

For apps covered by enabled schedules, including group schedules, an allowed foreground entry updates the latest local timestamp and daily open count keyed by package and event type. SwipeGap keeps no separate history of allowed opens.

App Blocker allowed-window usage is stored locally with package name, target type, app or group label snapshot, target and rule IDs, window key, local date, start/end timestamps and duration, pruned at 180 days and 20,000 rows. Deleting a rule or group keeps historical usage for analytics. Early-end overrides store only the target, rule, window key, early-end timestamp and expiry timestamp and are pruned after expiry. The top-left usage pill window uses `FLAG_SECURE`.

Positive reinforcement events are stored locally with event type, target key and display label, used/saved/planned duration, local date and timestamp, without request reasons, URLs, selectors or node text, and are pruned at 365 days and 20,000 rows.

The action log trims in batches of 100 to the latest 500 rows (up to 599 between trims). Block events have a 90-day limit; exact-rule latest-state entries have a 10,000-row cap. The new insights do not extend those limits.

Digital Garden derives monthly/yearly artwork, growth playback, HD wallpapers, the live wallpaper service, and the home-screen widget from existing reinforcement events, without additional activity tracking or including app names or request reasons. User-initiated PNG exports or wallpaper sets contain an abstract image, period and aggregate metrics. Turning Digital Garden off hides the artwork on the widget and live wallpaper without deleting underlying records.

Attention River, Behavior Flow, Annual Digital Life Map, and the Annual Digital Life Yearbook are generated 100% locally from existing records without extending retention windows or collecting new data, and never read or export usage request reasons, raw URLs, or accessibility node text. Yearbook exports run only when initiated by the user (app names are excluded from Markdown export by default unless opted in).

The Home filmstrip displays local app and group names, icons, event times and types, requested and used durations, focus sessions, wake times and bedtimes for the last seven days. These may be visible when sharing your screen. URL blocks use a generic web label. The filmstrip does not query reasons, URLs or rule content, add storage or extend retention.

## Network, local HTTP and sharing

SwipeGap may fetch configured subscriptions or rules, open help or third-party tool documentation you choose and contact public GitHub APIs and release assets to check versions and download APKs. It does not embed a GitHub token or reuse your cookies or authorization headers to check for updates. Services may receive your IP address, request time and user agent. Subscription providers, CDNs and documentation hosts may log requests under their own policies.

The optional HTTP service in Advanced Settings exposes debugging functions to clients that can reach its port. On a LAN those clients may read snapshots or other debug data, submit subscriptions or use selector tools. This is not a GitHub upload, but information can leave the app process. Enable it briefly on a trusted network only; never expose it to untrusted networks.

Installation monitoring records install and uninstall events locally for monitored apps. Export creates a CSV in shared cache containing dates, times, app names, packages, actions and current installation states. You choose a recipient in the system share sheet. Canceling the share may leave the temporary file until cache cleanup.

SwipeGap no longer uploads logs or snapshots to generate short links. You can save a local file or send it via the system share sheet. Exported backup or log archives can exist in shared cache; file managers, other apps or system backup can retain copies elsewhere. Clearing SwipeGap data will not erase those copies. Before sharing, remove request reasons, accounts, credentials and private URL parameters, screen text and other identifying data.

The diagnostic summary shows only the version, short commit, Android API, language, mode and permission states. Copying puts it on the system clipboard. A full archive requires separate confirmation. Restore temporarily stages the ZIP in private cache for validation and removes it after reading.

<a name="exports"></a>

## Backups, diagnostics and snapshots

| Type | What it can contain | Risk and controls |
| --- | --- | --- |
| Configuration backup | General settings, action count, matching and pause allowlists, accessibility scope, subscription entries, loaded rules and per-subscription, category and app settings | The unencrypted ZIP can reveal app choices and subscription URLs. It excludes the full database, request history and private sleep settings. [Restore](docs/guide.en.md#restore) only trusted copies. |
| Full diagnostic archive | Databases, settings, subscriptions, logs, crashes, app list, permission states and build details | May expose request reasons and personal records. Never post the ZIP publicly. Share only the necessary details after review. |
| Snapshot | Screenshots, node text, app and screen details | Replacing an image can leave readable text in nodes. Reproduce with test data and review both separately. |
| Android system backup | The manifest permits backups (`android:allowBackup="true"`). Coverage depends on Android, the manufacturer and your settings. Excluded private sleep data stays outside these backups. | Eligible data may reach cloud storage or another device during migration. Manage and delete backups through Android or your backup provider. |

Clearing app data cannot recall external copies. Delete downloads in your file manager, remove copies from cloud storage and receiving apps, and empty their trash. Ask recipients to delete any copies they hold.

## Permissions

- **Accessibility:** Read the events and nodes Android provides and act on enabled rules.
- **Display over other apps:** Show blockers, request forms and safety prompts.
- **Notifications and foreground services:** Show reminders and run background work that requires them.
- **Vibrate:** Play rhythmic haptic cues when positive reinforcement haptics are enabled (configurable in Settings).
- **Shizuku (optional):** Perform enhanced actions you explicitly enable.
- **Internet:** Fetch subscriptions, configured resources and release information.
- **Installed apps:** Enumerate packages for app selection, blocking and identifying the foreground app. An installed-app list is sensitive data.
- **Usage and AppOps:** Read usage statistics or permission status when enabled by you and permitted by Android.
- **Secure settings, battery optimization and media projection:** Optional enhanced settings, background reliability or capture/debugging, only through explicit authorization, Shizuku or an Android permission flow.

Without the necessary permission, a feature should show its limitation or fail safely, not grant itself broader access.

## Screenshots and secure windows

Intent reminders show the current request's labels, reason and remaining time above the active app by default; people nearby may see them. You can turn them off in the usage request policy. Reminders reuse the original request record and countdown window, and reminder deduplication state is held only in process memory.

The countdown pill, including intent reminders, uses `FLAG_SECURE` to protect the countdown and request reason. You can hide it for ten seconds from Usage Control: this only removes the pill, does not pause the session or change the record, and attempts to restore it afterward. Capture protection depends on each window's flags and Android/OEM behavior; do not assume every overlay or underlying app can be captured or hidden. Protected apps may appear blank or black or refuse capture altogether.

## Control and retention

Revoke permissions in Android Settings, clear available records inside the app, or clear its private data in Android's app settings. Clearing app data normally deletes local configuration, databases, logs and usage requests, not copies you already exported, shared or backed up. Shared cache files expire under the app's cleanup policy. Unless a specific limit above applies, databases, configuration, logs and request records generally remain until cleared or uninstalled. System backups, exported files and GitHub or third-party copies have independent retention policies.

## Future changes

There are no current plans for first-party advertising, behavioral analytics, Sentry, Firebase Analytics or other commercial telemetry SDKs. Future telemetry must have a public design, be off by default, minimize data and be documented here.
