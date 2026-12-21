package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.RuleProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.RuleInductionR24.Example;
import static com.ethk3.novaonepro.strategyv2.SetMotionR24.FIRST;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Learn a clause about a frozen set. Candidate columns are the responses
 * of single slots, pairs and triples to movements of the whole assignment.
 * The response is (hit - previously issued set probability). A joint
 * contrast removes both main effects. No historical time of the optimum,
 * chosen digit or monetary outcome is an operand.
 *
 * Only the first half of the scheduled TRAIN prefix proposes a coordinate
 * or a pair. Each of the remaining two blocks may veto it, never repair
 * or replace it. The proposal then competes with other splits under the
 * existing description cost and untouched chronological controls.
 */
final class SetRegimeR24 {
    static final String KEY="motionHypothesesR24";
    static final int D=SetMotionR24.END-FIRST,DIM=D*(D+1)/2;
    static final int WORK=49152;
    static final String CALENDAR="motionClockR24";
    /** Schedule only from pre-draw availability. The original absolute
     * half and three-quarter dates are lower bounds. If a bank is still
     * warming up, consume two full four-cell designs at the nominal
     * support floor before closing its block. No retry, no moving an
     * observation out of a block after reading a result. The formation
     * cutoff, all later TRAIN checks, SELECT and confirmation never move.
     */
    static final class Schedule {
        static final int FORM=2*4*24,VERIFY=2*4*12;
        final int begin,end;
        final int[] issued=new int[3],known=new int[3];
        int split,second;
        Schedule(int start,int stop){
            begin=start;end=stop;split=second=stop;
        }
        void offer(int t){
            check(t>=begin&&t<end);
            int j=t<split?0:t<second?1:2;
            issued[j]++;
            if(j==0&&issued[0]==FORM)split=Math.max(t+1,begin+(end-begin)/2);
            if(j==1&&issued[1]==VERIFY)second=Math.max(t+1,begin+3*(end-begin)/4);
        }
        int account(ReplayDatasetR27 d,int t){
            int j=t<split?0:t<second?1:2;
            if(!RankRepairR24.known(d,t,j==0?split:j==1?second:end))return -1;
            known[j]++;return j;
        }
        List<Integer> receipt(){
            return Arrays.asList(begin,split,second,end,issued[0],issued[1],issued[2],known[0],known[1],known[2]);
        }
    }
    static final class Ordered extends ArrayList<Example> {
        final Schedule clock;
        Ordered(int begin,int end){clock=new Schedule(begin,end);}
    }
    private static void clock(StringBuilder text,Map<String,Object> plan){
        var v=list(plan.get(CALENDAR),10);
        int[] ticks=new int[4];int total=0;
        for(int j=0;j<4;j++)ticks[j]=num(v,j,10000);
        int a=ticks[0],b=ticks[1],c=ticks[2],end=ticks[3];
        check(a<=b&&b<=c&&c<=end&&b>=a+(end-a)/2&&c>=a+3*(end-a)/4);
        if(plan.containsKey("until"))check(end==count(plan,"until",10000));
        text.append("\n多期条件训练 · 实际可用的预测与按时揭晓的结果");
        for(int j=0;j<3;j++){
            int n=num(v,4+j,ticks[j+1]-ticks[j]),valid=num(v,7+j,n);
            int quota=j==0?Schedule.FORM:Schedule.VERIFY;
            int floor=j==0?a+(end-a)/2:a+3*(end-a)/4;
            if(j!=2){
                if(ticks[j+1]<end)check(n>=quota);
                if(ticks[j+1]>floor)check(n<=quota);
            }
            total+=valid;
            text.append("\n").append(j==0?"提案":j==1?"第一次复核":"第二次复核")
                    .append(" · 排期 ").append(ticks[j+1]-ticks[j]).append("，可测 ").append(n)
                    .append("，段内可核对 ").append(valid);
        }
        check(total<=count(plan,"available",10000));
    }

