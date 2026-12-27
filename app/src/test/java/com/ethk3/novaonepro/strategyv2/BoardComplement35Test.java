package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Controlled replay comparisons. These do not establish predictive power or eligibility. */
public final class BoardComplement35Test {
    @Test public void distinctRuleKeepsItsPolicyAndCannotMigrateToAScalar(){
        var parent=BoardFieldR24Test.contract(BoardProgramR24.TRANSPORT,0,0);
        var child=BoardTimingR24Test.child(parent,57);
        var other=BoardTimingR24Test.child(parent,BoardRenewalR24.KIND);
        assertNotEquals(parent.policyHash(),child.policyHash());
        assertNotEquals(other.policyHash(),child.policyHash());
        assertTrue(BoardProgramR24.contract(child));
        assertTrue(BirthGateR27.candidateContract(child).ok);
        assertEquals(child.fullJson(),PolicySpecR27.parse(child.fullJson()).fullJson());
        assertEquals(parent.ast.toString(),child.ast.toString());
        assertFalse(BoardProgramR24.contract(child.withSelector(1,child.rule,0,child.rate,child.meta)));
        assertThrows(IllegalArgumentException.class,()->BoardTimingR24.rule(57,1,1));
        assertThrows(IllegalArgumentException.class,()->BoardTimingR24.rule(57,1,6));
    }
    private static BoardFieldR24.Tape field(int n) {
        var tape=new BoardFieldR24.Tape(n);
        for(int t=0;t<n;t++){
            tape.position[t]=(byte)(1+t%10);
            for(int i=0;i<10;i++){
                int mask=((7<<i)|(7>>>(10-i)))&1023;
                tape.rows.matrix[10*t+i]=(char)(mask|((t&3)<<10));
            }
        }
        return tape;
    }

    private static int[][] truth(int n,int end){
        int[][] y=new int[n][10];
        for(int t=0;t<n;t++)
            for(int i=0;i<10;i++)y[t][i]=1+(i+(t<end?0:5))%10;
        return y;
    }

    @Test public void waitsLearnOnceAfterActualDisclosureAndGapsDiscardUnresolvedTickets(){
        var d=BoardQueueR24Test.rows(370,true,i->i==66?7*60000:i==176?9*60000:900);
        int n=d.size();
        var model=new BoardTimingR24(BoardTimingR24.rule(57,0,1).joint,d,truth(n,n),field(n));
        BoardTimingR24.Record late=null;
        for(int t=0;t<=190;t++){
            model.advance(t);
            if(t==67)assertEquals(16,model.complement.n);
            if(t==73)assertEquals(22,model.complement.n);
            if(t==74)assertEquals(24,model.complement.n);
            if(t==179){
                assertEquals(0,model.complement.n);
                assertTrue(model.pending.isEmpty());
            }
            model.utility(t,.4);
            model.accept(true,false);
            assertThrows(IllegalStateException.class,()->model.accept(true,false));
            if(t==66)late=model.pending.peek();
        }
        var duplicate=late;
        assertThrows(IllegalStateException.class,()->model.complement.settle(duplicate,1,100));
    }

    @Test public void doNotCountTheParentActionsOrReissueTheirFeedback(){
        int n=641;
        var d=ReplayDatasetR27.synthetic(n,911,null);
        var y=truth(n,330);
        var tape=field(n);
        var rule=BoardTimingR24.rule(57,0,1);
        var model=new BoardTimingR24(rule.joint,d,y,tape);
        int waits=0,added=0;
        for(int t=0;t<n;t++){
            model.advance(t);
            assertEquals(waits,model.complement.n);
            model.utility(t,.42);
            boolean ref=t%3==0;
            boolean accepted=model.accept(true,ref);
            if(ref)assertTrue(accepted);
            else{
                if(accepted)added++;
                if(t>=50)waits++;
            }
            if(t<100||t>570)assertEquals(ref,accepted);
        }
        assertTrue(added>90);
        assertTrue(model.complement.hits>100);
        assertTrue(model.complement.n>model.complement.hits);
        // When training is frozen, not one observation is permitted to enter.
        tape.holdLearning=true;
        var locked=new BoardTimingR24(rule.joint,d,y,tape);
        for(int t=0;t<n;t++){
            locked.advance(t);locked.utility(t,.4);
            assertFalse(locked.accept(true,false));
        }
        assertEquals(0,locked.complement.n);
    }

    private static WaitStudyR35 discovery(boolean reverse){
        var w=new WaitStudyR35(300);
        for(int i=0;i<2;i++)for(int t=0;t<240;t++){
            int a=t%4;
            int group=((a&1)<<1)|((a&2)<<2);
            int hit=(a==0||a==3)^(reverse&&i==1)?1:0;
            w.add(i,group,hit);
        }
        return w;
    }

    @Test public void compareAgainstThePooledForecastAndReconstructTheEntireRecord(){
        assertNull(discovery(true).choose());
        var w=discovery(false);
        var question=w.choose();
        assertNotNull(question);
        assertEquals(57,question.law);
        assertEquals(1,question.a);assertEquals(3,question.b);
        Map<String,Object> report=new LinkedHashMap<>();
        report.put("samples",520);
        report.put("rankEligible",true);
        report.put(BoardDeclineR24.SCREEN,List.of(300,20,8,20,9));
        report.put("question",question.record());
        report.put(WaitStudyR35.KEY,w.record());
        var reopened=InductionReadbackR24.row(JsonR27.parse(JsonR27.write(report)));
        assertEquals(57,WaitStudyR35.read(new StringBuilder(),reopened,0,600).law);
        var forged=new ArrayList<>(w.record());
        forged.set(3,0.);
        report.put(WaitStudyR35.KEY,forged);
        assertThrows(IllegalStateException.class,()->WaitStudyR35.read(new StringBuilder(),report,0,600));
        report.put(WaitStudyR35.KEY,w.record());
        report.put(BoardDeclineR24.SCREEN,List.of(310,20,8,20,9));
        assertThrows(IllegalStateException.class,()->WaitStudyR35.read(new StringBuilder(),report,0,600));
        report.put(BoardDeclineR24.SCREEN,List.of(300,61,8,20,9));
        assertThrows(IllegalStateException.class,()->WaitStudyR35.read(new StringBuilder(),report,0,600));
        report.put(BoardDeclineR24.SCREEN,List.of(300,20,8,20,9));
        report.put("samples",519);
        assertThrows(IllegalStateException.class,()->WaitStudyR35.read(new StringBuilder(),report,0,600));
    }
}
