package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import java.util.function.Consumer;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.MatrixResearchR30R1.*;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;

@SuppressWarnings({"unchecked","rawtypes"})
public final class MatrixContractR24Test {
    private static final String POSITION="NUMBER_POSITION_COMPATIBILITY",FLOW="CROSS_POSITION_FLOW";
    static ReplayDatasetR27 data(){
        ReplayDatasetR27 d=ReplayDatasetR27.synthetic(840,7124,null);
        List<ReplayDatasetR27.Row> rows=new ArrayList<>();
        long base=TargetIssueResolver.sequenceOrdinalSU1("202609101001");
        for(int i=0;i<d.size();i++){
            rows.add(new ReplayDatasetR27.Row(TargetIssueResolver.fromSequenceOrdinalSU1(base+i),base+i,d.draws[i]));
        }
        return ReplayDatasetR27.of(rows);
    }
    static Map<String,Object> comparison(String p,String a,String b,double value){
        Map<String,Object> row=new LinkedHashMap<>();
        row.put("childHash",StatsR27.sha256("child"));
        row.put("parentHash",p);row.put("parentsR24",Arrays.asList(a,b));
        row.put("family","I09");row.put("operator","M_SUBTREE");row.put("nodeCost",9L);
        row.put("value",value);row.put("lower",value-.05);row.put("upper",value+.05);row.put("n",256L);
        return row;
    }
    @Test public void fusionMustClearEveryParentAndCannotReceiveMultipleVotes(){
        String a=StatsR27.sha256("a"),b=StatsR27.sha256("b");
        Map<String,Object> x=comparison(a,a,b,.11),y=comparison(b,a,b,-.07);
        Map<String,Object> missing=MatrixCreditR24.select(Collections.singletonList(x)).get(0);
        assertNull(missing.get("lower"));assertEquals(0L,missing.get("n"));
        List<Map<String,Object>> rows=MatrixCreditR24.select(Arrays.asList(y,x));
        assertEquals(1,rows.size());
        assertEquals(rows,MatrixCreditR24.select(Arrays.asList(x,y)));
        assertEquals(b,rows.get(0).get("parentHash"));
        assertEquals(256L,rows.get(0).get("n"));
        assertEquals(-.07,(Double)rows.get(0).get("value"),0);
        try{MatrixCreditR24.select(Arrays.asList(x,x));fail();}catch(IllegalArgumentException expected){}
        y.put("n",199L);
        assertNull(MatrixCreditR24.select(Arrays.asList(y,x)).get(0).get("value"));
        y.put("operator","M_SELECTOR");
        try{MatrixCreditR24.select(Arrays.asList(x,y));fail();}catch(IllegalArgumentException expected){}
    }
    @Test public void evidenceRecomputedFromBlocksExcludesTailAndMissingIssues(){
        ResearchGainR30R1 gain=new ResearchGainR30R1(1,337,64,4,200);
        for(int i=1;i<=337;i++)if(i!=2)gain.add(i,.21,i>320?.99:.14);
        Map<String,Object> row=new LinkedHashMap<>();
        ResearchObservatoryR30R1.estimate(row,gain,1);
        assertEquals(256,row.get("n"));
        MatrixCreditR24.verifyBlocks(row,1,337);
        row.put("value",.5);
        try{MatrixCreditR24.verifyBlocks(row,1,337);fail();}catch(IllegalArgumentException expected){}
        ResearchObservatoryR30R1.estimate(row,gain,1);
        ((Map)((List)row.get("blocks")).get(0)).put("included",true);
        try{MatrixCreditR24.verifyBlocks(row,1,337);fail();}catch(IllegalArgumentException expected){}
    }
    static PolicySpecR27 policy(int pos){
        Node combined=op("add",op("zscore",leaf("freq",pos,32)),op("zscore",leaf("freq",1,64)));
        return new PolicySpecR27(combined,1,PolicySpecR27.Rule.ALWAYS,0,1,1,false,.01,0,
                IdeaFamilyR27.meta("I09","TEST",0,1,"DEVELOPMENT_FIXTURE"));
    }
    static Map mutable(MatrixTensorR30R1.Tensor t){return (Map)JsonR27.parse(t.payload);}
    static List values(Map m,String key,int row){return (List)((List)m.get(key)).get(row);}
    static void reject(MatrixTensorR30R1.Tensor tensor,Consumer<Map> change){
        Map body=mutable(tensor);
        change.accept(body);
        String wire=JsonR27.write(body);
        assertThrows(IllegalArgumentException.class,
                ()->MatrixContractR24.original(tensor.kind,wire,StatsR27.sha256(wire)));
    }
    @Test public void changedAxesUnitsMasksCalendarsAndIndependentDigestsCannotPass(){
        try(FeatureCacheR27 cache=new FeatureCacheR27(data())){
            EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(cache.data,null),null);
            MatrixTensorR30R1.Tensor tensor=build(POSITION,ctx,null,9);
            MatrixContractR24.verify(tensor);
            reject(tensor,m->{
                Collections.swap((List)m.get("columns"),0,1);
                for(String key:Arrays.asList("values","support","present"))
                    for(Object row:(List)m.get(key))Collections.swap((List)row,0,1);
            });
            reject(tensor,m->((List)m.get("rows")).set(4,"number1"));
            reject(tensor,m->m.put("axisVersion","old"));
            reject(tensor,m->m.put("schema","legacy"));
            reject(tensor,m->values(m,"values",0).set(0,7.0));
            reject(tensor,m->values(m,"values",3).set(1,.25));
            reject(tensor,m->values(m,"support",0).set(0,300));
            reject(tensor,m->values(m,"present",0).set(0,false));
            reject(tensor,m->((Map)m.get("details")).put("calendarIssues",2));
            reject(tensor,m->((Map)m.get("details")).put("unitR31","SECONDS"));
            reject(tensor,m->m.put("unit","SECONDS"));
            reject(tensor,m->m.put("role","FUTURE"));
            reject(tensor,m->m.put("effectiveAfterIssue",m.get("inputThrough")));
            reject(tensor,m->((Map)m.get("details")).put("mainChainPermissionR31",true));
        }
    }
    @Test public void registeredSourceStudentAndProgramProducersRoundTrip()throws Exception{
        try(FeatureCacheR27 cache=new FeatureCacheR27(data())){
            EvalContextR27 ctx=new EvalContextR27(cache,SplitR27.of(cache.data,null),null);
            List<PolicySpecR27> ps=Arrays.asList(policy(2),policy(4));
            for(String kind:Arrays.asList(POSITION,FLOW,"STUDENT_ERROR","FEEDBACK","RESIDUAL_MECHANISM",
                    "EVIDENCE_TEACHER","FORWARD_REASONING","CONTRADICTION","REVERSE_REASONING","INVARIANCE",
                    "TEACHER_DIVERSITY","ALGORITHM_COMPLEMENTARITY","ACTION_UTILITY")){
                OutcomeR31 o=produceOrdinary(kind,ctx,ps,9,null,null);
                assertEquals(kind+" "+o.reason,StatusR31.PRODUCED,o.status);
                MatrixContractR24 contract=MatrixContractR24.verify(o.tensor);
                assertTrue(contract.total>0);
                reject(o.tensor,m->values(m,"support",0).set(0,9000L));
                if(kind.equals(FLOW)||kind.equals("RESIDUAL_MECHANISM"))
                    assertTrue(Arrays.stream(contract.values).flatMapToDouble(Arrays::stream).anyMatch(x->x<0));
                if(kind.equals("FEEDBACK")||kind.equals("RESIDUAL_MECHANISM")){
                    reject(o.tensor,m->((Map)m.get("details")).put("confidenceCutsR24",Arrays.asList(.0,.3,.33,1.)));
                    reject(o.tensor,m->Collections.swap((List)m.get("rows"),1,2));
                }
                if(kind.equals("EVIDENCE_TEACHER"))
                    reject(o.tensor,m->Collections.swap((List)m.get("rows"),0,1));
                if(kind.equals("ALGORITHM_COMPLEMENTARITY"))
                    reject(o.tensor,m->Collections.swap((List)m.get("columns"),0,1));
            }
        }
    }
}
