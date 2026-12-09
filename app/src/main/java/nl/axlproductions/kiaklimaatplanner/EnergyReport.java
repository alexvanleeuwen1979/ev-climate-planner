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
        var history=EnergyHistory.open(activity);
        var first=first(anchor,period); var end=end(first,period); var today=LocalDate.now(zone);
        var days=history.days(first,end); var total=totals(days); var cycles=history.cycles(first,end);
        String range=period==0 ? date(first,"EEEE d MMMM yyyy") : date(first,"d MMM yyyy")+" – "+date(end.minusDays(1),"d MMM yyyy");
        label(page,range,20,INK,true);
        label(page,t(!today.isBefore(first)&&today.isBefore(end)? R.string.report_partial:R.string.report_recorded),12,MUTED,false);
        if(period!=0) {
            var chart=card(page);
            label(chart,t(R.string.report_daily),18,INK,true);
            chart.addView(new PeriodEnergyChart(activity,days,today),new LinearLayout.LayoutParams(-1,dp(activity,220)));
            label(chart,t(R.string.report_chart_legend),12,MUTED,false);
            var samples=history.batteryChart(first,end,zone);
            var batteryPeriod=card(page);
            label(batteryPeriod,t(R.string.traction_battery_2),18,INK,true);
            if(samples.isEmpty()) label(batteryPeriod,t(R.string.report_no_battery_period),14,MUTED,false);
            else {
                var initial=samples.get(0);var last=samples.get(samples.size()-1);
                var stamp=DateTimeFormatter.ofPattern("d MMM HH:mm",AppLanguage.locale());
                label(batteryPeriod,EnergyChart.format(initial.value())+"% · "+Instant.ofEpochMilli(initial.time()).atZone(zone).format(stamp)
                    +(samples.size()>1 ? " → "+EnergyChart.format(last.value())+"% · "+Instant.ofEpochMilli(last.time()).atZone(zone).format(stamp) : ""),15,INK,true);
                label(batteryPeriod,t(R.string.report_measurements)+": "+samples.size(),13,MUTED,false);
                batteryPeriod.addView(new EnergyChart(activity,samples,first,end,zone,true),new LinearLayout.LayoutParams(-1,dp(activity,200)));
            }
            label(batteryPeriod,t(R.string.report_battery_note),13,MUTED,false);
        }
        var summary=card(page);
        label(summary,total.duration()==0 ? "—" : EnergyChart.format(total.energy())+" kWh",30,LIME,true);
        label(summary,t(R.string.estimated_climate_consumption),14,INK,false);
        label(summary,duration(total.duration())+" · "+t(R.string.report_cycles)+": "+cycles.size()
            +(period==0?"":" · "+t(R.string.report_active_days)+": "+total.days()),14,MUTED,false);
        if(total.duration()==0) label(summary,t(R.string.report_no_records),14,MUTED,false);
        else label(summary,t(R.string.report_average)+" "+EnergyChart.format(total.energy()/cycles.size())+" kWh",13,MUTED,false);
        LocalDate previous=period==1?first.minusWeeks(1):period==2?first.minusMonths(1):first.minusDays(1);
        var previousTotal=totals(history.days(previous,first));
        label(summary,t(R.string.report_previous)+" · "+date(previous,"d MMM")+(period==0?"":" – "+date(first.minusDays(1),"d MMM")),13,MUTED,false);
        label(summary,previousTotal.duration()==0 ? t(R.string.report_no_records) : EnergyChart.format(previousTotal.energy())+" kWh · "+duration(previousTotal.duration()),16,INK,true);

        if(period!=0) {
            var bars=card(page); label(bars,t(R.string.report_daily),18,INK,true);
            label(bars,t(R.string.report_tap_day),13,MUTED,false);
            var visible=new java.util.ArrayList<EnergyHistory.Day>();
            for(var day:days) if(!day.date().isAfter(today)) visible.add(day);
            double max=visible.stream().mapToDouble(EnergyHistory.Day::energy).max().orElse(0);
            for(var day:visible) {
                var button=new Button(activity);
                button.setAllCaps(false); button.setTextColor(INK); button.setTextSize(14); button.setGravity(android.view.Gravity.START|android.view.Gravity.CENTER_VERTICAL);
                String value=day.duration()>0 ? EnergyChart.format(day.energy())+" kWh · "+duration(day.duration()) : "—";
                button.setText(date(day.date(),"EEE d MMM")+"     "+value+"  ›");
                button.setContentDescription(date(day.date(),"EEEE d MMMM")+" · "+(day.duration()>0?value:t(R.string.report_no_records)));
                button.setMinHeight(dp(activity,48));
                var shape=new GradientDrawable();shape.setColor(0xff191e1b);shape.setCornerRadius(dp(activity,8));button.setBackground(shape);
                bars.addView(button,new LinearLayout.LayoutParams(-1,-2));
                button.setOnClickListener(v->drill.accept(day.date()));
                var track=new LinearLayout(activity);track.setBackgroundColor(0xff343b36);
                var lp=new LinearLayout.LayoutParams(-1,dp(activity,5));lp.bottomMargin=dp(activity,10);bars.addView(track,lp);
                if(day.duration()>0&&max>0) {
                    var fill=new View(activity);fill.setBackgroundColor(LIME);
                    track.setWeightSum(1);track.addView(fill,new LinearLayout.LayoutParams(0,-1,(float)Math.max(.01,day.energy()/max)));
                }
            }
            if(period==2) {
                var outcome=StartLedger.summary(activity,YearMonth.from(first));
                var reliability=card(page);label(reliability,t(R.string.report_outcomes),18,INK,true);
                label(reliability,t(R.string.confirmed)+outcome.confirmed()+t(R.string.skipped)+outcome.skipped()+t(R.string.failed)+outcome.failed(),15,INK,false);
                if(!outcome.common().isEmpty()) label(reliability,t(R.string.most_common_cause)+outcome.common()+" ("+outcome.commonCount()+")",14,MUTED,false);
                label(reliability,t(R.string.report_outcome_note),13,MUTED,false);
            }
            method(page,activity);
            return;
        }
        var battery=history.batteryChart(anchor,zone);
        var batteryCard=card(page);label(batteryCard,t(R.string.traction_battery_2),18,INK,true);
        if(battery.isEmpty()) label(batteryCard,t(R.string.no_kia_battery_measurement_on_this),14,MUTED,false);
        else {
            var start=battery.get(0);var last=battery.get(battery.size()-1);
            label(batteryCard,EnergyChart.format(start.value())+"% · "+time(start.time(),zone)+(battery.size()>1 ? " → "+EnergyChart.format(last.value())+"% · "+time(last.time(),zone) : ""),19,INK,true);
            label(batteryCard,t(R.string.report_measurements)+": "+battery.size(),13,MUTED,false);
            batteryCard.addView(new EnergyChart(activity,battery,anchor,zone,true),new LinearLayout.LayoutParams(-1,dp(activity,190)));
        }
        label(batteryCard,t(R.string.report_battery_note),13,MUTED,false);
        var cumulative=card(page);label(cumulative,t(R.string.cumulative_climate_consumption_kwh),18,INK,true);
        if(total.duration()>0) cumulative.addView(new EnergyChart(activity,history.cumulativeChart(anchor,zone,System.currentTimeMillis()),anchor,zone,false),new LinearLayout.LayoutParams(-1,dp(activity,190)));
        else label(cumulative,t(R.string.report_no_records),14,MUTED,false);
        label(cumulative,t(R.string.report_completed_only),13,MUTED,false);
        var details=card(page);label(details,t(R.string.report_cycle_details),18,INK,true);
        for(var cycle:cycles) {
            label(details,time(cycle.start(),zone)+" – "+time(cycle.end(),zone)+"     "+EnergyChart.format(cycle.energy())+" kWh",16,INK,true);
            label(details,duration(cycle.duration())+" · "+t(R.string.report_estimated),13,MUTED,false);
        }
        if(cycles.isEmpty()) label(details,t(R.string.report_no_records),14,MUTED,false);
        method(page,activity);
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
