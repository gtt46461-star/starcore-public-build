package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.IssueTimelineWriterR30;
import java.io.DataInputStream;
import java.io.DataOutputStream;
import java.io.IOException;

/** Immutable live input extension to the original PIT envelope. The seed is
 * the installed six-component bundle. Its observed publication is the return
 * from the real R932 capture, never an assumed date from the model file. */
final class AnalysisSealR35 {
    static final String TABLE="r35_analysis_binding";
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("LIVE_BINDING",
            new String[]{"CREATE TABLE "+TABLE+"(target TEXT PRIMARY KEY,base TEXT NOT NULL,generation INTEGER NOT NULL,"
            +"request_hash TEXT NOT NULL,history_hash TEXT NOT NULL,envelope_hash TEXT NOT NULL,source_hash TEXT NOT NULL,"
            +"feature_hash TEXT NOT NULL,bundle TEXT NOT NULL,trained_until TEXT NOT NULL,rule TEXT NOT NULL,"
            +"planned INTEGER NOT NULL,actual INTEGER NOT NULL,cutoff INTEGER NOT NULL,deadline INTEGER NOT NULL,"
            +"request_at INTEGER NOT NULL,fetch_at INTEGER NOT NULL,received INTEGER NOT NULL,received_mono INTEGER NOT NULL,"
            +"validated INTEGER NOT NULL,read_at INTEGER NOT NULL,read_mono INTEGER NOT NULL,event_seq INTEGER NOT NULL,"
            +"published INTEGER NOT NULL,published_mono INTEGER NOT NULL,frozen_at INTEGER NOT NULL,frozen_mono INTEGER NOT NULL,"
            +"boot TEXT NOT NULL,depth INTEGER NOT NULL CHECK(depth BETWEEN 24 AND 240),gap TEXT NOT NULL,stop_reason TEXT NOT NULL,"
            +"CHECK(received<=validated AND validated<=read_at AND read_at<frozen_at AND published<frozen_at AND "
            +"frozen_at<=cutoff AND cutoff+1000=deadline AND deadline<=planned+5000 AND deadline<=actual+5000)) WITHOUT ROWID"},
            AdditiveDomainR35.appendOnly(TABLE,"target=NEW.target"));
    final VisibleHistoryR35 source;
    final String bundle,trainedUntil,selection,feature,rule;
    final long published,publishedMono,frozen,frozenMono,expiry;
    private AnalysisSealR35(VisibleHistoryR35 source,String bundle,String until,String selection,long expiry,
            String feature,String rule,long published,long publishedMono,long frozen,long frozenMono){
        this.source=source;this.bundle=bundle;trainedUntil=until;this.selection=selection;
        this.expiry=expiry;this.feature=feature;this.rule=rule;this.published=published;this.publishedMono=publishedMono;
        this.frozen=frozen;this.frozenMono=frozenMono;
    }
    private static final class Rules {
        static final String HASH=V51ChecksumEngine.sha256(ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256+"|"
                +V51BuildManifest.COHORT_ID+"|"+R36AnalysisHistoryPolicyR364.LIVE.binding()+"|"
                +V51PermutationFeatureEngine.schemaHash()+"|"+V51ActionMetaFeatureEngine.featureManifestHash());
    }
    static String rule(){return Rules.HASH;}
    static V51Models.PredictionContext context(V51RuntimeInputR36 input,AnalysisSingleFlightR36.Request r,String bundle){
        return new V51Models.PredictionContext(r.baseIssue,r.targetIssue,r.baseIssue,input.historyHash,
                V51BuildManifest.COHORT_ID,bundle,r.requestAt,input.history.size());
    }
    static String feature(V51RuntimeInputR36 input,AnalysisSingleFlightR36.Request r,String bundle){
        return new V51PermutationFeatureEngine().build(context(input,r,bundle),input.frozenFramesR36()).checksum;
    }
    static AnalysisSealR35 make(VisibleHistoryR35 source,ModelBundleRuntimeR932.Snapshot model,
            String feature,long published,long observed,long wall,long elapsed){
        return new AnalysisSealR35(source,model.hash,model.trainedUntil,model.selectionHash,model.expiresAt,
                feature,rule(),published,observed,wall,elapsed);
    }

