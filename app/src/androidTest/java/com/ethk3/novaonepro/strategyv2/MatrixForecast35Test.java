package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ResearchEvolutionStoreR930;
import java.io.File;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixResearchR30R1.*;
import static com.ethk3.novaonepro.strategyv2.MatrixBinding35Test.publish;
import static com.ethk3.novaonepro.strategyv2.MatrixAuthorityR24AndroidTest.parent;

@SuppressWarnings({"unchecked","rawtypes"})
public final class MatrixForecast35Test {
    static final String TEACHER="EVIDENCE_TEACHER", DIVERSITY="TEACHER_DIVERSITY",
            JOINT="ALGORITHM_COMPLEMENTARITY",ACTION="ACTION_UTILITY",
            FORWARD="FORWARD_REASONING",CONFLICT="CONTRADICTION",INVARIANT="INVARIANCE";
    static List<PolicySpecR27> teachers(){
        PolicySpecR27 a=parent();
        PolicySpecR27 b=new PolicySpecR27(PolicyAstR27.leaf("gap",1),1,
                PolicySpecR27.Rule.ALWAYS,0,1,1,false,0,0,a.meta);
        return Arrays.asList(a,b);
    }
    static MatrixTensorR30R1.Tensor buildOne(EvalContextR27 c,String kind,long revision)throws Exception{
        OutcomeR31 result=produceOrdinary(kind,c,teachers(),revision,null,null);
        assertEquals(result.reason,StatusR31.PRODUCED,result.status);
        return result.tensor;
    }
    static MatrixTensorR30R1.Tensor replace(EvalContextR27 c,MatrixTensorR30R1.Tensor t){
        MatrixContractR24 contract=MatrixContractR24.verify(t);
        double[][] v=contract.values;
        if(t.kind.equals(TEACHER)){
            assertTrue(v[0][0]>0&&v[0][1]<1);
            double diff=Math.min(v[0][0],1-v[0][1])/2;
            v[0][0]-=diff;v[0][1]+=diff;
        }else if(t.kind.equals(DIVERSITY))v[0][1]=v[1][0]=v[0][1]==.1?.2:.1;
        else if(t.kind.equals(ACTION)){
            double d=(v[1][0]>.5?-1.0:1.0)/contract.counts[1][0];
            v[1][0]+=d;v[1][1]-=d;v[1][2]+=d;
        }else v[0][0]=1-v[0][0];
        return MatrixEvidenceR30R1.tensor(t.kind,c,t.revision,contract.rows,contract.cols,v,
                contract.counts,new LinkedHashMap(contract.details));
    }

