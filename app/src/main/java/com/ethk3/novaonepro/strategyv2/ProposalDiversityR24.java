package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import static com.ethk3.novaonepro.strategyv2.InductionReadbackR24.*;
import static com.ethk3.novaonepro.strategyv2.EvolutionLoopR27.Member;

/**
 * Conditional on the triples that were actually issued, compute the
 * geometry of their hit indicators under a uniform assignment of ten
 * distinct digits to ten positions. Only a reference measure for search.
 * It is never used as an estimate of the hit rate or of confirmation.
 *
 * At one position the joint probability is |S & T| / 10. For distinct
 * positions it is (9 - |S & T|) / 90. After removing the chance product
 * .09 and dividing by .21 the two correlations differ by -1/9. Holds
 * contribute zero centered exposure. Disjoint clocks are orthogonal.
 */
final class ProposalDiversityR24 implements AutoCloseable {
    static final String KEY="proposalDiversityR24",ABI="R24_ASSIGNMENT_VOLUME_2",LEGACY="R24_ASSIGNMENT_GEOMETRY_1";
    static final String SCOPE="EXPOSED_PARENT_SAMPLING";
    private static final int WIDTH=11;
    static final class Exposure {
        final int position,span,words;
        final int[] count=new int[2];
        private final long[] bits,sites;
        // Physical positions are bit-sliced alongside the active rows.
        // Fixed portfolios keep their earlier representation and ABI.
        Exposure(int position,int rows){
            check(position>=0&&position<=10&&rows>=2);
            this.position=position;span=rows;words=words(rows);
            bits=new long[2*WIDTH*words];sites=position==0?new long[8*words]:null;
        }
        private static int words(int rows){return (rows/2+(rows&1)+63)>>>6;}
        void add(int index,int triple){add(index,triple,position);}
        void add(int index,int triple,int physical){
            check(physical>0&&physical<=10&&(position==0||physical==position));
            check(index>=0&&index<span&&Integer.bitCount(triple)==3&&(triple&~1023)==0);
            int side=index<span/2?0:1;
            int row=index-side*(span/2),offset=(side*words+(row>>>6))*WIDTH;
            long flag=1L<<(row&63);
            check((bits[offset]&flag)==0);
            bits[offset]|=flag;count[side]++;
            if(sites!=null)for(int j=0;j<4;j++)if((physical&(1<<j))!=0)
                sites[(offset/WIDTH)*4+j]|=flag;
            for(int w=triple;w!=0;w&=w-1)
                bits[offset+1+Integer.numberOfTrailingZeros(w)]|=flag;
        }
        static Exposure read(ReplayEvaluatorR27.Trace t,int start,int end){
            check(t!=null&&start>=t.from&&end<=t.to);
            var e=new Exposure(t.position,end-start);
            for(int i=start;i<end;i++){
                if((i&255)==0)CooperativeContinuationR26.poll();
                if(t.skipped[i]||!t.act[i])continue;
                int set=0;
                for(int j=0;j<3;j++){
                    int digit=t.k3[i*3+j];check(digit>=0&&digit<10);set|=1<<digit;
                }
                e.add(i-start,set,t.at(i));
            }
            return e;
        }
        static Exposure read(MemberChoicesR24 choices,int position,int start,int end){
            var e=new Exposure(position,end-start);
            for(int i=start;i<end;i++){
                if((i&255)==0)CooperativeContinuationR26.poll();
                int code=choices.decision(i);
                if(code>0)e.add(i-start,code,choices.at(i));
            }
            return e;
        }
        long site(int word,int plane){
            return sites!=null?sites[word*4+plane]:(position&(1<<plane))==0?0L:-1L;
        }
        void measure(Exposure y,int half,int[] out){
            check(y.span==span&&(half==0||half==1));
            int common=0,shared=0,same=0,cross=0,crossShared=0,crossSame=0;
            boolean dynamic=position==0||y.position==0;
            if(dynamic)check(out.length==16);
            for(int k=0;k<words;k++){
                int begin=WIDTH*(half*words+k);
                long active=bits[begin]&y.bits[begin];
                if(active==0)continue;
                long changed=0,different=0;
                if(dynamic){
                    for(int j=0;j<4;j++)different|=site(half*words+k,j)^y.site(half*words+k,j);
                    different&=active;active&=~different;
                    cross+=Long.bitCount(different);
                }
                common+=Long.bitCount(active);
                for(int j=1;j<WIDTH;j++){
                    long x=bits[begin+j],b=y.bits[begin+j];
                    changed|=x^b;
                    shared+=Long.bitCount(x&b&active);
                    crossShared+=Long.bitCount(x&b&different);
                }
                same+=Long.bitCount(active&~changed);crossSame+=Long.bitCount(different&~changed);
            }
            if(out.length==16){
                out[10+3*half]=cross;out[11+3*half]=crossShared;out[12+3*half]=crossSame;
            }
            int k=half*5;
            out[k]=count[half];out[k+1]=y.count[half];out[k+2]=common;out[k+3]=shared;out[k+4]=same;
        }
        boolean both(){return count[0]!=0&&count[1]!=0;}
    }
    static double cosine(int[] x,int k,boolean same){
        int a=x[k],b=x[k+1],joint=x[k+2],common=x[k+3],equal=x[k+4];
        check(a>=joint&&b>=joint&&joint>=equal&&equal>=0
                &&common>=3L*equal&&common<=2L*joint+equal);
        if(joint==0)return 0;
        double r=(10.*common-9.*joint)/(21.*StrictMath.sqrt((double)a*b));
        return same?r:-r/9.;
    }
    static double coefficient(int[] counts,int half,int a,int b){
        int offset=half*5;
        if(a!=0&&b!=0)return cosine(counts,offset,a==b);
        int i=10+half*3,n=counts[i],shared=counts[i+1],equal=counts[i+2];
        check(n>=equal&&equal>=0&&shared>=3L*equal&&shared<=2L*n+equal);
        check(n+counts[offset+2]<=Math.min(counts[offset],counts[offset+1]));
        // Same-site comparisons and distinct-site comparisons have
        // different null covariance under a single drawn permutation.
        double same=cosine(counts,offset,true);
        return n==0?same:same-(10.*shared-9.*n)/(189.*StrictMath.sqrt((double)counts[offset]*counts[offset+1]));
    }
    static double overlap(Exposure x,Exposure y,int[] counts){
        x.measure(y,0,counts);x.measure(y,1,counts);
        // Redundant only if both chronological halves point in the
        // same positive direction. Do not penalize complementarity.
        return Math.max(0.,coefficient(counts,0,x.position,y.position))*Math.max(0.,coefficient(counts,1,x.position,y.position));
    }

