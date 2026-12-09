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
        db.delete("battery",null,null);db.delete("cycle_day",null,null);
        var zone=ZoneId.systemDefault(); var anchor=LocalDate.now(zone).minusDays(1);
        long midnight=anchor.atStartOfDay(zone).toInstant().toEpochMilli();long now=System.currentTimeMillis();
        var previous=anchor.minusDays(1);
        store.cycle(new JSONObject().put("start",midnight-5*Schedule.MINUTE).put("elapsed",15*Schedule.MINUTE).put("estimate",.6),zone);
        store.cycle(new JSONObject().put("start",midnight-5*Schedule.MINUTE).put("elapsed",15*Schedule.MINUTE).put("estimate",.6),zone);
        if(Math.abs(EnergyReport.totals(store.days(previous,anchor)).energy()-.2)>.0001) throw new AssertionError("Midnight split or dedup");
        if(Math.abs(EnergyReport.totals(store.days(anchor,anchor.plusDays(1))).energy()-.4)>.0001) throw new AssertionError("Daily energy split");
        if(store.cycles(previous,anchor.plusDays(1)).size()!=1) throw new AssertionError("Cross-midnight cycle double counted");
        db.delete("cycle_day",null,null);
        for(int d=0;d<12;d++) {
            var day=anchor.minusDays(d); if(d==2||d==5)continue;
            for(int n=0;n<2+(d%3);n++) {
                long start=day.atTime(7,30).atZone(zone).toInstant().toEpochMilli()+n*Schedule.INTERVAL;
                store.cycle(new JSONObject().put("start",start).put("elapsed",Schedule.INTERVAL).put("estimate",.38+d*.025),zone);
            }
        }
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
}
