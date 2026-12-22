package com.ethk3.novaonepro;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.view.*;
import java.util.List;
import java.util.function.IntConsumer;
import com.ethk3.novaonepro.strategyv2.BoardReceiptR24;
import com.ethk3.novaonepro.strategyv2.BoardTimelineR24;
import com.ethk3.novaonepro.strategyv2.FormulaCurveR24;
import static com.ethk3.novaonepro.FormulaPlotR24.*;

/** Each column is a verified original (newest first in the account query).
 * Draw order is chronological. No outcomes or probabilities are inferred
 * and selecting a column can never change the action or the ledger. */
final class BoardTrailR24 extends View {
    static final class Sample {
        final String issue;
        final int position;
        final boolean signal;
        // -1 is a pre-draw signal with no training outcome attached.
        final int state;
        Sample(BoardTimelineR24 data,int i){
            issue="历史筛选第 "+(i+1)+" 条";
            position=data.site(i);state=data.state(i);
            signal=state==FormulaCurveR24.HIT||state==FormulaCurveR24.MISS;
        }
        Sample(String issue,int position,boolean signal){
            if(issue==null||issue.isEmpty()||position<1||position>10)
                throw new IllegalArgumentException("R24_BOARD_TRAIL");
            this.issue=issue;this.position=position;this.signal=signal;state=-1;
        }
        Sample(BoardReceiptR24 frame){this(frame.issue,frame.position,frame.acted);}
    }
    final Sample[] points;
    private final IntConsumer selected;
    private final int slop;
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final float density;
    private int index;
    private float downX,downY;
    private boolean tap;
    static Sample[] copy(List<BoardReceiptR24> history){
        Sample[] result=new Sample[history.size()];
        for(int i=0;i<result.length;i++)result[i]=new Sample(history.get(i));
        return result;
    }
    BoardTrailR24(Context context,Sample[] input,IntConsumer selected){
        super(context);
        if(input.length==0||input.length>FormulaWindowR24.LIMIT)throw new IllegalArgumentException("R24_BOARD_COUNT");
        points=input.clone();this.selected=selected;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        density=getResources().getDisplayMetrics().density;
        setFocusable(true);setClickable(true);
        track(0);
    }
    private float dp(float d){return d*density;}
    private float pitch(){return Math.max(1,getWidth()-dp(38))/points.length;}
    float center(int i){return dp(26)+pitch()*(points.length-i-.5f);}
    int hit(float x){
        if(!Float.isFinite(x)||x<dp(26)||x>=getWidth()-dp(12))return -1;
        int pos=points.length-1-(int)((x-dp(26))/pitch());
        return pos>=0&&pos<points.length?pos:-1;
    }
    void track(int i){
        if(i<0||i>=points.length)return;
        index=i;
        var s=points[i];
        String summary=s.state<0?s.issue+" 期，原选第 "+s.position+" 位，"+(s.signal?"发出信号":"跳过"):
                s.issue+(s.state==FormulaCurveR24.GAP?"，无有效评分":"，第 "+s.position+" 位，"+
                (s.state==FormulaCurveR24.PASS?"规则跳过":s.state==FormulaCurveR24.HIT?"命中":"未中"));
        setContentDescription(summary+
                "。按时间从左到右，左键查看较早记录，右键查看较新记录。");
        invalidate();
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(getWidth()<dp(74)||getHeight()<dp(120))return;
        float left=dp(26),right=getWidth()-dp(12),top=dp(7),height=(getHeight()-top-dp(19))/10;
        float x=center(index),half=Math.min(dp(8),pitch()*.47f);
        pen.setColor(0x603d698b);
        c.drawRect(x-half,top,x+half,top+10*height,pen);
        pen.setTextSize(dp(11));pen.setTextAlign(Paint.Align.RIGHT);
        for(int i=1;i<=10;i++){
            float y=top+(i-.5f)*height;
            pen.setColor(GRID);pen.setStrokeWidth(dp(.8f));c.drawLine(left,y,right,y,pen);
            pen.setColor(points[index].position==i?INK:MUTED);
            c.drawText(Integer.toString(i),left-dp(6),y+dp(3.6f),pen);
        }
        for(int j=points.length-1;j>=0;j--){
            var sample=points[j];float cx=center(j),cy=top+(sample.position-.5f)*height;
            float scale=Math.min(dp(5),pitch()*.36f);
            if(sample.state==FormulaCurveR24.GAP){
                pen.setColor(MUTED);
                c.drawCircle(cx,top+height*10,Math.min(dp(2.4f),scale),pen);
                continue;
            }
            if(sample.signal){
                pen.setColor(sample.state==FormulaCurveR24.MISS?ROSE:AQUA);
                c.drawRoundRect(cx-scale,cy-dp(4),cx+scale,cy+dp(4),dp(1),dp(1),pen);
            }else{
                pen.setColor(MUTED);
                c.drawRect(cx-scale,cy-dp(1.3f),cx+scale,cy+dp(1.3f),pen);
            }
            if(index==j){
                pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(dp(1.3f));pen.setColor(INK);
                c.drawRoundRect(cx-half,cy-dp(5.5f),cx+half,cy+dp(5.5f),dp(1),dp(1),pen);
                pen.setStyle(Paint.Style.FILL);
            }
        }
        pen.setColor(MUTED);pen.setTextAlign(Paint.Align.LEFT);
        c.drawText(points.length==1?"本页仅一条":"较早",left,getHeight()-dp(3),pen);
        if(points.length>1){pen.setTextAlign(Paint.Align.RIGHT);c.drawText("较新",right,getHeight()-dp(3),pen);}
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(!isEnabled())return false;
        int action=e.getActionMasked();
        if(action==MotionEvent.ACTION_DOWN){
            downX=e.getX();downY=e.getY();
            tap=hit(downX)>=0&&downY>=dp(7)&&downY<getHeight()-dp(19);
            return tap;
        }
        if(action==MotionEvent.ACTION_CANCEL||e.getPointerCount()!=1
                ||Math.abs(e.getX()-downX)>slop||Math.abs(e.getY()-downY)>slop)tap=false;
        if(action==MotionEvent.ACTION_UP&&tap){tap=false;track(hit(downX));performClick();}
        return true;
    }
    @Override public boolean performClick(){
        super.performClick();selected.accept(index);return true;
    }
    @Override public boolean onKeyDown(int code,KeyEvent e){
        int delta=code==KeyEvent.KEYCODE_DPAD_LEFT?1:code==KeyEvent.KEYCODE_DPAD_RIGHT?-1:0;
        if(delta==0||index+delta<0||index+delta>=points.length)return super.onKeyDown(code,e);
        track(index+delta);return performClick();
    }
}
