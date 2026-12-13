package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;

/** Fair delivery of R342 proposals. The two bounded scans share a total
 * allowance of four source decodes. No write occurs in the selector.
 * Generation and the original birth gate publish on the R27 owner. */
public final class TypedFrontierR24 {
    static final String SCAN="r24_typed_scan", STATUS="r24_typed_status", RETRY="r24_typed_retry";
    static final String CHILD="r24_typed_edge", DUP="r24_typed_repeat";
    static final String COMMIT=BuildConfig.SOURCE_COMMIT_R26;
    static final long RETRY_MS=900_000L;

    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SCAN+"(scope TEXT PRIMARY KEY,source_commit TEXT NOT NULL,"
                +"abi TEXT NOT NULL,target TEXT NOT NULL,revision INTEGER NOT NULL,first INTEGER NOT NULL,last INTEGER NOT NULL,"
                +"serial INTEGER NOT NULL,checkpoint TEXT NOT NULL,draft TEXT NOT NULL,ticket TEXT NOT NULL,"
                +"generation INTEGER NOT NULL,updated INTEGER NOT NULL,CHECK((ticket='')=(draft='')))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_typed_last ON "+SCAN+"(source_commit,abi,updated)");
        db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS r24_typed_pending ON "+SCAN+"(ticket) WHERE ticket<>''");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+STATUS+"(scope TEXT NOT NULL,rule TEXT NOT NULL,tries INTEGER NOT NULL,"
                +"mask_turn INTEGER NOT NULL,reason TEXT NOT NULL,created INTEGER NOT NULL,checked INTEGER NOT NULL,"
                +"lane TEXT NOT NULL,generation INTEGER NOT NULL,PRIMARY KEY(scope,rule))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_typed_prior ON "+STATUS+"(checked)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+RETRY+"(source_commit TEXT NOT NULL,abi TEXT NOT NULL,rule TEXT NOT NULL,"
                +"reason TEXT NOT NULL,checked INTEGER NOT NULL,retry_at INTEGER NOT NULL,PRIMARY KEY(source_commit,abi,rule))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_typed_due ON "+RETRY+"(retry_at)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CHILD+"(scope TEXT NOT NULL,ticket TEXT NOT NULL,rule TEXT NOT NULL,"
                +"generation INTEGER NOT NULL,mask INTEGER NOT NULL,mask_turn INTEGER NOT NULL,donor TEXT NOT NULL,"
                +"source_revision INTEGER NOT NULL,parent_a TEXT NOT NULL,parent_b TEXT NOT NULL,"
                +"child TEXT NOT NULL,structure TEXT NOT NULL,body_hash TEXT NOT NULL,proposal TEXT NOT NULL UNIQUE,"
                +"state TEXT NOT NULL,reason TEXT NOT NULL,behavior TEXT NOT NULL,updated INTEGER NOT NULL,"
                +"PRIMARY KEY(scope,child),CHECK(mask BETWEEN 1 AND 14))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_typed_stage ON "+CHILD+"(ticket,state)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_typed_recent ON "+CHILD+"(updated)");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_typed_terminal BEFORE UPDATE ON "+CHILD
                +" WHEN OLD.state<>'WAIT_GATE' OR NEW.state='WAIT_GATE' BEGIN SELECT RAISE(ABORT,'TYPED_GATE_FINAL'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_typed_original BEFORE UPDATE OF scope,ticket,rule,generation,mask,"
                +"mask_turn,donor,source_revision,parent_a,parent_b,child,structure,body_hash,proposal ON "+CHILD
                +" BEGIN SELECT RAISE(ABORT,'TYPED_IDENTITY'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_typed_keep BEFORE DELETE ON "+CHILD
                +" BEGIN SELECT RAISE(ABORT,'TYPED_KEEP'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_typed_no_replace BEFORE INSERT ON "+CHILD+
                " WHEN NEW.state<>'WAIT_GATE' OR EXISTS(SELECT 1 FROM "+CHILD+
                " WHERE (scope=NEW.scope AND child=NEW.child) OR proposal=NEW.proposal)"
                +" BEGIN SELECT RAISE(ABORT,'TYPED_CHILD_CONFLICT'); END");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+DUP+"(scope TEXT NOT NULL,rule TEXT NOT NULL,mask INTEGER NOT NULL,"
                +"child TEXT NOT NULL,original TEXT NOT NULL,reason TEXT NOT NULL,generation INTEGER NOT NULL,"
                +"seen INTEGER NOT NULL,updated INTEGER NOT NULL,PRIMARY KEY(scope,rule,child))");
    }
    // Deliberately expose individual attempts. A raw child count cannot
    // substitute for a verified use, nor can a use grant future eligibility.
    static Map<String,Object> report(SQLiteDatabase db){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("scope","CURRENT_COMMIT_TYPED_TRANSFER_ONLY");
        if(!installed(db)){out.put("state","SCHEMA_PENDING");return out;}
        String[] id={COMMIT,FrozenConfirmationR30.currentSemantics()};
        try{
            String scope="";
            try(Cursor c=db.rawQuery("SELECT scope,target,revision,serial,generation,ticket,checkpoint,draft FROM "
                    +SCAN+" WHERE source_commit=? AND abi=? ORDER BY updated DESC,scope LIMIT 1",id)){
                if(!c.moveToFirst()){out.put("state","NO_OBSERVED_SWEEP");return out;}
                scope=c.getString(0);out.put("scopeHash",scope);out.put("target",c.getString(1));
                out.put("revision",c.getLong(2));out.put("serial",c.getLong(3));out.put("generation",c.getLong(4));
                out.put("state",c.getString(5).isEmpty()?"CHECKPOINTED":"AWAITING_ORIGINAL_GATE");
                out.put("ticket",c.getString(5));out.put("checkpoint",c.getString(6));out.put("draft",c.getString(7));
            }
            List<Map<String,Object>> attempts=new ArrayList<>(),edges=new ArrayList<>(),rejected=new ArrayList<>();
            try(Cursor c=db.rawQuery("SELECT s.rule,s.tries,s.mask_turn,s.reason,s.lane,s.generation,x.retry_at FROM "
                    +STATUS+" s LEFT JOIN "+RETRY+" x ON x.source_commit=? AND x.abi=? AND x.rule=s.rule"
                    +" WHERE s.scope=? ORDER BY s.checked DESC,s.rule LIMIT 16",new String[]{id[0],id[1],scope})){
                while(c.moveToNext()){
                    Map<String,Object> row=new LinkedHashMap<>();
                    row.put("rule",c.getString(0));row.put("tries",c.getLong(1));row.put("maskTurn",c.getLong(2));
                    row.put("outcome",c.getString(3));row.put("lane",c.getString(4));
                    row.put("generation",c.getLong(5));row.put("retryAt",c.isNull(6)?null:c.getLong(6));attempts.add(row);
                }
            }
            try(Cursor c=db.rawQuery("SELECT e.rule,e.child,e.mask,e.parent_a,e.parent_b,e.behavior,e.state,e.reason,"
                    +"e.proposal,u.receipt_hash,e.generation,e.structure FROM "+CHILD+" e LEFT JOIN "
                    +AtomPublicationStoreR31.RULE_USES_R342+" u ON u.proposal_id=e.proposal AND u.rule_id=e.rule"
                    +" AND u.generation=e.generation AND u.child_hash=e.child"
                    +" WHERE e.scope=? ORDER BY e.updated DESC,e.child LIMIT 16",new String[]{scope})){
                while(c.moveToNext()){
                    Map<String,Object> row=new LinkedHashMap<>();
                    row.put("rule",c.getString(0));row.put("child",c.getString(1));row.put("mask",c.getLong(2));
                    row.put("parents",Arrays.asList(c.getString(3),c.getString(4)));row.put("behaviorHash",c.getString(5));
                    row.put("gate",c.getString(6));row.put("reason",c.getString(7));row.put("proposal",c.getString(8));
                    row.put("useReceipt",c.getString(9));row.put("generation",c.getLong(10));
                    row.put("structure",c.getString(11));edges.add(row);
                }
            }
            try(Cursor c=db.rawQuery("SELECT rule,mask,child,original,reason,generation,seen FROM "+DUP
                    +" WHERE scope=? ORDER BY updated DESC,rule,child LIMIT 16",new String[]{scope})){
                while(c.moveToNext()){
                    Map<String,Object> row=new LinkedHashMap<>();
                    row.put("rule",c.getString(0));row.put("mask",c.getLong(1));row.put("child",c.getString(2));
                    row.put("owner",c.getString(3));row.put("reason",c.getString(4));row.put("generation",c.getLong(5));
                    row.put("seen",c.getLong(6));rejected.add(row);
                }
            }
            out.put("recentRuleChecks",attempts);out.put("recentGateLinks",edges);out.put("recentRepeats",rejected);
        }catch(android.database.sqlite.SQLiteException failed){out.put("state","UNAVAILABLE");}
        return out;
    }
    static boolean installed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{SCAN})){
            return c.moveToFirst();
        }
    }
    static void check(boolean ok,String code){
        if(!ok)throw new IllegalStateException("R24_TYPED_"+code);
    }
    static String scope(String abi,String target,long revision,long first,long last){
        return sourceScope(COMMIT,abi,target,revision,first,last);
    }
    static String sourceScope(String commit,String abi,String target,long revision,long first,long last){
        return HashingSU1.fields("RULE_SCAN_R17",commit,abi,target,""+revision,""+first,""+last);
    }
    static final class Segment {
        long high,at;String id="";
        void reset(long top){high=top;at=0;id="";}
        // Old tables constrain the key length, not the characters. Store even
        // damaged text keys losslessly so a rejected row cannot wedge a scan.
        String save(){
            String prefix=high+"|"+at+"|";
            if(id.isEmpty()||id.matches("[0-9a-f]{64}"))return prefix+id;
            StringBuilder b=new StringBuilder(prefix).append('~');
            for(int i=0;i<id.length();i++)b.append(Integer.toHexString(65536+id.charAt(i)),1,5);
            return b.toString();
        }
        void parse(String[] f,int k){
            high=Long.parseLong(f[k]);at=Long.parseLong(f[k+1]);id=f[k+2];
            if(id.startsWith("~")){
                check(id.length()<=513&&id.length()%4==1,"TEXT_KEY");
                StringBuilder b=new StringBuilder();
                for(int i=1;i<id.length();i+=4)b.append((char)Integer.parseInt(id.substring(i,i+4),16));
                id=b.toString();
            }
            check(high>=0&&(id.isEmpty()||id.codePointCount(0,id.length())==64),"SEGMENT");
        }
    }
    static final class Position {
        final Segment old=new Segment(),recent=new Segment();
        long floor,cycle;boolean preferNew;
        String encode(String scope){
            String body=old.save()+'|'+recent.save()+'|'+floor+'|'+cycle+'|'+(preferNew?1:0);
            return body+'|'+HashingSU1.fields("TYPED_R24_1",scope,body);
        }
        void restore(String scope,String value){
            String[] f=value.split("\\|",-1);
            check(f.length==10,"WIDTH");
            old.parse(f,0);recent.parse(f,3);
            floor=Long.parseLong(f[6]);cycle=Long.parseLong(f[7]);preferNew="1".equals(f[8]);
            check(old.high<=floor&&floor<=recent.high&&cycle>=0&&value.equals(encode(scope)),"PROGRESS");
        }
    }

    final String scope,abi,target;
    final long revision,from,through,now;
    final TypedRulePageR17 page;
    final Position pos=new Position();
    final Map<String,Long> stamps=new LinkedHashMap<>();
    final Map<String,Long> tries=new LinkedHashMap<>(),masks=new LinkedHashMap<>(),repeats=new LinkedHashMap<>();
    final Map<String,String> duplicates=new LinkedHashMap<>();
    String lane="",prior="";
    long serial,latest;

    private TypedFrontierR24(String target,long revision,long first,long last,String legacy,long now){
        this.target=target;this.revision=revision;this.from=first;this.through=last;this.now=now;
        abi=FrozenConfirmationR30.currentSemantics();scope=scope(abi,target,revision,first,last);
        page=new TypedRulePageR17(scope,legacy);
    }
    static TypedFrontierR24 read(SQLiteDatabase db,String target,long revision,long first,long last,String legacy,long now){
        if(!AtomPublicationStoreR31.ruleSchemaReadyR342(db,AtomPublicationStoreR31.ruleDdlR342()))return null;
        TypedFrontierR24 q=new TypedFrontierR24(target,revision,first,last,legacy,now);
        if(!q.begin(db))return null;
        if(q.pos.preferNew&&q.recent(db)||q.backlog(db)||!q.pos.preferNew&&q.recent(db)){
            q.pos.preferNew="BACKLOG".equals(q.lane);
            if(q.page.selected!=null)q.checkOwners(db);
            return q;
        }
        return null;
    }

    private boolean begin(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT coalesce(max(rowid),0) FROM "+AtomPublicationStoreR31.RULES_R342,null)){
            check(c.moveToFirst(),"LATEST");latest=c.getLong(0);
            if(latest<=0)return false;
        }
        try(Cursor c=db.rawQuery("SELECT serial,checkpoint,ticket FROM "+SCAN+" WHERE scope=?",new String[]{scope})){
            if(c.moveToFirst()){
                if(!c.getString(2).isEmpty())return false; // the original gate owns the draft
                serial=c.getLong(0);prior=c.getString(1);
                pos.restore(scope,prior);return true;
            }
        }
        pos.old.high=latest;
        if(page.lastId!=null&&page.lastId.matches("[0-9a-f]{64}")&&page.ceiling<=latest){
            pos.old.high=page.ceiling;pos.old.at=page.lastAt;pos.old.id=page.lastId;
            pos.cycle=page.turn(); // only a matching signed R17 cursor is transferable
        }else{
            // A new, later dataset can inherit *order* from the previous
            // completed sweep, never its attribution, eligibility or turn.
            try(Cursor c=db.rawQuery("SELECT scope,checkpoint FROM "+SCAN
                    +" WHERE source_commit=? AND abi=? AND checkpoint<>'' AND first<=? AND last<=?"
                    +" ORDER BY updated DESC,scope LIMIT 1",new String[]{COMMIT,abi,""+from,""+through})){
                if(c.moveToFirst()){
                    Position previous=new Position();previous.restore(c.getString(0),c.getString(1));
                    pos.old.high=Math.min(previous.old.high,latest);pos.old.id=previous.old.id;pos.old.at=previous.old.at;
                    pos.preferNew=previous.preferNew;
                }
            }
        }
        pos.floor=pos.old.high;pos.recent.reset(latest);
        return true;
    }
    private boolean recent(SQLiteDatabase db){
        if(pos.recent.high>pos.floor&&scan(db,pos.recent,pos.floor,"ARRIVAL"))return true;
        pos.floor=pos.recent.high;
        if(latest<=pos.floor)return false;
        pos.recent.reset(latest);
        return scan(db,pos.recent,pos.floor,"ARRIVAL");
    }
    private boolean backlog(SQLiteDatabase db){
        if(scan(db,pos.old,0,"BACKLOG"))return true;
        if(pos.old.id.isEmpty()&&pos.floor==pos.old.high)return false;
        pos.old.reset(pos.floor);
        pos.cycle=Math.addExact(pos.cycle,1);
        return scan(db,pos.old,0,"BACKLOG");
    }
    private boolean scan(SQLiteDatabase db,Segment s,long floor,String name){
        if(s.high<=floor)return false;
        String sql="SELECT r.rule_id,r.canonical,r.created_at,r.dataset_hash,r.source_revision,r.from_ordinal,"
                +"r.through_ordinal,r.shape_hash,a.mask_turn,a.tries FROM "+AtomPublicationStoreR31.RULES_R342+" r"
                +" LEFT JOIN "+RETRY+" x ON x.source_commit=? AND x.abi=r.abi AND x.rule=r.rule_id"
                +" LEFT JOIN "+STATUS+" a ON a.scope=? AND a.rule=r.rule_id"
                +" WHERE r.abi=? AND r.dataset_hash<>? AND r.through_ordinal<? AND r.rowid>? AND r.rowid<=?"
                +" AND (?='' OR r.created_at<? OR (r.created_at=? AND r.rule_id>?))"
                +" AND (x.rule IS NULL OR x.retry_at<=? OR x.checked>?)"
                +" ORDER BY r.created_at DESC,r.rule_id LIMIT 4";
        try(Cursor c=db.rawQuery(sql,new String[]{COMMIT,scope,abi,target,""+from,""+floor,""+s.high,
                s.id,""+s.at,""+s.at,s.id,""+now,""+now})){
            while(c.moveToNext()){
                lane=name;s.at=c.getLong(2);s.id=c.getString(0);stamps.put(s.id,s.at);
                page.ceiling=s.high;
                page.turn=c.isNull(8)?(serial==0&&"BACKLOG".equals(name)?pos.cycle:0):c.getLong(8);
                tries.put(s.id,c.isNull(9)?0L:c.getLong(9));
                masks.put(s.id,page.turn);
                if(page.inspect(db,c,abi,target,from))break;
            }
        }
        return !page.attempts.isEmpty();
    }
    private final Set<String> priorProposals=new HashSet<>();
    static String transfer(String rule,String target,long revision,long from,long through){
        return HashingSU1.fields("R342_RULE_TRANSFER",rule,target,""+revision,""+from,""+through,COMMIT);
    }
    private void checkOwners(SQLiteDatabase db){
        String rule=page.selected.ruleId;
        String run=transfer(rule,target,revision,from,through);
        for(PolicySpecR27 v:page.selected.instantiate(target,from,through,0,page.turn())){
            String hash=v.policyHash();
            try(Cursor c=db.rawQuery("SELECT e.rule,d.seen FROM "+CHILD+" e LEFT JOIN "+DUP
                    +" d ON d.scope=e.scope AND d.child=e.child AND d.rule=? WHERE e.scope=? AND e.child=?",
                    new String[]{page.selected.ruleId,scope,hash})){
                if(c.moveToFirst()){
                    duplicates.put(hash,c.getString(0));repeats.put(hash,c.isNull(1)?0L:c.getLong(1));
                    continue;
                }
            }
            // Earlier versions did not publish edges. Preserve their terminal
            // decisions and the existing unique use even after a source upgrade.
            String proposal=HashingSU1.fields("R342_RULE_PROPOSAL",run,hash);
            try(Cursor c=db.rawQuery("SELECT 1 FROM r30r1_proposal WHERE proposal_id=? UNION ALL SELECT 1 FROM "
                    +AtomPublicationStoreR31.RULE_USES_R342+" WHERE rule_id=? AND dataset_hash=? AND child_hash=? LIMIT 1",
                    new String[]{proposal,rule,target,hash})){
                if(c.moveToFirst()){
                    duplicates.put(hash,rule);priorProposals.add(hash);
                    try(Cursor d=db.rawQuery("SELECT seen FROM "+DUP+" WHERE scope=? AND rule=? AND child=?",
                            new String[]{scope,rule,hash})){
                        repeats.put(hash,d.moveToFirst()?d.getLong(0):0L);
                    }
                }
            }
        }
    }
    List<PolicySpecR27> available(List<PolicySpecR27> raw){
        if(duplicates.isEmpty())return raw;
        List<PolicySpecR27> kept=new ArrayList<>();
        for(PolicySpecR27 v:raw)if(!duplicates.containsKey(v.policyHash()))kept.add(v);
        return Collections.unmodifiableList(kept);
    }

    private void fence(SQLiteDatabase db){
        check(db.inTransaction(),"TX");
        try(Cursor c=db.rawQuery("SELECT serial,checkpoint,ticket FROM "+SCAN+" WHERE scope=?",new String[]{scope})){
            if(!c.moveToFirst())check(serial==0&&prior.isEmpty(),"MISSING_CURSOR");
            else check(serial==c.getLong(0)&&prior.equals(c.getString(1))&&c.getString(2).isEmpty(),"CAS");
        }
    }
    private void status(ResearchWriteQueueR27.Batch b,String rule,int generation,String reason,long turn,boolean bad){
        b.add("INSERT OR REPLACE INTO "+STATUS+" VALUES(?,?,?,?,?,?,?,?,?)",scope,rule,
                Math.addExact(tries.get(rule),1L),turn,reason,stamps.get(rule),now,lane,generation);
        b.add("INSERT OR REPLACE INTO "+RETRY+" VALUES(?,?,?,?,?,?)",COMMIT,abi,rule,
                bad?reason:"CLEARED",now,bad?Math.addExact(now,RETRY_MS):0L);
    }
    private void repeat(ResearchWriteQueueR27.Batch b,PolicySpecR27 p,String owner,int generation){
        String id=page.selected.ruleId;
        String reason=priorProposals.contains(p.policyHash())?"PRIOR_PROPOSAL_OR_USE":id.equals(owner)?"ALREADY_ATTEMPTED":"ANOTHER_RULE_SAME_CHILD";
        b.add("INSERT OR REPLACE INTO "+DUP+" VALUES(?,?,?,?,?,?,?,?,?)",
                scope,id,p.meta.seed,p.policyHash(),owner,reason,generation,Math.addExact(repeats.get(p.policyHash()),1L),now);
    }
    /** A nonempty ticket is serialized into the same evolution snapshot.
     * Only the following original gate transaction may advance its cursor. */
    String stage(ResearchWriteQueueR27.Batch b,int generation,List<PolicySpecR27> variants,
            List<EvolutionLoopR27.Pending> pending){
        String draft=pos.encode(scope);
        String ticket=HashingSU1.fields("TYPED_GATE_R24",scope,""+serial,""+generation,prior,draft,page.next());
        b.guardBefore(db->{fence(db);return 0;});
        int n=0;
        TypedGenerationRuleR342 selected=page.selected;
        for(PolicySpecR27 child:variants){
            String h=child.policyHash();
            check(selected!=null&&selected.parents().equals(child.meta.parents)&&child.meta.generation==generation,"PARENTS");
            String owner=duplicates.get(h);
            if(owner!=null){repeat(b,child,owner,generation);continue;}
            // Object identity distinguishes a proposal from a second factory
            // that happened to build an equivalent program in this batch.
            String proposal=null;
            for(EvolutionLoopR27.Pending p:pending)if(p.spec==child){
                check(proposal==null,"REUSED_OBJECT");proposal=p.researchProposal;
            }
            check(proposal!=null,"UNSTAGED_VARIANT");
            b.add("INSERT INTO "+CHILD+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,'WAIT_GATE','','',?)",
                    scope,ticket,selected.ruleId,generation,child.meta.seed,page.turn(),selected.dataset,selected.revision,
                    child.meta.parents.get(0),child.meta.parents.get(1),h,FormulaIdentityR341.structure(child),
                    StatsR27.sha256(child.fullJson()),proposal,now);
            n++;
        }
        for(Map.Entry<String,String> attempt:page.attempts.entrySet()){
            String id=attempt.getKey();
            if(selected!=null&&id.equals(selected.ruleId)){
                status(b,id,generation,n>0?"WAIT_GATE":variants.isEmpty()?"NO_LEGAL_VARIANT":"DUPLICATE_CHILD",
                        n>0?page.turn():Math.addExact(page.turn(),1),false);
            }else status(b,id,generation,attempt.getValue(),masks.get(id),true);
        }
        int amount=n;
        String open=n==0?"":ticket,committed=n==0?draft:prior;
        b.add("INSERT OR REPLACE INTO "+SCAN+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
                scope,COMMIT,abi,target,revision,from,through,Math.addExact(serial,1L),
                committed,n==0?"":draft,open,generation,now);
        b.guardAfter(db->{
            checkpoint(db,scope,serial+1,committed,open);
            if(amount>0)TypedDeliveryR24.verifyStaged(db,ticket,amount);
            return 0;
        });
        return open;
    }
    static void checkpoint(SQLiteDatabase db,String scope,long serial,String committed,String ticket){
        try(Cursor c=db.rawQuery("SELECT serial,checkpoint,ticket FROM "+SCAN+" WHERE scope=?",new String[]{scope})){
            check(c.moveToFirst()&&serial==c.getLong(0)&&committed.equals(c.getString(1))
                    &&ticket.equals(c.getString(2)),"CHECKPOINT");
        }
    }
}
