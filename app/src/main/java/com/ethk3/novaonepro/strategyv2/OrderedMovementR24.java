package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;

/**
 * Induce an ordered word on ONE axis. A previous address at site i
 * is first transported by A and then by B. Learn the unknown mapping
 * from B(A(i)) to the previous address of the next member of i.
 * Both source and target cover all ten addresses once per issue.
 *
 * An off-diagonal law can be strong even if neither one-step movement
 * ever predicts a digit directly. Score the complete transfer matrix,
 * including rows on which the direct map fails. Do not select on a
 * winning ticket, target position or retrospectively favourable dates.
 */
final class OrderedMovementR24 {
    static final String KEY="orderedMovementR24",ABI="ORDERED_ROW_INDUCTION_1";
    static final int MIN=16, CELLS=100, UNIT=1_000_000;
    static final int PAIR=0,IDENTITY=1,LEFT=2,RIGHT=3,REVERSE=4,BASES=5;
    private OrderedMovementR24(){}
    static boolean accepts(String law){
        return BoardSequenceR24.supports(law)||BoardAdaptiveR24.GRAPH.equals(law);
    }
    static int signed(int i){return (i&1)==0?-i/2:(i+1)/2;}
    static int composition(int i,int j){return extend(extend(0,signed(i)),signed(j));}
    static int edge(int a,int b,int width){return (a*width+b)*CELLS;}

    /** Every cut has its own complete inputs. Empty days are not compressed
     * into consecutive rows, and late targets stop at their own cut. */
    static final class Dates {
        final int[] at;
        final int start,end;
        int n;
        Dates(BoardGrowthR24 owner,int lo,int hi,int depth){
            start=lo;end=hi;at=new int[hi-lo];
            for(int t=lo+depth;t<hi;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                if(owner.allowed(t,hi)&&visible(owner.c.data,t,depth)==depth)at[n++]=t;
            }
        }
    }

    // Select cuts with timestamps alone. Timely labels are a lower bound
    // on usable support. First find the largest common lower bound that
    // fits three disjoint blocks, leaving full depth after each boundary.
    // Recheck late labels at each actual cut before accepting the change.
    static final class Blocks {
        final Dates one,two,three;
        Blocks(BoardGrowthR24 owner,int start,int stop,int d,int cut,int later){
            one=new Dates(owner,start,cut,d);two=new Dates(owner,cut,later,d);
            three=new Dates(owner,later,stop,d);
        }
        int least(){return Math.min(one.n,Math.min(two.n,three.n));}
        int range(){return Math.max(one.n,Math.max(two.n,three.n))-least();}
        boolean enough(){return least()>=MIN&&three.n>=2*MIN;}
    }
    static int after(int[] timely,int n,int end,int depth){
        int pos=Arrays.binarySearch(timely,end,n,timely[end-1]+1+depth);
        return pos>=0?pos:-1-pos;
    }
    static Blocks partition(BoardGrowthR24 owner,int start,int stop,int d){
        int n=stop-start;
        Blocks fixed=new Blocks(owner,start,stop,d,start+n/3,start+2*n/3);
        if(fixed.range()<=1&&fixed.enough())return fixed;
        int[] timely=new int[n];
        int m=0;
        for(int t=start+d;t<stop;t++){
            if((t&31)==0)CooperativeContinuationR26.poll();
            if(owner.allowed(t,t+1)&&visible(owner.c.data,t,d)==d)timely[m++]=t;
        }
        int lo=MIN,hi=m/3,cut=-1,later=-1;
        while(lo<=hi){
            int target=(lo+hi)>>>1;
            int end=after(timely,m,target,d)+target;
            if(end<=m&&m-after(timely,m,end,d)>=Math.max(2*MIN,target)){
                cut=timely[target-1]+1;later=timely[end-1]+1;lo=target+1;
            }else hi=target-1;
        }
        if(cut<0)return fixed;
        Blocks balanced=new Blocks(owner,start,stop,d,cut,later);
        if(!balanced.enough())return fixed;
        if(!fixed.enough()||balanced.least()>fixed.least()||
                balanced.least()==fixed.least()&&balanced.range()<fixed.range())return balanced;
        return fixed;
    }

