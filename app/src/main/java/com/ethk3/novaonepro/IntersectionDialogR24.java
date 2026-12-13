package com.ethk3.novaonepro;

import android.app.AlertDialog;
import android.graphics.Color;
import android.widget.*;
import com.ethk3.novaonepro.strategyv2.IntersectionRowsR24;
import java.util.Map;

/** Pages are projections of the verified immutable original held by this
 * panel. No training, SQL, or changes to stake state can occur here. */
final class IntersectionDialogR24 {
    static AlertDialog show(ResearchWorkbenchActivityR30R1 a,IntersectionRowsR24 rows){
        LinearLayout page=new LinearLayout(a);page.setOrientation(LinearLayout.VERTICAL);
        page.setBackgroundColor(Color.rgb(16,29,40));
        TextView info=a.text("",14);page.addView(info);
        int pages=(rows.size+7)/8;
        final int[] index={1,pages-1};
        LinearLayout controls=new LinearLayout(a);
        String[] names={"上个位置","下个位置","上一页","下一页"};Button[] move=new Button[4];
        for(int i=0;i<4;i++){
            move[i]=new Button(a);move[i].setText(names[i]);move[i].setTextSize(13);
            controls.addView(move[i],new LinearLayout.LayoutParams(0,-2,1));
        }
        page.addView(controls);
        SeekBar timeline=new SeekBar(a);timeline.setMax(pages-1);timeline.setContentDescription("按期号浏览");
        page.addView(timeline);
        ScrollView scroll=new ScrollView(a);LinearLayout body=new LinearLayout(a);body.setOrientation(LinearLayout.VERTICAL);
        scroll.addView(body);page.addView(scroll,new LinearLayout.LayoutParams(-1,0,1));
        Runnable draw=()->{
            int p=index[0],at=index[1];timeline.setProgress(at);
            Map<String,Object> m=rows.summary(p);
            info.setText("第 "+p+" 位  ·  "+(at+1)+" / "+pages+" 页  ·  历史回放\n"
                    +"同位可比 "+m.get("n")+" / 日历 "+m.get("calendar")+"  ·  缺期 "+m.get("absentOrdinals")
                    +"\nA 命中 "+m.get("singleSetHits")+"  ·  B 命中 "+m.get("singleBHits")
                    +"\n共同出手 "+m.get("jointDenominator")+"  ·  三者各命中 "+m.get("intersectionHits")
                    +"\n并集覆盖 "+m.get("unionHits")+" / "+m.get("unionDenominator")+"  ·  并集号码数不固定");
            move[0].setEnabled(p>1);move[1].setEnabled(p<10);move[2].setEnabled(at>0);move[3].setEnabled(at+1<pages);
            body.removeAllViews();
            for(String line:rows.page(p,8*at)){TextView row=a.text(line,15);row.setTextIsSelectable(true);body.addView(row);}
            TextView proof=a.text("共同出手期选择相同，只检验筛期效果。不可用期不补号。\n原运行 "+rows.owner,13);
            proof.setTextIsSelectable(true);body.addView(proof);scroll.scrollTo(0,0);
        };
        for(int i=0;i<4;i++){int k=i;move[i].setOnClickListener(v->{index[k/2]+=k%2==0?-1:1;draw.run();});}
        timeline.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener(){
            public void onStartTrackingTouch(SeekBar s){}
            public void onProgressChanged(SeekBar s,int v,boolean user){if(user)index[1]=v;}
            public void onStopTrackingTouch(SeekBar s){draw.run();}
        });
        draw.run();
        AlertDialog dialog=new AlertDialog.Builder(a).setTitle("双路历史对照").setView(page).setPositiveButton("关闭",null).create();
        dialog.show();if(dialog.getWindow()!=null)dialog.getWindow().setLayout(-1,(int)(a.getResources().getDisplayMetrics().heightPixels*.9));
        return dialog;
    }
}
