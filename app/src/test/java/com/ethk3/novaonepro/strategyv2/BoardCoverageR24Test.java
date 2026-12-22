package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import java.util.concurrent.CancellationException;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardCoverageR24.*;

public final class BoardCoverageR24Test {
    static short code(int site,int mask){return (short)((site<<11)|mask);}
    static Exposure claims(short... x){return new Exposure(x);}
    @Test public void finiteFieldCovarianceMatchesDirectEnumerationForEveryOverlap(){
        for(int first=1;first<=10;first++)for(int second=1;second<=10;second++){
            for(int mask:new int[]{7,14,28,56}){
                int n=0,h=0;
                for(int x=0;x<10;x++)for(int y=0;y<10;y++)if((x==y)==(first==second)){
                    n++;if(x<3&&((mask>>>y)&1)==1)h++;
                }
                var a=claims(code(first,7));var b=claims(code(second,mask));
                assertEquals((h/(double)n-.09)/.21,a.similarity(b,()->false),1e-14);
            }
        }
        assertThrows(IllegalArgumentException.class,()->claims(code(1,3)));
        assertThrows(IllegalArgumentException.class,()->claims(code(11,7)));
        assertThrows(IllegalArgumentException.class,()->claims(code(2,7|1024)));
        assertThrows(IllegalArgumentException.class,()->claims((short)0,(short)-1));
    }

    @Test public void disjointOrMixtureAndUncommittedAlternatives(){
        short x=code(3,7),y=code(8,28);
        var a=claims(x,(short)-1);var b=claims((short)0,y);
        var ab=claims(x,y);
        assertEquals(0.,a.similarity(b,()->false),0.);
        var basis=new Basis();
        assertTrue(basis.independent(ab,()->false));
        // Did not own a slot. It must not influence the next projection.
        assertEquals(1.,basis.measure(a,()->false),0.);
        basis.commit(a);
        assertEquals(.5,basis.measure(ab,()->false),1e-15);
        assertEquals(1.,basis.measure(b,()->false),0.);basis.commit(b);
        assertEquals(0.,basis.measure(ab,()->false),1e-15);
        assertThrows(IllegalStateException.class,()->basis.commit(ab));
        assertThrows(CancellationException.class,()->basis.measure(ab,()->true));
        assertThrows(IllegalArgumentException.class,()->a.similarity(claims(x),()->false));
    }