    @Test public void exactProbabilitiesAndJointCountsOnColdRead()throws Exception{
        for(boolean altered:new boolean[]{true,false}){
            File f=ResearchDutyR24AndroidTest.file();
            try{
                ReplayDatasetR27 data;
                List<String> bad=new ArrayList<>(),expected=new ArrayList<>();
                Map<String,String> kindByRun=new LinkedHashMap<>();
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                    data=PinColdR24AndroidTest.create(db,1400,false);
                    ResearchEvolutionStoreR930.createSchema(db);
                    long rev=ResearchInputPinR30R1.revision(db,data.datasetHash);
                    try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
                        EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(data,null),null);
                        for(String kind:Arrays.asList(TEACHER,DIVERSITY,JOINT,ACTION,FORWARD,CONFLICT,INVARIANT)){
                            MatrixTensorR30R1.Tensor t=buildOne(c,kind,rev);
                            boolean change=altered&&!kind.equals(JOINT)&&!kind.equals(INVARIANT);
                            if(change){MatrixTensorR30R1.Tensor original=t;t=replace(c,t);assertNotEquals(kind,original.hash,t.hash);}
                            t=t.scheduledR24(StatsR27.sha256("forecast:"+kind));
                            publish(db,t);
                            (change?bad:expected).add(MatrixTensorR30R1.researchRun(t));kindByRun.put(MatrixTensorR30R1.researchRun(t),kind);
                        }
                    }
                }
                try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null);
                    FeatureCacheR27 cache=new FeatureCacheR27(data)){
                    EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(data,null),null);
                    ResearchContextR30R1 context=ResearchContextR30R1.read(db,c);
                    int rejected=0,retained=0;
                    for(String id:bad)if(!context.sourceRunsR31().contains(id))rejected++;else System.out.println("UNEXPECTED "+kindByRun.get(id));
                    for(String id:expected)if(context.sourceRunsR31().contains(id))retained++;else System.out.println("MISSING "+kindByRun.get(id));
                    System.out.println("SYNTHETIC_TEACHERS retained="+retained+"/"+expected.size()+" rejected="+rejected+"/"+bad.size());
                    assertEquals(expected.size(),retained);assertEquals(bad.size(),rejected);
                }
            }finally{SQLiteDatabase.deleteDatabase(f);}
        }
    }
    @Test public void pairDenominatorsMustReconcile()throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            ReplayDatasetR27 data=PinColdR24AndroidTest.create(db,1400,false);
            try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
                EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(data,null),null);
                int rejected=0,probes=0;
                for(String kind:Arrays.asList(DIVERSITY,JOINT)){
                    MatrixTensorR30R1.Tensor t=buildOne(c,kind,12);
                    MatrixContractR24.verify(t);
                    for(String key:Arrays.asList("bothAct","joint","bothActFailed","rescuedByLeft","missingCalendarIssues",
                            "unavailableForecastRows","eitherMiss","leftOnlyHit","absentResultIssues","calendarIssues",
                            "expectedCalendarIssues","residualCorrelation","commonFailureRate")){
                        Map m=(Map)JsonR27.parse(t.payload);
                        Map item=(Map)((List)((Map)m.get("details")).get("pairs")).get(1);
                        if(key.equals("joint"))item.put("bothPass",-1L);
                        else if(key.endsWith("Rate")||key.endsWith("Correlation"))item.put(key,1.5);
                        else item.put(key,((Number)item.get(key)).longValue()+1);
                        probes++;
                        String wire=JsonR27.write(m);
                        try{MatrixContractR24.original(kind,wire,StatsR27.sha256(wire));}
                        catch(IllegalArgumentException ex){rejected++;}
                    }
                }
                System.out.println("SYNTHETIC_PAIR_COUNTS rejected="+rejected+"/"+probes);
                assertEquals(probes,rejected);
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }

    @Test public void pairedAbstentionsAndUnavailableForecastsHaveDistinctMasks()throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
            ReplayDatasetR27 data=PinColdR24AndroidTest.create(db,1400,false);
            try(FeatureCacheR27 cache=new FeatureCacheR27(data)){
                EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(data,null),null);
                PolicySpecR27 a=parent(),b=teachers().get(1);
                ReplayEvaluatorR27.Trace x=FusionStudyR30R1.trace(a,c),y=FusionStudyR30R1.trace(b,c);
                int first=c.split.selectFrom,last=c.split.selectTo;
                for(int k=0;k<3;k++){
                    assertNotNull(x.probabilityRows[first+k]);assertNotNull(y.probabilityRows[first+k]);
                }
                x.skipped[first]=true;
                y.probabilityRows[first+1][3]=-1;
                x.act[first+2]=y.act[first+2]=false;
                FusionStudyR30R1.Pair pair=FusionStudyR30R1.pair(a,b,c,x,y);
                assertEquals(last-first-2,pair.n);
                assertEquals(2,((Number)pair.json().get("unavailableForecastRows")).intValue());
                assertTrue(((Number)pair.json().get("bothPass")).intValue()>=1);
                double sum=0;
                for(int t=first+2;t<last;t++)for(int k=0;k<10;k++){
                    double p=x.probabilityRows[t][k],q=y.probabilityRows[t][k];
                    if(p>0)sum+=p*Math.log(2*p/(p+q))/2;
                    if(q>0)sum+=q*Math.log(2*q/(p+q))/2;
                }
                assertEquals(sum/pair.n,pair.meanJS,1e-12);
                PolicySpecR27 renamed=a.withMeta(b.meta);
                assertNull(MatrixEvidenceR30R1.compute(DIVERSITY,c,Arrays.asList(a,renamed),1));
                PolicySpecR27 wrong=new PolicySpecR27(b.ast,2,b.rule,b.threshold,b.rate,b.temperature,b.fitTemperature,b.lr,b.forget,b.meta);
                assertNull(MatrixEvidenceR30R1.compute(JOINT,c,Arrays.asList(a,wrong),1));
                assertThrows(IllegalArgumentException.class,()->FusionStudyR30R1.pair(a,wrong,c));
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
    static PolicySpecR27 propose(ResearchContextR30R1 rc,String id){
        IdeaFamilyR27.Context c=new IdeaFamilyR27.Context();
        c.champion=parent();c.generation=3;
        for(int seed=1;seed<=64;seed++){
            rc.begin();
            PolicySpecR27 p=rc.premiseHypothesis(c,new StatsR27.SplitMix(seed));
            if(p!=null&&(id==null||ResearchContextR30R1.references(p).contains(id)))return p;
        }
        return null;
    }
    @Test public void directPremiseAndArchivePriorHaveSeparateAblations()throws Exception{
        File f=ResearchDutyR24AndroidTest.file();
        String reverse=MatrixBinding35Test.REVERSE;
        try{
            Map<String,String> ids=new LinkedHashMap<>();
            ReplayDatasetR27 d;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null)){
                d=PinColdR24AndroidTest.create(db,2400,false,true);ResearchEvolutionStoreR930.createSchema(db);
                long rev=ResearchInputPinR30R1.revision(db,d.datasetHash);
                try(FeatureCacheR27 cache=new FeatureCacheR27(d)){
                    EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null);
                    for(String kind:Arrays.asList(reverse,TEACHER,FORWARD,CONFLICT,INVARIANT)){
                        OutcomeR31 o=produceOrdinary(kind,c,Collections.singletonList(parent()),rev,db,null);
                        assertEquals(o.reason,StatusR31.PRODUCED,o.status);
                        MatrixTensorR30R1.Tensor t=o.tensor.scheduledR24(StatsR27.sha256("premise:"+kind));
                        publish(db,t);ids.put(kind,MatrixTensorR30R1.researchRun(t));
                    }
                }
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(f,null);FeatureCacheR27 cache=new FeatureCacheR27(d)){
                EvalContextR27 c=new EvalContextR27(cache,SplitR27.of(d,null),null);
                ResearchContextR30R1 rc=ResearchContextR30R1.read(db,c);
                assertTrue(rc.isolatedSourcesR341().toString(),rc.sourceRunsR31().containsAll(ids.values()));
                PolicySpecR27 forward=propose(rc,ids.get(FORWARD)),prior=propose(rc,ids.get(TEACHER));
                assertNotNull(forward);assertNotNull(prior);
                assertEquals(.5,forward.ast.param,0);assertTrue(prior.ast.param>0&&prior.ast.param<.5);
                assertNotEquals(forward.policyHash(),prior.policyHash());
                for(PolicySpecR27 child:Arrays.asList(forward,prior)){
                    List<String> sources=ResearchContextR30R1.references(child);
                    assertEquals(4,sources.size());
                    assertTrue(sources.containsAll(Arrays.asList(ids.get(reverse),ids.get(INVARIANT),ids.get(CONFLICT))));
                    assertNotNull(FusionStudyR30R1.trace(child,c).probabilityRows[c.split.selectTo-1]);
                }
                for(String k:Arrays.asList(reverse,INVARIANT))
                    assertNull(propose(rc.withoutSourceRunR31(ids.get(k)),null));
                assertNull(propose(rc.withoutSourceRunR31(ids.get(CONFLICT)),ids.get(FORWARD)));
                assertNotNull(propose(rc.withoutSourceRunR31(ids.get(TEACHER)),ids.get(FORWARD)));
                assertNotNull(propose(rc.withoutSourceRunR31(ids.get(FORWARD)),ids.get(TEACHER)));
                long rev=ResearchInputPinR30R1.revision(db,d.datasetHash);
                MatrixTensorR30R1.Tensor conflict=produceOrdinary(CONFLICT,c,Collections.singletonList(parent()),rev,db,null).tensor;
                publish(db,replace(c,conflict).scheduledR24(StatsR27.sha256("contradict")));
                ResearchContextR30R1 bad=ResearchContextR30R1.read(db,c);
                assertTrue(bad.isolatedSourcesR341().containsKey("MATRIX:"+CONFLICT));
                assertNull(propose(bad,null));
                System.out.println("SYNTHETIC_PREMISE weight="+prior.ast.param+" forward="+forward.ast.param+
                        " forecast=2 causalAblations=5 conflictIsolation=1");
            }
        }finally{SQLiteDatabase.deleteDatabase(f);}
    }
}
