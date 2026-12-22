package com.ethk3.novaonepro;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import com.ethk3.novaonepro.strategyv2.BoardTimelineR24;
import java.util.Locale;

/** All ten sites, one denominator per position. An untouched site is
 * explicitly empty, never a fabricated zero-percent observation. */
final class BoardDistributionR24 extends View {
    private final BoardTimelineR24 sites;
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int scale;
    private final float density;
    BoardDistributionR24(Context context,BoardTimelineR24 data){
        super(context);sites=data;
        density=getResources().getDisplayMetrics().density;
        int top=1;var readable=new StringBuilder("完整历史筛选区间。");
        for(int j=0;j<10;j++){
            top=Math.max(top,sites.actions(j));
            readable.append("第 ").append(j+1).append(" 位，选位 ").append(sites.forecasts(j))
                    .append(" 次，信号 ").append(sites.actions(j)).append(" 次，命中 ").append(sites.wins(j)).append(" 次。");
        }
        scale=top;setContentDescription(readable);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        float h=getHeight()/10f,w=getWidth();
        float text=Math.min(13*getResources().getDisplayMetrics().scaledDensity,Math.min(h*.58f,w/20f));
        if(!(text>0))return;
        brush.setTextSize(text);
        float left=text*3.1f,right=w-text*10.6f;
        for(int j=0;j<10;j++){
            int n=sites.actions(j),hit=sites.wins(j);
            float mid=(j+.5f)*h,baseline=mid-.5f*(brush.ascent()+brush.descent());
            brush.setTextAlign(Paint.Align.LEFT);brush.setColor(0xffd9e5f1);
            canvas.drawText((j+1)+" 位",0,baseline,brush);
            float y=mid-h*.17f,z=mid+h*.17f;
            brush.setColor(0xff263e53);canvas.drawRoundRect(left,y,right,z,density*2,density*2,brush);
            if(n>0){
                brush.setColor(0xff5485b8);
                canvas.drawRect(left,y,left+(right-left)*n/scale,z,brush);
                brush.setColor(0xff54dbc5);
                canvas.drawRect(left,y,left+(right-left)*hit/scale,z,brush);
            }
            brush.setTextAlign(Paint.Align.RIGHT);brush.setColor(0xffddedf9);
            String label=n==0?"无信号":hit+"/"+n+"  "+String.format(Locale.ROOT,"%.1f%%",100.*hit/n);
            float size=text,space=w-right-text*.35f;
            if(brush.measureText(label)>space)brush.setTextSize(size*space/brush.measureText(label));
            canvas.drawText(label,w,baseline,brush);
            brush.setTextSize(size);
        }
    }
}
