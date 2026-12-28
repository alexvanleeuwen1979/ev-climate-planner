package nl.axlproductions.kiaklimaatplanner;

import android.content.Context;
import java.time.*;

final class CockpitAuditCheck {
    static void run(Context context) {
        var p=context.getSharedPreferences("cockpit_audit_test",Context.MODE_PRIVATE);
        p.edit().clear().putBoolean("seasonalProfile",true).putInt(ClimateProfiles.GENERAL,2)
            .putInt("temperatureHalves",43).commit();
        var zone=ZoneId.of("Europe/Amsterdam");
        long winter=LocalDate.of(2026,3,31).atTime(23,59).atZone(zone).toInstant().toEpochMilli();
        long summer=LocalDate.of(2026,4,1).atStartOfDay(zone).toInstant().toEpochMilli();
        var a=Planner.resolveClimateOptions(p,winter,-1,Planner.DEFAULT_HEAT,zone);
        var b=Planner.resolveClimateOptions(p,summer,-1,Planner.DEFAULT_HEAT,zone);
        require(a.profile()==0 && a.temperature()==45,"Winter profile not resolved at scheduled time");
        require(b.profile()==1 && b.temperature()==40,"Summer boundary not applied");
        var explicit=Planner.resolveClimateOptions(p,summer,0,0,zone);
        require(explicit.profile()==0 && explicit.heat()==a.heat() && !explicit.customHeat(),"Explicit profile must override local heat and season");
        var local=Planner.resolveClimateOptions(p,winter,-1,Planner.HEAT_MIRRORS,zone);
        require(local.profile()==0 && local.temperature()==45 && local.heat()==Planner.HEAT_MIRRORS && local.customHeat(),"Local heating override must retain profile temperature");
        p.edit().putBoolean("seasonalProfile",false).putInt(ClimateProfiles.GENERAL,-1).commit();
        require(Planner.resolveClimateOptions(p,summer,-1,Planner.DEFAULT_HEAT,zone).temperature()==43,"Standard fallback wrong");
        require(Planner.climateOptions(p,null,zone).equals(Planner.resolveClimateOptions(p,System.currentTimeMillis(),-1,Planner.DEFAULT_HEAT,zone)),"Execution and preview resolver disagree");
        long now=System.currentTimeMillis();
        require(CockpitState.observation(0,false,now)==CockpitState.Observation.UNKNOWN,"Missing reading presented as off");
        require(CockpitState.observation(now+10_000,false,now)==CockpitState.Observation.UNKNOWN,"Future reading accepted");
        require(CockpitState.observation(now-3*Schedule.MINUTE,false,now)==CockpitState.Observation.FRESH_OFF,"Fresh off boundary wrong");
        require(CockpitState.observation(now-3*Schedule.MINUTE-1,false,now)==CockpitState.Observation.STALE_OFF,"Stale off presented as current");
        require(CockpitState.observation(now-4*Schedule.MINUTE,true,now)==CockpitState.Observation.STALE_ON,"Stale on presented as current");
        require(KiaNotificationWatch.unavailable("Klimaatregeling niet beschikbaar"),"Dutch Kia end message missed");
        require(KiaNotificationWatch.unavailable("Climate control not available"),"English Kia end message missed");
        require(!KiaNotificationWatch.unavailable("Klimaatregeling wordt over vijf minuten afgesloten"),"Warning mistaken for end");
        require(!Planner.finishFromKiaNotification(context,now),"Unrelated notification ended an inactive window");
        p.edit().clear().commit();
        Planner.event(context,"Synthetic confirmed stop",Planner.Event.CONFIRMATION);
        try {
            var event=new org.json.JSONArray(Planner.prefs(context).getString("history","[]")).getJSONObject(0);
            require(event.getString("event").equals("CONFIRMATION"),"Typed event missing");
            require(!event.optBoolean("confirmed"),"Stop confirmation must not increment climate start count");
        } catch(org.json.JSONException error) { throw new AssertionError(error); }
        var state=Planner.prefs(context);
        state.edit().clear().putLong("lastStart",now-30_000).putLong("confirmedStart",now-29_000)
            .putLong("monitoringStart",now-30_000).putLong("activeSession",now-60_000)
            .putLong("activeEnd",now+20*Schedule.MINUTE).putLong("cycleEnd",now+14*Schedule.MINUTE)
            .putInt("activeConfirmedCycles",1).commit();
        require(!Planner.finishFromKiaNotification(context,now-30_000),"Old Kia message ended active period");
        require(Planner.finishFromKiaNotification(context,now),"Fresh Kia message did not end period");
        require(state.getLong("cycleEnd",-1)==0 && !state.contains("activeEnd"),"Countdown remains after interruption");
        require(!Planner.finishFromKiaNotification(context,now),"Duplicate Kia message ended period twice");
    }
    private static void require(boolean value,String message) {if(!value)throw new AssertionError(message);}
}
