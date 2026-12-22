package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;

/**
 * Availability audit on the same read-only snapshot as the observer list.
 * A prior input must be complete, legal, consecutive and first received by
 * the replay cutoff for this target. This is not a record of signals,
 * forecasts, coverage of unrecorded targets, or deployment authority.
 */
final class InputReadinessR24 {
    static final int TARGETS=100,DEPTH=32;
    static final int OK=0,LATE=1,GAP=2,BAD=3;
    final int[] totals=new int[4],length=new int[TARGETS],reason=new int[TARGETS];
    int size,ten,thirtyTwo,tenEligible,deepEligible;
    String latest="",first="",error="";
    private static final class Entry {
        final String issue;
        final long ordinal,open,seen;
        final boolean clean;
        Entry(Cursor c){
            issue=c.getString(0);
            ordinal=TargetIssueResolver.isValid(issue)?TargetIssueResolver.sequenceOrdinalSU1(issue):-1;
            open=c.getLong(1);seen=c.getLong(2);
            int mask=0;
            boolean valid=ordinal>0&&open>5000&&seen>=open&&!c.isNull(3)&&c.getInt(3)==0;
            for(int j=0;j<10&&valid;j++){
                int v=c.getInt(j+4);
                if(v<1||v>10||c.getDouble(j+4)!=v)valid=false;else mask|=1<<(v-1);
            }
            clean=valid&&mask==1023;
        }
    }
    static InputReadinessR24 read(SQLiteDatabase db,CancellationSignal cancel){
        var out=new InputReadinessR24();
        Entry[] entries=new Entry[TARGETS+DEPTH];
        int count=0;
        try(Cursor c=db.rawQuery("SELECT issue,open_time,first_seen_at,dirty,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 "+
                "FROM draws ORDER BY issue DESC LIMIT 132",null,cancel)){
            while(c.moveToNext()){
                cancel.throwIfCanceled();entries[count++]=new Entry(c);
            }
        }catch(OperationCanceledException stopped){throw stopped;}
        catch(RuntimeException absent){
            cancel.throwIfCanceled();
            out.error="开奖接收记录暂时无法读取";
            return out;
        }
        out.size=Math.min(TARGETS,Math.max(0,count-1));
        if(out.size==0)return out;
        out.latest=entries[0].issue;out.first=entries[out.size-1].issue;
        for(int i=0;i<out.size;i++){
            var now=entries[i];
            int status=BAD,depth=0,limit=Math.min(DEPTH,count-i-1);
            if(now.ordinal>0&&now.open>5000){
                for(int n=1;n<=limit;n++){
                    Entry prev=entries[i+n];
                    int state=prev.ordinal<=0?BAD:prev.ordinal+n!=now.ordinal?GAP:
                            !prev.clean||prev.open>=now.open?BAD:prev.seen>now.open-5000?LATE:OK;
                    if(n==1)status=state;
                    if(state!=OK)break;
                    depth++;
                }
            }
            out.length[i]=depth;out.reason[i]=status;out.totals[status]++;
            if(limit>=10){out.tenEligible++;if(depth>=10)out.ten++;}
            if(limit==DEPTH){out.deepEligible++;if(depth==DEPTH)out.thirtyTwo++;}
        }
        return out;
    }
    String title(){
        if(!error.isEmpty())return error;
        return size==0?"开奖接收 · 等待至少两期记录":"上期及时到达  "+totals[OK]+" / "+size;
    }
    String detail(){
        StringBuilder b=new StringBuilder();
        b.append("目标期  ").append(first).append(" 至 ").append(latest);
        b.append("\n上期迟到 ").append(totals[LATE]).append("    断期 ").append(totals[GAP])
                .append("    时间或号码异常 ").append(totals[BAD]);
        if(tenEligible>0)b.append("\n连续可用  10 期  ").append(ten).append(" / ").append(tenEligible);
        if(deepEligible>0)b.append("    32 期  ").append(thirtyTwo).append(" / ").append(deepEligible);
        b.append("\n按本机首次收到时间，逐期回看开奖前 5 秒。每档分母只含前序记录数足够的目标期。");
        b.append("这里仅说明数据可用性，预测、放弃和结算以公式记录为准。");
        return b.toString();
    }
}
