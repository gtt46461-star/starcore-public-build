package com.ethk3.novaonepro.strategyv2;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

public class QualityDecisionR24Test {
    @Test public void serializesNonzeroLogWealthForConsumerToRecheckOriginal(){
        var state=new SequentialQualificationR27.State("candidate",1,.15);
        for(int i=1;i<=400;i++)state.observe(i,true,i%5!=0);
        assertTrue(state.logUp>0);
        var input=new CertificateGateR27.Evidence();
        input.policyHash=state.policyHash;input.logE=state.logUp;
        input.sequentialState=state.state;input.acts=state.acts;input.hits=state.hits;
        var wire=JsonR27.write(MainlineFreezeProofR31.gateEvidence(input));
        var receipt=(Map<?,?>)JsonR27.parse(wire);
        assertEquals(state.logUp,receipt.get("logEUp"));
    }

    static void quality(String key,String expected,String observed){
        assertEquals(key,expected,observed);
        System.out.println("R24_QUALITY_CONTROLLED "+JsonR27.write(Arrays.asList("qualityDecision",key,expected==null?"VALID":expected,observed==null?"VALID":observed)));
    }
    @Test public void futureRateNeedsSupportAndSeparatePreference(){
        quality("Q01|negative","INSUFFICIENT",QualityDecisionR24.point(249,249));
        quality("Q01|positive","PASS",QualityDecisionR24.point(250,85));
        assertEquals("FAIL",QualityDecisionR24.point(250,84));
        assertEquals("INVALID",QualityDecisionR24.point(250,251));
        assertEquals(false,QualityDecisionR24.pointEvidence(1000,369).get("priority37"));
        assertEquals(true,QualityDecisionR24.pointEvidence(1000,370).get("priority37"));
        assertNull(QualityDecisionR24.pointEvidence(0,0).get("hitRate"));
    }
    @Test public void exactFirstCrossingPersistsAfterTerminalAndCannotBeReallocated(){
        var original=new SequentialQualificationR27.State("one",1,.15);
        var fold=new QualityFoldR24(100);
        long crossing=-1;
        for(int k=100;k<460;k++){
            boolean y=k%5!=0;
            original.observe(k,true,y);
            fold.accept(k,true,y?1:0,.8,original);
            if(crossing<0&&original.logUp>=original.threshold())crossing=k;
        }
        assertTrue(crossing>0);
        assertEquals(crossing,fold.firstCrossing);
        quality("Q03|positive","PASS",QualityDecisionR24.sequential(fold,original));
        double first=fold.crossUp;
        fold.crossUp=Math.nextDown(original.threshold());
        quality("Q03|negative","INVALID",QualityDecisionR24.sequential(fold,original));
        fold.crossUp=first;
        assertTrue(SequentialQualificationR27.alpha(2)<original.alpha);
        original.lastOrdinal++;
        assertEquals("INVALID",QualityDecisionR24.sequential(fold,original));
        var stopped=new SequentialQualificationR27.State("failed",17,.15);
        var no=new QualityFoldR24(500);
        for(int k=500;k<1400;k++){
            boolean y=k>1099;
            stopped.observe(k,true,y);no.accept(k,true,y?1:0,.5,stopped);
        }
        assertEquals(SequentialQualificationR27.NOT_BETTER,no.crossing);
        assertEquals("FAIL",QualityDecisionR24.sequential(no,stopped));
    }
    @Test public void sparseUnknownBoundariesAndFullStreakVeto(){
        quality("Q04|positive","PASS",QualityDecisionR24.stability(.26,6,6));
        quality("Q04|negative","FAIL",QualityDecisionR24.stability(.26,6,7));
        assertEquals("FAIL",QualityDecisionR24.stability(Math.nextDown(.26),2,3));
        assertEquals("INSUFFICIENT",QualityDecisionR24.stability(Double.NaN,0,0));
        assertEquals("INSUFFICIENT",QualityDecisionR24.stability(.8,-1,0));
    }
    static Map<String,Object> rolling(int n,long through){
        Map<String,Object> cal=new TreeMap<>(),act=new TreeMap<>(),raw=new TreeMap<>();
        cal.put("state","BOUND");cal.put("validationRows",(long)n);cal.put("policyHash","sample");
        cal.put("prefixThrough",through);cal.put("inputSha256","input");
        cal.put("ece",.04);
        raw.put("n",(long)n);raw.put("brier",.18);raw.put("baselineBrier",.21);
        raw.put("eceEqualWidth",.04);raw.put("eceEqualMass",.04);
        act.putAll(raw);
        act.put("rawSameRows",raw);act.put("q05Pass",true);
        act.put("unsupportedRows",20L);act.put("supportCoverage",.9);
        act.put("through",through);act.put("input","input");act.put("experiment","sample");
        act.put("contract",QualificationCalibrationR24.CONTRACT);
        act.put("fitRole","H_SELECT");act.put("validationRole","FUTURE_READ_ONLY");
        act.put("formalLabelsUsedForFit",0L);act.put("temporalViolations",0L);
        cal.put(QualificationCalibrationR24.KEY,act);return cal;
    }
    static QualityFoldR24 scored(boolean constant){
        var s=new SequentialQualificationR27.State("sample",21,.15);
        var q=new QualityFoldR24(100);
        for(int k=100;k<400;k++){
            boolean odd=(k&1)==1,y=k/2%10<(odd?6:4);
            s.observe(k,true,y);
            q.accept(k,true,y?1:0,constant?.5:odd?.6:.4,s);
        }
        return q;
    }
    @Test public void validatedMassWidthSupportAndRawInformationAreDifferentRequirements(){
        var q=scored(false);
        var ok=rolling(200,q.lastOrdinal);
        quality("Q05|positive",null,QualityDecisionR24.calibration(ok,q));
        quality("Q05|negative","ACT_COUNT",QualityDecisionR24.calibration(rolling(199,q.lastOrdinal),q));
        assertEquals("CONSTANT_FORECAST",QualityDecisionR24.calibration(ok,scored(true)));
        assertEquals("PROVENANCE",QualityDecisionR24.calibration(rolling(200,q.lastOrdinal-1),q));
        var act=MetricEvaluatorR29.map(ok.get(QualificationCalibrationR24.KEY));
        act.put("supportCoverage",.895);act.put("unsupportedRows",21L);
        assertEquals("SUPPORT",QualityDecisionR24.calibration(ok,q));
        act.put("supportCoverage",.9);act.put("unsupportedRows",20L);
        act.put("eceEqualMass",Math.nextUp(.04));
        assertEquals("ROLLING_CALIBRATION",QualityDecisionR24.calibration(ok,q));
        act.put("eceEqualMass",.04);
        MetricEvaluatorR29.map(act.get("rawSameRows")).put("eceEqualWidth",Math.nextUp(.04));
        assertEquals("RAW_ACT_ECE",QualityDecisionR24.calibration(ok,q));
    }
}
