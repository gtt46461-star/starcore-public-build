package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.*;
import static com.ethk3.novaonepro.strategyv2.DrawAlgebraR24.K;
import static com.ethk3.novaonepro.strategyv2.PermutationWordR24.append;
import static com.ethk3.novaonepro.strategyv2.PermutationWordR24.length;

/**
 * Induce two distinct time distances and an ordered composition in the
 * first part of TRAIN only. The multi-resolution period scores use the
 * eight pure components of the motion relative to the future assignment.
 * They have no dependence on highlights, nominal digit IDs or payout.
 * Both halves must have receipt support. Later TRAIN, SELECT, then fresh
 * confirmations are separate vetoes outside this class.
 */
final class OrbitFitR24 {
    static final int MIN=48,MAX_WORDS=26,MAX_SCALES=40,QUESTIONS=5*MAX_SCALES+MAX_WORDS;
    private static final int[] OFFSETS={1,4,16};
    private final ReplayDatasetR27 d;
    private final Map<String,Object> plan;
    private final int start,end,mid;
    private final String kind;
    private final List<Object> spectra=new ArrayList<>(),comparisons=new ArrayList<>();
    private final OrbitSpectrumR24.Character feature=new OrbitSpectrumR24.Character();
    private final int[] inverse=new int[K],u=new int[K],v=new int[K];
    private final List<Observation> input=new ArrayList<>();
    private static final class Observation {
        final int[] y=new int[K];
        final int source,first,row,index;
        final long before;
        final Frame frame=new Frame();
        Observation(Clock c,int index,int[] inverse){
            row=c.t;source=c.source;first=c.first;before=c.before;this.index=index;
            relative(c.d.draws[row],c.d.draws[source],y,inverse);
        }
    }
    private OrbitFitR24(ReplayDatasetR27 data,int[] slices,String op,Map<String,Object> report){
        d=data;plan=report;kind=op;start=slices[0];end=slices[1];
        int n=0;
        for(int t=start;t<end;t++)if(d.causal.depth(t)>0)n++;
        int t=start;
        for(int count=0;count<n/2;t++)if(d.causal.depth(t)>0)count++;
        mid=t;
    }
    // The expensive contractions visit only the dominant age stratum
    // inside the discovery prefix. Quote the number of ALL eligible rows
    // in that prefix as a conservative upper bound. Only clock metadata
    // is touched here. Both veto replays still cost the whole TRAIN tape.
    static int quote(EvalContextR27 c){
        int[] cuts=ArrivalStudyR24.cuts(c.data,c.split.trainFrom,c.split.trainTo);
        if(cuts==null)return 0;
        var fit=new OrbitFitR24(c.data,cuts,KERNEL,null);
        int rows=0;
        Clock clock=new Clock(c.data);
        for(int t=0;t<fit.end;t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            clock.advance(t);if(fit.eligible(clock))rows++;
        }
        return rows;
    }
    private boolean eligible(Clock c){
        return c.t>=start&&c.source>=0&&RankRepairR24.known(d,c.t,c.t<mid?mid:end);
    }
    private boolean observe(){
        int[][] supports=new int[2][MAX_LAG];
        Clock c=new Clock(d);
        for(int t=0;t<end;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            c.advance(t);
            if(!eligible(c))continue;
            int h=t<mid?0:1;
            supports[h][t-c.source-1]++;
            input.add(new Observation(c,h,inverse));
        }
        int j=0;
        for(int k=1;k<MAX_LAG;k++)if(Math.min(supports[0][k],supports[1][k])>
                Math.min(supports[0][j],supports[1][j]))j=k;
        int age=j+1;input.removeIf(a->a.row-a.source!=age);
        plan.put("splitAt",mid);plan.put("age",age);
        plan.put("fitByLag",supports[0]);plan.put("readByLag",supports[1]);
        return supports[0][j]>=MIN&&supports[1][j]>=MIN;
    }
    private static final class Profile {
        final double[][] sums;
        final int[] n=new int[2];
        double[][] reference;
        int code;
        double score;
        Profile(int dimension,int code){this.code=code;sums=new double[2][dimension];}
        void align(){
            double a=1,b=1,c=0;
            for(int j=0;j<sums[0].length;j++){
                double x=sums[0][j],y=sums[1][j];
                a+=x*x;b+=y*y;c+=x*y;
            }
            score=c/StrictMath.sqrt(a*b);
            require(Double.isFinite(score));
        }
        boolean enough(){return n[0]>=MIN&&n[1]>=MIN;}
        boolean beats(Profile q){return q==null||score>q.score||score==q.score&&code<q.code;}
        List<Object> describe(){return Arrays.asList(code,n[0],n[1],score);}
    }
    private Profile spectrum(int code){
        CooperativeContinuationR26.poll();
        var result=new Profile(CHANNELS,code);int stride=span(code);
        int i=0;
        for(var r:input){
            if((i++&127)==0)CooperativeContinuationR26.poll();
            int past=r.source-stride;
            if(past<r.first||!d.legacyIdentityR31&&!d.recordedDrawKnownByR341(past,r.before))continue;
            relative(d.draws[r.source],d.draws[past],u,inverse);
            feature.reference(r.y);int[] x=feature.compare(u);
            int side=r.index;result.n[side]++;
            for(int j=0;j<CHANNELS;j++)result.sums[side][j]+=x[j];
        }
        result.align();spectra.add(result.describe());return result;
    }
    /**
     * A law might live only in a composition. Ranking individual
     * distances cannot identify it. For a row with motion matrices
     * P_1,...,P_m, apply the pooled linear map
     *       X -> sum_j P_j X P_j^-1
     * (including each reverse direction). Contract it with each possible
     * first image of the assignment. This is an unfolding of the joint
     * response, no Cartesian product of selectable candidate formulas.
     * Subtract the two self terms, then remove the span of I and J:
     * fixed point count and overall mass survive every conjugation and
     * cannot identify a coordinate system. Fit the other factor only
     * after fixing the leading coordinate. All rows are still in TRAIN.
     */
    private int transport(Collection<Profile> candidates){
        var supported=new ArrayList<Integer>();
        for(var p:candidates)if(p.enough())supported.add(p.code);
        if(supported.size()<2)return 0;
        int width=supported.size()*2,dim=K*K;
        int[][] permutations=new int[width][K];
        boolean[] ready=new boolean[width];
        int[] pooled=new int[dim*dim];
        int[] y=new int[K];
        double[] output=new double[dim];
        var steps=new ArrayList<Object>();plan.put("contractions",steps);
        int first=-1;
        for(int phase=0;phase<=1;phase++){
            var factors=new Profile[width];
            for(int j=0;j<width;j++)factors[j]=new Profile(dim,(j%2==0?1:-1)*supported.get(j/2));
            int counter=0;
            for(Observation r:input){
                if((counter++&7)==0)CooperativeContinuationR26.poll();
                if(phase==0)Arrays.fill(pooled,0);
                int total=0;
                for(int j=0;j<width;j+=2){
                    int past=r.source-span(supported.get(j/2));
                    ready[j]=ready[j+1]=past>=r.first&&(d.legacyIdentityR31||d.recordedDrawKnownByR341(past,r.before));
                    if(!ready[j])continue;
                    relative(d.draws[r.source],d.draws[past],permutations[j],inverse);
                    invert(permutations[j],permutations[j+1]);
                    total+=2;
                    if(phase==0)for(int sign=0;sign<2;sign++){
                        int[] p=permutations[j+sign];
                        for(int a=0;a<K;a++)for(int b=0;b<K;b++)pooled[(a*K+b)*dim+p[a]*K+p[b]]++;
                    }
                }
                if(total<4||phase==1&&!ready[first])continue;
                int fixed=0;
                for(int a=0;a<K;a++)if(a==r.y[a])fixed++;
                double trace=fixed/(double)K,other=(1-trace)/(K-1);
                if(phase==1)act(y,permutations[first],r.y);
                for(int j=0;j<width;j++){
                    if(!ready[j]||phase==1&&j/2==first/2)continue;
                    var q=factors[j];double[] sum=q.sums[r.index];q.n[r.index]++;
                    Arrays.fill(output,0.);
                    if(phase==0){
                        act(y,permutations[j],r.y);
                        for(int a=0;a<K;a++){
                            int start=(a*K+y[a])*dim;
                            for(int i=0;i<dim;i++)output[i]+=pooled[start+i];
                            for(int b=j&~1;b<=(j|1);b++){
                                int[] p=permutations[b];
                                output[p[a]*K+p[y[a]]]--;
                            }
                        }
                    }else{
                        act(v,permutations[j],y);
                        for(int a=0;a<K;a++)output[a*K+v[a]]=1;
                    }
                    int denominator=phase==0?total-2:1;
                    for(int i=0;i<dim;i++)sum[i]+=output[i]/denominator-(i/K==i%K?trace:other);
                }
            }
            int best=-1;
            double bestValue=Double.NEGATIVE_INFINITY;
            List<Object> log=new ArrayList<>();steps.add(log);
            for(int j=0;j<width;j++){
                var fit=factors[j];if(!fit.enough())continue;
                fit.align();
                double inner=0;
                for(int i=0;i<dim;i++)inner+=fit.sums[0][i]*fit.sums[1][i];
                double value=inner/(fit.n[0]*(double)fit.n[1]);
                log.add(Arrays.asList(fit.describe(),value));
                if(value>bestValue){best=j;bestValue=value;}
            }
            if(best<0)return 0;
            if(phase==0)first=best;
            else{
                int a=supported.get(first/2),b=supported.get(best/2);
                plan.put("leading",Arrays.asList((first%2==0?1:-1)*a,(best%2==0?1:-1)*b));
                return pair(Math.min(a,b),Math.max(a,b));
            }
        }
        throw new IllegalStateException("R24_TRANSPORT_FACTOR");
    }
    /**
     * At most sqrt(n) dense independent lags, then a dyadic cover of the
     * tail. A changing phase explores interior points of every uncovered
     * octave. Neither the data values nor any hit rate controls this grid.
     */
    static Set<Integer> resolution(int gen,int samples,int stop){
        int dense=Math.min(MAX_SCALES-14,(int)StrictMath.sqrt(samples));
        Set<Integer> codes=new LinkedHashSet<>();
        for(int i=1;i<=dense&&i<stop;i++)codes.add(i);
        int first=dense+1;
        while(first<=255&&span(first)<stop){
            int last=Math.min(255,first*2-1);
            while(last>first&&span(last)>=stop)last--;
            // Probe a sustained boundary plus one rotating interior lag.
            int edge=Math.min(last,Integer.highestOneBit(last));
            codes.add(Math.max(first,edge));
            codes.add(first+Math.floorMod(gen-1,last-first+1));
            first=last+1;
        }
        require(codes.size()<=MAX_SCALES);
        return codes;
    }
    private int frequencies(int gen){
        var pool=new LinkedHashMap<Integer,Profile>();
        Profile first=null;
        plan.put("distances",spectra);
        for(int code:resolution(gen,input.size(),end)){
            Profile p=spectrum(code);pool.put(code,p);
            if(p.enough()&&p.beats(first))first=p;
        }
        if(first==null)return 0;
        if(TRANSPORT.equals(kind))return transport(pool.values());
        Profile second=null;double best=-Double.MAX_VALUE;
        for(Profile p:pool.values())if(p!=first&&p.enough()){
            double aa=1,bb=1,ab=0;
            for(int i=0;i<2;i++)for(int j=0;j<CHANNELS;j++){
                double a=first.sums[i][j],b=p.sums[i][j];
                aa+=a*a;bb+=b*b;ab+=a*b;
            }
            double score=p.score-ab*ab/(aa*bb);
            if(score>best){second=p;best=score;}
        }
        if(second==null)return 0;
        plan.put("fastSpectrum",Arrays.asList(first.code,first.sums[0],first.sums[1]));
        plan.put("otherSpectrum",Arrays.asList(second.code,second.sums[0],second.sums[1]));
        return pair(Math.min(first.code,second.code),Math.max(first.code,second.code));
    }

