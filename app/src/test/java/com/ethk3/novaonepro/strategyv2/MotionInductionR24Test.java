package com.ethk3.novaonepro.strategyv2;

import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;

import static com.ethk3.novaonepro.strategyv2.MotionInductionR24.*;
import static com.ethk3.novaonepro.strategyv2.RemapPolicyR24Test.generate;

public final class MotionInductionR24Test {
    static String wire(MotionInductionR24 fit){return JsonR27.write(fit.receipt());}
    static MotionInductionR24 discover(ReplayDatasetR27 d,String law,int end){
        var search=new MotionInductionR24(new Tape(d,0,end,d.draws),law);
        search.expand(null,false,0);
        return search;
    }
    @Test public void trainingFindsCoupledMotionsWithoutNamingTheTwoLags(){
        for(String law:new String[]{INNER,OUTER}){
            var d=generate(OUTER.equals(law),1500,990,64285,0);
            var learner=discover(d,law,960);
            assertTrue(learner.eligible>32);assertTrue(learner.tested<=2*MASK);
            var r=learner.best;assertNotNull(r);
            assertEquals(law+":1:66",r.program.wire());
            assertTrue(r.stability>0&&r.information>0);
            assertTrue(r.target>=1&&r.target<=10);
            assertEquals(wire(learner),wire(discover(generate(OUTER.equals(law),1500,990,64285,6),law,960)));
            String sealed=wire(learner);
            for(int i=960;i<d.size();i++)Arrays.fill(d.draws[i],-1);
            assertEquals(sealed,wire(discover(d,law,960)));
        }
    }
    @Test public void clockBoundTapeAgreesWithIndependentIssueByIssueExecution(){
        var d=ReceiptMatrixR24Test.mixed(1320,655,-1,731);
        int end=1050;
        var tape=new Tape(d,0,end,d.draws);
        int matches=0,withheld=0;
        for(int[] codes:new int[][]{{1,66},{push(2,69),push(70,7)},{10,16},{83,6}}){
            var program=new Program(INNER,codes[0],codes[1]);
            var clock=new OrbitSpectrumR24.Clock(d);
            var x=new Frame();var y=new Frame();var tmp=new Scratch();
            int[] p=new int[K],q=new int[K];
            for(int t=0;t<end;t++){
                clock.advance(t);
                boolean expected=x.read(clock,codes[0],codes[1],tmp)&&d.causal.label(t)
                        &&d.recordedDrawKnownByR341(t,d.causal.before(t<tape.mid?tape.mid:tape.stop));
                assertEquals("row "+t,expected,tape.load(t,program,y,q));
                if(!expected){withheld++;continue;}
                x.response(d.draws[t],p);
                assertArrayEquals(x.a,y.a);assertArrayEquals(x.b,y.b);
                assertArrayEquals(x.chain,y.chain);assertArrayEquals(x.inv,y.inv);
                assertArrayEquals(p,q);matches++;
            }
        }
        assertTrue(matches>50&&withheld>100);
    }
    @Test public void feedbackGrowsAnActualOrderedProgramWithoutCutAliases(){
        for(String law:new String[]{OUTER,INNER}){
            var d=generate(OUTER.equals(law),850,600,8191,0);
            var learner=discover(d,law,780);
            var seen=new HashSet<String>();
            var parent=learner.best.program;
            for(int k=2;k<=2*LETTERS;k++){
                assertEquals(k,parent.degree());
                assertTrue(seen.add(text(parent.a,parent.b,true)));
                assertTrue(valid(parent.ast()));
                if(k==2*LETTERS){assertNull(parent.extend(false,3));assertNull(parent.extend(true,4));break;}
                var next=new MotionInductionR24(learner.tape,law);
                next.expand(parent,k%2==0,0);
                assertNotNull(next.best);
                String before=text(parent.a,parent.b,false).replace('|',',');
                parent=next.best.program;
                String after=text(parent.a,parent.b,false).replace('|',',');
                assertTrue(after.startsWith(before+",")||after.endsWith(","+before));
            }
        }
    }
    @Test public void noLawIsFabricatedFromAnEmptyPrefix(){
        var d=generate(true,256,180,624,0);
        assertNull(discover(d,OUTER,25).best);
        assertThrows(IllegalArgumentException.class,()->new Tape(d,0,20,d.draws.clone()));
        assertThrows(IllegalArgumentException.class,()->new Tape(d,0,257,d.draws));
    }
}
