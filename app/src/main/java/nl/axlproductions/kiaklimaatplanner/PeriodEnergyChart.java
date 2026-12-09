package nl.axlproductions.kiaklimaatplanner;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/** Daily bars on a shared zero-based kWh scale. Missing records are not zeroes. */
final class PeriodEnergyChart extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final List<EnergyHistory.Day> days;
    private final LocalDate today;
    private final double maximum;
    private LocalDate selected;
    private java.util.function.Consumer<LocalDate> selection;
    void setSelectedDay(LocalDate day) {selected=day;invalidate();}
    void setOnDaySelected(java.util.function.Consumer<LocalDate> listener) {selection=listener;}
    @Override public boolean onTouchEvent(android.view.MotionEvent event) {
        if(selection==null || days.isEmpty()) return super.onTouchEvent(event);
        if(event.getAction()==android.view.MotionEvent.ACTION_UP) {
            int index=Math.max(0,Math.min(days.size()-1,(int)((event.getX()-dp(43))/(getWidth()-dp(51))*days.size())));
            if(!days.get(index).date().isAfter(today)) selection.accept(days.get(index).date());
            performClick();return true;
        }
        return true;
    }
    @Override public boolean performClick() {super.performClick();return true;}
    PeriodEnergyChart(Context context,List<EnergyHistory.Day> days,LocalDate today) {
        super(context); this.days=List.copyOf(days);this.today=today;
        double peak=days.stream().filter(d->!d.date().isAfter(today)).mapToDouble(EnergyHistory.Day::energy).max().orElse(0);
        maximum=Math.max(1,Math.ceil(peak*2)/2);
        // Exact data remains accessible in the labelled day buttons below the chart.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);if(days.isEmpty())return;
        float left=dp(43),right=getWidth()-dp(8),top=dp(20),bottom=getHeight()-dp(26);
        if(right<=left||bottom<=top)return;
        paint.setTextSize(dp(11));paint.setStrokeWidth(dp(1));
        paint.setColor(0xffb4bbb6);paint.setTextAlign(Paint.Align.LEFT);canvas.drawText("kWh",0,dp(13),paint);
        for(int i=0;i<=4;i++) {
            float y=bottom-(bottom-top)*i/4;
            paint.setColor(0xff39433b);canvas.drawLine(left,y,right,y,paint);
            paint.setColor(0xffb4bbb6);if(i%2==0) {
                double value=maximum*i/4;
                canvas.drawText(String.format(AppLanguage.locale(),value==Math.rint(value)?"%.0f":value*2==Math.rint(value*2)?"%.1f":"%.2f",value),0,y+dp(4),paint);
            }
        }
        float slot=(right-left)/days.size(),width=slot*.62f;
        boolean week=days.size()<=7;
        for(int i=0;i<days.size();i++) {
            var day=days.get(i);float x=left+(i+.5f)*slot;
            boolean future=day.date().isAfter(today);
            if(day.date().equals(selected)) {
                paint.setColor(0x20d5fa38);canvas.drawRect(left+i*slot,top,left+(i+1)*slot,bottom,paint);
            }
            if(!future&&day.duration()>0) {
                float height=(float)((bottom-top)*day.energy()/maximum);
                paint.setColor(day.date().equals(today)?0xffffb648:0xffd5fa38);
                if(height>0)canvas.drawRoundRect(x-width/2,bottom-height,x+width/2,bottom,dp(2),dp(2),paint);
                else canvas.drawCircle(x,bottom,dp(2),paint);
            } else if(!future) {
                paint.setColor(0xffa4ada6);canvas.drawLine(x-width/2,bottom-dp(3),x+width/2,bottom-dp(3),paint);
            }

        }
        calendarAxis(canvas,paint,days.get(0).date(),days.size(),left,right,bottom,dp(19),today);
    }
    static void calendarAxis(Canvas canvas,Paint paint,LocalDate first,int count,float left,float right,float bottom,float offset,LocalDate today) {
        for(int i=0;i<count;i++) {
            if(count<=7 || i==0 || (i+1)%5==0 || i==count-1 && count%5>2) {
                var day=first.plusDays(i);paint.setColor(day.isAfter(today)?0xff69746c:0xffd9e0db);paint.setTextAlign(Paint.Align.CENTER);
                String value=day.format(DateTimeFormatter.ofPattern(count<=7?"EE":"d",AppLanguage.locale()));
                canvas.drawText(value,left+(i+.5f)*(right-left)/count,bottom+offset,paint);
            }
        }
        paint.setTextAlign(Paint.Align.LEFT);
    }
    private float dp(float value){return value*getResources().getDisplayMetrics().density;}
}