    static final class Grid {
        final int width;
        final int[][] maps;
        final int[] scratch=new int[K],target=new int[K];
        final int[] groups;
        Grid(int depth){
            width=2*depth-1;
            maps=new int[width][K];groups=new int[width*width*CELLS];
        }
        void row(BoardGrowthR24 owner,int t){
            var d=owner.c.data;
            for(int i=0;i<width;i++)
                map(d,t,i==0?0:extend(0,signed(i)),maps[i],scratch);
            for(int i=0;i<K;i++)scratch[d.draws[t-1][i]-1]=i;
            int[] values=owner.c.labels[t];
            for(int i=0;i<K;i++)target[i]=scratch[values[i]-1];
        }
        void fit(BoardGrowthR24 owner,Dates block){
            for(int pos=0;pos<block.n;pos++){
                row(owner,block.at[pos]);
                for(int a=0;a<width;a++){
                    if((a&15)==0)CooperativeContinuationR26.poll();
                    int[] first=maps[a];
                    for(int b=0;b<width;b++){
                        // Use (a,0) for a single movement. Skip inverses,
                        // repeated lags and the redundant (0,b).
                        if(a==0&&b!=0||a!=0&&b!=0&&(a+1)/2==(b+1)/2)continue;
                        int base=edge(a,b,width);
                        int[] last=maps[b];
                        for(int j=0;j<K;j++)
                            groups[base+K*last[first[j]]+target[j]]++;
                    }
                }
            }
        }
        // Cross product of the two centered histograms, multiplied by
        // n*m. A permutation contributes K edges but one sampling date.
        long overlap(Grid other,int from,long denominator){
            long result=-denominator;
            for(int k=from;k<from+CELLS;k++)result+=(long)groups[k]*other.groups[k];
            return result;
        }
    }

    static final class Plan {
        final int start,stop,depth,cut,later;
        final int[] counts=new int[3];
        int a,b,proposed;
        long advantage;
        // Signed micro-nats per row over five reference scores on each half.
        // Index 0 compares the path against a flat distribution, the others
        // against identity, first step, second step and reversed composition.
        final int[] gains=new int[BASES*2];
        Plan(int start,int stop,int depth,int cut,int later){
            this.start=start;this.stop=stop;this.depth=depth;this.cut=cut;this.later=later;
        }
        int tested(){return 4*(depth-1)*(depth-2);}
        int code(){return composition(a,b);}
        boolean held(){
            if(advantage<=0)return false;
            for(int v:gains)if(v<=0)return false;
            return true;
        }
        void nominate(Grid x,Grid y){
            int m=x.width;
            long pairs=(long)counts[0]*counts[1];
            long[] one=new long[m];
            for(int i=0;i<m;i++)one[i]=x.overlap(y,edge(i,0,m),pairs);
            // The third block has no voice in this choice, even if the
            // first choice fails. Equal scores keep deterministic order.
            for(int i=1;i<m;i++){
                CooperativeContinuationR26.poll();
                for(int j=1;j<m;j++){
                    if((i+1)/2==(j+1)/2)continue;
                    int offset=edge(i,j,m);
                    long v=x.overlap(y,offset,pairs);
                    long reference=Math.max(Math.max(0L,one[0]),Math.max(one[i],one[j]));
                    reference=Math.max(reference,x.overlap(y,edge(j,i,m),pairs));
                    if(v-reference>advantage){a=i;b=j;advantage=v-reference;}
                }
            }
            if(advantage>0)proposed=code();
        }
        void confirm(BoardGrowthR24 owner,Grid x,Grid y,Dates tail){
            if(proposed==0)return;
            int m=x.width;
            int[] first={a,0,a,b,b},last={b,0,0,0,a};
            double[] log=new double[BASES*CELLS],sums=new double[BASES*2];
            // Each source role has exactly counts[0]+counts[1] outcomes.
            // This matches the symmetric two-count prior per address.
            double denominator=counts[0]+counts[1]+2.*K;
            for(int j=0;j<BASES;j++){
                int offset=edge(first[j],last[j],m);
                for(int k=0;k<CELLS;k++)
                    log[j*CELLS+k]=StrictMath.log(K*(2.+x.groups[offset+k]+y.groups[offset+k])/denominator);
            }
            for(int p=0;p<tail.n;p++){
                if((p&31)==0)CooperativeContinuationR26.poll();
                x.row(owner,tail.at[p]);
                int part=p<tail.n/2?0:BASES;
                for(int j=0;j<BASES;j++){
                    int[] u=x.maps[first[j]],v=x.maps[last[j]];
                    for(int i=0;i<K;i++)
                        sums[part+j]+=log[j*CELLS+K*v[u[i]]+x.target[i]];
                }
            }
            for(int k=0;k<2;k++){
                int offset=BASES*k,dates=k==0?tail.n/2:tail.n-tail.n/2;
                for(int j=0;j<BASES;j++){
                    double gain=sums[offset]-(j==0?0.:sums[offset+j]);
                    gains[offset+j]=(int)StrictMath.floor(UNIT*gain/(K*dates));
                }
            }
        }
    }
    static Plan discover(BoardGrowthR24 owner,int start,int stop,int maxDepth){
        if(start<owner.c.split.trainFrom||stop>owner.c.split.trainTo||stop<=start||
                stop!=ReplayEvaluatorR27.allowedRowsR24(stop)||maxDepth<3||maxDepth>MAX_LAG+1)
            throw new IllegalArgumentException("R24_ORDERED_DISCOVERY_PREFIX");
        for(int d=maxDepth;d>=3;d=d==3?2:Math.max(3,d/2)){
            // Depth only depends on available dates. Never rerun on a
            // shorter suffix after an unsuccessful fit or confirmation.
            var blocks=partition(owner,start,stop,d);
            if(!blocks.enough())continue;
            Dates one=blocks.one,two=blocks.two,three=blocks.three;
            var plan=new Plan(start,stop,d,one.end,two.end);
            plan.counts[0]=one.n;plan.counts[1]=two.n;plan.counts[2]=three.n;
            var x=new Grid(d);var y=new Grid(d);
            x.fit(owner,one);y.fit(owner,two);
            plan.nominate(x,y);
            plan.confirm(owner,x,y,three);
            return plan;
        }
        return null;
    }

