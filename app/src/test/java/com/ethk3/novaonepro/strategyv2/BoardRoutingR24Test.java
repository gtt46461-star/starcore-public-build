package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardRoutingR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardPreferenceR24.code;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.leaf;

public final class BoardRoutingR24Test {
    static final int GENE=code(0,1,4,1);
    static PolicySpecR27 spec(int gene){
        return policy(leaf(BoardPreferenceR24.OP,1,2,gene),
                IdeaFamilyR27.meta("I04","GENERATE",0,9,"ten"));
    }
    @Test public void explicitNewProgramWithoutReinterpretingOldSelectors(){
        assertFalse(BoardPreferenceR24.validGene(GENE|0x01000000));
        assertFalse(BoardPreferenceR24.validGene(GENE|0x00400000));
        var old=spec(GENE);var routed=spec(GENE|MARK);
        assertTrue(member(routed.ast));assertFalse(member(old.ast));
        assertEquals(BoardPreferenceR24.base(routed.ast),BoardPreferenceR24.base(old.ast));
        assertEquals(relation(old.ast,true),relation(routed.ast,true));
        assertNotEquals(relation(old.ast,false),relation(routed.ast,false));
        assertNotEquals(old.policyHash(),routed.policyHash());
        assertFalse(old.inputs().containsKey("positionChoice"));
        assertEquals("PAIRED_ROLE_ROUTING_1",routed.inputs().get("positionChoice"));
        assertEquals(routed.policyHash(),PolicySpecR27.parse(routed.fullJson()).policyHash());
        var pair=BoardBlendR24.contest(routed.ast,leaf(RELATION,1,3));
        assertTrue(BoardBlendR24.legal(pair));assertTrue(member(pair));
        var peer=BoardFieldR24Test.contract(TRANSPORT,0,0);
        var ablation=new LineageProgramsR24(new LineageProgramsR24.Program(routed,1),List.of(),
                new LineageProgramsR24.Program(peer,1),null,null);
        var id=ablation.roles.get("REMOVE_ROLE_CONTEST");
        assertEquals(old.policyHash(),ablation.unique.get(id).spec.policyHash());
        assertEquals(underlying(old.ast),ablation.unique.get(ablation.roles.get("REMOVE_READOUT")).spec.ast);
    }

    /** Controlled moving roles. Reassign all ten rows, never index the
     * learner by the site. Use a true permutation for every arrival. */
    static final class Example {
        final Ticket q=new Ticket();
        final double[] rank=new double[10],f=new double[60],v=new double[100];
        final int[] y=new int[K];
        int goal,base;
        Example(int t,int direction,int shift){
            q.issued=t;int j=(7*t+shift)%K;
            // Each set is 1,2,3. A result is informative only because
            // different positions hold different members of the permutation.
            for(int i=0;i<K;i++){
                int role=(i+j)%K;
                q.masks[i]=7;q.mass[i]=.30;
                f[30+i]=Math.sin(role);f[40+i]=role-4.5;f[50+i]=role-4.5;
                v[40+i]=role-3.;
                rank[i]=role==5?.3:.29;
                if(role==5)base=i;
                if(role==(direction==1?9:0))goal=i;
                y[i]=1+Math.floorMod((direction==1?9-role:role),10);
            }
        }
        int run(Learner l){
            l.predict(q,v,f,rank);return best(rank);
        }
    }
    @Test public void switchingWithNoFixedSiteLearnsAfterTheLabelAndCanRecover(){
        var m=new Learner();
        int first=0,second=0,places=0;
        for(int t=0;t<450;t++){
            var ex=new Example(t,t<225?1:-1,0);
            int chosen=ex.run(m);
            assertTrue(chosen>=0);
            if(t<24)assertEquals(ex.base,chosen);
            if(t>=150&&t<225||t>=375){
                if(ex.y[chosen]<=3){if(t<225)first++;else second++;}
                places|=1<<chosen;
            }
            assertEquals(t,m.settled);
            assertEquals(ex.base,ex.q.ballot.pick[ANCHOR]);
            assertEquals(chosen,ex.q.ballot.actual);
            m.settle(ex.q,ex.y,t+1);
            assertEquals(1.,Arrays.stream(m.weight).sum(),1e-10);
        }
        System.out.println("PROBE role switching "+first+"/75 then "+second+"/75 sites="+Integer.bitCount(places));
        assertTrue(first>65&&second>65);assertEquals(1023,places);
    }
    @Test public void tiedRowsShareEvidenceAndLateBallotsKeepOriginalSelections(){
        var m=new Learner();
        var tie=new Example(5,1,0);Arrays.fill(tie.f,0.);
        tie.run(m);
        int k=tie.q.ballot.keys[0];
        for(int j=1;j<K;j++)assertEquals(k,tie.q.ballot.keys[j]);
        assertThrows(IllegalArgumentException.class,()->m.settle(tie.q,tie.y,5));
        int[] sealed=tie.q.ballot.pick.clone();int[] roles=tie.q.ballot.keys.clone();
        var fast=new Example(6,-1,1);fast.run(m);
        m.settle(fast.q,fast.y,7);
        var a=m.h[0];a.age(13);
        double before=a.n[k]*a.clock;
        m.settle(tie.q,tie.y,13);
        assertEquals(Math.pow(a.decay,7),a.n[k]*a.clock-before,1.e-10);
        assertArrayEquals(sealed,tie.q.ballot.pick);assertArrayEquals(roles,tie.q.ballot.keys);
        assertEquals(2,m.settled);
    }
    @Test public void simultaneousRelabellingMovesEveryElectedPositionAndDoesNotChangeCredit(){
        var a=new Learner();var b=new Learner();
        for(int t=0;t<140;t++){
            var x=new Example(t,1,0);var y=new Example(t,1,4);
            int sx=x.run(a),sy=y.run(b);
            assertEquals(sx,(sy+4)%10);
            a.settle(x.q,x.y,t+1);b.settle(y.q,y.y,t+1);
            assertArrayEquals(a.weight,b.weight,1e-10);
        }
    }
    @Test public void neverChangesTheTenProbabilityRowsOrRetrofitsHitsToTheNineAlternates(){
        var d=BoardFieldR24Test.moving(1300,700,2,7,4);
        var a=spec(GENE);var b=spec(GENE|MARK);
        var old=new Stream(a.ast,d);var routed=new Stream(b.ast,d);
        int different=0,n=0;
        for(int t=0;t<d.size();t++){
            var q=old.advance(d.draws,t,true);var r=routed.advance(d.draws,t,true);
            assertEquals(q==null,r==null);
            if(q==null)continue;
            assertArrayEquals(q.masks,r.masks);
            assertArrayEquals(old.p,routed.p,0.);assertArrayEquals(q.mass,r.mass,0.);
            assertEquals(old.chosen,r.ballot.pick[ANCHOR]);
            if(old.chosen!=routed.chosen)different++;
            if(routed.chosen>=0){
                int site=routed.chosen;
                assertTrue(routed.rank[site]<=r.mass[site]+1.e-12);
                for(double z:routed.rank)assertTrue(z>=-2.);
            }
            n++;
        }
        assertTrue(n>500);assertEquals(different,routed.preference.route.replaced);
        System.out.println("PROBE different calibrated picks="+different+"/"+n);
    }

