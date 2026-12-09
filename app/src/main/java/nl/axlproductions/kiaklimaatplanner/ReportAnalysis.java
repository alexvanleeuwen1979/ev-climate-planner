package nl.axlproductions.kiaklimaatplanner;

import java.time.*;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.HashSet;

final class ReportAnalysis {
    record Period(LocalDate first,LocalDate end,long from,long until,long previousFrom,long previousUntil,
                  long comparisonFrom,long comparisonUntil,boolean partial) {}
    record Coverage(int samples,int measuredDays,int elapsedDays,long latest,long longestGap) {}
    static Period period(LocalDate anchor,int period,ZoneId zone,long now) {
        LocalDate first=period==1?anchor.minusDays(anchor.getDayOfWeek().getValue()-1):period==2?anchor.withDayOfMonth(1):anchor;
        LocalDate end=period==1?first.plusWeeks(1):period==2?first.plusMonths(1):first.plusDays(1);
        LocalDate previous=period==1?first.minusWeeks(1):period==2?first.minusMonths(1):first.minusDays(1);
        long from=epoch(first,zone), fullEnd=epoch(end,zone), previousFrom=epoch(previous,zone);
        long until=Math.max(from,Math.min(now,fullEnd));
        boolean partial=until<fullEnd;
        long comparisonUntil=until, previousUntil=from;
        if(partial) {
            var local=Instant.ofEpochMilli(until).atZone(zone);
            long elapsedDays=ChronoUnit.DAYS.between(first,local.toLocalDate());
            long previousDays=ChronoUnit.DAYS.between(previous,first);
            if(elapsedDays>=previousDays) {
                comparisonUntil=epoch(first.plusDays(previousDays),zone);
                previousUntil=from;
            } else previousUntil=previous.plusDays(elapsedDays).atTime(local.toLocalTime()).atZone(zone).toInstant().toEpochMilli();
        } else if(period==2) {
            long commonDays=Math.min(ChronoUnit.DAYS.between(first,end),ChronoUnit.DAYS.between(previous,first));
            comparisonUntil=epoch(first.plusDays(commonDays),zone);
            previousUntil=epoch(previous.plusDays(commonDays),zone);
        }
        return new Period(first,end,from,until,previousFrom,previousUntil,from,comparisonUntil,partial);
    }
    static Coverage coverage(List<EnergyHistory.Point> points,long from,long until,ZoneId zone) {
        var days=new HashSet<LocalDate>();int count=0;long latest=0,previous=from,gap=0;
        for(var point:points) {
            if(point.time()<from||point.time()>=until)continue;
            count++;days.add(Instant.ofEpochMilli(point.time()).atZone(zone).toLocalDate());
            gap=Math.max(gap,point.time()-previous);previous=point.time();latest=point.time();
        }
        gap=Math.max(gap,until-previous);
        int elapsed=until<=from?0:(int)ChronoUnit.DAYS.between(Instant.ofEpochMilli(from).atZone(zone).toLocalDate(),
            Instant.ofEpochMilli(until-1).atZone(zone).toLocalDate())+1;
        return new Coverage(count,days.size(),elapsed,latest,gap);
    }
    private static long epoch(LocalDate day,ZoneId zone){return day.atStartOfDay(zone).toInstant().toEpochMilli();}
    private ReportAnalysis(){}
}