    // Share only the sealed prefix discovery across compatible families.
    // Every challenged executable must still fit its own parameters and
    // pass its own full-stream and chosen-action comparisons.
    static boolean improves(BoardGrowthR24.Proposal extra,BoardGrowthR24.Proposal baseline){
        if(baseline==null||!Double.isFinite(extra.score())||extra.lane==null)return false;
        for(int h=0;h<2;h++)if(extra.count[h]!=baseline.count[h]||
                !(extra.gain[h]>Math.max(0.,baseline.gain[h])))return false;
        return true;
    }
    static final class Study {
        boolean attempted;
        Plan plan;
        Plan obtain(BoardGrowthR24 owner,String family,int start,int stop,int bound,Map<String,Object> trial){
            if(attempted){
                if(plan!=null&&(plan.start!=start||plan.stop!=stop))throw new IllegalStateException("R24_ORDERED_OWNER");
                return plan;
            }
            if(bound<3||stop-start<3*(2*MIN+3))return null;
            int m=2*bound-1;
            long cells=(long)m*m*CELLS;
            long cost=6*cells+(long)(stop-start)*(32L*m*m+200L*m+1000);
            if(!owner.budget.quoteR24(cost,cost,false))return null;
            var claim=owner.c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,
                    (256L<<10)+8*cells+32L*(stop-start),()->Thread.currentThread().isInterrupted());
            if(!claim.acquired())return null;
            try(var lease=claim.lease){
                if(!owner.budget.reserveComparisonR24(family,cost))return null;
                trial.put("orderedDiscoveryUnits",cost);
                plan=discover(owner,start,stop,bound);attempted=true;
                return plan;
            }
        }
    }
    static final String NO_PATH="NO_PATH",VETO="VETO",HELD="HELD",APPLIED="APPLIED",
            BUDGET="WAIT_BUDGET",DUPLICATE="DUPLICATE",DEPTH="DEPTH";
    static List<Integer> values(int[] v){
        List<Integer> list=new ArrayList<>();for(int n:v)list.add(n);return list;
    }
    static List<Object> encode(Plan p,String law,String state,String program){
        return Arrays.asList(ABI,"H_TRAIN",p.start,p.stop,p.depth,values(p.counts),
                p.proposed,p.advantage,values(p.gains),law,state,program,p.cut,p.later);
    }
    private static int bounded(List<?> data,int i,int n){return BoardTurnR24.val(data,i,n);}
    static Plan read(Object raw){
        var a=list(raw,14);check(a.size()==14&&ABI.equals(a.get(0))&&"H_TRAIN".equals(a.get(1)));
        int start=bounded(a,2,Integer.MAX_VALUE),stop=bounded(a,3,Integer.MAX_VALUE),d=bounded(a,4,MAX_LAG+1);
        check(start<stop&&d>=3);
        int cut=bounded(a,12,stop),later=bounded(a,13,stop);
        check(start<cut&&cut<later&&later<stop);
        int[] limits={start,cut,later,stop};
        var p=new Plan(start,stop,d,cut,later);
        var sizes=list(a.get(5),3);check(sizes.size()==3);
        for(int i=0;i<3;i++){
            int dates=limits[i+1]-limits[i];
            p.counts[i]=bounded(sizes,i,dates-d);
            check(p.counts[i]>=(i==2?MIN*2:MIN));
        }
        p.proposed=bounded(a,6,4095);
        p.advantage=ResearchSignalR24.number(a.get(7));
        check(p.advantage>=0&&p.advantage<=9L*p.counts[0]*p.counts[1]);
        var gains=list(a.get(8),BASES*2);check(gains.size()==BASES*2);
        for(int i=0;i<BASES*2;i++){
            long v=ResearchSignalR24.number(gains.get(i));
            check(v>=-32L*UNIT&&v<=32L*UNIT);p.gains[i]=(int)v;
        }
        check(a.get(9) instanceof String&&a.get(10) instanceof String&&a.get(11) instanceof String);
        String law=(String)a.get(9),state=(String)a.get(10),program=(String)a.get(11);
        check(accepts(law));
        if(p.advantage==0){
            check(p.proposed==0&&NO_PATH.equals(state)&&program.isEmpty());
            for(int n:p.gains)check(n==0);
        }else{
            int code=p.proposed;
            check(word(code)&&symbols(code)==2&&depth(code)<=d&&(code&31)!=((code>>>6)&31));
            if(!p.held())check(VETO.equals(state)&&program.isEmpty());
            else if(APPLIED.equals(state)||HELD.equals(state)){
                var q=PolicyAstR27.leaf(law,code,0);
                check(valid(q)&&(q.toString().equals(program)||
                        PolicyAstR27.leaf(law,BoardJourneyR24.TAG|code,0).toString().equals(program)||
                        PolicyAstR27.leaf(law,BoardJourneyR24.TAG|code,BoardJourneyR24.TAG).toString().equals(program)));
            }else check((BUDGET.equals(state)||DEPTH.equals(state)||DUPLICATE.equals(state))&&program.isEmpty());
        }
        return p;
    }
    static void publish(Map<String,Object> note,Object source){
        if(!(source instanceof List))return;
        int driven=0,replayed=0,chosen=0;
        List<?> representative=null;
        for(Object raw:(List<?>)source){
            var m=row(raw);
            if(!m.containsKey(KEY)||!"PROPOSED".equals(m.get("state"))||m.get("policy")==null)continue;
            var rec=list(m.get(KEY),14);var p=read(rec);
            var cuts=list(m.get("cuts"),5);
            check("H_TRAIN".equals(m.get("scope"))&&Boolean.FALSE.equals(m.get("formal"))
                    &&Boolean.FALSE.equals(m.get("independent"))&&count(m,"positions",1023)==1023
                    &&rec.get(9).equals(m.get("domain"))&&family((String)rec.get(9)).equals(m.get("family"))
                    &&bounded(cuts,0,Integer.MAX_VALUE)==p.start&&bounded(cuts,1,Integer.MAX_VALUE)==p.stop);
            if(representative!=null)check(rec.subList(0,9).equals(representative.subList(0,9))&&
                    rec.subList(12,14).equals(representative.subList(12,14)));
            boolean takes=APPLIED.equals(rec.get(10)),ran=!"".equals(rec.get(11));
            if(representative==null||takes||ran&&"".equals(representative.get(11)))
                representative=rec;
            if(ran){
                var race=row(m.get(BoardRaceR24.KEY));
                check(!rec.get(11).equals(race.get("baseline"))&&takes==rec.get(11).equals(race.get("selected")));
                int occurrences=0;
                for(Object path:(List<?>)m.get("laws"))if(rec.get(11).equals(list(path,6).get(0)))occurrences++;
                check(occurrences==1&&ResearchSignalR24.number(m.get("wordReplayUnits"))>0);
                replayed++;
            }
            if(takes)chosen++;
            driven++;
        }
        if(driven>0)note.put(KEY,Arrays.asList(representative,driven,replayed,chosen));
    }
    static void append(StringBuilder out,Map<String,Object> note){
        if(!note.containsKey(KEY))return;
        var item=list(note.get(KEY),4);check(item.size()==4);
        var p=read(item.get(0));var example=list(item.get(0),14);
        int n=bounded(item,1,10000),fit=bounded(item,2,n),used=bounded(item,3,fit);
        check(n>0&&(fit>0)==!"".equals(example.get(11))&&(used>0)==APPLIED.equals(example.get(10)));
        out.append("\n两步位置转移 · 训练内比较 ").append(p.tested()).append(" 种顺序")
                .append("\n三段有效期 ").append(p.counts[0]).append(" / ").append(p.counts[1]).append(" / ").append(p.counts[2])
                .append("\n段长（含预热） ").append(p.cut-p.start).append(" / ").append(p.later-p.cut).append(" / ").append(p.stop-p.later);
        if(p.proposed==0){out.append(" · 未找到独立于单步及反序的路径");return;}
        out.append("\n候选映射 ").append(shape(p.proposed,true));
        if(!p.held()){out.append(" · 第三段未复现");return;}
        out.append(" · 第三段复现\n同场训练 ").append(fit).append(" 次 · 优先采用 ").append(used).append(" 次");
        if(fit==0)out.append(" · 未进入额外训练");
        out.append("。仅作生成依据。");
    }
}
