package nl.axlproductions.kiaklimaatplanner;

import android.app.Instrumentation;
import android.content.Context;
import android.content.Intent;
import android.graphics.Bitmap;
import android.os.Build;
import android.os.SystemClock;
import android.widget.FrameLayout;
import java.io.File;
import java.io.FileOutputStream;
import java.time.*;
import org.json.JSONObject;

final class EnergyReportCheck {
    static void run(Instrumentation test, Context context) throws Exception {
        if(!Build.PRODUCT.contains("sdk_gphone")) throw new AssertionError("Emulator only");
        AppLanguage.select(context,0);
        KiaSessionStore.clear(context);
        Planner.prefs(context).edit().clear().putBoolean("askedAlerts",true).putBoolean("enabled",false).putBoolean("energyHistoryImported",true).commit();
        context.getSharedPreferences("climate_energy",0).edit().clear().commit();
        context.getSharedPreferences("start_ledger",0).edit().clear().commit();
        var store=EnergyHistory.open(context);var db=store.getWritableDatabase();
        clear(db);
        analysisChecks();
        migrationCheck(store);
        var zone=ZoneId.systemDefault(); var anchor=LocalDate.now(zone).minusDays(1);
        long midnight=anchor.atStartOfDay(zone).toInstant().toEpochMilli();long now=System.currentTimeMillis();
        var previous=anchor.minusDays(1);
        store.cycle(new JSONObject().put("start",midnight-5*Schedule.MINUTE).put("elapsed",15*Schedule.MINUTE).put("estimate",.6),zone);
        store.cycle(new JSONObject().put("start",midnight-5*Schedule.MINUTE).put("elapsed",15*Schedule.MINUTE).put("estimate",.6),zone);
        if(Math.abs(EnergyReport.totals(store.days(previous,anchor)).energy()-.2)>.0001) throw new AssertionError("Midnight split or dedup");
        if(Math.abs(EnergyReport.totals(store.days(anchor,anchor.plusDays(1))).energy()-.4)>.0001) throw new AssertionError("Daily energy split");
        if(store.cycles(previous,anchor.plusDays(1)).size()!=1) throw new AssertionError("Cross-midnight cycle double counted");
        double half=store.totals(midnight,midnight+5*Schedule.MINUTE).energy();
        if(Math.abs(half-.2)>.0001)throw new AssertionError("Partial totals not prorated");
        if(!store.sessions(previous,anchor.plusDays(1)).get(0).legacy())throw new AssertionError("Legacy session invented");
        sessionChecks(context,store,anchor,zone);
        clear(db);
        for(int d=0;d<12;d++) {
            var day=anchor.minusDays(d); if(d==2||d==5)continue;
            long session=day.atTime(7,30).atZone(zone).toInstant().toEpochMilli();
            ReportSessions.planned(context,session,session,session+(2+d%3)*Schedule.INTERVAL,new JSONObject().put("targetTemperature",22).put("outsideTemperature",4+d).put("profile","Morning comfort").put("source","weekly").put("plugged",d%2==0).put("charging",false));
            for(int n=0;n<2+(d%3);n++) {
                long start=day.atTime(7,30).atZone(zone).toInstant().toEpochMilli()+n*Schedule.INTERVAL;
                ReportSessions.confirmed(context,session,start);
                store.cycle(new JSONObject().put("start",start).put("session",session).put("elapsed",Schedule.INTERVAL).put("estimate",.38+d*.025).put("learned",d%2==0).put("estimateMethod",d%2==0?"learned":"provisional"),zone);
            }
            ReportSessions.finished(context,session,session+(2+d%3)*Schedule.INTERVAL,d==1?"STOPPED":"COMPLETED",d==1?"MANUAL":"COUNT_REACHED");
        }
        if(store.quality(anchor.minusDays(12),anchor.plusDays(1)).learnedCycles()==0 || store.quality(anchor.minusDays(12),anchor.plusDays(1)).provisionalCycles()==0)throw new AssertionError("Quality fixture missing");
        for(int h:new int[]{7,8,9,16,17,18})store.battery(midnight+h*ClimateEnergy.HOUR,h<10?76-(h-7)*2:88-(h-16),now);
        store.battery(midnight-ClimateEnergy.HOUR,81,now);
        store.battery(midnight+24*ClimateEnergy.HOUR,91,now);
        if(store.batteryChart(anchor,anchor.plusDays(1),zone).size()!=6)throw new AssertionError("Battery date boundary");
        if(store.batteryChart(anchor.minusDays(1),anchor.plusDays(2),zone).size()!=8)throw new AssertionError("Battery range lost points");
        if(!store.batteryChart(anchor.minusDays(10),anchor.minusDays(9),zone).isEmpty())throw new AssertionError("Missing battery data fabricated");
        var total=EnergyReport.totals(store.days(anchor,anchor.plusDays(1)));
        if(Math.abs(total.energy()-.76)>.0001||total.duration()!=30*Schedule.MINUTE||total.days()!=1)throw new AssertionError("Totals wrong");
        if(EnergyReport.totals(store.days(anchor.minusDays(2),anchor.minusDays(1))).duration()!=0)throw new AssertionError("Empty day fabricated");
        if(!EnergyReport.first(LocalDate.of(2026,12,9),1).equals(LocalDate.of(2026,12,7)))throw new AssertionError("Week alignment");
        MainActivity activity=null;
        try {
            activity=(MainActivity)test.startActivitySync(new Intent(context,MainActivity.class).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK|Intent.FLAG_ACTIVITY_CLEAR_TASK));
            MainActivity screen=activity;
            test.runOnMainSync(()-> {
                try {var root=MainActivity.class.getDeclaredField("root");root.setAccessible(true);LaunchIntro.removeFrom((FrameLayout)root.get(screen));}
                catch(Exception e){throw new RuntimeException(e);}
            });
            for(int period=0;period<3;period++) {
                final int choice=period;
                test.runOnMainSync(()-> {
                    try {var method=MainActivity.class.getDeclaredMethod("showEnergyReport",LocalDate.class,int.class);method.setAccessible(true);method.invoke(screen,anchor,choice);}
                    catch(Exception e){throw new RuntimeException(e);}
                });
                test.waitForIdleSync();SystemClock.sleep(1200);
                try(var out=new FileOutputStream(new File(context.getExternalFilesDir(null),"report-"+period+".png"))) {
                    var bitmap=test.getUiAutomation().takeScreenshot();bitmap.compress(Bitmap.CompressFormat.PNG,100,out);bitmap.recycle();
                }
                if(period>0) {
                    var metrics=context.getResources().getDisplayMetrics();
                    try(var command=test.getUiAutomation().executeShellCommand("input swipe "+metrics.widthPixels/2+" "+(metrics.heightPixels*4/5)+" "+metrics.widthPixels/2+" "+metrics.heightPixels/3+" 500")) {
                        try(var input=new java.io.FileInputStream(command.getFileDescriptor())) {input.readAllBytes();}
                    }
                    SystemClock.sleep(650);
                    try(var out=new FileOutputStream(new File(context.getExternalFilesDir(null),"report-battery-"+period+".png"))) {
                        var bitmap=test.getUiAutomation().takeScreenshot();bitmap.compress(Bitmap.CompressFormat.PNG,100,out);bitmap.recycle();
                    }
                }
                test.sendKeyDownUpSync(android.view.KeyEvent.KEYCODE_BACK);
            }
        } finally {
            if(activity!=null){MainActivity screen=activity;test.runOnMainSync(screen::finish);}
            Planner.prefs(context).edit().clear().commit();Planner.schedule(context);
        }
    }
    private static void clear(android.database.sqlite.SQLiteDatabase db) {
        for(String table:new String[]{"battery","cycle_day","cycle_meta","report_session","report_event","battery_context"})db.delete(table,null,null);
    }
    private static long at(LocalDate date,int hour,ZoneId zone) {return date.atTime(hour,0).atZone(zone).toInstant().toEpochMilli();}
    private static void analysisChecks() {
        var zone=ZoneId.of("Europe/Amsterdam");
        var day=LocalDate.of(2026,3,29); // DST starts: preserve local clock, not a naive 24-hour offset.
        var partial=ReportAnalysis.period(day,0,zone,at(day,12,zone));
        if(!Instant.ofEpochMilli(partial.previousUntil()).atZone(zone).toLocalDateTime().equals(day.minusDays(1).atTime(12,0)))throw new AssertionError("DST comparison local clock");
        if(partial.until()-partial.from()!=11*ClimateEnergy.HOUR)throw new AssertionError("DST elapsed duration");
        var month=ReportAnalysis.period(LocalDate.of(2026,3,31),2,zone,at(LocalDate.of(2026,3,31),12,zone));
        if(!Instant.ofEpochMilli(month.comparisonUntil()).atZone(zone).toLocalDate().equals(LocalDate.of(2026,3,29)))throw new AssertionError("Short prior month cap");
        var full=ReportAnalysis.period(LocalDate.of(2026,5,8),2,zone,at(LocalDate.of(2026,6,2),12,zone));
        if(full.partial() || !Instant.ofEpochMilli(full.comparisonUntil()).atZone(zone).toLocalDate().equals(LocalDate.of(2026,5,31)))throw new AssertionError("Completed month match length");
        long from=at(LocalDate.of(2026,1,1),0,zone),until=from+24*ClimateEnergy.HOUR;
        var coverage=ReportAnalysis.coverage(java.util.List.of(new EnergyHistory.Point(from+ClimateEnergy.HOUR,80),new EnergyHistory.Point(from+3*ClimateEnergy.HOUR,79)),from,until,zone);
        if(coverage.samples()!=2||coverage.measuredDays()!=1||coverage.elapsedDays()!=1||coverage.longestGap()!=21*ClimateEnergy.HOUR)throw new AssertionError("Coverage edges/gaps");
        var missing=ReportAnalysis.coverage(java.util.List.of(),from,until,zone);
        if(missing.samples()!=0||missing.longestGap()!=24*ClimateEnergy.HOUR)throw new AssertionError("Missing coverage fabricated");
    }
    private static void migrationCheck(EnergyHistory store) {
        try(var db=android.database.sqlite.SQLiteDatabase.create(null)) {
            db.execSQL("CREATE TABLE battery(time INTEGER PRIMARY KEY,percentage REAL NOT NULL)");
            db.execSQL("CREATE TABLE cycle_day(cycle INTEGER NOT NULL,day TEXT NOT NULL,begin INTEGER NOT NULL,end INTEGER NOT NULL,energy REAL NOT NULL,duration INTEGER NOT NULL,PRIMARY KEY(cycle,day))");
            db.execSQL("INSERT INTO battery VALUES(100,77)");db.execSQL("INSERT INTO cycle_day VALUES(50,'2026-01-01',50,100,.5,50)");
            store.onUpgrade(db,1,2);
            try(var row=db.rawQuery("SELECT percentage FROM battery WHERE time=100",null)) {if(!row.moveToFirst()||row.getInt(0)!=77)throw new AssertionError("Migration erased battery");}
            try(var row=db.rawQuery("SELECT energy FROM cycle_day WHERE cycle=50",null)) {if(!row.moveToFirst()||row.getDouble(0)!=.5)throw new AssertionError("Migration erased cycles");}
            try(var row=db.rawQuery("SELECT COUNT(*) FROM report_session",null)) {if(!row.moveToFirst()||row.getInt(0)!=0)throw new AssertionError("Migration invented sessions");}
        }
    }
    private static void sessionChecks(Context context,EnergyHistory store,LocalDate day,ZoneId zone) throws Exception {
        long boundary=at(day.minusDays(2),0,zone),prior=at(day.minusDays(3),0,zone);
        ReportSessions.planned(context,prior,prior,boundary,new JSONObject());
        ReportSessions.confirmed(context,prior,prior);
        ReportSessions.finished(context,prior,boundary,"COMPLETED","");
        if(store.sessions(day.minusDays(2),day.minusDays(1)).stream().anyMatch(v->v.id()==prior))throw new AssertionError("Midnight exclusive session end leaked into next day");
        long start=day.minusDays(2).atTime(23,50).atZone(zone).toInstant().toEpochMilli();
        ReportSessions.planned(context,start,start,start+30*Schedule.MINUTE,new JSONObject().put("targetTemperature",23));
        ReportSessions.confirmed(context,start,start);ReportSessions.confirmed(context,start,start);
        ReportSessions.event(context,start,start+5*Schedule.MINUTE,"STOP_REQUESTED","");
        var first=store.sessions(day.minusDays(2),day);
        var active=first.stream().filter(v->v.id()==start).findFirst().orElseThrow(()->new AssertionError("Session absent at expected stage: "+start));
        if(!active.outcome().equals("RUNNING")||active.confirmations()!=1)throw new AssertionError("Stop request counted as stop or confirmation duplicate");
        store.cycle(new JSONObject().put("start",start).put("session",start).put("elapsed",15*Schedule.MINUTE).put("estimate",.6).put("learned",true),zone);
        store.cycle(new JSONObject().put("start",start+15*Schedule.MINUTE).put("session",start).put("elapsed",15*Schedule.MINUTE).put("estimate",.6).put("learned",true),zone);
        ReportSessions.finished(context,start,start+30*Schedule.MINUTE,"STOPPED","MANUAL");
        var stopped=store.sessions(day.minusDays(2),day).stream().filter(v->v.id()==start).findFirst().orElseThrow(()->new AssertionError("Session absent at expected stage: "+start));
        if(stopped.legacy()||stopped.cycles()!=2||stopped.confirmations()!=2||!stopped.outcome().equals("STOPPED")||Math.abs(stopped.energy()-1.2)>.0001)throw new AssertionError("Session grouping across midnight");
        var clipped=store.sessions(day.minusDays(1),day).stream().filter(v->v.id()==start).findFirst().orElseThrow(()->new AssertionError("Session absent at expected stage: "+start));
        if(Math.abs(clipped.energy()-.8)>.0001||clipped.duration()!=20*Schedule.MINUTE)throw new AssertionError("Session period clipping");
        store.cycle(new JSONObject().put("start",start).put("session",start).put("elapsed",15*Schedule.MINUTE).put("estimate",.6).put("learned",false),zone);
        if(store.quality(day.minusDays(2),day).learnedCycles()!=2)throw new AssertionError("Historical model overwritten");
    }

}
