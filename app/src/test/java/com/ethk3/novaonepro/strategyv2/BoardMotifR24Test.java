package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardMotifR24.*;

/** Causal construction checks. Generated permutations here are controls only. */
public class BoardMotifR24Test {
    static int[] perm(Random rng){
        int[] v={0,1,2,3,4,5,6,7,8,9};
        for(int k=9;k>0;k--){int j=rng.nextInt(k+1);int a=v[k];v[k]=v[j];v[j]=a;}
        return v;
    }
    static final class Draw {
        final int[] last=new int[K],next=new int[K];
        final Ticket q=new Ticket();
        Draw(Random rng,int time){
            q.issued=time;
            int[] a=perm(rng),b=perm(rng),c=perm(rng);
            for(int i=0;i<K;i++){
                last[i]=1+c[i];
                q.row[i]=a[i];q.column[c[i]]=b[i];
                next[i]=1+c[b[a[i]]];
            }
        }
        void predict(BoardMotifR24 model){
            var p=new double[CELL];model.context(q,last);model.score(q,p);
            BoardOrderR24Test.normalized(p);
            for(int j=0;j<K;j++)q.masks[j]=top(p,j*K);
        }
    }
    static boolean contains(Stamp s,int g,int j){
        if(g==0)return false;
        for(int k=j;k<s.keys.length;k+=CELL)if(s.keys[k]==g)return true;
        return false;
    }
    static double[] centered(Stamp s,int g){
        var x=new double[CELL];
        for(int j=0;j<CELL;j++)if(contains(s,g,j)){
            x[j]+=1;
            for(int i=0;i<K;i++){x[j/K*K+i]-=1./K;x[i*K+j%K]-=1./K;}
            for(int i=0;i<CELL;i++)x[i]+=1./CELL;
        }
        return x;
    }
    @Test public void orthogonalRefinementHasNoPairSignalAlreadyExplainedByParent(){
        var m=new BoardMotifR24();var d=new Draw(new Random(97),39);d.predict(m);
        var s=d.q.motif;int checked=0,nulls=0;
        m.scoreResidual(s,d.q.order.forecast,d.next);
        for(int r=0;r<s.count;r++){
            int g=s.active[r];var a=centered(s,g);var b=centered(s,PARENT[g]);
            double cross=0.,info=0.,gradient=0.;
            for(int i=0;i<CELL;i++){
                double value=a[i]-s.projection[g]*b[i];
                info+=value*value/(K-1);cross+=value*b[i];
                gradient+=value*((d.next[i/K]==1+i%K?1.:0.)-d.q.order.forecast[i]);
            }
            assertEquals(0.,cross,1.e-10);
            assertEquals(info,s.info[g],1.e-10);
            assertEquals(gradient,m.update[g],1.e-10);
            if(PARENT[g]>0&&info>1.e-10)checked++;
            if(info<1.e-10)nulls++;
        }
        assertTrue(checked>5);assertTrue(nulls>0);
    }
    @Test public void changesOfNamesDoNotMatterButStructuralCrossingsAreLearnable(){
        var rng=new Random(489);var model=new BoardMotifR24();
        double early=0.,late=0.;
        for(int t=0;t<240;t++){
            var d=new Draw(rng,t);d.predict(model);
            var p=d.q.order.forecast;
            double value=0.;
            for(int i=0;i<K;i++)value+=p[i*K+d.next[i]-1]/K;
            if(t<12)early+=value/12;
            if(t>=228)late+=value/12;
            if(t==170){
                var r=new Ticket();r.issued=t;
                int[] previous=new int[K],site=perm(rng),number=perm(rng);
                for(int i=0;i<K;i++){
                    previous[site[i]]=1+number[d.last[i]-1];
                    r.row[site[i]]=site[d.q.row[i]];
                    r.column[number[i]]=site[d.q.column[i]];
                }
                model.context(r,previous);model.score(r,new double[CELL]);
                for(int i=0;i<K;i++)for(int j=0;j<K;j++)
                    assertEquals(p[i*K+j],r.order.forecast[site[i]*K+number[j]],1.e-9);
            }
            model.reveal(d.q,d.next,t+1);
        }
        System.out.println("CONTROLLED_PATH_MAP meanProbabilityFirst="+early+" last="+late);
        assertTrue(late>early+.05);assertTrue(model.learned>30);
        assertEquals(240,model.updates);
        assertEquals(1.,Arrays.stream(model.weight).sum(),1.e-12);
    }
    @Test public void lateSettlementsDoNotRecodeOldEdgesOrUpdateAnyModelTwice(){
        var rng=new Random(7);var m=new BoardMotifR24();
        var first=new Draw(rng,0);first.predict(m);
        var s=first.q.motif;short[] keys=s.keys.clone();
        var next=new Draw(rng,1);next.predict(m);
        assertThrows(IllegalStateException.class,()->m.reveal(next.q,next.next,1));
        assertEquals(0,m.updates);m.reveal(next.q,next.next,2);
        assertArrayEquals(keys,s.keys);assertEquals(1,m.updates);
        var other=new Draw(rng,4);other.predict(m);
        assertThrows(IllegalStateException.class,()->other.predict(m));
        m.reveal(first.q,first.next,5);
        assertEquals(2,m.updates);assertArrayEquals(keys,s.keys);
        assertThrows(IllegalStateException.class,()->m.reveal(first.q,first.next,6));
        assertEquals(2,m.updates);
    }
    @Test public void differentTransportsAreRequiredAndTheOldSeedKeepsItsOwnSlot(){
        assertFalse(IdeaI12LegacyAssetR27.jointSlot(0,1,true));
        assertTrue(IdeaI12LegacyAssetR27.jointSlot(0,1,false));
        assertTrue(IdeaI12LegacyAssetR27.jointSlot(1,2,true));
        assertFalse(IdeaI12LegacyAssetR27.jointSlot(1,1,false));
        assertFalse(valid(PolicyAstR27.leaf(OP,0,3)));
        assertFalse(valid(PolicyAstR27.leaf(OP,3,3)));
        assertTrue(valid(PolicyAstR27.leaf(OP,3,6)));
        assertEquals(CODE,BoardPreferenceR24.index(OP));
        assertTrue(BoardPreferenceR24.validGene(BoardPreferenceR24.code(CODE,1,2,0)));
    }
    @Test public void membershipMutationAndSelectionAreCausalAcrossTheEntireBoard(){
        var d=ReplayDatasetR27.synthetic(1200,38459,null);var sp=SplitR27.of(d,null);
        int[][] changed=d.draws.clone();
        for(int t=sp.trainTo;t<d.size();t++)changed[t]=d.draws[t-3].clone();
        String identity=null;
        for(var data:List.of(d,d.withDraws(changed))){
            try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
                var stats=new LinkedHashMap<String,Object>();var rng=new StatsR27.SplitMix(99);
                var g=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),0,stats);
                var p=g.create(rng,null,null,OP);assertNotNull(p);
                if(identity!=null){assertEquals(identity,p.fullJson());continue;}
                identity=p.fullJson();
                assertTrue(contract(p));assertEquals(0,p.position);assertEquals(0,p.ast.modelPositions);
                assertEquals("I12",p.meta.idea);assertEquals(1023L,p.inputs().get("positions"));
                assertEquals(ABI,p.inputs().get("jointMotif"));assertFalse(p.inputs().containsKey("jointAtomNet"));
                assertEquals(p.policyHash(),PolicySpecR27.parse(identity).policyHash());
                var tr=c.selectTrace(p,1.);var seats=new HashSet<Integer>();BoardOrderAuditR24.verify(tr);
                for(int t=sp.selectFrom;t<sp.selectTo;t++)if(!tr.skipped[t]){
                    int pos=tr.at(t);assertTrue(pos>=1&&pos<=10);seats.add(pos);
                    boolean hit=false;
                    for(int j=0;j<3;j++)hit|=tr.k3[t*3+j]+1==data.draws[t][pos-1];
                    assertEquals(hit?1:0,tr.hit[t]);
                }
                assertEquals(10,seats.size());
                g.bind(List.of(p));
                var r=SuccessiveHalvingR27.run(List.of(new SuccessiveHalvingR27.Candidate(p,tr,1.)),sp,d);
                BoardProcessNoteR24.record(stats,0,d.datasetHash,r);
                var msg=new StringBuilder();BoardProcessNoteR24.append(msg,stats,0,d.datasetHash);
                assertTrue(msg.toString(),msg.toString().contains("双路径交汇校正"));
                var next=CouplingGrowthR24Test.scope(c,1,new LinkedHashMap<>());
                next.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
                var child=new IdeaI12LegacyAssetR27().mutate(p,rng,next);
                assertNotNull(child);assertEquals(List.of(p.policyHash()),child.meta.parents);
                assertTrue(member(child.ast));assertNotEquals(p.ast,child.ast);
                var fusion=BoardBlendR24.contest(p.ast,PolicyAstR27.leaf(TRANSPORT,0,0));
                assertTrue(valid(fusion));assertTrue(member(fusion));assertEquals(0,fusion.modelPositions);
                assertTrue(PolicyAstR27.parse(fusion.toString()).equals(fusion));
                var stream=new Stream(p.ast,d);
                for(int t=0;t<sp.trainTo;t++)stream.advance(d.draws,t,true);
                for(int t=sp.trainTo;t<sp.selectTo;t++)stream.advance(d.draws,t,false);
                stream.reset();
            }
        }
    }
}
