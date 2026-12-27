package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;
import static com.ethk3.novaonepro.strategyv2.LineageContrastR24.WINDOW;

/**
 * Distinct from R31's champion/previous single-pair observer. An offer
 * fixes the programs before any historical confirmation read. A later
 * scheduler can only allocate the next unopened natural block, once.
 * Rejected offers retain their permanent ticket. No qualification data is
 * written here. The future comparisons spend their own bounded family.
 */
final class LineageLedgerR24 {
    static final String REQUEST="r31_lineage_request_r24",QUEUE="r31_lineage_queue_r24",
            FAIR="r31_lineage_turn_r24",SLOT="r31_lineage_window_r24",CLOSED="r31_lineage_claim_r24",
            COST="r31_lineage_cost_r24",STOP="r31_lineage_stop_r24",STAT="r31_lineage_budget_r24";
    static final String V="R24_MULTIPLE_PARENTS_1";
    static final int MAX_DOC=131072,MAX_OFFERED=128;
    static final long QUOTA=32L<<20;
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+STAT+"(id INTEGER PRIMARY KEY CHECK(id=1),"+
                "used_bytes INTEGER NOT NULL,refused INTEGER NOT NULL,revision INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+REQUEST+"(id TEXT PRIMARY KEY,ticket INTEGER NOT NULL UNIQUE,"+
                "family TEXT NOT NULL,child TEXT NOT NULL,source TEXT NOT NULL,semantic TEXT NOT NULL,"+
                "packet TEXT NOT NULL,at_ms INTEGER NOT NULL,arms INTEGER NOT NULL,comparisons INTEGER NOT NULL,"+
                "state TEXT NOT NULL,body TEXT NOT NULL,receipt TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+QUEUE+"(id TEXT PRIMARY KEY,ticket INTEGER NOT NULL,family TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+FAIR+"(id TEXT PRIMARY KEY,served INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SLOT+"(id INTEGER PRIMARY KEY,task TEXT NOT NULL UNIQUE,"+
                "ticket INTEGER NOT NULL,last_ordinal INTEGER NOT NULL,head TEXT NOT NULL,at_ms INTEGER NOT NULL,"+
                "origin TEXT NOT NULL,alpha_bound REAL NOT NULL,proof TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+STOP+"(id TEXT PRIMARY KEY,reason TEXT NOT NULL,at_ms INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+COST+"(id TEXT PRIMARY KEY,task TEXT NOT NULL,experiment TEXT NOT NULL,"+
                "ordinal INTEGER NOT NULL,cpu_ns INTEGER NOT NULL,freeze_hash TEXT NOT NULL,seal TEXT NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r31_lineage_sequence_r24 ON "+COST+"(task,ordinal,experiment)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CLOSED+"(id TEXT PRIMARY KEY,first_ordinal INTEGER NOT NULL,"+
                "through_ordinal INTEGER NOT NULL,window_proof TEXT NOT NULL,source_seq INTEGER NOT NULL,"+
                "decided_at INTEGER NOT NULL,decision TEXT NOT NULL,details TEXT NOT NULL,proof TEXT NOT NULL)");
        db.execSQL(LiveShadowsR27.PIT_DDL_R30);
        LineageReviewR24.ensure(db);
        for(String table:new String[]{REQUEST,SLOT,COST,STOP,CLOSED})ResearchDutyR24.protect(db,table);
        for(String table:new String[]{REQUEST,SLOT}){
            String col=table.equals(REQUEST)?"ticket":"task";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_distinct BEFORE INSERT ON "+table+
                    " WHEN EXISTS(SELECT 1 FROM "+table+" WHERE "+col+"=NEW."+col+")"+
                    " BEGIN SELECT RAISE(ABORT,'R24_LINEAGE_OCCUPIED'); END");
        }
        db.execSQL("INSERT OR IGNORE INTO "+STAT+" SELECT 1,0,0,0 WHERE NOT EXISTS(SELECT 1 FROM "+REQUEST+")"+
                " AND NOT EXISTS(SELECT 1 FROM "+SLOT+") AND NOT EXISTS(SELECT 1 FROM "+COST+")");
    }
    static boolean exists(SQLiteDatabase db){return SchemaR27.tableExists(db,REQUEST);}
    static String text(SQLiteDatabase db,String sql,String...args){return QualificationGapRepairR30R1.text(db,sql,args);}
    static long number(SQLiteDatabase db,String sql,String...args){
        try(Cursor c=db.rawQuery(sql,args)){
            return c.moveToFirst()&&!c.isNull(0)?c.getLong(0):-1;
        }
    }
    static String key(String task,String program){return hash(V,"OBSERVER",task,program);}
    static String registration(String task,long ticket,String family,String child,String source,String sem,String packet,
                               long at,int total,int tests,String status,String json){
        return hash(V,task,ticket,family,child,source,sem,packet,at,total,tests,status,json);
    }
    static int bytes(String s){return s.getBytes(java.nio.charset.StandardCharsets.UTF_8).length;}
    static void pressure(SQLiteDatabase db){
        db.execSQL("UPDATE "+STAT+" SET refused=refused+1 WHERE id=1");
    }
    static final class Offer {
        final LineageSourceR24 input;
        final String body,family,packet;
        String reason;
        final int arms,tests;
        Offer(LineageSourceR24 x){
            input=x;
            var t=x.t;reason=x.reason;
            packet=StatsR27.sha256(t.json());
            var programs=x.programs;
            family=programs==null?"UNKNOWN":programs.family;
            arms=programs==null?0:programs.unique.size();tests=programs==null?0:programs.roles.size()-1;
            Map<String,Object> doc=new LinkedHashMap<>();
            doc.put("selection",hash(t.selectionProcessR31));doc.put("sourceHead",x.revision);
            doc.put("prior",x.current);doc.put("parents",x.parents);doc.put("model",x.model);
            doc.put("offerTime",t.frozenAt);doc.put("search",x.search);
            doc.put("confirmThrough",PairedEnrollmentR24.n(t.selectionProcessR31,"confirmThrough"));
            doc.put("calendar","EARLIEST_UNCLAIMED_NEXT_COMPLETE_720_BLOCK_BY_LAST_FAMILY_TURN_THEN_TICKET");
            doc.put("groupClaim","OBSERVE_ONLY_NO_QUALIFICATION_OR_REAL_ACCESS");
            if(reason==null&&programs!=null)doc.put(LineageProgramsR24.KEY,programs.document());
            String s=JsonR27.write(doc);
            if(bytes(s)>MAX_DOC){reason="OVERSIZE_CONTRACT";s=JsonR27.write(Collections.singletonMap("hash",hash(s)));}
            body=s;
        }
        String check(SQLiteDatabase db,long at){
            var t=input.t;
            if(reason!=null)return reason;
            if(input.programs==null||arms<2||tests<=0||arms>RuntimeR27.OBSERVE_CAP-2)return "ARM_CAPACITY";
            if(t.frozenAt<=0||t.frozenAt>at||!t.sourceCommit.equals(BuildConfig.SOURCE_COMMIT_R26)||
                    !t.researchSemanticHash.equals(FrozenConfirmationR30.currentSemantics()))return "VERSION_CHANGED";
            if(input.revision<0||input.revision!=SchemaR27.liveSourceRevision(db))return "DATA_CHANGED";
            if(input.parents==null||!input.parents.equals(LineageSourceR24.lineage(db,t.champion.spec(),t.frozenAt)))return "LINEAGE_CHANGED";
            if(input.current==null||!input.current.equals(LineageSourceR24.incumbent(db,at)))return "INCUMBENT_CHANGED";
            if(input.programs.dynamic()&&(input.model==null||!input.model.equals(PairedEnrollmentR24.modelProof(
                    db,input.ref,t.frozenAt,PairedEnrollmentR24.n(t.selectionProcessR31,"confirmThrough")))))return "MODEL_CHANGED";
            if(number(db,"SELECT 1 FROM r30_confirm_read WHERE policy_hash=? AND block_id=? LIMIT 1",
                    t.champion.policyHash,""+t.block)>0)return "CONFIRMATION_ALREADY_READ";
            if(number(db,"SELECT count(*) FROM "+QUEUE)>=MAX_OFFERED)return "WAIT_QUEUE_FULL";
            return "FILED";
        }
        void commit(SQLiteDatabase db,long now){
            var t=input.t;
            if(!exists(db)||number(db,"SELECT 1 FROM "+REQUEST+" WHERE id=?",t.key)>0)return;
            // A previous packet for the same child and dataset/block always wins.
            if(number(db,"SELECT 1 FROM r30_frozen_confirm WHERE task_key=? AND packet_json=? AND state='PENDING'",
                    t.key,t.json())!=1)return;
            long ticket=number(db,"SELECT coalesce(max(ticket),0)+1 FROM "+REQUEST);
            String status=check(db,now);
            String json=status.equals("FILED")?body:JsonR27.write(Arrays.asList(hash(body),input.search));
            int charge=bytes(json)+1024;
            long used=number(db,"SELECT used_bytes FROM "+STAT+" WHERE id=1");
            if(used<0||used+charge>QUOTA||ticket<=0){pressure(db);return;}
            String receipt=registration(t.key,ticket,family,t.champion.policyHash,t.sourceCommit,t.researchSemanticHash,
                    packet,now,arms,tests,status,json);
            db.execSQL("INSERT INTO "+REQUEST+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{t.key,ticket,family,
                    t.champion.policyHash,t.sourceCommit,t.researchSemanticHash,packet,now,arms,tests,status,json,receipt});
            db.execSQL("UPDATE "+STAT+" SET used_bytes=used_bytes+?,revision=revision+1 WHERE id=1",new Object[]{charge});
            if(!status.equals("FILED"))return;
            // Use only the original immutable publication. Its archived version
            // can be opened after the live learner has moved to new weights.
            for(var e:input.programs.unique.entrySet())if(e.getValue().spec.ast.modelPositions!=0&&
                    !FutureModelRegistrationR34.register(db,key(t.key,e.getKey()),input.ref,t.frozenAt)){
                stop(db,t.key,"MODEL_ORIGINAL_UNAVAILABLE",now);return;
            }
            db.execSQL("INSERT INTO "+QUEUE+" VALUES(?,?,?)",new Object[]{t.key,ticket,family});
        }
    }
    static void stop(SQLiteDatabase db,String task,String reason,long at){
        db.execSQL("INSERT INTO "+STOP+" VALUES(?,?,?)",new Object[]{task,reason,at});
        db.execSQL("DELETE FROM "+QUEUE+" WHERE id=?",new Object[]{task});
    }
    static void offer(ResearchWriteQueueR27.Batch batch,SQLiteDatabase ro,EvolutionLoopR27 loop,
                      ModelSurfaceProviderR30.FrozenModelRef ref){
        var task=loop.pendingConfirmation;
        if(task==null||!exists(ro)||task.selectionProcessR31==null||
                number(ro,"SELECT 1 FROM "+REQUEST+" WHERE id=?",task.key)>0)return;
        Offer proposal=new Offer(new LineageSourceR24(ro,task,ref).compile(ro,loop));
        batch.guardAfter(db->{proposal.commit(db,System.currentTimeMillis());return 0;});
    }
    static final class Entry {
        final String task,family,child,receipt,packet,source,sem;
        final long ticket,at;
        final int arms,tests;
        final Map<String,Object> doc;
        final LineageProgramsR24 programs;
        Entry(Cursor c){
            task=c.getString(0);ticket=c.getLong(1);family=c.getString(2);child=c.getString(3);
            source=c.getString(4);sem=c.getString(5);packet=c.getString(6);at=c.getLong(7);
            arms=c.getInt(8);tests=c.getInt(9);String status=c.getString(10),body=c.getString(11);receipt=c.getString(12);
            if(!"FILED".equals(status)||!receipt.equals(registration(task,ticket,family,child,source,sem,packet,
                    at,arms,tests,status,body)))throw new IllegalArgumentException("R24_LINEAGE_RECEIPT");
            doc=MetricEvaluatorR29.map(JsonR27.parse(body));
            programs=LineageProgramsR24.reopen((Map<?,?>)doc.get(LineageProgramsR24.KEY));
            if(!child.equals(programs.child.spec.policyHash())||arms!=programs.unique.size()||tests!=programs.roles.size()-1||
                    !family.equals(programs.family))throw new IllegalArgumentException("R24_LINEAGE_SCOPE");
        }
        double alpha(){return LineageContrastR24.alpha(ticket,tests);}
        boolean sameVersion(){
            return BuildConfig.SOURCE_COMMIT_R26.equals(source)&&FrozenConfirmationR30.currentSemantics().equals(sem);
        }
        boolean versions(SQLiteDatabase db){
            if(!sameVersion()||!Objects.equals(doc.get("parents"),LineageSourceR24.lineage(db,programs.child.spec,PairedEnrollmentR24.n(doc,"offerTime"))))return false;
            if(!programs.dynamic())return true;
            long frozenAt=PairedEnrollmentR24.n(doc,"offerTime"),cut=PairedEnrollmentR24.n(doc,"confirmThrough");
            for(var e:programs.unique.entrySet())if(e.getValue().spec.ast.modelPositions!=0){
                var original=FutureModelRegistrationR34.read(db,key(task,e.getKey()));
                if(doc.get("model")==null||!doc.get("model").equals(PairedEnrollmentR24.modelProof(db,original,frozenAt,cut)))return false;
            }
            return true;
        }
    }
    static Entry read(SQLiteDatabase db,String task){
        try(Cursor c=db.rawQuery("SELECT * FROM "+REQUEST+" WHERE id=? AND state='FILED' AND length(CAST(body AS BLOB))<=CAST(? AS INTEGER)",
                new String[]{task,""+MAX_DOC})){
            if(!c.moveToFirst())return null;
            try{return new Entry(c);}
            catch(IllegalArgumentException|ClassCastException|NullPointerException|IndexOutOfBoundsException bad){return null;}
        }
    }
    private static String firstWaiting(SQLiteDatabase db){
        return text(db,"SELECT q.id FROM "+QUEUE+" q LEFT JOIN "+FAIR+
                " p ON p.id=q.family ORDER BY coalesce(p.served,0),q.ticket,q.id LIMIT 1");
    }
    static long next(long first){return Math.multiplyExact(1L+Math.floorDiv(first,(long)WINDOW),(long)WINDOW);}
    static long block(long ordinal){return Math.floorDiv(ordinal,(long)WINDOW)*WINDOW;}
    private static String priorProof(Entry e,long from,String head,long now){
        return hash(V,e.receipt,e.ticket,e.task,head,now,from,from+WINDOW-1,e.alpha(),e.arms,e.tests,LineageContrastR24.contract());
    }
    static String proof(Entry e,long from,String head,long now){
        return hash("R35_FIXED_LINEAGE_RISK",priorProof(e,from,head,now),LineageRiskR35.contract());
    }
    static final class Window {
        final Entry e;
        final long from,to,at;
        final String head,seal;
        final boolean riskR35;
        Window(Entry e,long from,String head,long now){this(e,from,head,now,true);}
        private Window(Entry e,long from,String head,long now,boolean guarded){
            this.e=e;this.from=from;to=from+WINDOW-1;at=now;this.head=head;riskR35=guarded;
            seal=guarded?proof(e,from,head,at):priorProof(e,from,head,at);
        }
        boolean installed(SQLiteDatabase db){
            return number(db,"SELECT 1 FROM "+SLOT+" WHERE id=? AND task=? AND ticket=? AND last_ordinal=? AND head=?"+
                    " AND at_ms=? AND origin=? AND alpha_bound=? AND proof=? AND NOT EXISTS(SELECT 1 FROM "+STOP+" s WHERE s.id=?)",
                    ""+from,e.task,""+e.ticket,""+to,head,""+at,e.receipt,""+e.alpha(),seal,e.task)==1;
        }
        String[] ids(){
            List<String> list=new ArrayList<>();
            for(String p:e.programs.unique.keySet())list.add(key(e.task,p));
            return list.toArray(new String[0]);
        }
    }
    static Window open(SQLiteDatabase db,long from){
        try(Cursor c=db.rawQuery("SELECT task,head,at_ms FROM "+SLOT+" WHERE id=?",new String[]{""+from})){
            if(!c.moveToFirst())return null;
            Entry e=read(db,c.getString(0));
            if(e==null||!e.sameVersion()||!TargetIssueResolver.isValid(c.getString(1))||c.getLong(2)<e.at||
                    block(from)!=from||TargetIssueResolver.sequenceOrdinalSU1(c.getString(1))>=from||
                    PairedEnrollmentR24.n(e.doc,"confirmThrough")>=from)return null;
            var w=new Window(e,from,c.getString(1),c.getLong(2));
            if(w.installed(db))return w;
            // Keep the old observations available for settlement and audit.
            // They did not reserve the new vetoes before exposure.
            var previous=new Window(e,from,c.getString(1),c.getLong(2),false);
            return previous.installed(db)?previous:null;
        }
    }
    static ResearchWriteQueueR27.Batch schedule(SQLiteDatabase db,long now){
        return schedule(db,now,System::currentTimeMillis);
    }
    static ResearchWriteQueueR27.Batch schedule(SQLiteDatabase db,long now,java.util.function.LongSupplier clock){
        if(!exists(db))return null;
        String task=firstWaiting(db);
        if(task==null)return null;
        String head=RuntimeR27.latestIssue(db);
        long opened=RuntimeR27.latestOpen(db);
        if(!TargetIssueResolver.isValid(head)||opened<=0||now<opened)return null;
        long from=next(StoreR27.registrationOrdinalR24(head,opened,now));
        if(!PairedSupportR27.calendar(from+WINDOW-1)||number(db,"SELECT 1 FROM "+SLOT+" WHERE id=?",""+from)>0)return null;
        var e=read(db,task);
        String current=LineageSourceR24.incumbent(db,now);
        long used=number(db,"SELECT used_bytes FROM "+STAT+" WHERE id=1");
        long reserve=e==null?0:Math.addExact(262144L,WINDOW*768L*e.arms);
        String refusal=e==null?"REQUEST_CORRUPT":!e.sameVersion()?"CONTRACT_VERSION_CHANGED":
                now<e.at?"CLOCK_REVERSED":PairedEnrollmentR24.n(e.doc,"confirmThrough")>=from?"OVERLAP":
                !Objects.equals(current,e.doc.get("prior"))?"CHAMPION_CHANGED":
                !e.versions(db)?"PROGRAM_OR_MODEL_CHANGED":used<0||reserve>QUOTA-used?"NO_RESEARCH_QUOTA":null;
        var b=new ResearchWriteQueueR27.Batch();
        b.guardBefore(write->{
            if(!task.equals(firstWaiting(write))||!head.equals(RuntimeR27.latestIssue(write))
                    ||opened!=RuntimeR27.latestOpen(write)||used!=number(write,"SELECT used_bytes FROM "+STAT+" WHERE id=1")||
                    number(write,"SELECT 1 FROM "+SLOT+" WHERE id=?",""+from)>0)return -1;
            if(refusal!=null)return 0;
            long at=clock.getAsLong();
            return now<=at&&from==next(StoreR27.registrationOrdinalR24(head,opened,at))&&
                    Objects.equals(current,LineageSourceR24.incumbent(write,at))&&e.versions(write)?0:-1;
        });
        if(refusal!=null){
            b.add("INSERT INTO "+STOP+" VALUES(?,?,?)",task,refusal,now);
        }else{
            var w=new Window(e,from,head,now);
            b.add("INSERT INTO "+SLOT+" VALUES(?,?,?,?,?,?,?,?,?)",from,task,e.ticket,w.to,head,now,e.receipt,e.alpha(),w.seal);
            b.add("INSERT INTO "+LineageReviewR24.MARK+" VALUES(?,0)",task);
            b.add("INSERT OR REPLACE INTO "+FAIR+" VALUES(?,?)",e.family,from);
            b.add("UPDATE "+STAT+" SET used_bytes=used_bytes+?,revision=revision+1 WHERE id=1",reserve);
            b.guardAfter(write->w.installed(write)?0:-1);
        }
        b.add("DELETE FROM "+QUEUE+" WHERE id=?",task);
        return b;
    }
    private LineageLedgerR24(){}
}
