package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import com.ethk3.novaonepro.DatabaseCoordinator;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MatrixContractR24.*;

/** R02 online observations. No shadow, certificate, amount, selection weight
 * or formal score is written here. An independent read of a committed freeze
 * must itself be sealed before the cutoff. A missed freeze stays missing. */
public final class OnlineStructureR24 {
    private OnlineStructureR24(){}
    static final String TABLE="r24_structure_forecast";
    static final String DDL="CREATE TABLE IF NOT EXISTS "+TABLE+"("
        +"target INTEGER PRIMARY KEY,target_issue TEXT NOT NULL UNIQUE,base_issue TEXT NOT NULL,"
        +"deadline INTEGER NOT NULL,source_revision INTEGER,source_hash TEXT,pre_draw_hash TEXT,prepared_at INTEGER,"
        +"payload TEXT,commit_key TEXT,operation_hash TEXT,reopened_at INTEGER,seal_key TEXT,seal_hash TEXT,"
        +"state TEXT NOT NULL,observed_at INTEGER,label_hash TEXT,score_hash TEXT,scores TEXT)";
    static final String PENDING="CREATE INDEX IF NOT EXISTS r24_structure_pending ON "+TABLE+"(state,target)";
    static final String FREEZE="STRUCTURE_FREEZE",SEAL="STRUCTURE_REOPEN",SCORE="STRUCTURE_RESULT";
    static final String ABI="FORECAST_120_BINARY_V1",ROLE="LIVE_STRUCTURE_ONLY";
    static final int N=120;
    static final long MARGIN=LiveShadowsR27.FREEZE_MARGIN_MS;
    private static String sha(Object object){return StatsR27.sha256(JsonR27.write(object));}
    static boolean exists(SQLiteDatabase db,long target){
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE+" WHERE target=?",new String[]{Long.toString(target)})){
            return c.moveToFirst();
        }
    }
    static final class Freeze {
        final long ordinal,deadline,revision,prepared,schema,visible;
        final String base,issue,source,digest,payload;
        Freeze(ReplayDatasetR27 d,long now,long revision,long schema){
            int n=d.size();
            check(n>=9&&n<=513&&d.rejectedRows==0&&revision>=0&&schema>=0,"STRUCTURE_PREFIX");
            this.base=d.issues[n-1];this.issue=WindowExposureR24.target(d,n);
            ordinal=Math.addExact(d.ordinals[n-1],1);prepared=now;
            deadline=Math.addExact(d.openTimeR31[n-1],60000);
            check(issue!=null&&now<deadline-MARGIN,"STRUCTURE_LATE");
            this.revision=revision;this.schema=schema;source=d.datasetHash;
            double[] probabilities=new double[N];
            List<Integer> available=new ArrayList<>();
            long lastKnown=0;
            for(int a=0;a<StructureStudyR30R1.WINDOWS.length;a++){
                int w=StructureStudyR30R1.WINDOWS[a];
                if(n<w+1||d.ordinals[n-1]-d.ordinals[n-w-1]!=w)continue;
                boolean valid=true;
                for(int j=n-w-1;j<n;j++){
                    if(!d.recordedDrawKnownByR341(j,now)){valid=false;break;}
                }
                if(!valid)continue;
                for(int j=n-w-1;j<n;j++)lastKnown=Math.max(lastKnown,d.knownAtR31[j]);
                double[][] p=StructureStudyR30R1.next(d,n,w);
                check(p!=null,"STRUCTURE_FORECAST");
                for(int pos=0;pos<10;pos++)System.arraycopy(p[pos],0,probabilities,30*a+pos*3,3);
                available.add(w);
            }
            visible=lastKnown;
            check(!available.isEmpty()&&visible>0&&visible<=now,"STRUCTURE_NO_VISIBLE_WINDOW");
            Map<String,Object> out=new LinkedHashMap<>();
            out.put("role",ROLE);out.put("abi",ABI);out.put("producer",BuildConfig.SOURCE_COMMIT_R26);
            out.put("target",ordinal);out.put("issue",issue);out.put("base",base);
            out.put("deadline",deadline);out.put("cutoff",deadline-MARGIN);out.put("prepared",now);
            out.put("latestKnownAt",visible);out.put("revision",revision);out.put("source",source);
            out.put("schema",schema);out.put("available",available);out.put("baseNumbers",d.draws[n-1]);
            out.put("windows",StructureStudyR30R1.WINDOWS);
            out.put("endpoints",Arrays.asList(StructureStudyR30R1.TARGETS));
            out.put("axis","WINDOW_POSITION_ENDPOINT");out.put("p",probabilities);
            payload=JsonR27.write(out);digest=StatsR27.sha256(payload);
        }
        boolean current(SQLiteDatabase db,long now){
            return now>=prepared&&now<deadline-MARGIN&&SchemaR27.liveSourceRevision(db)==revision
                &&SchemaR27.liveSourceSchemaVersion(db)==schema&&LiveShadowsR27.sameDrawHead(db,base,deadline)
                &&absentLabel(db,issue);
        }
        ResearchWriteQueueR27.Batch batch(){
            ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
            b.guardBefore(db->current(db,System.currentTimeMillis())&&!exists(db,ordinal)?0:-1);
            b.add("INSERT INTO "+TABLE+"(target,target_issue,base_issue,deadline,source_revision,source_hash,"
                +"pre_draw_hash,prepared_at,payload,state) VALUES(?,?,?,?,?,?,?,?,?,'FROZEN')",
                ordinal,issue,base,deadline,revision,source,digest,prepared,payload);
            b.guardAfter(db->{
                DatabaseCoordinator.CommitIdentityR31 id=DatabaseCoordinator.activeCommitIdentityR344();
                if(id==null||!"r27-live".equals(id.taskId))return -1;
                db.execSQL("UPDATE "+TABLE+" SET commit_key=?,operation_hash=? WHERE target=? AND pre_draw_hash=? AND commit_key IS NULL",
                    new Object[]{id.commitKey,id.payloadHash,ordinal,digest});
                return changed(db)&&current(db,System.currentTimeMillis())?0:-1;
            });
            return b;
        }
    }

    static boolean absentLabel(SQLiteDatabase db,String issue){
        try(Cursor c=db.rawQuery("SELECT 1 FROM draws WHERE issue=? LIMIT 1",new String[]{issue})){return !c.moveToFirst();}
    }
    static boolean changed(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT changes()",null)){return c.moveToFirst()&&c.getInt(0)==1;}
    }
    static long receipt(SQLiteDatabase db,String key,String hash,String operation){
        if(key==null||hash==null)return -1;
        try(Cursor c=db.rawQuery("SELECT committed_at FROM r31_commit_receipt WHERE commit_key=? AND payload_hash=? "
                +"AND task_id='r27-live' AND operation=?",new String[]{key,hash,"R27_"+operation})){
            return c.moveToFirst()?c.getLong(0):-1;
        }
    }

    static final class Saved {
        final String issue,base,hash,source,payload,key,operation,sealKey,sealHash,state;
        final long target,deadline,revision,prepared,reopened;
        Saved(Cursor c){
            target=c.getLong(0);issue=c.getString(1);base=c.getString(2);deadline=c.getLong(3);
            revision=c.getLong(4);source=c.getString(5);hash=c.getString(6);prepared=c.getLong(7);
            payload=c.getString(8);key=c.getString(9);operation=c.getString(10);
            reopened=c.getLong(11);sealKey=c.getString(12);sealHash=c.getString(13);state=c.getString(14);
        }
        boolean match(Freeze planned){
            return planned.ordinal==target&&planned.source.equals(source)&&planned.payload.equals(payload)
                    &&planned.prepared==prepared&&planned.base.equals(base)&&planned.issue.equals(issue)
                    &&planned.digest.equals(hash)&&planned.deadline==deadline&&planned.revision==revision;
        }
        boolean valid(SQLiteDatabase db,long now,boolean sealed){
            if(payload==null||!StatsR27.sha256(payload).equals(hash))return false;
            long recorded=receipt(db,key,operation,FREEZE);
            if(prepared<=0||recorded<prepared||recorded>=deadline-MARGIN||recorded>now)return false;
            if(!sealed)return "FROZEN".equals(state)&&reopened==0&&sealKey==null;
            long second=receipt(db,sealKey,sealHash,SEAL);
            return !key.equals(sealKey)&&recorded<=reopened&&reopened<=second&&second<=now&&second<deadline-MARGIN;
        }
    }
    static Saved saved(SQLiteDatabase db,long ordinal){
        try(Cursor c=db.rawQuery("SELECT target,target_issue,base_issue,deadline,source_revision,source_hash,"
                +"pre_draw_hash,prepared_at,CASE WHEN length(CAST(payload AS BLOB))<=16384 THEN payload END,"
                +"commit_key,operation_hash,reopened_at,seal_key,seal_hash,state FROM "+TABLE+" WHERE target=?",
                new String[]{Long.toString(ordinal)})){return c.moveToFirst()?new Saved(c):null;}
    }
    static ResearchWriteQueueR27.Batch seal(SQLiteDatabase db,Freeze f,long now){
        Saved item=saved(db,f.ordinal);
        if(item==null||!item.match(f)||!item.valid(db,now,false)||!f.current(db,now))return null;
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        b.guardBefore(tx->{
            Saved reread=saved(tx,f.ordinal);
            return reread!=null&&reread.match(f)&&item.key.equals(reread.key)&&reread.valid(tx,now,false)
                    &&f.current(tx,System.currentTimeMillis())?0:-1;
        });
        b.add("UPDATE "+TABLE+" SET reopened_at=?,state='SEALED' WHERE target=? AND state='FROZEN' AND pre_draw_hash=?",
                now,f.ordinal,f.digest);
        b.guardAfter(tx->{
            DatabaseCoordinator.CommitIdentityR31 id=DatabaseCoordinator.activeCommitIdentityR344();
            if(id==null||!"r27-live".equals(id.taskId)||item.key.equals(id.commitKey))return -1;
            tx.execSQL("UPDATE "+TABLE+" SET seal_key=?,seal_hash=? WHERE target=? AND state='SEALED' AND seal_key IS NULL",
                    new Object[]{id.commitKey,id.payloadHash,f.ordinal});
            return changed(tx)&&f.current(tx,System.currentTimeMillis())?0:-1;
        });
        return b;
    }

    static final class Label {
        final String issue,hash;
        final long ordinal,open,seen;
        final int[] values=new int[10];
        Label(Cursor c){
            issue=c.getString(0);ordinal=TargetIssueResolver.sequenceOrdinalSU1(issue);
            open=c.getLong(1);seen=c.getLong(2);
            int mask=0;
            for(int i=0;i<10;i++){
                int v=c.getInt(i+3);check(v>=1&&v<=10,"STRUCTURE_LABEL");
                mask|=1<<(v-1);values[i]=v;
            }
            check(mask==1023,"STRUCTURE_VALUES");
            hash=sha(Arrays.asList(issue,ordinal,open,seen,values));
        }
    }
    static Label label(SQLiteDatabase db,String issue){
        try(Cursor c=db.rawQuery("SELECT issue,open_time,first_seen_at,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 "
                +"FROM draws WHERE issue=? AND dirty=0",new String[]{issue})){
            return c.moveToFirst()?new Label(c):null;
        }
    }
    static void equalFrame(Object a,Object b){equal(JsonR27.write(a),JsonR27.write(b),"STRUCTURE_PAYLOAD");}
    static Map<String,Object> score(Saved item,Label label){
        check(item.payload!=null&&StatsR27.sha256(item.payload).equals(item.hash),"STRUCTURE_DIGEST");
        Map<?,?> frame=map(JsonR27.parse(item.payload));
        equal(ROLE,frame.get("role"),"STRUCTURE_ROLE");equal(ABI,frame.get("abi"),"STRUCTURE_ABI");
        equal(item.issue,label.issue,"STRUCTURE_TARGET");equal(item.issue,frame.get("issue"),"STRUCTURE_ISSUE");
        equal(item.base,frame.get("base"),"STRUCTURE_BASE");
        equal(item.source,frame.get("source"),"STRUCTURE_DATASET");
        equal(item.issue,TargetIssueResolver.next(item.base).targetIssue,"STRUCTURE_SUCCESSOR");
        check(item.target==label.ordinal&&item.deadline==label.open&&item.target==number(frame.get("target"))
            &&item.prepared==number(frame.get("prepared"))&&item.deadline==number(frame.get("deadline"))
            &&item.deadline-MARGIN==number(frame.get("cutoff"))&&item.revision==number(frame.get("revision"))
            &&number(frame.get("latestKnownAt"))>0&&number(frame.get("latestKnownAt"))<=item.prepared,"STRUCTURE_TIME");
        equalFrame(frame.get("windows"),StructureStudyR30R1.WINDOWS);
        equalFrame(frame.get("endpoints"),Arrays.asList(StructureStudyR30R1.TARGETS));
        List<?> p=list(frame.get("p")),prior=list(frame.get("baseNumbers")),available=list(frame.get("available"));
        check(p.size()==N&&prior.size()==10&&available.size()>0&&available.size()<=4,"STRUCTURE_AXIS");
        List<Object> residual=new ArrayList<>(),loss=new ArrayList<>(),nullLoss=new ArrayList<>();
        int keep=0;
        for(int i=0;i<N;i++){
            int window=StructureStudyR30R1.WINDOWS[i/30],pos=i/3%10,endpoint=i%3;
            double probability=real(p.get(i));
            if(!available.contains((long)window)){
                check(probability==0,"STRUCTURE_UNAVAILABLE");
                residual.add(null);loss.add(null);nullLoss.add(null);continue;
            }
            check(probability>0&&probability<1,"STRUCTURE_PROBABILITY");
            int y=endpoint==0?label.values[pos]%2:endpoint==1?(label.values[pos]>5?1:0):
                (number(prior.get(pos))==label.values[pos]?1:0);
            double e=y-probability,base=y-StructureStudyR30R1.baseline(endpoint);
            residual.add(e);loss.add(e*e);nullLoss.add(base*base);keep++;
        }
        check(keep==30*available.size(),"STRUCTURE_AVAILABLE_COUNT");
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("preDrawHash",item.hash);result.put("issue",item.issue);result.put("target",item.target);
        result.put("role",ROLE);result.put("labelHash",label.hash);result.put("producer",frame.get("producer"));
        result.put("n",keep);result.put("residual",residual);
        result.put("brier",loss);result.put("baselineBrier",nullLoss);
        return result;
    }

    static ResearchWriteQueueR27.Batch resolve(SQLiteDatabase db,Label label,long now){
        if(label==null||label.open<=0||now<label.open||label.seen<label.open||label.seen>now)return null;
        Saved item=saved(db,label.ordinal);
        ResearchWriteQueueR27.Batch b=new ResearchWriteQueueR27.Batch();
        if(item==null){
            b.add("INSERT OR IGNORE INTO "+TABLE+"(target,target_issue,base_issue,deadline,state,observed_at,label_hash)"
                    +" VALUES(?,?,?,?,'MISSING_FREEZE',?,?)",label.ordinal,label.issue,
                    TargetIssueResolver.fromSequenceOrdinalSU1(label.ordinal-1),label.open,now,label.hash);
        }else{
            if(!"SEALED".equals(item.state)&&!"FROZEN".equals(item.state))return null;
            String status="MISSING_PRE_DRAW_RECEIPT",json=null;
            if("SEALED".equals(item.state)&&item.valid(db,now,true)){
                try{
                    json=JsonR27.write(score(item,label));
                    status="MEASURED";
                }catch(IllegalArgumentException|ClassCastException|IndexOutOfBoundsException bad){
                    status="INVALID_ORIGINAL";
                }
            }
            final boolean measured=json!=null;
            b.guardBefore(tx->{
                Saved raw=saved(tx,label.ordinal);
                if(raw==null||!item.state.equals(raw.state)||!Objects.equals(raw.hash,item.hash)||
                        !Objects.equals(raw.payload,item.payload)||!Objects.equals(raw.key,item.key)||
                        !Objects.equals(raw.sealKey,item.sealKey))return -1;
                return !measured||raw.valid(tx,now,true)?0:-1;
            });
            b.add("UPDATE "+TABLE+" SET state=?,observed_at=?,label_hash=?,score_hash=?,scores=? WHERE target=? AND state=?",
                    status,now,label.hash,json==null?null:StatsR27.sha256(json),json,label.ordinal,item.state);
        }
        b.guardAfter(tx->{
            Label check=label(tx,label.issue);
            return check!=null&&label.hash.equals(check.hash)?0:-1;
        });
        return b;
    }

    static boolean submit(ResearchPoolR27.Worker worker,String op,ResearchWriteQueueR27.Batch batch,String subject)
            throws InterruptedException {
        if(batch==null||worker.cancelled())return false;
        try{
            RuntimeR27.submit(worker,op,batch,!SCORE.equals(op),subject);
            return true;
        }catch(IllegalStateException stale){
            for(Throwable t=stale;t!=null&&t.getCause()!=t;t=t.getCause())
                if(("R27_WRITE_PRECONDITION:"+op).equals(t.getMessage()))return false;
            throw stale;
        }
    }

    static int run(ResearchPoolR27.Worker w,String latest,long ordinal,long deadline)throws InterruptedException{
        if(w.cancelled()||!SchemaR27.tableExists(w.ro,TABLE))return 0;
        long next=Math.addExact(ordinal,1);
        int published=0;
        if(System.currentTimeMillis()<deadline-MARGIN&&!exists(w.ro,next)){
            long rev=SchemaR27.liveSourceRevision(w.ro),schema=SchemaR27.liveSourceSchemaVersion(w.ro);
            if(rev>=0&&schema>=0&&SchemaR27.liveSourceTriggersValid(w.ro)
                    &&ResearchSourceJournalR31.readySchemaR31(w.ro)){
                ReplayDatasetR27 source=StoreR27.loadDatasetThrough(w.ro,513,latest);
                Freeze f=null;
                if(source.size()>=9&&source.ordinals[source.size()-1]==ordinal){
                    try{f=new Freeze(source,System.currentTimeMillis(),rev,schema);}
                    catch(IllegalArgumentException invalid){
                        if(invalid.getMessage()==null||!invalid.getMessage().startsWith("MATRIX_CONTRACT_STRUCTURE_"))throw invalid;
                    }
                }
                if(f!=null&&f.current(w.ro,System.currentTimeMillis())&&submit(w,FREEZE,f.batch(),f.digest)){
                    // Return from submit means the writer has committed. Read the
                    // row and its durable page receipt on the worker connection.
                    if(submit(w,SEAL,seal(w.ro,f,System.currentTimeMillis()),f.digest))published++;
                }
            }
        }
        // Current label first. A bounded catch-up also visits previously
        // sealed draws if the app was suspended for several periods.
        Set<String> targets=new LinkedHashSet<>();targets.add(latest);
        try(Cursor c=w.ro.rawQuery("SELECT f.target_issue FROM "+TABLE+" f JOIN draws d ON d.issue=f.target_issue "
                +"WHERE f.state IN ('FROZEN','SEALED') AND f.target<? AND d.dirty=0 AND d.first_seen_at>=d.open_time "
                +"ORDER BY f.target LIMIT 3",new String[]{Long.toString(ordinal)})){
            while(c.moveToNext())targets.add(c.getString(0));
        }
        for(String issue:targets){
            if(w.cancelled())break;
            Label actual=label(w.ro,issue);
            ResearchWriteQueueR27.Batch b=resolve(w.ro,actual,System.currentTimeMillis());
            if(b!=null&&submit(w,SCORE,b,actual.hash))published++;
        }
        return published;
    }
}
