package com.ethk3.novaonepro.strategyv2;
import com.ethk3.novaonepro.BuildConfig;
import org.junit.Test;
import java.util.*;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.BoardFieldR24Test.contract;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;
import static com.ethk3.novaonepro.strategyv2.BoardMatrixR24.*;

@SuppressWarnings({"unchecked","rawtypes"})
public class BoardMatrixR24Test {
    @Test public void dynamicDiagnosticUsesTheOriginalSitesAndRejectsCorruptPositions(){
        var d=MatrixContractR24Test.data();
        var p=contract(TRANSPORT,0,0);
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var tr=FusionStudyR30R1.trace(p,c);
            int from=Math.max(c.split.selectFrom,c.split.selectTo-256);
            int used=0,passes=0,scored=0;double sum=0;
            for(int i=from;i<c.split.selectTo;i++){
                if(tr.skipped[i])continue;
                int physical=tr.at(i);
                used|=1<<(physical-1);
                double loss=0;
                for(int j=0;j<10;j++){
                    double e=tr.probabilityRows[i][j]-(d.draws[i][physical-1]==j+1?1:0);
                    loss+=.5*e*e;
                }
                if(!tr.act[i])passes++;
                assertEquals(loss,FusionStudyR30R1.realized(tr,c,i),1e-12);
                sum+=loss;scored++;
            }
            assertTrue(Integer.bitCount(used)>=4);assertTrue(passes>0&&passes<scored);
            for(String kind:MatrixResearchR30R1.STUDENT_KINDS_R31){
                assertTrue(accepts("MATRICES:"+kind,p));
                var t=MatrixResearchR30R1.build(kind,c,p,7);
                MatrixContractR24.verify(t);
                Map body=MatrixContractR24Test.mutable(t);
                var meta=(Map)body.get("details");
                String tape=(String)meta.get(TAPE);
                assertEquals(c.split.selectTo-from,tape.length());
                for(int i=from;i<c.split.selectTo;i++)assertEquals(tr.skipped[i]?0:tr.at(i),site(tape,i-from));
                if("STUDENT_ERROR".equals(kind))assertEquals(sum/scored,((Number)MatrixContractR24Test.values(body,"values",0).get(2)).doubleValue(),1e-12);
                MatrixContractR24Test.reject(t,a->((Map)a.get("details")).put(TAPE,"b"+tape.substring(1)));
                MatrixContractR24Test.reject(t,a->((Map)a.get("details")).put(EXEC,contract(TRANSPORT,0,1).canonical()));
                MatrixContractR24Test.reject(t,a->((Map)a.get("details")).put("position",1));
            }
            var f=compute("R13",c,List.of(p),7);
            var m=(Map<String,Object>)f.get(ActLedgerR24.KEY);
            assertEquals(ABI,m.get("version"));
            assertTrue(chart(f));
            FrozenActR24.reopen(f,c,7);
            ActLedgerR24.requireChart(f,c,7,BuildConfig.SOURCE_COMMIT_R26);
            String tape=(String)m.get(TAPE);
            m.put(TAPE,"0"+tape.substring(1));
            assertFalse(chart(f));
            assertThrows(IllegalArgumentException.class,()->ActLedgerR24.requireChart(f,c,7,BuildConfig.SOURCE_COMMIT_R26));
            m.remove("actEventHash");m.put("actEventHash",StatsR27.sha256(JsonR27.write(m)));
            assertThrows(IllegalArgumentException.class,()->ActLedgerR24.require(m,d.datasetHash,p.policyHash(),7,BuildConfig.SOURCE_COMMIT_R26,c));
        }
    }
    @Test public void adaptivePairKeepsItsOwnForecastAndNeverPoolsDifferentSites(){
        var d=BoardFieldR24Test.moving(1760,950,7,2,4);
        var p=contract(TRANSPORT,0,0);var q=contract(BoardSequenceR24.LINK,0,extend(0,1));
        try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
            var a=FusionStudyR30R1.trace(p,c);var b=FusionStudyR30R1.trace(q,c);
            int disagreement=0,paired=0;
            for(int i=c.split.selectFrom;i<c.split.selectTo;i++){
                if(a.skipped[i]||b.skipped[i])continue;
                if(a.at(i)!=b.at(i))disagreement++;
                paired++;
                int label=d.draws[i][b.at(i)-1];
                assertEquals(FusionStudyR30R1.loss(b.probabilityRows[i],label),FusionStudyR30R1.realized(b,c,i),0.);
            }
            assertTrue(disagreement>0);
            assertEquals(paired,FusionStudyR30R1.pair(p,q,c).n);
            assertNotNull(FusionStudyR30R1.gain(p,q,c).estimate());
            assertNull(FusionStudyR30R1.comparison(List.of(p,q),q,c));
            for(String view:List.of("R08","R12")){
                var f=compute(view,c,List.of(p,q),8);
                assertEquals(List.of(p.policyHash(),q.policyHash(),0),f.get(ActionScopeR24.KEY));
                assertFalse(((List)f.get("points")).isEmpty());
            }
            assertFalse(accepts("OBSERVATORY:R05",p));assertTrue(accepts("OBSERVATORY:R07",q));
            assertFalse(accepts("OBSERVATORY:R07",BoardMoleculeR24.create(p,q).combined));
        }
    }
    @Test public void allMissAndAllHitAreTiesButRescueAndProtectionHaveOppositeSigns(){
        var q=new BoardFieldR24.Ticket();double[] delta=new double[10];int[] truth=new int[10];
        for(int i=0;i<10;i++){truth[i]=i+1;q.masks[i]=1<<((i+1)%10)|1<<((i+2)%10)|1<<((i+3)%10);}
        assertEquals(0,PreferenceDiscoveryR24.regret(q,truth,3,delta));
        assertArrayEquals(new double[10],delta,0.);
        q.masks[7]=128+3;
        assertEquals(1,PreferenceDiscoveryR24.regret(q,truth,3,delta));
        assertEquals(1./9,delta[7],1e-15);assertEquals(-delta[7],delta[3],0.);
        assertEquals(-9,PreferenceDiscoveryR24.regret(q,truth,7,delta));assertEquals(1.,delta[7],1e-15);
        assertEquals(0.,Arrays.stream(delta).sum(),1e-15);
        for(int i=0;i<10;i++)q.masks[i]=1<<i|1<<((i+1)%10)|1<<((i+2)%10);
        assertEquals(0,PreferenceDiscoveryR24.regret(q,truth,3,delta));assertArrayEquals(new double[10],delta,0.);
    }
}
