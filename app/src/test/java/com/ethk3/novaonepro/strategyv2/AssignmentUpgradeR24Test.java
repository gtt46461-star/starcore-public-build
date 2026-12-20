package com.ethk3.novaonepro.strategyv2;

import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.OrbitSpectrumR24.*;
import static com.ethk3.novaonepro.strategyv2.OrbitMemoryR24Test.planted;
import static com.ethk3.novaonepro.strategyv2.OrbitMemoryR24.Cut;
import static com.ethk3.novaonepro.strategyv2.PolicyAstR27.*;
import static com.ethk3.novaonepro.strategyv2.BondStudyR24.*;
import static com.ethk3.novaonepro.strategyv2.BondStudyR24Test.paid;
import static com.ethk3.novaonepro.strategyv2.JointStudyR24Test.*;

/** APK upgrade regression for the two original recurrent executables and
 * the two conditional-moment executables. The field is a synthetic law. */
@SuppressWarnings("unchecked")
public class AssignmentUpgradeR24Test {
    private static PolicySpecR27 basic(Node node){
        return new PolicySpecR27(node,3,PolicySpecR27.Rule.ALWAYS,0,.3,1,false,0,0,null);
    }
    @Test public void oldAndNewExecutablesDoNotInheritEachOthersResults(){
        var d=planted(760);
        try(var cache=new FeatureCacheR27(d)){
            for(String kind:Arrays.asList(KERNEL,TRANSPORT)){
                int path=OrbitFitR24.key(pair(1,2),25);
                var old=OrbitFitR24.policy(kind,3,3,path,true);
                var current=OrbitFitR24.policy(kind,3,3,path);
                assertTrue(enriched(current.ast.op));assertFalse(enriched(old.ast.op));
                assertNotEquals(old.policyHash(),current.policyHash());
                assertTrue(PolicyContractR30.violations(current).toString(),PolicyContractR30.violations(current).isEmpty());
                assertEquals(new FormulaMechanismR24(old).idea,new FormulaMechanismR24(current).idea);
                assertNotEquals(new FormulaMechanismR24(old).strategy,new FormulaMechanismR24(current).strategy);
                assertTrue(CreationBudgetR31.costUnits(old,5000)<CreationBudgetR31.costUnits(current,5000));
                assertTrue(OrbitMemoryR24.bytes(old.ast)<OrbitMemoryR24.bytes(current.ast));
                var prior=SemanticAbiR27.fingerprint(old,1.,cache);
                var updated=SemanticAbiR27.fingerprint(current,1.,cache);
                assertEquals(SemanticAbiR27.CHANGED,SemanticAbiR27.compare(prior,updated).result);
                var preserve=SemanticAbiR27.fingerprint(PolicySpecR27.parse(old.fullJson()),1.,cache);
                assertEquals(SemanticAbiR27.EQUIVALENT,SemanticAbiR27.compare(prior,preserve).result);
                var original=eval(old.ast,cache,3);
                var separated=new double[original.length];
                OrbitMemoryR24.fill(current.ast,d,3,d.draws,d.size(),separated,Cut.LEGACY_BANK,null);
                assertArrayEquals(original,separated,0);
            }
        }
    }
    @Test public void publicAndScopedPredictionsAgreeWithoutLeakingNewOpcodesToOldReaders(){
        var d=ReceiptMatrixR24Test.mixed(840,660,-1,7441);
        var freq=leaf("freq",3,32);
        assertEquals("ACTIVE",RepairCompatibilityR30R1.activeStatus(basic(op("rank",freq))));
        assertEquals("OBSERVE",RepairCompatibilityR30R1.observerStatus(basic(freq)));
        assertTrue(RepairCompatibilityR30R1.requiresNewParser(basic(freq)
                .withSelector(3,PolicySpecR27.Rule.SCORE_QUANTILE,0,.3,null)));
        assertTrue(RepairCompatibilityR30R1.requiresNewParser(basic(freq)
                .withProgram(RuleProgramR24.golden(),.3,null)));
        try(var cache=new FeatureCacheR27(d)){
            for(String op:Arrays.asList(KERNEL,TRANSPORT,MOMENTS,MOVING)){
                var n=OrbitMemoryR24Test.branch(op);
                var spec=basic(PolicyAstR27.op("rank",n));
                assertEquals(RepairCompatibilityR30R1.ACTIVE,RepairCompatibilityR30R1.activeStatus(spec));
                assertEquals(RepairCompatibilityR30R1.OBSERVE,RepairCompatibilityR30R1.observerStatus(spec));
                for(int position:new int[]{2,8}){
                    var a=eval(n,cache,position);
                    try(var b=evalLabeledR24(n,cache,position,d.draws,d.size())){
                        for(int i=0;i<a.length;i++)assertEquals(a[i],b.at(i),0);
                        Arrays.fill(a,3.);
                        var again=eval(n,cache,position);
                        for(int i=0;i<a.length;i++)assertEquals(again[i],b.at(i),0);
                    }
                }
            }
        }
    }
    @Test public void actualDiscoveryLoadsEveryAblationAndRejectsForgedReceipts(){
        var d=planted(5000);
        for(String kind:Arrays.asList(KERNEL,TRANSPORT)){
            try(var f=new FeatureCacheR27(d);var c=new EvalContextR27(f,SplitR27.of(d,null),null)){
                var rows=new LinkedHashMap<String,Object>();
                var budget=paid();
                var spec=propose(c,1,6,kind,budget,rows);
                assertNotNull(spec);assertTrue(enriched(spec.ast.op));
                assertEquals(kind,channel(spec.ast.op));
                assertTrue(admitted(rows,spec,c,1,6,budget));
                var entry=record(c,spec);
                measure(rows,Collections.singletonList(entry),c);
                finish(rows,Collections.emptyList(),c,1);
                ResearchSheetR24.seal(rows);
                var plan=read(rows,KEY+kind);
                var decision=read(rows,PAIR+kind);
                var axes=(List<?>)decision.get("assignmentControls");
                assertEquals(4,axes.size());
                assertEquals(8,((List<?>)decision.get("controls")).size());
                var loaded=reopened(rows);
                var body=ResearchSheetR24.read(loaded,1,d.datasetHash);
                for(String s:Arrays.asList("整列计数","条件矩阵","关闭环路学习","环结构复用","同构历史","预测前示例","关闭切换","不变换坐标","仅用原记忆","越低越好"))
                    assertTrue(body,body.contains(s));
                ResearchSheetR24.moments(new StringBuilder(),plan,decision);
                for(String property:Arrays.asList("mass","deposits","issuedNLL","pairedRows","formal","changes","axes","overlap")){
                    var corrupt=reopened(rows);
                    var data=read(corrupt,KEY+kind);
                    var info=read(read(data,"forward"),"moments");
                    info.put(property,"formal".equals(property)?Boolean.TRUE:Long.valueOf(-2));
                    assertThrows(IllegalStateException.class,()->ResearchSheetR24.moments(new StringBuilder(),data,decision));
                    assertThrows(IllegalStateException.class,()->ResearchSheetR24.read(corrupt,1,d.datasetHash));
                }
                for(String field:Arrays.asList("row","source","target","past","blocks","combined","area","word","all")){
                    var corrupt=reopened(rows);
                    var data=read(corrupt,KEY+kind);
                    var info=read(read(data,"forward"),"moments");
                    var sample=read(read(info,"orbits"),"example");
                    sample.put(field,-1);
                    assertThrows(RuntimeException.class,()->ResearchSheetR24.moments(new StringBuilder(),data,decision));
                }
                var forged=reopened(rows);
                var broken=read(forged,PAIR+kind);
                broken.put("assignmentControls",Arrays.asList(axes.get(0),axes.get(0),axes.get(1),axes.get(3)));
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.moments(new StringBuilder(),plan,broken));
                var wrong=read(forged,KEY+kind);wrong.put("abi",PRIOR_ABI);
                assertThrows(IllegalStateException.class,()->ResearchSheetR24.moments(new StringBuilder(),wrong,decision));
                assertFalse(admitted(forged,spec,c,1,6,budget));
            }
        }
    }
}
