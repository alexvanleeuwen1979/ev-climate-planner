package nl.axlproductions.kiaklimaatplanner;

import static nl.axlproductions.kiaklimaatplanner.AppLanguage.t;

import android.Manifest;
import android.app.Activity;
import android.app.AlertDialog;
import android.app.DatePickerDialog;
import android.app.TimePickerDialog;
import android.view.Gravity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.res.ColorStateList;
import android.graphics.Rect;
import android.graphics.Typeface;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.MotionEvent;
import android.view.View;
import android.view.WindowInsets;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.NumberPicker;
import android.widget.ScrollView;
import android.widget.Switch;
import android.widget.TextView;
import android.widget.Toast;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.Locale;
import org.json.JSONArray;
import org.json.JSONException;

public final class MainActivity extends Activity {
    private static final int INK = 0xfff4f5f2;
    private static final int MUTED = 0xffb7bbb7;
    private static final int ACCENT = 0xffd5fa38;
    private static final int ICE = 0xffd5fa38;
    private static final int CORAL = 0xffed3948;
    private static final int OBSIDIAN = 0xff101315;
    private final String[] DAYS = {
        t(R.string.monday), t(R.string.tuesday), t(R.string.wednesday), t(R.string.thursday), t(R.string.friday), t(R.string.saturday), t(R.string.sunday)
    };
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Button[][] windowButtons = new Button[7][2];
    private final Button[] dayHeaders = new Button[7];
    private final TextView[] dayChevrons = new TextView[7];
    private final LinearLayout[] dayCards = new LinearLayout[7];
    private final Switch[] daySwitches = new Switch[7];
    private final Switch[][] windowSwitches = new Switch[7][2];
    private final LinearLayout[] dayPanes = new LinearLayout[7];
    private boolean updatingWeek;
    private SharedPreferences prefs;
    private final LinearLayout[] sections = new LinearLayout[4];
    private final Button[] tabs = new Button[4];
    private FrameLayout root;
    private CockpitGauge gauge;
    private LinearLayout extensionRow;
    private Button modeManual, modeOnce, modeWeek;
    private int selectedMode = -1;
    private Button weeklyAction, skipNext;
    private TextView latestActivity;
    private TextView reportSummary;
    private final java.util.Map<String, Button> settingsHeadings = new java.util.LinkedHashMap<>();
    private final java.util.Map<String, TextView> settingsSummaries = new java.util.LinkedHashMap<>();
    private final java.util.Map<String, LinearLayout> settingsBodies = new java.util.LinkedHashMap<>();
    private TextView screenTitle, screenDate, gaugeHint, gaugeCount;
    private final Button[] daySelectors = new Button[7];
    private final Button[] addSlotButtons = new Button[7];
    private final View[][] slotRows = new View[7][2];
    private int selectedDay = LocalDate.now().getDayOfWeek().getValue() - 1;
    private int navInset;
    private LinearLayout navigation;
    private boolean reopeningFromBackground;
    private ScrollView scroll;
    private ListView historyScroll;
    private HistoryAdapter historyAdapter;
    private int section;
    private SwipeRefreshLayout swipe;
    private TextView overall, statusDetail, windowClock, windowLabel, cycleClock, cycleLabel, cooldown;
    private TextView battery, batteryMeasured, nextView, nextDay, accountState, access;
    private TextView outsideTemperature, targetTemperature, liveStep;
    private Button pauseButton, windshieldSetting, changeNext, generalProfileSetting;
    private TextView nextPreview, adjustmentMessage;
    private LinearLayout nextPreviewCard, undoBar;
    private Planner.WeeklyChange undoChange;
    private long undoUntil;
    private Schedule.Slot displayedNext;
    static final String OPEN_DASHBOARD = "nl.axlproductions.kiaklimaatplanner.DASHBOARD";
    static final String OPEN_RETRY = "nl.axlproductions.kiaklimaatplanner.RETRY";
    static final String OPEN_RECOVERY = "nl.axlproductions.kiaklimaatplanner.RECOVERY";
    private static final int CALENDAR_PERMISSION = 46, EXPORT_DIAGNOSTIC = 47, LOCATION_PERMISSION = 48;
    private AlertDialog pendingGpsDialog;
    private Runnable calendarPermissionGranted;
    private String pendingDiagnostic;
    private Button extendAction, repeatAction, preflightAction;
    private static final String MANUAL_SHORTCUT = "nl.axlproductions.kiaklimaatplanner.MANUAL_SHORTCUT";
    private static final int EXPORT_PLAN = 41, IMPORT_PLAN = 42;
    private LinearLayout clocks, windowMetric, cycleMetric;
    private View clockDivider;
    private ClimateTimeline timeline;
    private GradientDrawable slotAccent;
    private Button manualButton, onceButton, stopButton, alarmPermission, unlink, accountButton, alertPermission;
    private View batteryTile;
    private LinearLayout accountDetails;
    private boolean accountExpanded;
    private Switch enabled;
    private String shownHistory;
    private final java.util.Set<Long> expandedHistory = new java.util.HashSet<>();
    private long historyReloadAt = Long.MAX_VALUE;
    private long lastBatteryRequest;
    private boolean batteryBusy, batteryForce, batteryForcePending;
    private int shownClimateIcon = R.drawable.ic_ui_snow;
    private TextView effectiveProfile, refreshNotice, notificationState;
    private long nextPresentationRefresh;
    private boolean presentationDirty = true;
    private final android.content.SharedPreferences.OnSharedPreferenceChangeListener presentationListener = (p, key) -> presentationDirty = true;
    private final Runnable tick = new Runnable() {
        @Override public void run() {
            long now = System.currentTimeMillis();
            if (presentationDirty || now >= nextPresentationRefresh) {
                refresh();
            } else if (section == 0) {
                long end = Planner.activeEnd(MainActivity.this, now);
                long cycleEnd = Planner.cycleEnd(MainActivity.this);
                if (windowMetric.getVisibility() == View.VISIBLE) set(windowClock, countdown(Math.max(0, end - now)));
                if (cycleMetric.getVisibility() == View.VISIBLE) set(cycleClock, countdown(Math.max(0, cycleEnd - now)));
                if (timeline.getVisibility() == View.VISIBLE) timeline.advanceTo(now);
                long start=prefs.getLong("onceStart",0);
                if(!Planner.onceActive(prefs,now)) start=prefs.getLong("manualEnd",0)>now?prefs.getLong("manualFirst",0):prefs.getLong("activeSession",0);
                boolean window=windowMetric.getVisibility()==View.VISIBLE;
                boolean cycle=cycleMetric.getVisibility()==View.VISIBLE;
                gauge.setProgress(window && end>start ? Math.max(0,Math.min(1,(float)(end-now)/(end-start)))
                    : cycle ? Math.max(0,Math.min(1,(float)(cycleEnd-now)/Schedule.INTERVAL)) : 0,window||cycle);
            }
            handler.postDelayed(this, 1_000);
        }
    };

    @Override protected void attachBaseContext(android.content.Context base) {
        super.attachBaseContext(AppLanguage.localized(base));
    }

    @Override public void onCreate(Bundle state) {
        super.onCreate(state);
        Planner.migrateDurations(this);
        prefs = Planner.prefs(this);
        KiaBackoff.restoreFromHistory(this, System.currentTimeMillis());
        slotAccent = new GradientDrawable();
        slotAccent.setColor(ICE);
        slotAccent.setSize(dp(4), dp(23));
        slotAccent.setCornerRadius(dp(3));
        scroll = new ScrollView(this);
        scroll.setFillViewport(true);
        scroll.setNestedScrollingEnabled(true);
        scroll.setOnApplyWindowInsetsListener((view, insets) -> {
            if (Build.VERSION.SDK_INT >= 30) {
                var bars = insets.getInsets(WindowInsets.Type.systemBars() | WindowInsets.Type.displayCutout());
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom + dp(74));
                navInset = bars.bottom;
                if (navigation != null) navigation.setPadding(dp(8), dp(6), dp(8), bars.bottom + dp(4));
            } else {
                view.setPadding(0, insets.getSystemWindowInsetTop(), 0, insets.getSystemWindowInsetBottom() + dp(74));
                navInset = insets.getSystemWindowInsetBottom();
                if (navigation != null) navigation.setPadding(dp(8), dp(6), dp(8), navInset + dp(4));
            }
            return insets;
        });
        LinearLayout page = column();
        page.setPadding(dp(16), dp(16), dp(16), dp(18));
        scroll.addView(page);
        swipe = new SwipeRefreshLayout(this);
        swipe.addView(scroll);
        swipe.setColorSchemeColors(ACCENT);
        swipe.setProgressBackgroundColorSchemeColor(0xff232a34);
        swipe.setOnRefreshListener(() -> {
            refresh();
            requestBattery(true);
            if (!batteryBusy) swipe.setRefreshing(false);
        });
        root = withBackdrop(swipe);
        setContentView(root);
        var titleRow = new LinearLayout(this);
        titleRow.setGravity(Gravity.CENTER_VERTICAL);
        screenTitle = text("Climate Planner", 24, INK, true);
        screenTitle.setPadding(0, 0, 0, dp(8));
        if (Build.VERSION.SDK_INT >= 28) screenTitle.setAccessibilityHeading(true);
        titleRow.addView(screenTitle, new LinearLayout.LayoutParams(0, -2, 1));
        screenDate = text(format(System.currentTimeMillis(), "EEE d MMM") + "\n" + format(System.currentTimeMillis(), "HH:mm"), 12, MUTED, false);
        screenDate.setGravity(Gravity.END);
        titleRow.addView(screenDate, -2, -2);
        page.addView(titleRow);
        addNavigation(page);
        for (int index = 0; index < sections.length; index++) {
            sections[index] = column();
            page.addView(sections[index]);
        }

        buildDashboard(sections[0]);

        var language = card(sections[2], AppLanguage.t(R.string.app_language));
        addButton(language, AppLanguage.choices()[AppLanguage.selectedIndex()], false, this::chooseLanguage);

        var profiles = card(sections[2], t(R.string.climate_profiles));
        generalProfileSetting = addButton(profiles, "", false, this::chooseGeneralProfile);
        generalProfileSetting.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        profiles.addView(text(t(R.string.audit_profile_help), 13, MUTED, false));
        addButton(profiles, t(R.string.manage_profiles), false, this::manageProfiles);
        addButton(profiles, t(R.string.profiles_per_season), false, this::editSeasons);

        LinearLayout heat = card(sections[2], t(R.string.standard_heating));
        temperatureControl(heat);
        heatSwitch(heat, t(R.string.steering_wheel_heating), "heatWheel", R.drawable.ic_ui_wheel);
        heatSwitch(heat, t(R.string.mirrors_and_rear_window), "heatMirrors", R.drawable.ic_ui_rear);
        windshieldSetting = addButton(heat, t(R.string.windshield_defrost), false, this::editDefaultWindshield);
        windshieldSetting.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        decorate(windshieldSetting, R.drawable.ic_ui_defrost, ACCENT, 20);
        heat.addView(text(t(R.string.windshield_only_in_the_first_cycle), 13, MUTED, false));
        addClimateWeatherSetting(heat);
        var rules = card(sections[2], t(R.string.audit_conditions));
        rules.addView(text(t(R.string.audit_rules_help),13,MUTED,false));
        addButton(rules, t(R.string.battery_limit_and_comfort_range), false, this::editStartRules);
        addButton(rules, t(R.string.set_home_location), false, this::saveHomeLocation);
        var security = card(sections[2], t(R.string.manual_operation));
        var authentication = heatingChoice(security, t(R.string.biometric_confirmation), prefs.getBoolean("requireBiometric", false));
        authentication.setOnCheckedChangeListener((view, checked) -> {
            if (checked && !biometricAvailable()) {
                view.setChecked(false);
                Toast.makeText(this, t(R.string.first_set_up_biometrics_on_your), Toast.LENGTH_LONG).show();
                return;
            }
            prefs.edit().putBoolean("requireBiometric", checked).apply();
        });
        var reportEntry = card(sections[3], t(R.string.report_title));
        reportEntry.addView(text(t(R.string.report_intro), 14, MUTED, false));
        reportSummary = EnergyReport.overview(this, reportEntry);
        addButton(reportEntry, t(R.string.charts_and_overview), true, this::showEnergyReport);
        var reportGroup = card(sections[3], null);
        var reports = column();
        var reportToggle = addButton(reportGroup, t(R.string.overview_and_diagnosis) + "  ›", false, () -> {
            reports.setVisibility(reports.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
        });
        reports.setVisibility(View.GONE);
        reportGroup.addView(reports);
        addButton(reports, t(R.string.open_monthly_overview), false, this::showMonth);
        addButton(reports, t(R.string.export_private_log), false, this::choosePrivateLog);
        addButton(reports, t(R.string.support_diagnostic), false, () -> new AlertDialog.Builder(this)
            .setTitle(t(R.string.support_diagnostic)).setMessage(t(R.string.support_diagnostic_privacy))
            .setNegativeButton(t(R.string.cancel), null)
            .setPositiveButton(t(R.string.export_private_log), (dialog, which) -> {
                try { pendingDiagnostic = SupportTools.diagnosticReport(this); }
                catch (org.json.JSONException error) { Toast.makeText(this, t(R.string.support_update_failed), Toast.LENGTH_LONG).show(); return; }
                startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("application/json").putExtra(Intent.EXTRA_TITLE, "ev-climate-diagnostic.json"), EXPORT_DIAGNOSTIC);
            }).show());
        addButton(reports, t(R.string.support_updates), false, () -> SupportTools.checkForUpdates(this));
        addButton(reports, t(R.string.why_start_title), false, () -> new AlertDialog.Builder(this)
            .setTitle(t(R.string.why_start_title)).setMessage(StatusDetails.latestStart(this))
            .setPositiveButton(t(R.string.close), null).show());
        addButton(reports, t(R.string.status_details_title), false, () -> new AlertDialog.Builder(this)
            .setTitle(t(R.string.status_details_title)).setMessage(StatusDetails.freshness(this))
            .setNeutralButton(t(R.string.status_details_refresh), (dialog, which) -> requestBattery(true))
            .setPositiveButton(t(R.string.close), null).show());
        var energySettings = card(sections[2], t(R.string.energy_capacity_title));
        addButton(energySettings, t(R.string.energy_capacity_edit), false, this::showEnergyCapacity);
        energySettings.addView(text(t(R.string.energy_capacity_help), 13, MUTED, false));
        var energyLog = card(sections[3], t(R.string.climate_consumption));
        addButton(energyLog, t(R.string.open_consumption_log), false, this::showEnergyLog);
        var autoBattery = heatingChoice(energyLog, t(R.string.update_battery_every_hour), BatterySampling.enabled(this));
        autoBattery.setOnCheckedChangeListener((view, checked) -> {
            prefs.edit().putBoolean(BatterySampling.ENABLED, checked).apply();
            BatterySampling.updateSchedule(this);
        });
        var backup = card(sections[2], t(R.string.backup_weekly_planning));
        backup.addView(text(t(R.string.audit_backup_scope),13,MUTED,false));
        addButton(backup, t(R.string.export_schedule), false, () -> openBackup(true));
        addButton(backup, t(R.string.reset_planning), false, () -> openBackup(false));

