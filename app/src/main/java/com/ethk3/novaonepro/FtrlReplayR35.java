package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ResearchAdaptiveLearnerStoreR811.Input;
import com.ethk3.novaonepro.ResearchAdaptiveLearnerStoreR811.UpdateResult;
import com.ethk3.novaonepro.ResearchArtifactCodecR811.Artifact;
import java.util.Arrays;
import static com.ethk3.novaonepro.ResearchAdaptiveLearnerStoreR811.*;
import static com.ethk3.novaonepro.SettlementDisputeR35.FTRL;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** FTRL, its reservoirs and calibrated bias are order dependent. A subtraction
 * from the last vector is not an inverse. Start at the last unaffected
 * checkpoint, replay one observation per research turn, then expose a whole
 * replacement lineage. The original B09 events and artifacts stay immutable. */
final class FtrlReplayR35 {
    static final String STEP="r35_ftrl_replay",OLD="v57_research_artifact_r811";
    private static final String EVENTS=RuntimeEventLedgerR926.TABLE_EVENT;
    private static final String DISPUTE=SettlementDisputeR35.TABLE;
    static final AdditiveDomainR35 DOMAIN=new AdditiveDomainR35("FTRL_REPLAY",new String[]{
        "CREATE TABLE "+STEP+"(generation INTEGER NOT NULL,target TEXT NOT NULL,barrier TEXT NOT NULL,"
        +"parent TEXT NOT NULL,pre_hash TEXT NOT NULL,input_hash TEXT NOT NULL,kind TEXT NOT NULL,"
        +"artifact BLOB NOT NULL,post_hash TEXT NOT NULL,receipt TEXT NOT NULL UNIQUE,observed INTEGER NOT NULL,"
        +"PRIMARY KEY(generation,target),CHECK(kind IN('WITHDRAW','REPLAY','NEW')),"
        +"CHECK(length(pre_hash)=64 AND length(post_hash)=64 AND length(input_hash)=64)) WITHOUT ROWID"},
        AdditiveDomainR35.appendOnly(STEP,"generation=NEW.generation AND target=NEW.target"));
    private static void require(boolean condition,String code){
        if(!condition)throw new IllegalStateException("R35_FTRL_"+code);
    }
    private static final String WHERE=" FROM "+EVENTS+" WHERE game_code=? AND source=?"
        +" AND event_type='LEARNED' AND stage='LEARNED_EXACTLY_ONCE'";
    private static String[] args(String target){
        return new String[]{ReleaseManifestR926.GAME_CODE,FTRL,target};
    }
    private static String scalar(SQLiteDatabase db,String sql,String... args){
        try(Cursor c=db.rawQuery(sql,args)){
            return c.moveToFirst()&&!c.isNull(0)?c.getString(0):"";
        }
    }
    private static final class Learned {
        final String id,key,before,after;
        Learned(Cursor c,String target){
            String body=c.getString(0);
            String[] parts=body.split("\\|",5);
            require(parts.length==5&&parts[0].startsWith("learning_identity=")
                    &&parts[1].startsWith("pre_state_hash=")&&parts[2].startsWith("post_state_hash=")
                    &&parts[3].equals("trained_until="+target),"ORIGINAL_PAYLOAD");
            key=parts[0].substring("learning_identity=".length());
            before=parts[1].substring("pre_state_hash=".length());
            after=parts[2].substring("post_state_hash=".length());
            var event=RuntimeEventLedgerR926.Event.replay("",target,"","","LEARNED","LEARNED_EXACTLY_ONCE",
                    RuntimeEventLedgerR926.RANK_LEARNED,body,FTRL,"LEARNED|"+target+"|"+FTRL+"|"+key,c.getLong(4));
            id=event.eventId();
            require(id.equals(c.getString(1))&&event.dedupKey.equals(c.getString(2))&&event.payloadHash.equals(c.getString(3))
                    &&Batch2ContractCoreR926.isSha256(before)&&Batch2ContractCoreR926.isSha256(after)
                    &&Batch2ContractCoreR926.isSha256(key)&&!c.moveToNext(),"ORIGINAL_EVENT");
        }
    }
    private static Learned original(SQLiteDatabase db,String target){
        try(Cursor c=db.rawQuery("SELECT payload_text,event_id,dedup_key,payload_hash,created_at"+WHERE
                +" AND target_issue=? LIMIT 2",args(target))){
            return c.moveToFirst()?new Learned(c,target):null;
        }
    }
    private static String smallest(String a,String b){
        return a.isEmpty()?b:b.isEmpty()||a.compareTo(b)<0?a:b;
    }
    static boolean active(SQLiteDatabase db){
        return SettlementDisputeR35.installed(db)
                &&!"".equals(scalar(db,"SELECT 1 FROM "+DISPUTE+" WHERE learned<>'' LIMIT 1"));
    }
    private static String proof(long generation,String target,String barrier,String parent,String before,
                                String input,String kind,String after){
        return sha256("R35_FTRL_REPLAY_V1|"+generation+"|"+target+"|"+barrier+"|"+parent+"|"+before+"|"
                +input+"|"+kind+"|"+after+"|"+AdaptiveShadowLearnerEngine.UPDATE_RULE);
    }
    private static Artifact decode(byte[] bytes,String hash){
        if(bytes.length==0){require(GENESIS_HASH.equals(hash),"GENESIS");return null;}
        require(ResearchArtifactCodecR811.verify(bytes,hash),"DAMAGED_CHECKPOINT");
        return ResearchArtifactCodecR811.decode(bytes);
    }
    static final class Head {
        final long generation;
        final String first,through,barrier,parent,before;
        final byte[] bytes;
        Head(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT max(seq),min(target) FROM "+DISPUTE+" WHERE learned<>''",null)){
                require(c.moveToFirst()&&!c.isNull(0),"NO_DISPUTE");
                generation=c.getLong(0);first=c.getString(1);
            }
            try(Cursor c=db.rawQuery("SELECT target,barrier,parent,pre_hash,input_hash,kind,artifact,post_hash,receipt"
                    +" FROM "+STEP+" WHERE generation=? ORDER BY target DESC LIMIT 1",new String[]{String.valueOf(generation)})){
                if(c.moveToFirst()){
                    through=c.getString(0);barrier=c.getString(1);parent=c.getString(8);
                    bytes=c.getBlob(6);before=c.getString(7);
                    require(parent.equals(proof(generation,through,barrier,c.getString(2),c.getString(3),c.getString(4),
                            c.getString(5),before)),"HEAD");
                    return;
                }
            }
            through="";
            barrier=scalar(db,"SELECT max(target_issue)"+WHERE+" AND target_issue>=?",args(first));
            var removed=original(db,first);
            require(removed!=null&&first.compareTo(barrier)<=0,"BARRIER");
            before=removed.before;
            if(before.equals(GENESIS_HASH))bytes=new byte[0];
            else try(Cursor c=db.rawQuery("SELECT artifact_blob,trained_until_issue,feature_schema_hash FROM "+OLD
                    +" WHERE artifact_type='FTRL_SHADOW' AND trained_until_issue<? AND artifact_hash=?",
                    new String[]{first,before})){
                require(c.moveToFirst()&&FEATURE_SCHEMA_HASH.equals(c.getString(2)),"PREDECESSOR_ARCHIVED");
                bytes=c.getBlob(0);
                var prior=decode(bytes,before);
                require(prior!=null&&prior.trainedUntilIssue.equals(c.getString(1))&&!c.moveToNext(),"PREDECESSOR");
            }
            parent=sha256("R35_FTRL_BRANCH|"+generation+"|"+removed.id+"|"+before);
        }
        String next(SQLiteDatabase db){
            if(through.isEmpty())return first;
            String learned=scalar(db,"SELECT target_issue"+WHERE+" AND target_issue>? ORDER BY target_issue LIMIT 1",args(through));
            String fresh=nextEligibleR35(db,through);
            return smallest(learned,fresh);
        }
    }
    static String next(SQLiteDatabase db){return new Head(db).next(db);}
    static Artifact load(SQLiteDatabase db,String target){
        Head h=new Head(db);
        if(h.through.compareTo(h.barrier)<0||h.through.compareTo(target)>=0)return null;
        Artifact a=decode(h.bytes,h.before);
        require(a==null||a.trainedUntilIssue.compareTo(target)<0,"FUTURE");
        require(Long.toString(h.generation).equals(scalar(db,"SELECT max(seq) FROM "+DISPUTE+" WHERE learned<>''")),
                "STALE_REPLAY");
        return a;
    }
    private static final class Source {
        final String kind,input,key;
        final Input row;
        Source(SQLiteDatabase db,String target){
            Learned old=original(db,target);
            String withdrawn=scalar(db,"SELECT proof FROM "+DISPUTE+" WHERE target=? AND learned=?",
                    target,old==null?"NONE":old.id);
            if(!withdrawn.isEmpty()){
                require(old!=null,"MISSING_WITHDRAWAL");
                kind="WITHDRAW";key=old.key;row=null;
                input=sha256("WITHDRAW|"+old.id+"|"+withdrawn);
                return;
            }
            row=readInput(db,target);
            require(row!=null,"MISSING_ORIGINAL_INPUT");
            String fingerprint=inputHash(target,row);
            key=Batch2ContractCoreR926.learningKey(V51Repository.GAME_CODE,target,UPDATE_CONTRACT,LABEL_VERSION,fingerprint);
            require(old==null||old.key.equals(key),"INPUT_DRIFT");
            kind=old==null?"NEW":"REPLAY";
            String terminal=scalar(db,"SELECT settlement_hash FROM "+SettlementDisputeR35.TASK
                    +" WHERE target_issue=? AND status='COMPLETED'",target);
            var truth=SettlementTruthR35.read(db,target);
            require(Batch2ContractCoreR926.isSha256(terminal)&&RuntimeEventLedgerR926.hasOriginalReceipt(db,
                    RuntimeEventHooksR926.settlementEventR35(target,terminal,"COMPLETED",truth.hash)),"UNSETTLED");
            try(Cursor c=db.rawQuery("SELECT position,actual_number,n1,n2,n3 FROM "+SettlementDisputeR35.OOS
                    +" WHERE target_issue=?",new String[]{target})){
                require(c.moveToFirst()&&c.getInt(1)==truth.draw.getNumberAtPosition(c.getInt(0))
                        &&truth.draw.openTime==row.drawOpenTime&&row.frozenAt<row.drawOpenTime,"DRAW");
                int mask=AppConfig.buildK3Mask(c.getInt(2),c.getInt(3),c.getInt(4));
                require(Integer.bitCount(mask)==3&&((mask>>(c.getInt(1)-1))&1)==row.label,"LABEL");
            }
            input=sha256("INPUT|"+fingerprint+"|"+terminal+"|"+key+"|"+(old==null?"":old.id));
        }
    }
    static final class Prepared {
        final Head h;
        final Source source;
        final String target,after,receipt;
        final byte[] state;
        final long count;
        Prepared(SQLiteDatabase db,String target){
            require(!db.inTransaction(),"COMPUTE_OUTSIDE_WRITER");
            this.target=target;h=new Head(db);
            require(target.equals(h.next(db))&&!target.isEmpty(),"ORDER");
            source=new Source(db,target);
            Artifact a=decode(h.bytes,h.before);
            if(source.row!=null){
                Input in=source.row;
                var engine=AdaptiveShadowLearnerEngine.restore(a);
                var update=engine.updateAfterSettlement(new AdaptiveShadowLearnerEngine.OosRow(target,
                        in.frozenAt,in.drawOpenTime,true,in.label,in.features));
                require(update.updated,"NOT_UPDATED_"+update.status);
                a=engine.snapshotResearchArtifact();
                require(target.equals(a.trainedUntilIssue),"TRAINED_THROUGH");
                after=ResearchArtifactCodecR811.hash(a);
                state=ResearchArtifactCodecR811.encode(a);
                require(ResearchArtifactCodecR811.verify(state,after),"ENCODING");
            }else{
                after=h.before;state=h.bytes;
            }
            count=a==null?0L:(long)a.fields.get("meta")[0];
            receipt=proof(h.generation,target,h.barrier,h.parent,h.before,source.input,source.kind,after);
        }
        boolean commit(SQLiteDatabase db){
            require(db.inTransaction(),"WRITER");
            Head read=new Head(db);
            if(h.generation!=read.generation||!h.parent.equals(read.parent)||!h.barrier.equals(read.barrier)
                    ||!h.before.equals(read.before)||!Arrays.equals(h.bytes,read.bytes)||!target.equals(read.next(db)))return false;
            Source current=new Source(db,target);
            require(current.input.equals(source.input)&&current.kind.equals(source.kind),"CHANGED");
            db.execSQL("INSERT INTO "+STEP+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{h.generation,target,
                    h.barrier,h.parent,h.before,source.input,source.kind,state,after,receipt,System.currentTimeMillis()});
            if("NEW".equals(source.kind)){
                RuntimeEventHooksR926.learnedWithinTransaction(db,target,FTRL,source.key,h.before,after,target,
                        "contract="+UPDATE_CONTRACT+"|label_version="+LABEL_VERSION+"|input_hash="+inputHash(target,source.row)
                        +"|updates="+count+"|lineage="+receipt);
                var written=original(db,target);
                require(written!=null&&written.key.equals(source.key)&&written.before.equals(h.before)
                        &&written.after.equals(after),"EVENT");
            }
            Head saved=new Head(db);
            require(saved.parent.equals(receipt)&&saved.through.equals(target)&&Arrays.equals(saved.bytes,state)
                    &&after.equals(saved.before),"COMMIT_READBACK");
            return true;
        }
    }
    static UpdateResult update(DbStore store,String requested){
        SQLiteDatabase db=store.readable();
        String due=next(db);
        if(!requested.equals(due))return UpdateResult.fail("R35_REPLAY_WAIT_PREDECESSOR_"+due);
        Prepared p=new Prepared(db,due);
        if(RealtimePressureGateR811.hasActiveCriticalWork())return UpdateResult.fail("YIELD_REALTIME");
        boolean ok=store.coordinatorR36().runAtomicWrite("R811_FTRL_ARTIFACT_B09_ATOMIC",p::commit,false);
        String saved=scalar(db,"SELECT receipt FROM "+STEP+" WHERE generation=? AND target=?",
                String.valueOf(p.h.generation),due);
        if(!p.receipt.equals(saved))return UpdateResult.fail("R35_REPLAY_WAIT_CAS");
        // A recovered re-application is work, never a second learning credit.
        return new UpdateResult(ok&&"NEW".equals(p.source.kind),"R35_FTRL_"+p.source.kind+(ok?"":"_RECOVERED"),
                p.target,p.after,p.count);
    }
}