    private final double[] weight;
    final ProposalVolumeR24 volume;
    private final double[][] overlap;
    private final int[][] picks;
    private final Map<String,Object> report;
    private final MemoryBudgetR31.Lease lease;
    private final int n;
    private boolean uniform=true;

    ProposalDiversityR24(Exposure[] rows,Map<String,Object> report,MemoryBudgetR31.Lease lease){
        this.lease=lease;this.report=report;
        n=rows.length;volume=new ProposalVolumeR24(n);
        volume.register(report);
        weight=new double[n];overlap=new double[n][n];picks=new int[3][n];
        int[] counts=new int[16],strongest=null;double max=0;int x=-1,y=-1;
        int supported=0,pairs=0;double total=0;
        for(int i=0;i<n;i++){
            CooperativeContinuationR26.poll();
            if(!rows[i].both())continue;
            supported++;volume.active(i);double mass=1.;
            overlap[i][i]=1.;
            for(int j=0;j<i;j++)mass+=overlap[i][j];
            for(int j=i+1;j<n;j++)if(rows[j].both()){
                double r=overlap(rows[i],rows[j],counts);
                if(rows[i].position==rows[j].position||rows[i].position==0||rows[j].position==0)volume.pair(i,j,counts);
                if(r>0)pairs++;
                if(r>max){
                    max=r;strongest=counts.clone();x=i;y=j;
                }
                overlap[i][j]=overlap[j][i]=r;
                mass+=r;
            }
            // A set of m indistinguishable trajectories has one
            // unit of proposal mass in the absence of other overlap.
            total+=weight[i]=1./mass;
        }
        double neutral=supported==0?1.:total/supported;
        for(int i=0;i<n;i++){
            if(!rows[i].both())weight[i]=neutral;
            if(weight[i]!=weight[0])uniform=false;
        }
        report.put("supported",supported);report.put("pairs",pairs);report.put("mass",total);
        report.put("weights",weight);report.put("picks",Arrays.asList(picks));
        if(strongest!=null){
            report.put("maximum",max);report.put("indices",Arrays.asList(x,y));
            report.put("locations",Arrays.asList(rows[x].position,rows[y].position));
            report.put("counts",Arrays.copyOf(strongest,10));
            if(rows[x].position==0||rows[y].position==0)report.put("distinctSite",Arrays.copyOfRange(strongest,10,16));
        }
    }
    private double mass(int index,int partner){
        if(partner<0)return weight[index];
        if(partner==index)return 0.;
        return weight[index]*(1.-overlap[partner][index]);
    }
    private int choose(long bits,int partner,boolean adapt){
        if(uniform&&partner<0){
            int direct=(int)Math.floorMod(bits,(long)n);
            if(!adapt)return direct;
            boolean equal=true;
            for(int i=1;i<n;i++)if(volume.factor(i)!=volume.factor(0)){equal=false;break;}
            if(equal)return direct;
        }
        double total=0.;
        for(int i=0;i<n;i++)total+=mass(i,partner)*(adapt?volume.factor(i):1.);
        if(total==0.){
            check(n>=2&&partner>=0);
            int pick=(int)Math.floorMod(bits,(long)(n-1));
            return pick>=partner?pick+1:pick;
        }
        double unit=(bits>>>11)*0x1.0p-53;
        // For a uniform predecessor keep its index as the quantile
        // stratum. Both alternatives spend the same single random word.
        if(uniform&&partner<0)unit=(Math.floorMod(bits,(long)n)+unit)/n;
        double x=unit*total;
        int last=-1;
        for(int i=0;i<n;i++){
            double w=mass(i,partner)*(adapt?volume.factor(i):1.);
            if(w==0)continue;
            last=i;x-=w;if(x<0)return i;
        }
        return last;
    }
    static int draw(ProposalDiversityR24 study,StatsR27.SplitMix rng,int size,int role,int partner){
        if(study==null)return rng.nextInt(size);
        check(study.n==size&&role>=0&&role<=2&&partner<size&&(role==2)==(partner>=0));
        long bits=rng.nextLong();
        study.volume.predict(study.weight);
        int prior=study.choose(bits,partner,false);
        int index=study.choose(bits,partner,true);
        study.volume.record(role,partner,bits,prior,index);
        study.picks[role][index]++;
        return index;
    }
    static ProposalDiversityR24 open(EvalContextR27 c,List<Member> parents,CreationBudgetR31 paid,
                                    Map<String,Object> stats,int generation,int slots){
        int n=parents.size(),length=c.split.selectSize();
        if(n<2||slots<=0||length<2)return null;
        // A partially constructed cohort cannot receive a diversity bonus.
        for(var m:parents)if(m.trace==null&&m.kept==null)return null;
        check(c.split.trainTo==c.split.selectFrom&&c.split.selectTo<=c.split.holdoutFrom);
        int words=Exposure.words(length);
        boolean dynamic=false;
        for(var m:parents)if(m.spec.position==0)dynamic=true;
        long perPair=2L*words*(WIDTH+(dynamic?4:0))*9+224;
        long units=n*(long)length*24+perPair*n*(n-1L)/2+(192L+8L*n)*slots*n;
        var event=new LinkedHashMap<String,Object>();stats.put(KEY,event);
        event.put("scope",SCOPE);event.put("formal",false);event.put("abi",ABI);
        event.put("dataset",c.data.datasetHash);event.put("generation",generation);
        event.put("size",n);event.put("rows",length);event.put("units",units);
        if(!paid.reserveComparisonR24("PARENT_SELECTION",units)){
            event.put("state","BUDGET_WAIT");return null;
        }
        long bytes=(96L<<10)+n*(1200L+16L*words*(WIDTH+(dynamic?4:0))+16L*n)+640L*slots;
        var grant=c.cache.memoryBudgetR31().tryAcquire(KEY,MemoryBudgetR31.Kind.RESEARCH,bytes,
                ()->Thread.currentThread().isInterrupted());
        if(!grant.acquired())throw new MemoryBudgetR31.CapacityWait(grant.reason);
        boolean ok=false;
        try{
            Exposure[] all=new Exposure[n];
            var ids=new ArrayList<String>();
            for(int i=0;i<n;i++){
                var parent=parents.get(i);var trace=parent.trace;
                if(parent.kept!=null){
                    parent.kept.verify(parent,c);
                    all[i]=Exposure.read(parent.kept,parent.spec.position,c.split.selectFrom,c.split.selectTo);
                }else{
                    check(trace.to==c.split.selectTo&&trace.position==parent.spec.position
                            &&Double.compare(trace.temperature,parent.tau)==0);
                    all[i]=Exposure.read(trace,c.split.selectFrom,c.split.selectTo);
                }
                ids.add(parent.hash());
            }
            event.put("roster",ids);
            var study=new ProposalDiversityR24(all,event,grant.lease);
            event.put("state","MEASURED");
            ok=true;return study;
        }finally{if(!ok)grant.lease.close();}
    }
    @Override public void close(){
        if(lease!=null)lease.close();
    }
    static String describe(Map<String,Object> event){
        int n=count(event,"size",10000),len=count(event,"rows",Integer.MAX_VALUE);
        check(n>=2&&len>=2&&Boolean.FALSE.equals(event.get("formal"))
                &&(ABI.equals(event.get("abi"))||LEGACY.equals(event.get("abi")))&&SCOPE.equals(event.get("scope")));
        String prefix="\n生成用父式 · "+n+" 条";
        if("BUDGET_WAIT".equals(event.get("state"))){
            check(!event.containsKey("weights")&&!event.containsKey("roster"));
            return prefix+" · 本轮无比较预算，沿用原抽取方式";
        }
        check("MEASURED".equals(event.get("state")));
        var ids=list(event.get("roster"),n);
        var distinct=new HashSet<String>();
        for(Object id:ids)check(id instanceof String&&((String)id).matches("[0-9a-f]{64}")&&distinct.add((String)id));
        int supported=count(event,"supported",n),pairs=count(event,"pairs",supported*(supported-1)/2);
        double mass=finite(event.get("mass")),sum=0;
        for(Object value:list(event.get("weights"),n)){
            double w=finite(value);
            check(w>0&&w<=1.);sum+=w;
        }
        check(InductionReadbackR24.close(sum*supported/n,mass));
        int r=0;long[] uses=new long[3];
        for(Object data:list(event.get("picks"),3)){
            for(Object x:list(data,n)){
                long k=ResearchSignalR24.number(x);check(k>=0&&k<=Integer.MAX_VALUE);
                uses[r]+=k;
            }
            r++;
        }
        check(uses[1]==uses[2]);
        prefix+=" · 两段有出手 "+supported+" 条 · 变异抽取 "+uses[0]+" 次 · 交叉配对 "+uses[1]+" 次";
        if(ABI.equals(event.get("abi")))prefix+=ProposalVolumeR24.inspect(event,n,uses);
        else check(!event.containsKey(ProposalVolumeR24.KEY));
        if(pairs==0){check(!event.containsKey("maximum"));return prefix+" · 无持续同向重合";}
        var indices=list(event.get("indices"),2);
        int i=Math.toIntExact(ResearchSignalR24.number(indices.get(0)));
        int j=Math.toIntExact(ResearchSignalR24.number(indices.get(1)));
        check(i>=0&&i<j&&j<n);
        var p=list(event.get("locations"),2);
        long a=ResearchSignalR24.number(p.get(0)),b=ResearchSignalR24.number(p.get(1));
        boolean mixed=a==0||b==0;
        check(a>=0&&a<=10&&b>=0&&b<=10&&mixed==event.containsKey("distinctSite"));
        int[] counts=new int[mixed?16:10];int k=0;
        for(Object v:list(event.get("counts"),10))counts[k++]=Math.toIntExact(ResearchSignalR24.number(v));
        if(mixed)for(Object v:list(event.get("distinctSite"),6))
            counts[k++]=Math.toIntExact(ResearchSignalR24.number(v));
        for(int h=0;h<2;h++){
            long union=(long)counts[5*h]+counts[5*h+1]-counts[5*h+2]-(mixed?counts[10+3*h]:0);
            check(union<=(h==0?len/2:len-len/2));
        }
        double early=coefficient(counts,0,(int)a,(int)b),late=coefficient(counts,1,(int)a,(int)b);
        check(early>0&&late>0&&InductionReadbackR24.close(early*late,finite(event.get("maximum"))));
        return prefix+String.format(Locale.ROOT,
                "\n持续同向重合 %d 对 · 最接近 %s 和 %s（位置 %s、%s）\n同口径共同出手 %d 次，其中同三号 %d 次 · 前后段相关 %.3f、%.3f",
                pairs,ids.get(i).toString().substring(0,8),ids.get(j).toString().substring(0,8),
                a==0?"联选":Long.toString(a),b==0?"联选":Long.toString(b),counts[2]+counts[7],counts[4]+counts[9],early,late);
    }
}