    private static void need(boolean ok,String reason){
        if(!ok)throw new IllegalStateException("R35_SEAL_"+reason);
    }
    void verify(AnalysisSingleFlightR36.Request r,V51RuntimeInputR36 input){
        need(r.targetIssue.equals(source.target)&&source.depth==input.history.size()
            &&source.depth>=24&&source.depth<=240&&r.cutoffR35()==source.cutoff,"INPUT_SCOPE");
        need(frozen<=source.cutoff&&source.latest<frozen&&source.readMono<=frozenMono&&r.requestAt<frozen
            &&published>=r.requestAt&&published<frozen&&publishedMono>0&&publishedMono<=frozenMono
            &&LiveWindowR35.stable((frozen-published)-(frozenMono-publishedMono))
            &&LiveWindowR35.stable((frozen-source.readAt)-(frozenMono-source.readMono)),"LATE_INPUT");
        need(bundle.matches("[a-f0-9]{64}")&&feature.matches("[a-f0-9]{64}")&&rule.matches("[a-f0-9]{64}")
            &&(selection.isEmpty()||selection.matches("[a-f0-9]{64}"))&&expiry>frozen
            &&(trainedUntil.isEmpty()||TargetIssueResolver.isValid(trainedUntil)&&TargetIssueResolver.compare(trainedUntil,r.targetIssue)<0),"MODEL_TIME");
        java.util.List<Models.Draw> rows=source.history();
        for(int i=0;i<source.depth;i++){
            Models.Draw d=rows.get(i),used=input.history.get(i);
            need(d.issue.equals(used.issue)&&d.id==used.id&&d.openTime==used.openTime
                &&d.fetchTime==used.fetchTime&&d.sourceLine.equals(used.sourceLine)
                &&java.util.Arrays.equals(d.numbers,used.numbers),"UNGROUNDED_ROW");
        }
    }
    void current(ModelBundleRuntimeR932.Snapshot model,long wall){
        need(model.hash.equals(bundle)&&model.selectionHash.equals(selection)
                &&model.trainedUntil.equals(trainedUntil)&&model.expiresAt==expiry&&wall<expiry
                &&rule.equals(rule()),"MODEL_CHANGED");
    }
    private String state(SQLiteDatabase db,String key){
        try(Cursor c=db.rawQuery("SELECT state_value FROM main."+DbHelper.TABLE_APP_STATE+" WHERE state_key=?",
                new String[]{key})){
            if(!c.moveToFirst()||c.isNull(0))throw new IllegalStateException("R35_SEAL_MODEL_POINTER_MISSING");
            return c.getString(0);
        }
    }
    void checkWriter(SQLiteDatabase db,AnalysisSingleFlightR36.Request r,long wall,long elapsed,boolean replay){
        DOMAIN.require(db);
        need(wall>=frozen&&elapsed>=frozenMono&&wall<expiry
            &&(replay?wall<r.earlyEndR35():wall<=source.cutoff)
            &&LiveWindowR35.stable((wall-frozen)-(elapsed-frozenMono)),"WRITER_EXPIRED");
        need(source.boot.equals(IssueTimelineWriterR30.bootId())&&rule.equals(rule()),"BOOT_OR_RULE");
        String pinned=state(db,"r932_bundle_capture_hash");
        need(r.targetIssue.equals(state(db,"r932_bundle_capture_issue"))
                &&pinned.equals(state(db,ModelBundleManagerR929.STATE_ACTIVE))
                &&(pinned.isEmpty()?V51ArtifactBundleManifest.BUNDLE_HASH:pinned).equals(bundle),"MODEL_POINTER");
        try(Cursor c=db.rawQuery("SELECT issue FROM main.draws ORDER BY issue DESC LIMIT 1",null)){
            need(c.moveToFirst()&&r.baseIssue.equals(c.getString(0)),"TARGET_SUPERSEDED");
        }
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+DrawDependencyInputCP12.SOURCE
                +" WHERE issue=? LIMIT 1",new String[]{r.targetIssue})){
            need(!c.moveToFirst(),"TARGET_OPEN");
        }
        source.recheck(db);
    }
    void bind(SQLiteDatabase db,AnalysisSingleFlightR36.Request r,String history,String encoded,boolean replay){
        if(!replay){
            db.execSQL("INSERT INTO main."+TABLE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{r.targetIssue,r.baseIssue,r.generation,r.requestHash,history,encoded,source.id,
                    feature,bundle,trainedUntil,rule,StageClock.due(r.baseIssue),r.deadlineAt-60000L,
                    source.cutoff,r.earlyEndR35(),r.requestAt,source.fetchStarted(),source.first,source.firstMono(),
                    source.validated(),source.readAt,source.readMono,source.baseEvent(),published,publishedMono,
                    frozen,frozenMono,source.boot,source.depth,source.gap,source.reason});
        }
        try(Cursor c=db.rawQuery("SELECT envelope_hash,feature_hash,source_hash,bundle,frozen_at,depth,rule "
                +"FROM main."+TABLE+" WHERE target=? AND generation=? AND request_hash=? AND history_hash=?",
                new String[]{r.targetIssue,Long.toString(r.generation),r.requestHash,history})){
            need(c.moveToFirst()&&encoded.equals(c.getString(0))&&feature.equals(c.getString(1))
                &&source.id.equals(c.getString(2))&&bundle.equals(c.getString(3))&&frozen==c.getLong(4)
                &&source.depth==c.getInt(5)&&rule.equals(c.getString(6))&&!c.moveToNext(),"CONFLICT");
        }
    }
    /** All feature and model work happens outside the writer. Only immutable
     * input, authority, producer and current row comparisons are repeated. */
    void finalCheck(SQLiteDatabase db,AnalysisSingleFlightR36.Request r,String owner,String encoded,
                    String featureHash,String bundleHash,String contract,long wall,long elapsed){
        need(feature.equals(featureHash)&&bundle.equals(bundleHash),"RUNTIME_MISMATCH");
        checkWriter(db,r,wall,elapsed,true);
        bind(db,r,r.historyHash,encoded,true);
        EngineEvidenceR35.requireAll(db,r,contract);
        try(Cursor c=db.rawQuery("SELECT q.lease_until,a.encoded_hash FROM main."+DbHelper.TABLE_R36_ANALYSIS_REQUEST
                +" q JOIN main."+AnalysisInputEnvelopeR341.TABLE+" a USING(target_issue,generation,request_hash,history_hash)"
                +" WHERE q.target_issue=? AND q.base_issue=? AND q.generation=? AND q.request_hash=? AND q.history_hash=? "
                +"AND q.deadline_at=? AND q.status='RUNNING' AND q.lease_owner=?",
                new String[]{r.targetIssue,r.baseIssue,Long.toString(r.generation),r.requestHash,r.historyHash,
                    Long.toString(r.deadlineAt),owner})){
            need(c.moveToFirst()&&c.getLong(0)>wall&&encoded.equals(c.getString(1))&&!c.moveToNext(),"LOST_OWNER");
        }
    }

    void write(DataOutputStream out)throws IOException{
        out.writeUTF(bundle);out.writeUTF(trainedUntil);out.writeUTF(selection);out.writeLong(expiry);
        out.writeUTF(feature);out.writeUTF(rule);out.writeLong(published);out.writeLong(publishedMono);
        out.writeLong(frozen);out.writeLong(frozenMono);out.writeUTF(source.id);
        byte[] bytes=source.body();out.writeInt(bytes.length);out.write(bytes);
    }
    static AnalysisSealR35 read(DataInputStream in,String owner,String target)throws IOException{
        String bundle=in.readUTF(),until=in.readUTF(),selection=in.readUTF();long expiry=in.readLong();
        String feature=in.readUTF(),rule=in.readUTF();long published=in.readLong(),mono=in.readLong();
        long frozen=in.readLong(),end=in.readLong();String id=in.readUTF();int count=in.readInt();
        if(count<=0||count>AnalysisInputEnvelopeR341.MAX_BYTES||count!=in.available())throw new IOException("R35_SEAL_BOUNDS");
        byte[] bytes=new byte[count];in.readFully(bytes);
        return new AnalysisSealR35(VisibleHistoryR35.decode(bytes,id,owner,target),bundle,until,selection,
                expiry,feature,rule,published,mono,frozen,end);
    }
}
