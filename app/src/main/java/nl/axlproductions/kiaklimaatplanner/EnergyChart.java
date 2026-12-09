package nl.axlproductions.kiaklimaatplanner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.view.View;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Locale;

final class EnergyChart extends View {
    private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<EnergyHistory.Point> points;
    private final LocalDate date;
    private final LocalDate endDate;
    private final ZoneId zone;
    private final int accent;
    private final boolean battery;
    private final float maximum;
    private LocalDate selected;
    private java.util.function.Consumer<LocalDate> selection;
    void setSelectedDay(LocalDate day) {selected=day;invalidate();}
    void setOnDaySelected(java.util.function.Consumer<LocalDate> listener) {selection=listener;}
    @Override public boolean onTouchEvent(android.view.MotionEvent event) {
        if(selection==null) return super.onTouchEvent(event);
        if(event.getAction()==android.view.MotionEvent.ACTION_UP) {
            long count=java.time.temporal.ChronoUnit.DAYS.between(date,endDate);
            int index=Math.max(0,Math.min((int)count-1,(int)((event.getX()-dp(43))/(getWidth()-dp(51))*count)));
            var day=date.plusDays(index);if(!day.isAfter(LocalDate.now(zone))) selection.accept(day);
            performClick();return true;
        }
        return true;
    }
    @Override public boolean performClick() {super.performClick();return true;}

    EnergyChart(Context context, List<EnergyHistory.Point> points, LocalDate date, ZoneId zone, boolean battery) {
        this(context, points, date, date.plusDays(1), zone, battery);
    }

    EnergyChart(Context context, List<EnergyHistory.Point> points, LocalDate date, LocalDate endDate, ZoneId zone, boolean battery) {
        super(context);
        this.endDate = endDate;
        this.points = points;
        this.date = date;
        this.zone = zone;
        this.battery = battery;
        maximum = battery ? 100 : (float) Math.max(1, Math.ceil(points.isEmpty() ? 0 : points.get(points.size() - 1).value()));
        accent = battery ? 0xff54d5ea : 0xffffae48;
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }

    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);
        float left = dp(43), top = dp(20), right = Math.max(left + dp(20), getWidth() - dp(8));
        float bottom = Math.max(top + dp(20), getHeight() - dp(26));
        paint.setTextSize(dp(11));
        paint.setStrokeWidth(dp(1));
        paint.setStyle(Paint.Style.FILL);
        for (int row = 0; row <= 4; row++) {
            float y = bottom - (bottom - top) * row / 4;
            paint.setColor(0xff39433b);
            canvas.drawLine(left, y, right, y, paint);
            if (row % 2 == 0) {
                paint.setColor(0xffb4bbb6);
                double value = maximum * row / 4;
                canvas.drawText(battery ? ((int) value) + "%" : format(value), 0, y + dp(4), paint);
            }
        }
        long from = date.atStartOfDay(zone).toInstant().toEpochMilli();
        long until = endDate.atStartOfDay(zone).toInstant().toEpochMilli();
        long count = java.time.temporal.ChronoUnit.DAYS.between(date, endDate);
        if(selected!=null && count>1) {
            int index=(int)java.time.temporal.ChronoUnit.DAYS.between(date,selected);
            if(index>=0 && index<count) {paint.setColor(0x20d5fa38);canvas.drawRect(left+index*(right-left)/count,top,left+(index+1)*(right-left)/count,bottom,paint);}
        }
        int ticks = count == 1 ? 5 : 0;
        if(count>1) PeriodEnergyChart.calendarAxis(canvas,paint,date,(int)count,left,right,bottom,dp(19),LocalDate.now(zone));
        for (int tick = 0; tick < ticks; tick++) {
            long time;
            String label;
            if(count == 1) {
                int hour=tick*6;
                time=hour==24?until:date.atTime(hour,0).atZone(zone).toInstant().toEpochMilli();
                label=String.format(Locale.ROOT,"%02d",hour);
            } else {
                long offset=count<=7?tick:Math.round(tick*(count-1d)/(ticks-1));
                var day=date.plusDays(offset);
                time=day.atStartOfDay(zone).toInstant().toEpochMilli();
                label=day.format(java.time.format.DateTimeFormatter.ofPattern(count<=7?"EE":"d",AppLanguage.locale()));
            }
            float x=x(time,from,until,left,right);
            paint.setColor(0xff39433b);canvas.drawLine(x,top,x,bottom,paint);
            paint.setColor(0xffb4bbb6);
            canvas.drawText(label,Math.max(left,Math.min(right-paint.measureText(label),x-paint.measureText(label)/2)),bottom+dp(19),paint);
        }

        var path = new Path();
        for (int index = 0; index < points.size(); index++) {
            var point = points.get(index);
            float x = x(point.time(), from, until, left, right);
            float y = bottom - (bottom - top) * (float) point.value() / maximum;
            if (index == 0) path.moveTo(x, y);
            else if (battery && point.time() - points.get(index - 1).time() > 2 * ClimateEnergy.HOUR) path.moveTo(x, y);
            else path.lineTo(x, y);
        }
        paint.setColor(accent);
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeJoin(Paint.Join.ROUND);
        paint.setStrokeWidth(dp(2));
        canvas.drawPath(path, paint);
        paint.setStyle(Paint.Style.FILL);
        if (battery) {
            for (var point : points) {
                canvas.drawCircle(x(point.time(), from, until, left, right),
                    bottom - (bottom - top) * (float) point.value() / maximum, dp(2.5f), paint);
            }
        }
    }

    private float x(long time, long from, long until, float left, float right) {
        long bounded=Math.max(from,Math.min(until,time));
        long count=java.time.temporal.ChronoUnit.DAYS.between(date,endDate);
        if(count>1) {
            var local=java.time.Instant.ofEpochMilli(bounded).atZone(zone).toLocalDate();
            long dayStart=local.atStartOfDay(zone).toInstant().toEpochMilli();
            long dayEnd=local.plusDays(1).atStartOfDay(zone).toInstant().toEpochMilli();
            double position=java.time.temporal.ChronoUnit.DAYS.between(date,local)+(double)(bounded-dayStart)/(dayEnd-dayStart);
            return left+(right-left)*(float)(position/count);
        }
        return left + (right - left) * (bounded-from) / (until-from);
    }

    static String format(double value) {
        if(value>0 && value<.05) return "<"+String.format(AppLanguage.locale(),"%.1f",.1);
        return String.format(AppLanguage.locale(), value == Math.rint(value) ? "%.0f" : "%.1f", value);
    }

    private float dp(float value) {
        return value * getResources().getDisplayMetrics().density;
    }
}
