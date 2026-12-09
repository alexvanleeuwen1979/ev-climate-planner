# Cockpit technical and design review — 0.6.8

## Scope

Dashboard, manual/one-time/weekly planning, settings, activity feedback and accessibility presentation. Preserve the graphite/lime Cockpit design and existing vehicle-command behavior. No live start/stop commands were issued.

## Findings resolved

| Finding | Result |
| --- | --- |
| Different profile names across list/editor/execution | Shared resolver with explicit, seasonal and general precedence; future editors use the chosen start time. |
| Local idle state implied confirmed vehicle-off | Explicit timestamped vehicle observations with current, last-known and unknown presentation. Clear observations on account relink/unlink. |
| Configured slots described as active while master off | Paused-state text, accessible day states, day indicators and a subtle lime glow for configured enabled days while paused. |
| Oversized idle dial and duplicated central temperature | Smaller neutral idle instrument; profile details open on tap; active dual countdowns retained. |
| Large duration wheels dominated editors | 15/30/45-minute shortcuts, optional precise duration, hour/minute labels and expected completion. |
| Settings recovery gave no reason | Explain missing Kia link or alarm access and open the relevant controls. |
| Profile precedence unclear | Explain explicit, seasonal, general and standard fallback. Display the resolved effective profile. |
| Incomplete notification count | Count all six event preferences; report Android permission separately; explain watch forwarding dependency. |
| Refresh feedback disappeared | Persistent on-screen result; preserve returned status/error and show the next eligible check time. |
| Activity meanings blended together | Add explicit event types for new relevant requests, confirmations, status checks and errors; do not infer old event types. |
| Full screen refreshed every 500 ms | Lightweight visible countdown/progress updates at one second, with data-change and deadline refreshes. No additional network polling. |

## Second review corrections

The first implementation made weekly rows too verbose. Those rows now retain a short profile/temperature summary and open full details in the editor. At 130% text the idle label approached the instrument rim: its large-text diameter was increased. The generic profile label was shortened to avoid truncation. One-time deletion moved into the scrolling form with confirmation, keeping the bottom action area usable at larger text. Stop confirmations are typed without counting as confirmed climate starts. Settings summaries refresh immediately on navigation.

## Validation and limits

- Debug and release builds and the unit-test task passed. The project currently has no standalone JVM unit-test sources; behavioral checks run through emulator instrumentation.
- `cockpit-audit`: explicit/local/seasonal precedence, season boundary, standard fallback, shared execution resolver, stale/missing/future observations, typed stop confirmation without incrementing start count.
- `battery-guard`: pre-start battery guard and manual-refresh regressions passed.
- `cockpit-ui`: active/idle/checking/waiting states, no timer before confirmation, persistent one-time selection, day navigation, edit/delete cancellation, settings accordions and accessible paused-day state passed. Normal and 130% text reviewed.
- `release-improvements`: existing support, status details, readiness and watch-action checks passed on emulator.
- Release lint: zero errors; 108 warnings remain, including existing deprecations, accessibility suggestions and now-unused legacy strings. This is not a claim of full accessibility certification.
- Samsung: signed main-user in-place update; existing connection and schedules retained; dashboard, weekly editor, paused-day glow, manual duration selection, one-time editor, settings and notification options inspected. No real heating commands or saved schedule edits used for acceptance. An old ambiguous duration translation in the manual dialog was corrected during this review.
- No complete spoken TalkBack walkthrough or physical watch-delivery retest. Pending/active vehicle cases use explicit synthetic fixtures; they are not new live vehicle confirmations.
- Planning backup still exports weekly slots, profiles and default heating only. Its exclusions are now explicit; credentials are never included.

## Public screenshots

All published captures use synthetic emulator data. Phone captures and private diagnostics remain in ignored local build folders.
