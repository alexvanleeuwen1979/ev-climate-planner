package nl.axlproductions.kiaklimaatplanner;

import static nl.axlproductions.kiaklimaatplanner.AppLanguage.t;
import android.app.Activity;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;
import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.function.Consumer;

/** Read-only report: recorded cycles and vehicle samples never trigger Kia requests. */
final class EnergyReport {
    private static final int INK=0xfff1f5f2, MUTED=0xffb4bbb6, LIME=0xffd5fa38;
    record Totals(double energy, long duration, int days) {}
    static Totals totals(List<EnergyHistory.Day> days) {
        double energy=0; long duration=0; int active=0;
        for (var day:days) { energy+=day.energy(); duration+=day.duration(); if(day.duration()>0) active++; }
        return new Totals(energy,duration,active);
    }
    static LocalDate first(LocalDate date,int period) {
        return period==1 ? date.minusDays(date.getDayOfWeek().getValue()-1) : period==2 ? date.withDayOfMonth(1) : date;
    }
    static LocalDate end(LocalDate first,int period) {
        return period==1 ? first.plusWeeks(1) : period==2 ? first.plusMonths(1) : first.plusDays(1);
    }
    static String duration(long millis) {
        long minutes=Math.round(millis/60000d);
        return minutes>=60 ? (minutes/60)+" h "+(minutes%60)+" min" : minutes+" min";
    }
    private static String date(LocalDate day,String pattern) {return day.format(DateTimeFormatter.ofPattern(pattern,AppLanguage.locale()));}
    private static String time(long millis,ZoneId zone) {return Instant.ofEpochMilli(millis).atZone(zone).format(DateTimeFormatter.ofPattern("HH:mm",AppLanguage.locale()));}