        LinearLayout planning = card(sections[1], null);
        var weekLabel = text(format(LocalDate.now().with(java.time.DayOfWeek.MONDAY).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), "d MMM")
            + " – " + format(LocalDate.now().with(java.time.DayOfWeek.SUNDAY).atStartOfDay(ZoneId.systemDefault()).toInstant().toEpochMilli(), "d MMM"), 14, MUTED, false);
        planning.addView(weekLabel);
        planning.addView(text(t(R.string.audit_weekly_help),12,MUTED,false));
        addDaySelector(planning);
        enabled = new Switch(this);
        enabled.setText(t(R.string.weekly_schedule_enabled));
        enabled.setPadding(dp(10), 0, dp(10), 0);
        enabled.setBackground(glassSurface(false, 12));
        styleSwitch(enabled);
        enabled.setMinHeight(dp(48));
        enabled.setChecked(prefs.getBoolean("enabled", false));
        planning.addView(enabled);
        enabled.setOnCheckedChangeListener((view, checked) -> {
            prefs.edit().putBoolean("enabled", checked).commit();
            Planner.schedule(this);
            refresh();
        });
        for (int day = 0; day < DAYS.length; day++) addDay(planning, day);
        var planningOptions = disclosure(planning, t(R.string.cockpit_planning_options));
        pauseButton = addButton(planningOptions, t(R.string.pause_weekly_planning), false, this::pausePlanning);
        addButton(planningOptions, t(R.string.next_seven_days), false, this::showAgenda);
        addButton(planningOptions, t(R.string.skip_next_departure), false, () -> {
            var upcoming = Planner.next(this);
            if (Planner.upcomingWeekly(prefs, upcoming, System.currentTimeMillis())) applyWeeklyChange(upcoming, 0);
            else nextStartOptions();
        });
        addButton(planningOptions, t(R.string.check_next_start), false, this::showPreflight);
        var learned = heatingChoice(planningOptions, t(R.string.readiness_latency_setting), prefs.getBoolean("learnStartLatency", true));
        learned.setOnCheckedChangeListener((view, checked) -> {
            prefs.edit().putBoolean("learnStartLatency", checked).apply(); Planner.schedule(this);
        });
        addButton(planningOptions, t(R.string.readiness_title), false, () -> new AlertDialog.Builder(this)
            .setTitle(t(R.string.readiness_title))
            .setMessage(DepartureReadiness.summary(this) + "\n\n" + DepartureReadiness.latencySummary(this))
            .setPositiveButton(t(R.string.close), null).show());

        LinearLayout notifications = card(sections[2], t(R.string.notifications));
        buildSettings(card(sections[2], "Kia Connect"), notifications);
        var connectionPanel=(View)settingsBodies.get("Kia Connect").getParent();
        sections[2].removeView(connectionPanel);sections[2].addView(connectionPanel,0);
        var energyPanel=(View)energySettings.getParent();sections[2].removeView(energyPanel);sections[2].addView(energyPanel);
        var backupPanel=(View)backup.getParent();sections[2].removeView(backupPanel);sections[2].addView(backupPanel);
        var languagePanel=(View) language.getParent(); sections[2].removeView(languagePanel); sections[2].addView(languagePanel);
        var support=card(sections[2],t(R.string.cockpit_support));
        addButton(support,t(R.string.support_updates),false,() -> SupportTools.checkForUpdates(this));
        addButton(support,t(R.string.overview_and_diagnosis)+"  ›",false,() -> showSection(3));

        LinearLayout log = card(sections[3], t(R.string.recent_notifications));
        historyScroll = new ListView(this);
        historyAdapter = new HistoryAdapter();
        historyScroll.setAdapter(historyAdapter);
        historyScroll.setOnItemClickListener((parent, row, position, id) -> {
            long session = historyAdapter.getItem(position).session();
            var item = historyAdapter.getItem(position);
            if (!item.header()) {
                if (!item.cause().isEmpty() && ("UNCONFIRMED".equals(item.outcome()) || "REFUSED".equals(item.outcome())))
                    showFailureActions(item.cause());
                return;
            }
            if (session <= 0) return;
            if (!expandedHistory.add(session)) expandedHistory.remove(session);
            shownHistory = null;
            refreshHistory();
        });
        historyScroll.setDivider(new ColorDrawable(0xff3d4340));
        historyScroll.setDividerHeight(dp(1));
        historyScroll.setSelector(new ColorDrawable(0x00000000));
        historyScroll.setScrollbarFadingEnabled(false);
        historyScroll.setOnTouchListener((view, event) -> {
            if (event.getActionMasked() == MotionEvent.ACTION_DOWN
                    && (view.canScrollVertically(1) || view.canScrollVertically(-1))) {
                view.getParent().requestDisallowInterceptTouchEvent(true);
            }
            return false;
        });
        log.addView(historyScroll, -1, dp(320));


        refreshWindows();
        selectedMode = state == null ? -1 : state.getInt("cockpitMode", -1);
        showSection(state == null ? 0 : state.getInt("section", 0));
        Planner.resumeClimateMonitoring(this, System.currentTimeMillis());
        Planner.schedule(this);
        if ((state == null || state.getBoolean("reopeningFromBackground")) && isLauncherIntent(getIntent())) {
            LaunchIntro.showIn(root);
        }
        if (state != null) pendingDiagnostic = state.getString("pendingDiagnostic");
        if (state == null) handleAction(getIntent());
    }

    @Override protected void onSaveInstanceState(Bundle state) {
        state.putInt("cockpitMode", selectedMode);
        state.putInt("section", section);
        state.putString("pendingDiagnostic", pendingDiagnostic);
        state.putBoolean("reopeningFromBackground", reopeningFromBackground);
        super.onSaveInstanceState(state);
    }

    private boolean stackControls() {
        var settings = getResources().getConfiguration();
        return settings.fontScale >= 1.35f || settings.screenWidthDp < 355;
    }

    private void buildDashboard(LinearLayout page) {
        var modes = new LinearLayout(this);
        modes.setGravity(Gravity.CENTER_VERTICAL);
        modes.setBackground(glassSurface(false, 16));
        modes.setPadding(dp(3), dp(3), dp(3), dp(3));
        page.addView(modes, -1, -2);
        modeManual = addButton(modes, t(R.string.cockpit_manual), true, () -> selectMode(0));
        modeOnce = addButton(modes, t(R.string.cockpit_once), false, () -> selectMode(1));
        modeWeek = addButton(modes, t(R.string.cockpit_weekly), false, () -> selectMode(2));
        for (int i = 0; i < modes.getChildCount(); i++) {
            var button = (Button) modes.getChildAt(i); button.setTextSize(12); button.setMinWidth(0); button.setMinimumWidth(0);
            button.setLayoutParams(new LinearLayout.LayoutParams(0, dp(48), 1));
        }
        var dashboard = column(); page.addView(dashboard, -1, -2);
        gauge = new CockpitGauge(this);
        dashboard.addView(gauge, new LinearLayout.LayoutParams(-1, -2));
        var center = column(); center.setGravity(Gravity.CENTER);
        int gaugeWidth = Math.min(getResources().getConfiguration().screenWidthDp - 32, 500);
        gauge.addView(center, new FrameLayout.LayoutParams(dp(gaugeWidth * 0.69f), -2, Gravity.CENTER));
        overall = text("", 18, INK, true); overall.setGravity(Gravity.CENTER);
        if (Build.VERSION.SDK_INT >= 28) overall.setAccessibilityHeading(true);
        decorate(overall, R.drawable.ic_ui_snow, ICE, 23); center.addView(overall, -1, -2);
        statusDetail = text("", 11, MUTED, false); statusDetail.setGravity(Gravity.CENTER); center.addView(statusDetail);
        clocks = column(); clocks.setGravity(Gravity.CENTER); center.addView(clocks, -1, -2);
        windowMetric = column(); windowMetric.setGravity(Gravity.CENTER); clocks.addView(windowMetric, -1, -2);
        windowClock = clockReadout(53); windowClock.setGravity(Gravity.CENTER);
        windowLabel = text("", 12, MUTED, false); windowLabel.setGravity(Gravity.CENTER);
        windowMetric.addView(windowClock, -1, -2); windowMetric.addView(windowLabel, -1, -2);
        clockDivider = new View(this); clockDivider.setBackgroundColor(0xff454c46);
        var line = new LinearLayout.LayoutParams(dp(140), dp(1)); line.topMargin=dp(8); line.bottomMargin=dp(6);
        clocks.addView(clockDivider, line);
        cycleMetric=column(); cycleMetric.setGravity(Gravity.CENTER); clocks.addView(cycleMetric,-1,-2);
        cycleLabel=text(t(R.string.cycle_remaining),12,MUTED,false); cycleLabel.setGravity(Gravity.CENTER);
        cycleClock=clockReadout(27); cycleClock.setTextColor(ACCENT); cycleClock.setGravity(Gravity.CENTER);
        cycleMetric.addView(cycleLabel); cycleMetric.addView(cycleClock);
        gaugeCount=text("",10,MUTED,false); gaugeCount.setGravity(Gravity.CENTER); center.addView(gaugeCount,-1,-2);
        gaugeHint=text("",35,INK,true); gaugeHint.setGravity(Gravity.CENTER); center.addView(gaugeHint,-1,-2);

        timeline=new ClimateTimeline(this); dashboard.addView(timeline,-1,dp(45));
        var measurements = new LinearLayout(this); measurements.setGravity(Gravity.CENTER_VERTICAL);
        var measureSize = new LinearLayout.LayoutParams(-1,-2); measureSize.topMargin=dp(7); measureSize.bottomMargin=dp(7);
        dashboard.addView(measurements,measureSize);
        var outdoor = addMetric(measurements,1); outsideTemperature=text("",12,INK,false); outdoor.addView(outsideTemperature);
        var target = addMetric(measurements,1); targetTemperature=text("",13,INK,false); target.addView(targetTemperature);
        var energy=addMetric(measurements,1); batteryTile=energy;
        energy.setFocusable(true); energy.setOnClickListener(v -> requestBattery(true));
        battery=clockReadout(23); decorate(battery,R.drawable.ic_ui_battery,ACCENT,20); energy.addView(battery);
        batteryMeasured=text("",10,MUTED,false); energy.addView(batteryMeasured);
        divider(dashboard);
        effectiveProfile=text("",12,MUTED,false);
        effectiveProfile.setPadding(dp(4),dp(6),dp(4),dp(6));
        effectiveProfile.setMinHeight(dp(48));effectiveProfile.setFocusable(true);
        effectiveProfile.setOnClickListener(v -> new AlertDialog.Builder(this).setTitle(t(R.string.climate_profile))
            .setMessage(climateSummary(Planner.climateOptions(prefs,null,ZoneId.systemDefault()))+"\n\n"+t(R.string.audit_ready_checks)+"\n"+t(R.string.audit_rules_help))
            .setPositiveButton(t(R.string.close),null).show());
        dashboard.addView(effectiveProfile);
        refreshNotice=text("",12,MUTED,false);
        refreshNotice.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        refreshNotice.setVisibility(View.GONE); dashboard.addView(refreshNotice);
        manualButton=addButton(dashboard,t(R.string.start_manually),true,this::manual);
        var actions=new LinearLayout(this); actions.setGravity(Gravity.CENTER_VERTICAL); dashboard.addView(actions,-1,-2);
        stopButton=addButton(actions,t(R.string.stop),true,() -> authenticate(t(R.string.stop_climate),() -> {
            if(Planner.cancelRunning(this)) KiaStartService.enqueueStop(this); refresh();
        }));
        styleButton(stopButton,CORAL,12); decorate(stopButton,R.drawable.ic_ui_stop,INK,22);
        stopButton.setTextSize(17); stopButton.setTypeface(Typeface.DEFAULT,Typeface.BOLD);
        stopButton.setLayoutParams(new LinearLayout.LayoutParams(0,dp(56),1.25f));
        extensionRow=new LinearLayout(this); extensionRow.setGravity(Gravity.CENTER_VERTICAL);
        actions.addView(extensionRow,new LinearLayout.LayoutParams(0,-2,2));
        for(int minutes : new int[]{15,30,45}) {
            var extend=addButton(extensionRow,"+"+minutes,false,() -> authenticate(t(R.string.extend_period),() -> {
                if(!Planner.extend(this,minutes)) Toast.makeText(this,t(R.string.this_time_period_is_no_longer),Toast.LENGTH_SHORT).show();
                refresh();
            }));
            extend.setMinWidth(0);extend.setMinimumWidth(0);extend.setTextSize(15);
            extend.setContentDescription(t(R.string.extend_period)+" "+minutes+" min");
            var size=new LinearLayout.LayoutParams(0,dp(52),1);size.setMarginStart(dp(4));extend.setLayoutParams(size);
            if(minutes==15) extendAction=extend;
        }
        onceButton=addButton(dashboard,t(R.string.plan_once),false,this::planOnce);
        decorate(onceButton,R.drawable.ic_ui_calendar,INK,20);
        repeatAction=addButton(dashboard,t(R.string.repeat_previous_start),false,() -> manual(true,false));
        weeklyAction=addButton(dashboard,t(R.string.cockpit_open_planning),true,() -> showSection(1));
        decorate(weeklyAction,R.drawable.ic_ui_calendar,0xff121810,20);
        liveStep=text("",12,MUTED,false); dashboard.addView(liveStep);
        cooldown=text("",12,MUTED,false);dashboard.addView(cooldown);

        nextPreviewCard=card(page,null);
        nextPreviewCard.setPadding(dp(12),dp(10),dp(12),dp(10));
        nextPreviewCard.setBackground(glassSurface(false,16));
        var nextRow=editorRow(nextPreviewCard);
        var nextDetails=addMetric(nextRow,1); nextView=clockReadout(22);nextDetails.addView(nextView);
        nextDay=text("",12,MUTED,false);nextDetails.addView(nextDay);
        changeNext=addButton(nextRow,t(R.string.change),false,this::nextStartOptions);
        changeNext.setLayoutParams(new LinearLayout.LayoutParams(-2,-2));
        nextPreview=text("",12,MUTED,false);nextPreview.setPadding(0,dp(8),0,dp(5));nextPreviewCard.addView(nextPreview);
        var nextActions=editorRow(nextPreviewCard);
        preflightAction=addButton(nextActions,t(R.string.check_next_start),false,this::showPreflight);
        preflightAction.setTextSize(12);preflightAction.setLayoutParams(new LinearLayout.LayoutParams(0,-2,1));
        skipNext=addButton(nextActions,t(R.string.cockpit_skip_next),false,() -> {
            var upcoming=displayedNext;
            if(Planner.upcomingWeekly(prefs,upcoming,System.currentTimeMillis())) applyWeeklyChange(upcoming,0);
            else if(upcoming!=null && upcoming.session()>System.currentTimeMillis()
                    && upcoming.session()==prefs.getLong("onceStart",0)) {
                long expectedStart=upcoming.session();
                new AlertDialog.Builder(this).setTitle(t(R.string.clear_schedule))
                    .setMessage(format(expectedStart,"EEE d MMM · HH:mm"))
                    .setNegativeButton(t(R.string.cancel),null)
                    .setPositiveButton(t(R.string.clear_schedule),(dialog,which) -> {
                        if(expectedStart>System.currentTimeMillis() && expectedStart==prefs.getLong("onceStart",0)) Planner.cancelOnce(this);
                        refresh();
                    }).show();
            }
        });
        skipNext.setTextSize(12);
        var skipSize=new LinearLayout.LayoutParams(0,-2,1);skipSize.setMarginStart(dp(8));
        skipNext.setLayoutParams(skipSize);
        var recent=card(page,null);
        var recentHeading=addButton(recent,t(R.string.cockpit_latest_activity)+"  ›",false,() -> showSection(3));
        recentHeading.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        recentHeading.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22d5fa38),null,null));
        decorate(recentHeading,R.drawable.ic_ui_bell,ACCENT,18);
        latestActivity=text("",12,MUTED,false);latestActivity.setMaxLines(3);
        latestActivity.setEllipsize(android.text.TextUtils.TruncateAt.END);
        latestActivity.setPadding(dp(12),0,dp(12),dp(8));recent.addView(latestActivity);
        latestActivity.setOnClickListener(v -> showSection(3));
        undoBar=card(page,null);adjustmentMessage=text("",14,INK,true);
        adjustmentMessage.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        undoBar.addView(adjustmentMessage);addButton(undoBar,t(R.string.undo),false,this::undoWeeklyChange);
    }

    private LinearLayout summaryTile(LinearLayout card, String label, int resource, int tint) {
        var row = editorRow(card);
        var icon = new ImageView(this);
        icon.setImageResource(resource);
        icon.setImageTintList(ColorStateList.valueOf(tint));
        icon.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        int iconSize = stackControls() ? 29 : 34;
        var size = new LinearLayout.LayoutParams(dp(iconSize), dp(iconSize));
        size.setMarginEnd(dp(8));
        row.addView(icon, size);
        var details = column();
        details.addView(text(label, 15, INK, false));
        row.addView(details, new LinearLayout.LayoutParams(0, -2, 1));
        return details;
    }

    private LinearLayout addMetric(LinearLayout row, int weight) {
        var panel = column();
        boolean vertical = row.getOrientation() == LinearLayout.VERTICAL;
        var size = vertical ? new LinearLayout.LayoutParams(-1, -2) : new LinearLayout.LayoutParams(0, -2, weight);
        if (!vertical && row.getChildCount() > 0) size.setMarginStart(dp(8));
        row.addView(panel, size);
        return panel;
    }

    private TextView clockReadout(int size) {
        var readout = text("", size, INK, true);
        readout.setTypeface(Typeface.create("sans-serif-black", Typeface.NORMAL));
        readout.setFontFeatureSettings("tnum");
        readout.setIncludeFontPadding(false);
        return readout;
    }

    private void arrangeActions(LinearLayout actions) {
        if (actions.getOrientation() == LinearLayout.VERTICAL) return;
        for (int index = 0; index < actions.getChildCount(); index++) {
            var size = new LinearLayout.LayoutParams(0, -2, 1);
            if (index > 0) size.setMarginStart(dp(5));
            actions.getChildAt(index).setLayoutParams(size);
        }
    }

    private void addNavigation(LinearLayout ignored) {
        navigation = new LinearLayout(this);
        navigation.setGravity(Gravity.CENTER);
        navigation.setPadding(dp(8), dp(6), dp(8), navInset + dp(4));
        navigation.setBackgroundColor(0xff141719);
        int[] targets = {0, 1, 3, 2};
        int[] icons = {R.drawable.ic_ui_car, R.drawable.ic_ui_calendar, R.drawable.ic_ui_insights, R.drawable.ic_ui_list};
        String[] labels = {t(R.string.cockpit_climate), t(R.string.cockpit_planning), t(R.string.cockpit_insight), t(R.string.cockpit_more)};
        for (int index = 0; index < targets.length; index++) {
            int target = targets[index];
            Button tab = new Button(this);
            tab.setText(labels[index]); tab.setAllCaps(false); tab.setTextSize(12);
            tab.setMinWidth(0); tab.setMinimumWidth(0); tab.setMinHeight(dp(58));
            tab.setPadding(dp(2), dp(4), dp(2), dp(3));
            tab.setGravity(Gravity.CENTER);
            var icon = getDrawable(icons[index]).mutate(); icon.setTint(INK); icon.setBounds(0,0,dp(22),dp(22));
            tab.setCompoundDrawables(null, icon, null, null);
            tab.setCompoundDrawablePadding(dp(5));
            tab.setOnClickListener(view -> showSection(target));
            navigation.addView(tab, new LinearLayout.LayoutParams(0, -2, 1));
            tabs[target] = tab;
        }
        root.addView(navigation, new FrameLayout.LayoutParams(-1, -2, Gravity.BOTTOM));
    }

    private void showSection(int selected) {
        section = Math.max(0, Math.min(3, selected));
        if(section == 3 && reportSummary != null) EnergyReport.refreshOverview(this, reportSummary);
        String[] headings = {"Climate Planner", t(R.string.weekly_schedule), t(R.string.settings), t(R.string.cockpit_insight)};
        screenTitle.setText(headings[section]);
        screenDate.setVisibility(section == 0 ? View.VISIBLE : View.GONE);
        for (int index = 0; index < sections.length; index++) {
            boolean active = index == section;
            sections[index].setVisibility(active ? View.VISIBLE : View.GONE);
            tabs[index].setSelected(active);
            tabs[index].setTextColor(active ? ACCENT : INK);
            tabs[index].setBackground(new RippleDrawable(ColorStateList.valueOf(0x33d5fa38), new ColorDrawable(0x00101315), null));
            for (var icon : tabs[index].getCompoundDrawables()) if (icon != null) icon.setTint(active ? ACCENT : INK);
        }
        swipe.setEnabled(section == 0);
        scroll.scrollTo(0, 0);
        presentationDirty = true;
        if (section == 1) refreshWindows();
        if (accountState != null && historyAdapter != null) refresh();
    }

    private static boolean isLauncherIntent(Intent opening) {
        return Intent.ACTION_MAIN.equals(opening.getAction()) && opening.hasCategory(Intent.CATEGORY_LAUNCHER);
    }

    @Override protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        reopeningFromBackground = false;
        if (!handleAction(intent) && isLauncherIntent(intent)) LaunchIntro.showIn(root);
    }

    private boolean handleAction(Intent intent) {
        String action = intent.getAction();
        if (MANUAL_SHORTCUT.equals(action)) {
            openManualShortcut();
        } else if (OPEN_RETRY.equals(action)) {
            showSection(0);
            handler.post(() -> manual(false, true));
        } else if (OPEN_RECOVERY.equals(action)) {
            handler.post(this::recoverFailure);
        } else if (OPEN_DASHBOARD.equals(action)) {
            showSection(0);
        } else {
            return false;
        }
        LaunchIntro.removeFrom(root);
        return true;
    }

    private void openManualShortcut() {
        showSection(0);
        LaunchIntro.removeFrom(root);
        handler.post(this::manual);
    }

    @Override protected void onUserLeaveHint() {
        super.onUserLeaveHint();
        reopeningFromBackground = true;
    }

    @Override protected void onRestart() {
        super.onRestart();
        if (reopeningFromBackground) LaunchIntro.showIn(root);
        reopeningFromBackground = false;
    }

    @Override protected void onStop() {
        if (pendingGpsDialog != null) pendingGpsDialog.dismiss();
        LaunchIntro.removeFrom(root);
        super.onStop();
    }

    @Override protected void onResume() {
        super.onResume();
        BatterySampling.updateSchedule(this);
        reopeningFromBackground = false;
        handler.removeCallbacks(tick);
        prefs.registerOnSharedPreferenceChangeListener(presentationListener);
        presentationDirty = true;
        tick.run();
        requestBattery(false);
    }

    @Override protected void onPause() {
        prefs.unregisterOnSharedPreferenceChangeListener(presentationListener);
        handler.removeCallbacks(tick);
        super.onPause();
    }

    private void addDaySelector(LinearLayout parent) {
        var row = new LinearLayout(this);
        var size = new LinearLayout.LayoutParams(-1, -2); size.topMargin=dp(12);size.bottomMargin=dp(12);parent.addView(row,size);
        var monday=LocalDate.now().with(java.time.DayOfWeek.MONDAY);
        for(int day=0;day<7;day++) {
            int selected=day;
            var date=monday.plusDays(day);
            var button=addButton(row,date.format(DateTimeFormatter.ofPattern("EE",AppLanguage.locale()))+"\n"+date.getDayOfMonth(),false,() -> {
                selectedDay=selected;refreshWindows();
            });
            button.setMinWidth(0);button.setMinimumWidth(0);button.setTextSize(12);button.setPadding(0,0,0,0);
            button.setContentDescription(date.format(DateTimeFormatter.ofPattern("EEEE d MMMM",AppLanguage.locale())));
            var item=new LinearLayout.LayoutParams(0,dp(66),1);if(day>0)item.setMarginStart(dp(3));button.setLayoutParams(item);
            daySelectors[day]=button;
        }
    }

    private void deleteWindow(int day,int index) {
        new AlertDialog.Builder(this).setTitle(t(R.string.delete_time_slot))
            .setMessage(DAYS[day]+" · "+clock(readSlot(day,index).start()))
            .setNegativeButton(t(R.string.cancel),null)
            .setPositiveButton(t(R.string.clear),(dialog,which) -> {
                if(saveWindow(day,index,new SlotPlan(index==0 ? 17*60+30 : 19*60,0,false,Planner.DEFAULT_HEAT)))
                    Toast.makeText(this,t(R.string.time_slot_deleted),Toast.LENGTH_SHORT).show();
            }).show();
    }

    private void addDay(LinearLayout parent, int day) {
        LinearLayout card = card(parent, null);
        dayCards[day] = card;
        card.setPadding(dp(8), dp(4), dp(8), dp(5));
        ((LinearLayout.LayoutParams) card.getLayoutParams()).topMargin = dp(7);
        LinearLayout pane = column();
        dayPanes[day] = pane;
        pane.setVisibility(View.VISIBLE);
        card.setVisibility(day == selectedDay ? View.VISIBLE : View.GONE);

        LinearLayout heading = editorRow(card);
        Button header = editorButton(heading, "", () -> {
            selectedDay = day;
            refreshWindows();
        });
        header.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33d5fa38), null, null));
        header.setPadding(dp(4), 0, dp(4), 0);
        header.setTextSize(17);
        dayHeaders[day] = header;
        daySwitches[day] = editorSwitch(heading, DAYS[day] + t(R.string.active));
        var chevron = text("", 20, ACCENT, true);
        chevron.setGravity(Gravity.CENTER);
        chevron.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        heading.addView(chevron, dp(1), dp(1));
        chevron.setVisibility(View.GONE);
        dayChevrons[day] = chevron;
        daySwitches[day].setOnCheckedChangeListener((view, checked) -> {
            if (updatingWeek) return;
            DayPlan[] week = readWeek();
            week[day] = new DayPlan(checked, week[day].slots());
            applyWeek(week, 1 << day);
        });
        card.addView(pane);

        for (int index = 0; index < 2; index++) {
            int slot = index;
            LinearLayout row = editorRow(pane);
            slotRows[day][slot] = row;
            row.setPadding(0,dp(7),0,dp(7));
            windowButtons[day][slot] = editorButton(row, "",
                () -> editWindow(day, slot, readSlot(day, slot).enabled()));
            windowButtons[day][slot].setTextSize(14);
            windowButtons[day][slot].setMinHeight(dp(72));
            windowButtons[day][slot].setPadding(dp(9),dp(8),dp(9),dp(8));
            windowButtons[day][slot].setBackground(new RippleDrawable(ColorStateList.valueOf(0x22d5fa38), null, null));
            windowSwitches[day][slot] = editorSwitch(row, DAYS[day] + t(R.string.period) + (slot + 1) + t(R.string.active));
            windowSwitches[day][slot].setOnCheckedChangeListener((view, checked) -> {
                if (updatingWeek) return;
                SlotPlan current = readSlot(day, slot);
                if (checked && current.duration() == 0) {
                    refreshWindows();
                    editWindow(day, slot, true);
                    return;
                }
                saveWindow(day, slot, new SlotPlan(current.start(), current.duration(), checked, current.heating(),
                    current.ready(), current.profile(), current.homeOnly()));
            });
            var delete=new Button(this);delete.setText("");delete.setMinWidth(0);delete.setMinimumWidth(0);
            delete.setContentDescription(t(R.string.delete_time_slot)+" "+(slot+1));
            var trash=getDrawable(R.drawable.ic_ui_delete).mutate();trash.setTint(INK);trash.setBounds(0,0,dp(21),dp(21));
            delete.setCompoundDrawables(null,trash,null,null);delete.setPadding(0,dp(12),0,0);
            delete.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33d5fa38),null,null));
            delete.setOnClickListener(v -> deleteWindow(day,slot));row.addView(delete,dp(48),dp(48));
            divider(pane);
        }
        addSlotButtons[day]=addButton(pane,"+  "+t(R.string.cockpit_add_slot),false,() -> {
            int slot=readSlot(day,0).duration()==0 ? 0 : 1;editWindow(day,slot,true);
        });
        addSlotButtons[day].setTextColor(ACCENT);
        divider(pane);
        var copy = addButton(pane, t(R.string.copy_day)+"  ›", false, () -> copyDay(day));
        copy.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22d5fa38),null,null));
        copy.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        decorate(copy, R.drawable.ic_ui_copy, INK, 18);
    }

    private LinearLayout editorRow(LinearLayout parent) {
        LinearLayout row = new LinearLayout(this);
        row.setGravity(Gravity.CENTER_VERTICAL);
        parent.addView(row, -1, -2);
        return row;
    }

    private Button editorButton(LinearLayout row, String label, Runnable action) {
        Button button = addButton(row, label, false, action);
        button.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        button.setTextSize(16);
        styleButton(button, 0, 10);
        button.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
        return button;
    }

    private Switch editorSwitch(LinearLayout row, String description) {
        Switch toggle = new Switch(this);
        toggle.setContentDescription(description);
        styleSwitch(toggle);
        toggle.setMinWidth(dp(48));
        toggle.setMinHeight(dp(48));
        LinearLayout.LayoutParams params = new LinearLayout.LayoutParams(-2, -2);
        params.setMarginStart(dp(10));
        row.addView(toggle, params);
        return toggle;
    }

    private void refreshWindows() {
        updatingWeek = true;
        try {
            for (int day = 0; day < DAYS.length; day++) {
                boolean active = Planner.dayEnabled(prefs, day);
                dayCards[day].setVisibility(day==selectedDay ? View.VISIBLE : View.GONE);
                if(daySelectors[day]!=null) {styleButton(daySelectors[day],day==selectedDay,0); daySelectors[day].setSelected(day==selectedDay);}
                boolean hasEmptySlot = readSlot(day,0).duration()==0 || readSlot(day,1).duration()==0;
                addSlotButtons[day].setEnabled(hasEmptySlot);
                addSlotButtons[day].setText(hasEmptySlot ? "+  " + t(R.string.cockpit_add_slot) : t(R.string.cockpit_slots_full));
                daySwitches[day].setChecked(active);
                var times = new ArrayList<String>();
                for (int index = 0; index < 2; index++) {
                    SlotPlan slot = readSlot(day, index);
                    slotRows[day][index].setVisibility(slot.duration()==0 ? View.GONE : View.VISIBLE);
                    if (slot.enabled() && slot.duration() > 0) {
                        times.add((slot.ready() ? t(R.string.ready_by) : "") + clock(slot.start()));
                    }
                    windowSwitches[day][index].setChecked(slot.enabled());
                    String range = slot.duration() == 0 ? t(R.string.not_set)
                        : slot.ready() ? t(R.string.ready_by) + clock(slot.start())
                        : clock(slot.start()) + " – " + endTime(slot.start(), slot.duration());
                    String heat = "\n" + compactClimateSummary(Planner.resolveClimateOptions(prefs, nextWeeklyTime(day, slot.start(), slot.duration(), slot.ready()),
                        slot.profile(), slot.heating(), ZoneId.systemDefault()));
                    if (slot.homeOnly()) heat += t(R.string.home_alone);
                    Button button = windowButtons[day][index];
                    set(button, (slot.duration() == 0 ? t(R.string.time_slot) + (index + 1) + t(R.string.add) : range + "  ›") + heat);
                    button.setContentDescription(t(R.string.time_slot) + (index + 1) + ", " + range + heat);
                    button.setCompoundDrawablesRelativeWithIntrinsicBounds(
                        active && prefs.getBoolean("enabled",false) && prefs.getLong(WeeklyAdjustment.PAUSE,0)<=System.currentTimeMillis() && slot.enabled() ? slotAccent : null, null, null, null);
                    button.setCompoundDrawablePadding(dp(8));
                }
                boolean expanded = dayPanes[day].getVisibility() == View.VISIBLE;
                String status = !active ? t(R.string.not_active) : times.isEmpty() ? t(R.string.no_active_time_slots)
                    : expanded ? times.size() + (times.size() == 1 ? t(R.string.active_period) : t(R.string.active_time_slots))
                    : String.join(" · ", times);
                if (active && !times.isEmpty() && (!prefs.getBoolean("enabled",false)
                        || prefs.getLong(WeeklyAdjustment.PAUSE,0)>System.currentTimeMillis()))
                    status = times.size()+" · "+t(R.string.audit_paused_slots);
                boolean pausedConfigured=active && !times.isEmpty() && (!prefs.getBoolean("enabled",false)
                    || prefs.getLong(WeeklyAdjustment.PAUSE,0)>System.currentTimeMillis());
                if (pausedConfigured && day!=selectedDay) stylePausedDay(daySelectors[day]);
                if(Build.VERSION.SDK_INT>=30) daySelectors[day].setStateDescription(pausedConfigured
                    ?t(R.string.audit_paused_slots):active && !times.isEmpty()?t(R.string.audit_configured):t(R.string.not_active));
                var date=LocalDate.now().with(java.time.DayOfWeek.MONDAY).plusDays(day);
                set(daySelectors[day],date.format(DateTimeFormatter.ofPattern("EE",AppLanguage.locale()))+"\n"
                    +date.getDayOfMonth()+(!times.isEmpty()?" ·":""));
                daySelectors[day].setContentDescription(DAYS[day]+", "+times.size()+" · "+t(R.string.audit_configured));
                String dayTitle = DAYS[day];
                set(dayChevrons[day], expanded ? "⌃" : "⌄");
                dayCards[day].setBackgroundColor(0x00000000);
                dayHeaders[day].setCompoundDrawablesRelativeWithIntrinsicBounds(
                    expanded && active && prefs.getBoolean("enabled",false) && prefs.getLong(WeeklyAdjustment.PAUSE,0)<=System.currentTimeMillis() ? slotAccent : null, null, null, null);
                dayHeaders[day].setCompoundDrawablePadding(dp(6));
                var label = new android.text.SpannableString(dayTitle + "\n" + status);
                label.setSpan(new android.text.style.StyleSpan(Typeface.BOLD), 0, dayTitle.length(), 0);
                label.setSpan(new android.text.style.ForegroundColorSpan(MUTED), dayTitle.length() + 1, label.length(), 0);
                dayHeaders[day].setText(label);
                dayHeaders[day].setContentDescription(DAYS[day] + ", " + status);
                if (Build.VERSION.SDK_INT >= 30) {
                    dayHeaders[day].setStateDescription(expanded ? t(R.string.expanded) : t(R.string.collapsed));
                }
            }
        } finally {
            updatingWeek = false;
        }
    }

    private void stylePausedDay(Button button) {
        var halo=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0x32d5fa38,0x0dd5fa38});
        halo.setCornerRadius(dp(18));
        var rim=new GradientDrawable();rim.setColor(0x243b4d18);rim.setCornerRadius(dp(16));
        rim.setStroke(dp(1),0x6ad5fa38);
        var face=new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM,new int[]{0xff242e1a,0xff171d16});
        face.setCornerRadius(dp(14));
        var layers=new LayerDrawable(new android.graphics.drawable.Drawable[]{halo,rim,face});
        layers.setLayerInset(1,dp(2),dp(2),dp(2),dp(2));
        layers.setLayerInset(2,dp(4),dp(4),dp(4),dp(4));
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33d5fa38),layers,null));
        button.setTextColor(0xffdce9b9);
    }

    private void copyDay(int source) {
        String[] labels = new String[DAYS.length - 1];
        int[] days = new int[labels.length];
        boolean[] selected = new boolean[labels.length];
        int index = 0;
        for (int day = 0; day < DAYS.length; day++) {
            if (day == source) continue;
            labels[index] = DAYS[day] + (readSlot(day, 0).duration() > 0 || readSlot(day, 1).duration() > 0
                ? t(R.string.replaces_existing_time_slots) : "");
            days[index++] = day;
        }
        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(DAYS[source] + t(R.string.copy_to))
            .setMultiChoiceItems(labels, selected, (window, position, checked) -> {
                selected[position] = checked;
                setCopyEnabled(((AlertDialog) window).getButton(AlertDialog.BUTTON_POSITIVE), hasSelection(selected));
            })
            .setNegativeButton(t(R.string.cancel), null)
            .setPositiveButton(t(R.string.replace_time_slots), null).create();
        dialog.setOnShowListener(ignored -> {
            Button confirm = styleDialogAction(dialog);
            setCopyEnabled(confirm, false);
            confirm.setOnClickListener(view -> {
                int targets = 0;
                for (int position = 0; position < days.length; position++) {
                    if (selected[position]) targets |= 1 << days[position];
                }
                if (saveDayCopy(source, targets)) {
                    dialog.dismiss();
                    Toast.makeText(this, t(R.string.time_slots_copied), Toast.LENGTH_SHORT).show();
                }
            });
        });
        dialog.show();
    }

    private static void setCopyEnabled(Button button, boolean enabled) {
        button.setEnabled(enabled);
        button.setAlpha(enabled ? 1f : 0.48f);
    }

    private static boolean hasSelection(boolean[] selected) {
        for (boolean choice : selected) {
            if (choice) return true;
        }
        return false;
    }

    private Button styleDialogAction(AlertDialog dialog) {
        dialog.getButton(AlertDialog.BUTTON_NEGATIVE).setAllCaps(false);
        Button action = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
        action.setAllCaps(false);
        action.setMinHeight(dp(48));
        styleButton(action, true, 12);
        return action;
    }

    private boolean saveDayCopy(int source, int targets) {
        DayPlan[] week = readWeek();
        for (int day = 0; day < DAYS.length; day++) {
            if ((targets & (1 << day)) == 0) continue;
            boolean active = prefs.contains("dayEnabled" + day) ? week[day].enabled() : week[source].enabled();
            week[day] = new DayPlan(active, week[source].slots().clone());
        }
        return applyWeek(week, targets);
    }

    private void editWindow(int day, int index, boolean enabled) {
        SlotPlan current = readSlot(day, index);
        LinearLayout form = column();
        form.setPadding(dp(20), dp(4), dp(20), dp(12));
        Switch ready = heatingChoice(form, t(R.string.ready_at_the_chosen_time), current.ready());
        LinearLayout controls = editorRow(form);
        NumberPicker hour = timePicker(t(R.string.hour), 23, current.start() / 60);
        NumberPicker minute = timePicker(t(R.string.start_minute), 59, current.start() % 60);
        NumberPicker duration = durationPicker(current.duration(), true);
        duration.setContentDescription(t(R.string.duration_in_minutes));
        addPicker(controls, t(R.string.hour), hour);
        addPicker(controls, t(R.string.minute), minute);
        final Runnable[] updateProfile = {() -> {}};

        TextView summary = text("", 17, INK, true);
        summary.setPadding(0, dp(4), 0, 0);
        form.addView(summary);
        Runnable showEnd = () -> {
            int start = hour.getValue() * 60 + minute.getValue();
            int minutes = pickedDuration(duration);
            int begin = start - (ready.isChecked() ? minutes : 0);
            set(summary, t(R.string.start_at) + clock(Math.floorMod(begin, 1440))
                + (begin < 0 ? t(R.string.previous_day) : "") + " · " + cycleLabel(minutes)
                + t(R.string.end) + endTime(begin, minutes));
            updateProfile[0].run();
        };
        ready.setOnCheckedChangeListener((view, selected) -> showEnd.run());
        hour.setOnValueChangedListener((picker, oldValue, newValue) -> showEnd.run());
        minute.setOnValueChangedListener((picker, oldValue, newValue) -> showEnd.run());
        quickDuration(form, duration, showEnd);
        form.addView(text(t(R.string.audit_ready_help),12,MUTED,false));
        showEnd.run();

        var profile = profilePicker(form, current.profile());
        var home = heatingChoice(form, t(R.string.only_start_when_the_car_is), current.homeOnly());
        if (!prefs.contains("homeLat")) form.addView(text(t(R.string.first_set_the_home_location_under), 13, MUTED, false));
        Switch useCustomHeat = heatingChoice(form, t(R.string.own_heating_options),
            current.heating() != Planner.DEFAULT_HEAT);
        TextView heatHint = text("", 13, MUTED, false);
        form.addView(heatHint);
        LinearLayout choices = column();
        form.addView(choices);
        int savedHeat = current.heating() == Planner.DEFAULT_HEAT
            ? Planner.climateOptions(prefs, null, ZoneId.systemDefault()).heat() : current.heating();
        Switch wheel = heatingChoice(choices, t(R.string.steering_wheel_heating), (savedHeat & Planner.HEAT_WHEEL) != 0);
        Switch mirrors = heatingChoice(choices, t(R.string.mirror_and_rear_window_heating), (savedHeat & Planner.HEAT_MIRRORS) != 0);
        choices.addView(text(t(R.string.windshield_defrost), 14, MUTED, false));
        var windshield = windshieldChoices(choices, savedHeat);
        choices.addView(text(t(R.string.slim_uses_the_limit_from_standard), 13, MUTED, false));
        Runnable showHeat = () -> {
            boolean usesProfile = profile.getSelectedItemPosition() > 0;
            boolean custom = !usesProfile && useCustomHeat.isChecked();
            useCustomHeat.setVisibility(usesProfile ? View.GONE : View.VISIBLE);
            choices.setVisibility(custom ? View.VISIBLE : View.GONE);
            int selectedHeat=custom ? (wheel.isChecked()?Planner.HEAT_WHEEL:0)
                | (mirrors.isChecked()?Planner.HEAT_MIRRORS:0)
                | ClimateProfiles.windshieldFlag(selectedWindshield(windshield)) : Planner.DEFAULT_HEAT;
            set(heatHint,climateSummary(Planner.resolveClimateOptions(prefs,
                nextWeeklyTime(day,hour.getValue()*60+minute.getValue(),pickedDuration(duration),ready.isChecked()),
                profile.getSelectedItemPosition()-1,selectedHeat,ZoneId.systemDefault())));
            heatHint.setVisibility(View.VISIBLE);
        };
        updateProfile[0]=showHeat;
        wheel.setOnCheckedChangeListener((v,c)->showHeat.run());
        mirrors.setOnCheckedChangeListener((v,c)->showHeat.run());
        windshield.setOnCheckedChangeListener((v,c)->showHeat.run());
        onSelect(profile, showHeat);
        showHeat.run();
        useCustomHeat.setOnCheckedChangeListener((view, checked) -> showHeat.run());
        TextView error = text("", 14, 0xffffc6be, true);
        error.setPadding(0, dp(8), 0, 0);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        error.setVisibility(View.GONE);
        form.addView(error);
        ScrollView formScroll = new ScrollView(this);
        formScroll.addView(form);

        AlertDialog dialog = new AlertDialog.Builder(this)
            .setTitle(DAYS[day] + t(R.string.period_2) + (index + 1)).setView(formScroll)
            .setNegativeButton(t(R.string.cancel), null)
            .setPositiveButton(t(R.string.save), null).create();
        if (current.duration() > 0) {
            Button clear = addButton(form, t(R.string.clear_time_slot), false, () -> new AlertDialog.Builder(this)
                .setTitle(t(R.string.delete_time_slot))
                .setMessage(DAYS[day] + t(R.string.period_2) + (index + 1)
                    + t(R.string.the_saved_time_and_heating_options))
                .setNegativeButton(t(R.string.cancel), null)
                .setPositiveButton(t(R.string.clear), (confirmation, choice) -> {
                    int defaultStart = index == 0 ? 17 * 60 + 30 : 19 * 60;
                    if (saveWindow(day, index, new SlotPlan(defaultStart, 0, false, Planner.DEFAULT_HEAT), error)) {
                        dialog.dismiss();
                        Toast.makeText(this, t(R.string.time_slot_deleted), Toast.LENGTH_SHORT).show();
                    }
                }).show());
            clear.setTextColor(CORAL);
        }
        dialog.setOnShowListener(ignored -> styleDialogAction(dialog).setOnClickListener(view -> {
            hour.clearFocus();
            minute.clearFocus();
            duration.clearFocus();
            int start = hour.getValue() * 60 + minute.getValue();
            int heating = useCustomHeat.isChecked()
                ? (wheel.isChecked() ? Planner.HEAT_WHEEL : 0)
                    | (mirrors.isChecked() ? Planner.HEAT_MIRRORS : 0)
                    | ClimateProfiles.windshieldFlag(selectedWindshield(windshield))
                : Planner.DEFAULT_HEAT;
            if (saveWindow(day, index, new SlotPlan(start, pickedDuration(duration),
                    enabled || current.duration() == 0, heating, ready.isChecked(),
                    profile.getSelectedItemPosition() - 1, home.isChecked()), error)) {
                dialog.dismiss();
                Toast.makeText(this, t(R.string.time_slot_saved), Toast.LENGTH_SHORT).show();
            } else {
                error.post(() -> formScroll.smoothScrollTo(0, error.getBottom()));
            }
        }));
        dialog.show();
    }

    private NumberPicker timePicker(String description, int max, int value) {
        NumberPicker picker = new NumberPicker(this);
        picker.setContentDescription(description);
        picker.setMinValue(0);
        picker.setMaxValue(max);
        picker.setFormatter(number -> String.format(AppLanguage.locale(), "%02d", number));
        picker.setValue(value);
        return picker;
    }

    private void addPicker(LinearLayout row, String label, NumberPicker picker) {
        LinearLayout container = column();
        container.setGravity(Gravity.CENTER_HORIZONTAL);
        TextView heading = text(label, 14, MUTED, false);
        heading.setGravity(Gravity.CENTER);
        container.addView(heading, -1, -2);
        container.addView(picker, -2, -2);
        row.addView(container, new LinearLayout.LayoutParams(0, -2, 1));
    }

    private static String endTime(int start, int minutes) {
        int end = start + minutes;
        return clock(end % 1440) + (end >= 1440 ? t(R.string.text_1_day) : "");
    }

    private boolean saveWindow(int day, int index, SlotPlan slot) {
        return saveWindow(day, index, slot, null);
    }

    private boolean saveWindow(int day, int index, SlotPlan slot, TextView error) {
        DayPlan[] week = readWeek();
        week[day].slots()[index] = slot;
        if (!prefs.contains("dayEnabled" + day) && slot.enabled()) {
            week[day] = new DayPlan(true, week[day].slots());
        }
        return applyWeek(week, 1 << day, error);
    }

    private DayPlan[] readWeek() {
        DayPlan[] week = new DayPlan[DAYS.length];
        for (int day = 0; day < DAYS.length; day++) {
            week[day] = new DayPlan(Planner.dayEnabled(prefs, day),
                new SlotPlan[]{readSlot(day, 0), readSlot(day, 1)});
        }
        return week;
    }

    private SlotPlan readSlot(int day, int index) {
        return new SlotPlan(Planner.startMinute(prefs, day, index), Planner.duration(prefs, day, index),
            Planner.windowEnabled(prefs, day, index), Planner.windowHeat(prefs, day, index),
            prefs.getBoolean(ClimateProfiles.readyKey(day, index), false),
            prefs.getInt(ClimateProfiles.windowKey(day, index), -1), prefs.getBoolean("homeOnly" + day + "_" + index, false));
    }

    private boolean applyWeek(DayPlan[] week, int changed) {
        return applyWeek(week, changed, null);
    }

    private boolean applyWeek(DayPlan[] week, int changed, TextView error) {
        var windows = new ArrayList<Schedule.Window>();
        for (int day = 0; day < DAYS.length; day++) {
            if (!week[day].enabled()) continue;
            for (SlotPlan slot : week[day].slots()) {
                if (slot.enabled() && slot.duration() > 0) {
                    windows.add(Planner.rule(day, slot.start(), slot.duration(), slot.ready()));
                }
            }
        }
        if (Schedule.overlaps(windows)) {
            String message = t(R.string.time_slots_overlap_adjust_the_start);
            if (error == null) {
                Toast.makeText(this, message, Toast.LENGTH_LONG).show();
            } else {
                error.setVisibility(View.VISIBLE);
                set(error, message);
            }
            refreshWindows();
            return false;
        }

        var update = prefs.edit();
        for (int day = 0; day < DAYS.length; day++) {
            if ((changed & (1 << day)) == 0) continue;
            update.putBoolean("dayEnabled" + day, week[day].enabled());
            for (int index = 0; index < 2; index++) {
                SlotPlan slot = week[day].slots()[index];
                update.putInt("start" + day + "_" + index, slot.start())
                    .putInt("duration" + day + "_" + index, slot.duration())
                    .putBoolean("slotEnabled" + day + "_" + index, slot.enabled())
                    .putInt("slotHeat" + day + "_" + index, slot.heating())
                    .putBoolean(ClimateProfiles.readyKey(day, index), slot.ready())
                    .putInt(ClimateProfiles.windowKey(day, index), slot.profile())
                    .putBoolean("homeOnly" + day + "_" + index, slot.homeOnly());
            }
        }
        update.commit();
        Planner.schedule(this);
        refreshWindows();
        refresh();
        return true;
    }

    private record DayPlan(boolean enabled, SlotPlan[] slots) {}
    private record SlotPlan(int start, int duration, boolean enabled, int heating, boolean ready, int profile, boolean homeOnly) {
        SlotPlan(int start, int duration, boolean enabled, int heating) {
            this(start, duration, enabled, heating, false, -1, false);
        }
    }

    private NumberPicker durationPicker(int savedMinutes, boolean keepExistingDuration) {
        int step = Schedule.CYCLE_MINUTES;
        int maxMinutes = 24 * 60;
        var labels = new ArrayList<String>();
        for (int minutes = step; minutes <= maxMinutes; minutes += step) {
            labels.add(Integer.toString(minutes));
        }
        int initial = Math.min(maxMinutes, Schedule.nearestDuration(savedMinutes));
        if (keepExistingDuration && savedMinutes > 0 && savedMinutes < maxMinutes && savedMinutes % step != 0) {
            labels.add(savedMinutes / step, Integer.toString(savedMinutes));
            initial = savedMinutes;
        }
        NumberPicker picker = new NumberPicker(this);
        picker.setMinValue(0);
        picker.setMaxValue(labels.size() - 1);
        picker.setDisplayedValues(labels.toArray(new String[0]));
        picker.setValue(labels.indexOf(Integer.toString(initial)));
        picker.setWrapSelectorWheel(false);
        return picker;
    }

    private static int pickedDuration(NumberPicker picker) {
        return Integer.parseInt(picker.getDisplayedValues()[picker.getValue()]);
    }

    private void manual() {
        manual(false, false);
    }

    private void manual(boolean repeat, boolean retry) {
        selectMode(0);
        if (retry && prefs.getLong("lastFailure", 0) == 0) return;
        if (!KiaCloud.linked(this) || KiaCloud.needsLink(this) || !Planner.hasAlarmAccess(this)) {
            if (retry) recoverFailure();
            else explainStartRequirements();
            return;
        }
        String key = retry ? "retry" : "previousManual";
        int savedDuration = repeat || retry ? prefs.getInt(key + "Minutes", Schedule.CYCLE_MINUTES)
            : Schedule.CYCLE_MINUTES;
        int selectedProfile = repeat || retry ? prefs.getInt(key + "Profile", -1) : -1;
        int savedTemperature = repeat || retry ? prefs.getInt(key + "Temperature", -1) : -1;
        NumberPicker picker = durationPicker(savedDuration, false);
        var form = column();
        form.setPadding(dp(20), 0, dp(20), dp(10));
        var profile = profilePicker(form, selectedProfile);
        var profileTemp = text("", 14, MUTED, false);
        form.addView(profileTemp);
        var override = heatingChoice(form, t(R.string.adjust_temperature_before_this_start), savedTemperature >= Planner.MIN_TEMP_HALVES);
        var temperature = temperaturePicker(savedTemperature >= Planner.MIN_TEMP_HALVES ? savedTemperature
            : Planner.climateOptions(prefs, null, ZoneId.systemDefault()).temperature());
        form.addView(temperature, -1, -2);
        form.addView(text(t(R.string.duration_in_minutes), 15, MUTED, true));
        var quick = new LinearLayout(this);
        quick.setOrientation(stackControls() ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        form.addView(quick, -1, -2);
        var buttons = new Button[3];
        var preview = text("", 14, MUTED, false);
        Runnable update = () -> {
            int minutes = pickedDuration(picker);
            for (int index = 0; index < buttons.length; index++) {
                if (buttons[index] != null) styleButton(buttons[index], minutes == (index + 1) * 15, 5);
            }
            int selection = profile.getSelectedItemPosition() - 1;
            int degrees = selection >= 0 ? ClimateProfiles.get(prefs, selection).temperature()
                : Planner.climateOptions(prefs, null, ZoneId.systemDefault()).temperature();
            var effective=Planner.resolveClimateOptions(prefs,System.currentTimeMillis(),selection,Planner.DEFAULT_HEAT,ZoneId.systemDefault());
            set(profileTemp,climateSummary(new Planner.ClimateOptions(effective.profile(),
                override.isChecked()?temperature.getValue():degrees,effective.heat(),effective.threshold(),effective.customHeat())));
            var timing = Planner.previewManual(this, minutes, System.currentTimeMillis());
            set(preview, timing.firstConflict() > 0 ? t(R.string.overlaps_with) + format(timing.firstConflict(), "EEE HH:mm")
                + t(R.string.together_until) + format(timing.end(), "EEE HH:mm") : t(R.string.expected_ending) + format(timing.end(), "HH:mm"));
        };
        for (int index = 0; index < buttons.length; index++) {
            int minutes = (index + 1) * 15;
            var button = addButton(quick, minutes + t(R.string.min), false, () -> {
                picker.setValue(minutes / 15 - 1);
                picker.setVisibility(View.GONE);
                update.run();
            });
            if (!stackControls()) button.setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
            buttons[index] = button;
        }
        var more = addButton(form, t(R.string.choose_a_different_duration), false, () -> {
            picker.setVisibility(picker.getVisibility() == View.VISIBLE ? View.GONE : View.VISIBLE);
            update.run();
        });
        more.setContentDescription(t(R.string.select_a_different_climate_duration));
        form.addView(picker, -1, -2);
        picker.setVisibility(savedDuration > 45 ? View.VISIBLE : View.GONE);
        form.addView(preview);
        picker.setOnValueChangedListener((control, oldValue, newValue) -> update.run());
        temperature.setOnValueChangedListener((control, oldValue, newValue) -> update.run());
        onSelect(profile, update);
        override.setOnCheckedChangeListener((view, checked) -> {
            temperature.setVisibility(checked ? View.VISIBLE : View.GONE);
            if (checked && savedTemperature < Planner.MIN_TEMP_HALVES) {
                int selection = profile.getSelectedItemPosition() - 1;
                temperature.setValue(selection >= 0 ? ClimateProfiles.get(prefs, selection).temperature()
                    : Planner.climateOptions(prefs, null, ZoneId.systemDefault()).temperature());
            }
            update.run();
        });
        temperature.setVisibility(override.isChecked() ? View.VISIBLE : View.GONE);
        update.run();
        var body = new ScrollView(this);
        body.addView(form);
        var dialog = new AlertDialog.Builder(this).setTitle(retry ? t(R.string.try_again) : t(R.string.start_manually)).setView(body)
            .setNegativeButton(t(R.string.cancel), null)
            .setPositiveButton(t(R.string.start), (window, option) -> {
                picker.clearFocus();
                temperature.clearFocus();
                int duration = pickedDuration(picker);
                int selected = profile.getSelectedItemPosition() - 1;
                int requested = override.isChecked() ? temperature.getValue() : -1;
                authenticate(t(R.string.start_climate), () -> {
                    if (!Planner.manual(this, duration, selected, requested))
                        Toast.makeText(this, t(R.string.check_kia_connect_and_exact_alarms), Toast.LENGTH_LONG).show();
                    refresh();
                });
            }).create();
        dialog.setOnShowListener(ignored -> styleDialogAction(dialog));
        dialog.show();
    }

    private void planOnce() {
        selectMode(1);
        if (!KiaCloud.linked(this) || KiaCloud.needsLink(this) || !Planner.hasAlarmAccess(this)) {
            explainStartRequirements();
            return;
        }
        long saved = prefs.getLong("onceStart", 0);
        long savedEnd = prefs.getLong("onceEnd", 0);
        boolean editing = saved > System.currentTimeMillis();
        ZoneId zone = ZoneId.systemDefault();
        boolean savedReady = editing && prefs.getBoolean("onceReady", false);
        LocalDateTime initial = editing ? Instant.ofEpochMilli(savedReady ? savedEnd : saved).atZone(zone).toLocalDateTime()
            : LocalDateTime.now(zone).plusMinutes(30).truncatedTo(ChronoUnit.MINUTES);
        var choice = new Object() {
            LocalDateTime start = initial;
        };
        LinearLayout form = column();
        form.setPadding(dp(20), 0, dp(20), dp(8));
        Switch ready = heatingChoice(form, t(R.string.ready_at_the_chosen_time), savedReady);
        Button date = addButton(form, "", false, () -> {});
        Button time = addButton(form, "", false, () -> {});
        var duration = durationPicker(editing ? (int) ((savedEnd - saved) / Schedule.MINUTE) : Schedule.CYCLE_MINUTES, false);
        TextView schedulePreview = text("", 16, INK, true);
        schedulePreview.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        final Runnable[] updateProfile = {() -> {}};
        Runnable showChoice = () -> {
            set(date, choice.start.format(DateTimeFormatter.ofPattern("EEEE d MMMM yyyy", AppLanguage.locale())));
            set(time, (ready.isChecked() ? t(R.string.ready_by_2) : t(R.string.start_time)) + " · "
                + choice.start.format(DateTimeFormatter.ofPattern("HH:mm", AppLanguage.locale())));
            int minutes = pickedDuration(duration);
            long start = onceStart(choice.start, zone, minutes, ready.isChecked());
            set(schedulePreview, t(R.string.start_at) + format(start, "EEE d MMM · HH:mm") + " · " + cycleLabel(minutes)
                + "\n" + t(R.string.expected_ending) + format(start+minutes*Schedule.MINUTE,"EEE HH:mm"));
            updateProfile[0].run();
        };
        date.setOnClickListener(view -> {
            var current = choice.start.toLocalDate();
            var picker = new DatePickerDialog(this, (control, year, month, day) -> {
                choice.start = java.time.LocalDate.of(year, month + 1, day).atTime(choice.start.toLocalTime());
                showChoice.run();
            }, current.getYear(), current.getMonthValue() - 1, current.getDayOfMonth());
            picker.getDatePicker().setMinDate(System.currentTimeMillis());
            picker.show();
        });
        time.setOnClickListener(view -> new TimePickerDialog(this, (control, hour, minute) -> {
            choice.start = choice.start.toLocalDate().atTime(hour, minute);
            showChoice.run();
        }, choice.start.getHour(), choice.start.getMinute(), true).show());
        ready.setOnCheckedChangeListener((view, checked) -> showChoice.run());

        showChoice.run();
        duration.setContentDescription(t(R.string.duration_in_minutes));
        form.addView(text(t(R.string.duration_in_minutes), 15, MUTED, false));
        quickDuration(form,duration,showChoice);
        form.addView(schedulePreview);
        form.addView(text(t(R.string.audit_ready_help),12,MUTED,false));
        var profile = profilePicker(form, editing ? prefs.getInt("onceProfile", -1) : -1);
        var profileSummary=text("",13,MUTED,false);form.addView(profileSummary);
        updateProfile[0]=()->set(profileSummary,climateSummary(Planner.resolveClimateOptions(prefs,
            onceStart(choice.start,zone,pickedDuration(duration),ready.isChecked()),profile.getSelectedItemPosition()-1,
            Planner.DEFAULT_HEAT,zone)));
        onSelect(profile,updateProfile[0]);updateProfile[0].run();
        var home = heatingChoice(form, t(R.string.only_start_when_the_car_is), editing && prefs.getBoolean("onceHomeOnly", false));
        if (!prefs.contains("homeLat")) form.addView(text(t(R.string.first_set_the_home_location_under), 13, MUTED, false));
        addButton(form, t(R.string.departure_time_from_agenda), false, () -> pickCalendar(selected -> {
            choice.start = Instant.ofEpochMilli(selected).atZone(zone).toLocalDateTime().truncatedTo(ChronoUnit.MINUTES);
            ready.setChecked(true);
            showChoice.run();
        }));
        TextView error = text("", 14, 0xffffc6be, true);
        error.setVisibility(View.GONE);
        error.setAccessibilityLiveRegion(View.ACCESSIBILITY_LIVE_REGION_POLITE);
        form.addView(error);
        var scroll = new ScrollView(this);
        scroll.addView(form);
        var builder = new AlertDialog.Builder(this).setTitle(t(R.string.plan_once)).setView(scroll)
            .setNegativeButton(t(R.string.close), null).setPositiveButton(t(R.string.schedule), null);
        var dialog = builder.create();
        if (editing) {
            var clear=addButton(form,t(R.string.clear_schedule),false,()->new AlertDialog.Builder(this)
                .setTitle(t(R.string.clear_schedule)).setMessage(format(saved,"EEE d MMM HH:mm"))
                .setNegativeButton(t(R.string.cancel),null)
                .setPositiveButton(t(R.string.clear),(confirmation,which)->{
                    Planner.cancelOnce(this);dialog.dismiss();refresh();
                }).show());
            clear.setTextColor(CORAL);
        }
        dialog.setOnShowListener(ignored -> styleDialogAction(dialog).setOnClickListener(view -> {
            duration.clearFocus();
            long start = onceStart(choice.start, zone, pickedDuration(duration), ready.isChecked());
            if (Planner.planOnce(this, start, pickedDuration(duration), profile.getSelectedItemPosition() - 1,
                    ready.isChecked(), home.isChecked())) {
                dialog.dismiss();
                refresh();
            } else {
                set(error, start <= System.currentTimeMillis() ? t(R.string.choose_a_date_and_time_in)
                    : t(R.string.scheduling_was_not_possible_check_the));
                error.setVisibility(View.VISIBLE);
                scroll.post(() -> scroll.fullScroll(View.FOCUS_DOWN));
            }
        }));
        dialog.show();
    }

    private boolean showKiaPause() {
        long until = KiaBackoff.until(prefs);
        if (until <= System.currentTimeMillis()) return false;
        Toast.makeText(this, KiaBackoff.message(until), Toast.LENGTH_LONG).show();
        return true;
    }

    private void requestBattery(boolean requested) {
        if (!requested && KiaBackoff.paused(this)) return;
        long now = System.currentTimeMillis();
        if (!KiaCloud.linked(this) || KiaCloud.needsLink(this)) {
            if (requested) showRefreshNotice(t(R.string.link_kia_connect));
            return;
        }
        if (!requested && now - lastBatteryRequest < 300_000) return;
        if (batteryBusy) {
            if (requested && !batteryForce) batteryForcePending = true;
            return;
        }
        lastBatteryRequest = now;
        batteryBusy = true;
        batteryForce = requested;
        showRefreshNotice(t(R.string.audit_refreshing));
        refresh();
        KiaCloud.WORKER.execute(() -> {
            String result = null;
            try {
                result = KiaCloud.refreshDashboard(getApplicationContext(), requested);
            } finally {
                String notice = result;
                runOnUiThread(() -> {
                    batteryBusy = false;
                    boolean pending = batteryForcePending;
                    batteryForcePending = false;
                    if (isDestroyed()) return;
                    if (pending) requestBattery(true);
                    if (!batteryBusy) swipe.setRefreshing(false);
                    if (!pending) showRefreshNotice(notice == null ? t(R.string.audit_refresh_done) : notice);
                    refresh();
                });
            }
        });
    }

    private void buildSettings(LinearLayout settings, LinearLayout notifications) {
        var account = addButton(settings, "", false, () -> {
            accountExpanded = !accountExpanded;
            refresh();
        });
        account.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
        decorate(account, R.drawable.ic_ui_check, ICE, 20);
        accountState = account;
        accountDetails = column();
        settings.addView(accountDetails);
        accountButton = addButton(accountDetails, t(R.string.link_kia_account), true,
            () -> openFromPlanner(new Intent(this, KiaAccountActivity.class)));
        unlink = addButton(accountDetails, t(R.string.disconnect_account), false, () -> new AlertDialog.Builder(this)
            .setTitle(t(R.string.disconnect_kia_account))
            .setMessage(t(R.string.the_schedule_is_disabled_and_the))
            .setNegativeButton(t(R.string.cancel), null)
            .setPositiveButton(t(R.string.disconnect), (dialog, choice) -> unlinkAccount())
            .show());
        access = text("", 14, MUTED, false);
        accountDetails.addView(access);
        notificationState=text("",13,INK,true);notifications.addView(notificationState);
        notifications.addView(text(t(R.string.audit_watch_delivery),12,MUTED,false));
        notifications.addView(text(t(R.string.kia_notification_watch_explain),12,MUTED,false));
        addButton(notifications, t(R.string.kia_notification_watch_access), false, () ->
            openFromPlanner(new Intent(Settings.ACTION_NOTIFICATION_LISTENER_SETTINGS)));
        alertToggle(notifications, t(R.string.end_of_period), "notifyWindowEnd");
        alertToggle(notifications, t(R.string.readiness_setting), "notifyPreflight");
        alertToggle(notifications, t(R.string.extension_reminder_setting), "notifyExtension");
        addButton(notifications, t(R.string.watch_test_setting), false, () -> {
            if (!WindowAlerts.permitted(this)) allowAlerts();
            else {
                ExtensionReminder.test(this);
                Toast.makeText(this, t(R.string.watch_test_body), Toast.LENGTH_LONG).show();
            }
        });
        alertToggle(notifications, t(R.string.kia_request_limit), "notifyStartLimit");
        var late = heatingChoice(notifications, t(R.string.delay_at_ready_at), prefs.getBoolean("notifyDepartureDelay", false));
        late.setOnCheckedChangeListener((view, checked) -> prefs.edit().putBoolean("notifyDepartureDelay", checked).apply());
        alertToggle(notifications, t(R.string.scheduled_start_failed), "notifyStartFailure");
        var quiet = heatingChoice(notifications, t(R.string.silent_notification_mode), prefs.getBoolean("quietAlerts", false));
        quiet.setOnCheckedChangeListener((view, checked) -> prefs.edit().putBoolean("quietAlerts", checked).apply());
        notifications.addView(text(t(R.string.only_pop_ups_in_case_of), 13, MUTED, false));
        addButton(settings, t(R.string.connection_check), false, this::checkConnection);
        alertPermission = addButton(notifications, t(R.string.allow_android_notifications), false, this::allowAlerts);
        alarmPermission = addButton(accountDetails, t(R.string.allow_exact_alarms), false, () -> {
            if (Build.VERSION.SDK_INT >= 31) openFromPlanner(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM,
                Uri.parse("package:" + getPackageName())));
        });
    }

    private void chooseLanguage() {
        new AlertDialog.Builder(this).setTitle(AppLanguage.t(R.string.choose_language))
            .setSingleChoiceItems(AppLanguage.choices(), AppLanguage.selectedIndex(), (dialog, index) -> {
                dialog.dismiss();
                if (AppLanguage.select(this, index)) {
                    ClimateWidget.refresh(this);
                    if (Build.VERSION.SDK_INT < 33) recreate();
                }
            }).setNegativeButton(android.R.string.cancel, null).show();
    }

    private void addClimateWeatherSetting(LinearLayout panel) {
        divider(panel);
        var toggle = heatingChoice(panel, t(R.string.use_weather_for_climate_icon),
            prefs.getBoolean(ClimateIndicator.WEATHER_ENABLED, true));
        toggle.setOnCheckedChangeListener((view, checked) -> {
            prefs.edit().putBoolean(ClimateIndicator.WEATHER_ENABLED, checked).apply();
            refresh();
            if (checked && !batteryBusy) {
                lastBatteryRequest = 0;
                requestBattery(false);
            }
        });
        var source = text(t(R.string.open_meteo_uses_the_last_known), 13, MUTED, false);
        source.setPadding(0, 0, 0, dp(4));
        panel.addView(source);
    }

    private void temperatureControl(LinearLayout panel) {
        LinearLayout control = editorRow(panel);
        control.setPadding(dp(10), 0, dp(10), 0);
        control.setMinimumHeight(dp(48));
        control.setBackground(new RippleDrawable(ColorStateList.valueOf(0x2fd5fa38), glassSurface(false, 12), null));
        control.setFocusable(true);
        androidx.core.view.ViewCompat.setAccessibilityDelegate(control, new androidx.core.view.AccessibilityDelegateCompat() {
            @Override public void onInitializeAccessibilityNodeInfo(View view,
                    androidx.core.view.accessibility.AccessibilityNodeInfoCompat info) {
                super.onInitializeAccessibilityNodeInfo(view, info);
                info.setClassName(Button.class.getName());
            }
        });
        var label = text(t(R.string.temperature), 16, INK, false);
        decorate(label, R.drawable.ic_ui_temp, ACCENT, 20);
        control.addView(label, new LinearLayout.LayoutParams(0, -2, 1));
        var value = text("", 18, INK, true);
        control.addView(value, -2, -2);
        Runnable updateTemperature = () -> {
            String degrees = temperatureLabel(Planner.temperatureHalves(prefs));
            set(value, degrees + "  ›");
            control.setContentDescription(t(R.string.temperature_2) + degrees + t(R.string.change_2));
        };
        label.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        value.setImportantForAccessibility(View.IMPORTANT_FOR_ACCESSIBILITY_NO);
        updateTemperature.run();
        control.setOnClickListener(view -> {
            NumberPicker picker = new NumberPicker(this);
            picker.setMinValue(Planner.MIN_TEMP_HALVES);
            picker.setMaxValue(Planner.MAX_TEMP_HALVES);
            String[] temperatures = new String[Planner.MAX_TEMP_HALVES - Planner.MIN_TEMP_HALVES + 1];
            for (int index = 0; index < temperatures.length; index++) {
                temperatures[index] = temperatureLabel(Planner.MIN_TEMP_HALVES + index);
            }
            picker.setDisplayedValues(temperatures);
            picker.setValue(Planner.temperatureHalves(prefs));
            picker.setWrapSelectorWheel(false);
            picker.setContentDescription(t(R.string.temperature_in_degrees_celsius));
            var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.desired_temperature)).setView(picker)
                .setNegativeButton(t(R.string.cancel), null).setPositiveButton(t(R.string.save), (window, choice) -> {
                    picker.clearFocus();
                    int selected = picker.getValue();
                    prefs.edit().putInt("temperatureHalves", selected).apply();
                    updateTemperature.run();
                }).create();
            dialog.setOnShowListener(ignored -> styleDialogAction(dialog));
            dialog.show();
        });
    }

    private static String temperatureLabel(int halves) {
        return String.format(AppLanguage.locale(), halves % 2 == 0 ? "%.0f °C" : "%.1f °C", halves / 2.0);
    }

    private Switch heatingChoice(LinearLayout panel, String label, boolean checked) {
        Switch option = new Switch(this);
        option.setText(label);
        option.setTextSize(16);
        styleSwitch(option);
        option.setMinHeight(dp(48));
        option.setChecked(checked);
        panel.addView(option);
        return option;
    }

    private void divider(LinearLayout panel) {
        View line = new View(this);
        line.setBackgroundColor(0xff3d4340);
        panel.addView(line, -1, dp(1));
    }

    private void heatSwitch(LinearLayout panel, String label, String key, int icon) {
        var toggle = heatingChoice(panel, label, prefs.getBoolean(key, false));
        decorate(toggle, icon, ACCENT, 19);
        toggle.setOnCheckedChangeListener((view, checked) -> prefs.edit().putBoolean(key, checked).apply());
        divider(panel);
    }

    private void alertToggle(LinearLayout settings, String label, String key) {
        Switch toggle = new Switch(this);
        toggle.setText(label);
        toggle.setTextSize(16);
        styleSwitch(toggle);
        toggle.setMinHeight(dp(48));
        toggle.setChecked(prefs.getBoolean(key, true));
        settings.addView(toggle);
        decorate(toggle, R.drawable.ic_ui_bell, ACCENT, 18);
        divider(settings);
        toggle.setOnCheckedChangeListener((view, checked) -> {
            prefs.edit().putBoolean(key, checked).apply();
            ExtensionReminder.schedule(this);
            refresh();
        });
    }

    private android.widget.Spinner profilePicker(LinearLayout form, int selected) {
        String[] names = new String[ClimateProfiles.COUNT + 1];
        names[0] = t(R.string.audit_general);
        for (int index = 0; index < ClimateProfiles.COUNT; index++) {
            names[index + 1] = ClimateProfiles.get(prefs, index).name();
        }
        return choicePicker(form, t(R.string.climate_profile), names, selected + 1);
    }

    private android.widget.RadioGroup windshieldChoices(LinearLayout form, int heat) {
        var group = new android.widget.RadioGroup(this);
        String[] options = {t(R.string.off), t(R.string.always_on_first_cycle), t(R.string.smart_in_the_cold)};
        for (String option : options) {
            var radio = new android.widget.RadioButton(this);
            radio.setId(View.generateViewId());
            radio.setText(option);
            radio.setTextColor(INK);
            radio.setMinHeight(dp(48));
            radio.setButtonTintList(new ColorStateList(new int[][]{new int[]{android.R.attr.state_checked}, new int[]{}},
                new int[]{ICE, MUTED}));
            group.addView(radio, -1, -2);
        }
        group.check(group.getChildAt(ClimateProfiles.windshieldMode(heat)).getId());
        form.addView(group);
        return group;
    }

    private static int selectedWindshield(android.widget.RadioGroup group) {
        return group.indexOfChild(group.findViewById(group.getCheckedRadioButtonId()));
    }

    private static String windshieldLabel(int heat, int threshold) {
        return switch (ClimateProfiles.windshieldMode(heat)) {
            case 1 -> t(R.string.always_on_first_cycle);
            case 2 -> t(R.string.smart) + threshold + " °C";
            default -> t(R.string.off);
        };
    }

    private static String cycleLabel(int minutes) {
        int count = Schedule.cycleCount(0, minutes * Schedule.MINUTE);
        return count == 1 ? t(R.string.text_1_cycle_planned) : count + t(R.string.cycles_planned);
    }

    private static long onceStart(LocalDateTime selected, ZoneId zone, int minutes, boolean ready) {
        return selected.atZone(zone).toInstant().toEpochMilli() - (ready ? minutes * Schedule.MINUTE : 0);
    }

    private android.widget.Spinner choicePicker(LinearLayout form, String title, String[] choices, int selected) {
        form.addView(text(title, 14, MUTED, false));
        var picker = new android.widget.Spinner(this, android.widget.Spinner.MODE_DROPDOWN);
        picker.setContentDescription(title);
        picker.setMinimumHeight(dp(48));
        var adapter = new android.widget.ArrayAdapter<>(this, android.R.layout.simple_spinner_item, choices);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        picker.setAdapter(adapter);
        picker.setSelection(selected);
        form.addView(picker, -1, -2);
        return picker;
    }

    private static void onSelect(android.widget.Spinner picker, Runnable change) {
        picker.setOnItemSelectedListener(new android.widget.AdapterView.OnItemSelectedListener() {
            @Override public void onItemSelected(android.widget.AdapterView<?> parent, View view, int position, long id) {
                change.run();
            }
            @Override public void onNothingSelected(android.widget.AdapterView<?> parent) {}
        });
    }

    private NumberPicker thresholdPicker(LinearLayout form, int selected, android.widget.RadioGroup mode) {
        var threshold = new NumberPicker(this);
        threshold.setMinValue(0);
        threshold.setMaxValue(30);
        threshold.setFormatter(value -> (value - 15) + " °C");
        threshold.setValue(selected + 15);
        threshold.setContentDescription(t(R.string.enable_at_or_below));
        threshold.setWrapSelectorWheel(false);
        var box = column();
        form.addView(box);
        box.addView(text(t(R.string.enable_at_or_below), 14, MUTED, false));
        box.addView(threshold, -1, -2);
        Runnable show = () -> box.setVisibility(selectedWindshield(mode) == 2 ? View.VISIBLE : View.GONE);
        mode.setOnCheckedChangeListener((group, checkedId) -> show.run());
        show.run();
        return threshold;
    }

    private void editDefaultWindshield() {
        LinearLayout form = column();
        form.setPadding(dp(20), 0, dp(20), dp(8));
        var mode = windshieldChoices(form, Planner.defaultHeat(prefs));
        var threshold = thresholdPicker(form, prefs.getInt("windshieldThreshold", ClimateProfiles.DEFAULT_THRESHOLD), mode);
        new AlertDialog.Builder(this).setTitle(t(R.string.windshield_defrost)).setView(form)
            .setNegativeButton(t(R.string.cancel), null).setPositiveButton(t(R.string.save), (dialog, which) -> {
                threshold.clearFocus();
                prefs.edit().putInt("windshieldMode", selectedWindshield(mode))
                    .putInt("windshieldThreshold", threshold.getValue() - 15).apply();
                refresh();
                Toast.makeText(this, t(R.string.windshield_position_saved), Toast.LENGTH_SHORT).show();
            }).show();
    }

    private String generalProfileName() {
        int index = ClimateProfiles.general(prefs);
        return index < 0 ? t(R.string.standard_heating) : ClimateProfiles.get(prefs, index).name();
    }

    private void chooseGeneralProfile() {
        String[] names = new String[ClimateProfiles.COUNT + 1];
        names[0] = t(R.string.standard_heating);
        for (int index = 0; index < ClimateProfiles.COUNT; index++) {
            var profile = ClimateProfiles.get(prefs, index);
            names[index + 1] = profile.name() + " · " + temperatureLabel(profile.temperature());
        }
        new AlertDialog.Builder(this).setTitle(t(R.string.general_climate_profile))
            .setSingleChoiceItems(names, ClimateProfiles.general(prefs) + 1, (dialog, position) -> {
                prefs.edit().putInt(ClimateProfiles.GENERAL, position - 1).apply();
                ClimateWidget.refresh(this);
                dialog.dismiss();
                refresh();
            }).setNegativeButton(t(R.string.cancel), null).show();
    }

    private void manageProfiles() {
        String[] names = new String[ClimateProfiles.COUNT];
        for (int index = 0; index < names.length; index++) {
            var profile = ClimateProfiles.get(prefs, index);
            names[index] = profile.name() + " · " + temperatureLabel(profile.temperature());
        }
        new AlertDialog.Builder(this).setTitle(t(R.string.climate_profiles)).setItems(names, (dialog, index) -> editProfile(index))
            .setNegativeButton(t(R.string.close), null).show();
    }

    private void editProfile(int index) {
        var saved = ClimateProfiles.get(prefs, index);
        LinearLayout form = column();
        form.setPadding(dp(20), 0, dp(20), dp(12));
        var name = new android.widget.EditText(this);
        name.setHint(t(R.string.profile_name));
        name.setSingleLine(true);
        name.setFilters(new android.text.InputFilter[]{new android.text.InputFilter.LengthFilter(30)});
        name.setText(saved.name());
        form.addView(name, -1, -2);
        var temperature = new NumberPicker(this);
        temperature.setMinValue(Planner.MIN_TEMP_HALVES);
        temperature.setMaxValue(Planner.MAX_TEMP_HALVES);
        temperature.setFormatter(MainActivity::temperatureLabel);
        temperature.setValue(saved.temperature());
        temperature.setContentDescription(t(R.string.target_temperature_2));
        form.addView(text(t(R.string.target_temperature_2), 14, MUTED, false));
        form.addView(temperature, -1, -2);
        var wheel = heatingChoice(form, t(R.string.steering_wheel_heating), (saved.heat() & Planner.HEAT_WHEEL) != 0);
        var mirrors = heatingChoice(form, t(R.string.mirrors_and_rear_window), (saved.heat() & Planner.HEAT_MIRRORS) != 0);
        form.addView(text(t(R.string.windshield_defrost), 14, MUTED, false));
        var mode = windshieldChoices(form, saved.heat());
        var threshold = thresholdPicker(form, saved.threshold(), mode);
        var body = new ScrollView(this);
        body.addView(form);
        var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.edit_profile)).setView(body)
            .setNegativeButton(t(R.string.cancel), null).setPositiveButton(t(R.string.save), null).create();
        dialog.setOnShowListener(ignored -> styleDialogAction(dialog).setOnClickListener(view -> {
            String label = name.getText().toString().trim();
            if (label.isEmpty()) {
                name.setError(t(R.string.enter_a_profile_name));
                return;
            }
            temperature.clearFocus();
            threshold.clearFocus();
            int heat = (wheel.isChecked() ? Planner.HEAT_WHEEL : 0) | (mirrors.isChecked() ? Planner.HEAT_MIRRORS : 0)
                | ClimateProfiles.windshieldFlag(selectedWindshield(mode));
            var edit = prefs.edit();
            ClimateProfiles.save(edit, index, new ClimateProfiles.Profile(label, temperature.getValue(), heat,
                threshold.getValue() - 15));
            edit.apply();
            ClimateWidget.refresh(this);
            refreshWindows();
            refresh();
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void nextStartOptions() {
        var slot = displayedNext;
        if (slot == null) return;
        if (t(R.string.one_time_start).equals(Planner.startType(prefs, slot))) {
            planOnce();
            return;
        }
        if (!Planner.upcomingWeekly(prefs, slot, System.currentTimeMillis())) return;
        new AlertDialog.Builder(this).setTitle(format(slot.session(), "EEEE d MMM · HH:mm"))
            .setItems(new String[]{t(R.string.skip_this_start), t(R.string.this_starts_moving)}, (dialog, option) -> {
                if (option == 1) {
                    var zone = ZoneId.systemDefault();
                    var selected = Instant.ofEpochMilli(slot.session()).atZone(zone).toLocalDateTime();
                    pickDateTime(selected, t(R.string.new_start_time), start -> applyWeeklyChange(slot, start));
                } else {
                    applyWeeklyChange(slot, 0);
                }
            }).setNegativeButton(t(R.string.close), null).show();
    }

    private void applyWeeklyChange(Schedule.Slot slot, long start) {
        var change = Planner.adjustWeekly(this, slot, start);
        if (change == null) {
            Toast.makeText(this, t(R.string.choose_a_free_future_start_time),
                Toast.LENGTH_LONG).show();
        } else {
            undoChange = change;
            var accessibility = getSystemService(android.view.accessibility.AccessibilityManager.class);
            int timeout = Build.VERSION.SDK_INT >= 29 ? accessibility.getRecommendedTimeoutMillis(12_000,
                android.view.accessibility.AccessibilityManager.FLAG_CONTENT_CONTROLS
                | android.view.accessibility.AccessibilityManager.FLAG_CONTENT_TEXT) : 12_000;
            undoUntil = android.os.SystemClock.elapsedRealtime() + timeout;
            set(adjustmentMessage, start == 0 ? t(R.string.start_skipped) : t(R.string.start_moved_to)
                + format(start, "EEE d MMM HH:mm"));
        }
        refresh();
    }

    private void undoWeeklyChange() {
        var change = undoChange;
        undoChange = null;
        if (change != null && !Planner.undoWeekly(this, change)) {
            Toast.makeText(this, t(R.string.this_change_cannot_be_undone), Toast.LENGTH_LONG).show();
        }
        refresh();
    }

    private void pausePlanning() {
        boolean paused = prefs.getLong(WeeklyAdjustment.PAUSE, 0) > System.currentTimeMillis();
        String[] options = paused
            ? new String[]{t(R.string.resume_now), t(R.string.take_a_break_until_tomorrow), t(R.string.select_date_and_time)}
            : new String[]{t(R.string.see_you_tomorrow), t(R.string.select_date_and_time)};
        var zone = ZoneId.systemDefault();
        var tomorrow = LocalDate.now(zone).plusDays(1).atStartOfDay();
        new AlertDialog.Builder(this).setTitle(t(R.string.pause_weekly_planning)).setItems(options, (dialog, index) -> {
            int option = paused ? index : index + 1;
            if (option == 2) {
                pickDateTime(tomorrow, t(R.string.resume_at), until -> {
                    if (until > System.currentTimeMillis()) {
                        Planner.pauseWeekly(this, until);
                        refresh();
                    } else {
                        Toast.makeText(this, t(R.string.choose_a_time_in_the_future), Toast.LENGTH_SHORT).show();
                    }
                });
                return;
            }
            Planner.pauseWeekly(this, option == 0 ? 0 : tomorrow.atZone(zone).toInstant().toEpochMilli());
            refresh();
        }).setNegativeButton(t(R.string.close), null).show();
    }

    private void pickDateTime(LocalDateTime initial, String title, java.util.function.LongConsumer confirm) {
        var picker = new DatePickerDialog(this, (view, year, month, day) -> {
            var clock = new TimePickerDialog(this, (control, hour, minute) -> confirm.accept(
                LocalDate.of(year, month + 1, day).atTime(hour, minute).atZone(ZoneId.systemDefault()).toInstant().toEpochMilli()),
                initial.getHour(), initial.getMinute(), true);
            clock.setTitle(title);
            clock.show();
        }, initial.getYear(), initial.getMonthValue() - 1, initial.getDayOfMonth());
        picker.getDatePicker().setMinDate(System.currentTimeMillis());
        picker.show();
    }

    private void checkConnection() {
        var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.connection_check))
            .setMessage(t(R.string.checking_kia_and_android)).setPositiveButton(t(R.string.close), null).show();
        KiaCloud.WORKER.execute(() -> {
            String result = KiaCloud.connectionCheck(getApplicationContext());
            runOnUiThread(() -> {
                if (!dialog.isShowing()) return;
                dialog.setMessage(result + t(R.string.exact_alarms) + (Planner.hasAlarmAccess(this) ? t(R.string.allowed) : t(R.string.permission_required))
                    + t(R.string.android_notifications) + (WindowAlerts.permitted(this) ? t(R.string.allowed) : t(R.string.disabled)));
            });
        });
    }

    private void showEnergyReport() { showEnergyReport(LocalDate.now(), 0); }

    private void showEnergyReport(LocalDate initialDate, int initialPeriod) {
        var zone = ZoneId.systemDefault();
        var anchor = new LocalDate[]{initialDate};
        int[] period = {initialPeriod};
        boolean[] loaded = {false};
        var page = paddedForm();
        var body = new ScrollView(this);
        body.addView(page);
        var toolbar = editorRow(page);
        var radios = new android.widget.RadioGroup(this);
        radios.setOrientation(stackControls() ? LinearLayout.VERTICAL : LinearLayout.HORIZONTAL);
        toolbar.addView(radios, -1, -2);
        String[] labels = {t(R.string.day), t(R.string.week), t(R.string.month)};
        int[] ids = new int[labels.length];
        for (int index = 0; index < labels.length; index++) {
            var option = new android.widget.RadioButton(this);
            ids[index] = View.generateViewId();
            option.setId(ids[index]);
            option.setText(labels[index]);
            option.setTextColor(INK);
            option.setMinHeight(dp(48));
            radios.addView(option, stackControls() ? new android.widget.RadioGroup.LayoutParams(-1, -2)
                : new android.widget.RadioGroup.LayoutParams(0, -2, 1));
        }
        radios.check(ids[initialPeriod]);
        var dates = editorRow(page);
        var lines = column();
        Runnable[] redrawAction = new Runnable[1];
        Runnable render = () -> EnergyReport.render(this, lines, anchor[0], period[0], zone, day -> {
            anchor[0] = day;
            period[0] = 0;
            radios.check(ids[0]);
            redrawAction[0].run();
            body.smoothScrollTo(0, 0);
        });
        var dateButton = new Button(this);
        var next = new Button(this);
        Runnable redraw = () -> {
            set(dateButton, anchor[0].format(DateTimeFormatter.ofPattern("d MMM yyyy", AppLanguage.locale())));
            next.setEnabled(!EnergyReport.end(EnergyReport.first(anchor[0], period[0]), period[0]).isAfter(LocalDate.now(zone)));
            if (loaded[0]) render.run();
        };
        redrawAction[0] = redraw;
        var previous = addButton(dates, "‹", false, () -> {
            anchor[0] = shiftEnergyDate(anchor[0], period[0], -1);
            redraw.run();
        });
        previous.setContentDescription(t(R.string.previous_period));
        previous.setLayoutParams(new LinearLayout.LayoutParams(dp(48), dp(48)));
        var center = new LinearLayout.LayoutParams(0, dp(48), 1);
        center.setMarginStart(dp(8));
        center.setMarginEnd(dp(8));
        dates.addView(dateButton, center);
        styleButton(dateButton, false, 6);
        dateButton.setMinHeight(dp(48));
        dateButton.setOnClickListener(view -> {
            var day = anchor[0];
            var picker = new DatePickerDialog(this, (control, year, month, date) -> {
                anchor[0] = LocalDate.of(year, month + 1, date);
                redraw.run();
            }, day.getYear(), day.getMonthValue() - 1, day.getDayOfMonth());
            picker.getDatePicker().setMaxDate(System.currentTimeMillis());
            picker.show();
        });
        next.setText("›");
        next.setContentDescription(t(R.string.next_period));
        styleButton(next, false, 10);
        next.setMinHeight(dp(48));
        dates.addView(next, dp(48), dp(48));
        next.setOnClickListener(view -> {
            var candidate = shiftEnergyDate(anchor[0], period[0], 1);
            var today = LocalDate.now(zone);
            anchor[0] = candidate.isAfter(today) ? today : candidate;
            redraw.run();
        });
        page.addView(lines);
        radios.setOnCheckedChangeListener((group, checked) -> {
            for (int index = 0; index < ids.length; index++) if (ids[index] == checked) period[0] = index;
            redraw.run();
        });
        var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.battery_and_climate_consumption)).setView(body)
            .setNegativeButton(t(R.string.close), null).create();
        lines.addView(text(t(R.string.loading_overview), 14, MUTED, false));
        dialog.show();
        if (dialog.getWindow() != null) dialog.getWindow().setLayout(-1, -1);
        redraw.run();
        SharedPreferences.OnSharedPreferenceChangeListener batteryChanged = (stored, key) -> {
            if ("batteryTime".equals(key)) handler.post(() -> {
                if (dialog.isShowing() && !isDestroyed() && period[0] == 0) redraw.run();
            });
        };
        prefs.registerOnSharedPreferenceChangeListener(batteryChanged);
        dialog.setOnDismissListener(ignored -> prefs.unregisterOnSharedPreferenceChangeListener(batteryChanged));
        new Thread(() -> {
            try {
                EnergyHistory.open(getApplicationContext()).inherit(getApplicationContext());
                runOnUiThread(() -> {
                    if (dialog.isShowing() && !isDestroyed()) {
                        loaded[0] = true;
                        redraw.run();
                    }
                });
            } catch (android.database.sqlite.SQLiteException error) {
                runOnUiThread(() -> {
                    if (dialog.isShowing()) {
                        lines.removeAllViews();
                        lines.addView(text(t(R.string.usage_data_could_not_be_opened), 14, MUTED, false));
                    }
                });
            }
        }, "kia-energy-report").start();
    }

    private static LocalDate shiftEnergyDate(LocalDate date, int period, int amount) {
        return switch (period) {
            case 1 -> date.plusWeeks(amount);
            case 2 -> date.plusMonths(amount);
            default -> date.plusDays(amount);
        };
    }

    private void showEnergyCapacity() {
        var form = column();
        form.setPadding(dp(20), dp(8), dp(20), dp(12));
        form.addView(text(t(R.string.energy_capacity_help), 14, MUTED, false));
        var input = new android.widget.EditText(this);
        input.setInputType(android.text.InputType.TYPE_CLASS_NUMBER | android.text.InputType.TYPE_NUMBER_FLAG_DECIMAL);
        input.setSingleLine(true);
        input.setText(decimal(EnergySettings.capacity(this)));
        input.setHint(t(R.string.energy_capacity_edit));
        input.setContentDescription(t(R.string.energy_capacity_edit));
        form.addView(input);
        form.addView(text(t(EnergySettings.confirmedCapacity(this)
            ? R.string.energy_capacity_confirmed : R.string.energy_capacity_assumed), 13, MUTED, false));
        var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.energy_capacity_title)).setView(form)
            .setNegativeButton(t(R.string.cancel), null).setPositiveButton(t(R.string.save), null).create();
        dialog.setOnShowListener(ignored -> styleDialogAction(dialog).setOnClickListener(view -> {
            try {
                double value = Double.parseDouble(input.getText().toString().trim().replace(',', '.'));
                EnergySettings.setCapacity(this, value);
                dialog.dismiss();
                Toast.makeText(this, t(R.string.energy_capacity_saved), Toast.LENGTH_LONG).show();
                refresh();
            } catch (IllegalArgumentException error) { input.setError(t(R.string.energy_capacity_invalid)); }
        }));
        dialog.show();
    }

    private void showEnergyLog() {
        ClimateEnergy.expire(this, System.currentTimeMillis());
        var average = ClimateEnergy.average(this);
        var log = ClimateEnergy.log(this);
        var header = column();
        header.setPadding(dp(16), dp(4), dp(16), dp(10));
        String method = average.learned() ? t(R.string.average_from_your_measurements) : t(R.string.provisional_calculation_value);
        header.addView(text(method + " · " + decimal(average.kilowatts()) + " kW", 16, INK, true));
        String samples = average.samples() == 1 ? t(R.string.text_1_suitable_cycle) : average.samples() + t(R.string.suitable_cycles);
        header.addView(text(samples + " · " + minutes(average.duration()), 14, MUTED, false));
        header.addView(text(decimal(EnergySettings.capacity(this)) + " kWh · "
            + t(EnergySettings.confirmedCapacity(this) ? R.string.energy_capacity_confirmed : R.string.energy_capacity_assumed), 13, MUTED, false));
        header.addView(text(t(R.string.calibration_uses_recent_kia_measurements_fro)
            + t(R.string.with_an_uncertain_end_time_running), 13, MUTED, false));
        var rows = new ArrayList<String>();
        for (int index = 0; index < log.length(); index++) {
            var record = log.optJSONObject(index);
            if (record == null) continue;
            String reason = switch (record.optString("reason")) {
                case "STATUS_OFF" -> t(R.string.received_off_status_from_kia);
                case "MANUAL" -> t(R.string.stop_confirmed_by_kia);
                case "UNLOCKED" -> t(R.string.terminated_after_unlocking);
                default -> t(R.string.end_time_estimated);
            };
            double estimated = record.optDouble("estimate");
            double capacity = record.optDouble("capacityKwh", Double.NaN);
            String capacityShare = Double.isFinite(capacity) && capacity > 0
                ? " ≈ " + dashboardPercentage(estimated / capacity * 100) + " · " + decimal(capacity) + " kWh"
                : " · " + t(R.string.energy_capacity_historical_unknown);
            String value = format(record.optLong("start"), "EEE d MMM · HH:mm") + " · " + minutes(record.optLong("elapsed"))
                + t(R.string.estimated) + decimal(estimated) + " kWh" + capacityShare + "\n" + decimal(record.optDouble("power"))
                + " kW (" + (record.optBoolean("learned") ? t(R.string.own_average) : t(R.string.calculation_value)) + ")"
                + "\n" + reason + (record.optBoolean("eligible") ? t(R.string.counts_towards_calibration) : "");
            if (record.has("before") && record.has("after")) {
                value += t(R.string.battery) + dashboardPercentage(record.optDouble("before")) + " → "
                    + dashboardPercentage(record.optDouble("after"));
            }
            rows.add(value);
        }
        if (rows.isEmpty()) rows.add(t(R.string.your_first_confirmed_climate_cycle_appears));
        var list = new ListView(this);
        list.addHeaderView(header, null, false);
        list.setDivider(new ColorDrawable(0xff3d4340));
        list.setDividerHeight(dp(1));
        list.setAdapter(new android.widget.ArrayAdapter<>(this, android.R.layout.simple_list_item_1, rows));
        var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.consumption_log)).setView(list)
            .setNegativeButton(t(R.string.close), null).show();
        dialog.getWindow().setLayout(-1, getResources().getDisplayMetrics().heightPixels * 3 / 4);
    }

    private static String minutes(long milliseconds) {
        long minutes = Math.round(milliseconds / (double) Schedule.MINUTE);
        return minutes + t(R.string.min);
    }

    private static String decimal(double number) {
        return String.format(AppLanguage.locale(), "%.1f", number);
    }

    private static String dashboardPercentage(double number) {
        return String.format(AppLanguage.locale(), number == Math.rint(number) ? "%.0f%%" : "%.1f%%", number);
    }

    private NumberPicker temperaturePicker(int value) {
        var picker = new NumberPicker(this);
        picker.setMinValue(Planner.MIN_TEMP_HALVES);
        picker.setMaxValue(Planner.MAX_TEMP_HALVES);
        picker.setFormatter(MainActivity::temperatureLabel);
        picker.setValue(value);
        picker.setWrapSelectorWheel(false);
        return picker;
    }

    private NumberPicker boundedPicker(int min, int max, int current, java.util.function.IntFunction<String> label) {
        var picker = new NumberPicker(this);
        picker.setMinValue(0);
        picker.setMaxValue(max - min);
        if (label != null) {
            String[] display = new String[max - min + 1];
            for (int index = 0; index < display.length; index++) display[index] = label.apply(min + index);
            picker.setDisplayedValues(display);
        }
        picker.setValue(current - min);
        picker.setWrapSelectorWheel(false);
        return picker;
    }

    private LinearLayout paddedForm() {
        var form = column();
        form.setPadding(dp(20), 0, dp(20), dp(10));
        return form;
    }

    private void editStartRules() {
        var form = paddedForm();
        var limits = new ArrayList<String>();
        limits.add(t(R.string.off));
        for (int percent = 5; percent <= 100; percent += 5) limits.add(percent + "%");
        var minimum = choicePicker(form, t(R.string.minimum_battery_when_disconnected),
            limits.toArray(new String[0]), prefs.getInt("minimumUnpluggedBattery", 0) / 5);
        var mild = heatingChoice(form, t(R.string.skip_in_mild_weather), prefs.getBoolean("skipMild", false));
        var range = editorRow(form);
        var low = boundedPicker(-10, 40, prefs.getInt("mildMin", 18), value -> value + " °C");
        var high = boundedPicker(-10, 40, prefs.getInt("mildMax", 22), value -> value + " °C");
        addPicker(range, t(R.string.from), low);
        addPicker(range, t(R.string.until), high);
        range.setVisibility(mild.isChecked() ? View.VISIBLE : View.GONE);
        mild.setOnCheckedChangeListener((view, checked) -> range.setVisibility(checked ? View.VISIBLE : View.GONE));
        var validation = text("", 14, CORAL, true);
        form.addView(validation);
        var body = new ScrollView(this);
        body.addView(form);
        var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.battery_limit_and_comfort_range)).setView(body)
            .setNegativeButton(t(R.string.cancel), null).setPositiveButton(t(R.string.save), null).create();
        dialog.setOnShowListener(ignored -> styleDialogAction(dialog).setOnClickListener(view -> {
            low.clearFocus();
            high.clearFocus();
            if (low.getValue() > high.getValue()) {
                set(validation, t(R.string.the_first_temperature_must_be_the));
                return;
            }
            prefs.edit().putInt("minimumUnpluggedBattery", minimum.getSelectedItemPosition() * 5)
                .putBoolean("skipMild", mild.isChecked()).putInt("mildMin", low.getValue() - 10)
                .putInt("mildMax", high.getValue() - 10).apply();
            dialog.dismiss();
        }));
        dialog.show();
    }

    private void saveHomeLocation() {
        String current = prefs.getString("homeSource", "");
        String saved = !prefs.contains("homeLat") ? t(R.string.no_home_location_has_been_saved)
            : t(R.string.home_location_saved) + ("phone".equals(current) ? t(R.string.via_your_phone) : t(R.string.through_kia));
        var form = paddedForm();
        form.addView(text(saved, 15, INK, true));
        form.addView(text(t(R.string.stand_at_home_when_you_save)
            + t(R.string.for_scheduled_starts_the_app_compares), 14, MUTED, false));
        var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.set_home_location)).setView(form)
            .setNegativeButton(t(R.string.close), null).create();
        addButton(form, t(R.string.use_phone_location), true, () -> {
            dialog.dismiss();
            requestPhonePosition();
        });
        addButton(form, t(R.string.use_kia_car_location), false, () -> {
            dialog.dismiss();
            readKiaHomePosition();
        });
        if (prefs.contains("homeLat")) {
            addButton(form, t(R.string.clear_home_location), false, () -> new AlertDialog.Builder(this)
                .setTitle(t(R.string.delete_home_location))
                .setMessage(t(R.string.home_only_time_slots_will_be))
                .setNegativeButton(t(R.string.cancel), null).setPositiveButton(t(R.string.clear), (child, option) -> {
                    prefs.edit().remove("homeLat").remove("homeLon").remove("homeSource").apply();
                    dialog.dismiss();
                }).show());
        }
        dialog.show();
    }

    private void requestPhonePosition() {
        if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION},
                LOCATION_PERMISSION);
            return;
        }
        var manager = getSystemService(android.location.LocationManager.class);
        if (Build.VERSION.SDK_INT >= 28 && !manager.isLocationEnabled()) {
            new AlertDialog.Builder(this).setTitle(t(R.string.location_is_off))
                .setMessage(t(R.string.turn_on_location_on_your_samsung))
                .setNegativeButton(t(R.string.close), null).setPositiveButton(t(R.string.location_settings), (dialog, option) ->
                    openFromPlanner(new Intent(Settings.ACTION_LOCATION_SOURCE_SETTINGS))).show();
            return;
        }
        var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.find_phone_location))
            .setMessage(t(R.string.wait_for_an_accurate_location)).setNegativeButton(t(R.string.cancel), null).show();
        pendingGpsDialog = dialog;
        var lookup = new PhonePosition(manager, handler, fix -> {
            if (!dialog.isShowing() || isDestroyed()) return;
            dialog.dismiss();
            if (fix == null) {
                new AlertDialog.Builder(this).setTitle(t(R.string.location_not_yet_accurate_enough))
                    .setMessage(t(R.string.try_near_a_window_or_outside))
                    .setNegativeButton(t(R.string.close), null).setPositiveButton(t(R.string.search_again), (window, option) ->
                        requestPhonePosition()).show();
                return;
            }
            confirmHomePosition(fix.getLatitude(), fix.getLongitude(), "phone",
                t(R.string.phone_location_found_accurate_to_approx) + Math.round(fix.getAccuracy()) + t(R.string.meters));
        });
        dialog.setOnDismissListener(ignored -> {
            lookup.cancel();
            if (pendingGpsDialog == dialog) pendingGpsDialog = null;
        });
        lookup.start();
    }

    private void readKiaHomePosition() {
        if (showKiaPause()) return;
        var wait = new AlertDialog.Builder(this).setTitle(t(R.string.home_location))
            .setMessage(t(R.string.pick_up_car_location)).setNegativeButton(t(R.string.cancel), null).show();
        KiaCloud.WORKER.execute(() -> {
            var location = KiaCloud.readHomePosition(getApplicationContext());
            runOnUiThread(() -> {
                if (!wait.isShowing() || isDestroyed()) return;
                wait.dismiss();
                if (location == null) {
                    new AlertDialog.Builder(this).setTitle(t(R.string.no_recent_kia_car_location))
                        .setMessage(t(R.string.you_can_save_your_home_location))
                        .setNegativeButton(t(R.string.close), null).setPositiveButton(t(R.string.use_phone_location), (dialog, option) ->
                            requestPhonePosition()).show();
                } else {
                    confirmHomePosition(location[0], location[1], "kia", t(R.string.kia_has_returned_a_recent_car));
                }
            });
        });
    }

    private void confirmHomePosition(double latitude, double longitude, String source, String hint) {
        new AlertDialog.Builder(this).setTitle(t(R.string.save_as_home_location))
            .setMessage(hint + t(R.string.the_home_location_is_stored_on))
            .setNegativeButton(t(R.string.cancel), null).setPositiveButton(t(R.string.save), (dialog, option) -> {
                prefs.edit().putLong("homeLat", Double.doubleToLongBits(latitude))
                    .putLong("homeLon", Double.doubleToLongBits(longitude)).putString("homeSource", source).apply();
                Toast.makeText(this, t(R.string.home_location_saved_2), Toast.LENGTH_SHORT).show();
            }).show();
    }

    private void editSeasons() {
        var form = paddedForm();
        var active = heatingChoice(form, t(R.string.automatically_switch_by_date), prefs.getBoolean("seasonalProfile", false));
        String[] names = new String[ClimateProfiles.COUNT];
        for (int index = 0; index < names.length; index++) names[index] = ClimateProfiles.get(prefs, index).name();
        int[] dates = {prefs.getInt("summerDate", 401), prefs.getInt("winterDate", 1001)};
        var summer = choicePicker(form, t(R.string.profile_from_the_first_date), names, prefs.getInt("summerProfile", 1));
        var fromSummer = addButton(form, monthDayLabel(dates[0]), false, () -> {});
        var winter = choicePicker(form, t(R.string.profile_from_the_second_date), names, prefs.getInt("winterProfile", 0));
        var fromWinter = addButton(form, monthDayLabel(dates[1]), false, () -> {});
        fromSummer.setOnClickListener(view -> chooseMonthDay(dates[0], selected -> {
            dates[0] = selected;
            set(fromSummer, monthDayLabel(selected));
        }));
        fromWinter.setOnClickListener(view -> chooseMonthDay(dates[1], selected -> {
            dates[1] = selected;
            set(fromWinter, monthDayLabel(selected));
        }));
        form.addView(text(t(R.string.starts_with_their_own_profile_retain), 13, MUTED, false));
        var body = new ScrollView(this);
        body.addView(form);
        var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.profiles_per_season)).setView(body)
            .setNegativeButton(t(R.string.cancel), null).setPositiveButton(t(R.string.save), null).create();
        dialog.setOnShowListener(ignored -> styleDialogAction(dialog).setOnClickListener(view -> {
            if (active.isChecked() && dates[0] == dates[1]) {
                Toast.makeText(this, t(R.string.choose_two_different_changeover_dates), Toast.LENGTH_LONG).show();
                return;
            }
            prefs.edit().putBoolean("seasonalProfile", active.isChecked()).putInt("summerDate", dates[0])
                .putInt("winterDate", dates[1]).putInt("summerProfile", summer.getSelectedItemPosition())
                .putInt("winterProfile", winter.getSelectedItemPosition()).apply();
            ClimateWidget.refresh(this);
            refresh();
            dialog.dismiss();
        }));
        dialog.show();
    }

    private static String monthDayLabel(int code) {
        return LocalDate.of(2000, code / 100, code % 100).format(DateTimeFormatter.ofPattern("d MMMM", AppLanguage.locale()));
    }

    private void chooseMonthDay(int selected, java.util.function.IntConsumer result) {
        new DatePickerDialog(this, (view, year, month, day) -> result.accept((month + 1) * 100 + day),
            LocalDate.now().getYear(), selected / 100 - 1, selected % 100).show();
    }

    private boolean biometricAvailable() {
        return Build.VERSION.SDK_INT >= 30 && getSystemService(android.hardware.biometrics.BiometricManager.class)
            .canAuthenticate(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG)
            == android.hardware.biometrics.BiometricManager.BIOMETRIC_SUCCESS;
    }

    private void authenticate(String title, Runnable command) {
        if (!prefs.getBoolean("requireBiometric", false)) {
            command.run();
            return;
        }
        if (Build.VERSION.SDK_INT < 30 || !biometricAvailable()) {
            Toast.makeText(this, t(R.string.biometrics_are_not_available_check_your), Toast.LENGTH_LONG).show();
            return;
        }
        new android.hardware.biometrics.BiometricPrompt.Builder(this).setTitle(title)
            .setAllowedAuthenticators(android.hardware.biometrics.BiometricManager.Authenticators.BIOMETRIC_STRONG)
            .setNegativeButton(t(R.string.cancel), getMainExecutor(), (dialog, which) -> {})
            .build().authenticate(new android.os.CancellationSignal(), getMainExecutor(),
                new android.hardware.biometrics.BiometricPrompt.AuthenticationCallback() {
                    @Override public void onAuthenticationSucceeded(
                            android.hardware.biometrics.BiometricPrompt.AuthenticationResult result) {
                        if (!isFinishing() && !isDestroyed()) command.run();
                    }
                });
    }

    private void pickCalendar(java.util.function.LongConsumer selected) {
        if (checkSelfPermission(Manifest.permission.READ_CALENDAR) != android.content.pm.PackageManager.PERMISSION_GRANTED) {
            calendarPermissionGranted = () -> pickCalendar(selected);
            requestPermissions(new String[]{Manifest.permission.READ_CALENDAR}, CALENDAR_PERMISSION);
            return;
        }
        var wait = new AlertDialog.Builder(this).setTitle(t(R.string.departure_time_from_agenda))
            .setMessage(t(R.string.pick_up_appointments)).setNegativeButton(t(R.string.cancel), null).show();
        new Thread(() -> {
            var labels = new ArrayList<String>();
            var times = new ArrayList<Long>();
            long now = System.currentTimeMillis();
            String[] fields = {"begin", "title", "allDay"};
            try (var records = android.provider.CalendarContract.Instances.query(getContentResolver(), fields,
                    now, now + 21L * 24 * ClimateEnergy.HOUR)) {
                while (records != null && labels.size() < 60 && records.moveToNext()) {
                    long start = records.getLong(0);
                    if (start <= now || records.getInt(2) != 0) continue;
                    times.add(start);
                    labels.add(format(start, "EEE d MMM HH:mm") + " · " + (records.isNull(1) ? t(R.string.appointment) : records.getString(1)));
                }
            } catch (RuntimeException ignored) {
                // The calendar provider or permission can disappear while it opens.
            }
            runOnUiThread(() -> {
                if (!wait.isShowing() || isDestroyed()) return;
                wait.dismiss();
                if (labels.isEmpty()) {
                    new AlertDialog.Builder(this).setTitle(t(R.string.departure_time_from_agenda))
                        .setMessage(t(R.string.no_visible_appointments_with_a_start))
                        .setPositiveButton(t(R.string.close), null).show();
                } else {
                    new AlertDialog.Builder(this).setTitle(t(R.string.choose_an_appointment))
                        .setItems(labels.toArray(new String[0]), (dialog, index) -> selected.accept(times.get(index)))
                        .setNegativeButton(t(R.string.cancel), null).show();
                }
            });
        }, "kia-calendar").start();
    }

    @Override public void onRequestPermissionsResult(int request, String[] permissions, int[] result) {
        super.onRequestPermissionsResult(request, permissions, result);
        if (request == LOCATION_PERMISSION) {
            if (checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == android.content.pm.PackageManager.PERMISSION_GRANTED) {
                requestPhonePosition();
            } else {
                new AlertDialog.Builder(this).setTitle(t(R.string.accurate_location_needed))
                    .setMessage(t(R.string.choose_precise_location_access_to_save))
                    .setNegativeButton(t(R.string.close), null).setPositiveButton(t(R.string.app_settings), (dialog, option) ->
                        openFromPlanner(new Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
                            Uri.parse("package:" + getPackageName())))).show();
            }
            return;
        }
        if (request != CALENDAR_PERMISSION) return;
        var action = calendarPermissionGranted;
        calendarPermissionGranted = null;
        if (result.length > 0 && result[0] == android.content.pm.PackageManager.PERMISSION_GRANTED && action != null) {
            action.run();
        } else {
            Toast.makeText(this, t(R.string.calendar_access_is_required_to_choose), Toast.LENGTH_LONG).show();
        }
    }

    private void showAgenda() {
        var zone = ZoneId.systemDefault();
        long now = System.currentTimeMillis();
        long end = LocalDate.now(zone).plusDays(7).atStartOfDay(zone).toInstant().toEpochMilli();
        var rows = Planner.agenda(prefs, now, end, zone);
        var labels = new ArrayList<String>();
        for (var row : rows) {
            String label = format(row.start(), "EEEE d MMM · HH:mm") + "–" + format(row.end(), "HH:mm")
                + "\n" + row.type();
            if (row.original() > 0) label += t(R.string.wash) + format(row.original(), "EEE d MMM HH:mm");
            labels.add(label);
        }
        var dialog = new AlertDialog.Builder(this).setTitle(t(R.string.next_seven_days)).setPositiveButton(t(R.string.close), null);
        if (labels.isEmpty()) dialog.setMessage(t(R.string.no_scheduled_starts_during_this_period));
        else dialog.setItems(labels.toArray(new String[0]), null);
        dialog.show();
    }

    private void showPreflight() {
        var slot = displayedNext;
        if (slot == null) slot = Planner.next(this);
        var status = new StringBuilder();
        if (slot != null) status.append(t(R.string.planned)).append(format(slot.time(), "EEE d MMM HH:mm")).append('\n');
        status.append(KiaCloud.linked(this) && !KiaCloud.needsLink(this) ? t(R.string.kia_connect_connected) : t(R.string.connect_kia_connect));
        status.append(Planner.hasAlarmAccess(this) ? t(R.string.exact_alarms_allowed) : t(R.string.exact_alarms_are_disabled));
        long measured = Math.max(prefs.getLong("batteryTime", 0), prefs.getLong("lastClimateSample", 0));
        status.append(measured > 0 ? t(R.string.latest_car_status) + format(measured, "d MMM HH:mm") : t(R.string.no_car_status_known_yet));
        if (slot != null && Planner.homeOnly(prefs, slot, ZoneId.systemDefault())) {
            status.append(prefs.contains("homeLat") ? t(R.string.home_zone_is_checked_at_the) : t(R.string.first_set_your_home_location));
        }
        new AlertDialog.Builder(this).setTitle(t(R.string.check_next_start)).setMessage(status.toString())
            .setPositiveButton(t(R.string.close), null).setNeutralButton(t(R.string.check_connection), (dialog, which) -> checkConnection())
            .show();
    }

    private void showFailureActions(String cause) {
        String recovery = switch (cause) {
            case "AUTH" -> t(R.string.reconnect_kia);
            case "ALARM" -> t(R.string.allow_alarms);
            default -> t(R.string.check_connection);
        };
        new AlertDialog.Builder(this).setTitle(t(R.string.what_do_you_want_to_do))
            .setPositiveButton(recovery, (dialog, option) -> recoverFailure(cause))
            .setNegativeButton(t(R.string.close), null).show();
    }

    private void recoverFailure() {
        recoverFailure(prefs.getString("retryCause", ""));
    }

    private void recoverFailure(String cause) {
        if ("AUTH".equals(cause)) {
            openFromPlanner(new Intent(this, KiaAccountActivity.class));
        } else if ("ALARM".equals(cause) && !Planner.hasAlarmAccess(this) && Build.VERSION.SDK_INT >= 31) {
            openFromPlanner(new Intent(Settings.ACTION_REQUEST_SCHEDULE_EXACT_ALARM, Uri.parse("package:" + getPackageName())));
        } else {
            checkConnection();
        }
    }

    private void showMonth() {
        showMonth(java.time.YearMonth.now());
    }

    private void showMonth(java.time.YearMonth month) {
        showEnergyReport(month.atDay(1), 2);
    }

    private void choosePrivateLog() {
        try {
            var history = new JSONArray(prefs.getString("history", "[]"));
            var sessions = new java.util.LinkedHashSet<Long>();
            for (int index = 0; index < history.length(); index++) {
                var item = history.optJSONObject(index);
                if (item != null && item.optLong("time") >= System.currentTimeMillis() - Planner.HISTORY_AGE
                        && item.optLong("session") > 0) sessions.add(item.optLong("session"));
            }
            var dates = new ArrayList<>(sessions);
            if (dates.isEmpty()) {
                Toast.makeText(this, t(R.string.there_are_no_time_slots_for), Toast.LENGTH_LONG).show();
                return;
            }
            String[] labels = new String[dates.size()];
            for (int i = 0; i < labels.length; i++) labels[i] = format(dates.get(i), "EEE d MMM · HH:mm");
            new AlertDialog.Builder(this).setTitle(t(R.string.private_log_choose_a_time_period))
                .setItems(labels, (window, index) -> {
                    try {
                        pendingDiagnostic = StartLedger.safeExport(this, history, dates.get(index));
                        startActivityForResult(new Intent(Intent.ACTION_CREATE_DOCUMENT).addCategory(Intent.CATEGORY_OPENABLE)
                            .setType("application/json").putExtra(Intent.EXTRA_TITLE, "kia-klimaat-tijdvak.json"), EXPORT_DIAGNOSTIC);
                    } catch (JSONException error) {
                        Toast.makeText(this, t(R.string.failed_to_create_private_log), Toast.LENGTH_LONG).show();
                    }
                }).setNegativeButton(t(R.string.cancel), null).show();
        } catch (JSONException error) {
            Toast.makeText(this, t(R.string.no_readable_notification_log_available), Toast.LENGTH_LONG).show();
        }
    }

    private void openBackup(boolean export) {
        var intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT)
            .addCategory(Intent.CATEGORY_OPENABLE).setType("application/json");
        if (export) intent.putExtra(Intent.EXTRA_TITLE, "kia-weekplanning.json");
        startActivityForResult(intent, export ? EXPORT_PLAN : IMPORT_PLAN);
    }

    @Override protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) {
            if (request == EXPORT_DIAGNOSTIC) pendingDiagnostic = null;
            return;
        }
        Uri file = data.getData();
        if (request == EXPORT_DIAGNOSTIC) {
            if (pendingDiagnostic == null) return;
            try (var out = getContentResolver().openOutputStream(file, "wt")) {
                if (out == null) throw new java.io.IOException();
                out.write(pendingDiagnostic.getBytes(java.nio.charset.StandardCharsets.UTF_8));
                Toast.makeText(this, t(R.string.private_log_saved), Toast.LENGTH_SHORT).show();
            } catch (java.io.IOException | SecurityException error) {
                Toast.makeText(this, t(R.string.private_log_save_failed), Toast.LENGTH_LONG).show();
            } finally {
                pendingDiagnostic = null;
            }
        } else if (request == EXPORT_PLAN) {
            try (var out = getContentResolver().openOutputStream(file, "wt")) {
                if (out == null) throw new java.io.IOException();
                out.write(PlanningBackup.export(prefs).toString(2).getBytes(java.nio.charset.StandardCharsets.UTF_8));
                Toast.makeText(this, t(R.string.weekly_schedule_exported), Toast.LENGTH_SHORT).show();
            } catch (java.io.IOException | JSONException | SecurityException error) {
                Toast.makeText(this, t(R.string.save_backup_failed), Toast.LENGTH_LONG).show();
            }
        } else if (request == IMPORT_PLAN) {
            try (var in = getContentResolver().openInputStream(file)) {
                if (in == null) throw new java.io.IOException();
                var bytes = new java.io.ByteArrayOutputStream();
                byte[] buffer = new byte[4096];
                for (int length; (length = in.read(buffer)) >= 0;) {
                    if (bytes.size() + length > PlanningBackup.MAX_BYTES) throw new java.io.IOException();
                    bytes.write(buffer, 0, length);
                }
                var backup = new org.json.JSONObject(new String(bytes.toByteArray(), java.nio.charset.StandardCharsets.UTF_8));
                var restore = PlanningBackup.restore(prefs, backup);
                new AlertDialog.Builder(this).setTitle(t(R.string.reset_weekly_schedule))
                    .setMessage(backupPreview(backup))
                    .setNegativeButton(t(R.string.cancel), null).setPositiveButton(t(R.string.restore), (dialog, which) -> {
                        if (restore.commit()) {
                            Planner.schedule(this);
                            recreate();
                        } else {
                            Toast.makeText(this, t(R.string.backup_restore_failed), Toast.LENGTH_LONG).show();
                        }
                    }).show();
            } catch (java.io.IOException | JSONException | SecurityException error) {
                Toast.makeText(this, t(R.string.this_is_not_a_valid_kia), Toast.LENGTH_LONG).show();
            }
        }
    }

    private String backupPreview(org.json.JSONObject backup) throws JSONException {
        var message = new StringBuilder();
        var days = backup.getJSONArray("days");
        int changed = 0;
        for (int day = 0; day < DAYS.length; day++) {
            var incoming = days.getJSONObject(day);
            var slots = incoming.getJSONArray("slots");
            var previous = new ArrayList<String>();
            var next = new ArrayList<String>();
            boolean different = Planner.dayEnabled(prefs, day) != incoming.getBoolean("enabled");
            for (int index = 0; index < slots.length(); index++) {
                var before = readSlot(day, index);
                var after = slots.getJSONObject(index);
                int time = after.getInt("clock");
                int duration = after.getInt("duration");
                boolean ready = after.getBoolean("ready");
                boolean enabled = after.getBoolean("enabled");
                if ((duration > 0 || before.duration() > 0) && (time != before.start() || duration != before.duration()
                        || ready != before.ready() || enabled != before.enabled() || after.getInt("profile") != before.profile()
                        || after.getInt("heat") != before.heating()
                        || after.optBoolean("homeOnly") != before.homeOnly())) different = true;
                if (before.duration() > 0) previous.add((before.ready() ? t(R.string.done) : "") + clock(before.start())
                    + " (" + before.duration() + t(R.string.min) + (before.enabled() ? "" : t(R.string.out)) + ")");
                if (duration > 0) next.add((ready ? t(R.string.done) : "") + clock(time)
                    + " (" + duration + t(R.string.min) + (enabled ? "" : t(R.string.out)) + ")");
            }
            if (different) {
                changed++;
                String previousLabel = previous.isEmpty() ? t(R.string.empty) : String.join(" · ", previous);
                String nextLabel = next.isEmpty() ? t(R.string.empty) : String.join(" · ", next);
                message.append(DAYS[day]).append(": ").append(previousLabel);
                if (!previousLabel.equals(nextLabel)) message.append(" → ").append(nextLabel);
                else if (Planner.dayEnabled(prefs, day) == incoming.getBoolean("enabled"))
                    message.append(t(R.string.time_slot_options_changed));
                if (Planner.dayEnabled(prefs, day) != incoming.getBoolean("enabled"))
                    message.append(incoming.getBoolean("enabled") ? t(R.string.day_becomes_active) : t(R.string.day_is_plotted));
                message.append('\n');
            }
        }
        if (changed == 0) message.append(t(R.string.no_differences_in_time_periods));
        var profiles = backup.getJSONArray("profiles");
        message.append(t(R.string.profiles_to_recover));
        for (int index = 0; index < profiles.length(); index++) {
            var saved = profiles.getJSONObject(index);
            message.append(ClimateProfiles.get(prefs, index).name()).append(" → ")
                .append(ClimateProfiles.displayName(index, saved.getString("name")))
                .append(" · ").append(temperatureLabel(saved.getInt("temperature"))).append('\n');
        }
        message.append(t(R.string.temporary_weekly_deviations_are_canceled));
        return message.toString();
    }

    private void openFromPlanner(Intent intent) {
        startActivity(intent.addFlags(Intent.FLAG_ACTIVITY_NO_USER_ACTION));
    }

    private void allowAlerts() {
        if (Build.VERSION.SDK_INT >= 33 && (!prefs.getBoolean("askedAlerts", false)
                || shouldShowRequestPermissionRationale(Manifest.permission.POST_NOTIFICATIONS))) {
            prefs.edit().putBoolean("askedAlerts", true).apply();
            requestPermissions(new String[]{Manifest.permission.POST_NOTIFICATIONS}, 4);
        } else {
            openFromPlanner(new Intent(Settings.ACTION_APP_NOTIFICATION_SETTINGS)
                .putExtra(Settings.EXTRA_APP_PACKAGE, getPackageName()));
        }
    }

    private void refresh() {
        presentationDirty = false;
        long presentationNow = System.currentTimeMillis();
        nextPresentationRefresh = presentationNow + 15_000;
        long deadline = Planner.cycleEnd(this);
        if (deadline > presentationNow) nextPresentationRefresh = Math.min(nextPresentationRefresh, deadline);
        long windowDeadline = Planner.activeEnd(this, presentationNow);
        if (windowDeadline > presentationNow) nextPresentationRefresh = Math.min(nextPresentationRefresh, windowDeadline);
        if (section == 1) refreshWindows();
        if (screenDate != null) set(screenDate, format(System.currentTimeMillis(), "EEE d MMM") + "\n" + format(System.currentTimeMillis(), "HH:mm"));
        boolean linked = KiaCloud.linked(this);
        boolean needsLink = KiaCloud.needsLink(this);
        boolean alarms = Planner.hasAlarmAccess(this);
        long now = System.currentTimeMillis();
        long end = Planner.activeEnd(this, now);
        long cycleEnd = Planner.cycleEnd(this);
        boolean manual = prefs.getLong("manualEnd", 0) > now;
        boolean combined = Planner.isCombined(prefs, now);
        boolean onceActive = Planner.onceActive(prefs, now);
        long onceStart = prefs.getLong("onceStart", 0);
        int mode = selectedMode >= 0 ? selectedMode : onceActive || onceStart > now ? 1
            : !manual && end > now ? 2 : 0;
        renderMode(mode);
        long startCheckAt = prefs.getLong("startCheckAt",0);
        boolean checkingStart = startCheckAt > 0 && now >= startCheckAt && now-startCheckAt < 3*Schedule.MINUTE;
        boolean manualStop = Planner.manuallyStopped(prefs);
        boolean stopPending = prefs.getLong("stopVehiclePending", 0) > now;
        boolean running = cycleEnd > now && !manualStop;
        boolean monitoring = prefs.getLong("monitoringStart", 0) > 0 && end > now;
        boolean vehicleStillOn = monitoring && prefs.getBoolean("observedClimateOn", false)
            && now - prefs.getLong("lastClimateSample", 0) <= 3 * Schedule.MINUTE;
        boolean external = linked && Planner.externalClimateActive(prefs, now);
        boolean awaiting = Planner.awaitingConfirmation(this, now);
        boolean unconfirmed = prefs.getLong("unconfirmedHold", 0) > now;
        long observationAt = prefs.getLong("climateObservedAt", 0);
        var observation = CockpitState.observation(observationAt, prefs.getBoolean("climateObservedOn", false), now);
        String observedLabel = switch (observation) {
            case FRESH_ON -> t(R.string.climate_active);
            case FRESH_OFF -> t(R.string.climate_off);
            case STALE_ON -> t(R.string.audit_last_on);
            case STALE_OFF -> t(R.string.audit_last_off);
            case UNKNOWN -> t(R.string.climate_status_unknown);
        };
        set(overall, manualStop && (stopPending || KiaStartService.stopInProgress())
            ? (KiaStartService.stopInProgress() ? t(R.string.stopping_climate) : t(R.string.stop_not_attached))
            : running || vehicleStillOn ? t(R.string.climate_active) : awaiting ? t(R.string.wait_for_kia)
            : external ? t(R.string.climate_control_already_active)
            : unconfirmed ? t(R.string.climate_status_unknown) : end > now ? t(R.string.period_active) : observedLabel);
        boolean ownClimate = running || vehicleStillOn;
        boolean activeClimate = ownClimate || (external && !stopPending && !awaiting);
        var temperature = ClimateIndicator.read(prefs, now, ownClimate);
        updateClimateIcon(temperature, activeClimate);
        String outside = t(R.string.outside) + dashboardTemperature(temperature.outdoor());
        if (temperature.measured() > 0) {
            outside += "\n" + (temperature.weather() ? t(R.string.weather) : "Kia ") + format(temperature.measured(), "HH:mm");
        } else {
            var last = ClimateIndicator.lastOutdoor(prefs, now);
            if (last != null) {
                boolean today = localDate(last.measured()).equals(localDate(now));
                outside = t(R.string.outside) + dashboardTemperature(last.value()) + "\n"
                    + t(R.string.obsolete) + (last.weather() ? t(R.string.again) : "Kia ")
                    + format(last.measured(), today ? "HH:mm" : "d MMM HH:mm");
            }
        }
        set(outsideTemperature, outside);
        set(windshieldSetting, t(R.string.windshield_defrost_2) + windshieldLabel(Planner.defaultHeat(prefs),
            prefs.getInt("windshieldThreshold", ClimateProfiles.DEFAULT_THRESHOLD)) + "  ›");
        int seasonal = ClimateRules.profile(prefs, now, ZoneId.systemDefault());
        String general = prefs.getBoolean("seasonalProfile", false) && seasonal >= 0
            ? ClimateProfiles.get(prefs, seasonal).name() + t(R.string.season) : generalProfileName();
        set(generalProfileSetting, t(R.string.general_climate_profile_2) + general + "  ›");
        double defaultTarget = Planner.climateOptions(prefs, null, ZoneId.systemDefault()).temperature() / 2.0;
        double target = activeClimate ? temperature.target() : defaultTarget;
        set(targetTemperature, t(R.string.set) + dashboardTemperature(target));
        set(effectiveProfile, compactClimateSummary(Planner.climateOptions(prefs, null, ZoneId.systemDefault()))+"  ›");
        effectiveProfile.setVisibility(activeClimate || awaiting ? View.GONE : View.VISIBLE);
        set(statusDetail, external && !running && !awaiting && !stopPending ? t(R.string.remaining_time_unknown)
            : activeClimate ? switch(temperature.mode()) {
                case HEATING -> t(R.string.probably_heating);
                case COOLING -> t(R.string.probably_refrigerate);
                case UNKNOWN -> t(R.string.heating_or_cooling_unknown);
            } : "");
        if (!activeClimate && !awaiting && !stopPending && observation != CockpitState.Observation.UNKNOWN)
            set(statusDetail, "Kia · " + format(observationAt, "d MMM HH:mm"));
        if(checkingStart) set(statusDetail,"");
        statusDetail.setVisibility(statusDetail.length() == 0 ? View.GONE : View.VISIBLE);
        boolean showWindow = !manualStop && end > now && Planner.hasConfirmedWindow(this, end);
        clocks.setVisibility(running || showWindow ? View.VISIBLE : View.GONE);
        windowMetric.setVisibility(showWindow ? View.VISIBLE : View.GONE);
        cycleMetric.setVisibility(running ? View.VISIBLE : View.GONE);
        clockDivider.setVisibility(showWindow && running && !stackControls() ? View.VISIBLE : View.GONE);
        String windowTime = showWindow ? countdown(end - now) : "";
        float clockSize = windowTime.length() >= 7 ? 37 : 53;
        if (windowClock.getTag() == null || !windowClock.getTag().equals(clockSize)) {
            windowClock.setTextSize(clockSize);
            windowClock.setTag(clockSize);
        }
        set(windowClock, windowTime);
        set(windowLabel, combined ? t(R.string.combined_period) : onceActive ? t(R.string.one_time_period) : t(R.string.time_slot_remaining));
        set(cycleClock, running ? countdown(cycleEnd - now) : "");
        long windowStart = onceActive ? onceStart : manual ? prefs.getLong("manualFirst", 0)
            : prefs.getLong("activeSession", 0);
        if (showWindow && windowStart > 0 && end > windowStart) {
            timeline.setVisibility(View.VISIBLE);
            timeline.update(windowStart, end, now);
        } else {
            timeline.setVisibility(View.GONE);
        }
        float remaining = showWindow && end > windowStart ? Math.max(0, Math.min(1, (float)(end-now)/(end-windowStart)))
            : running ? Math.max(0, Math.min(1, (float)(cycleEnd-now)/Schedule.INTERVAL)) : 0;
        gauge.setProgress(remaining, running || showWindow);
        gauge.setCompact(!running && !showWindow);
        overall.setTextSize(!running && !showWindow ? 16 : 18);
        gaugeHint.setTextSize(28);
        if(checkingStart) set(overall,t(R.string.cockpit_checking_battery));
        int confirmed = prefs.getInt("activeConfirmedCycles",0);
        int planned = Schedule.cycleCount(prefs.getLong("activeSession",0),prefs.getLong("activeEnd",0));
        gaugeCount.setVisibility(showWindow && planned>0 ? View.VISIBLE : View.GONE);
        set(gaugeCount,confirmed+t(R.string.of)+planned+t(R.string.cycles_confirmed));
        gaugeHint.setVisibility(awaiting || checkingStart ? View.VISIBLE : View.GONE);
        set(gaugeHint, awaiting || checkingStart ? "…" : dashboardTemperature(target));
        long kiaResume = KiaBackoff.until(prefs);
        boolean kiaPaused = kiaResume > now;
        long remainingCooldown = Planner.cooldownEnd(this) - now;
        boolean confirmedStart = prefs.getLong("lastStart", 0) > 0
            && prefs.getLong("confirmedStart", 0) >= prefs.getLong("lastStart", 0);
        boolean separateCooldown = !monitoring && (!running || Planner.cooldownEnd(this) > cycleEnd + 1_000);
        cooldown.setVisibility(kiaPaused || (separateCooldown && remainingCooldown > 0 && (confirmedStart || !awaiting))
            ? View.VISIBLE : View.GONE);
        set(cooldown, kiaPaused ? t(R.string.kia_automatic_control_paused_until) + KiaBackoff.resumeLabel(kiaResume)
            : Planner.manualRestartAvailable(prefs, now) ? t(R.string.you_can_start_it_manually_immediately)
            : confirmedStart && !manualStop ? t(R.string.new_start_in_at_least) + countdown(Math.max(0, remainingCooldown))
            : t(R.string.new_order_possible) + format(Planner.nextAllowedStart(this), "HH:mm"));
        var next = Planner.next(this);
        boolean ready = linked && !needsLink && alarms;
        long nextStart = ready && next != null ? Math.max(next.time(), Planner.nextAllowedStart(this)) : 0;
        boolean continuation = ready && monitoring && Planner.remainingCycles(prefs) > 0;
        if (continuation) nextStart = running && !kiaPaused ? cycleEnd + 15_000 : 0;
        displayedNext = ready && !continuation ? next : null;
        boolean actionable = displayedNext != null && (Planner.upcomingWeekly(prefs, displayedNext, now)
            || t(R.string.one_time_start).equals(Planner.startType(prefs, displayedNext)));
        changeNext.setVisibility(actionable ? View.VISIBLE : View.GONE);
        skipNext.setVisibility(actionable ? View.VISIBLE : View.GONE);
        var forecast = displayedNext != null ? upcomingClimateDetails(displayedNext, temperature) : "";
        set(nextPreview, forecast);
        nextPreviewCard.setVisibility(forecast.isEmpty() ? View.GONE : View.VISIBLE);
        if (android.os.SystemClock.elapsedRealtime() >= undoUntil) undoChange = null;
        undoBar.setVisibility(undoChange == null ? View.GONE : View.VISIBLE);
        long pausedUntil = prefs.getLong(WeeklyAdjustment.PAUSE, 0);
        set(pauseButton, pausedUntil > now ? t(R.string.paused_until) + format(pausedUntil, "EEE d MMM HH:mm") : t(R.string.pause_weekly_planning));
        String nextType = continuation ? t(R.string.next_cycle) : Planner.startType(prefs, next);
        nextView.setVisibility(nextStart > 0 ? View.VISIBLE : View.GONE);
        set(nextView, nextStart > 0 ? format(nextStart, "HH:mm") : "");
        set(nextDay, !linked || needsLink ? t(R.string.link_kia_connect) : !alarms ? t(R.string.exact_alarms_needed)
            : nextStart > 0 ? nextType + "\n" + format(nextStart, "EEE d MMM")
            : continuation ? (kiaPaused ? t(R.string.wait_for_the_end_of_the) : t(R.string.next_cycle_awaits_kia))
            : mode == 2 && (pausedUntil > now || !prefs.getBoolean("enabled", false))
                ? t(R.string.weekly_planning_paused) : t(R.string.no_start_planned));
        String step = checkingStart ? t(R.string.cockpit_checking_battery) : awaiting ? t(R.string.wait_for_confirmation_from_kia)
            : stopPending && !kiaPaused ? t(R.string.wait_for_stop_confirmation_from_kia)
            : stopPending ? t(R.string.stop_not_confirmed_by_kia)
            : monitoring && kiaPaused ? t(R.string.climate_control_temporarily_paused)
            : monitoring && Planner.remainingCycles(prefs) > 0 ? t(R.string.the_planner_checks_kia_around_the)
            : monitoring ? t(R.string.last_cycle_the_scheduler_checks_the)
            : unconfirmed ? t(R.string.kia_has_not_yet_confirmed_the)
            : !activeClimate && end <= now && now - prefs.getLong("finishedOnUnlock", 0) < 15 * Schedule.MINUTE
                ? t(R.string.completed_after_unlocking_or_switching_on) : "";
        if(running && !checkingStart && !awaiting && now-prefs.getLong("confirmedStart",0)>=0 && now-prefs.getLong("confirmedStart",0)<60_000)
            step=t(R.string.cockpit_start_confirmed);
        set(liveStep, step);
        liveStep.setVisibility(step.isEmpty() ? View.GONE : View.VISIBLE);
        boolean canStop = linked && (running || external || awaiting || unconfirmed || end > now
            || prefs.getLong("stopVehiclePending", 0) > now);
        manualButton.setVisibility(mode == 0 && !(canStop && ready) ? View.VISIBLE : View.GONE);
        manualButton.setEnabled(!checkingStart && !awaiting && (!manual || !ready));
        set(manualButton, ready ? t(R.string.start_manually) : t(R.string.to_settings));
        stopButton.setVisibility(canStop ? View.VISIBLE : View.GONE);
        stopButton.setEnabled(!KiaStartService.stopInProgress());
        set(stopButton, KiaStartService.stopInProgress() ? t(R.string.stopping_climate) : t(R.string.stop));
        onceButton.setVisibility(mode == 1 ? View.VISIBLE : View.GONE);
        weeklyAction.setVisibility(mode == 2 ? View.VISIBLE : View.GONE);
        onceButton.setEnabled(!onceActive);
        set(onceButton, onceActive ? t(R.string.one_time_period_is_running) : onceStart > now
            ? t(R.string.one_off) + format(onceStart, "d MMM HH:mm") : t(R.string.plan_once));
        int percentage = prefs.getInt("battery", -1);
        long measured = prefs.getLong("batteryTime", 0);
        set(battery, percentage < 0 ? t(R.string.unknown) : percentage + "%");
        long batteryFetchAt = prefs.getLong("batteryFetchAt",0);
        boolean fetchingBattery = batteryBusy || (batteryFetchAt>0 && now>=batteryFetchAt && now-batteryFetchAt<3*Schedule.MINUTE);
        boolean staleBattery = measured>0 && now-measured>60*Schedule.MINUTE;
        String batteryDetail = fetchingBattery ? t(R.string.collect_battery) : measured > 0
            ? t(R.string.measured) + format(measured, "d MMM HH:mm") : t(R.string.no_measurement);
        if(staleBattery && !fetchingBattery) batteryDetail += "\n"+t(R.string.cockpit_battery_stale);
        set(batteryMeasured, batteryDetail);
        batteryMeasured.setTextColor(staleBattery && !fetchingBattery ? 0xffffb747 : MUTED);
        batteryTile.setEnabled(linked && !needsLink && !fetchingBattery);
        batteryTile.setContentDescription(t(R.string.traction_battery_3) + (percentage < 0 ? t(R.string.unknown_2) : percentage + t(R.string.percent))
            + ", " + batteryDetail + t(R.string.refresh_battery_status));
        extendAction.setVisibility(!manualStop && showWindow && prefs.getInt("activeConfirmedCycles", 0) > 0
            ? View.VISIBLE : View.GONE);
        extensionRow.setVisibility(extendAction.getVisibility());
        repeatAction.setVisibility(mode == 0 && !canStop && ready && prefs.contains("previousManualMinutes") ? View.VISIBLE : View.GONE);
        preflightAction.setVisibility(displayedNext == null ? View.GONE : View.VISIBLE);
        nextPreviewCard.setVisibility(View.VISIBLE);
        if (section == 2) refreshSettingsSummaries();
        boolean showAccountDetails = accountExpanded || !linked || needsLink || !alarms;
        set(accountState, needsLink ? t(R.string.re_pairing_required) : linked
            ? t(R.string.linked) + prefs.getString("kiaModel", "e-Niro") + (showAccountDetails ? "   ▴" : "   ›")
            : t(R.string.kia_connect_not_yet_linked));
        accountDetails.setVisibility(showAccountDetails ? View.VISIBLE : View.GONE);
        if (Build.VERSION.SDK_INT >= 30) {
            accountState.setStateDescription(showAccountDetails ? t(R.string.expanded) : t(R.string.collapsed));
        }
        set(accountButton, linked ? t(R.string.relink_kia_account) : t(R.string.link_kia_account));
        unlink.setVisibility(linked ? View.VISIBLE : View.GONE);
        alarmPermission.setVisibility(alarms ? View.GONE : View.VISIBLE);
        boolean alertsWanted = prefs.getBoolean("notifyDepartureDelay", false) || prefs.getBoolean("notifyWindowEnd", true)
            || prefs.getBoolean("notifyStartLimit", true) || prefs.getBoolean("notifyStartFailure", true);
        alertPermission.setVisibility(!WindowAlerts.permitted(this) ? View.VISIBLE : View.GONE);
        set(notificationState, t(R.string.audit_notifications_state) + " · "
            + t(WindowAlerts.permitted(this) ? R.string.allowed : R.string.disabled));
        set(access, alarms ? t(R.string.exact_alarms_are_allowed) : t(R.string.exact_alarms_require_permission));
        refreshHistory();
    }

    private static String readableDuration(int minutes) {
        return minutes<60?minutes+" min":String.format(AppLanguage.locale(),t(R.string.audit_duration_hours),minutes/60,minutes%60);
    }

    private void quickDuration(LinearLayout form, NumberPicker picker, Runnable changed) {
        var row=new LinearLayout(this);
        row.setOrientation(stackControls()?LinearLayout.VERTICAL:LinearLayout.HORIZONTAL);
        form.addView(row,-1,-2);
        Button[] choices=new Button[3];
        var more=addButton(form,"",false,()->{});
        picker.setVisibility(View.GONE);form.addView(picker,-1,dp(140));
        Runnable update=()->{
            int selected=pickedDuration(picker);
            for(int i=0;i<choices.length;i++) if(choices[i]!=null) {
                styleButton(choices[i],selected==(i+1)*15,8);
                choices[i].setSelected(selected==(i+1)*15);
            }
            set(more,t(R.string.audit_more_duration)+" · "+readableDuration(selected)+"  "+(picker.getVisibility()==View.VISIBLE?"⌃":"⌄"));
            changed.run();
        };
        for(int i=0;i<choices.length;i++) {
            int minutes=(i+1)*15;
            choices[i]=addButton(row,minutes+" min",false,()->{
                String[] values=picker.getDisplayedValues();
                for(int n=0;n<values.length;n++) if(values[n].equals(Integer.toString(minutes))) picker.setValue(n);
                picker.setVisibility(View.GONE);update.run();
            });
            choices[i].setMinWidth(0);choices[i].setMinimumWidth(0);
            choices[i].setLayoutParams(row.getOrientation()==LinearLayout.VERTICAL
                ?new LinearLayout.LayoutParams(-1,dp(48)):new LinearLayout.LayoutParams(0,dp(48),1));
        }
        more.setOnClickListener(v->{picker.setVisibility(picker.getVisibility()==View.VISIBLE?View.GONE:View.VISIBLE);update.run();});
        picker.setOnValueChangedListener((v,a,b)->update.run());update.run();
    }

    private void showRefreshNotice(String message) {
        set(refreshNotice, message); refreshNotice.setVisibility(View.VISIBLE);
    }

    private void explainStartRequirements() {
        boolean account = !KiaCloud.linked(this) || KiaCloud.needsLink(this);
        new AlertDialog.Builder(this).setTitle(t(R.string.audit_requirements))
            .setMessage(t(account ? R.string.link_kia_connect : R.string.exact_alarms_require_permission))
            .setNegativeButton(t(R.string.cancel),null)
            .setPositiveButton(t(account ? R.string.to_settings : R.string.allow_exact_alarms),(d,w) -> {
                showSection(2);
                var body=settingsBodies.get("Kia Connect"); body.setVisibility(View.VISIBLE);
                accountExpanded=true; refresh();
                if(!account) alarmPermission.performClick();
            }).show();
    }

    private long nextWeeklyTime(int day, int minutes, int duration, boolean ready) {
        var zone=ZoneId.systemDefault();
        var date=LocalDate.now(zone).with(java.time.DayOfWeek.MONDAY).plusDays(day);
        var moment=date.atStartOfDay().plusMinutes(minutes-(ready?duration:0)).atZone(zone);
        if(moment.toInstant().toEpochMilli()<System.currentTimeMillis()) moment=moment.plusWeeks(1);
        return moment.toInstant().toEpochMilli();
    }

    private String compactClimateSummary(Planner.ClimateOptions options) {
        return (options.profile()<0?t(R.string.standard_heating):ClimateProfiles.get(prefs,options.profile()).name())
            + " · "+temperatureLabel(options.temperature())
            + (options.customHeat()?"\n"+t(R.string.own_heating):"");
    }

    private String climateSummary(Planner.ClimateOptions options) {
        String name=options.profile()<0?t(R.string.standard_heating):ClimateProfiles.get(prefs,options.profile()).name();
        if(options.customHeat()) name+=" · "+t(R.string.own_heating);
        String details=name+" · "+temperatureLabel(options.temperature());
        if((options.heat() & Planner.HEAT_WHEEL)!=0) details+=" · "+t(R.string.steering_wheel_heating);
        if((options.heat() & Planner.HEAT_MIRRORS)!=0) details+=" · "+t(R.string.mirrors_and_rear_window);
        return details+"\n"+t(R.string.windshield_defrost)+" · "+windshieldLabel(options.heat(),options.threshold());
    }

    private String upcomingClimateDetails(Schedule.Slot slot, ClimateIndicator.Reading reading) {
        var options = Planner.climateOptions(prefs, slot, ZoneId.systemDefault());
        String name = options.profile() < 0 ? t(R.string.standard) : ClimateProfiles.get(prefs, options.profile()).name();
        if (options.customHeat()) name += t(R.string.own_heating);
        String rule = t(R.string.windshield) + windshieldLabel(options.heat(), options.threshold());
        if (ClimateProfiles.windshieldMode(options.heat()) == 2 && !Double.isFinite(reading.outdoor())) {
            rule += t(R.string.decision_at_start);
        }
        return Math.max(0,(slot.end()-slot.session()) / Schedule.MINUTE) + " min · " + name + " · " + temperatureLabel(options.temperature()) + "\n" + rule;
    }

    private static LocalDate localDate(long millis) {
        return Instant.ofEpochMilli(millis).atZone(ZoneId.systemDefault()).toLocalDate();
    }

    private static String dashboardTemperature(double celsius) {
        if (!Double.isFinite(celsius)) return t(R.string.unknown_2);
        return String.format(AppLanguage.locale(), celsius == Math.rint(celsius) ? "%.0f °C" : "%.1f °C", celsius);
    }

    private void updateClimateIcon(ClimateIndicator.Reading reading, boolean active) {
        int icon = active ? R.drawable.ic_ui_snow : R.drawable.ic_ui_fan;
        int tint = active ? ICE : MUTED;
        String estimate = null;
        if (active) {
            switch (reading.mode()) {
                case HEATING -> {
                    icon = R.drawable.ic_ui_flame;
                    tint = 0xffffb747;
                    estimate = t(R.string.probably_heating);
                }
                case COOLING -> estimate = t(R.string.probably_refrigerate);
                case UNKNOWN -> {
                    icon = R.drawable.ic_ui_fan;
                    tint = ACCENT;
                    estimate = t(R.string.heating_or_cooling_unknown);
                }
            }
            if (reading.weather() && reading.mode() != ClimateIndicator.Mode.UNKNOWN) estimate += " · Open-Meteo";
        }
        if (shownClimateIcon != icon) {
            shownClimateIcon = icon;
            decorate(overall, icon, tint, 23);
        }
        if (!java.util.Objects.equals(overall.getTooltipText(), estimate)) overall.setTooltipText(estimate);
        String description = estimate == null ? overall.getText().toString() : overall.getText() + " · " + estimate;
        if (!description.contentEquals(overall.getContentDescription() == null ? "" : overall.getContentDescription())) {
            overall.setContentDescription(description);
        }
    }

    private void fitHistory(LinearLayout page, LinearLayout log) {
        if (section != 3 || historyScroll.getHeight() == 0) return;
        Rect position = new Rect();
        page.offsetDescendantRectToMyCoords(log, position);
        int available = scroll.getHeight() - scroll.getPaddingTop() - scroll.getPaddingBottom()
            - position.top - historyScroll.getTop() - log.getPaddingBottom() - page.getPaddingBottom();
        int height = Math.max(dp(104), Math.min(dp(136), available));
        if (historyScroll.getLayoutParams().height == height) return;
        var size = historyScroll.getLayoutParams();
        size.height = height;
        historyScroll.setLayoutParams(size);
    }

    private void refreshHistory() {
        String records = prefs.getString("history", "[]");
        long now = System.currentTimeMillis();
        if (records.equals(shownHistory) && now < historyReloadAt) return;
        shownHistory = records;
        historyReloadAt = Long.MAX_VALUE;
        int first = historyScroll.getFirstVisiblePosition();
        View topRow = historyScroll.getChildAt(0);
        int top = topRow == null ? 0 : topRow.getTop();
        boolean scrolled = first > 0 || top < 0;
        var previous = historyAdapter.items;
        HistoryEntry anchor = scrolled && first < previous.size() ? previous.get(first) : null;

        var entries = new ArrayList<HistoryEntry>();
        long cutoff = now - Planner.HISTORY_AGE;
        try {
            var items = new JSONArray(records);
            for (int index = 0; index < items.length(); index++) {
                var item = items.optJSONObject(index);
                if (item == null) continue;
                long time = item.optLong("time", 0);
                if (time >= cutoff) entries.add(new HistoryEntry(time, item.optString("message"),
                    item.optLong("session"), item.optLong("end"), item.optBoolean("confirmed"), false,
                    item.optString("outcome"), item.optString("cause"),item.optString("event")));
            }
        } catch (JSONException ignored) {}
        if (entries.isEmpty()) {
            long last = prefs.getLong("statusTime", 0);
            if (last >= cutoff) entries.add(new HistoryEntry(last, prefs.getString("status", "")));
        }
        for (var entry : entries) {
            historyReloadAt = Math.min(historyReloadAt, entry.time() + Planner.HISTORY_AGE + 1);
        }
        HistoryEntry latest=null;
        for(var entry:entries) if(latest==null || entry.time()>latest.time()) latest=entry;
        set(latestActivity,latest==null ? t(R.string.cockpit_no_activity)
            : format(latest.time(),"EEE d MMM · HH:mm")+"\n"+eventLabel(latest.event())+latest.message());
        if (entries.isEmpty()) entries.add(new HistoryEntry(0, t(R.string.no_notifications_yet)));

        var groups = new java.util.LinkedHashMap<Long, ArrayList<HistoryEntry>>();
        for (var entry : entries) {
            if (entry.session() > 0) groups.computeIfAbsent(entry.session(), key -> new ArrayList<>()).add(entry);
        }
        var visible = new ArrayList<HistoryEntry>();
        for (var entry : entries) {
            if (entry.session() == 0) {
                visible.add(entry);
                continue;
            }
            var group = groups.remove(entry.session());
            if (group == null) continue;
            int confirmed = 0;
            long end = entry.end();
            for (var event : group) {
                if (event.confirmed()) confirmed++;
                end = Math.max(end, event.end());
            }
            boolean expanded = expandedHistory.contains(entry.session());
            boolean crossesMidnight = !localDate(entry.session()).equals(localDate(end));
            String range = format(entry.session(), "HH:mm") + " – " + format(end, crossesMidnight ? "d MMM HH:mm" : "HH:mm");
            int planned = Math.max(confirmed, Schedule.cycleCount(entry.session(), end));
            String result = historyResult(group, confirmed, planned);
            visible.add(new HistoryEntry(entry.time(), range + "\n" + result,
                entry.session(), end, false, true, "", "", ""));
            if (expanded) visible.addAll(group);
        }
        entries = visible;
        historyAdapter.items = entries;
        historyAdapter.notifyDataSetChanged();
        int position = anchor == null ? 0 : entries.indexOf(anchor);
        if (position < 0 && anchor.header()) {
            for (int index = 0; index < entries.size(); index++) {
                var entry = entries.get(index);
                if (entry.header() && entry.session() == anchor.session()) {
                    position = index;
                    break;
                }
            }
        }
        historyScroll.setSelectionFromTop(position >= 0 ? position : Math.min(first, entries.size() - 1), scrolled ? top : 0);
    }

    private static String historyResult(java.util.List<HistoryEntry> group, int confirmed, int planned) {
        for (var event : group) {
            String type = event.outcome();
            String message = event.message();
            if ("UNLOCKED".equals(type) || message.contains("auto is ontgrendeld")) return t(R.string.completed_after_unlocking);
            if ("STOPPED".equals(type) || message.equals("Lopend tijdvak geannuleerd.")) return t(R.string.terminated_manually);
            if ("RULE".equals(type)) return message;
            if ("REFUSED".equals(type) || message.contains("heeft de klimaatstart geweigerd")) return t(R.string.start_denied_by_kia);
            if ("UNCONFIRMED".equals(type) || message.equals("Geen bevestiging van de auto ontvangen."))
                return t(R.string.no_confirmation_from_kia);
            if (event.confirmed()) break;
        }
        if (planned == 1 && confirmed == 1) return t(R.string.text_1_of_1_cycle_confirmed);
        return confirmed + t(R.string.of) + planned + t(R.string.cycles_confirmed);
    }

    private static String eventLabel(String event) {
        int label=switch(event) {
            case "REQUEST" -> R.string.audit_event_request;
            case "CONFIRMATION" -> R.string.audit_event_confirmed;
            case "STATUS" -> R.string.audit_event_status;
            case "ERROR" -> R.string.audit_event_error;
            default -> 0;
        };
        return label==0?"":t(label)+" · ";
    }

    private record HistoryEntry(long time, String message, long session, long end, boolean confirmed, boolean header,
                                String outcome, String cause, String event) {
        HistoryEntry(long time, String message) { this(time, message, 0, 0, false, false, "", "", ""); }
    }

    private final class HistoryAdapter extends BaseAdapter {
        private java.util.List<HistoryEntry> items = java.util.Collections.emptyList();

        @Override public int getCount() { return items.size(); }
        @Override public HistoryEntry getItem(int position) { return items.get(position); }
        @Override public long getItemId(int position) { return position; }

        @Override public View getView(int position, View recycled, android.view.ViewGroup parent) {
            var row = recycled instanceof TextView label ? label : text("", 15, INK, false);
            var entry = getItem(position);
            String value = entry.time() == 0 ? entry.message() : entry.header()
                ? format(entry.session(), "EEE d MMM") + "  " + entry.message()
                : format(entry.time(), "EEE d MMM · HH:mm") + " · " + eventLabel(entry.event()) + entry.message();
            row.setTypeface(Typeface.DEFAULT, entry.header() ? Typeface.BOLD : Typeface.NORMAL);
            set(row, value);
            boolean expanded = entry.header() && expandedHistory.contains(entry.session());
            row.setCompoundDrawablesRelativeWithIntrinsicBounds(0, 0, entry.header()
                ? expanded ? android.R.drawable.arrow_up_float : android.R.drawable.arrow_down_float : 0, 0);
            row.setCompoundDrawablePadding(dp(12));
            if (Build.VERSION.SDK_INT >= 30) row.setStateDescription(entry.header()
                ? expanded ? t(R.string.expanded) : t(R.string.collapsed) : null);
            row.setTextColor(entry.time() == 0 ? MUTED : "ERROR".equals(entry.event()) ? 0xffffb7ad : INK);
            row.setPadding(entry.session() > 0 && !entry.header() ? dp(12) : 0, dp(9), 0, dp(9));
            return row;
        }
    }

    private void unlinkAccount() {
        ClimateEnergy.resetLearning(this);
        prefs.edit().putBoolean("enabled", false).remove("kiaModel").remove("cloudNeedsLink")
            .remove("manualStart").remove("manualFirst").remove("manualEnd")
            .remove("externalClimateSeen").remove("externalClimateChecked").remove("externalRecheckTime")
            .remove("monitoringStart").remove("monitoredContinuation").remove("observedOffFor")
            .remove("kiaStartLimitedUntil").remove("confirmedManualStopAt").remove("activeRunEnd").remove("activeConfirmedCycles")
            .remove("onceStart").remove("onceEnd")
            .remove("climateObservedAt").remove("climateObservedOn")
            .remove("doorsLocked").remove("doorsMeasuredAt").remove("locationMeasuredAt").remove("latestStartOutcome")
            .remove("latencySamples").remove("latencyAverage").remove("latencyLastSample")
            .remove("battery").remove("batteryTime").remove("climateEnvironmentTime").remove("climateOutside")
            .remove("climateVehicleTarget").remove("climateTargetRequest").remove("climateRequestedTarget")
            .remove("climateLastOutdoorTime").remove("climateLastOutdoor")
            .remove("climateWeatherCell").remove("climateWeatherReadingCell").remove("climateWeatherDegrees")
            .remove("climateWeatherTime").apply();
        enabled.setChecked(false);
        BatterySampling.updateSchedule(this);
        Planner.schedule(this);
        refresh();
        KiaCloud.WORKER.execute(() -> {
            try {
                KiaSessionStore.clear(getApplicationContext());
                Planner.note(this, t(R.string.kia_account_disconnected));
            } catch (Exception error) {
                Planner.note(this, t(R.string.the_saved_kia_session_could_not));
            }
        });
    }

    private static String clock(int minute) {
        return String.format(AppLanguage.locale(), "%02d:%02d", minute / 60, minute % 60);
    }

    private static String countdown(long millis) {
        long sec = Math.max(0, (millis + 999) / 1000);
        return sec >= 3600 ? String.format(AppLanguage.locale(), "%d:%02d:%02d", sec / 3600, sec / 60 % 60, sec % 60)
            : String.format(AppLanguage.locale(), "%02d:%02d", sec / 60, sec % 60);
    }

    private static String format(long millis, String pattern) {
        return DateTimeFormatter.ofPattern(pattern, AppLanguage.locale()).withZone(ZoneId.systemDefault())
            .format(Instant.ofEpochMilli(millis));
    }

    private static void set(TextView view, String value) {
        if (!value.contentEquals(view.getText())) view.setText(value);
    }

    private LinearLayout disclosure(LinearLayout parent, String label) {
        Button toggle = addButton(parent, label + "  ▾", false, () -> {});
        LinearLayout body = column();
        body.setVisibility(View.GONE);
        parent.addView(body);
        toggle.setOnClickListener(view -> {
            boolean open = body.getVisibility() != View.VISIBLE;
            body.setVisibility(open ? View.VISIBLE : View.GONE);
            toggle.setText(label + (open ? "  ▴" : "  ▾"));
        });
        return body;
    }

    private LinearLayout column() {
        LinearLayout layout = new LinearLayout(this);
        layout.setOrientation(LinearLayout.VERTICAL);
        return layout;
    }

    private FrameLayout withBackdrop(View content) {
        FrameLayout frame = new FrameLayout(this);
        frame.setBackgroundColor(OBSIDIAN);
        frame.addView(content, -1, -1);
        return frame;
    }

    private LinearLayout card(LinearLayout page, String title) {
        return card(page, title, false);
    }

    private GradientDrawable glassSurface(boolean prominent, int radius) {
        int[] tint = prominent ? new int[]{0xff1d2022, 0xff141719} : new int[]{0xff191c1e, 0xff121517};
        var surface = new GradientDrawable(GradientDrawable.Orientation.TOP_BOTTOM, tint);
        surface.setCornerRadius(dp(radius));
        surface.setStroke(dp(1), prominent ? 0xff666d68 : 0xff3d4340);
        return surface;
    }

    private LinearLayout card(LinearLayout page, String title, boolean prominent) {
        LinearLayout panel = column();
        panel.setPadding(0, dp(8), 0, dp(8));
        var layout = new LinearLayout.LayoutParams(-1, -2);
        layout.topMargin = dp(8);
        page.addView(panel, layout);
        if (page == sections[2] && title != null) {
            panel.setPadding(0,0,0,0);layout.topMargin=0;
            if(title.equals(t(R.string.climate_profiles)) || title.equals(t(R.string.notifications)) || title.equals("Kia Connect")
                    || title.equals(t(R.string.audit_conditions)) || title.equals(t(R.string.energy_capacity_title))) {
                String category = title.equals(t(R.string.climate_profiles)) ? t(R.string.cockpit_climate)
                    : title.equals(t(R.string.notifications)) ? t(R.string.cockpit_preferences) : title.equals(t(R.string.audit_conditions)) ? t(R.string.audit_planning_group)
                    : title.equals(t(R.string.energy_capacity_title)) ? t(R.string.audit_data_group) : t(R.string.audit_vehicle_group);
                var categoryLabel=text(category.toUpperCase(AppLanguage.locale()),11,MUTED,true);
                categoryLabel.setLetterSpacing(0.10f);categoryLabel.setPadding(dp(8),dp(16),0,dp(4));
                panel.addView(categoryLabel);
            }
            Button heading = addButton(panel, title + "  ›", false, () -> {});
            heading.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
            heading.setTextSize(15); heading.setMinHeight(dp(56));heading.setMinimumHeight(dp(56));
            heading.setPadding(dp(10),dp(10),dp(10),dp(10));
            heading.setBackground(new RippleDrawable(ColorStateList.valueOf(0x22d5fa38), null, null));
            int icon = title.equals(t(R.string.notifications)) ? R.drawable.ic_ui_bell
                : title.equals(t(R.string.standard_heating)) ? R.drawable.ic_ui_heat
                : title.equals("Kia Connect") ? R.drawable.ic_ui_link
                : title.equals(t(R.string.climate_profiles)) ? R.drawable.ic_ui_fan
                : title.equals(t(R.string.app_language)) ? R.drawable.ic_ui_language
                : title.equals(t(R.string.manual_operation)) ? R.drawable.ic_ui_shield
                : title.equals(t(R.string.backup_weekly_planning)) ? R.drawable.ic_ui_backup
                : title.equals(t(R.string.audit_conditions)) ? R.drawable.ic_ui_rules
                : title.equals(t(R.string.cockpit_support)) ? R.drawable.ic_ui_support : R.drawable.ic_ui_list;
            decorate(heading, icon, ACCENT, 20);
            var summaryText=text("",11,MUTED,false);
            summaryText.setMaxLines(2);summaryText.setEllipsize(android.text.TextUtils.TruncateAt.END);
            summaryText.setPadding(dp(40),0,dp(12),dp(10));panel.addView(summaryText);
            settingsSummaries.put(title,summaryText);
            summaryText.setOnClickListener(v -> heading.performClick());
            var body = column(); body.setPadding(dp(8), dp(4), dp(8), dp(12)); body.setVisibility(View.GONE);
            panel.addView(body);
            settingsHeadings.put(title,heading);settingsBodies.put(title,body);
            heading.setOnClickListener(view -> {
                boolean open = body.getVisibility() != View.VISIBLE;
                body.setVisibility(open ? View.VISIBLE : View.GONE);
                refreshSettingsSummaries();
            });
            divider(panel);
            return body;
        }
        if (title != null) {
            var heading = text(title, 19, INK, true); heading.setPadding(0,0,0,dp(10)); panel.addView(heading);
        }
        return panel;
    }

    private Button addButton(LinearLayout parent, String label, boolean primary, Runnable action) {
        Button button = new Button(this);
        button.setText(label);
        button.setAllCaps(false);
        button.setTextSize(15);
        styleButton(button, primary, 12);
        button.setMinHeight(dp(48));
        button.setOnClickListener(view -> action.run());
        parent.addView(button, -1, -2);
        return button;
    }

    private void styleSwitch(Switch toggle) {
        int[][] states = {new int[]{android.R.attr.state_checked}, new int[]{}};
        var track = new GradientDrawable();
        track.setColor(0xffffffff);
        track.setSize(dp(38), dp(20));
        track.setCornerRadius(dp(10));
        toggle.setTrackDrawable(track);
        toggle.setSplitTrack(false);
        toggle.setTrackTintList(new ColorStateList(states, new int[]{ACCENT, 0xff4a504d}));
        toggle.setThumbTintList(new ColorStateList(states, new int[]{0xfff2f5e6, 0xffbfc4bf}));
        toggle.setSwitchMinWidth(dp(42));
        toggle.setSwitchPadding(dp(8));
        toggle.setTextColor(INK);
    }

    private void refreshSettingsSummaries() {
        for(var entry:settingsHeadings.entrySet()) {
            String title=entry.getKey(), summary="";
            if(title.equals(t(R.string.climate_profiles))) summary=climateSummary(Planner.climateOptions(prefs,null,ZoneId.systemDefault()));
            else if(title.equals(t(R.string.standard_heating))) {
                summary=temperatureLabel(Planner.temperatureHalves(prefs))+" · "+t(R.string.windshield)
                    +windshieldLabel(Planner.defaultHeat(prefs),prefs.getInt("windshieldThreshold",ClimateProfiles.DEFAULT_THRESHOLD));
                if(prefs.getBoolean("heatWheel",false)) summary+=" · "+t(R.string.steering_wheel_heating);
                if(prefs.getBoolean("heatMirrors",false)) summary+=" · "+t(R.string.mirrors_and_rear_window);
            } else if(title.equals(t(R.string.app_language))) summary=AppLanguage.choices()[AppLanguage.selectedIndex()];
            else if(title.equals("Kia Connect")) summary=KiaCloud.needsLink(this) ? t(R.string.re_pairing_required)
                : KiaCloud.linked(this) ? t(R.string.linked)+prefs.getString("kiaModel","") : t(R.string.kia_connect_not_yet_linked);
            else if(title.equals(t(R.string.notifications))) {
                int count=0;
                for(String key:new String[]{"notifyWindowEnd","notifyPreflight","notifyExtension","notifyStartLimit","notifyStartFailure"})
                    if(prefs.getBoolean(key,true)) count++;
                if(prefs.getBoolean("notifyDepartureDelay",false)) count++;
                summary=(prefs.getBoolean("quietAlerts",false) ? t(R.string.silent_notification_mode) : count+"/6 · "+t(R.string.notifications))
                    + " · Android " + t(WindowAlerts.permitted(this) ? R.string.allowed : R.string.disabled);
            } else if(title.equals(t(R.string.energy_capacity_title))) {
                summary = String.format(AppLanguage.locale(),"%.1f kWh · ",EnergySettings.capacity(this))
                    + t(EnergySettings.confirmedCapacity(this) ? R.string.energy_capacity_confirmed : R.string.energy_capacity_assumed);
            } else if(title.equals(t(R.string.audit_conditions))) {
                int minimum=prefs.getInt("minimumUnpluggedBattery",0);
                summary=t(R.string.traction_battery)+" · "+(minimum>0 ? "> "+minimum+"%" : t(R.string.off));
                if(prefs.getBoolean("skipMild",false)) summary+=" · "+prefs.getInt("mildMin",18)+"–"+prefs.getInt("mildMax",22)+" °C";
            } else if(title.equals(t(R.string.manual_operation))) summary=t(R.string.biometric_confirmation)+" · "+t(prefs.getBoolean("requireBiometric",false)?R.string.on:R.string.off);
            boolean expanded=settingsBodies.get(title).getVisibility()==View.VISIBLE;
            String top=title+(expanded?"  ⌃":"  ›");
            set(entry.getValue(),top);
            var detail=settingsSummaries.get(title);
            set(detail,summary);detail.setVisibility(summary.isEmpty()?View.GONE:View.VISIBLE);
            entry.getValue().setMinHeight(dp(summary.isEmpty()?56:44));
            entry.getValue().setMinimumHeight(dp(summary.isEmpty()?56:44));
        }
    }

    private void selectMode(int mode) {
        selectedMode = mode;
        renderMode(mode);
        if(manualButton!=null && historyAdapter!=null) refresh();
    }

    private void renderMode(int mode) {
        styleMode(modeManual, mode == 0);
        styleMode(modeOnce, mode == 1);
        styleMode(modeWeek, mode == 2);
    }

    private void styleMode(Button button, boolean selected) {
        if (Boolean.valueOf(selected).equals(button.getTag())) return;
        button.setTag(selected);button.setSelected(selected);
        var shape = new GradientDrawable(); shape.setColor(selected ? ACCENT : android.graphics.Color.TRANSPARENT);
        shape.setCornerRadius(dp(13));
        button.setBackgroundTintList(null);
        button.setBackground(new RippleDrawable(ColorStateList.valueOf(0x33d5fa38),shape,null));
        button.setPadding(0,0,0,0);button.setTextColor(selected ? 0xff121810 : MUTED);
    }

    private void styleButton(Button button, boolean primary, int horizontalPadding) {
        styleButton(button, primary ? ACCENT : 0, horizontalPadding);
    }

    private void styleButton(Button button, int color, int horizontalPadding) {
        boolean primary = color != 0;
        GradientDrawable surface = primary ? new GradientDrawable() : new GradientDrawable(
            GradientDrawable.Orientation.TOP_BOTTOM, new int[]{0xff272c2a, 0xff171b19});
        if (color == CORAL) {
            surface.setOrientation(GradientDrawable.Orientation.TOP_BOTTOM);
            surface.setColors(new int[]{0xffff4f5c, 0xffd82132});
        } else if (primary) {
            surface.setColor(color);
        }
        surface.setStroke(dp(1), color == CORAL ? 0xffff7b85 : primary ? color : 0xff626b64);
        surface.setCornerRadius(dp(13));
        int ink = color == CORAL ? INK : primary ? 0xff121810 : INK;
        var ripple = new RippleDrawable(ColorStateList.valueOf(primary ? 0x22050a10 : 0x33e6e8ec), surface, null);
        button.setBackgroundTintList(null);
        button.setBackground(new InsetDrawable(ripple, 0, dp(3), 0, dp(3)));
        button.setPadding(dp(horizontalPadding), 0, dp(horizontalPadding), 0);
        button.setTextColor(new ColorStateList(
            new int[][]{new int[]{-android.R.attr.state_enabled}, new int[]{}},
            new int[]{primary ? 0xff65707a : 0xffa3b4bd, ink}));
    }

    private void decorate(TextView label, int resource, int color, int size) {
        var icon = getDrawable(resource);
        icon.setTint(color);
        icon.setBounds(0, 0, dp(size), dp(size));
        if (label == overall) label.setCompoundDrawables(null, icon, null, null);
        else label.setCompoundDrawablesRelative(icon, null, null, null);
        label.setCompoundDrawablePadding(dp(7));
    }

    private TextView text(String value, int size, int color, boolean bold) {
        TextView label = new TextView(this);
        label.setText(value);
        label.setTextSize(size);
        label.setTextColor(color);
        if (bold) label.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        return label;
    }

    private int dp(float value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }
}



