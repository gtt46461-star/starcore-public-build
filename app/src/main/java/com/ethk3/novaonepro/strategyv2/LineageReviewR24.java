package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;
import static com.ethk3.novaonepro.strategyv2.LineageContrastR24.WINDOW;
import static com.ethk3.novaonepro.strategyv2.LineageObserverR24.costSeal;

/**
 * Only the background observer visits raw originals. Hash-chained pages
 * survive interruption. A correction invalidates the whole original group.
 * Every declared comparison is evaluated exactly once at the fixed endpoint.
 */
final class LineageReviewR24 {
    static final String PAGE="r31_lineage_page_r24",MARK="r31_lineage_revision_r24",WAIT="r31_lineage_wait_r24";
    static final int STEP=24,PAGES=WINDOW/STEP;
    static void ensure(SQLiteDatabase db){
        boolean migration=!SchemaR27.tableExists(db,MARK)&&!SchemaR27.tableExists(db,PAGE);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+MARK+"(id TEXT PRIMARY KEY,revision INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WAIT+"(id TEXT PRIMARY KEY,revision INTEGER NOT NULL,"+
                "retry_at INTEGER NOT NULL,observed_at INTEGER NOT NULL,reason TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+PAGE+"(id TEXT PRIMARY KEY,task TEXT NOT NULL,"+
                "revision INTEGER NOT NULL,part INTEGER NOT NULL,source_seq INTEGER NOT NULL,previous TEXT NOT NULL,"+
                "observations TEXT NOT NULL,observed_at INTEGER NOT NULL,proof TEXT NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r31_lineage_parts_r24 ON "+PAGE+"(task,revision,part)");
        ResearchDutyR24.protect(db,PAGE);
        if(migration)db.execSQL("INSERT INTO "+MARK+" SELECT task,0 FROM "+SLOT+
                " WHERE NOT EXISTS(SELECT 1 FROM "+CLOSED+" x WHERE x.id=task)");
        if(SchemaR27.tableExists(db,"r27_live_frozen"))db.execSQL("CREATE INDEX IF NOT EXISTS r31_lineage_unpaid_r24 "+
                "ON r27_live_frozen(policy_hash,target_ordinal) WHERE hit<0 AND settled_at=0");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r31_lineage_mark_seq_r24 BEFORE UPDATE ON "+MARK+
                " WHEN NEW.id<>OLD.id OR NEW.revision<>OLD.revision+1 BEGIN SELECT RAISE(ABORT,'R24_LINEAGE_REVISION'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r31_lineage_mark_delete_r24 BEFORE DELETE ON "+MARK+
                " BEGIN SELECT RAISE(ABORT,'R24_LINEAGE_REVISION'); END");
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r31_lineage_mark_reset_r24 BEFORE INSERT ON "+MARK+
                " WHEN NEW.revision<>0 OR EXISTS(SELECT 1 FROM "+MARK+" WHERE id=NEW.id)"+
                " BEGIN SELECT RAISE(ABORT,'R24_LINEAGE_REVISION'); END");
        for(String op:new String[]{"UPDATE","DELETE","INSERT"}){
            String source=op.equals("INSERT")?"NEW":"OLD";
            boolean update=op.equals("UPDATE");
            for(String table:new String[]{"r27_live_frozen","r30_pit_violation"}){
                if(!SchemaR27.tableExists(db,table))continue;
                String sub="SELECT task FROM "+COST+" WHERE id=X.policy_hash||'/'||X.target_ordinal";
                String select=sub.replace("X.",source+".");
                if(update)select+=" UNION SELECT task FROM "+COST+" WHERE id=NEW.policy_hash||'/'||NEW.target_ordinal";
                db.execSQL("CREATE TRIGGER IF NOT EXISTS r31_lineage_"+table+"_"+op+" BEFORE "+op+" ON "+table+
                        " BEGIN UPDATE "+MARK+" SET revision=revision+1 WHERE id IN ("+select+"); END");
            }
        }
    }
    static long revision(SQLiteDatabase db,String task){
        return number(db,"SELECT revision FROM "+MARK+" WHERE id=?",task);
    }
    static String pageId(String task,long revision,int part){return task+"/"+revision+"/"+part;}
    static String pageHash(Window w,long revision,int part,long seq,String prev,String json,long at){
        return hash("R24_LINEAGE_PAGE_1",w.seal,revision,part,seq,prev,json,at);
    }
    static final class Work {
        final Window w;
        final long revision,fence;
        final String task,prior;
        final int part;
        Work(SQLiteDatabase db,Window w){
            this.w=w;task=w.e.task;revision=revision(db,task);
            try(Cursor c=db.rawQuery("SELECT part,source_seq,proof FROM "+PAGE+
                    " WHERE task=? AND revision=? ORDER BY part DESC LIMIT 1",new String[]{task,""+revision})){
                if(!c.moveToFirst()){part=0;fence=ChampionPairR24.fence(db);prior=w.seal;}
                else{part=c.getInt(0)+1;fence=c.getLong(1);prior=c.getString(2);}
            }
        }
        boolean unmodified(SQLiteDatabase db){
            return revision>=0&&revision==revision(db,task)&&fence>=0&&w.installed(db)
                    &&ChampionPairR24.correction(db,fence,w.from,w.to)==0;
        }
        boolean current(SQLiteDatabase db){
            if(!unmodified(db)||number(db,"SELECT 1 FROM "+CLOSED+" WHERE id=?",task)>0)return false;
            String key=pageId(task,revision,part-1);
            if(part>0&&!prior.equals(text(db,"SELECT proof FROM "+PAGE+" WHERE id=?",key)))return false;
            return number(db,"SELECT 1 FROM "+PAGE+" WHERE id=?",pageId(task,revision,part))<0;
        }
        ResearchWriteQueueR27.Batch waitFor(SQLiteDatabase db,String reason,long now){
            var b=new ResearchWriteQueueR27.Batch();
            b.guardBefore(write->revision(write,task)==revision&&w.installed(write)?0:-1);
            b.add("INSERT OR REPLACE INTO "+WAIT+" VALUES(?,?,?,?,?)",task,revision,now+60000,now,reason);
            return b;
        }
    }
    static final class Original {
        final List<Object> value;
        Original(int result,long cpu,double probability,String proof){value=Arrays.asList(result,cpu,probability,proof);}
    }
    static final String ROWS=FreezeReturnR24.SELECT.replace(" FROM r27_live_frozen f ",
            ",k.task,k.cpu_ns,k.freeze_hash,k.seal,t.on_time,EXISTS(SELECT 1 FROM r30_pit_violation i"+
            " WHERE i.policy_hash=f.policy_hash AND i.target_ordinal=f.target_ordinal AND i.source='LIVE') FROM r27_live_frozen f ")+
            " LEFT JOIN "+COST+" k ON k.id=f.policy_hash||'/'||f.target_ordinal"+
            " AND k.experiment=f.policy_hash AND k.ordinal=f.target_ordinal WHERE f.policy_hash=?"+
            " AND f.target_ordinal BETWEEN ? AND ? ORDER BY f.target_ordinal LIMIT 25";
    static final class Page {
        final Work job;
        final Object[][] cells;
        final long start,end;
        int waiting,missing;
        Page(SQLiteDatabase db,Work job,long now){
            this.job=job;
            Window w=job.w;
            start=w.from+(long)STEP*job.part;end=start+STEP-1;
            if(job.part<0||job.part>=PAGES||end>w.to)throw new IllegalArgumentException("R24_LINEAGE_PAGE");
            var labels=SupportRowsR24.labels(db,start,end);
            cells=new Object[STEP][w.e.arms];
            int k=0;
            for(var entry:w.e.programs.unique.entrySet()){
                var spec=entry.getValue().spec;
                String id=key(w.e.task,entry.getKey());
                try(Cursor c=db.rawQuery(ROWS,new String[]{id,""+start,""+end})){
                    while(c.moveToNext()){
                        CooperativeContinuationR26.poll();
                        var fact=new FreezeReturnR24.Fact(c);
                        int i=(int)(fact.f.ordinal-start);
                        if(i<0||i>=STEP||cells[i][k]!=null)throw new IllegalStateException("R24_LINEAGE_DUPLICATE");
                        var d=labels.get(fact.f.issue);
                        var f=fact.f;
                        String bad=null;
                        long cpu=c.getLong(40);
                        String cost=costSeal(w,id,f.ordinal,cpu,fact.freezeHash);
                        if(!f.wellTyped||!id.equals(f.policy)||!LiveInputR24.exact(f.issue,f.ordinal)||!BoardOriginalR24.matches(db,spec,id,f.ordinal,f.pos))
                            bad="IDENTITY";
                        else if(fact.calendar||!"OBSERVER".equals(fact.origin)||fact.registered<w.at||fact.predraw()!=null||
                                c.getLong(43)!=1||c.getLong(44)!=0||!SupportRowsR24.legalHold(spec,fact))bad="PREDRAW";
                        else if(cpu<=0||c.getType(40)!=Cursor.FIELD_TYPE_INTEGER||!w.e.task.equals(c.getString(39))
                                ||!fact.freezeHash.equals(c.getString(41))||!cost.equals(c.getString(42)))bad="COST";
                        else if(fact.verdict==null&&f.hit<0&&f.settled==0){waiting++;bad="PENDING_DRAW_OR_SETTLEMENT";}
                        else if(f.settled>now||d==null||!fact.same(d))bad="OUTCOME";
                        if(bad!=null){cells[i][k]=bad;missing++;continue;}
                        double prob=0;
                        if(f.act==1){
                            double[] p=ProbabilityOriginalR24.decode(f.raw,null,PitGuardR30.PROB_SUM_TOLERANCE);
                            prob=Math.min(1,p[f.a-1]+p[f.b-1]+p[f.c-1]);
                        }
                        var a=new Original(f.act==1?f.hit:LineageContrastR24.HOLD,cpu,prob,
                                hash(id,f.ordinal,fact.proof,fact.verdict.seal,cost,d.hash));
                        cells[i][k]=a.value;
                    }
                }
                for(Object[] row:cells)if(row[k]==null){row[k]="NO_FREEZE";missing++;}
                k++;
            }
        }
        ResearchWriteQueueR27.Batch write(SQLiteDatabase db,long now){
            if(waiting>0)return job.waitFor(db,"WAITING_ORIGINAL_SETTLEMENT:"+waiting,now);
            var b=new ResearchWriteQueueR27.Batch();
            var w=job.w;
            List<Object> data=new ArrayList<>();
            for(Object[] row:cells)data.add(Arrays.asList(row));
            String json=JsonR27.writeCursorR24(data),id=pageId(job.task,job.revision,job.part);
            if(bytes(json)>65536)return job.waitFor(db,"LINEAGE_PAGE_BYTES",now);
            String proof=pageHash(w,job.revision,job.part,job.fence,job.prior,json,now);
            b.guardBefore(write->job.current(write)?0:-1);
            b.add("INSERT INTO "+PAGE+" VALUES(?,?,?,?,?,?,?,?,?)",id,job.task,job.revision,job.part,job.fence,job.prior,json,now,proof);
            b.add("DELETE FROM "+WAIT+" WHERE id=?",job.task);
            b.guardAfter(write->proof.equals(text(write,"SELECT proof FROM "+PAGE+" WHERE id=?",id))&&job.unmodified(write)?0:-1);
            return b;
        }
    }

    static final String KEY="requiredComparisonsR24",PASS="ALL_COMPARISONS_PASS";
    static String seal(Work job,String decision,String details,long now){
        return hash("R24_LINEAGE_ENDPOINT_1",job.w.seal,job.task,job.revision,job.fence,
                job.prior,job.w.from,job.w.to,now,decision,details);
    }
    static final class Comparison {
        final LineageRiskR35.Pair periods=new LineageRiskR35.Pair();
        final LineageContrastR24 tally=new LineageContrastR24();
        final Map<String,Integer> gaps=new TreeMap<>();
        long firstMissing=-1;
        void accept(long ordinal,Object left,Object right){
            periods.add(left,right);
            String fault=left instanceof String?"CHILD:"+left:right instanceof String?"COMPARATOR:"+right:null;
            if(fault!=null){
                if(firstMissing<0)firstMissing=ordinal;
                gaps.put(fault,1+gaps.getOrDefault(fault,0));
            }else tally.add((LineageContrastR24.Arm)left,(LineageContrastR24.Arm)right);
        }
        Map<String,Object> end(Entry e){
            var m=tally.evaluate(e.ticket,e.tests);
            m.put("firstMissing",firstMissing);m.put("gaps",gaps);
            return m;
        }
    }
    static Object arm(Object raw){
        if(raw instanceof String){
            String missing=(String)raw;
            if(missing.isEmpty()||missing.length()>40)throw new IllegalArgumentException("R24_MISSING_CODE");
            return missing;
        }
        if(!(raw instanceof List))throw new IllegalArgumentException("R24_MISSING_CELL");
        var r=(List<?>)raw;
        if(r.size()!=4||!(r.get(0) instanceof Long)||!(r.get(1) instanceof Long)||
                !(r.get(2) instanceof Number)||!(r.get(3) instanceof String)||((String)r.get(3)).length()!=64)
            throw new IllegalArgumentException("R24_BAD_CELL");
        return new LineageContrastR24.Arm(Math.toIntExact((Long)r.get(0)),(Long)r.get(1),JsonR27.num(r.get(2)));
    }
    static final class Evaluation {
        final Work job;
        final LinkedHashMap<String,Comparison> comparisons=new LinkedHashMap<>();
        final String decision,details,proof;
        final long now;
        Evaluation(SQLiteDatabase db,Work job,long now){
            this.job=job;this.now=now;
            if(job.part!=PAGES)throw new IllegalArgumentException("R24_PREMATURE_EVALUATION");
            var e=job.w.e;
            for(String program:e.programs.unique.keySet())
                if(!e.programs.child.key.equals(program))comparisons.put(program,new Comparison());
            var risk=new LineageRiskR35();
            String last=job.w.seal;
            int part=0;
            long first=job.w.from;
            try(Cursor c=db.rawQuery("SELECT part,previous,observations,observed_at,proof,id FROM "+PAGE+
                    " WHERE task=? AND revision=? AND source_seq=? ORDER BY part LIMIT 31",
                    new String[]{job.task,""+job.revision,""+job.fence})){
                while(c.moveToNext()){
                    CooperativeContinuationR26.poll();
                    String json=c.getString(2);
                    long at=c.getLong(3);
                    if(part>=PAGES||part!=c.getLong(0)||!last.equals(c.getString(1))||at<=job.w.at||at>now||
                            !pageId(e.task,job.revision,part).equals(c.getString(5))||bytes(json)>65536||
                            !pageHash(job.w,job.revision,part,job.fence,last,json,at).equals(c.getString(4)))
                        throw new IllegalArgumentException("R24_PAGE_CHAIN");
                    var rows=(List<?>)JsonR27.parseCursorR24(json);
                    if(rows.size()!=STEP)throw new IllegalArgumentException("R24_PAGE_SIZE");
                    for(Object raw:rows){
                        CooperativeContinuationR26.poll();
                        var row=(List<?>)raw;
                        if(row.size()!=e.arms)throw new IllegalArgumentException("R24_PAGE_ARMS");
                        Object child=arm(row.get(0));
                        risk.add(child);
                        int k=1;
                        for(Comparison pair:comparisons.values())pair.accept(first,child,arm(row.get(k++)));
                        first++;
                    }
                    part++;last=c.getString(4);
                }
            }
            if(part!=PAGES||first!=job.w.to+1||!job.prior.equals(last))
                throw new IllegalArgumentException("R24_PAGE_ENDPOINT");
            Map<String,Object> results=new LinkedHashMap<>(),doc=new LinkedHashMap<>();
            boolean absent=!job.w.riskR35,won=true,stable=true;
            for(var cmp:comparisons.entrySet()){
                var m=cmp.getValue().end(e);
                stable&=cmp.getValue().periods.assess(m);
                absent|="INCOMPLETE".equals(m.get("state"));
                won&="PAIRED_ADVANTAGE".equals(m.get("state"));
                m.put("observer",key(e.task,cmp.getKey()));
                results.put(cmp.getKey(),m);
            }
            int roles=0;
            for(var r:e.programs.roles.entrySet())if(!LineageProgramsR24.CHILD.equals(r.getKey())){
                if(!results.containsKey(r.getValue()))throw new IllegalArgumentException("R24_ROLE_OMITTED");
                roles++;
            }
            if(roles!=e.tests||results.size()!=e.arms-1||roles==0)throw new IllegalArgumentException("R24_ROLE_COUNT");
            // Old component-only registrations stay readable. They cannot
            // establish full source removal after the new contract is active.
            if(!e.programs.hasSourceControls()){
                absent=true;
                doc.put("sourceRemovalBlocked","LEGACY_JOINT_READOUT_NO_SURVIVOR_CONTROL");
            }
            won&=risk.assess(doc,stable,job.w.riskR35);
            if(job.w.riskR35)doc.put("riskContract",LineageRiskR35.contract());
            decision=absent?"INCOMPLETE":won?PASS:"NO_UPGRADE";
            doc.put("decision",decision);doc.put("eligibleForQ06",PASS.equals(decision));
            doc.put("genealogicalImprovementVerified",!e.programs.child.spec.meta.parents.isEmpty()&&PASS.equals(decision));
            doc.put("source","FUTURE_OBSERVER_ONLY");doc.put("canIssueCertificate",false);
            doc.put("window",job.w.seal);doc.put("fence",job.fence);doc.put("revision",job.revision);
            doc.put("pages",part);doc.put("last",last);doc.put("registration",e.receipt);
            doc.put("child",e.child);doc.put("family",e.family);doc.put("mechanism",e.programs.mechanism);
            doc.put("selection",e.doc.get("selection"));doc.put("search",e.doc.get("search"));
            doc.put("incumbent",e.doc.get("prior"));doc.put("model",e.doc.get("model"));
            doc.put("parents",e.doc.get("parents"));doc.put("roles",e.programs.roles);
            doc.put("comparisons",results);doc.put("contract",LineageContrastR24.contract());
            details=JsonR27.writeCursorR24(doc);
            if(bytes(details)>MAX_DOC)throw new IllegalArgumentException("R24_LINEAGE_DETAILS_OVERSIZE");
            proof=seal(job,decision,details,now);
        }
        ResearchWriteQueueR27.Batch write(){
            var b=new ResearchWriteQueueR27.Batch();
            var w=job.w;
            b.guardBefore(write->job.current(write)&&w.e.versions(write)?0:-1);
            b.add("INSERT INTO "+CLOSED+" VALUES(?,?,?,?,?,?,?,?,?)",job.task,w.from,w.to,w.seal,job.fence,now,decision,details,proof);
            b.add("DELETE FROM "+WAIT+" WHERE id=?",job.task);
            b.guardAfter(write->proof.equals(checked(write,job,decision,now))?0:-1);
            return b;
        }
    }
    /** Same original chain as at adjudication. Never re-test after adjudication. */
    static String checked(SQLiteDatabase db,Work job,String required,long at){
        if(PASS.equals(required)&&!job.w.riskR35)return null;
        if(job.part!=PAGES||!job.unmodified(db)||!job.w.e.versions(db))return null;
        try(Cursor c=db.rawQuery("SELECT first_ordinal,through_ordinal,window_proof,source_seq,decided_at,decision,details,proof"+
                " FROM "+CLOSED+" WHERE id=? AND length(CAST(details AS BLOB))<=CAST(? AS INTEGER)",
                new String[]{job.task,""+MAX_DOC})){
            if(!c.moveToFirst()||c.getLong(0)!=job.w.from||c.getLong(1)!=job.w.to||
                    !job.w.seal.equals(c.getString(2))||c.getLong(3)!=job.fence||c.getLong(4)<=job.w.at||
                    c.getLong(4)>at||!required.equals(c.getString(5)))return null;
            String proof=seal(job,required,c.getString(6),c.getLong(4));
            return proof.equals(c.getString(7))?proof:null;
        }
    }
    static String current(SQLiteDatabase db,String task,long at){
        if(!exists(db)||task==null)return null;
        long from=number(db,"SELECT first_ordinal FROM "+CLOSED+" WHERE id=? AND decision=?",task,PASS);
        Window w=from<0?null:open(db,from);
        return w!=null&&task.equals(w.e.task)?checked(db,new Work(db,w),PASS,at):null;
    }

    private static ResearchWriteQueueR27.Batch blocked(SQLiteDatabase db,String task,long from,long now,String reason){
        // A damaged contract cannot be replaced or buy another look. Retain
        // the original (including all previously paid pages) for inspection.
        var b=new ResearchWriteQueueR27.Batch();
        String window=text(db,"SELECT proof FROM "+SLOT+" WHERE id=? AND task=?",""+from,task);
        long rev=revision(db,task),fence=ChampionPairR24.fence(db);
        String doc=JsonR27.write(Arrays.asList("UNUSABLE",reason,rev,fence,window));
        b.guardBefore(write->window!=null&&window.equals(text(write,"SELECT proof FROM "+SLOT+" WHERE id=? AND task=?",
                ""+from,task))&&revision(write,task)==rev&&
                number(write,"SELECT 1 FROM "+CLOSED+" WHERE id=?",task)<0?0:-1);
        b.add("INSERT INTO "+CLOSED+" VALUES(?,?,?,?,?,?,?,?,?)",task,from,from+WINDOW-1,window,fence,now,
                "INCOMPLETE",doc,hash("R24_BLOCKED_1",task,window,from,now,doc));
        b.add("DELETE FROM "+WAIT+" WHERE id=?",task);
        return b;
    }
    static ResearchWriteQueueR27.Batch step(SQLiteDatabase db,long now){
        if(!exists(db))return null;
        String latest=RuntimeR27.latestIssue(db);
        if(!TargetIssueResolver.isValid(latest))return null;
        long head=TargetIssueResolver.sequenceOrdinalSU1(latest);
        long from;
        String task;
        try(Cursor c=db.rawQuery("SELECT w.id,w.task FROM "+SLOT+" w LEFT JOIN "+MARK+" m ON m.id=w.task"+
                " LEFT JOIN "+WAIT+" t ON t.id=w.task WHERE w.id<=? AND w.last_ordinal<=?"+
                " AND (t.id IS NULL OR m.revision<>t.revision OR t.retry_at<=? OR t.observed_at>?)"+
                " AND NOT EXISTS(SELECT 1 FROM "+CLOSED+" x WHERE x.id=w.task)"+
                " ORDER BY w.id LIMIT 1",new String[]{""+(head-WINDOW+1),""+head,""+now,""+now})){
            if(!c.moveToFirst())return null;
            from=c.getLong(0);task=c.getString(1);
        }
        Window w=open(db,from);
        if(w==null||!w.e.versions(db))return blocked(db,task,from,now,"CONTRACT_OR_SOURCE_CHANGED");
        Work job=new Work(db,w);
        if(now<=w.at)return job.waitFor(db,"CLOCK",now);
        if(job.revision<0||job.part>PAGES||number(db,"SELECT 1 FROM "+PAGE+" WHERE task=? AND revision<>? LIMIT 1",
                job.task,""+job.revision)>0)return blocked(db,task,from,now,"FROZEN_ORIGINAL_CHANGED");
        if(job.fence<0)return job.waitFor(db,"MISSING_SOURCE_JOURNAL",now);
        if(!job.unmodified(db))return blocked(db,task,from,now,"SOURCE_CORRECTION");
        if(job.part==0){
            // Start only once the last simultaneous cohort has been paid.
            // A genuinely absent freeze is a gap, never a fabricated hold.
            for(String id:w.ids()){
                if(number(db,"SELECT 1 FROM r27_live_frozen WHERE policy_hash=? AND target_ordinal BETWEEN ? AND ?"+
                        " AND hit<0 AND settled_at=0 AND NOT EXISTS(SELECT 1 FROM "+FreezeReturnR24.RESULT+
                        " x WHERE x.policy_hash=r27_live_frozen.policy_hash AND x.target_ordinal=r27_live_frozen.target_ordinal) LIMIT 1",id,""+w.from,""+w.to)>0)
                    return job.waitFor(db,"PENDING_PAYMENT",now);
            }
        }
        try{
            if(job.part<PAGES)return new Page(db,job,now).write(db,now);
            return new Evaluation(db,job,now).write();
        }catch(IllegalArgumentException|ClassCastException|ArithmeticException|IndexOutOfBoundsException bad){
            return blocked(db,task,from,now,"MALFORMED_ORIGINAL:"+bad.getClass().getSimpleName());
        }
    }
    private LineageReviewR24(){}
}