    static void render(Activity activity,LinearLayout page,LocalDate anchor,int period,ZoneId zone,Consumer<LocalDate> drill) {
        page.removeAllViews();
        long now=System.currentTimeMillis();
        var history=EnergyHistory.open(activity);
        var range=ReportAnalysis.period(anchor,period,zone,now);
        var first=range.first();var end=range.end();var today=LocalDate.now(zone);
        var days=history.days(first,end);var total=history.totals(range.from(),range.until());
        var sessions=history.sessions(first,end);var quality=history.quality(first,end);
        var samples=history.batteryChart(first,end,zone);
        var coverage=ReportAnalysis.coverage(samples,range.from(),range.until(),zone);
        long known=sessions.stream().filter(v->!v.legacy() && (v.duration()>0 || v.firstConfirmed()>=range.from() && v.firstConfirmed()<range.until())).count();
        long legacy=sessions.stream().filter(EnergyHistory.Session::legacy).mapToLong(EnergyHistory.Session::cycles).sum();
        label(page,period==0?date(first,"EEEE d MMMM yyyy"):date(first,"d MMM yyyy")+" – "+date(end.minusDays(1),"d MMM yyyy"),18,INK,true);
        label(page,t(range.partial()?R.string.report_partial:R.string.report_recorded),12,MUTED,false);
        var summary=card(page);var metrics=new LinearLayout(activity);summary.addView(metrics,new LinearLayout.LayoutParams(-1,-2));
        metric(metrics,total.cycles()==0?"—":EnergyChart.format(total.energy())+" kWh",t(R.string.report_energy_short),LIME);
        metric(metrics,total.duration()==0?"—":duration(total.duration()),t(R.string.report_runtime),INK);
        metric(metrics,known==0 && legacy>0?"—":Long.toString(known),t(R.string.report_sessions),INK);
        String qualityText=quality.recordedCycles()==0?t(R.string.report_quality_none)
            :quality.unknownCycles()>0?t(R.string.report_quality_mixed)
            :quality.provisionalCycles()>0?t(R.string.report_quality_provisional):t(R.string.report_quality_learned);
        label(summary,qualityText,13,LIME,true);
        label(summary,String.format(AppLanguage.locale(),t(R.string.report_coverage),coverage.measuredDays(),coverage.elapsedDays(),coverage.samples()),12,MUTED,false);
        if(legacy>0) label(summary,String.format(AppLanguage.locale(),t(R.string.report_legacy_count),legacy),12,MUTED,false);
        if(total.cycles()==0) label(summary,t(R.string.report_no_records),12,MUTED,false);
        var matched=history.totals(range.comparisonFrom(),range.comparisonUntil());
        var previous=history.totals(range.previousFrom(),range.previousUntil());
        var compare=card(page);label(compare,t(R.string.report_fair_comparison),15,INK,true);
        String comparedDates=stamp(range.comparisonFrom(),zone)+" – "+stamp(range.comparisonUntil(),zone)
            +"\n"+stamp(range.previousFrom(),zone)+" – "+stamp(range.previousUntil(),zone);
        label(compare,comparedDates,11,MUTED,false);
        label(compare,(matched.cycles()>0?EnergyChart.format(matched.energy())+" kWh":"—")+"  /  "
            +(previous.cycles()>0?EnergyChart.format(previous.energy())+" kWh":"—"),19,INK,true);
        label(compare,t(R.string.report_comparison_caution),11,MUTED,false);
        int facts=0;
        if(period!=0) {
            var peak=days.stream().filter(v->v.duration()>0 && !v.date().isAfter(today)).max(java.util.Comparator.comparingDouble(EnergyHistory.Day::energy)).orElse(null);
            if(peak!=null) {label(compare,String.format(AppLanguage.locale(),t(R.string.report_peak_day),date(peak.date(),"EEE d MMM"),EnergyChart.format(peak.energy())),12,INK,false);facts++;}
        }
        var longest=sessions.stream().filter(v->!v.legacy() && v.duration()>0).max(java.util.Comparator.comparingLong(EnergyHistory.Session::duration)).orElse(null);
        if(longest!=null && facts<2) label(compare,String.format(AppLanguage.locale(),t(R.string.report_longest_session),duration(longest.duration())),12,INK,false);

        var charts=card(page);
        label(charts,period==0?t(R.string.cumulative_climate_consumption_kwh):t(R.string.report_daily),16,INK,true);
        if(period!=0) {
            var energy=new PeriodEnergyChart(activity,days,today);
            charts.addView(energy,new LinearLayout.LayoutParams(-1,dp(activity,150)));
            label(charts,t(R.string.traction_battery_2),15,INK,true);
            var battery=new EnergyChart(activity,samples,first,end,zone,true);
            charts.addView(battery,new LinearLayout.LayoutParams(-1,dp(activity,140)));
            label(charts,t(R.string.report_chart_legend),11,MUTED,false);
            label(charts,t(R.string.report_battery_short),11,MUTED,false);
            var navigation=new LinearLayout(activity);navigation.setGravity(android.view.Gravity.CENTER_VERTICAL);charts.addView(navigation);
            var previousDay=action(navigation,"‹",null);previousDay.setContentDescription(t(R.string.report_previous_day));
            var selectedLabel=new TextView(activity);selectedLabel.setTextColor(INK);selectedLabel.setTextSize(13);selectedLabel.setGravity(android.view.Gravity.CENTER);
            navigation.addView(selectedLabel,new LinearLayout.LayoutParams(0,-2,1));
            var nextDay=action(navigation,"›",null);nextDay.setContentDescription(t(R.string.report_next_day));
            var selectedDetail=new TextView(activity);selectedDetail.setTextColor(MUTED);selectedDetail.setTextSize(12);charts.addView(selectedDetail);
            var openDay=action(charts,t(R.string.report_open_day),null);
            final LocalDate[] selected={anchor.isBefore(first)||!anchor.isBefore(end)?first:anchor};
            if(selected[0].isAfter(today)) selected[0]=today.isBefore(first)?first:today;
            Consumer<LocalDate> select=day->{
                selected[0]=day;energy.setSelectedDay(day);battery.setSelectedDay(day);
                selectedLabel.setText(date(day,"EEEE d MMM"));
                var record=days.stream().filter(v->v.date().equals(day)).findFirst().orElse(null);
                long count=samples.stream().filter(v->Instant.ofEpochMilli(v.time()).atZone(zone).toLocalDate().equals(day)).count();
                selectedDetail.setText((record!=null&&record.duration()>0?EnergyChart.format(record.energy())+" kWh · "+duration(record.duration()):t(R.string.report_no_records))
                    +"\n"+count+" · "+t(R.string.report_measurements));
                previousDay.setEnabled(day.isAfter(first));nextDay.setEnabled(day.plusDays(1).isBefore(end)&&day.isBefore(today));
                previousDay.setAlpha(previousDay.isEnabled()?1f:.35f);nextDay.setAlpha(nextDay.isEnabled()?1f:.35f);
            };
            energy.setOnDaySelected(select);battery.setOnDaySelected(select);
            previousDay.setOnClickListener(v->select.accept(selected[0].minusDays(1)));
            nextDay.setOnClickListener(v->select.accept(selected[0].plusDays(1)));
            openDay.setOnClickListener(v->drill.accept(selected[0]));select.accept(selected[0]);
        } else {
            charts.addView(new EnergyChart(activity,total.cycles()>0?history.cumulativeChart(anchor,zone,now):java.util.List.of(),anchor,zone,false),new LinearLayout.LayoutParams(-1,dp(activity,150)));
            label(charts,t(R.string.traction_battery_2),15,INK,true);
            charts.addView(new EnergyChart(activity,samples,anchor,zone,true),new LinearLayout.LayoutParams(-1,dp(activity,140)));
            label(charts,t(R.string.report_completed_only),11,MUTED,false);
            label(charts,t(R.string.report_battery_short),11,MUTED,false);
        }
        if(samples.isEmpty()) label(charts,t(R.string.report_no_battery_period),12,MUTED,false);
        page.removeView(compare);page.addView(compare);
        var detail=disclosure(page,t(R.string.report_session_details));
        for(var session:sessions) {
            String start=session.firstConfirmed()>0?stamp(session.firstConfirmed(),zone):session.plannedStart()>0?stamp(session.plannedStart(),zone):t(R.string.report_status_unknown);
            label(detail,(session.legacy()?start+" · "+t(R.string.report_legacy_session):start)+" · "+EnergyChart.format(session.energy())+" kWh",14,INK,true);
            label(detail,duration(session.duration())+" · "+session.cycles()+" "+t(R.string.report_cycles),12,MUTED,false);
            if(!session.legacy()) {
                label(detail,outcome(session.outcome()),12,INK,true);
                label(detail,String.format(AppLanguage.locale(),t(R.string.report_plan_counts),Schedule.cycleCount(session.plannedStart(),session.plannedEnd()),session.confirmations()),12,MUTED,false);
                String source=switch(session.context().optString("source")) {case "manual" -> t(R.string.cockpit_manual);case "once" -> t(R.string.cockpit_once);case "weekly" -> t(R.string.cockpit_weekly);default -> "—";};
                String profile=session.context().optString("profile","—");
                label(detail,String.format(AppLanguage.locale(),t(R.string.report_recorded_context),profile,source),12,MUTED,false);
                if(session.context().has("plugged")||session.context().has("charging")) label(detail,String.format(AppLanguage.locale(),t(R.string.report_recorded_connection),flag(session.context(),"plugged"),flag(session.context(),"charging")),12,MUTED,false);
                if(session.plannedStart()>0 && session.plannedEnd()>0) label(detail,String.format(AppLanguage.locale(),t(R.string.report_planned_range),stamp(session.plannedStart(),zone),stamp(session.plannedEnd(),zone)),12,MUTED,false);
                label(detail,String.format(AppLanguage.locale(),t(R.string.report_actual_range),session.firstConfirmed()>0?stamp(session.firstConfirmed(),zone):"—",session.lastEnd()>0?stamp(session.lastEnd(),zone):"—"),12,MUTED,false);
                double target=session.context().optDouble("targetTemperature",Double.NaN),outside=session.context().optDouble("outsideTemperature",Double.NaN);
                if(Double.isFinite(target)||Double.isFinite(outside)) label(detail,String.format(AppLanguage.locale(),t(R.string.report_context_temp),Double.isFinite(target)?EnergyChart.format(target):"—",Double.isFinite(outside)?EnergyChart.format(outside):"—"),12,MUTED,false);
            }
        }
        if(sessions.isEmpty()) label(detail,t(R.string.report_no_records),12,MUTED,false);
        label(detail,String.format(AppLanguage.locale(),t(R.string.report_quality_counts),quality.learnedCycles(),quality.provisionalCycles(),quality.unknownCycles()),12,MUTED,false);
        if(!samples.isEmpty()) label(detail,t(R.string.measured)+stamp(samples.get(0).time(),zone)+" – "+stamp(samples.get(samples.size()-1).time(),zone),12,MUTED,false);
        label(detail,String.format(AppLanguage.locale(),t(R.string.report_longest_gap),duration(coverage.longestGap())),12,MUTED,false);
        if(period==2) {
            var outcome=StartLedger.summary(activity,YearMonth.from(first));
            label(detail,t(R.string.report_outcomes),15,INK,true);
            label(detail,t(R.string.confirmed)+outcome.confirmed()+t(R.string.skipped)+outcome.skipped()+t(R.string.failed)+outcome.failed(),13,INK,false);
            if(!outcome.common().isEmpty()) label(detail,t(R.string.most_common_cause)+outcome.common()+" ("+outcome.commonCount()+")",12,MUTED,false);
            label(detail,t(R.string.report_outcome_note),11,MUTED,false);
        }
        method(page,activity);
    }
    private static String flag(org.json.JSONObject data,String key) {return !data.has(key)?"—":t(data.optBoolean(key)?R.string.report_yes:R.string.report_no);}
    private static String outcome(String value) {
        return t(switch(value) {
            case "RUNNING" -> R.string.report_status_running;
            case "CANCELLED" -> R.string.report_status_cancelled;
            case "COMPLETED" -> R.string.report_status_completed;
            case "STOPPED" -> R.string.report_status_stopped;
            case "UNLOCKED" -> R.string.report_status_unlocked;
            case "REFUSED" -> R.string.report_status_refused;
            case "UNCONFIRMED" -> R.string.report_status_unconfirmed;
            case "RULE" -> R.string.report_status_rule;
            default -> R.string.report_status_unknown;
        });
    }
    private static String stamp(long value,ZoneId zone) {return Instant.ofEpochMilli(value).atZone(zone).format(DateTimeFormatter.ofPattern("d MMM HH:mm",AppLanguage.locale()));}
    private static void metric(LinearLayout row,String value,String title,int color) {
        var box=new LinearLayout(row.getContext());box.setOrientation(LinearLayout.VERTICAL);box.setPadding(0,0,dp(row.getContext(),6),0);
        row.addView(box,new LinearLayout.LayoutParams(0,-2,1));label(box,value,19,color,true);label(box,title,11,MUTED,false);
    }
    private static Button action(LinearLayout parent,String text,Runnable run) {
        var button=new Button(parent.getContext());button.setAllCaps(false);button.setText(text);button.setTextColor(LIME);button.setTextSize(13);button.setMinHeight(dp(parent.getContext(),48));
        var shape=new GradientDrawable();shape.setColor(0xff202622);shape.setCornerRadius(dp(parent.getContext(),9));shape.setStroke(dp(parent.getContext(),1),0xff526052);button.setBackground(shape);
        parent.addView(button,new LinearLayout.LayoutParams(parent.getOrientation()==LinearLayout.HORIZONTAL?dp(parent.getContext(),48):-1,-2));
        if(run!=null)button.setOnClickListener(v->run.run());return button;
    }
    private static LinearLayout disclosure(LinearLayout page,String title) {
        var box=card(page);var body=new LinearLayout(page.getContext());body.setOrientation(LinearLayout.VERTICAL);body.setVisibility(View.GONE);
        var button=action(box,title+"  ⌄",null);box.addView(body);
        button.setOnClickListener(v->{boolean open=body.getVisibility()!=View.VISIBLE;body.setVisibility(open?View.VISIBLE:View.GONE);button.setText(title+(open?"  ⌃":"  ⌄"));});return body;
    }
    static TextView overview(Activity activity,LinearLayout page) {
        var output=new TextView(activity);output.setTextColor(LIME);output.setTextSize(17);output.setPadding(0,dp(activity,10),0,dp(activity,10));
        output.setText(t(R.string.loading_overview));page.addView(output);
        refreshOverview(activity,output);
        return output;
    }
    static void refreshOverview(Activity activity,TextView output) {
        new Thread(()->{
            try {
                var store=EnergyHistory.open(activity);store.inherit(activity);
                var today=LocalDate.now();var rows=new java.util.ArrayList<String>();
                int[] titles={R.string.day,R.string.week,R.string.month};
                for(int period=0;period<3;period++) {
                    var data=totals(store.days(first(today,period),today.plusDays(1)));
                    rows.add(t(titles[period])+" · "+(data.duration()>0?EnergyChart.format(data.energy())+" kWh · "+duration(data.duration()):"—"));
                }
                activity.runOnUiThread(()->{if(!activity.isDestroyed())output.setText(String.join("\n",rows)+"\n"+t(R.string.estimated_climate_consumption));});
            } catch(android.database.sqlite.SQLiteException error) {
                activity.runOnUiThread(()->{if(!activity.isDestroyed())output.setText(t(R.string.usage_data_could_not_be_opened));});
            }
        },"energy-summary").start();
    }
    private static void method(LinearLayout page,Activity activity) {
        var box=card(page);var toggle=new Button(activity);toggle.setText(t(R.string.report_method)+"  ⌄");
        toggle.setAllCaps(false);toggle.setTextColor(LIME);
        var shape=new GradientDrawable();shape.setColor(0xff202622);shape.setCornerRadius(dp(activity,10));shape.setStroke(dp(activity,1),0xff526052);toggle.setBackground(shape);toggle.setMinHeight(dp(activity,48));
        box.addView(toggle,new LinearLayout.LayoutParams(-1,-2));
        var body=new LinearLayout(activity);body.setOrientation(LinearLayout.VERTICAL);body.setVisibility(View.GONE);box.addView(body);
        toggle.setOnClickListener(v->{boolean open=body.getVisibility()!=View.VISIBLE;body.setVisibility(open?View.VISIBLE:View.GONE);toggle.setText(t(R.string.report_method)+(open?"  ⌃":"  ⌄"));});
        label(body,t(R.string.report_estimate_note),13,MUTED,false);
        label(body,t(R.string.report_battery_note),12,MUTED,false);
        label(body,t(R.string.report_current_model),13,INK,true);
        var average=ClimateEnergy.average(activity);
        label(body,(average.learned()?t(R.string.average_from_your_measurements):t(R.string.provisional_calculation_value))+" · "+EnergyChart.format(average.kilowatts())+" kW · "+average.samples()+" "+t(R.string.report_calibration_samples),13,MUTED,false);
    }
    private static LinearLayout card(LinearLayout page) {
        var box=new LinearLayout(page.getContext());box.setOrientation(LinearLayout.VERTICAL);box.setPadding(dp(page.getContext(),14),dp(page.getContext(),12),dp(page.getContext(),14),dp(page.getContext(),12));
        var shape=new GradientDrawable();shape.setColor(0xff191e1b);shape.setCornerRadius(dp(page.getContext(),14));shape.setStroke(dp(page.getContext(),1),0xff3d453f);box.setBackground(shape);
        var lp=new LinearLayout.LayoutParams(-1,-2);lp.topMargin=dp(page.getContext(),14);lp.bottomMargin=dp(page.getContext(),8);page.addView(box,lp);return box;
    }
    private static void label(LinearLayout page,String value,int size,int color,boolean bold) {
        var text=new TextView(page.getContext());text.setText(value);text.setTextSize(size);text.setTextColor(color);if(bold)text.setTypeface(null,Typeface.BOLD);
        text.setPadding(0,dp(page.getContext(),4),0,dp(page.getContext(),5));page.addView(text,new LinearLayout.LayoutParams(-1,-2));
    }
    private static int dp(android.content.Context c,int value){return Math.round(value*c.getResources().getDisplayMetrics().density);}
    private EnergyReport(){}
}
