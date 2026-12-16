package com.ethk3.novaonepro;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Context;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/** Keep the data region usable when the status wraps, display size changes or
 * action feedback is long. The chart list remains one vertical scroll target. */
final class ChartViewportR24 extends ScrollView {
    final LinearLayout controls;
    ChartViewportR24(Context context){
        super(context);
        setFillViewport(false);
        controls=new LinearLayout(context);
        controls.setOrientation(LinearLayout.VERTICAL);
        addView(controls,new ScrollView.LayoutParams(-1,-2));
        setVerticalFadingEdgeEnabled(true);
        setFadingEdgeLength(dp(6));
        setScrollbarFadingEnabled(false);
    }
    @Override protected void onMeasure(int width,int height){
        if(MeasureSpec.getMode(height)==MeasureSpec.UNSPECIFIED){
            super.onMeasure(width,height);return;
        }
        int budget=MeasureSpec.getSize(height);
        // Reserve most of the window for data. A separate, bounded command
        // strip keeps every original action accessible even at large fonts.
        int limit=Math.min(budget,Math.max(dp(48),Math.min(dp(180),budget/3)));
        super.onMeasure(width,MeasureSpec.makeMeasureSpec(limit,MeasureSpec.AT_MOST));
    }
    LinearLayout row(){
        LinearLayout bar=new LinearLayout(getContext());
        bar.setGravity(Gravity.CENTER_VERTICAL);
        controls.addView(bar,new LinearLayout.LayoutParams(-1,-2));
        return bar;
    }
    void attach(LinearLayout page,LinearLayout cards){
        page.addView(this,new LinearLayout.LayoutParams(-1,-2));
        ScrollView plots=new ScrollView(getContext());
        plots.addView(cards,new ScrollView.LayoutParams(-1,-2));
        page.addView(plots,new LinearLayout.LayoutParams(-1,0,1));
    }
    private int dp(int size){return Math.round(getResources().getDisplayMetrics().density*size);}
    Button command(LinearLayout row,String label,float space,View.OnClickListener onClick){
        Button item=new Button(getContext());
        item.setText(label);
        item.setTextSize(14);
        item.setAllCaps(false);
        item.setTextColor(Color.rgb(231,239,252));
        item.setOnClickListener(onClick);
        item.setMinWidth(0);
        item.setMinimumWidth(0);
        item.setMinHeight(dp(48));
        item.setPadding(dp(3),dp(4),dp(3),dp(4));
        GradientDrawable bg=new GradientDrawable();
        bg.setCornerRadius(dp(10));
        bg.setColor(Color.rgb(31,54,76));
        item.setBackground(new android.graphics.drawable.RippleDrawable(
                android.content.res.ColorStateList.valueOf(0x5271dfc7),bg,null));
        LinearLayout.LayoutParams layout=new LinearLayout.LayoutParams(0,-2,space);
        layout.setMargins(dp(2),dp(2),dp(2),dp(2));
        row.addView(item,layout);
        return item;
    }
    void title(LinearLayout row,String title,String guide,float space){
        Button help=command(row,title+"  ⓘ",space,v->show(title,guide));
        help.setTextSize(17);
        help.setTextColor(Color.rgb(107,233,207));
        help.setTypeface(null,Typeface.BOLD);
        help.setContentDescription(title+"，打开图表说明");
        help.setTag("chart_help_r24");
    }
    void status(TextView text){
        text.setPadding(dp(7),dp(3),dp(7),dp(5));
        text.setOnClickListener(v->show("当前状态",text.getText().toString()));
        controls.addView(text,new LinearLayout.LayoutParams(-1,-2));
    }
    private void show(String title,String text){
        Activity a=(Activity)getContext();
        if(a.isFinishing()||a.isDestroyed())return;
        new AlertDialog.Builder(a).setTitle(title).setMessage(text)
                .setPositiveButton("关闭",null).show();
    }
}
