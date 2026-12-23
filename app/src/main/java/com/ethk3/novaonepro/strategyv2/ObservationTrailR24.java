package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import java.util.*;
import com.ethk3.novaonepro.TargetIssueResolver;

/** A read-only diagnostic. Use the same membership, timely writer return,
 * provenance and settlement verdict as the original opportunity report.
 * No reranking, score approximation, money or qualification flows through it.
 */
public final class ObservationTrailR24 {
    public static final int PERIODS=24;
    public static final class Step {
        public final String issue;
        public final int scheduled,frozen,acted,settled,late;
        Step(String issue,int n,int f,int a,int s,int m){
            this.issue=issue;
            if(n<0||s<0||m<0||s>a||a>f||f>n-m)throw new IllegalArgumentException("R24_TRAIL_LEDGER");
            scheduled=n;frozen=f;acted=a;settled=s;late=m;
        }
        public int waiting(){return acted-settled;}
        public int skipped(){return frozen-acted;}
        public int unknown(){return scheduled-frozen-late;}
        public String describe(){
            return issue+" 期"+(scheduled==0?" · 无观察登记":
                    " · 登记 "+scheduled+" · 按时冻结 "+frozen+"\n出号已结 "+settled+" · 出号待核 "+waiting()+" · 规则跳过 "+skipped()+
                    "\n超时 "+late+" · 未确认 "+unknown());
        }
    }
    public final List<Step> steps;
    public final Step total;
    public final String error;
    private ObservationTrailR24(List<Step> data,String problem){
        steps=Collections.unmodifiableList(data);
        error=problem;
        int n=0,f=0,a=0,s=0,m=0;
        for(Step p:steps){
            n=Math.addExact(n,p.scheduled);f=Math.addExact(f,p.frozen);
            a=Math.addExact(a,p.acted);s=Math.addExact(s,p.settled);
            m=Math.addExact(m,p.late);
        }
        total=new Step("",n,f,a,s,m);
    }
    public String title(){
        if(!error.isEmpty())return error;
        if(steps.isEmpty())return "尚无逐期名单登记";
        return steps.get(steps.size()-1).issue+" 期止 · 全部观察名单";
    }
    static final String SQL="SELECT target_ordinal,min(target_issue),max(target_issue),count(*),sum(frozen),"+
            "sum(frozen*decision),sum(frozen*decision*completed),sum(missed),sum(frozen*missed) FROM ("+
            OpportunityR24.MEMBER+") WHERE role='OBSERVER' AND target_ordinal BETWEEN ? AND ? GROUP BY target_ordinal ORDER BY target_ordinal";
    /** Caller owns the chart snapshot. The endpoint is a registered
     * ordinal for any role. Missing columns are never treated as zero wins. */
    public static ObservationTrailR24 read(SQLiteDatabase db,CancellationSignal stop){
        stop.throwIfCanceled();
        try{
            long high;
            try(var c=db.rawQuery("SELECT target_ordinal FROM "+OpportunityR24.TABLE+
                    " ORDER BY target_ordinal DESC LIMIT 1",null,stop)){
                if(!c.moveToFirst())return new ObservationTrailR24(Collections.emptyList(),"");
                high=c.getLong(0);
            }
            if(high<=0||high>Integer.MAX_VALUE)throw new IllegalArgumentException("R24_TRAIL_RANGE");
            long low=Math.max(1,high-PERIODS+1);
            var data=new ArrayList<Step>();
            for(long i=low;i<=high;i++)
                data.add(new Step(TargetIssueResolver.fromSequenceOrdinalSU1(i),0,0,0,0,0));
            try(var c=db.rawQuery(SQL,new String[]{String.valueOf(low),String.valueOf(high)},stop)){
                while(c.moveToNext()){
                    stop.throwIfCanceled();
                    int at=(int)(c.getLong(0)-low);
                    String id=data.get(at).issue;
                    if(!id.equals(c.getString(1))||!id.equals(c.getString(2))||c.getLong(8)!=0)
                        throw new IllegalArgumentException("R24_TRAIL_WITNESS");
                    data.set(at,new Step(id,Math.toIntExact(c.getLong(3)),Math.toIntExact(c.getLong(4)),
                            Math.toIntExact(c.getLong(5)),Math.toIntExact(c.getLong(6)),Math.toIntExact(c.getLong(7))));
                }
            }
            return new ObservationTrailR24(data,"");
        }catch(OperationCanceledException cancelled){throw cancelled;}
        catch(RuntimeException unavailable){
            stop.throwIfCanceled();
            return unavailable(unavailable);
        }
    }
    public static ObservationTrailR24 unavailable(RuntimeException problem){
        return new ObservationTrailR24(Collections.emptyList(),"观察凭证暂不可读 · "+problem.getClass().getSimpleName());
    }
}
