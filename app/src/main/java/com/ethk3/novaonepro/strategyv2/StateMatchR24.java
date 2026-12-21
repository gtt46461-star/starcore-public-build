package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.function.BooleanSupplier;
import static com.ethk3.novaonepro.strategyv2.MatrixScalesR24.MARKS;
import static com.ethk3.novaonepro.strategyv2.RankDestinationR24.*;
import static com.ethk3.novaonepro.strategyv2.MatrixProgramR24.require;

/**
 * Match a pending decision to past, pre-draw assignment surfaces.
 * There are no policy scores, actions or hit labels in the estimator.
 * Its common calendar is frozen once, before comparing any receipts.
 * A matched historical observation is never new qualification evidence.
 */
final class StateMatchR24 {
    static final String KEY="currentStructureR24",ABI="R24_ALIGNED_MOVEMENT_1";
    static final int LIMIT=720,BLOCK=24,MIN=240;
    final long through,cutoff,revision;
    final String source,seal;
    final int width,available;
    final double score,advantage;
    // Index i is the forecast whose result is i issues before the new
    // target. Value is shared by every contender, including the anchor.
    private final boolean[] similar;
    private StateMatchR24(long last,long cut,long sourceRevision,String data,int span,double average,
                          double lift,boolean[] bits){
        through=last;cutoff=cut;revision=sourceRevision;source=data;
        score=average;advantage=lift;width=span;similar=bits;
        int yes=0;StringBuilder p=new StringBuilder();
        for(boolean bit:bits){p.append(bit?'1':'0');if(bit)yes++;}
        available=yes;
        seal=StatsR27.sha256(JsonR27.write(Arrays.asList(ABI,last,cut,sourceRevision,data,span,
                average,lift,p.toString())));
    }
    boolean applies(int age){
        require(age>=1&&age<=LIMIT);
        return similar[age];
    }
    Map<String,Object> record(){
        var r=new LinkedHashMap<String,Object>();
        r.put("method",ABI);r.put("through",through);r.put("cutoff",cutoff);r.put("revision",revision);
        r.put("source",source);r.put("calendar",seal);r.put("available",available);r.put("window",width);
        r.put("scoreVsUniform",score);r.put("scoreVsEqualWeight",advantage);
        r.put("descriptive",true);
        return r;
    }
    private static final class Surface {
        final double[] prediction=new double[K*K];
        double energy;
        int width;
        // Return the continuous overlap of residual transition matrices.
        // Both alignment AND amplitude must agree. Weak uniform surfaces
        // cannot become a match by the convention that two zeros agree.
        double overlap(Surface earlier){
            double dot=0;
            for(int i=0;i<prediction.length;i++)dot+=prediction[i]*earlier.prediction[i];
            return energy<=1.e-12||earlier.energy<=1.e-12?0:2*dot/(energy+earlier.energy);
        }
    }
    private static final class History {
        final ReplayDatasetR27 d;
        final int n;
        final int[][] counts=new int[EXPERTS][K*K];
        final int[] low=new int[H],size=new int[H],slot=new int[K],older=new int[K],
                where=new int[K],first=new int[K],second=new int[K],origin=new int[K];
        final int[] archive;
        final boolean[] known;
        final double[][] p=new double[EXPERTS][K*K];
        final PathHorizonR24.Log evidence=new PathHorizonR24.Log();
        final PathHorizonR24 learner=new PathHorizonR24(evidence);
        final Surface[] before=new Surface[LIMIT+1];
        History(ReplayDatasetR27 data,int stop){
            d=data;n=stop;
            archive=new int[n*K];known=new boolean[n];
        }
        boolean usable(int t,long cut){
            if(t<3||t<n&&!d.consecutive(t,3)||t==n&&!d.consecutive(n-1,2))return false;
            for(int j=1;j<=3;j++)if(!d.recordedDrawKnownByR341(t-j,cut))return false;
            return true;
        }
        void move(int h,int t,int sign){
            int at=t*K;
            for(int k=0;k<K;k++){
                int word=archive[at+k];
                for(int a=0;a<A;a++){
                    int ix=k*K+coordinate(word,a);
                    counts[h*A+a][ix]+=sign;
                    require(counts[h*A+a][ix]>=0);
                }
            }
            size[h]+=sign;
        }
        void advance(int t,long now,long cut){
            // Count only fully observed paths. Late labels can be
            // retained in the separate estimator, never backdated here.
            if(t>0){
                int prev=t-1;
                if(d.recordedDrawKnownByR341(prev,cut)&&usable(prev,d.causal.before(prev))
                        &&d.consecutive(prev,3)&&d.ordinals[prev]+1==now){
                    int[] y=d.draws[prev];
                    learner.learn(y);
                    for(int i=0;i<K;i++)archive[prev*K+i]=origin[y[i]-1];
                    known[prev]=true;
                    for(int h=0;h<H;h++)move(h,prev,1);
                }
            }
            learner.clear();
            for(int h=0;h<H;h++){
                while(low[h]<t&&now-d.ordinals[low[h]]>MARKS[h]){
                    if(known[low[h]])move(h,low[h],-1);
                    low[h]++;
                }
            }
        }
        void project(int t,long age){
            int ready=0;
            for(int h=0;h<H;h++){
                if(t<MARKS[h])break;
                if(size[h]*2<MARKS[h])continue;
                for(int a=0;a<A;a++){
                    int id=h*A+a;
                    int[] c=counts[id];double[] table=p[id];
                    for(int j=0;j<K;j++){
                        int index=coordinate(origin[j],a);
                        for(int i=0;i<K;i++)table[i*K+j]=(c[i*K+index]+.5)/(size[h]+.5*K);
                    }
                    learner.stage(id,table,origin,-1,size[h]);
                }
                ready++;
            }
            if(ready==0)return;
            learner.freeze();
            if(age>LIMIT||ready<2)return;
            var frame=new Surface();
            double peak=0;
            for(int h=0;h<H;h++){
                double span=0;
                for(int a=0;a<A;a++){
                    int id=h*A+a;
                    double w=learner.weight(id);
                    if(w==0)continue;
                    span+=w;
                    // Name the column by the origin slot, never by
                    // digit. A consistent digit renaming is immaterial.
                    for(int i=0;i<K;i++)for(int j=0;j<K;j++)
                        frame.prediction[i*K+slot[j]]+=w*(p[id][i*K+j]-.1);
                }
                if(span>peak){frame.width=MARKS[h];peak=span;}
            }
            for(double v:frame.prediction)frame.energy+=v*v;
            before[(int)age]=frame;
        }
        StateMatchR24 run(long through,long cut,long revision,BooleanSupplier stop){
            long previous=-1;
            for(int t=0;t<=n;t++){
                if((t&15)==0){
                    CooperativeContinuationR26.poll();
                    if(stop.getAsBoolean())return null;
                }
                long now=t==n?through+1:d.ordinals[t];
                long when=t==n?cut:d.causal.before(t);
                if(when<=previous||when<=0||now<0||now>through+1)return null;
                previous=when;
                advance(t,now,when);
                if(!usable(t,when))continue;
                origins(d,t,origin,slot,older,where,first,second);
                // Warm calibration ahead of the paired tape. The
                // sufficient statistics still include the full history.
                long age=through+1-now;
                if(age<=LIMIT+MIN)project(t,age);
            }
            Surface current=before[0];
            if(current==null||evidence.trained<MIN||current.energy<=1.e-12||stop.getAsBoolean())return null;
            boolean[] bits=new boolean[LIMIT+1];
            for(int age=1;age<=LIMIT;age++)bits[age]=before[age]!=null&&current.overlap(before[age])>=.5;
            return new StateMatchR24(through,cut,revision,d.datasetHash,current.width,
                    evidence.score/evidence.trained,(evidence.score-evidence.uniform)/evidence.trained,bits);
        }
    }
    static StateMatchR24 create(ReplayDatasetR27 d,long through,long cut,long revision,BooleanSupplier stop){
        int n=d.size();
        if(n<MIN+100||n>RuntimeR27.DATASET_ROWS||d.rejectedRows!=0||d.legacyIdentityR31
                ||through<1||through==Long.MAX_VALUE||revision<0||d.ordinals[n-1]!=through||
                !d.recordedDrawKnownByR341(n-1,cut)||stop.getAsBoolean())return null;
        ReplayEvaluatorR27.checkEvolutionRangeR30(n);
        return new History(d,n).run(through,cut,revision,stop);
    }
}
