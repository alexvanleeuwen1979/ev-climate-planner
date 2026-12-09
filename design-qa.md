# Cockpit visual verification — 0.6.0

Final result: passed for the reviewed native-phone layouts and interactions.

## Reference and evidence

Compared the selected three-screen Cockpit design board with actual Android captures in the same visual review input. The reference board uses Dutch labels and an idealized frame; the captures use English demo data and real Android system bars. Native captures are 1080 × 2400 on the API 37 phone emulator. Reviewed normal text scale and 1.3 scale, not every possible Android display/font setting.

Public evidence is in `docs/screenshots/`: active and idle climate, weekly schedule, one-time editor, settings, insights, intro. All public captures use synthetic data. Original inspection captures and large-text captures are local build outputs.

## Findings resolved

- P2: Settings initially had excessive repeated gaps. Compact expandable rows and section headings now preserve the directory layout.
- P2: Time-slot text was crowded beside heavy button borders. Flat taller rows, smaller labels and distinct 48 dp delete targets resolve it; editor and delete cancellation were exercised.
- P2: Mode choices originally looked like separate buttons. A continuous segmented container now matches the reference hierarchy.
- P2: Navigation used unrelated symbols. Standard Material car/chart icons now identify Climate and Insights.
- Fixture issue: a sample manual interval overlapped the sample weekly schedule. Isolated fixture states now show three confirmed/planned cycles correctly and a genuinely idle dashboard, without altering runtime scheduling.

## Fidelity surfaces

- Typography: native sans-serif, bold hierarchy and dominant live countdown. Large-text captures retain readable gauge text, slot labels and dialog actions. Below-fold auxiliary dashboard content scrolls; the bottom navigation remains available.
- Layout: circular instrument, slim measurement row, red Stop with extension chips, day strip, grouped settings and four-tab bottom navigation follow the chosen composition.
- Color: graphite `#101315`, lime `#D5FA38`, white primary text, muted gray, red stop and amber elapsed timeline. Dialogs and widget use matching surfaces.
- Assets: new intro uses the actual generated Cockpit artwork with fit-center scaling. The live instrument is native Canvas with real accessible TextViews, not a screenshot of functional controls. Standard Material icon sources and licensing are documented.
- Content: countdown and cycle labels use actual app state and Kia confirmation rules. Heating/cooling remains explicitly estimated where applicable. No invented app-version or connected-status claims from the concept artwork were copied.

## Intentional differences

Existing controls remain: weekly/day/slot toggles, two-slot limit, planning options, diagnosis and seven-day log. Settings labels reflect the real feature groups rather than adding fictional Watch or Privacy pages. The reference's generic dial and icons are implemented as live native UI; Android system bars, platform fonts and translated copy naturally differ from the illustration. Insights has no separate reference screen and follows the shared styling.

## Checks

Debug/release builds and release lint completed. Unit-test task reports no JVM sources. Instrumentation passed for existing feature and support/readiness checks, plus new day selection, four navigation destinations, editor/delete cancellation and settings accordion reachability. Normal and larger text layouts were visually inspected. No live start/stop commands were issued for this release. Physical watch behavior is outside this visual review.

## 0.6.3 follow-up review

Reviewed compact idle, active countdown, checking/waiting stages and settings summaries at normal and 1.3 font scale. No clipped primary controls found. Added 8 dp gap between next-appointment actions; corrected the minimum-battery summary to strict greater-than. Mode selection shows relevant actions without opening a dialog. Actual progress keys clear after failure, and checking/waiting stages hide countdowns. Nine synthetic-data captures refreshed in docs/screenshots. Release build/lint, battery guard, feature/readiness checks and UI fixtures passed. Feature notification test requires Android notification permission; rerun passed after granting it on the emulator. No live climate commands or physical watch tests were performed.

## 0.6.4 reporting review

Replaced the small text-only monthly summary with the shared day/week/month report. Reviewed real Samsung readings privately and synthetic emulator captures publicly. Day selection from a weekly bar, scrolling, period navigation and large-text layouts were checked. Calculation notes are collapsed so charts appear earlier. Diagnostics are collapsed on Insights, with current period totals at the top. Missing records are distinct from zero energy, battery gaps over two hours are unconnected, and current periods are labelled incomplete. Focused arithmetic tests verify midnight allocation and deduplication. No user device screenshots are published.

## 0.6.5 period charts

Reviewed weekly and monthly vertical bar charts in native emulator screenshots. Zero-based kWh scale, localized weekday/date ticks, amber current day, missing-record dashes and blank future days are distinct. Exact labelled day buttons remain available below the Canvas chart for accessibility. Report fixture and build/lint passed.

## 0.6.6 battery periods

Reviewed week/month battery plots with actual timestamp positioning and separate percentage axes. First/last sample times and sample counts are visible. Missing periods and isolated points remain visible without invented values. Range boundary tests verify start-inclusive/end-exclusive reads; the daily chart still uses hours. Public screenshots use synthetic data only.

## 0.6.7 reporting re-review

Implemented fair elapsed-calendar comparisons, session records, historical methodology quality, per-vehicle capacity and compact aligned charts. Re-review corrected SQL timestamp affinity, midnight range edges, manual-source continuity, DST alignment, legacy count/date presentation and chart-axis rounding. Report and capacity tests passed, including migration preservation; broader planner and battery guards passed. Normal and 1.3 text layouts and chart interactions were checked on the emulator, and actual reports were inspected privately on the Samsung. Public screenshots are synthetic. See docs/reporting-review.md for full findings and measurement limits.
