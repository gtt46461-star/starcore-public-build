package com.ethk3.novaonepro;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.View;
import com.ethk3.novaonepro.strategyv2.BoardTimelineR24;
import com.ethk3.novaonepro.strategyv2.BoardReceiptR24;
import java.util.Locale;

/** All ten sites, one denominator per position. An untouched site is
 * explicitly empty, never a fabricated zero-percent observation. */
final class BoardDistributionR24 extends View {
    private final int[] actions=new int[10],wins=new int[10];
    private final String[] labels=new String[10];
    private final Paint brush=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int scale;
    private final float density;
    BoardDistributionR24(Context context,BoardTimelineR24 data){this(context,data,null);}
    BoardDistributionR24(Context context,BoardReceiptR24.Positions data){this(context,null,data);}
    private BoardDistributionR24(Context context,BoardTimelineR24 history,BoardReceiptR24.Positions live){
        super(context);
        density=getResources().getDisplayMetrics().density;
        int top=1;var readable=new StringBuilder(history==null?"本页逐期观察。":"完整历史筛选区间。");
        for(int j=0;j<10;j++){
            int times=history==null?live.forecasts(j):history.forecasts(j);
            int pending=history==null?live.waiting(j):0;
            int n=actions[j]=history==null?live.actions(j):history.actions(j);
            int hit=wins[j]=history==null?live.wins(j):history.wins(j);
            top=Math.max(top,n);
            String base=n>0?hit+"/"+n+"  "+String.format(Locale.ROOT,"%.1f%%",100.*hit/n):
                    times==0?"未选":pending!=0?"待结算":"无信号";
            labels[j]=pending!=0&&n>0?base+"  待结 "+pending:base;
            readable.append("第 ").append(j+1).append(" 位，选位 ").append(times)
                    .append(history==null?" 次，已结信号 ":" 次，信号 ").append(n).append(" 次，命中 ").append(hit).append(" 次。");
            if(pending>0)readable.append("待结 ").append(pending).append(" 次。");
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
            int n=actions[j],hit=wins[j];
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
            String label=labels[j];
            float size=text,space=w-right-text*.35f;
            if(brush.measureText(label)>space)brush.setTextSize(size*space/brush.measureText(label));
            canvas.drawText(label,w,baseline,brush);
            brush.setTextSize(size);
        }
    }
}
