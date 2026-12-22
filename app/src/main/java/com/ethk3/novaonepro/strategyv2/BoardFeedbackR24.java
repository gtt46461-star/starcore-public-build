package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.hash;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.number;

/** A discovery question derived from sealed observer errors. Only the
 * direction of an edge may leave this stage. No prior wins, probabilities
 * or selected positions are inherited by the next program. */
final class BoardFeedbackR24 {
    static final String KEY="fieldFeedbackR24",MEMORY="fieldFeedbackClockR24",ABI="R24_BOARD_RESIDUAL_V1";
    static final int MIN=48,LIMIT=96;
    static final long WORK=LIMIT*2L*MAX_LAG*K*32;
    static final class Sample {
        final int t;
        final long settled;
        final BoardFieldR24.Frame original;
        Sample(int i,long at,BoardFieldR24.Frame frame){t=i;settled=at;original=frame;}
    }
    static final class Gain {
        final int lag;
        final int[] support=new int[3];
        final double[] total=new double[3],squares=new double[3];
        Gain(int x){lag=x;}
        // Score the residual of the *submitted* probability matrix along
        // a complete correspondence. Ten correlated cells give one number.
        void add(int part,int[] recent,int[] older,int[] opened,double[] p,int[] inverse){
            if(lag<0)for(int i=0;i<K;i++)inverse[older[i]-1]=i;
            double error=0.;
            for(int i=0;i<K;i++){
                int target=lag>0?older[i]:recent[inverse[recent[i]-1]];
                error+=((opened[i]==target?1.:0.)-p[i*K+target-1])/K;
            }
            support[part]++;total[part]+=error;squares[part]+=error*error;
        }
        double score(){
            return support[0]<MIN/3||total[0]<=0.?0.:total[0]/StrictMath.sqrt(.01+squares[0]);
        }
        boolean retained(){
            return score()>0.&&support[1]>=MIN/3&&support[2]>=MIN/3&&total[1]>0.&&total[2]>0.;
        }
    }
    static Object carry(Map<String,Object> stats){
        Object memory=stats.get(MEMORY);
        if(memory==null)return null;
        check(memory instanceof List);
        var row=(List<?>)memory;
        check(row.size()==4&&ABI.equals(row.get(0))&&number(row.get(1))>0&&number(row.get(1))<Long.MAX_VALUE&&
                row.get(2) instanceof String&&((String)row.get(2)).matches("[0-9a-f]{64}")&&
                hash(row.subList(0,3)).equals(row.get(3)));
        return memory;
    }
    static long last(Map<String,Object> stats){
        Object m=carry(stats);
        return m==null?-1L:number(((List<?>)m).get(1));
    }
    static int nominate(EvalContextR27 c,int stop,List<Sample> rows,String proof,Map<String,Object> stats,
                        Map<String,Object> audit){
        int n=rows.size();
        check(stop<=c.split.trainTo&&n>=MIN&&n<=LIMIT&&!c.data.legacyIdentityR31&&c.labels==c.data.draws);
        var d=c.data;
        int middle=n/3,late=2*n/3;
        long through=last(stats),end=d.causal.before(stop);
        long earlyCut=d.causal.before(rows.get(middle).t),lateCut=d.causal.before(rows.get(late).t);
        check(earlyCut>0&&lateCut>earlyCut&&end>lateCut);
        int[] inverse=new int[K],sites=new int[K];
        Gain[] options=new Gain[2*MAX_LAG];
        for(int j=1;j<=MAX_LAG;j++){options[2*j-2]=new Gain(j);options[2*j-1]=new Gain(-j);}
        int used=0;
        for(int i=0;i<n;i++){
            CooperativeContinuationR26.poll();
            Sample z=rows.get(i);int t=z.t;
            check(t>=c.split.trainFrom+2&&t<stop&&d.ordinals[t]>through&&d.ordinals[t]==z.original.ordinal&&
                    z.settled>=d.knownAtR31[t]&&z.settled<end&&d.recordedDrawKnownByR341(t,end));
            through=d.ordinals[t];sites[z.original.selected-1]++;
            int part=i<middle?0:i<late?1:2;
            long before=part==0?earlyCut:part==1?lateCut:end;
            if(z.settled>=before||!d.recordedDrawKnownByR341(t,before))continue;
            int depth=Math.min(t-c.split.trainFrom,visible(d,t,MAX_LAG+1));
            if(depth<2)continue;
            used++;
            for(Gain g:options){
                int lag=Math.abs(g.lag);
                if(lag<depth)g.add(part,d.draws[t-1],d.draws[t-1-lag],d.draws[t],z.original.values,inverse);
            }
        }
        Gain best=null;
        var discovered=new ArrayList<Object>();
        for(var g:options){
            discovered.add(Arrays.asList(g.lag,g.support[0],g.score()));
            if(g.score()>0.&&(best==null||g.score()>best.score()))best=g;
        }
        // The later two periods can veto only the already nominated path.
        // They cannot select a different winning direction in retrospect.
        int answer=best!=null&&best.retained()?best.lag:0;
        audit.put("observations",n);audit.put("eligible",used);audit.put("selectedSites",Arrays.toString(sites));
        audit.put("originals",proof);audit.put("through",through);audit.put("firstBlock",discovered);
        audit.put("cuts",Arrays.asList(earlyCut,lateCut,end));
        if(best!=null){
            audit.put("candidate",best.lag);
            audit.put("support",Arrays.asList(best.support[0],best.support[1],best.support[2]));
            audit.put("residual",Arrays.asList(best.total[0],best.total[1],best.total[2]));
        }
        audit.put("nomination",answer);
        audit.put("state",answer==0?"VETO_NO_REPEATED_RESIDUAL":"QUESTION_ONLY");
        var next=new ArrayList<Object>(Arrays.asList(ABI,through,proof));next.add(hash(next));
        stats.put(MEMORY,next);
        return answer;
    }
}
