# Reporting review — 0.6.7

## Questions the report answers

1. How much climate energy and runtime were recorded in the selected calendar period?
2. Which battery readings exist, and where is coverage missing?
3. What happened during each known session compared with its plan?
4. Is a displayed estimate provisional, calibrated at recording time, or of unknown historical provenance?

## Technical decisions

- Preserve the original daily energy allocation. The SQLite v2 migration adds context and session tables without replacing battery or cycle records.
- Keep energy estimates separate from measured battery percentage. Charging and driving are not subtracted from cumulative climate estimates.
- Store planned windows, start confirmations and completion events independently. A stop request alone is not a confirmed stop.
- Group known cycles by their original session identifier. Historical records with unknown plans remain explicitly legacy records.
- Match comparison periods by elapsed local calendar days and clock time. Completed months compare their common number of days. Full-period headline totals remain unchanged. DST calendar axes use equal day bins.
- Record capacity and vehicle provenance for new cycles. Capacity changes do not rewrite history or a running cycle. Only eligible samples from the same vehicle and capacity train the current estimate.
- Require at least five eligible samples, one hour of sampled runtime and an aggregate three percentage points of battery change before using a calibrated model. This is a conservative heuristic, not a statistical accuracy guarantee.
- Do not add vehicle polling for reports. Missing data remains missing.

## Design decisions

- Three headline metrics: estimated energy, recorded time and started sessions.
- Separate but aligned energy and battery charts with shared day selection, previous/next-day buttons and daily drill-down.
- Show measurement coverage and historical methodology quality independently.
- Keep session context and calculation methodology expandable.
- Use one decimal place for displayed energy estimates; show no fabricated savings percentage.
- Keep at most two descriptive findings, such as the largest recorded day and longest recorded session.

## Review findings resolved during implementation

- Manual continuation cycles could lose their manual source label; source now also follows the session identity.
- A planned session without energy rows was excluded by SQLite expression/string comparison; explicit numeric casts restore it.
- Stop requests and confirmed stops are separate events.
- Equal calendar columns previously diverged from epoch-based battery positions across DST; period charts now share equal calendar bins.
- Historical capacity and model provenance must not be inferred from today's settings.

## Remaining measurement limits

Runtime is reconstructed from confirmations and available status readings, not a continuous HVAC meter. Energy is estimated. A calibrated label does not promise a quantified accuracy. Reports cannot recover historical context that was never stored. A battery gap includes missing coverage at the edges of the selected elapsed period. No physical car or watch behavior is established by synthetic emulator tests.

## Validation and second review

Debug and release builds and release lint passed (no lint errors; existing warnings remain). The unit-test task has no JVM test sources. Emulator instrumentation passed for report migration/arithmetic/session boundaries, capacity/calibration, planner features and battery/manual-refresh guards. Report fixtures also passed at font scales 1.0 and 1.3. Shared graph selection, previous/next day, drill-down and vertical scrolling were exercised.

The signed APK was installed in the Samsung main user with an in-place update. Actual day/week/month history and expandable details were inspected; existing data remained available. The final review replaced misleading zero session counts with unknown values for legacy-only records, retained legacy dates, avoided rounding small positive energy to zero, and corrected axis precision. No live climate start/stop was issued for this release. Public captures contain synthetic data only.
