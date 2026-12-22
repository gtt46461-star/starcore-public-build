package com.ethk3.novaonepro;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.Paint;
import android.view.MotionEvent;
import android.view.View;
import android.view.ViewConfiguration;
import com.ethk3.novaonepro.strategyv2.BoardReceiptR24;
import java.util.Locale;
import java.util.function.Consumer;

import static com.ethk3.novaonepro.FormulaPlotR24.*;

/** One immutable prediction, rendered using the data available before
 * reveal. Touching a different cell only changes the explanatory text. */
final class BoardGridR24 extends View {
    private final Paint pen=new Paint(Paint.ANTI_ALIAS_FLAG);
    private final int slop;
    private final float density;
    private final Consumer<String> label;
    private BoardReceiptR24 data;
    private int row,col;
    private float x,y;
    private boolean moved;
    BoardGridR24(Context context,Consumer<String> output){
        super(context);label=output;
        density=getResources().getDisplayMetrics().density;
        slop=ViewConfiguration.get(context).getScaledTouchSlop();
        setFocusable(true);setClickable(true);
        setImportantForAccessibility(IMPORTANT_FOR_ACCESSIBILITY_YES);
    }
    void show(BoardReceiptR24 receipt){
        data=receipt;row=data.position-1;col=-1;reveal=false;refresh();
    }
    void locate(int site){
        if(data==null||site<0||site>=10)return;
        row=site;col=-1;refresh();
    }
    private boolean reveal;
    void reveal(boolean visible){reveal=visible;if(data!=null)refresh();}
    private void refresh(){
        var message=data.describe(row);
        if(col>=0)message+=String.format(Locale.ROOT,"\n号码 %d    %.2f%%    %s",col+1,
                100.*data.probability(row,col),data.included(row,col)?"在三号中":"未入三号");
        if(reveal&&data.settled)message+="\n本位开出 "+data.opened(row)+(data.included(row,data.opened(row)-1)?" · 候选内":" · 候选外");
        label.accept(message);
        setContentDescription(data.issue+" 期，竖轴位置，横轴号码。原选第 "+data.position+" 位，"+
                (reveal||!data.settled?data.state():(data.acted?"当期发出信号":"原定跳过"))+
                "。"+message+"。双击查看下一位置。");
        invalidate();
    }
    @Override public boolean performClick(){
        super.performClick();
        if(data==null)return false;
        row=(row+1)%10;col=-1;refresh();return true;
    }
    @Override public boolean onTouchEvent(MotionEvent e){
        if(data==null||getHeight()<11||getWidth()<11)return false;
        switch(e.getActionMasked()){
            case MotionEvent.ACTION_DOWN:x=e.getX();y=e.getY();moved=false;return true;
            case MotionEvent.ACTION_CANCEL:moved=true;return true;
            case MotionEvent.ACTION_MOVE:
                moved|=Math.abs(x-e.getX())>slop||Math.abs(y-e.getY())>slop;
                return true;
            case MotionEvent.ACTION_UP:
                if(!moved&&Math.abs(x-e.getX())<=slop&&Math.abs(y-e.getY())<=slop){
                    int i=(int)(y*11/getHeight())-1,j=(int)(x*11/getWidth())-1;
                    if(i>=0&&i<10&&j<10){
                        row=i;col=Math.max(-1,j);
                        refresh();super.performClick();
                    }
                }
                return true;
            default:return false;
        }
    }
    @Override protected void onDraw(Canvas c){
        super.onDraw(c);
        if(data==null)return;
        float w=getWidth()/11f,h=getHeight()/11f;
        float gap=Math.min(Math.min(w,h)*.08f,density);
        if(gap<=0)return;
        pen.setTextSize(Math.min(14*getResources().getDisplayMetrics().scaledDensity,Math.min(w,h)*.56f));
        pen.setTextAlign(Paint.Align.CENTER);
        float lift=-.5f*(pen.ascent()+pen.descent());
        pen.setStyle(Paint.Style.FILL);pen.setColor(MUTED);c.drawText("位",w*.5f,h*.5f+lift,pen);
        for(int i=0;i<10;i++){
            pen.setColor(col==i?AQUA:INK);c.drawText(String.valueOf(i+1),w*(i+1.5f),.5f*h+lift,pen);
            boolean kept=i==data.position-1;
            pen.setColor(kept?AQUA:i==row?0xffffd17c:INK);
            c.drawText(String.valueOf(i+1),w*.5f,h*(i+1.5f)+lift,pen);
            for(int j=0;j<10;j++){
                float left=(j+1)*w,top=(i+1)*h;
                double p=data.probability(i,j);
                int tone=(int)Math.round(152*Math.min(1.,3*p));
                boolean in=data.included(i,j);
                pen.setColor(in?(kept?AQUA:BLUE):Color.rgb(28,46+tone/2,67+tone));
                c.drawRoundRect(left+gap,top+gap,left+w-gap,top+h-gap,2*gap,2*gap,pen);
                boolean opened=reveal&&data.settled&&data.opened(i)==j+1;
                if(in||opened){
                    pen.setColor(in?0xff071a2c:Color.WHITE);
                    c.drawText(String.valueOf(j+1),left+.5f*w,top+.5f*h+lift,pen);
                }
                if(opened){
                    pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(Math.max(1,1.45f*gap));
                    pen.setColor(in?0xff071a2c:Color.WHITE);
                    c.drawCircle(left+.5f*w,top+.5f*h,.40f*Math.min(w,h),pen);
                    pen.setStyle(Paint.Style.FILL);
                }
            }
        }
        pen.setStyle(Paint.Style.STROKE);pen.setStrokeWidth(Math.max(1,1.5f*gap));pen.setColor(AQUA);
        float top=data.position*h;
        c.drawRoundRect(gap,top+gap,getWidth()-gap,top+h-gap,3*gap,3*gap,pen);
        if(row!=data.position-1||col>=0){
            pen.setColor(0xffffd17c);
            float left=col<0?0:(col+1)*w;
            c.drawRoundRect(left+gap,(row+1)*h+gap,(col<0?getWidth():left+w)-gap,(row+2)*h-gap,3*gap,3*gap,pen);
        }
    }
}
