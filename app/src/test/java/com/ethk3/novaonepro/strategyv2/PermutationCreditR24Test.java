package com.ethk3.novaonepro.strategyv2;

import static org.junit.Assert.*;
import java.util.*;
import org.junit.Test;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.K;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardMatchedR24.*;

public final class PermutationCreditR24Test {
    static final int[] ORDER={1,2,3,4,5,6,7,8,9,10};
    static Ticket ticket(int scope){
        Ticket q=new Ticket();
        Arrays.fill(q.masks,7);
        q.signal=new BoardSignalR24.Stamp();
        q.signal.eligible=scope;q.signal.reference=scope!=0;
        return q;
    }
    static int hits(Ticket q,int[] y){
        int r=0;
        for(int j=0;j<K;j++)if((q.masks[j]&(1<<(y[j]-1)))!=0)r|=1<<j;
        return r;
    }
    @Test public void aForcedWinOrLossDoesNotSupportAMove(){
        var c=new PermutationCreditR24();
        var q=ticket(1023);
        q.masks[9]=11;
        for(int j=0;j<q.signal.logits.length;j++)q.signal.logits[j]=((j*7)%13)/7.;
        for(int last:new int[]{3,4}){
            int[] y=ORDER.clone();
            y[last-1]=10;y[9]=last;
            int mask=hits(q,y);
            // Among the first nine there are 2 hits if #10 has 3 and 3 if it has 4.
            // The total determines the result at #10 exactly in both cases.
            assertEquals(last==3?2:4,Integer.bitCount(mask));
            c.reveal(q,y,mask);
            assertEquals(120,c.full.groups);assertTrue(c.full.informative>0);
            assertTrue(c.full.informative<c.full.groups);
            for(int h=0;h<BoardSignalR24.H;h++)assertEquals(0.,c.full.gradient[h*K+9],0.);
            assertArrayEquals(c.full.gradient,c.eligible.gradient,0.);
        }
    }
    @Test public void marginalOddsUseLegalMultiplicityForOneOrTwoHits(){
        var c=new PermutationCreditR24();
        for(int direction:new int[]{1,-1}){
            var q=ticket(7);
            // With exactly one hit, 3 of the 4 corresponding permutations
            // hit site 1 and 1 permutation hits site 2. Site 3 cannot hit.
            int[] claims=direction>0?new int[]{11,25,56}:new int[]{28,14,7};
            System.arraycopy(claims,0,q.masks,0,3);
            q.signal.logits[1]=direction*StrictMath.log(3.);
            c.reveal(q,ORDER,hits(q,ORDER));
            assertEquals(1,c.eligible.groups);assertEquals(1,c.eligible.informative);
            assertEquals(StrictMath.log(4./6.),c.eligible.gain[0],1e-13);
            assertEquals(direction*.5,c.eligible.gradient[0],1e-13);
            assertEquals(-direction*.5,c.eligible.gradient[1],1e-13);
            assertEquals(0.,c.eligible.gradient[2],0.);
            assertEquals(.25*direction,c.eligible.gradient[K],1e-13);
        }
    }
    @Test public void onlyFeasibleExchangesAmongQualifiedRowsImproveExchangeSupport(){
        var c=new PermutationCreditR24();
        var q=ticket(9);
        c.reveal(q,ORDER,7);
        assertEquals(1,c.eligible.groups);assertEquals(1,c.eligible.informative);
        assertEquals(.5,c.eligible.gradient[0],0.);assertEquals(-.5,c.eligible.gradient[3],0.);
        q.masks[3]=14;
        c.reveal(q,ORDER,15);
        assertEquals(1,c.eligible.groups);assertEquals(0,c.eligible.informative);
        q.masks[3]=112;
        c.reveal(q,ORDER,7);
        assertEquals(0,c.eligible.informative);
        assertArrayEquals(new double[BoardSignalR24.H*K],c.eligible.gradient,0.);
        q.signal.eligible=1;
        c.reveal(q,ORDER,7);
        assertTrue(c.full.informative>0);assertEquals(0,c.eligible.groups);
        assertThrows(IllegalArgumentException.class,()->c.reveal(q,ORDER,5));
        assertThrows(IllegalArgumentException.class,()->c.reveal(q,new int[K],7));
        int[] duplicate=ORDER.clone();duplicate[9]=9;
        assertThrows(IllegalArgumentException.class,()->c.reveal(q,duplicate,7));
        q.signal.reference=false;
        assertThrows(IllegalArgumentException.class,()->c.reveal(q,ORDER,7));
        q.signal.eligible=0;q.signal.logits[1]=Double.NaN;
        assertThrows(IllegalArgumentException.class,()->c.reveal(q,ORDER,7));
    }
    static int rotate(int n,int b){return ((n<<b)|(n>>>(K-b)))&1023;}
    @Test public void analyticUpdatesMatchScoreDerivativesAndCommuteWithRelabeling(){
        var c=new PermutationCreditR24();
        var q=ticket(859);var r=ticket(rotate(859,3));
        var y=new int[K];
        for(int i=0;i<K;i++){
            q.masks[i]=rotate(i%2==0?7:273,(i*i+2)%K);
            r.masks[(i+3)%K]=rotate(q.masks[i],7);
            y[(i+3)%K]=(i+7)%K+1;
            for(int h=0;h<BoardSignalR24.H;h++)
                r.signal.logits[h*K+(i+3)%K]=q.signal.logits[h*K+i]=((i+2)*(h+3)%7-2)*.48;
        }
        for(boolean all:new boolean[]{true,false}){
            var s=all?c.full:c.eligible;
            c.reveal(q,ORDER,hits(q,ORDER));
            var gradients=s.gradient.clone();var scores=s.gain.clone();
            int count=s.informative;
            assertTrue(count>0);
            c.reveal(r,y,hits(r,y));assertEquals(count,s.informative);
            assertArrayEquals(scores,s.gain,1e-13);
            // reveal reuses the scratch Score for the next opening.
            var relabeled=s.gradient.clone();
            for(int j=0;j<gradients.length;j++){
                int h=j/K;
                assertEquals(gradients[j],relabeled[h*K+(j+3)%K],1e-13);
                double z=q.signal.logits[j],step=1e-5;
                q.signal.logits[j]=z+step;c.reveal(q,ORDER,hits(q,ORDER));double a=s.gain[h];
                q.signal.logits[j]=z-step;c.reveal(q,ORDER,hits(q,ORDER));double b=s.gain[h];
                q.signal.logits[j]=z;assertEquals(gradients[j],(a-b)/(2*step),1e-9);
            }
        }
    }
    static PolicySpecR27 child(PolicySpecR27 parent){
        return BoardProgramR24.policy(offer(parent,true,true),
                IdeaFamilyR27.meta("I10","REPAIR",parent.meta.generation+1,91,
                "feasible exchange",parent.policyHash()));
    }
    @Test public void executableDistinctFromItsOlderIncumbentsAndIdempotentOnRead(){
        for(var p:List.of(BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0),
                BoardFieldR24Test.contract(BoardNeuralR24.OP,0,1),
                BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE),
                BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE|BoardRoutingR24.MARK))){
            var s=child(p);var old=SiteContrastR24Test.child(p);
            assertTrue(PermutationCreditR24.root(s.ast));
            assertFalse(PermutationCreditR24.root(old.ast));
            assertNotEquals(s.policyHash(),old.policyHash());
            assertEquals(p.ast,restore(s.ast));
            assertEquals(PermutationCreditR24.ABI,s.inputs().get(PermutationCreditR24.KEY));
            assertNull(old.inputs().get(PermutationCreditR24.KEY));
            assertEquals(s.policyHash(),PolicySpecR27.parse(s.fullJson()).policyHash());
            assertTrue(BoardPreferenceR24.formula(s.ast.ints[2]).contains("合法分配"));
            assertEquals(PermutationCreditR24.WORK*80L,CreationBudgetR31.costUnits(s,80)-CreationBudgetR31.costUnits(old,80));
            for(int flag=PermutationCreditR24.FLAG;flag!=0;flag&=flag-1)
                assertFalse(BoardPreferenceR24.validGene(s.ast.ints[2]^Integer.lowestOneBit(flag)));
            assertThrows(IllegalArgumentException.class,()->offer(p,false,true));
        }
    }
    @Test public void nonconsecutiveFeedMaintainsExactlyTheSamePreDrawCalendarAfterRestarts(){
        var d=CausalRowsR24Test.dataset(1431,328,694,1431).withDraws(ReplayDatasetR27.synthetic(1431,48087,null).draws);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            for(var p:List.of(BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,1),
                    BoardRoutingR24Test.spec(BoardRoutingR24Test.GENE|BoardRoutingR24.MARK))){
                var s=child(p);
                var a=ReplayEvaluatorR27.run(p,f,d.draws,1.,0,c.split.selectTo);
                var b=ReplayEvaluatorR27.run(s,f,d.draws,1.,0,c.split.selectTo);
                assertArrayEquals(a.skipped,b.skipped);assertArrayEquals(a.act,b.act);
                var protocol=PairedReplayRunnerR30R1.Protocol.RETRAIN_REMOVED;
                var pair=BoardPairR24Test.pair(s,c,protocol);
                while(!pair.complete()){
                    pair.advance(c,213);
                    pair=PairedReplayRunnerR30R1.restore(pair.snapshot(),c);
                }
                int n=0;
                for(int i=c.split.selectFrom;i<c.split.selectTo;i++){
                    int v=Integer.parseInt(pair.boardProof.substring(4*i,4*i+4),16);
                    if(b.skipped[i]){assertEquals(0,v);continue;}
                    assertEquals(b.at(i),(v>>>10)&15);
                    assertEquals(b.act[i],(v&BoardPairR24.TAKE)!=0);
                    int mask=0;
                    for(int h=0;h<3;h++)mask|=1<<b.k3[3*i+h];
                    assertEquals(mask,v&1023);
                    if(b.act[i])n++;
                }
                assertTrue(n>4);
            }
        }
    }
    @Test public void allTenSitesCanReplaceTheIncumbentUntilTheRegimeBreaks(){
        var g=new BoardMatchedR24(true,true);
        int switches=0,positions=0,held=0;
        for(int t=0;t<650;t++){
            int goal=t%K,anchor=(goal+5)%K;
            var q=new BoardFieldR24.Ticket();
            double[] p=new double[K*K],rank=new double[K];
            q.issued=t;
            Arrays.fill(rank,.1);rank[anchor]=.15;
            for(int i=0;i<K;i++){
                q.masks[i]=7;
                double m=q.mass[i]=.32+(t%13)*.01+(i==goal?.1:0.);
                for(int j=0;j<K;j++)p[i*K+j]=j<3?m/3.:(1.-m)/7.;
            }
            g.predict(q,p,rank,10000+t);
            var s=q.signal;
            int site=BoardFieldR24.best(rank);
            assertEquals(site,s.chosen);
            assertEquals(anchor,s.anchor);
            assertEquals(s.reference,s.submitted);
            if(site!=anchor){
                assertTrue(s.reference);
                assertTrue((s.eligible&(1<<site))!=0);
                if(t>=96&&t<420)assertEquals(goal,site);
                if(t<420){switches++;positions|=1<<site;}
            }
            if(t>=500&&s.submitted&&site==anchor)held++;
            int[] y=new int[K];
            for(int i=0;i<K;i++)y[(i+(t<420?goal:anchor))%K]=i+1;
            assertTrue(ReplayDatasetR27.legal(y));
            g.settle(q,y,t+1);
        }
        System.out.println("PROBE LEGAL_EXCHANGE positions="+positions+" switches="+switches+" heldOnReversal="+held);
        assertEquals(1023,positions);assertTrue(switches>30);assertTrue(held>20);
    }

    @Test public void onlyPersistentOverlapAtDifferentSitesSelectsTheNewLikelihood(){
        var d=BoardFieldR24Test.moving(1880,440,7,8,4);
        try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
            var a=BoardParentsR24Test.path(c,BoardProgramR24.TRANSPORT,1,1);
            var b=BoardParentsR24Test.path(c,BoardProgramR24.POOL,2,2);
            var z=BoardParentsR24Test.path(c,BoardProgramR24.RELATION,3,0);
            int n=c.split.trainFrom,end=c.split.trainTo;
            var list=List.of(a,b,z);
            int[] raw=BoardParentsR24.crossings(a,list,n,end);
            assertTrue(raw[1]>0&&raw[3]>0);
            assertArrayEquals(raw,BoardParentsR24.crossings(a,List.of(z,a,z,b),n,end));
            var separate=BoardParentsR24.crossings(a,List.of(b,a),n,end);
            assertTrue(separate[0]>0&&separate[2]>0);
            assertEquals(0,separate[1]+separate[3]);
            var stats=new LinkedHashMap<String,Object>();
            var growth=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,stats);
            var study=new BoardParentsR24(growth,list);
            assertSame(a.spec,study.repair);assertTrue(study.permutationStudy);
            study.propose("I10",new StatsR27.SplitMix(31));
            var trial=(Map<?,?>)((List<?>)stats.get(BoardGrowthR24.KEY)).get(0);
            var proof=(Map<?,?>)trial.get(BoardActionPairR24.KEY);
            String key=PermutationCreditR24.KEY;
            assertEquals(PermutationCreditR24.ABI,trial.get(key));
            assertEquals(PermutationCreditR24.ABI,proof.get(key));
            assertEquals(child(a.spec).policyHash(),proof.get("derived"));
            var summary=new LinkedHashMap<String,Object>();
            BoardActionPairR24.publish(summary,List.of(trial));
            var text=new StringBuilder();BoardActionPairR24.append(text,summary);
            assertTrue(text.toString().contains("号码唯一分配"));
            BoardParentsR24.append(text,stats,1,d.datasetHash);
            assertTrue(text.toString().contains("不同位置同日出号且重码"));
            var missing=new LinkedHashMap<Object,Object>(proof);missing.remove(key);
            var tamper=new LinkedHashMap<Object,Object>(trial);tamper.put(BoardActionPairR24.KEY,missing);
            assertThrows(RuntimeException.class,()->BoardActionPairR24.publish(summary,List.of(tamper)));
            study.entry.put("I10Overlap",List.of(a.hash(),2,2,0,0,PermutationCreditR24.ABI));
            assertThrows(RuntimeException.class,()->BoardParentsR24.append(text,stats,1,d.datasetHash));
            summary.put(key,List.of(PermutationCreditR24.ABI,2,0,0,0,0));
            assertThrows(RuntimeException.class,()->BoardActionPairR24.append(text,summary));
        }
    }
}
