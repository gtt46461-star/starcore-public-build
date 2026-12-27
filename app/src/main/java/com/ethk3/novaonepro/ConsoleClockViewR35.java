package com.ethk3.novaonepro;

import android.content.Context;
import android.graphics.Canvas;
import android.graphics.Rect;
import android.util.AttributeSet;
import android.widget.TextView;

/** Target-scoped console row. A hidden page or a stale UI read is not a display acknowledgement. */
public final class ConsoleClockViewR35 extends TextView {
    private final Rect visible=new Rect();
    private String target="";
    private ConsoleClockR35 receipt;
    private long drawnAt;
    private boolean expanded;

    public ConsoleClockViewR35(Context context,AttributeSet attrs){
        super(context,attrs);
        setOnClickListener(view->{
            expanded=!expanded;
            render();
        });
        render();
    }
    void reset(String next){
        target=next==null?"":next;
        drawnAt=0;
        receipt=null;
        render();
    }
    void bind(ConsoleClockR35 next){
        if(next==null||!target.equals(next.target))return;
        if(!next.sameReceipt(receipt))drawnAt=0;
        receipt=next;
        render();
    }
    private void render(){
        String message=receipt==null?"早线 "+target+"  等待本期读回":receipt.text(expanded,drawnAt);
        setEnabled(receipt!=null);
        if(!message.contentEquals(getText()))setText(message);
    }
    @Override protected void onDraw(Canvas canvas){
        super.onDraw(canvas);
        if(receipt==null||drawnAt!=0||getWindowVisibility()!=VISIBLE||!isShown()
                ||!hasWindowFocus()||!getGlobalVisibleRect(visible))return;
        drawnAt=System.currentTimeMillis();
        if(expanded)post(this::render);
    }
}