    private final SortedSet<Integer> failed=new TreeSet<>();
    private void attach(int clocks){
        Clock c=new Clock(d);int next=0;
        for(int t=0;t<end&&next<input.size();t++){
            if((t&63)==0)CooperativeContinuationR26.poll();
            c.advance(t);var r=input.get(next);
            if(t!=r.row)continue;
            require(c.source==r.source&&c.before==r.before);next++;
            // Each word needs the first two independent distances. Mark
            // a missing sum-distance explicitly for longer compositions.
            if(!r.frame.read(c,clocks,25))r.frame.available=0;
            else if(c.visible(r.frame.rows[2])){
                relative(d.draws[c.source],d.draws[r.frame.rows[2]],r.frame.moves[4],inverse);
                invert(r.frame.moves[4],r.frame.moves[5]);r.frame.available|=4;
            }
        }
        require(next==input.size());
    }
    private Profile response(int word){
        // The moving-frame law is a residual transition matrix relative
        // to the untransported source. The recurrence law measures the
        // correlation of pure context similarity with future assignment
        // agreement. Each row has at most three neighbours, always on
        // its own side of the discovery split and in the same segment.
        boolean moving=TRANSPORT.equals(kind);
        Profile profile=new Profile(moving?K*K:CHANNELS,word);
        double[][] ref=new double[2][K*K],total=new double[2][CHANNELS];
        int[] pairs=new int[2],matched=new int[2];
        int[][] context=new int[16][K],labels=new int[16][];
        int used=0,segment=-1,side=-1,needed=3;
        for(int w=word;w!=0;w>>>=3)if((w&7)>4)needed=7;
        int step=0;
        for(var r:input){
            if((step++&63)==0)CooperativeContinuationR26.poll();
            if((r.frame.available&needed)!=needed)continue;
            if(r.index!=side||r.first!=segment){side=r.index;segment=r.first;used=0;}
            r.frame.apply(word,u);
            var out=profile.sums[side];
            if(moving){
                act(v,u,r.y);
                for(int j=0;j<K;j++){
                    out[j*K+v[j]]++;
                    ref[side][j*K+r.y[j]]++;
                }
                profile.n[side]++;
            }else{
                feature.reference(u);
                for(int lag:OFFSETS)if(used>=lag){
                    int ix=(used-lag)&15;
                    int[] x=feature.compare(context[ix]);int agreement=-1;
                    for(int j=0;j<K;j++)if(r.y[j]==labels[ix][j])agreement++;
                    pairs[side]++;matched[side]+=agreement;
                    for(int j=0;j<CHANNELS;j++){
                        total[side][j]+=x[j];out[j]+=x[j]*agreement;
                    }
                }
                if(used>0)profile.n[side]++;
                System.arraycopy(u,0,context[used&15],0,K);
                labels[used&15]=r.y;used++;
            }
        }
        if(moving){
            // Compare cross-half predictive agreement in the moving
            // and the original coordinates. A static response by itself
            // cannot earn a positive contrast by being scrambled.
            double numerator=0,a=1,b=1;
            for(int i=0;i<K*K;i++){
                double l=profile.sums[0][i]-profile.n[0]/(double)K;
                double r=profile.sums[1][i]-profile.n[1]/(double)K;
                double p=ref[0][i]-profile.n[0]/(double)K;
                double q=ref[1][i]-profile.n[1]/(double)K;
                numerator+=l*r-p*q;a+=l*l+p*p;b+=r*r+q*q;
            }
            profile.score=numerator/StrictMath.sqrt(a*b);
            profile.reference=ref;
        }else{
            for(int j=0;j<2;j++)if(pairs[j]>0)for(int k=0;k<CHANNELS;k++)
                profile.sums[j][k]-=total[j][k]*matched[j]/pairs[j];
            profile.align();
        }
        comparisons.add(profile.describe());return profile;
    }
    private static boolean complete(int word){
        int used=0;
        for(int w=word;w!=0;w>>>=3)used|=1<<(((w&7)-1)/2);
        return (used&3)==3;
    }
    private Profile nominate(int clocks,int code,Set<Integer> seen){
        if(!complete(code))return null;
        if(KERNEL.equals(kind)&&!valid(kind,clocks,code))code=PermutationWordR24.reverse(code);
        if(!valid(kind,clocks,code)||failed.contains(key(clocks,code))||!seen.add(code))return null;
        Profile q=response(code);return q.enough()?q:null;
    }
    private Profile grow(int clocks,int blocked,int old){
        plan.put("comparisons",comparisons);
        var seen=new HashSet<Integer>();Profile best=null;
        for(int i=1;i<=4;i++)for(int j=1;j<=4;j++){
            if((i-1)/2==(j-1)/2)continue;
            Profile candidate=nominate(clocks,append(i,j),seen);
            if(candidate!=null&&candidate.beats(best))best=candidate;
        }
        if(old!=0&&old>>>15==clocks){
            Profile inherited=nominate(clocks,old&32767,seen);
            if(inherited!=null&&inherited.beats(best))best=inherited;
        }
        // A failure on another position need not become a new family.
        // If all direct alternatives were consumed, grow past that edge.
        int seed=best==null?0:best.code;
        if(best!=null)plan.put("firstChoice",best.describe());
        else for(int code:failed)if(code>>>15==clocks&&length(code&32767)==2){
            seed=code&32767;break;
        }
        if(seed==0)return null;
        if(blocked!=0&&blocked>>>15==clocks&&length(blocked&32767)>2){
            int word=blocked&32767;
            seed=word&((1<<((length(word)-1)*3))-1);
            plan.put("pruned",Arrays.asList(word,seed));
        }
        var history=new ArrayList<Object>();
        while(length(seed)<PermutationWordR24.LIMIT){
            Profile next=null;
            for(int k=1;k<=6;k++){
                Profile child=nominate(clocks,append(seed,k),seen);
                if(child!=null&&child.beats(next))next=child;
                if(child!=null&&child.beats(best))best=child;
            }
            if(next==null)break;
            history.add(next.describe());seed=next.code;
        }
        plan.put("growth",history);require(seen.size()<=MAX_WORDS);
        return best;
    }
    static int key(int clocks,int word){return clocks<<15|word;}
    static boolean validKey(String kind,int key){
        return key>0&&complete(key&32767)&&valid(kind,key>>>15,key&32767);
    }
    static PolicySpecR27 policy(String kind,int gen,int target,int key){
        return policy(kind,gen,target,key,false);
    }
    static PolicySpecR27 policy(String kind,int gen,int target,int key,boolean archived){
        require(validKey(kind,key));
        var node=PolicyAstR27.leaf(opcode(kind,archived),key>>>15,key&32767);
        return new PolicySpecR27(node,target,PolicySpecR27.Rule.SCORE_QUANTILE,0,OpportunityClockR24.RATE,
                1,false,0,0,IdeaFamilyR27.meta("I05",BondStudyR24.operator(kind),gen,
                (long)target<<32|key,"在整列排列上拆分独立作用，按跨期响应构造"+explain(node)));
    }
    static PolicySpecR27 select(EvalContextR27 c,int gen,String kind,int target,int failure,int survived,
                                 int[] slices,Map<String,Object> plan){
        return select(c,gen,kind,target,failure,survived,slices,plan,Collections.emptySet());
    }
    static PolicySpecR27 select(EvalContextR27 c,int gen,String kind,int target,int failure,int survived,
                                 int[] slices,Map<String,Object> plan,Set<Integer> otherFailures){
        require(kind(kind)&&c.labels==c.data.draws&&slices[4]==c.split.trainTo
                &&(failure==0||validKey(kind,failure))&&(survived==0||validKey(kind,survived)));
        var fit=new OrbitFitR24(c.data,slices,kind,plan);
        for(int key:otherFailures)require(validKey(kind,key));
        fit.failed.addAll(otherFailures);
        if(failure!=0)fit.failed.add(failure);
        plan.put("blockedAssignments",new ArrayList<>(fit.failed));
        if(!fit.observe()){plan.put("state","NO_ASSIGNMENT_HISTORY");return null;}
        plan.put("stratumRows",fit.input.size());
        require(fit.input.size()<=quote(c));
        int clocks=fit.frequencies(gen);
        if(clocks==0){plan.put("state","NO_SUPPORTED_DISTANCES");return null;}
        fit.attach(clocks);
        plan.put("periods",Arrays.asList(span(clocks>>>8),span(clocks&255)));
        var winner=fit.grow(clocks,failure,survived);
        if(winner==null){plan.put("state","NO_COMMON_ASSIGNMENTS");return null;}
        int path=key(clocks,winner.code);
        require(!fit.failed.contains(path)&&validKey(kind,path));
        plan.put("path",path);plan.put("choice",winner.describe());
        plan.put("fitMatrix",winner.sums[0]);plan.put("laterMatrix",winner.sums[1]);
        if(winner.reference!=null){
            plan.put("fitBaseline",winner.reference[0]);plan.put("laterBaseline",winner.reference[1]);
        }
        if(winner.score<=0){plan.put("state","NO_ALIGNED_INTERACTION");return null;}
        return policy(kind,gen,target,path,PRIOR_ABI.equals(plan.get("abi")));
    }
}
