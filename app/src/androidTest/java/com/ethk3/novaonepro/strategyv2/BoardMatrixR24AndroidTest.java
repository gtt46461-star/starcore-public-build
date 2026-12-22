package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.strategyv2.BoardProgramR24.*;
import static com.ethk3.novaonepro.strategyv2.AtomLedgerR24AndroidTest.apply;

public final class BoardMatrixR24AndroidTest {
    static PolicySpecR27 program(String op,int b){
        return policy(PolicyAstR27.leaf(op,0,b),IdeaFamilyR27.meta(family(op),"GENERATE",1,314,"field"));
    }
    @Test public void supportedCalibrationIsConsumableOnlyAfterItsCommit()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var p=program(TRANSPORT,0);
            var d=GrantR24AndroidTest.schema(db,false,4800);
            db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{p.policyHash(),p.fullJson(),p.meta.idea,1,"",d.datasetHash,"ACTIVE","CONTROL",1,1});
            long rev=ResearchInputPinR30R1.revision(db,d.datasetHash),at=System.currentTimeMillis()-120;
            try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                var f=ResearchObservatoryR30R1.compute("R13",c,Collections.singletonList(p),rev);
                var batch=ResearchObservatoryR30R1.product("R13","CALIBRATION_SUPPORT",c,rev,f,17,at);
                assertTrue(String.valueOf(f.get("reason")),Boolean.TRUE.equals(f.get("usableResearchProduct")));
                int n=((Number)f.get("supportedActCount")).intValue();
                assertTrue(n>=200);
                apply(db,batch);
                String id=(String)f.get("runId");
                assertFalse(ActionScopeR24AndroidTest.load(db,c,p,at-1).sourceRunsR31().contains(id));
                var read=ActionScopeR24AndroidTest.load(db,c,p,at);
                assertTrue(read.isolatedSourcesR341().toString(),read.sourceRunsR31().contains(id));
                System.out.println("BOARD_R13_SYNTHETIC_TRACE supported="+n);
            }
        }
    }
    @Test public void moleculePairReadsTheOriginalTwoBoardsAndRejectsAnAlteredSiteCount()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var a=program(TRANSPORT,0);var b=program(BoardSequenceR24.LINK,extend(0,1));
            var d=ActChangeR24AndroidTest.setup(db,a,false);
            db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{b.policyHash(),b.fullJson(),b.meta.idea,1,"",d.datasetHash,"ACTIVE","CONTROL",1,1});
            long rev=ResearchInputPinR30R1.revision(db,d.datasetHash);
            long at=System.currentTimeMillis()-101;
            var pair=Arrays.asList(a,b);
            try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                var page=ResearchRotationR24.read(db,d.datasetHash,rev,"OBSERVATORY:R07");
                assertEquals(2,page.policies.size());
                var frame=ResearchObservatoryR30R1.compute("R07",c,page.policies,rev);
                var batch=ResearchObservatoryR30R1.product("R07","MOLECULE_SYNERGY",c,rev,frame,17,at);
                apply(db,batch);String id=(String)frame.get("runId");
                assertNotNull(id);
                assertFalse(new ActionScopeR24(db,d,rev,pair,at-1).chosen.containsKey("R07"));
                assertFalse(new ActionScopeR24(db,d,rev,Collections.singletonList(a),at).chosen.containsKey("R07"));
                var found=new ActionScopeR24(db,d,rev,pair,at);
                assertEquals(id,((List<?>)found.audit.get("R07")).get(0));
                var owned=(Map<?,?>)JsonR27.parse(JsonR27.write(frame));
                MoleculeProofR24.validate(db,c,owned);
                var row=MoleculeProofR24.point(owned);
                int n=((Number)row.get("sharedObserved")).intValue();
                assertTrue(n>0);assertEquals(BoardMoleculeR24.ABI,row.get("version"));
                assertTrue(n<=c.split.selectSize());
                var read=ResearchContextR30R1.readForCandidates(db,c,null,pair,at,true);
                if(Boolean.TRUE.equals(frame.get("usableResearchProduct")))
                    assertEquals(read.isolatedSourcesR341().toString(),id,read.moleculeOwnerR24());
                assertNull(read.molecule(1,new StatsR27.SplitMix(202)));
                ((Map)row).put("differentSite",n+1);
                try{MoleculeProofR24.validate(db,c,owned);fail("altered site count");}
                catch(IllegalArgumentException expected){assertTrue(expected.getMessage().contains("differentSite"));}
                db.execSQL("INSERT INTO r30r1_research_measure VALUES(?,'REVOKED','INPUT_INVALIDATION','P','',1,2,0,NULL,NULL,NULL,'{}')",new Object[]{id});
                assertFalse(ResearchContextR30R1.readForCandidates(db,c,null,pair,at,true).sourceRunsR31().contains(id));
                System.out.println("R07_BOARD_CONTROLLED shared="+n+" usable="+frame.get("usableResearchProduct"));
            }
        }
    }
    @Test public void movingStudentsAreReadOnTheirOwnCalendarAlongsideLegacyRecords()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var a=program(TRANSPORT,0);var b=program(BoardSequenceR24.LINK,extend(0,1));
            var d=ActChangeR24AndroidTest.setup(db,a,false);
            db.execSQL("INSERT INTO r27_policy VALUES(?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{b.policyHash(),b.fullJson(),b.meta.idea,1,"",d.datasetHash,"ACTIVE","CONTROL",1,1});
            long rev=ResearchInputPinR30R1.revision(db,d.datasetHash);
            long at=System.currentTimeMillis()-101;
            List<PolicySpecR27> pair=Arrays.asList(a,b);
            try(var cache=new FeatureCacheR27(d);var c=new EvalContextR27(cache,SplitR27.of(d,null),null)){
                assertEquals(0,ResearchRotationR24.read(db,d.datasetHash,rev,"OBSERVATORY:R05").policies.size());
                assertEquals(2,ResearchRotationR24.read(db,d.datasetHash,rev,"OBSERVATORY:R07").policies.size());
                for(String kind:MatrixResearchR30R1.STUDENT_KINDS_R31){
                    var chosen=ResearchRotationR24.read(db,d.datasetHash,rev,"MATRICES:"+kind);
                    var students=chosen.policies;
                    assertTrue(chosen.rejected.toString(),chosen.rejected.isEmpty());
                    assertEquals(kind,1,students.size());assertTrue(root(students.get(0)));
                    var tensor=MatrixResearchR30R1.build(kind,c,students.get(0),rev).scheduledR24(StatsR27.sha256("SITES:"+kind));
                    MatrixContractR24.verify(tensor);
                    var batch=new ResearchWriteQueueR27.Batch();
                    MatrixTensorR30R1.append(batch,tensor,at);apply(db,batch);
                }
                var ids=new HashSet<String>();String calibration=null;
                int supported=-1;
                for(String view:Arrays.asList("R08","R12","R13")){
                    var page=ResearchRotationR24.read(db,d.datasetHash,rev,"OBSERVATORY:"+view);
                    assertEquals(view.equals("R13")?1:2,page.policies.size());
                    var frame=ResearchObservatoryR30R1.compute(view,c,page.policies,rev);
                    String kind=view.equals("R13")?"CALIBRATION_SUPPORT":view.equals("R12")?"FUSION_COMPLEMENTARITY":"BEHAVIOR_DIVERSITY";
                    var batch=ResearchObservatoryR30R1.product(view,kind,c,rev,frame,17,at);
                    apply(db,batch);String run=(String)frame.get("runId");assertTrue(ids.add(run));
                    if("R13".equals(view)){
                        calibration=run;
                        assertTrue(String.valueOf(frame.get("reason")),frame.get("supportedActCount") instanceof Number);
                        supported=((Number)frame.get("supportedActCount")).intValue();
                    }
                    try(var cur=db.rawQuery("SELECT position,first_parent FROM "+ActionScopeR24.FIELD+" WHERE run_id=?",new String[]{run})){
                        assertTrue(cur.moveToFirst());assertEquals(0,cur.getInt(0));assertEquals(page.policies.get(0).policyHash(),cur.getString(1));
                    }
                }
                var legacy=ActChangeR24AndroidTest.original(false);
                String old=ActionScopeR24AndroidTest.publish(db,c,legacy,at,"legacy",true);
                var together=Arrays.asList(a,b,legacy);
                assertTrue(new ActionScopeR24(db,d,rev,together,at-1).chosen.isEmpty());
                var now=new ActionScopeR24(db,d,rev,together,at);
                for(String id:Arrays.asList("R05","R08","R12","R13"))assertTrue(id,now.chosen.containsKey(id));
                assertEquals(old,((List<?>)now.audit.get("R05")).get(0));
                for(String id:Arrays.asList("R08","R12","R13"))assertTrue(ids.contains(((List<?>)now.audit.get(id)).get(0)));
                var separate=new ActionScopeR24(db,d,rev,pair,at);
                assertFalse(separate.chosen.containsKey("R05"));
                assertFalse(new ActionScopeR24(db,d,rev,Collections.singletonList(legacy),at).chosen.containsKey("R13"));
                var result=ResearchContextR30R1.readForCandidates(db,c,null,pair,at+100);
                assertTrue(supported>=0&&supported<200);
                assertFalse(result.sourceRunsR31().contains(calibration));
                assertTrue(ids.remove(calibration));assertEquals(2,ids.size());
                assertTrue(result.isolatedSourcesR341().toString(),result.sourceRunsR31().containsAll(ids));
            }
        }
    }
}
