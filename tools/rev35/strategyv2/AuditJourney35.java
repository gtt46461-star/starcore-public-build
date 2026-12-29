package com.ethk3.novaonepro.strategyv2;

import com.ethk3.novaonepro.r952.StrictCanonicalJson;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;

/** Long-running synthetic search. Run explicitly, outside the on-device release path. */
public final class AuditJourney35 {
    private static int[][] data(){
        Random rng=new Random(35);
        int[][] rows=new int[4840][10];
        for(int[] row:rows)for(int i=0;i<10;i++){
            int p=rng.nextInt(i+1);row[i]=row[p];row[p]=i+1;
        }
        return rows;
    }
    @Test public void allSearchesRestoreBeforeTheFirstSealedOpening(){
        var raw=data();
        String source=HashingSU1.text(Arrays.deepToString(raw));
        for(var v:CampaignControlsSU1.Variant.values())run(raw,source,v);
        assertEquals(source,HashingSU1.text(Arrays.deepToString(raw)));
    }
    private static void run(int[][] raw,String source,CampaignControlsSU1.Variant control){
        var seen=new LinkedHashSet<String>();
        String checkpoint=null,choice=null;
        long attempts=0,charged=0;
        var outcomes=new TreeMap<String,Integer>();
        for(int turn=0;turn<4096;turn++){
            try(var session=checkpoint==null?new CampaignAuditSessionSU1(raw,source,control,20261229L)
                    :CampaignAuditSessionSU1.restore(raw,source,checkpoint)){
                if(checkpoint!=null)assertEquals(checkpoint,session.checkpoint());
                session.foundry.restoreSeen(seen);
                assertEquals(attempts,session.attempts);
                assertEquals(charged,session.costUnits);
                assertEquals(choice,session.selectedHash());
                if("DONE".equals(session.phase)){
                    var result=session.result();
                    var report=StrictCanonicalJson.readContextObject(result);
                    if(choice==null)assertEquals("NO_CHAMPION",report.get("status"));
                    else{
                        assertEquals(choice,report.get("championHash"));
                        assertEquals(charged,report.get("estimatedCostUnits"));
                        assertEquals(attempts,report.get("attempts"));
                        assertEquals("HISTORICAL_RESEARCH_ONLY_NO_AUTHORITY",report.get("evidenceRole"));
                        assertEquals(1440L,((Map<?,?>)report.get("sealed")).get("opportunities"));
                    }
                    session.advanceForCheckpointR35(new BudgetTokenSU1(60000,1,()->true));
                    assertEquals(result,session.result());assertEquals(checkpoint,session.checkpoint());
                    assertEquals(attempts,(long)outcomes.values().stream().mapToInt(x->x).sum());
                    System.out.println("R35_SYNTHETIC_AUDIT_DONE variant="+control+" attempts="+attempts+
                            " totals="+outcomes+" report="+result);
                    return;
                }
                if("SEALED".equals(session.phase))assertNotNull(choice);
                else assertEquals("SEARCH",session.phase);
                int evaluatedBefore=session.foundry.evaluated;
                session.advanceForCheckpointR35(new BudgetTokenSU1(300000,200000000,null));
                if(session.attempt!=null){
                    var a=session.attempt;attempts++;
                    outcomes.merge(a.result,1,Integer::sum);
                    System.out.println("R35_SYNTHETIC_ATTEMPT variant="+control+" n="+attempts+
                            " genome="+a.genome.key()+" result="+a.result+" units="+a.replayCostUnits+" detail="+a.detail);
                    boolean scored="EVALUATED".equals(a.result);
                    assertTrue(scored||"REJECTED".equals(a.result));
                    assertEquals(evaluatedBefore+(scored?1:0),session.foundry.evaluated);
                    if(!seen.add(a.genome.key())){
                        assertEquals("REJECTED",a.result);
                        assertEquals("SEMANTIC_DUPLICATE",StrictCanonicalJson.readContextObject(a.detail).get("code"));
                        assertNull(a.ranked);
                        assertEquals(0,a.scoutActions);
                        assertEquals(0,a.scoutHits);
                        assertEquals(0L,a.replayCostUnits);
                    }else{
                        long expected=ProgramContractSU1.compile(ProgramTextSU1.parse(a.genome.text)).operationUnits;
                        assertEquals(expected,a.replayCostUnits);
                        assertTrue(expected>0);
                        charged+=expected;
                    }
                    assertEquals(charged,session.costUnits);
                }
                if(choice==null&&session.selectedHash()!=null){
                    assertEquals("SEALED",session.phase);
                    choice=session.selectedHash();
                    System.out.println("R35_FROZEN_BEFORE_HOLDOUT variant="+control+" selected="+choice);
                }
                String next=session.checkpoint();
                assertNotEquals("empty audit progress",checkpoint,next);
                checkpoint=next;
            }
        }
        fail("unfinished "+control+" attempts="+attempts);
    }
}
