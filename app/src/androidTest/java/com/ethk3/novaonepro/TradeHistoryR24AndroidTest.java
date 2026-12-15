package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import androidx.test.ext.junit.runners.AndroidJUnit4;
import com.ethk3.novaonepro.strategyv2.*;
import java.util.*;
import java.io.File;
import org.junit.Test;
import org.junit.runner.RunWith;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.RealConsentR24AndroidTest.*;

/** Relational audit only. A controlled SU2 issuer and ACT, test-only historical
 * identities and local ledger tables. No release authorization or live order. */
@RunWith(AndroidJUnit4.class)
public class TradeHistoryR24AndroidTest {
    static final String E=OwnerLedgerR24AndroidTest.E,TR=OwnerLedgerR24AndroidTest.T,
            S=OwnerLedgerR24AndroidTest.S,A=OwnerLedgerR24AndroidTest.A,F=OwnerLedgerR24AndroidTest.F,
            O=OwnerLedgerR24AndroidTest.O,H=OwnerLedgerR24AndroidTest.H;
    static final String BASE="202612100302";
    static final long submitted=T+22,committed=T+25,grantAt=T+3,captured=T+15;
    static String h(String k){return HashingSU1.text("controlled: "+k);}
    static FrozenTradeR24 fixture(SQLiteDatabase db)throws Exception{return fixture(db,()->{});}
    static FrozenTradeR24 fixture(SQLiteDatabase db,Runnable beforeConsent)throws Exception{
        ledger(db);
        var a=CohortFinalR24AndroidTest.directoryFixture(db,0,T);
        ExactOriginR24.ensure(db);beforeConsent.run();
        grant(db,ConsentDirectoryR24.page(db,null,RealConsentR24.Route.SU2,"",T+2),grantAt);
        return action(db,a,BASE,TARGET,T,351);
    }
    static FrozenTradeR24 action(SQLiteDatabase db,CertificateSU2.Authority a,String BASE,String TARGET,long T,long id)throws Exception{
        long captured=T+15,committed=T+25;
        String salt=id==351?"":TARGET;
        select(db,RealConsentR24.read(db),a.candidate(),a.certificate,captured,TARGET);
        String version;Map<String,Object> cert;
        try(Cursor c=db.rawQuery("SELECT "+CertificateOriginR24.COLUMNS+" FROM "+CertificateOriginR24.TABLE,null)){
            assertTrue(c.moveToFirst());version=c.getString(0);cert=CertificateOriginR24.decode(c);
        }
        var act=Su2OriginalR24AndroidTest.archivedAct(db,a,TARGET,T+14,T+50000);
        long ord=TargetIssueResolver.sequenceOrdinalSU1(TARGET);
        db.execSQL("INSERT INTO su2_mainline_choice VALUES(?,?,1.0,NULL,'CONTROLLED',?,?)",new Object[]{
                ord,"SU2:"+a.genome,ord-1,T+7});
        Map<String,Object> facts=new TreeMap<>();
        facts.put("choice",OriginBodyR24.one(db,"SELECT * FROM su2_mainline_choice WHERE from_sequence=?",""+ord));
        facts.put("forecast",act.get("forecast"));
        var recipe=new TreeMap<String,Object>();
        recipe.put("contract",MainlineAdapterSU2.CONTRACT);recipe.put("certificate",a.certificate);
        recipe.put("genome",a.genome);recipe.put("program",a.program);recipe.put("target",TARGET);
        recipe.put("position",1L);recipe.put("mask",7L);recipe.put("original",act.get("original"));
        recipe.put("calibration",act.get("calibration"));
        var m=new TreeMap<String,Object>();
        m.put("version",version);m.put("consent",ExactOriginR24.consent(db,TARGET));m.put("facts",facts);
        m.put("format","R24_EXACT_V1");m.put("target",TARGET);m.put("base",BASE);m.put("bundle",BUNDLE);
        m.put("history",h("history"));m.put("candidate",a.candidate());m.put("certificate",a.certificate);
        m.put("structure",a.program);m.put("model",a.program);m.put("artifact",h("artifact"));
        m.put("action",h("action"+salt));m.put("proof","");m.put("position",1);m.put("n1",1);m.put("n2",2);m.put("n3",3);
        m.put("captured",captured);m.put("deadline",T+50000);m.put("mono",50000L);
        m.put("raw",Double.toHexString(.4));m.put("probability",act.get("probability"));
        m.put("evidence",OriginBodyR24.map(cert.get("record")).get("evidence_digest"));
        m.put("selector",MainlineAdapterSU2.CONTRACT);m.put("calibration",act.get("calibration"));
        m.put("scope",CertifiedPredictionR974.exactScopePolicyHash(a.candidate(),a.program,a.program,MainlineAdapterSU2.CONTRACT));
        m.put("recipe",JsonR27.write(recipe));m.put("decision",h("decision"+salt));m.put("contract",h("contract"));
        m.put("compiled",h("compiled"));m.put("build",h("isolated previous build"));m.put("registry",h("isolated previous registry"));
        m.put("authorization","V51AUTH|"+m.get("decision")+"|"+m.get("contract")+"|"+m.get("compiled")+
                "|BET|NONE|"+(T+20)+"|"+V51ChecksumEngine.sha256(m.get("build")+"|"+m.get("registry")+"|"+(T+20)));
        m.put("proof",new FrozenTradeR24(m,cert,id,h("canonical"+salt),committed).expectedProof());
        FrozenTradeR24 t=new FrozenTradeR24(m,cert,id,h("canonical"+salt),committed);
        t.checkScope();LeagueOriginR24.verify(t);
        bind(db,t);
        return t;
    }

