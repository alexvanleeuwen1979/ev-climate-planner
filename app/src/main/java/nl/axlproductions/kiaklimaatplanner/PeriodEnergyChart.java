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
    PeriodEnergyChart(Context context,List<EnergyHistory.Day> days,LocalDate today) {
        super(context); this.days=List.copyOf(days);this.today=today;
        double peak=days.stream().filter(d->!d.date().isAfter(today)).mapToDouble(EnergyHistory.Day::energy).max().orElse(0);
        maximum=Math.max(1,Math.ceil(peak*2)/2);
        // Exact data remains accessible in the labelled day buttons below the chart.
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_NO);
    }
    @Override protected void onDraw(Canvas canvas) {
        super.onDraw(canvas);if(days.isEmpty())return;
        float left=dp(43),right=getWidth()-dp(8),top=dp(24),bottom=getHeight()-dp(34);
        if(right<=left||bottom<=top)return;
        paint.setTextSize(dp(11));paint.setStrokeWidth(dp(1));
        paint.setColor(0xffb4bbb6);paint.setTextAlign(Paint.Align.LEFT);canvas.drawText("kWh",0,dp(13),paint);
        for(int i=0;i<=4;i++) {
            float y=bottom-(bottom-top)*i/4;
            paint.setColor(0xff39433b);canvas.drawLine(left,y,right,y,paint);
            paint.setColor(0xffb4bbb6);canvas.drawText(EnergyChart.format(maximum*i/4),0,y+dp(4),paint);
        }
        float slot=(right-left)/days.size(),width=slot*.62f;
        boolean week=days.size()<=7;
        for(int i=0;i<days.size();i++) {
            var day=days.get(i);float x=left+(i+.5f)*slot;
            boolean future=day.date().isAfter(today);
            if(!future&&day.duration()>0) {
                float height=(float)((bottom-top)*day.energy()/maximum);
                paint.setColor(day.date().equals(today)?0xffffb648:0xffd5fa38);
                if(height>0)canvas.drawRoundRect(x-width/2,bottom-height,x+width/2,bottom,dp(2),dp(2),paint);
                else canvas.drawCircle(x,bottom,dp(2),paint);
            } else if(!future) {
                paint.setColor(0xffa4ada6);canvas.drawLine(x-width/2,bottom-dp(3),x+width/2,bottom-dp(3),paint);
            }
            if(week||i==0||(i+1)%5==0||i==days.size()-1&&days.size()%5>2) {
                paint.setColor(future?0xff69746c:0xffd9e0db);paint.setTextAlign(Paint.Align.CENTER);
                String label=week?day.date().format(DateTimeFormatter.ofPattern("EE",AppLanguage.locale())):Integer.toString(day.date().getDayOfMonth());
                canvas.drawText(label,x,bottom+dp(19),paint);
                paint.setTextAlign(Paint.Align.LEFT);
            }
        }
    }
    private float dp(float value){return value*getResources().getDisplayMetrics().density;}
}
