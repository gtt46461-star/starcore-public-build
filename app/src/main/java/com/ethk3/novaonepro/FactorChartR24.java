package com.ethk3.novaonepro;

import android.content.Context;
import android.graphics.*;
import android.view.View;
import com.ethk3.novaonepro.r952.FactorComparisonR24.Side;
import static com.ethk3.novaonepro.FormulaPlotR24.*;

/** Four disjoint, chronological 30-period blocks. Always use the full
 * 0..100% scale and show the integer denominators in accessible text. */
final class FactorChartR24 extends View {
    private final Paint paint=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final Side a,b;
    private final float dp,sp;
    FactorChartR24(Context context,Side control,Side variant){
        super(context);a=control;b=variant;
        var m=getResources().getDisplayMetrics();dp=m.density;sp=m.scaledDensity;
        setTag("factor_blocks_r24");setBackgroundColor(CARD);
        StringBuilder s=new StringBuilder("开发期命中对比。每段 30 期。");
        for(int i=0;i<4;i++)s.append("第 ").append(i+1).append(" 段，对照 ").append(a.hits(i))
                .append("，实验 ").append(b.hits(i)).append("。");
        setContentDescription(s.toString());
    }
    @Override protected void onMeasure(int w,int h){
        setMeasuredDimension(resolveSize(Math.round(320*dp),w),resolveSize(Math.round(171*dp+55*sp),h));
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        float left=45*dp,right=getWidth()-8*dp,column=(right-left)/4f;
        if(column<8*dp)return;
        float size=Math.min(13*sp,column*.23f),top=4*size,base=getHeight()-size*2.3f;
        paint.setTextSize(size);paint.setTextAlign(Paint.Align.CENTER);
        paint.setTypeface(Typeface.DEFAULT_BOLD);paint.setColor(AQUA);
        c.drawText("对照",left+column,1.65f*size,paint);
        paint.setColor(BLUE);c.drawText("实验",left+column*3,1.65f*size,paint);
        paint.setTextAlign(Paint.Align.RIGHT);paint.setTypeface(Typeface.DEFAULT);
        for(int n:new int[]{0,15,30}){
            float y=base-(base-top)*n/30;
            paint.setColor(GRID);paint.setStrokeWidth(dp);c.drawLine(left,y,right,y,paint);
            paint.setColor(MUTED);c.drawText((n*100/30)+"%",left-4*dp,y+size*.34f,paint);
        }
        paint.setTextAlign(Paint.Align.CENTER);
        for(int i=0;i<4;i++){
            float center=left+column*(i+.5f);
            for(int j=0;j<2;j++){
                int hits=(j==0?a:b).hits(i);
                float x=center+(j==0?-.19f:.19f)*column,y=base-(base-top)*hits/30;
                paint.setColor(j==0?AQUA:BLUE);
                if(hits>0)c.drawRoundRect(x-.145f*column,y,x+.145f*column,base,3*dp,3*dp,paint);
                c.drawText(Integer.toString(hits),x,y-size*.35f,paint);
            }
            paint.setColor(INK);c.drawText((30*i+1)+"–"+(30*i+30),center,base+size*1.55f,paint);
        }
    }
}