    static void bind(SQLiteDatabase db,FrozenTradeR24 t){
        String BASE=t.base,TARGET=t.target;
        long submitted=t.committed-3;
        if(t.trade==351){
            OwnerLedgerR24AndroidTest.fixture(db);
            for(String col:new String[]{"k3_mask","base_issue","candidate_hash","authorized_at","calibrated_p","lane_candidate","v46_lane",
                    "pre_draw_reason_fingerprint","v46_final_contract_hash","contract_decision_id","contract_valid","authorization_valid",
                    "authorized_mode","contract_status","created_at","snapshot_max_issue","trained_until_issue","raw_p","settled",
                    "actual_number","hit","result","pnl","settled_at","settle_time"})
                db.execSQL("ALTER TABLE "+TR+" ADD COLUMN "+col);
        }else{
            for(String table:new String[]{TR,E,F,A,S,O,H}){
                db.execSQL("INSERT INTO "+table+" SELECT * FROM "+table+" ORDER BY rowid LIMIT 1");
                if(table.equals(TR)||table.equals(E)||table.equals(F))
                    db.execSQL("UPDATE "+table+" SET "+(table.equals(TR)?"_id":"trade_id")+
                            "=? WHERE rowid=(SELECT max(rowid) FROM "+table+")",new Object[]{t.trade});
            }
        }
        var m=t.fields;
        db.execSQL("UPDATE "+TR+" SET target_issue=?,position=?,n1=?,n2=?,n3=?,final_p=?,authorization_probability=?,"+
                "authorization_id=?,k3_mask=?,base_issue=?,candidate_hash=?,authorized_at=?,calibrated_p=?,lane_candidate='CONTROLLED_PROBE',"+
                "v46_lane='CONTROLLED_PROBE',pre_draw_reason_fingerprint=?,v46_final_contract_hash=?,contract_decision_id=?,contract_valid=1,"+
                "authorization_valid=1,authorized_mode='BET',contract_status=?,created_at=?,snapshot_max_issue=?,trained_until_issue=?,"+
                "raw_p=.4,settled=0,actual_number=0,hit=0,pnl=0,result='WAIT' WHERE rowid=(SELECT max(rowid) FROM "+TR+")",new Object[]{TARGET,t.position,t.n1,t.n2,t.n3,
                t.probability,t.probability,t.authorization,t.mask,t.base,m.get("compiled"),t.authorized,t.probability,m.get("contract"),
                m.get("contract"),m.get("decision"),ControlledRealContractAuditR922.FORMAL_EXACT_STATUS,submitted,t.base,t.base});
        db.execSQL("UPDATE "+E+" SET target_issue=?,candidate_id=?,model_hash=?,certificate_hash=?,proof_hash=?,recipe_hash=?,"+
                "action_hash=?,authorization_hash=?,committed_at=? WHERE rowid=(SELECT max(rowid) FROM "+E+")",new Object[]{TARGET,t.candidate,t.model,t.certificate,t.proof,
                V51ChecksumEngine.sha256(t.recipe),t.action,t.authorization,t.committed});
        db.execSQL("UPDATE "+F+" SET target_issue=?,candidate_id=?,model_hash=?,certificate_hash=?,calibration_hash=?,selection_hash=?,"+
                "scope_policy_hash=?,selected_hit_p=?,proof_hash=?,action_hash=?,authorization_hash=?,captured_at=?,committed_at=? WHERE rowid=(SELECT max(rowid) FROM "+F+")",
                new Object[]{TARGET,t.candidate,t.model,t.certificate,t.calibration,t.selector,t.scope,t.probability,t.proof,t.action,
                        t.authorization,t.captured,submitted});
        db.execSQL("UPDATE "+A+" SET target_issue=?,decision_id=?,contract_hash=?,authorization_hash=?,artifact_bundle_hash=?,created_at=? WHERE rowid=(SELECT max(rowid) FROM "+A+")",
                new Object[]{TARGET,m.get("decision"),m.get("contract"),t.authorization,m.get("artifact"),submitted});
        db.execSQL("UPDATE "+S+" SET target_issue=?,decision_id=?,position=?,n1=?,n2=?,n3=?,selected_hit_p=?,contract_hash=?,authorization_hash=? WHERE rowid=(SELECT max(rowid) FROM "+S+")",
                new Object[]{TARGET,m.get("decision"),t.position,t.n1,t.n2,t.n3,t.probability,m.get("contract"),t.authorization});
        db.execSQL("UPDATE "+O+" SET target_issue=?,base_issue=?,authorization_hash=?,contract_hash=?,commit_at=?,position=?,n1=?,n2=?,n3=?,"+
                "selected_hit_p=?,record_hash=?,history_hash=? WHERE rowid=(SELECT max(rowid) FROM "+O+")",new Object[]{TARGET,BASE,t.authorization,m.get("contract"),submitted,
                t.position,t.n1,t.n2,t.n3,t.probability,t.record,t.history});
        db.execSQL("UPDATE "+H+" SET target_issue=?,action_hash=? WHERE rowid=(SELECT max(rowid) FROM "+H+")",new Object[]{TARGET,t.action});
        var body=new OriginBodyR24(m);
        String raw=HashingSU1.text(t.authorization);
        String seal=ExactOriginR24.seal(TARGET,t.trade,t.version,t.grant,t.generation,t.proof,t.record,raw,t.committed,body.digest);
        db.execSQL(ExactOriginR24.INSERT,new Object[]{TARGET,t.trade,t.version,t.grant,t.generation,t.proof,t.record,raw,
                t.committed,body.digest,OriginBodyR24.CODEC,body.length,body.bytes,seal,TARGET,t.grant,t.generation,RealConsentR24.ALLOW,
                t.trade,t.proof,t.committed,t.version,t.candidate,t.certificate,t.model,t.committed,t.committed});
        assertEquals(t.trade-350,ExactOriginR24AndroidTest.count(db));
    }
    @Test public void archivedOwnerAfterReopenIsIndependentOfLaterRevocationAndExpiry()throws Exception{
        File file=File.createTempFile("dc03-registered-",".db");
        try{
            FrozenTradeR24 original;
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                original=fixture(db);
                var before=TradeHistoryR24.read(db,TARGET);
                assertTrue(before.reason,before.exact());
                assertEquals(351,before.origin.trade);
                db.execSQL("INSERT INTO r26_certificate_revocation VALUES(?,'ENGINEERING',?)",new Object[]{original.certificate,T+100});
                tx(db,()->RealConsentR24.change(db,null,"",T+200));
            }
            try(SQLiteDatabase db=SQLiteDatabase.openOrCreateDatabase(file,null)){
                var after=TradeHistoryR24.read(db,TARGET);
                assertTrue(after.reason,after.exact());
                assertEquals(original.proof,after.origin.proof);
                assertTrue(after.later,after.later.contains("REVOKED_LATER"));
                assertTrue(after.later,after.later.contains("CONSENT_CHANGED_LATER"));
                assertTrue(after.later,after.later.contains("EXPIRED_LATER"));
                var report=ControlledRealContractAuditR922.captureOriginal(new TradeHistoryR24.Source(db));
                assertTrue(report.summary(),report.passed);assertEquals(1,report.exactSubmitted);
                assertEquals(0,report.exactSettled);assertEquals(1,report.laterChanges.get("REVOKED_LATER").intValue());
            }
        }finally{SQLiteDatabase.deleteDatabase(file);}
    }
    @Test public void everyLedgerOriginalIsNecessaryAndAliasesCannotHideDuplicates()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var t=fixture(db);
            List<String> sqls=new ArrayList<>();
            for(String name:new String[]{TR,E,F,S,A,O,H,ExactOriginR24.TABLE,UnifiedResearchChoiceR932.TABLE})
                sqls.add("DELETE FROM "+name);
            for(String what:new String[]{TR+" SET raw_p=.35",TR+" SET raw_p=NULL",TR+" SET action='HOLD'",TR+" SET action='TRADE',stat_scope='REAL'",
                    TR+" SET stat_scope='SHADOW'",TR+" SET source_type='REPLAY'",TR+" SET k3_mask=11",
                    TR+" SET candidate_hash='wrong'",TR+" SET pre_draw_reason_fingerprint='other'",
                    TR+" SET authorized_at=0",TR+" SET authorization_probability=.9",TR+" SET n2=10",
                    TR+" SET v46_lane='HOLD'",TR+" SET trained_until_issue=target_issue",
                    F+" SET selection_hash='changed'",F+" SET calibration_hash='changed'",F+" SET captured_at=5",
                    F+" SET selected_hit_p=.5",F+" SET model_hash='other'",E+" SET certificate_hash='rotated'",
                    E+" SET trade_id=441",E+" SET authorization_hash='wrong'",E+" SET committed_at=3",
                    E+" SET recipe_hash='rewritten'",S+" SET n3=10",A+" SET decision_id='wrong'",
                    H+" SET action_hash='wrong'",O+" SET history_hash='other'",
                    "app_state SET updated_at=updated_at+1 WHERE state_key LIKE 'R24.REAL.CONSENT.1.EVENT.%'"})
                sqls.add("UPDATE "+what);
            sqls.add("DROP TABLE r26_certificate_revocation");
            sqls.add("INSERT INTO r26_certificate_revocation VALUES('"+t.certificate+"','BAD',0)");
            sqls.add("INSERT INTO "+TR+" SELECT * FROM "+TR);
            sqls.add("INSERT INTO r26_certificate_revocation VALUES('"+t.certificate+"','PRE_COMMIT',"+(T+19)+")");
            for(String sql:sqls){
                db.beginTransaction();
                try{
                    db.execSQL(sql);
                    var result=TradeHistoryR24.read(db,TARGET);
                    assertFalse(sql+" "+result.reason,result.exact());
                }finally{db.endTransaction();}
            }
            var original=TradeHistoryR24.read(db,TARGET);
            assertTrue(original.reason,original.exact());
        }
    }

    @Test public void protocolAuditRejectsSwappedOriginalsEvenWithAnIntactOuterLink()throws Exception{
        try(SQLiteDatabase db=SQLiteDatabase.create(null)){
            var t=fixture(db);
            for(String key:new String[]{"generation","frozen","mask","position","through","raw","checkpoint","table","commitment"}){
                Map<String,Object> forecast=FrozenTradeR24.child(t.facts,"forecast");
                Object prior=forecast.get(key);
                forecast.put(key,prior instanceof Number?((Number)prior).longValue()+1:
                        "raw".equals(key)?Double.toHexString(.3):h("wrong"));
                try{LeagueOriginR24.verify(t);fail(key);}catch(IllegalArgumentException expected){}
                forecast.put(key,prior);
            }
            Map<String,Object> choice=FrozenTradeR24.child(t.facts,"choice");
            var member=choice.put("member_id","SU2:"+h("another"));
            try{LeagueOriginR24.verify(t);fail();}catch(IllegalArgumentException expected){}
            choice.put("member_id",member);
            var c=FrozenTradeR24.child(t.cert,"record");
            for(String key:new String[]{"calibration_a","calibration_b","lower_bound","paired_lower","program_hash","evidence_digest"}){
                var old=c.put(key,key.endsWith("hash")||key.endsWith("digest")?h("other"):Double.toHexString(-5d));
                try{LeagueOriginR24.verify(t);fail(key);}catch(IllegalArgumentException expected){}
                c.put(key,old);
            }
            t.checkScope();LeagueOriginR24.verify(t);
            db.execSQL("DELETE FROM "+ExactOriginR24.TABLE);
            var missing=TradeHistoryR24.read(db,TARGET);
            assertEquals(TradeHistoryR24.State.UNKNOWN,missing.state);
            var report=ControlledRealContractAuditR922.captureOriginal(new TradeHistoryR24.Source(db));
            assertFalse(report.passed);assertEquals(1,report.unknownOriginals);assertEquals(0,report.exactSubmitted);
        }
    }
}
