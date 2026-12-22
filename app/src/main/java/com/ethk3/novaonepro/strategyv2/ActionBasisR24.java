package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ActionSetR24.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.ScoreInputR31;
import static com.ethk3.novaonepro.strategyv2.PermutationWordR24.*;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchSignalR24.check;

/**
 * Recover the coordinates of the *remaining* error of this pair on this
 * target. Only the formation prefix is readable. The following three
 * TRAIN intervals are left for forward checks and SELECT is never read.
 * A path is fitted with continuous, oriented error moments, never with
 * the number of hits or realized profit of alternative policies.
 */
final class ActionBasisR24 {
    static final int N=10,F=8,M=12,MIN=24;
    static final int MAX_CHILDREN=8+1+8*(LIMIT-2);
    static final int QUESTIONS=OrbitFitR24.MAX_SCALES+MAX_CHILDREN;
    static final long WORK=4608L+QUESTIONS*1152L;
    // Recombination with four sealed past winner contrasts. Also
    // charge lookup of the previous visible ticket on the same side.
    static final long LAG_WORK=QUESTIONS*256L+2048L;
    private boolean transfer;
    private final double[] cross=new double[M*4];
    private final ReplayDatasetR27 data;
    private final int start,mid,end;
    private final List<Row> rows=new ArrayList<>();
    private final Map<String,Object> record;
    private final List<Object> scales=new ArrayList<>(),branches=new ArrayList<>();
    private final int[] permutation=new int[N],inverse=new int[N],temp=new int[N];
    private final Set<Integer> seen=new HashSet<>();
    private final Set<Integer> excluded;
    private final double[] vector=new double[M];
    private int clocks;
    private ActionBasisR24(ReplayDatasetR27 d,int from,int middle,int to,Map<String,Object> plan,Set<Integer> avoid){
        data=d;start=from;mid=middle;end=to;record=plan;excluded=avoid;
    }
    static int middle(ReplayDatasetR27 d,int start,int end){
        if(start<0||start>=end||end>d.size())throw new IllegalArgumentException("R24_ACTION_FORMATION");
        int count=0;
        for(int t=start;t<end;t++)if(d.causal.depth(t)>0)count++;
        int left=count/2;
        for(int t=start;t<end;t++)if(d.causal.depth(t)>0&&--left==0)return t+1;
        return -1;
    }
    static int quote(ReplayDatasetR27 d,int start,int end){
        int mid=middle(d,start,end);if(mid<=start||mid>=end)return 0;
        var clock=new Clock(d);int rows=0;
        for(int t=0;t<end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            clock.advance(t);
            if(t>=start&&clock.source>=0&&RankRepairR24.known(d,t,t<mid?mid:end))rows++;
        }
        return rows;
    }
    // The normal equations span both rank and fractional boundary signals
    // and all four cross-parent products. Fit once on the earlier prefix.
    // Apply that same fitted projection to the later prefix, not its labels.
    static final class Projection {
        private final double[][] gram=new double[F][F];
        private final double[] rhs=new double[F];
        private final double[] x=new double[F];
        private void row(double[] a,int offset){
            for(int i=0;i<4;i++)x[i]=a[offset+i];
            x[4]=x[0]*x[2];x[5]=x[0]*x[3];x[6]=x[1]*x[2];x[7]=x[1]*x[3];
        }
        void add(double[] a,int offset,double response){
            row(a,offset);
            for(int i=0;i<F;i++){
                rhs[i]+=x[i]*response;
                for(int j=0;j<=i;j++)gram[i][j]+=x[i]*x[j];
            }
        }
        void solve(){
            // Cholesky of I+X'X is defined even for tied or coincident ranks.
            for(int i=0;i<F;i++){
                for(int j=0;j<=i;j++){
                    double z=gram[i][j]+(i==j?1:0);
                    for(int k=0;k<j;k++)z-=gram[i][k]*gram[j][k];
                    gram[i][j]=i==j?Math.sqrt(z):z/gram[j][j];
                }
                for(int j=0;j<i;j++)rhs[i]-=gram[i][j]*rhs[j];
                rhs[i]/=gram[i][i];
            }
            for(int i=F-1;i>=0;i--){
                for(int j=i+1;j<F;j++)rhs[i]-=gram[j][i]*rhs[j];
                rhs[i]/=gram[i][i];check(Double.isFinite(rhs[i]));
            }
        }
        double predict(double[] a,int offset){
            row(a,offset);double s=0;
            for(int i=0;i<F;i++)s+=x[i]*rhs[i];
            return s;
        }
    }
    // An observed row stores parent features in contemporaneous slot
    // coordinates. Do not select or impute a slot by outcome.
    private static final class Row {
        final int first,t,source,group;
        final long before;
        final double[] x=new double[4*N],error=new double[N];
        double[] lag;
        int[][] edges;
        Row(Clock clock,int section,double[] z,double[] g){
            first=clock.first;t=clock.t;source=clock.source;before=clock.before;group=section;
            int[] draw=clock.d.draws[source];
            for(int i=0;i<N;i++){
                int digit=draw[i]-1;
                System.arraycopy(z,digit*D,x,4*i,4);error[i]=g[digit];
            }
        }
        boolean relativeAt(ReplayDatasetR27 d,int lag,int[] out,int[] scratch){
            int i=source-lag;
            if(i<first||!d.consecutive(t,t-i)||!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(i,before))return false;
            relative(d.draws[source],d.draws[i],out,scratch);return true;
        }
        void attach(ReplayDatasetR27 d,int clocks,int[] inverse){
            int[][] pair=new int[4][N];
            if(!relativeAt(d,span(clocks>>>8),pair[0],inverse)||
                    !relativeAt(d,span(clocks&255),pair[2],inverse))return;
            invert(pair[0],pair[1]);invert(pair[2],pair[3]);
            edges=pair;
        }
        void apply(int code,int[] out){
            for(int i=0;i<N;i++)out[i]=i;
            for(int w=code;w!=0;w>>>=3){
                int[] e=edges[(w&7)-1];
                for(int i=0;i<N;i++)out[i]=e[out[i]];
            }
        }
    }
    private boolean read(PolicySpecR27[] parents,String role,ScoreInputR31 a,ScoreInputR31 b){
        var clock=new Clock(data);
        transfer=transported(role)||PARTITION.equals(role)||ASSIGN.equals(role)||RELATION.equals(role)||PAIRED.equals(role);
        Row[] prior=transfer?new Row[WAIT]:null;
        int[] linked=new int[2];
        var nuisance=new Projection();
        double[] flat=new double[N],x=new double[D*N],g=new double[N],z=new double[N];
        Arrays.fill(flat,1./N);int[] counts=new int[2];
        for(int t=0;t<end;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            clock.advance(t);
            if(t<start||clock.source<0||!RankRepairR24.known(data,t,t<mid?mid:end))continue;
            if(!ReplayEvaluatorR27.logitsR24(parents[0].ast,a,t,z))continue;
            int left=ranks(z,x,0);
            if(!ReplayEvaluatorR27.logitsR24(parents[1].ast,b,t,z))continue;
            int right=ranks(z,x,2);
            int y=data.draws[t][parents[0].position-1]-1;
            objective(EXCHANGE.equals(role),transfer,flat,flat,left,right,0,y,g);
            var row=new Row(clock,t<mid?0:1,x,g);
            if(transfer){
                // Match the actual, previously sealed parent coordinates.
                // Nothing learned from the last label is eligible until
                // its opening AND first arrival precede this issue.
                for(int j=1;j<=WAIT&&t>=j;j++){
                    Row u=prior[(t-j)%WAIT];
                    if(u==null||u.t!=t-j||row.group!=u.group||!clock.visible(u.t))continue;
                    int winner=data.draws[u.t][parents[0].position-1];
                    int[] order=data.draws[u.source];int index=0;
                    while(index<N&&order[index]!=winner)index++;
                    check(index<N);
                    row.lag=Arrays.copyOfRange(u.x,index*4,index*4+4);linked[row.group]++;
                    break;
                }
                prior[t%WAIT]=row;
            }
            if(row.group==0)for(int i=0;i<N;i++)nuisance.add(row.x,i*4,row.error[i]);
            counts[row.group]++;rows.add(row);
        }
        record.put("samples",counts);record.put("middle",mid);record.put("stop",end);
        if(Math.min(counts[0],counts[1])<MIN)return false;
        if(transfer){
            record.put("laggedSamples",linked);record.put("laggedDimension",cross.length);
            if(Math.min(linked[0],linked[1])<MIN)return false;
        }
        nuisance.solve();
        record.put("partialCoefficients",nuisance.rhs);
        double[] energy=new double[2];
        for(Row row:rows){
            double mean=0;
            for(int i=0;i<N;i++){
                row.error[i]-=nuisance.predict(row.x,i*4);
                mean+=row.error[i]/N;
            }
            for(int i=0;i<N;i++){
                double v=row.error[i]-=mean;
                energy[row.group]+=v*v;
            }
        }
        record.put("residualEnergy",energy);
        return energy[0]>0&&energy[1]>0;
    }
    // Contributions are first collapsed to *one vector per draw*.
    // Rotations and inverse rotations are evaluated on exactly the same
    // rows. Swapping a generator with its inverse only permutes coordinates.
    static final class Moment {
        final double[][] sum,ss,z;final int dim;
        final int[] n=new int[2];
        final int code;
        double score,first,second;
        Moment(int code){this(code,M);}
        Moment(int code,int size){
            this.code=code;dim=size;sum=new double[2][dim];ss=new double[2][dim];z=new double[2][dim];
        }
        void add(int part,double[] v){
            n[part]++;
            for(int i=0;i<dim;i++){sum[part][i]+=v[i];ss[part][i]+=v[i]*v[i];}
        }
        boolean ready(){return n[0]>=MIN&&n[1]>=MIN;}
        void finish(){
            double dot=0;
            for(int j=0;j<dim;j++){
                for(int h=0;h<2;h++){
                    // Signed self-normalized sum, including the second
                    // moment of each exposure. No pooling of time blocks.
                    z[h][j]=sum[h][j]/Math.sqrt(1.+ss[h][j]);
                }
                double a=z[0][j],b=z[1][j];dot+=a*b;first+=a*a;second+=b*b;
            }
            score=dot/Math.sqrt((1+first)*(1+second));
            check(Double.isFinite(score));
        }
        boolean better(Moment prior){return ready()&&(prior==null||score>prior.score||score==prior.score&&code<prior.code);}
        double overlap(Moment other){
            double dot=0;
            for(int h=0;h<2;h++)for(int i=0;i<dim;i++)dot+=z[h][i]*other.z[h][i];
            return Math.abs(dot)/Math.sqrt((1+first+second)*(1+other.first+other.second));
        }
        List<?> describe(){return Arrays.asList(code,n[0],n[1],score);}
    }
    static void contrast(double[] x,double[] residual,int[] map,double[] v){
        Arrays.fill(v,0.);
        for(int i=0;i<N;i++){
            int j=map[i],a=4*i,b=4*j;
            double e=residual[i],f=residual[j];
            for(int k=0;k<4;k++){
                v[2*k]+=e*x[b+k];v[2*k+1]+=f*x[a+k];
            }
            // Does a neighbour carry information specifically where the
            // two rankings disagree or a seat is contested?
            double u=e*(x[a]-x[a+2]),w=f*(x[b]-x[b+2]);
            v[8]+=u*(x[b+1]-x[b+3]);v[9]+=w*(x[a+1]-x[a+3]);
            v[10]+=e*(x[a+1]-x[a+3])*(x[b]+x[b+2]);
            v[11]+=f*(x[b+1]-x[b+3])*(x[a]+x[a+2]);
        }
    }
    private Moment assess(int code,boolean word){
        Moment m=new Moment(code,transfer?cross.length:M);int probe=0;
        for(Row row:rows){
            if((++probe&127)==0)CooperativeContinuationR26.poll();
            if(word){
                if(row.edges==null)continue;
                row.apply(code,permutation);
            }else if(!row.relativeAt(data,span(code),permutation,inverse))continue;
            if(transfer&&row.lag==null)continue;
            contrast(row.x,row.error,permutation,vector);
            if(transfer){
                for(int k=0;k<4;k++)for(int a=0;a<M;a++)cross[k*M+a]=row.lag[k]*vector[a];
                m.add(row.group,cross);
            }else m.add(row.group,vector);
        }
        m.finish();return m;
    }
    private boolean generators(int gen){
        var pool=new ArrayList<Moment>();Moment best=null,next=null;
        record.put("distances",scales);
        for(int lag:OrbitFitR24.resolution(gen,rows.size(),end-start)){
            Moment m=assess(lag,false);scales.add(m.describe());
            if(!m.ready())continue;
            if(m.better(best))best=m;
            pool.add(m);
        }
        if(best==null||best.score<=0)return false;
        double gain=0;
        for(var alt:pool)if(alt!=best){
            double extra=alt.score*(1-best.overlap(alt));
            if(extra>gain){gain=extra;next=alt;}
        }
        if(next==null)return false;
        clocks=pair(Math.min(best.code,next.code),Math.max(best.code,next.code));
        record.put("generators",Arrays.asList(best.code,next.code));
        record.put("periods",Arrays.asList(span(clocks>>>8),span(clocks&255)));
        record.put("firstResidual",Arrays.asList(best.z));record.put("secondResidual",Arrays.asList(next.z));
        record.put("dependence",best.overlap(next));
        int[] pairCount=new int[2];
        for(var row:rows){
            row.attach(data,clocks,temp);
            if(row.edges!=null&&(!transfer||row.lag!=null))pairCount[row.group]++;
        }
        record.put("common",pairCount);
        return Math.min(pairCount[0],pairCount[1])>=MIN;
    }
    private Moment test(int code){
        if(!OrbitFitR24.validKey(KERNEL,OrbitFitR24.key(clocks,code)))code=reverse(code);
        int key=OrbitFitR24.key(clocks,code);
        if(!OrbitFitR24.validKey(KERNEL,key)||excluded.contains(key)||!seen.add(code))return null;
        check(seen.size()<=MAX_CHILDREN);
        var p=assess(code,true);branches.add(p.describe());return p;
    }
    static boolean supported(int key){
        if(!OrbitFitR24.validKey(KERNEL,key))return false;
        for(int w=key&32767;w!=0;w>>>=3)if((w&7)>4)return false;
        return true;
    }
    private Moment grow(int failed,int kept){
        record.put("comparisons",branches);Moment best=null;
        for(int i=1;i<=4;i++)for(int j=1;j<=4;j++)if((i-1)/2!=(j-1)/2){
            var p=test(append(i,j));
            if(p!=null&&p.better(best))best=p;
        }
        if(kept!=0&&kept>>>15==clocks){
            var p=test(kept&32767);if(p!=null&&p.better(best))best=p;
        }
        int seed=best!=null?best.code:0;
        if(failed!=0&&failed>>>15==clocks){
            int w=failed&32767;
            if(length(w)>2)seed=w&((1<<((length(w)-1)*3))-1);
            else if(seed==0)seed=w;
        }
        if(seed==0)return best;
        var path=new ArrayList<Object>();
        while(length(seed)<LIMIT){
            Moment layer=null;
            // Grow on either end; an inverse word is the same basis
            // because the learner receives both directions.
            for(int j=1;j<=4;j++)for(int direction=0;direction<2;direction++){
                var p=test(direction==0?append(seed,j):(seed<<3)|j);
                if(p!=null&&p.better(layer))layer=p;
            }
            if(layer==null)break;
            path.add(layer.describe());seed=layer.code;
            if(layer.better(best))best=layer;
        }
        record.put("growth",path);return best;
    }
    static int select(EvalContextR27 c,PolicySpecR27[] p,String role,int gen,int until,
                      int failed,int kept,Set<Integer> avoid,Map<String,Object> plan){
        check(c.labels==c.data.draws&&until<=c.split.trainTo&&until>c.split.trainFrom&&p.length==2&&
                p[0].position==p[1].position&&ActionSetR24.kind(role));
        check(failed==0||supported(failed));check(kept==0||supported(kept));
        for(int k:avoid)check(supported(k));
        int start=c.split.trainFrom,mid=middle(c.data,start,until);
        plan.put("blocked",new ArrayList<>(avoid));
        if(mid<=start||mid>=until){plan.put("state","NO_VISIBLE_PREFIX");return 0;}
        var fit=new ActionBasisR24(c.data,start,mid,until,plan,avoid);
        try(var a=c.borrowScoresR24(p[0],until);var b=c.borrowScoresR24(p[1],until)){
            if(!fit.read(p,role,a,b)){plan.put("state","NO_PAIRED_HISTORY");return 0;}
        }
        if(!fit.generators(gen)){plan.put("state","NO_SUPPORTED_DISTANCES");return 0;}
        var best=fit.grow(failed,kept);
        if(best==null||!best.ready()||best.score<=0){plan.put("state","NO_ALIGNED_INTERACTION");return 0;}
        int path=OrbitFitR24.key(fit.clocks,best.code);
        check(supported(path)&&!avoid.contains(path));
        plan.put("choice",best.describe());plan.put("response",Arrays.asList(best.z));
        plan.put("path",path);plan.put("state","ALIGNED_RESIDUAL");
        return path;
    }
}
