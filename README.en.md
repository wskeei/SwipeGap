<div align="center">

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/hero-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/assets/hero-light.svg">
  <img alt="SwipeGap — Keep the apps. Break the scroll." src="docs/assets/hero-dark.svg" width="100%">
</picture>

<br/>
<br/>

[![Latest release](https://img.shields.io/github/v/release/wskeei/SwipeGap?display_name=tag&style=flat-square&label=Release&labelColor=13191e&color=14a883)](https://github.com/wskeei/SwipeGap/releases/latest)
[![CI](https://img.shields.io/github/actions/workflow/status/wskeei/SwipeGap/ci.yml?branch=main&style=flat-square&label=CI&labelColor=13191e)](https://github.com/wskeei/SwipeGap/actions/workflows/ci.yml)
[![Nightly](https://img.shields.io/github/actions/workflow/status/wskeei/SwipeGap/nightly.yml?branch=main&style=flat-square&label=Nightly&labelColor=13191e)](https://github.com/wskeei/SwipeGap/actions/workflows/nightly.yml)
[![Android API](https://img.shields.io/badge/Android-8.0%2B%20(API%2026)-14a883?style=flat-square&labelColor=13191e)](README_DEV.md)
[![License: GPL-3.0](https://img.shields.io/badge/License-GPL--3.0-2d6a5c?style=flat-square&labelColor=13191e)](LICENSE)

<p>
  <a href="README.md">中文</a> ·
  <strong>English</strong> ·
  <a href="https://wskeei.github.io/SwipeGap/en/">Website</a> ·
  <a href="https://github.com/wskeei/SwipeGap/releases/latest">Download APK</a> ·
  <a href="docs/guide.en.md">Quick Guide</a> ·
  <a href="PRIVACY.en.md">Privacy</a> ·
  <a href="https://github.com/wskeei/SwipeGap/issues">Issues</a>
</p>

<p>
  <strong>Keep the apps. Break the scroll.</strong><br/>
  SwipeGap is an open-source Android focus tool that adds a deliberate pause before a distracting feed — helping you see when you reach for your phone, why, and for how long, without giving you a score.
</p>

</div>

---

## How It Works

<picture>
  <source media="(prefers-color-scheme: dark)" srcset="docs/assets/loop-en-dark.svg">
  <source media="(prefers-color-scheme: light)" srcset="docs/assets/loop-en-light.svg">
  <img alt="SwipeGap core pause loop: Spot the Trigger, Insert a Pause, Hold the Boundary, Review On-Device" src="docs/assets/loop-en-dark.svg" width="100%">
</picture>

---

## Start Small & Navigation

As you scroll, the glass header gains a backdrop to keep the title legible. Moving between film frames or hours in daily analytics gives a light tactile tick. Feedback depends on your device and system touch settings.

The bottom tabs are **Home**, **Pause**, **Analytics**, and **Settings**, from left to right:

| Tab | Role |
| :--- | :--- |
| **Home** | Shows runtime conditions and the next action; open runtime details to check the service, change modes, or investigate recent triggers. When protection is ready and no focus session is active, browse the last seven local dates on the **Home filmstrip** (drag to browse wake and bedtime markers, focus, requests, allowed use by app or group, cancellations, blocks and early exits; tap the center icon for details or the date to switch days; longer gaps are compressed). The Today link and daily summary open Analytics for today. |
| **Pause** | Manage usage requests, focus sessions, Sleep Guard, app/URL rules, subscriptions, and installation monitoring. Start focus sessions here. |
| **Analytics** | Inspect on-device requests, blocks, gap-to-use ratios, sleep reviews. The Analytics tab keeps your last selected range. |
| **Settings** | Manage the persistent notification. Open App list for built-in per-app feed exit presets. |

> [!TIP]
> Install the [stable APK](https://github.com/wskeei/SwipeGap/releases/latest), open **Home**, and follow the [accessibility setup](docs/guide.en.md#accessibility). Pick one distracting app or feed, set a block schedule or require a usage request, and test a normal page that should stay available. You can revoke permissions at any time in Android Settings.

---

## Where to find settings

| Task | Path and scope |
| --- | --- |
| Change the operating mode | Home → Runtime details → Operating mode |
| Inspect one app’s rules | Settings → App list → select the app |
| Skip rule matching | Settings → App list → Edit allowlist |
| Pause the service in selected apps | Settings → Pause for selected apps → Apps that pause accessibility (visible when enabled with Shizuku connected). Follow the app allowlist or maintain a separate list. |
| Move configuration | Settings → Configuration backup and restore includes general settings, lists and subscriptions. Request history and private sleep data are excluded. See [restore instructions](docs/guide.en.md#restore). |
| Read offline | Settings → About includes privacy, terms, release notes and licenses. Privacy and terms are also available before accepting. |
| Diagnose and report | Check triggers in Home → Runtime details and snapshots in Settings → Advanced settings. Open Settings → About → Feedback → Report an issue or choose a [support channel](SUPPORT.en.md). |

## What It Does

### Capabilities at a Glance

| Module | Summary | Highlights |
| :--- | :--- | :--- |
| **Usage Requests** | Turn impulsive opens into timed, intentional grants | Per-app or global · Normal & strict modes · Tags, reasons & duration · Gap-to-use ratio · Home widget |
| **Focus Sessions** | Keep temporary distractions out during deep work | Manual or scheduled rules · Allowlist overlay · Optional lock windows |
| **App & URL Blocking** | Enforce time windows across apps, groups, and browsers | Shared group time budgets · Home-first blocker · Address-bar URL match & redirect |
| **Feed Exit Presets** | Keep the app while exiting swipeable feeds automatically | X Video · Alipay channels & Panyouquan · Pinduoduo Duoduo Video · Taobao Video · JD Discover |
| **Activity Reviews** | Understand your habits locally — never a guilt score | Today / 7d / 30d views · Gap-to-use ratios & intervals · Expandable daily evidence |
| **Sleep Estimates & Mode** | Track phone-inactivity rest windows locally | 7 / 14 / 30 / 90d charts · Opt-in with secure lock · Bedtime reminder & fullscreen overlay |
| **Installation Monitor** | See install and uninstall patterns over 90 days | Local 90-day heatmap · Same-day reinstall timeline · Optional CSV export |
| **Recovery & A11y Guard** | Protect rules and permissions from hasty disabling | 15s or 1–240 min auto-recovery · 72h interval cooldown · Staged reminders (direct-download build) |

### Detailed Behavior & Rules

<details>
<summary><strong>Usage Requests, Focus Sessions & App/URL Blocking</strong></summary>

- **Usage requests:** Choose individual apps or a global policy. Pick a tag, enter a reason, and choose a duration. Normal mode lets you leave and return within the grant; if it expires while you are away, the next visit asks for a fresh request. Staying until expiry shows a timeout. Strict mode requires a new request after leaving. Requests record the app, tag, reason, duration, and outcome. The home-screen widget summarizes today's requests.
  - Under Usage requests, open Intent reminders to choose smart timing (default), a 3, 5, 10 or 15 minute interval, or Off. Smart timing skips scheduled reminders for grants up to 3 minutes. In normal mode, returning after 30 seconds away also prompts by default, with a 60-second cooldown since the last reminder. No reminder starts in the final 45 seconds.
  - The banner shows your tags, reason and time left. It collapses after 8 seconds by default. Hold to pause or tap to read the full reason. A centered confirmation card is also available. Continue or end early to return home. With reminders off, tap the countdown pill to review your reason.
- **Focus sessions:** Set a session manually or by rule. An overlay blocks apps outside the allowed list. Locked manual and quick-start sessions run for their full duration. Locked schedules cannot be edited.
- **App and URL blocking:** Schedule restrictions on apps or groups. On an app block, SwipeGap requests Home before displaying the blocker; retry if the system refuses. Opaque request and blocker windows cover the allowed area and leave space for system bars and input. Android can still display its own bars and keyboard. URL rules match the address bar of supported browsers using accessibility; configure browser and URL rule groups to block or redirect.
- Each allowed window tracks time spent in the foreground. Apps in the same group share a budget. Existing rules stay uncapped until edited and saved; the editor defaults to 60 minutes. Tracking pauses when the screen turns off or the service disconnects.
- Global app and URL locks allow additions while preventing edits, deletions, and disabling existing entries. URL schedules require at least one active day. The app blocker overview counts overlapping intervals once per app.
- The blocker shows today's open attempts and blocks separately. A schedule change during a visit adds only a block. URL blocks are counted by rule and focus blocks by app. Rule requests show today's successful group actions in the current app. Counts use the local calendar day and retained records.
- For scheduled apps, the next block measures the gap from the most recent opening attempt, including a return to the foreground during allowed hours. Allowed opens do not count as blocks.
- While the service is connected, app and focus schedules are rechecked even if you stay in one app. An end time of 23:59 includes the last minute of the day. When a URL restriction starts, SwipeGap rechecks the visible address bar if accessible.

</details>

<details>
<summary><strong>Trigger History, Activity Reviews, Sleep Estimates & Installation Monitor</strong></summary>

- **Decision replay:** Start recording under Settings → Advanced settings → Logs, reproduce the issue, then save or discard. Recording is off by default. See [replay limits](README_DEV.md#decision-replay).
- **Trigger history:** See where a match came from: the subscription, group, and exact rule when available, or the app/URL rule source. History distinguishes an action from an interception and records a selector interception only after its overlay attaches. Source statistics are local and do not add copies of node text, selectors, URL patterns, actual URLs, or reasons.
- **Analytics reports** follow the selected local dates. Today is compared with yesterday, and the last 7 or 30 days with the preceding 7 or 30 days. The current period includes today so far. Step through earlier periods of the same length in the report. While a period is in progress, totals are shown without directional comparisons.
- Overlapping allowed windows for one app count once in usage time and retain all group labels. Reports list allowed use separately from requests. Focus starts alone add no measured duration.
- The timeline covers one of the last seven days. Rewards are all-time counts. Early exits count on the date they ended. Ambiguous historical blocks appear under the app. The annual map averages sleep regularity across recorded dates.

- **Activity reviews:** Switch between All, Requests, Restraint and Blocks for today, seven days or thirty days. Restraint covers cancellations and early exits. Opening records from a historical day keeps that date. A request's gap-to-use ratio is the time since the last confirmed end divided by the requested duration, in matching units. Switch between ratios and gaps, or inspect intervals shown at each block. See current and previous averages, sample coverage, distributions, and daily evidence. Invalid or unknown values are not displayed as zero. Analytics counts successful requests, cancellations, and displayed blocks separately. Total authorized time includes time away and counts overlapping grants separately by request date. Select a time bucket or ranked target to see the latest 20 matching records or expand the full list. Dates without valid averages leave gaps. Failed queries can be retried. Request reasons and raw screen or URL details are not included in review copy.
- **Installation monitor:** A local 90-day heatmap counts each app once per device-local date, including the day it is uninstalled. Tap a date for event times and reinstalls. Check the recipient before exporting a CSV containing names, packages, and installation history.
- **Sleep estimates:** In Analytics, switch between 7, 14, 30, or 90 days of schedule range and phone-inactivity duration charts, add or edit daily times, restore automatic estimates, or clear a day's record. Automatic estimates are opt-in and require a secure screen lock. Screen-off and sustained or repeated use after unlocking help distinguish getting up from an alarm lighting the screen or a brief nighttime glance. Missing evidence leaves gaps. These are local phone-use estimates, not sleep measurements.
- **Sleep Mode:** Open Sleep Guard from the top right of Sleep Review or from Focus Mode to configure schedule goals, automatic estimates, call handling, bedtime reminders and exit time. A reminder opens the page for confirmation. The overlay requires permission, allows confirmed early exit only when the schedule is unlocked, and can pause for calls. Locking the schedule also prevents disabling Accessibility Guard. System windows and background restrictions can affect reminders and blocking. Auto-exit releases the overlay without setting bedtime or wake time. With positive reinforcement enabled, the overlay and silent completion notification show the local session count, starting with the first successful start after upgrading.
- Sleep Guard requests Do Not Disturb by default after authorization, with alarms and the call preference. Android 8–14 leaves existing or independently changed DND intact; Android 15+ requests bedtime effects through its own system rule. Optional Shizuku app suspension requires Android 10+ and applies only to eligible third-party apps with enabled whole-app blocking rules. Do not include essential communication, health or alarm apps. The schedule lock protects both switches. Force-stop, reboots, system restrictions and disconnection may delay recovery; Android cannot guarantee timely recovery. Reconnect Shizuku in the same mode, retry unfreezing and verify system app status and Do Not Disturb before uninstalling or clearing data.
- **Naps** in Sleep Guard supports same-day sessions of 15–180 minutes. Nap guard uses the existing call, Do Not Disturb and Shizuku settings. You can confirm an early exit even with a locked night schedule. It records the guard interval and sets no alarm. Automatic nap estimates are off by default and require a secure lock. The default window is 12:30–14:30. Confirm now, 10 or 20 minutes earlier, or at a custom time. Snooze waits 10 minutes and another screen-off and unlock. Skipping or reaching the deadline keeps the fallback estimate. Add, edit or delete one nap per day in Sleep Review, or tap the nap band in daily analytics to edit it. Overnight statistics stay separate.
- **Morning check-in** is on by default. Preview it or turn it off under Sleep Guard. From 04:30 until 12:30 local time, unlocking or opening SwipeGap after overnight inactivity or a completed Sleep Mode session can prompt you to confirm a wake time. Choose now, 15 or 30 minutes earlier, or a custom time. Confirmation saves a manual correction. Snooze waits at least 15 minutes and another screen-off and unlock. After a skip, dismissal, timeout or screen-off, the next unlock prompts again with the new unlock time and the original bedtime. With estimates enabled, sustained use takes priority and a morning observation can fill a missing estimate at the end of the window. If overlays are unavailable, check the silent notification or open SwipeGap.

</details>

<details>
<summary><strong>Automatic Recovery & Accessibility Guard</strong></summary>

- **Automatic recovery:** Restore temporarily disabled request or rule/block protections. Choose a 15-second check or an interval from one to 240 minutes. The custom field starts at 30 minutes when switching from a preset and retains saved custom intervals. Changes reschedule the check; a further interval change has a 72-hour cooldown. Background scheduling can be delayed.
- **Accessibility guard:** In accessibility mode in the direct-download edition, an enabled guard schedules reminders 15, 25, 30, 33, 35, and 36 minutes after the service turns off. After a delay it emits only the latest due reminder. After minute 36 it rechecks the persistent reminder and full-screen prompt each minute while awake and unlocked, and stops once access is restored. It relies on the status service, notification, and overlay permissions. It cannot run after Android force-stops the app; manufacturers may freeze background work. The Home service control enables or repairs; Android Settings remains available for manual management.

</details>

<details>
<summary><strong>Selectors, Subscriptions & Built-in Feed Exit Presets</strong></summary>

Use [selectors](docs/guide.en.md#selectors) to identify controls and [subscriptions](docs/guide.en.md#subscriptions) to organize rules. All built-in presets below require the local subscription and rule matching to be enabled under **Settings → App list**:

| App | Preset Behavior |
| :--- | :--- |
| **X** | Enable its local video exit preset to go back from the swipeable video feed without stopping inline timeline playback. |
| **Alipay** | Enable automatic return separately for Index+, Gold, Stocks, and Funds, plus a separate preset for stock and index quote details (including from search); search results and the main finance page remain accessible. Two independent Panyouquan presets go back from pages titled “理财盘友圈” and switch from 盘友圈 to 理财好品 on the Finance tab (both can be enabled; a different tab order or layout may prevent switching). |
| **Pinduoduo** | Enable the Duoduo Video preset to tap the in-page back button when entering the video tab. |
| **Taobao** | Enable Exit Taobao Video to switch back to Home from the Video tab. If the bottom bar is hidden, the preset presses Back first to reveal it. |
| **JD.com** | Enable Exit JD Discover to trigger Back when opening the Discover tab. |

</details>

---

## Install, Build & Contribute

> [!NOTE]
> Stable versions, APKs, and changelogs are published on [Releases](https://github.com/wskeei/SwipeGap/releases). [Nightly artifacts](https://github.com/wskeei/SwipeGap/actions/workflows/nightly.yml) expire after seven days. See the [release process](docs/releasing.md) for version and verification policies.

| Field | Value |
| :--- | :--- |
| **Package** | `io.github.wskeei.swipegap` |
| **Android SDK** | `minSdk`: 26 · `compileSdk` / `targetSdk`: 37 |
| **Stack & Modules** | Kotlin, Jetpack Compose, Room, Kotlinx Serialization, Ktor · `app` (Android), `selector` and `core:{policy,analytics,designsystem}` (KMP), `hidden_api` (compile-time stubs) |

<details>
<summary><strong>Build & Unit Test Commands (Unix / Windows PowerShell)</strong></summary>

On Unix run the following, or replace `./gradlew` with `.\gradlew.bat` in Windows PowerShell:

```sh
./gradlew :app:assembleDebug
./gradlew :app:testDebugUnitTest
./gradlew :selector:jvmTest :core:policy:jvmTest :core:analytics:jvmTest :core:designsystem:jvmTest
```

[CI](https://github.com/wskeei/SwipeGap/actions) checks Android builds and PRs. See the [developer guide](README_DEV.md) before changing interconnected accessibility, blocking, usage-request, or recovery logic.

</details>

| Link | Purpose |
| :--- | :--- |
| [Website](https://wskeei.github.io/SwipeGap/en/) · [Source & preview](website/README.md) | Product showcase and static Next.js export docs |
| [Developer guide](README_DEV.md) · [Contribute](CONTRIBUTING.md) | Architecture, runtime invariants, and PR workflow |
| [Support](SUPPORT.en.md) · [Privacy](PRIVACY.en.md) · [Security](SECURITY.md) | Help channels, data boundaries, and vulnerability reporting |
| [Upstream policy](UPSTREAM.md) · [Release process](docs/releasing.md) | GKD sync boundaries and release verification |

---

## License & Acknowledgments

[GPL-3.0](LICENSE) governs use, modification, and redistribution. SwipeGap does not encourage or guarantee use that violates law, app/system security policies, or a target app's terms. Understand the risks of accessibility, overlays, and Shizuku and follow applicable law.

SwipeGap uses selector, subscription, and accessibility automation components derived from [GKD](https://github.com/gkd-kit/gkd); upstream copyright notices and GPL-3.0 licensing are retained.
