package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ChartCacheR27.*;

/** The original 200-issue endpoints, indexed into the complete valid legacy series. */
public final class SkillWindowR24 {
    public static final String VERSION="ENDPOINT_INCLUSIVE_120_SPLITMIX64_FULL_INDEX_27_R24_1";
    public static int[] visibleIndices(int count) {
        if(count<0)throw new IllegalArgumentException("negative sample count");
        int length=Math.min(count,120);
        int[] keep=new int[length];
        for(int j=0;j<length;j++)keep[j]=length==1?0:(int)((long)j*(count-1)/(length-1));
        return keep;
    }
    static final class Rows {
        final double[] probability;
        final int[] hit;
        final String[] issue;
        final String role,hash;
        final int read;
        final String rejection;
        Rows(SQLiteDatabase db,String role) {
            this.role=role;
            int bound="FUTURE".equals(role)?20000:5000;
            String[] ids=new String[bound];double[] p=new double[bound];int[] y=new int[bound];
            int kept=0,count=0;String first=null;
            TableWindowR24.Digest proof=new TableWindowR24.Digest();
            proof.text("ATOMNET");proof.text(role);
            try(Cursor c=db.rawQuery("SELECT target_issue,p_model,hit,p_base,d,recorded_at FROM r27_brier_pair "+
                    "WHERE source=? AND model='ATOMNET' ORDER BY target_issue DESC LIMIT "+bound,new String[]{role})){
                while(c.moveToNext()){
                    if((count++&63)==0)CooperativeContinuationR26.poll();
                    for(int j=0;j<6;j++)proof.cell(c,j);
                    String id=c.getString(0);
                    double v=c.getDouble(1),b=c.getDouble(3),d=c.getDouble(4);
                    long h=c.getLong(2);
                    String reason=null;
                    if(id==null||id.isEmpty()||kept>0&&id.compareTo(ids[kept-1])>=0)reason="ISSUE";
                    else if(c.getType(2)!=Cursor.FIELD_TYPE_INTEGER||h<0||h>1)reason="NON_BINARY_LABEL";
                    else if(!number(c,1)||!(v>=0&&v<=1)||!number(c,3)||b!=StatsR27.BASE)reason="PROBABILITY_ABI";
                    else if(!number(c,4)||!Double.isFinite(d)||Math.abs(d-((b-h)*(b-h)-(v-h)*(v-h)))>1e-10)
                        reason="PAIRED_DIFFERENCE";
                    if(reason!=null){if(first==null)first=reason;continue;}
                    ids[kept]=id;p[kept]=v;y[kept++]=(int)h;
                }
            }
            read=count;rejection=first;hash=proof.finish();
            probability=new double[kept];hit=new int[kept];issue=new String[kept];
            for(int j=0;j<kept;j++){probability[j]=p[kept-j-1];hit[j]=y[kept-j-1];issue[j]=ids[kept-j-1];}
        }
        static boolean number(Cursor c,int column){
            return c.getType(column)==Cursor.FIELD_TYPE_INTEGER||c.getType(column)==Cursor.FIELD_TYPE_FLOAT;
        }
        void audit(Map<String,Object> m){
            m.put("seriesVersion",VERSION);m.put("originalRowsSha256",hash);
            m.put("sourceCount",hit.length);m.put("rawRead",read);m.put("rawValid",hit.length);
            m.put("rawRejected",read-hit.length);m.put("firstRejection",rejection);
            m.put("eligibleWindows",Math.max(0,hit.length-BrierSkillR27.WINDOW+1));
            m.put("role",role);m.put("model","ATOMNET");
            if(hit.length>=BrierSkillR27.WINDOW){
                m.put("firstEndpoint",issue[199]);m.put("lastEndpoint",issue[hit.length-1]);
            }
            if(read>hit.length){
                m.put("status",hit.length>=200?"PARTIAL":"INSUFFICIENT");
                m.put("note",m.get("note")+" 排除 "+(read-hit.length)+" 条，首个原因 "+rejection+"。");
            }
        }
    }

    // Jump directly to the RNG position of this endpoint in the unsampled rolling(…,1,27) stream.
    static List<double[]> visibleRolling(double[] p,int[] y){
        if(p.length!=y.length)throw new IllegalArgumentException("paired length");
        ArrayList<double[]> rows=new ArrayList<>();
        int window=BrierSkillR27.WINDOW;
        for(int index:visibleIndices(Math.max(0,p.length-window+1))){
            CooperativeContinuationR26.poll();
            long seed=27L+0x9E3779B97F4A7C15L*index*window*300L;
            double[] selected=BrierSkillR27.rolling(Arrays.copyOfRange(p,index,index+window),
                    Arrays.copyOfRange(y,index,index+window),1,seed).get(0);
            selected[0]=index+window-1;
            rows.add(selected);
        }
        return rows;
    }

    static Map<String,Object> cumulative(Rows rows) {
        List<BrierSkillR27.Point> full=BrierSkillR27.cumulative(rows.probability,rows.hit);
        List<Object> pts=new ArrayList<>();
        for(int i:visibleIndices(full.size())){
            BrierSkillR27.Point p=full.get(i);
            Map<String,Object> point=pt("#"+(p.index+1),p.bss,p.low,p.high,p.index+1,
                    "截至 "+rows.issue[p.index]+"，累计 BSS "+p.bss+"，95% 区间 "+p.low+" 至 "+p.high+"，EWMA "+p.ewma);
            point.put("endpoint",rows.issue[p.index]);point.put("ewma",p.ewma);
            pts.add(point);
        }
        String conclusion=BrierSkillR27.verdict(full);
        Map<String,Object> m=panel("","LINE","r27_brier_pair(FUTURE, ATOMNET legacy rotating ABI only)",
                "旧轮换 FUTURE 记录 "+rows.hit.length+" 条，展示 "+pts.size()+" / "+full.size()+" 个累计端点",
                "只核对旧轮换 ABI，不并入十位置模型或当前独立未来成绩。BSS 与常数 0.30 比较，区间跨零表示难以区分。全样本末点 "+conclusion,pts);
        m.put("refs",Collections.singletonList(0.0));m.put("verdict",conclusion);rows.audit(m);
        return m;
    }
    static Map<String,Object> rolling(Rows future,Rows replay) {
        Rows rows=future.hit.length>=200?future:Objects.requireNonNull(replay);
        List<Object> pts=new ArrayList<>();
        for(double[] x:visibleRolling(rows.probability,rows.hit)){
            int t=(int)x[0];String key=rows.issue[t];
            Map<String,Object> point=pt("#"+(t+1),x[1],x[2],x[3],200,
                    "从 "+rows.issue[t-199]+" 到 "+key+"，滚动 Brier "+x[1]+"，无预测能力的 95% 波动带 "+x[2]+" 至 "+x[3]);
            point.put("endpoint",key);point.put("fromIssue",rows.issue[t-199]);pts.add(point);
        }
        String role=rows==future?"旧轮换 FUTURE":"REPLAY 留出回放，不计未来成绩";
        Map<String,Object> m=panel("","LINE","r27_brier_pair("+rows.role+", ATOMNET)",role+" · 有效 "+rows.hit.length+
                " 条，展示 "+pts.size()+" 个端点","每个端点使用原序列中连续的 200 个有效样本。区间来自同概率下的无技能对照，不能作为真实命中或盈利证据。",pts);
        m.put("futureRead",future.read);m.put("futureValid",future.hit.length);
        m.put("futureRejected",future.read-future.hit.length);rows.audit(m);return m;
    }
}
