package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PathRevisionR24.*;
import static com.ethk3.novaonepro.strategyv2.PathStudyR24Test.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;
import static com.ethk3.novaonepro.strategyv2.PathInductionR24.Parent;
import static com.ethk3.novaonepro.strategyv2.OrthogonalPathR24.ROW_ORDER;

public final class PathRevisionR24Test {
    @Test public void acrossWindowProjectionIgnoresIdentityAndUniformMass(){
        int[] id=new int[100],uniform=new int[100],rotation=new int[100],other=new int[100];
        Arrays.fill(uniform,10);
        for(int k=0;k<10;k++){
            id[k*10+k]=100;
            rotation[k*10+(k+1)%10]=100;
            other[k*10+(k+3)%10]=100;
        }
        assertEquals(0.,cross(id,100,id,100),1.e-12);
        assertEquals(0.,cross(uniform,100,rotation,100),1.e-12);
        assertTrue(cross(rotation,100,rotation,100)>0);
        assertTrue(cross(rotation,100,other,100)<0);
        assertEquals(Double.NEGATIVE_INFINITY,cross(rotation,22,rotation,100),0.);
    }
    @Test public void aDiagnosisChangesThePathNotItsClaimsOrItsPriorEvidence(){
        int end=2900;var d=tape(4000);long cut=d.causal.before(end);
        var t=PathArchiveR24.train(d,0,end,cut);
        var a=new Parent(1,2,"a",false,"RANK");
        var b=new Parent(1,2,"a",false,"REVERSAL");
        var c=new Parent(1,2,"a",false,"TIMING");
        int x=redirect(t,a,1,0,cut),y=redirect(t,b,1,0,cut);
        assertEquals(3,length(x));assertEquals(2,length(y));assertEquals(2,redirect(t,c,1,0,cut));
        assertEquals(last(x),(x&127)^64);
        assertEquals(2,last(y));assertTrue(valid(x)&&valid(y));
        assertEquals(2,redirect(t,a,1,0,-1));
        assertEquals(2,redirect(t,b,1,0,-1));
        assertFalse(a.keep||b.keep||c.keep);
        var u=PathInductionR24.induce(ROW_ORDER,0,1,null,t,cut,a,null);
        assertNotNull(u);assertEquals(List.of("a"),u.parents);
        assertTrue(u.ast.ints[0]==x||u.ast.ints[1]==x);
        assertTrue(BirthGateR27.candidateContract(u.emit(1)).ok);
    }
    @Test public void aCalendarCanOnlyChangeFromTheVisiblePrefix(){
        var d=tape(4200);int to=SplitR27.of(d,null).trainTo;
        var other=d.draws.clone();
        for(int i=to;i<other.length;i++)other[i]=d.draws[13];
        var p=OrthogonalPathR24Test.policy(ROW_ORDER,1,2);
        var records=new LinkedHashSet<String>();
        for(var data:List.of(d,d.withDraws(other))){
            try(var f=new FeatureCacheR27(data);var c=new EvalContextR27(f,SplitR27.of(data,null),null)){
                var claim=new LinkedHashMap<String,Object>();
                claim.put(KEY,"TIMING");
                var s=clock(c,p,claim);
                var json=JsonR27.write(claim);
                var record=PathStudyR24.row(JsonR27.parse(json));
                var out=new StringBuilder();
                show(out,record,s,to);
                assertTrue(out.toString().contains("时机复训"));
                assertEquals(p.policyHash(),parentClock(s).policyHash());
                assertEquals(p.ast,s.ast);
                assertEquals(p.position,s.position);
                assertEquals(s.program!=null,"REBUILT".equals(PathStudyR24.row(record.get(CLOCK)).get("state")));
                records.add(json+s.fullJson());
                PathStudyR24.row(record.get(CLOCK)).put("original",BUILD);
                assertThrows(IllegalStateException.class,()->show(new StringBuilder(),record,s,to));
            }
        }
        assertEquals(1,records.size());
    }
    @Test public void aMarginalFrequencyLiftCannotEraseTheCostOfExtraDecisions(){
        var d=tape(500);
        var a=PathPairR24Test.rows(300);var b=PathPairR24Test.rows(300);
        for(int i=0;i<300;i++){
            a.act[i]=i<100;b.act[i]=i<173;
            a.hit[i]=b.hit[i]=(byte)(i<62||i>=100&&i<122?1:0);
        }
        var low=new RuleInductionR24.Fold(d,a,b,0,300);
        assertTrue(low.stronger());
        assertFalse(supported(low));
        for(int j=122;j<135;j++)a.hit[j]=b.hit[j]=1;
        var earned=new RuleInductionR24.Fold(d,a,b,0,300);
        assertTrue(supported(earned));
    }
}