    @Test public void heldOutImpactIsBoundToTheSameDatesAndStoredInTheGenerationReceipt(){
        var d=BoardFieldR24Test.moving(1500,900,2,7,4);
        var p=spec(GENE|MARK);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var a=c.selectTrace(spec(GENE),1.);
            var r=c.selectTrace(p,1.);
            assertNull(a.routing);assertNotNull(r.routing);
            var q=r.routing;
            assertEquals(c.split.selectFrom,r.auditFrom);
            assertTrue(r.auditFrom>r.from);
            int[] counters=new int[6];
            for(int i=r.from;i<r.to;i++){
                assertEquals(a.skipped[i],r.skipped[i]);if(r.skipped[i])continue;
                if(i<c.split.selectFrom)continue;
                counters[0]++;if(a.at(i)!=r.at(i))counters[1]++;
                if(!r.act[i])continue;
                counters[2]++;
                if(a.at(i)==r.at(i))continue;
                counters[3]++;
                if(a.hit[i]==0&&r.hit[i]==1)counters[4]++;
                if(a.hit[i]==1&&r.hit[i]==0)counters[5]++;
            }
            assertTrue(counters[0]>0&&counters[0]<=c.split.selectSize());
            assertArrayEquals(counters,new int[]{q.eligible,q.changed,q.signals,q.redirected,q.saved,q.lost});
            var pool=new ArrayList<SuccessiveHalvingR27.Candidate>();
            pool.add(new SuccessiveHalvingR27.Candidate(p,r,1.));
            var selected=SuccessiveHalvingR27.run(pool,c.split,d);
            var stats=new LinkedHashMap<String,Object>();
            BoardProcessNoteR24.record(stats,1,d.datasetHash,selected);
            stats.put("generation",1L);stats.put("datasetHash",d.datasetHash);
            ResearchSheetR24.seal(stats);
            String msg=DiscoverySummaryR24.describe(1,d.datasetHash,JsonR27.write(stats));
            assertTrue(msg,msg.contains("动态选位 · 历史送筛 1 条"));
            assertTrue(msg.contains("挽回 "+q.saved+" 次 · 丢失 "+q.lost));
            var raw=(Map<?,?>)stats.get(BoardProcessNoteR24.KEY);
            var list=(List<?>)raw.get("siteContest");
            String json=JsonR27.write(stats),before=JsonR27.write(list);
            String bad=json.replace(before,"[1,0,15,3,7,1,1,1]");
            assertNotEquals(json,bad);
            assertThrows(RuntimeException.class,()->DiscoverySummaryR24.describe(1,d.datasetHash,bad));
        }
    }
    @Test public void rankPredictiveKernelIsNormalizedAndMirrorsBothExtremes(){
        for(int i=0;i<K;i++){
            double z=0.;
            for(int j=0;j<K;j++){
                assertTrue(KERNEL[i*K+j]>0.);
                z+=KERNEL[i*K+j];
                assertEquals(KERNEL[i*K+j],KERNEL[(9-i)*K+9-j],1.e-12);
            }
            assertEquals(1.,z,1.e-12);
        }
        assertEquals(10./19,KERNEL[0],1.e-12);
    }
}