    private final int[] n,h;
    private final double[] forecast;
    private final int[] active=new int[D],side=new int[D];
    private SetRegimeR24(int terms){
        n=new int[4*terms];h=new int[n.length];forecast=new double[n.length];
    }
    private static int cell(int i,int j){return 4*(j*(j+1)/2+i);}
    private static int sign(double x){
        return !Double.isFinite(x)||Math.abs(x-.1)<=1.e-12?-1:x<.1?1:0;
    }
    static boolean supported(int op,double[] x){
        // In a signed contrast, a zero direction is not the opposite sign.
        if(kind(op)==TEST&&a(op)==8&&b(op)>=FIRST)return sign(x[b(op)])>=0;
        if(kind(op)==SAME_SIDE&&c(op)==8&&a(op)>=FIRST)
            return sign(x[a(op)])>=0&&sign(x[b(op)])>=0;
        return true;
    }
    private void add(int k,Example v){
        n[k]++;h[k]+=v.hit;forecast[k]+=3.*v.inputs[5];
    }
    void observe(Example v){
        int total=0;
        for(int j=0;j<D;j++){
            int y=sign(v.inputs[j+FIRST]);if(y<0)continue;
            int base=cell(0,j);
            for(int k=0;k<total;k++){
                int i=active[k];
                add(base+4*i+2*side[i]+y,v);
            }
            active[total++]=j;side[j]=y;
            add(base+4*j+y,v);
        }
    }
    void verify(int i,int j,Example v){
        int x=sign(v.inputs[i+FIRST]),y=sign(v.inputs[j+FIRST]);
        if(x>=0&&y>=0)add(i==j?x:2*x+y,v);
    }
    // Binary contrast (low minus high) or an alternating 2 by 2
    // contrast. A predictable change in hit rate that the probability
    // model already explains cannot nominate a new decision rule.
    private double contrast(int at,boolean pair,int floor){
        double impulse=0.,error=0.,variance=0.;
        for(int k=0;k<(pair?4:2);k++){
            int i=at+k;
            if(n[i]<floor)return 0.;
            double weight=(pair?k==0||k==3:k==1)?1.:-1.;
            impulse+=weight*h[i]/n[i];
            error+=weight*(h[i]-forecast[i])/n[i];variance+=1./n[i];
        }
        return impulse*error>0.?Math.copySign(Math.min(Math.abs(impulse),Math.abs(error))
                /StrictMath.sqrt(variance),error):0.;
    }
    private boolean supports(int at,boolean pair,double direction,int total,int floor){
        if(direction*contrast(at,pair,floor)<=0.)return false;
        int takes=0,hits=0;
        for(int k=0;k<(pair?4:2);k++){
            if((pair?k==0||k==3:k==1)!=(direction>0.))continue;
            takes+=n[at+k];hits+=h[at+k];
        }
        return 100L*takes>=15L*total&&100L*hits>=35L*takes;
    }
    private List<Object> values(int at,boolean pair){
        var v=new ArrayList<Object>();
        for(int k=at;k<at+(pair?4:2);k++)v.add(Arrays.asList(n[k],h[k],forecast[k]));
        return v;
    }
    static int nominate(List<Example> rows,List<Object> log,int path){
        int[] totals=new int[3];
        for(var v:rows)if(v.segment>=0)totals[v.segment]++;
        if(totals[0]<48||totals[1]<24||totals[2]<24)return 0;
        var fit=new SetRegimeR24(DIM);int counter=0;
        for(var v:rows)if(v.segment==0){
            if((counter++&31)==0)CooperativeContinuationR26.poll();
            fit.observe(v);
        }
        double best=1.e-10,direction=0.;int x=-1,y=-1;
        for(int j=0;j<D;j++)for(int i=0;i<=j;i++){
            double v=fit.contrast(cell(i,j),i!=j,24);
            if(Math.abs(v)>best){
                best=Math.abs(v);direction=v;x=i;y=j;
            }
        }
        var r=new LinkedHashMap<String,Object>();log.add(r);
        r.put("path",path);r.put("rows",Arrays.asList(totals[0],totals[1],totals[2]));
        r.put("scope","TRAIN_DISJOINT");r.put("formal",false);r.put("independent",false);
        if(x<0){r.put("op",0);r.put("accepted",false);return 0;}
        boolean pair=x!=y;
        int op=pair?compare(SAME_SIDE,FIRST+x,FIRST+y,8):compare(TEST,8,FIRST+y,0);
        r.put("op",op);
        var later=new SetRegimeR24[]{null,new SetRegimeR24(1),new SetRegimeR24(1)};
        for(var v:rows)if(v.segment>0)later[v.segment].verify(x,y,v);
        var blocks=new ArrayList<Object>();r.put("blocks",blocks);
        blocks.add(fit.values(cell(x,y),pair));
        boolean passed=fit.supports(cell(x,y),pair,direction,totals[0],24);
        for(int k=1;k<3;k++){
            blocks.add(later[k].values(0,pair));
            passed&=later[k].supports(0,pair,direction,totals[k],12);
        }
        r.put("accepted",passed);return passed?op:0;
    }
    private static int num(List<?> v,int index,int limit){
        int x=MotionLineageR24.number(v.get(index));check(x>=0&&x<=limit);return x;
    }
    static void describe(StringBuilder text,Map<String,Object> plan){
        if(plan.containsKey(CALENDAR))clock(text,plan);
        if(!plan.containsKey(KEY))return;
        var items=(List<?>)plan.get(KEY);
        check(items.size()>0&&items.size()<(1<<MAX_DEPTH));
        int approved=0;Set<Integer> paths=new HashSet<>();
        for(var raw:items){
            var r=row(raw);int path=count(r,"path",(1<<MAX_DEPTH)-1);
            check(path>0&&paths.add(path)&&"TRAIN_DISJOINT".equals(r.get("scope"))
                    &&Boolean.FALSE.equals(r.get("formal"))&&Boolean.FALSE.equals(r.get("independent")));
            var totals=list(r.get("rows"),3);
            int a0=num(totals,0,10000),a1=num(totals,1,10000),a2=num(totals,2,10000);
            check(a0>=48&&a1>=24&&a2>=24&&a0+a1+a2<=count(plan,"available",10000));
            int op=MotionLineageR24.number(r.get("op"));
            if(op==0){check(!r.containsKey("blocks")&&Boolean.FALSE.equals(r.get("accepted")));continue;}
            boolean pair=kind(op)==SAME_SIDE;
            check(b(op)>=FIRST&&(pair?a(op)>=FIRST&&c(op)==8:kind(op)==TEST&&a(op)==8));
            check(op==compare(kind(op),a(op),b(op),c(op)));
            var blocks=list(r.get("blocks"),3);boolean passed=true;double direction=0.;
            for(int j=0;j<3;j++){
                var t=new SetRegimeR24(1);int total=num(totals,j,10000),used=0;
                var cells=list(blocks.get(j),pair?4:2);
                for(int z=0;z<cells.size();z++){
                    var q=list(cells.get(z),3);
                    used+=t.n[z]=num(q,0,total);t.h[z]=num(q,1,t.n[z]);
                    t.forecast[z]=finite(q.get(2));
                    check(t.forecast[z]>=0.&&t.forecast[z]<=t.n[z]+1.e-8);
                }
                check(used<=total);
                if(j==0){direction=t.contrast(0,pair,24);check(Math.abs(direction)>1.e-10);}
                passed&=t.supports(0,pair,direction,total,j==0?24:12);
            }
            same(passed,r.get("accepted"));
            if(passed)approved++;
        }
        text.append("\n多期结构条件 · 训练前段提问 ").append(items.size())
                .append(" 次，后两段均支持 ").append(approved).append(" 次，仅用于生成规则");
    }
}
