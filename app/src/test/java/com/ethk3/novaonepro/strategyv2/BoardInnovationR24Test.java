package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardInnovationR24.*;

/** Mechanism tests. All rows in this fixture are controlled inputs. */
public class BoardInnovationR24Test {
    static final int[] Y={8,6,1,5,3,4,9,10,7,2};
    static Ticket issue(BoardInnovationR24 model,int when){
        Ticket q=new Ticket();q.issued=when;
        for(int j=0;j<K;j++){
            q.row[j]=(j*7+3)%K;q.column[j]=(j*3+8)%K;
        }
        double[] p=new double[CELL];
        model.score(q,p);BoardOrderR24Test.normalized(p);
        for(int i=0;i<K;i++){
            q.masks[i]=top(p,i*K);
            q.mass[i]=mass(p,i*K,q.masks[i]);
        }
        return q;
    }
    static double likelihood(BoardInnovationR24 m){
        issue(m,22);
        double ll=-StrictMath.log(m.z.solve(m.potential,new double[CELL]));
        for(int i=0;i<K;i++)ll+=StrictMath.log(m.potential[i*K+Y[i]-1]);
        return ll;
    }
    static double slope(BoardInnovationR24 m,double[] v,int at){
        double prior=v[at],d=1.e-5;
        v[at]=prior+d;double a=likelihood(m);
        v[at]=prior-d;double b=likelihood(m);
        v[at]=prior;
        return (a-b)/(2.*d);
    }
    @Test public void bothSidesAndHorizonGateUseTheWholeAssignmentGradient(){
        var s=new Random(281);
        var m=new BoardInnovationR24();
        for(var v:List.of(m.state,m.left,m.right,m.gate))
            for(int i=0;i<v.length;i++)v[i]=s.nextDouble()-.5;
        var a=m.left.clone();var b=m.right.clone();var c=m.gate.clone();
        double[][] expected=new double[H][3];
        for(int h=0;h<H;h++){
            int k=h*CELL+h*11+6;
            expected[h][0]=slope(m,m.left,k);
            expected[h][1]=slope(m,m.right,k);
            expected[h][2]=slope(m,m.gate,h);
        }
        var q=issue(m,22);
        m.reveal(q,Y,23);
        for(int h=0;h<H;h++){
            int k=h*CELL+h*11+6;
            double d=retain(h,1),adjust=StrictMath.sqrt(1.+m.norm[h]);
            assertEquals(expected[h][0],(m.left[k]-d*a[k])*adjust,1.e-8);
            assertEquals(expected[h][1],(m.right[k]-d*b[k])*adjust,1.e-8);
            assertEquals(expected[h][2],(m.gate[h]-d*c[h])*StrictMath.sqrt(1.+m.gateNorm[h]),1.e-8);
        }
    }
    @Test public void lateReleaseUsesIssuedCoordinatesAndCannotLearnTwice(){
        var m=new BoardInnovationR24();
        m.reveal(issue(m,1),Y,2);
        var first=issue(m,2);
        var saved=first.innovation.x.clone();
        var next=issue(m,3);
        assertThrows(IllegalStateException.class,()->m.reveal(next,Y,3));
        assertThrows(IllegalStateException.class,()->m.score(first,new double[CELL]));
        m.reveal(next,Y,4);
        assertArrayEquals(saved,first.innovation.x,0.);
        var before=m.state.clone();
        m.reveal(first,Y,8);
        assertEquals(3,m.updates);
        assertThrows(IllegalStateException.class,()->m.reveal(first,Y,9));
        assertThrows(IllegalStateException.class,()->issue(m,7));
        for(int h=0;h<H;h++)for(int i=0;i<K;i++)for(int j=0;j<K;j++){
            int k=h*CELL+first.row[i]*K+first.column[j];
            double residue=(Y[i]==j+1?1:0)-first.order.forecast[i*K+j];
            assertEquals(before[k]*retain(h,4)+residue*retain(h,5),m.state[k],1.e-12);
        }
        assertTrue(m.learned>0);
        assertEquals(1.,Arrays.stream(m.share).sum(),1.e-12);
    }
    @Test public void knownDirectedDependenciesGiveDifferentNumbersBeforeAndAfterFeedback(){
        var d=BoardFieldR24Test.moving(842,400,7,2,0);
        var p=policy(PolicyAstR27.leaf(OP,0,3),null);
        var f=new Stream(p.ast,d);
        var locked=new Stream(p.ast,d);
        int diff=0,sites=0,ranked=0;
        for(int i=0;i<800;i++){
            var a=f.advance(d.draws,i,true);
            var b=locked.advance(d.draws,i,i<400);
            if(a==null||b==null||f.chosen<0)continue;
            if(i<=400)assertArrayEquals(a.masks,b.masks);
            else{
                ranked++;sites|=1<<f.chosen;
                for(int j=0;j<K;j++)if(a.masks[j]!=b.masks[j])diff++;
            }
        }
        assertTrue(ranked>200);assertTrue(diff>ranked);
        assertTrue(Integer.bitCount(sites)>1);
        var blend=BoardBlendR24.join(p.ast,PolicyAstR27.leaf(TRANSPORT,1,0),true);
        assertTrue(valid(blend));
        assertTrue(member(blend));
        assertTrue(bytes(blend,d,700)>bytes(p.ast,d,700));
    }
    @Test public void bothWholeBoardMechanismsReachTheActualGeneration(){
        var d=ReplayDatasetR27.synthetic(1300,38459,null);
        var cfg=new EvolutionLoopR27.Config();cfg.nullControl=false;cfg.births=0;cfg.minPerFamily=2;
        var sink=new R27BirthGateTest.Recorder();
        try(var f=new FeatureCacheR27(d);var loop=new EvolutionLoopR27(cfg,f,sink,()->0L)){
            loop.step();loop.step();
            var stats=(Map<?,?>)((Map<?,?>)JsonR27.parse(loop.snapshot())).get("genStats");
            var domains=new HashSet<String>();var policies=new HashSet<String>();
            for(var entry:(List<?>)stats.get(BoardGrowthR24.KEY)){
                var row=(Map<?,?>)entry;
                if(!"I04".equals(row.get("family")))continue;
                assertEquals(1023L,row.get("positions"));assertNotNull(row.toString(),row.get("policy"));
                assertEquals("H_TRAIN",row.get("scope"));assertNotNull(row.get(BoardRaceR24.KEY));
                domains.add((String)row.get("domain"));policies.add((String)row.get("policy"));
            }
            assertEquals(Set.of(OP,"GENERAL"),domains);assertEquals(2,policies.size());
        }
    }
    @Test public void discoveryAndMutationUseOnlyTrainingWhileAllTenRowsCanWin(){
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
                assertEquals("I04",p.meta.idea);assertEquals(1023L,p.inputs().get("positions"));
                assertEquals(ABI,p.inputs().get("jointInnovation"));assertFalse(p.inputs().containsKey("jointAtomNet"));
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
                assertTrue(msg.toString(),msg.toString().contains("双向误差矩阵"));
                var next=CouplingGrowthR24Test.scope(c,1,new LinkedHashMap<>());
                next.board=new BoardGrowthR24(c,CouplingGrowthR24Test.budget(),1,new LinkedHashMap<>());
                var child=new IdeaI04CrossPositionR27().mutate(p,rng,next);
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
