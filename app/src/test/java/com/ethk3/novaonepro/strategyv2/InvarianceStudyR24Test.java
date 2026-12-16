package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24Test.reject;

@SuppressWarnings({"unchecked","rawtypes"})
public final class InvarianceStudyR24Test {
    private static PolicySpecR27 policy(Node ast){
        PolicySpecR27 parent=RepairObservatoryR30Test.parent();
        return parent.withAst(ast,parent.meta);
    }
    private static PolicySpecR27 nested(){
        Node product=op("mul",leaf("freq",1,32),leaf("cross",2,1));
        return policy(op("sub",op("zscore",product),op("add",leaf("freq",1,48),leaf("gap",1))));
    }
    private static MatrixTensorR30R1.Tensor produce(PolicySpecR27... rows){
        EvalContextR27 c=RepairObservatoryR30Test.ctx();
        return MatrixEvidenceR30R1.compute("INVARIANCE",c,Arrays.asList(rows),3);
    }
    private static Map first(Map body){
        return (Map)((List)((Map)body.get("details")).get("transforms")).get(0);
    }
    @Test public void preregisteredExchangeChangesOneNestedSubtreeAndRecountsActualProjections(){
        var p=nested();
        String original=p.canonical();
        var swap=InvarianceStudyR24.exchange(p);
        assertEquals(2,swap.index);
        assertEquals("mul",swap.operation);
        assertNotEquals(p.policyHash(),swap.alternative.policyHash());
        assertSame(p.ast.kids[1],swap.alternative.ast.kids[1]);
        assertSame(p.ast.kids[0].kids[0].kids[1],swap.alternative.ast.kids[0].kids[0].kids[0]);
        assertEquals(original,InvarianceStudyR24.exchange(swap.alternative).alternative.canonical());
        var result=produce(p,p,RepairObservatoryR30Test.parent());
        var contract=MatrixContractR24.verify(result);
        assertEquals(2,contract.h);
        assertEquals(6,contract.total);
        assertTrue(contract.counts[0][0]>0);
        assertArrayEquals(new double[]{1,1,0},contract.values[0],0);
        assertTrue(InvarianceStudyR24.stable(contract.details,0,p.policyHash(),contract.counts[0][0],1,1,0));
        assertEquals(original,p.canonical());
        assertEquals("SELECT",result.role);
        assertEquals(0,((Number)contract.details.get("formalLabelsRead")).intValue());
    }
    @Test public void noSelfExchangeAndNoRewritingNonCommutativePrograms(){
        Node a=leaf("freq",1,32),b=leaf("cross",2,1);
        for(Node body:Arrays.asList(op("mul",a,a),op("zscore",op("add",b,b)),
                op("sub",a,b),op("div",a,b),op("mix",.5,a,b))){
            assertNull(InvarianceStudyR24.exchange(policy(body)));
        }
        assertNull(produce(policy(op("add",a,a)),policy(op("div",b,a))));
    }
    @Test public void fittedTemperatureComesOnlyFromTheOriginalOrderedTrainProfile(){
        var source=nested();
        var p=new PolicySpecR27(source.ast,source.position,source.rule,source.threshold,
            source.rate,.75,true,source.lr,source.forget,source.meta);
        var c=RepairObservatoryR30Test.ctx();
        double expected=c.temperature(p);
        var t=MatrixEvidenceR30R1.compute("INVARIANCE",c,Collections.singletonList(p),3);
        var result=MatrixContractR24.verify(t);
        var r=(Map)((List)result.details.get("transforms")).get(0);
        assertEquals(expected,((Number)r.get("sameFrozenTemperature")).doubleValue(),0);
        assertTrue(((Number)r.get("calibratedRows")).intValue()>0);
        assertEquals(ReplayEvaluatorR27.TEMPERATURES.length,((List)r.get("trainingMeanNllHex")).size());
        assertEquals(c.data.ordinals[c.split.trainTo-1],((Number)r.get("trainingThrough")).longValue());
        assertTrue(((Number)r.get("trainingThrough")).longValue()<c.data.ordinals[c.split.selectFrom]);
        reject(t,m->first(m).put("calibratedRows",0));
        reject(t,m->first(m).put("trainingThrough",c.data.ordinals[c.split.selectFrom]));
        reject(t,m->((List)first(m).get("trainingMeanNllHex")).set(2,"NaN"));
        reject(t,m->((List)first(m).get("trainingMeanNllHex")).remove(0));
        reject(t,m->first(m).put("comparisonHash",StatsR27.sha256("other")));
        reject(t,m->{first(m).put("sameFrozenTemperature",expected*2);
                     first(m).put("temperatureHex",Double.toHexString(expected*2));});
    }
    @Test public void changingRuleNodeTemperatureCountOrWorstErrorCannotSurviveARehash(){
        var t=produce(nested());
        reject(t,m->((Map)m.get("details")).remove("interventionPlan"));
        reject(t,m->first(m).put("operator","add"));
        reject(t,m->first(m).put("preorder",3));
        reject(t,m->first(m).put("program",RepairObservatoryR30Test.parent().canonical()));
        reject(t,m->first(m).put("transformed",first(m).get("original")));
        reject(t,m->first(m).put("sameFrozenTemperature",0));
        reject(t,m->first(m).put("sameFrozenTemperature",2));
        reject(t,m->first(m).put("temperatureHex","0x1.0p1"));
        reject(t,m->first(m).put("aligned","3"));
        reject(t,m->first(m).put("aligned",((String)first(m).get("aligned")).replaceFirst("3","R")));
        reject(t,m->first(m).put("aligned",((String)first(m).get("aligned")).replaceFirst("3","1")));
        reject(t,m->first(m).put("maxErrorHex","0x1.0p-2"));
        reject(t,m->((List)((List)m.get("values")).get(0)).set(1,.85));
    }
    @Test public void premiseBlocksAOneSidedGapEvenWithPerfectRatesOnRemainingPairs(){
        String id=nested().policyHash();
        Map<String,Object> row=new LinkedHashMap<>();row.put("original",id);
        Map<String,Object> d=new LinkedHashMap<>();
        d.put("interventionPlan",InvarianceStudyR24.PLAN);
        d.put("transforms",Collections.singletonList(row));d.put("calendarIssues",3);
        for(String stale:new String[]{"3L3","R33","333","323","313","303","3-","3-30"}){
            row.put("aligned",stale);
            assertFalse(stale,InvarianceStudyR24.stable(d,0,id,2,1,1,0));
        }
        row.put("aligned","3-3");
        assertTrue(InvarianceStudyR24.stable(d,0,id,2,1,1,0));
        assertFalse(InvarianceStudyR24.stable(d,0,id,0,Double.NaN,Double.NaN,Double.NaN));
        assertFalse(InvarianceStudyR24.stable(d,0,id,2,1,1,2e-12));
        assertFalse(InvarianceStudyR24.stable(d,0,id,2,1,0.5,0));
        assertFalse(InvarianceStudyR24.stable(d,0,StatsR27.sha256("other"),2,1,1,0));
    }
}