    @Test public void naturalSelectionReopensWithTheSameCoverageOnBothTraceFormats(){
        var d=ReplayDatasetR27.synthetic(3000,77824,null);
        var cfg=new EvolutionLoopR27.Config();String checkpoint;List<String> ids;
        var claim=new RuntimeCoordinatorR26.Claim("r27-evolution","unit",11,0);
        try(var f=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(cfg,f,null,()->1L)){
            var a=BoardNominationR24Test.scored(loop,BoardFieldR24Test.contract(TRANSPORT,1,2));
            var b=BoardNominationR24Test.scored(loop,BoardFieldR24Test.contract(RELATION,0,1));
            assertNotNull(a.kept);assertNotNull(b.kept);
            var field=new BoardNominationR24.Decision(loop);
            assertNotNull(field.field);
            try(var frozen=ObserverPublicationStoreR31.freeze(loop,claim,()->false)){
                ids=frozen.allocate(reserve(22),0,0,()->false).ids;
                assertEquals(2,ids.size());
                assertEquals(RuntimeR27.observerId(field.field.hash()),ids.get(0));
                loop.refresh(a);loop.refresh(b);
                assertNotNull(a.trace);assertNotNull(b.trace);
                try(var fresh=ObserverPublicationStoreR31.freeze(loop,claim,()->false)){
                    assertEquals(frozen.rankHash,fresh.rankHash);
                    assertEquals(ids,fresh.allocate(reserve(22),0,0,()->false).ids);
                }
            }
            loop.generation=1;checkpoint=loop.snapshot();
        }
        try(var f=new FeatureCacheR27(d);var loop=EvolutionLoopR27.restore(checkpoint,cfg,f,null,()->1L);
            var reopened=ObserverPublicationStoreR31.freeze(loop,claim,()->false)){
            assertEquals(ids,reopened.allocate(reserve(22),0,0,()->false).ids);
        }
    }
    static Map<String,String> reserve(int n){
        var r=new LinkedHashMap<String,String>();
        for(int i=0;i<n;i++)r.put("locked"+i,"existing"+i);
        return r;
    }
    /** Synthetic H_SELECT decisions staged solely for testing order. */
    private static EvolutionLoopR27.Member tape(EvolutionLoopR27 loop,int id){
        var ctx=loop.context();var s=ctx.split;
        var m=new EvolutionLoopR27.Member();
        m.spec=BoardFieldR24Test.contract(TRANSPORT,id,0);m.tau=1.;
        var r=m.trace=new ReplayEvaluatorR27.Trace(ctx.data.size(),s.trainFrom,s.selectTo,DOMAIN,1.);
        for(int i=0;i<s.selectSize();i++){
            int t=s.selectFrom+i;
            r.skipped[t]=false;r.pHit[t]=.30;r.pActual[t]=.1;
            int slot=i%10;
            boolean move=id==2||id==1&&i==0;
            r.bind(t,1+(slot+(move?1:0))%10);
            if(i>=100)continue;
            r.act[t]=true;r.k3[t*3+1]=1;r.k3[t*3+2]=2;
            r.hit[t]=(byte)(i<43-id?1:0);r.u[t]=r.hit[t]-.30;
        }
        var score=ReplayScoreR27.of(SplitR27.SELECT,r,s.selectFrom,s.selectTo);
        m.stabilityR24=StableSelectionR24.assess(m.spec,r,s.selectFrom,s.selectTo,score,.21);
        m.u=m.stabilityR24.u;
        m.selectActionsR24=ObserverTrajectoryR24.signature(m,ctx);
        loop.population.add(m);return m;
    }
    @Test public void completeBoardLeadsAndUnexplainedRiskPrecedesASingleChangedAction(){
        var d=ReplayDatasetR27.synthetic(3000,122L,null);
        try(var f=new FeatureCacheR27(d);
            var loop=new EvolutionLoopR27(new EvolutionLoopR27.Config(),f,null,()->1L)){
            var split=loop.context().split;
            var aa=tape(loop,0);var bb=tape(loop,1);var cc=tape(loop,2);
            var fixed=StableSelectionR24Test.member(
                    StableSelectionR24Test.tape(d.size(),split.selectTo,54,54,3),split.selectFrom,split.selectTo);
            loop.population.add(fixed);
            assertNotEquals(aa.selectActionsR24,bb.selectActionsR24);
            assertTrue(aa.u>bb.u&&bb.u>cc.u);assertTrue(fixed.u>aa.u);
            String a=RuntimeR27.observerId(aa.hash()),b=RuntimeR27.observerId(bb.hash()),c=RuntimeR27.observerId(cc.hash());
            var claim=new RuntimeCoordinatorR26.Claim("r27-evolution","unit",11,0);
            try(var frozen=ObserverPublicationStoreR31.freeze(loop,claim,()->false)){
                Collections.reverse(loop.population);
                try(var copy=ObserverPublicationStoreR31.freeze(loop,claim,()->false)){
                    assertEquals(frozen.rankHash,copy.rankHash);
                }
                bb.trace.physical[split.selectFrom]=1;
                assertThrows(IllegalStateException.class,()->ObserverPublicationStoreR31.freeze(loop,claim,()->false));
                var seats=frozen.allocate(reserve(19),2,1,()->false);
                assertEquals(List.of(a,c),seats.ids);
                assertEquals(Arrays.asList(ABI,3,2,2,1,0),seats.grouping.get("jointExposureR24"));
                assertEquals(List.of(a,c,b),frozen.allocate(reserve(18),2,1,()->false).ids);
                assertEquals(List.of(a,c,b,RuntimeR27.observerId(fixed.hash())),frozen.allocate(reserve(17),2,1,()->false).ids);
                var guarded=reserve(19);guarded.put("locked0",aa.hash());
                assertEquals(List.of(b,c),frozen.allocate(guarded,2,1,()->false).ids);
                assertTrue(frozen.allocate(guarded,4,1,()->false).ids.isEmpty());
            }
        }
    }
}
