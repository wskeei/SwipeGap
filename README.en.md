# SwipeGap

[中文](README.md) · [Download the stable Android APK](https://github.com/wskeei/SwipeGap/releases/latest) · [Quick guide](docs/guide.en.md) · [Privacy](PRIVACY.en.md)

**Keep the apps. Break the scroll.** SwipeGap is an open-source Android focus tool. Keep the apps you need and add a pause before a distracting feed. Instead of giving you a score, it helps you see when you reach for your phone, why and for how long.

[Website](https://wskeei.github.io/SwipeGap/en/) · [Source and preview instructions](website/README.md)

## Start small

The bottom tabs are Home, Pause, Analytics, and Settings, from left to right.

Home shows runtime conditions and the next action. Open runtime details to check the service, change modes or investigate recent triggers. Manage the persistent notification in Settings and rules, subscriptions and installation monitoring in Pause. The daily summary opens Analytics for today. The Analytics tab keeps the last selected range.

Install the stable APK, open Home and follow the [accessibility setup](docs/guide.en.md#accessibility). Pick one distracting app or feed. Set a block schedule if you do not need it then, or require a usage request if you still need occasional access. Test a normal page that should stay available. You can revoke permissions at any time in Android Settings.

## What it does

- **Usage requests:** Choose individual apps or a global policy. Pick a tag, enter a reason and choose a duration. Normal mode lets you leave and return within the grant; if it expires while you are away, the next visit asks for a fresh request. Staying until expiry shows a timeout. Strict mode requires a new request after leaving. Requests record the app, tag, reason, duration and outcome. The home-screen widget summarizes today's requests.
- **Focus sessions:** Set a session manually or by rule. An overlay blocks apps outside the allowed list. Optional lock windows make it harder to end a session early.
- **App and URL blocking:** Schedule restrictions on apps or groups. On an app block, SwipeGap requests Home before displaying the blocker; retry if the system refuses. Opaque request and blocker windows cover the allowed area and leave space for system bars and input. Android can still display its own bars and keyboard. URL rules match the address bar of supported browsers using accessibility; configure browser and URL rule groups to block or redirect.
- Each allowed window tracks time spent in the foreground. Apps in the same group share a budget. Existing rules stay uncapped until edited and saved; the editor defaults to 60 minutes. Tracking pauses when the screen turns off or the service disconnects.
- The blocker shows today’s open attempts and blocks separately. A schedule change during a visit adds only a block. URL blocks are counted by rule and focus blocks by app. Rule requests show today’s successful group actions in the current app. Counts use the local calendar day and retained records.
- For scheduled apps, the next block measures the gap from the most recent opening attempt, including a return to the foreground during allowed hours. Allowed opens do not count as blocks.
- While the service is connected, app and focus schedules are rechecked even if you stay in one app. An end time of 23:59 includes the last minute of the day. When a URL restriction starts, SwipeGap rechecks the visible address bar if accessible.
- **Trigger history:** See where a match came from: the subscription, group and exact rule when available, or the app/URL rule source. History distinguishes an action from an interception and records a selector interception only after its overlay attaches. Source statistics are local and do not add copies of node text, selectors, URL patterns, actual URLs or reasons.
- **Activity reviews:** Compare requests and interceptions over today, seven or thirty days. A request's gap-to-use ratio is the time since the last confirmed end divided by the requested duration, in matching units. Switch between ratios and gaps, or inspect intervals shown at each block. See current and previous averages, sample coverage, distributions and the ten latest items. Invalid or unknown values are not displayed as zero. Analytics counts successful requests, cancellations and displayed blocks separately. Total authorized time includes time away and counts overlapping grants separately by request date. Select a time bucket or ranked target to see up to ten matching records. Dates without valid averages leave gaps. Failed queries can be retried. Request reasons and raw screen or URL details are not included in review copy.
- **Installation monitor:** A local 90-day heatmap counts each app once per device-local date, including the day it is uninstalled. Tap a date for event times and reinstalls. Check the recipient before exporting a CSV containing names, packages and installation history.
- **Sleep estimates:** In Analytics, switch between 7, 14, 30 or 90 days of schedule range and phone-inactivity duration charts, set an optional schedule goal, add or edit daily times, restore automatic estimates or clear a day's record. Automatic estimates are opt-in and require a secure screen lock. Screen-off and sustained or repeated use after unlocking help distinguish getting up from an alarm lighting the screen or a brief nighttime glance. Missing evidence leaves gaps. These are local phone-use estimates, not sleep measurements.
- **Sleep Mode** lets you set a bedtime reminder and exit time on the same page. A reminder opens the page for confirmation. The overlay requires permission, has no early exit button and can pause for calls. Locking the schedule also prevents disabling Accessibility Guard. System windows and background restrictions can affect reminders and blocking. Even with automatic estimates off, a manually started session lasting at least 15 minutes and under 24 hours fills an empty day unless cleared. It represents scheduled rest.
- **Automatic recovery:** Restore temporarily disabled request or rule/block protections. Choose a 15-second check or an interval from one to 240 minutes. Changes reschedule the check; a further interval change has a 72-hour cooldown. Background scheduling can be delayed.
- **Accessibility guard:** In accessibility mode in the direct-download edition, an enabled guard schedules reminders 15, 25, 30, 33, 35 and 36 minutes after the service turns off. After a delay it emits only the latest due reminder. After minute 36 it rechecks the persistent reminder and full-screen prompt each minute while awake and unlocked, and stops once access is restored. It relies on the status service, notification and overlay permissions. It cannot run after Android force-stops the app; manufacturers may freeze background work. The Home service control enables or repairs; Android Settings remains available for manual management.
- **Rules and subscriptions:** Use [selectors](docs/guide.en.md#selectors) to identify controls and [subscriptions](docs/guide.en.md#subscriptions) to organize rules. For example, open X under Settings → App list and enable its local video exit preset. With local subscription and rule matching enabled, SwipeGap goes back from the swipeable video feed without stopping inline timeline playback.

- **WeChat** supports separate Moments and Channels exit presets. With an empty accessibility root, SwipeGap tries Back on a confirmed Moments timeline, Channels home, creator profile, creator feed, shared video or live viewer. A profile over a video may take two steps to exit. Back may minimize a live stream. Personal albums on a shared screen need a Moments click from Me or a contact profile when controls are unavailable. Keep local subscriptions and rule matching enabled.

- **Alipay:** Under Settings → App list → Alipay, enable automatic return separately for Index+, Gold, Stocks and Funds. A separate preset exits stock and index quote details, including those opened from search. Search results and the main finance page remain accessible.
  Two independent Panyouquan presets go back from pages titled “理财盘友圈” and switch from 盘友圈 to 理财好品 on the Finance tab. You can enable both. A different tab order or layout may prevent switching.
- **Pinduoduo:** Under Settings → App list → Pinduoduo, enable the Duoduo Video preset to tap the in-page back button when you enter the video tab. Both apps require the local subscription and rule matching to be enabled.
- **Taobao:** Under Settings → App list → Taobao, enable Exit Taobao Video with the local subscription and rule matching enabled. Opening the Video tab switches you back to Home. If the bottom bar is hidden, the preset presses Back first to reveal it.
- **JD.com:** Under Settings → App list → JD.com, enable Exit JD Discover. With the local subscription and rule matching enabled, opening the Discover tab triggers Back.

## Install, build and contribute

Stable versions, APKs and changelogs are on [Releases](https://github.com/wskeei/SwipeGap/releases). [Nightly artifacts](https://github.com/wskeei/SwipeGap/actions/workflows/nightly.yml) expire after seven days. See the [release process](docs/releasing.md) for version and verification policies.

Package: `io.github.wskeei.swipegap`. Minimum Android SDK: 26. Compile/target SDK: 37. The main app uses Kotlin, Compose, Room, Kotlinx Serialization and Ktor; `selector` is a Kotlin Multiplatform module and `hidden_api` supplies compile-time stubs for optional integrations.

On Unix run the following, or replace `./gradlew` with `.\gradlew.bat` in Windows PowerShell:

```sh
./gradlew :app:assembleGkdDebug
./gradlew :app:testGkdDebugUnitTest
./gradlew :selector:jvmTest
```

[CI](https://github.com/wskeei/SwipeGap/actions) checks Android builds and PRs. See the [developer guide](README_DEV.md) before changing interconnected accessibility, blocking, usage-request or recovery logic. [Contribute](CONTRIBUTING.md) · [Support](SUPPORT.en.md) · [Security](SECURITY.md) · [Upstream policy](UPSTREAM.md).

## License and acknowledgments

[GPL-3.0](LICENSE) governs use, modification and redistribution. SwipeGap does not encourage or guarantee use that violates law, app/system security policies or a target app's terms. Understand the risks of accessibility, overlays and Shizuku and follow applicable law. SwipeGap uses selector, subscription and accessibility automation components derived from [GKD](https://github.com/gkd-kit/gkd); upstream copyright notices and GPL-3.0 licensing are retained.
