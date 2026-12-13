package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.PolicyIdentityR26.sha256;

/** A published immutable copy of the actual archived VM inputs. Readers compare the
 * complete bytes with their separately verified package asset before initial binding.
 * Diagnostic readers use only hashes and the sealed checkpoint links. */
public final class TeacherLedgerR24 {
    private TeacherLedgerR24() {}
    public static final String STEP = "R24_TEACHER_CONSUMER_1";
    static final String SOURCE="r24_teacher_source", BIND="r24_teacher_binding";
    static final String UPDATE="r24_teacher_update", USE="r24_teacher_inference";
    static final String ABI=ResearchSemanticsGeneratedR967.TRAINING_RULE_SHA256;
    static final String DOMAIN="ORIGINAL_125_PREFERENCE_10X10_HISTORY_ONLY";
    // Hash of genome_spec including the metadata. Its structural hash excludes metadata.
    static final String PROGRAM_SHA="bd7ff2ed9bc52a9cfa1ba227a93c953dd79394cbbb7f0154279d9252d0309221";
    static final long STATE_AT=1788671513654L;
    static final int LIMIT=1024;

    public static void install(SQLiteDatabase db) {
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SOURCE+"(id TEXT PRIMARY KEY NOT NULL,asset TEXT NOT NULL,"
                +"teacher TEXT NOT NULL,state_hash TEXT NOT NULL,role TEXT NOT NULL,abi TEXT NOT NULL,"
                +"trained TEXT NOT NULL,state_at INTEGER NOT NULL,domain TEXT NOT NULL,targets INTEGER NOT NULL CHECK(targets=1023),"
                +"program TEXT NOT NULL,weights TEXT NOT NULL,created INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+BIND+"(abi TEXT PRIMARY KEY NOT NULL,source TEXT NOT NULL,"
                +"consumer TEXT NOT NULL,proof TEXT NOT NULL,created INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+UPDATE+"(seq INTEGER PRIMARY KEY AUTOINCREMENT,id TEXT UNIQUE NOT NULL,"
                +"source TEXT NOT NULL,abi TEXT NOT NULL,campaign TEXT NOT NULL,snapshot TEXT NOT NULL,policy TEXT NOT NULL,"
                +"member TEXT NOT NULL,at_index INTEGER NOT NULL,target INTEGER NOT NULL,checkpoint TEXT NOT NULL,"
                +"teacher_input TEXT NOT NULL,teacher_actions TEXT NOT NULL,projection TEXT NOT NULL,"
                +"before_model TEXT NOT NULL,after_model TEXT NOT NULL,payload TEXT NOT NULL,created INTEGER NOT NULL,"
                +"UNIQUE(campaign,policy,member,at_index))");
        db.execSQL("CREATE INDEX IF NOT EXISTS idx_r24_tu ON "+UPDATE+"(abi,seq)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+USE+"(id TEXT PRIMARY KEY NOT NULL,target INTEGER NOT NULL,"
                +"checkpoint TEXT NOT NULL,model TEXT NOT NULL,consumer TEXT NOT NULL,payload TEXT NOT NULL,"
                +"proof TEXT NOT NULL,created INTEGER NOT NULL)");
        for (String table : Arrays.asList(SOURCE,BIND,UPDATE,USE)) {
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_fixed BEFORE UPDATE ON "+table+
                    " BEGIN SELECT RAISE(ABORT,'R24_TEACHER_IMMUTABLE'); END");
            if(table.equals(SOURCE)||table.equals(BIND)) {
                db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_retain BEFORE DELETE ON "+table+
                        " BEGIN SELECT RAISE(ABORT,'R24_TEACHER_ORIGINAL_REQUIRED'); END");
            }
            String key = table.equals(BIND) ? "abi" : "id";
            String extra = table.equals(UPDATE) ?
                    " OR seq=NEW.seq OR (campaign=NEW.campaign AND policy=NEW.policy AND member=NEW.member AND at_index=NEW.at_index)" : "";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_once BEFORE INSERT ON "+table+
                    " WHEN EXISTS(SELECT 1 FROM "+table+" WHERE "+key+"=NEW."+key+extra+
                    ") BEGIN SELECT RAISE(ABORT,'R24_TEACHER_DUPLICATE'); END");
        }
    }

    static String digest(Object... fields) { return sha256(JsonR27.write(Arrays.asList(fields))); }
    private static void require(boolean valid,String reason) {
        if (!valid) throw new IllegalStateException("R24_TEACHER_"+reason);
    }

    public static final class Source {
        final Map<String,String> binding;
        final String id,program,weights,trained,consumer;
        final long at;
        public Source(Map<String,String> binding,String program,String weights,String trained,long at) {
            String reason=FamilyRegistryR26.originalTeacherDependencyR344(binding);
            require(reason.isEmpty(),reason);
            require(binding.size()==5 && program!=null && program.length()>0 && weights!=null,"SHAPE");
            require(sha256(program).equals(PROGRAM_SHA),"ORIGINAL_PROGRAM");
            require(sha256(weights).equals(binding.get("state")),"ORIGINAL_WEIGHTS");
            require(FamilyRegistryR26.originalTeacherEvidenceR344(binding).get("trainedThrough").equals(trained) &&
                    at==STATE_AT,"TRAINING_CUTOFF");
            this.binding=Collections.unmodifiableMap(new TreeMap<>(binding));
            this.program=program;
            this.weights=weights;
            this.trained=trained;
            this.at=at;
            consumer=sha256(PolicyIdentityR26.canonical(this.binding));
            id=digest(DOMAIN,1023,this.binding,trained,at,sha256(program),sha256(weights));
        }

        String proof(){return digest("F23_STUDENT_V1",id,consumer,ABI);}
        public void publish(SQLiteDatabase db,long now) {
            require(db.inTransaction() && now>0,"PUBLISH_TX");
            if (!exists(db,SOURCE,"id",id)) {
                db.execSQL("INSERT INTO "+SOURCE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?)",
                        new Object[]{id,binding.get("asset"),binding.get("teacher"),binding.get("state"),
                                binding.get("scope"),binding.get("abi"),trained,at,DOMAIN,1023,program,weights,now});
            }
            require(matches(db),"PUBLICATION_DRIFT");
        }

        public boolean matches(SQLiteDatabase db) {
            try(Cursor r=db.rawQuery("SELECT asset,teacher,state_hash,role,abi,trained,state_at,domain,targets,"
                    +"program,weights FROM "+SOURCE+" WHERE id=?",new String[]{id})) {
                if(!r.moveToFirst())return false;
                return binding.get("asset").equals(r.getString(0)) && binding.get("teacher").equals(r.getString(1)) &&
                        binding.get("state").equals(r.getString(2)) && binding.get("scope").equals(r.getString(3)) &&
                        binding.get("abi").equals(r.getString(4)) && trained.equals(r.getString(5)) && at==r.getLong(6) &&
                        DOMAIN.equals(r.getString(7)) && r.getInt(8)==1023 && program.equals(r.getString(9)) &&
                        weights.equals(r.getString(10));
            }
        }

        public void confirm(SQLiteDatabase db,Map<String,String> current,long now) {
            require(db.inTransaction() && now>0 && binding.equals(current) && matches(db),"BIND_TX");
            if(!exists(db,BIND,"abi",ABI)) {
                db.execSQL("INSERT INTO "+BIND+" VALUES(?,?,?,?,?)",new Object[]{ABI,id,consumer,proof(),now});
            }
            require(id.equals(boundSource(db,current)),"CONSUMER_DRIFT");
        }
    }

    private static boolean exists(SQLiteDatabase db,String table,String column,String value) {
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+table+" WHERE "+column+"=?",new String[]{value})) {
            return c.moveToFirst();
        }
    }

    static String boundSource(SQLiteDatabase db,Map<String,String> current) {
        if(!FamilyRegistryR26.originalTeacherDependencyR344(current).isEmpty())return null;
        if(!exists(db,"sqlite_master","name",BIND) || !exists(db,"sqlite_master","name",SOURCE))return null;
        try(Cursor r=db.rawQuery("SELECT s.id,b.consumer,b.proof,s.trained,s.state_at,s.domain,s.targets,"
                +"s.teacher,s.asset,s.state_hash,s.role,s.abi,s.program,s.weights FROM "+SOURCE+" s JOIN "+BIND+
                " b ON b.source=s.id WHERE b.abi=?",new String[]{ABI})) {
            if(!r.moveToFirst())return null;
            String id=r.getString(0),binding=r.getString(1);
            if(!sha256(PolicyIdentityR26.canonical(current)).equals(binding) ||
                    !digest("F23_STUDENT_V1",id,binding,ABI).equals(r.getString(2)) ||
                    !FamilyRegistryR26.originalTeacherEvidenceR344(current).get("trainedThrough").equals(r.getString(3)) ||
                    r.getLong(4)!=STATE_AT || !DOMAIN.equals(r.getString(5)) || r.getInt(6)!=1023 ||
                    !current.get("teacher").equals(r.getString(7)) || !current.get("asset").equals(r.getString(8)) ||
                    !current.get("state").equals(r.getString(9)) || !current.get("scope").equals(r.getString(10)) ||
                    !current.get("abi").equals(r.getString(11)) || !PROGRAM_SHA.equals(sha256(r.getString(12))) ||
                    !current.get("state").equals(sha256(r.getString(13))) || current.size()!=5 ||
                    !digest(DOMAIN,1023,new TreeMap<>(current),r.getString(3),STATE_AT,PROGRAM_SHA,current.get("state")).equals(id)) return null;
            return id;
        }
    }

    /** Same policy and exact decoded checkpoint only. Evidence for a new
     * update is sealed at the last completed record of a batch. A dependent
     * use can be sealed only in a later batch with a completed first record. */
    static final class Batch implements AutoCloseable {
        final String source,campaign,snapshot,policy,parent,restoredState;
        final int start,memberIndex;
        final String member;
        final DistillationFamilyR26 student;
        final MemoryBudgetR31.Lease lease;
        private TeacherTraceR24 pending, completed;
        private String linked, priorModel, counterfactual, use;
        private long nextTarget;
        private String pendingInference;
        private List<?> actual,frozen,hard;

        private Batch(String source,String campaign,String snapshot,String policy,String parent,String restoredState,
                      int start,int memberIndex,String key,DistillationFamilyR26 model,MemoryBudgetR31.Lease lease) {
            this.source=source;
            this.campaign=campaign;
            this.snapshot=snapshot;
            this.policy=policy;
            this.parent=parent;
            this.restoredState=restoredState;
            this.start=start;
            this.memberIndex=memberIndex;
            this.member=key;
            this.student=model;
            this.lease=lease;
        }

        static Batch open(SQLiteDatabase db,String source,String campaign,String snapshot,String policy,
                          String parent,String state,int start,ModelLiveSU2 live) {
            for(int m=0;m<live.g.members.size();m++) {
                ModelGenomeSU2.Member selected=live.g.members.get(m);
                if(!"R26F23".equals(selected.kind))continue;
                require(source!=null && FamilyRegistryR26.originalTeacherDependencyR344(selected.params).isEmpty(),
                        "CANDIDATE_DEPENDENCY");
                String key=selected.modelKey();
                OnlineModelsSU2.Model student=live.hub.models.get(key);
                require(student instanceof DistillationFamilyR26,"ADAPTER");
                MemoryBudgetR31.Admission a=MemoryBudgetR31.processBudget().tryAcquire("f23-positions",
                        MemoryBudgetR31.Kind.MODEL,768L<<10,()->Thread.currentThread().isInterrupted());
                if(!a.acquired())throw new MemoryBudgetR31.CapacityWait(a.reason);
                Batch batch=new Batch(source,campaign,snapshot,policy,parent,state,start,m,key,
                        (DistillationFamilyR26)student,a.lease);
                try {
                    if(start>=25 && !parent.isEmpty() && !state.isEmpty())batch.restore(db);
                    return batch;
                } catch(RuntimeException | Error failed){batch.close();throw failed;}
            }
            return null;
        }

        private void restore(SQLiteDatabase db) {
            try(Cursor c=db.rawQuery("SELECT u.id,u.after_model,u.payload,u.target,u.teacher_input,"+
                    "u.teacher_actions,u.projection,u.before_model FROM "+UPDATE+" u JOIN r26_checkpoint_receipt r ON "+
                    "r.checkpoint_hash=u.checkpoint AND r.policy_hash=u.policy AND r.snapshot_hash=u.campaign "+
                    "AND r.through_sample=u.at_index+1 AND r.scope='EXPOSED_HISTORY' "+
                    "WHERE u.campaign=? AND u.policy=? AND u.member=? AND u.at_index=? AND u.snapshot=? "+
                    "AND u.checkpoint=? AND r.state_hash=? AND u.source=? AND u.abi=?",
                    new String[]{campaign,policy,member,String.valueOf(start-1),snapshot,parent,restoredState,source,ABI})) {
                if(!c.moveToFirst())return;
                String body=c.getString(2);
                if(body.length()>49152 || !c.getString(0).equals(key(start-1,c.getLong(3),parent,c.getString(4),
                        c.getString(5),c.getString(6),c.getString(7),c.getString(1),body)))return;
                if(!c.getString(1).equals(TeacherTraceR24.state(student)))return;
                linked=c.getString(0);
                priorModel=c.getString(1);
                counterfactual=body;
            }
        }

        private String key(int index,long target,String checkpoint,String input,String actions,String projection,
                           String before,String after,String body) {
            return digest("F23_UPDATE_V1",source,ABI,campaign,snapshot,policy,member,index,target,checkpoint,
                    input,actions,projection,before,after,sha256(body));
        }

        void predict(ModelLiveSU2 live,ModelLiveSU2.Decision decision,float[][] pooled,
                     FoundryCampaignR26.Snapshot snap,int index,long started,long elapsed) {
            boolean witness=linked!=null && index==start && snap.ordinal[index]==snap.ordinal[index-1]+1 &&
                    snap.available[index-1]>=snap.opened[index-1] && snap.opened[index-1]>0 &&
                    snap.available[index-1]<snap.opened[index]-5000L &&
                    TeacherTraceR24.state(student).equals(priorModel);
            boolean sample=student.sampleTeacherR24();
            if(!witness&&!sample)return;
            long target=snap.issues[index];
            float[][] raw=live.hub.p.get(member);
            Map<String,Object> outputs=TeacherTraceR24.outputs(raw,live.tab(memberIndex),pooled,decision,elapsed);
            outputs.put("target",target);
            outputs.put("historyThrough",snap.issues[index-1]);
            outputs.put("inputAvailable",snap.available[index-1]);
            outputs.put("cutoff",snap.opened[index]-5000L);
            if(witness) {
                Map<String,Object> previous=(Map<String,Object>)JsonR27.parse(counterfactual);
                require(sha256(JsonR27.write(snap.draws[index-1])).equals(previous.get("label")),"LABEL_DRIFT");
                actual=(List<?>)outputs.get("member");
                frozen=(List<?>)previous.get("nextWithNoSGD");
                hard=(List<?>)previous.get("nextWithHardLabelOnly");
                double[] response=new double[10],hardResponse=new double[10];
                for(int p=0;p<10;p++)for(int n=0;n<10;n++) {
                    double q=JsonR27.num(((List<?>)frozen.get(p)).get(n));
                    response[p]=Math.max(response[p],Math.abs(q-raw[p][n]));
                    double labelOnly=JsonR27.num(((List<?>)hard.get(p)).get(n));
                    hardResponse[p]=Math.max(hardResponse[p],Math.abs(labelOnly-raw[p][n]));
                }
                outputs.put("maxAbsDeltaWithoutUpdateByPosition",response);
                outputs.put("maxAbsDeltaWithoutTeacherByPosition",hardResponse);
                outputs.put("restoredState",restoredState);
                pendingInference=JsonR27.write(outputs);
                nextTarget=target;
                counterfactual=null;
            }
            if(sample) {
                pending=new TeacherTraceR24(student,member,index,target,started,outputs);
                student.observeTeacherR24(pending);
            }
        }

        /** Called only after the existing hub+policy encoder succeeded. */
        boolean encoded(int[] draw) {
            if(pendingInference!=null) {
                Map<String,Object> data=(Map<String,Object>)JsonR27.parse(pendingInference);
                data.put("frozenPredictionSha256",sha256(pendingInference));
                data.put("targetLabelHash",sha256(JsonR27.write(draw)));
                data.put("memberMarginalLogLoss",loss(actual,draw));
                data.put("frozenMarginalLogLoss",loss(frozen,draw));
                data.put("hardLabelMarginalLogLoss",loss(hard,draw));
                use=JsonR27.write(data);
                pendingInference=null;
                actual=frozen=hard=null;
            }
            if(pending==null)return false;
            if(pending.body!=null)completed=pending;
            pending=null;
            return completed!=null;
        }

        private double[] loss(List<?> surface,int[] draw) {
            double[] nll=new double[10];
            for(int p=0;p<10;p++) {
                Object row=surface.get(p);
                double q=row instanceof double[]?((double[])row)[draw[p]-1]:
                        JsonR27.num(((List<?>)row).get(draw[p]-1));
                nll[p]=-Math.log(Math.max(1e-12,q));
            }
            return nll;
        }

        private void requireChild(SQLiteDatabase db,String checkpoint,int through) {
            try(Cursor c=db.rawQuery("SELECT 1 FROM r26_checkpoint_receipt WHERE checkpoint_hash=? AND parent_hash=? "+
                    "AND snapshot_hash=? AND policy_hash=? AND through_sample=? AND scope='EXPOSED_HISTORY'",
                    new String[]{checkpoint,parent,campaign,policy,String.valueOf(through)})) {
                require(c.moveToFirst(),"CHECKPOINT_ORPHAN");
            }
        }

        void seal(SQLiteDatabase db,String checkpoint,int through,long now) {
            if(use==null && completed==null)return;
            require(db.inTransaction() && now>0 && through>start,"TX");
            requireChild(db,checkpoint,through);
            if(use!=null) {
                String proof=digest("F23_NEXT_V1",linked,nextTarget,parent,priorModel,checkpoint,sha256(use));
                db.execSQL("INSERT INTO "+USE+" VALUES(?,?,?,?,?,?,?,?)",
                        new Object[]{linked,nextTarget,parent,priorModel,checkpoint,use,proof,now});
            }
            if(completed==null)return;
            TeacherTraceR24 t=completed;
            require(t.index==through-1 && member.equals(t.member),"CHECKPOINT_INDEX");
            String id=key(t.index,t.target,checkpoint,t.vmInput,t.actions,t.projection,
                    t.beforeModel,t.afterModel,t.body);
            db.execSQL("INSERT INTO "+UPDATE+"(id,source,abi,campaign,snapshot,policy,member,at_index,target,"+
                            "checkpoint,teacher_input,teacher_actions,projection,before_model,after_model,payload,created) "+
                            "VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{id,source,ABI,campaign,snapshot,policy,member,t.index,t.target,checkpoint,
                            t.vmInput,t.actions,t.projection,t.beforeModel,t.afterModel,t.body,now});
            try(Cursor c=db.rawQuery("SELECT id FROM "+UPDATE+" ORDER BY seq DESC LIMIT 4 OFFSET "+LIMIT,null)) {
                List<String> stale=new ArrayList<>();
                while(c.moveToNext())stale.add(c.getString(0));
                for(String old:stale) {
                    db.execSQL("DELETE FROM "+USE+" WHERE id=?",new Object[]{old});
                    db.execSQL("DELETE FROM "+UPDATE+" WHERE id=?",new Object[]{old});
                }
            }
        }
        @Override public void close() {
            student.observeTeacherR24(null);
            pending=null;
            lease.close();
        }
    }
}
