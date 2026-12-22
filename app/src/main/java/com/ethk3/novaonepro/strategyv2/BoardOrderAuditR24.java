package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.io.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;

/** Scope is the accepted SELECT rows of a training candidate. Never used
 * for promotion, credit, scoring or issuance. Compact records survive a
 * cold restore from the same sealed phase-four replay as the candidate. */
final class BoardOrderAuditR24 {
    static final String KEY="jointCalibration";
    static final int CODE=0x52325234;
    private static void check(boolean b){
        if(!b)throw new IllegalStateException("R24_JOINT_REPLAY_NOTE");
    }
    static final class Sketch {
        final char[] mass;
        Sketch(int length){mass=new char[Math.multiplyExact(length,4)];}
        static char scale(double fraction){
            check(fraction>=-1.e-10&&fraction<=1.+1.e-10);
            return (char)Math.round(fraction*10000.);
        }
        void put(Ticket q){
            int off=q.issued*4;
            var a=q.order;
            double raw=0.,adjusted=0.;
            for(int i=0;i<K;i++){
                raw+=mass(a.forecast,i*K,q.masks[i])/K;
                adjusted+=q.mass[i]/K;
            }
            mass[off]=scale(raw);
            mass[off+1]=scale(adjusted);
            mass[off+2]=scale(a.calibration.share);
            mass[off+3]=(char)((1+a.before)*121+(1+a.vote.offered)*11+1+a.after);
        }
    }
    final long[] values=new long[12];
    void add(Tape field,int t,int[] label){
        char[] a=field.order.mass;
        values[0]++;
        values[1]+=a[4*t];
        values[2]+=a[4*t+1];
        values[3]+=a[4*t+2];
        int hits=0;
        for(int i=0;i<K;i++)
            if((field.rows.members(t,i)&(1<<(label[i]-1)))!=0)hits|=1<<i;
        values[4]+=Integer.bitCount(hits);
        int encoded=a[4*t+3],left=encoded/121-1,offered=(encoded/11)%11-1,right=encoded%11-1;
        check(right==left||right==offered&&left>=0&&offered>=0);
        if(left<0||offered<0)return;
        values[5]++;
        if(left==offered)return;
        values[9]++;
        int adjustment=((hits>>>offered)&1)-((hits>>>left)&1);
        if(adjustment!=0)values[adjustment>0?10:11]++;
        if(left==right)return;
        values[6]++;
        int diff=((hits>>>right)&1)-((hits>>>left)&1);
        if(diff!=0)values[diff>0?7:8]++;
    }
    void verify(long n){
        long[] v=values;
        for(long a:v)check(a>=0);
        check(v[0]==n&&v[1]>=3000*n&&v[1]<=10000*n&&v[2]>=3000*n&&v[2]<=v[1]&&v[3]<=10000*n);
        check(v[4]<=K*n&&v[5]<=n&&v[6]<=v[5]&&v[7]<=v[6]&&v[8]<=v[6]-v[7]);
        check(v[9]<=v[5]&&v[6]<=v[9]&&v[10]<=v[9]&&v[11]<=v[9]-v[10]);
        check(v[7]<=v[10]&&v[8]<=v[11]&&v[10]-v[7]+v[11]-v[8]<=v[9]-v[6]);
    }
    void collect(BoardOrderAuditR24 source){
        for(int i=0;i<values.length;i++)values[i]=Math.addExact(values[i],source.values[i]);
    }
    void publish(Map<String,Object> note){
        if(values[0]==0)return;
        verify(values[0]);
        var a=new ArrayList<Long>();
        for(long n:values)a.add(n);
        note.put(KEY,a);
    }
    static void describe(StringBuilder out,Map<String,Object> m,int screened){
        if(!m.containsKey(KEY))return;
        var raw=InductionReadbackR24.list(m.get(KEY),12);
        check(raw.size()==12);
        var r=new BoardOrderAuditR24();long[] v=r.values;
        for(int i=0;i<v.length;i++)v[i]=ResearchSignalR24.number(raw.get(i));
        check(v[0]>0&&v[0]<=5000L*screened);
        r.verify(v[0]);
        out.append(String.format(Locale.ROOT,
                "\n行列模型 · 历史筛选段评分 %d 期次\n十位候选均值　校准前 %.2f%% → 校准后 %.2f%%　实际 %.2f%%"+
                "\n整盘模型平均权重 %.2f%% · 其余为等可能对照"+
                "\n位置偏差修正 · 可比较 %d 次"+
                "\n全部换位建议 %d 次，挽回 %d 次，丢失 %d 次"+
                "\n其中采用 %d 次，挽回 %d 次，丢失 %d 次"+
                "\n比较在后续选位规则前进行。含观望期，各公式分别计，未选位置不结算。",
                v[0],v[1]/(100.*v[0]),v[2]/(100.*v[0]),10.*v[4]/v[0],v[3]/(100.*v[0]),v[5],v[9],v[10],v[11],v[6],v[7],v[8]));
    }
    static boolean current(ReplayEvaluatorR27.Trace t){
        return t.order!=null||t.routing!=null;
    }
    static void verify(ReplayEvaluatorR27.Trace t){
        check(t.position==0&&current(t));
        int n=0,act=0,h=0;
        check(t.auditFrom>=t.from&&t.auditFrom<=t.to);
        for(int k=t.auditFrom;k<t.to;k++)if(!t.skipped[k]){
            n++;
            if(t.act[k]){act++;if(t.hit[k]==1)h++;}
        }
        if(t.order!=null)t.order.verify(n);
        if(t.routing!=null){
            var r=t.routing;
            check(r.eligible==n&&r.signals==act&&r.changed>=0&&r.changed<=n&&
                    r.redirected>=0&&r.redirected<=Math.min(act,r.changed)&&r.changed-r.redirected<=n-act&&
                    r.saved>=0&&r.lost>=0&&r.saved<=h&&r.lost<=act-h&&r.saved+r.lost<=r.redirected);
        }
    }
    static void write(DataOutputStream d,ReplayEvaluatorR27.Trace t)throws IOException{
        verify(t);
        d.writeInt(t.auditFrom);
        d.writeByte((t.routing==null?0:1)|(t.order==null?0:2));
        if(t.routing!=null){
            var r=t.routing;
            d.writeInt(r.eligible);d.writeInt(r.changed);d.writeInt(r.signals);
            d.writeInt(r.redirected);d.writeInt(r.saved);d.writeInt(r.lost);
        }
        if(t.order!=null)for(long n:t.order.values)d.writeLong(n);
    }
    static void read(DataInputStream d,ReplayEvaluatorR27.Trace t)throws IOException{
        t.auditFrom=d.readInt();
        int bits=d.readUnsignedByte();check(bits>0&&bits<=3);
        if((bits&1)!=0){
            var r=t.routing=new BoardRoutingR24.Impact();
            r.eligible=d.readInt();r.changed=d.readInt();r.signals=d.readInt();
            r.redirected=d.readInt();r.saved=d.readInt();r.lost=d.readInt();
        }
        if((bits&2)!=0){
            var r=t.order=new BoardOrderAuditR24();
            for(int i=0;i<r.values.length;i++)r.values[i]=d.readLong();
        }
        verify(t);
    }
}
