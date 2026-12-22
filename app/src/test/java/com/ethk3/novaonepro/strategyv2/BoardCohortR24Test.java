package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardCohortR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardMotifR24Test.perm;

/** Controlled permutations exercise learning and accounting only. */
public final class BoardCohortR24Test {
    static int[] identity(){return new int[]{0,1,2,3,4,5,6,7,8,9};}
    static void exchange(int[] p,int a,int b){int t=p[a];p[a]=p[b];p[b]=t;}
    static void orbit(int[] p,int n,long[] singles,long[] pairs,int[] x){
        if(n==K){
            Arrays.fill(x,0);CohortDiscoveryR24.add(p,x);
            singles[p[0]]+=x[0];pairs[p[0]*K+p[1]]+=x[1];
            return;
        }
        for(int i=n;i<K;i++){
            exchange(p,n,i);
            orbit(p,n+1,singles,pairs,x);
            exchange(p,n,i);
        }
    }
    @Test public void exactlyOrthogonalToAllLowerOrderAssignments(){
        long[] one=new long[K],two=new long[CELL];
        orbit(identity(),0,one,two,new int[3]);
        assertArrayEquals(new long[K],one);
        assertArrayEquals(new long[CELL],two);
    }
    static int[] evidence(int[] old,int[] candidate){
        int[] counts=new int[4],fast=new int[3],p=new int[K];
        for(int i=0;i<K;i++)p[old[i]]=candidate[i];
        for(int b=1;b<1024;b++){
            int k=Integer.bitCount(b);if(k>3)continue;
            int u=0,v=0;
            for(int i=0;i<K;i++)if((b&(1<<i))!=0){u|=1<<old[i];v|=1<<candidate[i];}
            if(u==v)counts[k]++;
        }
        CohortDiscoveryR24.add(p,fast);
        assertArrayEquals(new int[]{counts[2]-counts[1],counts[3]-counts[2],1},fast);
        return fast;
    }
    @Test public void eachExchangeMatchesDirectCountingWithLateAndOutOfOrderOutcomes(){
        var rng=new Random(384);
        int[] issued={0,5,3,21,20,95,48},at={1,6,7,23,23,96,113};
        var old=new int[issued.length][];
        int[] m=perm(rng),sets=new int[SETS],a=identity();
        double[] stats=new double[D*D],res=new double[D],x=new double[D*CELL],ref=new double[D*CELL];
        for(int r=0;r<old.length;r++)old[r]=perm(rng);
        for(int h=0;h<H;h++){
            int span=SPANS[h];
            var history=new Bank(span);
            double square=0.;
            for(int r=0;r<old.length;r++){
                image(old[r],sets);
                history.arrive(at[r],issued[r],sets,res,stats);
                double w=StrictMath.pow(.5,(112.-issued[r])/span);
                square+=w*w;
                int[] base=evidence(old[r],m);
                for(int i=0;i<K;i++)for(int j=0;j<K;j++)if(i!=j){
                    var q=m.clone();exchange(q,i,j);
                    var fresh=evidence(old[r],q);
                    for(int k=0;k<2;k++)ref[(2*h+k)*CELL+i*K+m[j]]+=w*(fresh[k]-base[k]);
                }
            }
            assertEquals(square,history.square,1.e-10);
            image(m,sets);
            history.contrasts(sets,m,a,a,x,2*h*CELL);
            for(int i=2*h*CELL;i<2*(h+1)*CELL;i++)ref[i]/=StrictMath.sqrt(1.+square);
        }
        assertArrayEquals(ref,x,1.e-10);
        assertTrue(Arrays.stream(x).anyMatch(v->Math.abs(v)>.01));
    }
    @Test public void semanticallyEquivalentLabelAndSiteChangesMoveTheWholeForecast(){
        var d=ReplayDatasetR27.synthetic(630,6231,null);
        int[][] y=new int[d.size()][K];
        int[] sites=perm(new Random(89)),symbols=perm(new Random(412));
        for(int t=0;t<d.size();t++)for(int i=0;i<K;i++)y[t][sites[i]]=1+symbols[d.draws[t][i]-1];
        var m=d.withDraws(y);
        var n=PolicyAstR27.leaf(OP,0,1);
        var x=new Stream(n,d);var z=new Stream(n,m);
        int visits=0,scope=0;
        for(int t=0;t<d.size();t++){
            var a=x.advance(d.draws,t,true);var b=z.advance(y,t,true);
            assertEquals(a==null,b==null);
            if(a==null)continue;
            BoardOrderR24Test.normalized(x.p);
            for(int i=0;i<K;i++)for(int j=0;j<K;j++)
                assertEquals(x.p[i*K+j],z.p[sites[i]*K+symbols[j]],1.e-10);
            if(t<100||x.chosen<0)continue;
            assertEquals(sites[x.chosen],z.chosen);
            visits++;scope|=1<<x.chosen;
        }
        assertEquals(1023,scope);assertTrue(visits>400);
        assertEquals(D,((BoardCohortR24)x.alignment).learned);
    }
    @Test public void sufficientStatisticsPickUpGroupStructureEvenWhenEverySingletonIsUniform(){
        // Cover a complete transitive group of paired permutations.
        // Every position visits each destination exactly once, while the
        // two members of a pair travel together on every draw.
        var b=new Bank(4096);
        int[] m=identity(),incidence=new int[SETS];
        double[] x=new double[D*CELL],r=new double[D],g=new double[D*D];
        for(int step=0;step<5;step++)for(int flip=0;flip<2;flip++){
            int[] y=new int[K];
            for(int i=0;i<K;i++)y[i]=2*((i/2+step)%5)+((i&1)^flip);
            image(y,incidence);b.arrive(2,1,incidence,r,g);
        }
        for(int i=0;i<CELL;i++)assertEquals(1.,b.flow[i],0.);
        exchange(m,0,2);
        image(m,incidence);
        b.contrasts(incidence,m,identity(),identity(),x,0);
        // Rejoining the split pairs has pure second-order support.
        assertTrue(x[0]>0.);
        assertEquals(x[0],x[2*K+2],1.e-10);
        assertTrue(x[0]>x[1*K+7]);
        assertTrue(Arrays.stream(x,CELL,2*CELL).anyMatch(v->Math.abs(v)>1.e-8));
    }
    @Test public void delayedRevealsUseTheIssuedDesignExactlyOnce(){
        var model=new BoardCohortR24();
        var rng=new Random(601);
        var seq=new ArrayList<BoardMotifR24Test.Draw>();
        for(int i=0;i<83;i++){
            var draw=new BoardMotifR24Test.Draw(rng,i);
            seq.add(draw);
            var q=draw.q;
            double[] p=new double[CELL];
            model.context(q,draw.last);model.score(q,p);
            for(int k=0;k<K;k++)q.masks[k]=top(p,k*K);
            if(i!=77&&i!=81)model.reveal(q,draw.next,i+1);
        }
        var late=seq.get(77);
        double[] design=late.q.cohort.design.clone();
        model.reveal(seq.get(81).q,seq.get(81).next,84);
        var before=model.history[0].target.clone();
        model.reveal(late.q,late.next,84);
        assertEquals(seq.size(),model.updates);
        assertThrows(IllegalStateException.class,()->model.reveal(late.q,late.next,85));
        for(int a=0;a<D;a++){
            double v=0.;for(int i=0;i<K;i++)v+=design[a*CELL+i*K+late.next[i]-1];
            assertEquals(before[a]+StrictMath.pow(.5,.6)*v,model.history[0].target[a],1.e-9);
        }
    }
    @Test public void liveGeneratorRewritesAndBlendsOnlyWholeDomains(){
        var d=ReplayDatasetR27.synthetic(1240,618,null);
        var split=SplitR27.of(d,null);
        var noise=ReplayDatasetR27.synthetic(d.size(),516,null).draws;
        for(int t=0;t<split.trainTo;t++)noise[t]=d.draws[t];
        var family=new IdeaI05PermutationConsistencyR27();
        String frozen=null;
        for(var input:List.of(d,d.withDraws(noise))){
            try(var f=new FeatureCacheR27(input);var c=new EvalContextR27(f,SplitR27.of(input,null),null)){
                var stats=new LinkedHashMap<String,Object>();
                var ctx=CouplingGrowthR24Test.scope(c,0,stats);
                ctx.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
                var rng=new StatsR27.SplitMix(279);
                var p=family.propose(rng,ctx);assertNotNull(p);
                if(frozen!=null){assertEquals(frozen,p.fullJson());continue;}
                frozen=p.fullJson();
                assertEquals(0,p.position);assertTrue(contract(p));
                assertEquals(ABI,p.inputs().get("jointSubsets"));
                assertEquals(p.policyHash(),PolicySpecR27.parse(frozen).policyHash());
                assertTrue(FormulaDescriptionR24.windows(p.ast).contains("120"));
                assertEquals(OP,BoardPreferenceR24.base(p.ast));
                assertFalse(valid(PolicyAstR27.leaf(OP,1,1)));
                ctx.couplings.bind(List.of(p));ctx.board.bind(List.of(p));
                for(String k:List.of(SubsetGrowthR24.KEY,BoardGrowthR24.KEY)){
                    var v=(Map<?,?>)((List<?>)stats.get(k)).get(0);
                    assertEquals(p.policyHash(),v.get("policy"));
                    assertEquals(1023,v.get("positions"));assertEquals("H_TRAIN",v.get("scope"));
                }
                var tr=c.selectTrace(p,1.);
                int acted=0,sites=0;
                for(int t=split.selectFrom;t<split.selectTo;t++){
                    if(tr.skipped[t]||!tr.act[t])continue;
                    int site=tr.at(t);acted++;sites|=1<<(site-1);
                    int y=d.draws[t][site-1]-1;boolean hit=false;
                    for(int i=0;i<3;i++)if(tr.k3[3*t+i]==y)hit=true;
                    assertEquals(hit?1:0,tr.hit[t]);
                }
                assertTrue(acted>0);assertTrue(Integer.bitCount(sites)>1);
                BoardOrderAuditR24.verify(tr);
                var child=CouplingGrowthR24Test.scope(c,1,new LinkedHashMap<>());
                child.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
                var v=family.mutate(p,rng,child);assertNotNull(v);
                assertTrue(member(v.ast));assertNotEquals(p.ast,v.ast);
                assertEquals(List.of(p.policyHash()),v.meta.parents);
                var other=PolicyAstR27.leaf(BoardOrderR24.OP,1,2);
                var blend=BoardBlendR24.join(p.ast,other,true);
                assertTrue(member(blend));assertTrue(valid(blend));
                assertTrue(p.ast.equals(BoardBlendR24.arm(blend,0))||p.ast.equals(BoardBlendR24.arm(blend,1)));
                System.out.println("PROBE R24_GROUP_ALL positions="+sites+" signals="+acted+" generator="+p.ast);
            }
        }
    }
    @Test public void shortOrInsufficientInputDoesNotCreateARandomTarget(){
        var d=ReplayDatasetR27.synthetic(350,18,null);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            assertTrue(c.split.trainSize()<300);
            var stats=new LinkedHashMap<String,Object>();
            var ctx=CouplingGrowthR24Test.scope(c,0,stats);
            ctx.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
            assertNull(new IdeaI05PermutationConsistencyR27().propose(new StatsR27.SplitMix(6027),ctx));
            assertFalse(BirthGateR27.candidateContract(null).ok);
        }
    }
}
