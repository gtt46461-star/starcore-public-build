package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.ControlOriginR24.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;

/** Establish both controls before paying for the first prospective experiment.
 * Later candidates may share this published pair. The comparison interval and
 * the two identities are fixed separately for each registration. */
final class ControlRegistryR24 {
    static final String ORIGIN="r29_control_origin_r24",ARM="r29_control_arm_r24",
            SCOPE="r29_control_scope_r24",BAD="r29_control_dispute_r24";
    private static final String FENCE="r29_origin_fence_r24",STATE="CONTROL_NOT_ELIGIBLE";
    static void ensure(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+ORIGIN+"(id TEXT PRIMARY KEY,dataset TEXT NOT NULL,shuffled TEXT NOT NULL,"+
                "block INTEGER NOT NULL,packet TEXT NOT NULL,report TEXT NOT NULL,proof TEXT NOT NULL,created_at INTEGER NOT NULL)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_origin_input_r24 ON "+ORIGIN+"(dataset,block)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_origin_shuffle_r24 ON "+ORIGIN+"(shuffled,block)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+BAD+"(id TEXT PRIMARY KEY,cause TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+FENCE+"(id INTEGER PRIMARY KEY CHECK(id=1),revision INTEGER NOT NULL)");
        db.execSQL("INSERT OR IGNORE INTO "+FENCE+" VALUES(1,0)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+ARM+"(id TEXT PRIMARY KEY,origin TEXT NOT NULL,role TEXT NOT NULL,"+
                "policy TEXT NOT NULL,abi TEXT NOT NULL,global_index INTEGER NOT NULL,registered_at INTEGER NOT NULL,"+
                "first_ordinal INTEGER NOT NULL,model_hash TEXT NOT NULL,proof TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SCOPE+"(id TEXT PRIMARY KEY,task TEXT NOT NULL,random_id TEXT NOT NULL,"+
                "shuffle_id TEXT NOT NULL,first_ordinal INTEGER NOT NULL,registered_at INTEGER NOT NULL,"+
                "candidate_version TEXT NOT NULL,random_version TEXT NOT NULL,shuffle_version TEXT NOT NULL,proof TEXT NOT NULL)");
        for(String table:new String[]{ORIGIN,ARM,SCOPE})ResearchDutyR24.protect(db,table);
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_role_r24 ON r27_live_shadow(status,policy_hash)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_cohort_i00_r24 ON "+SCOPE+"(random_id)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r29_cohort_null_r24 ON "+SCOPE+"(shuffle_id)");
        PairedClosureR24.ensure(db);
        watch(db,"r30_confirm_trace","experiment_id,dataset_hash,block_id","dataset=X.dataset_hash AND block=X.block_id");
        watch(db,"r30_confirm_read","policy_hash,dataset_hash,block_id","(dataset=X.dataset_hash OR shuffled=X.dataset_hash) AND block=X.block_id");
        watch(db,"r30_confirm_dataset","dataset_hash","dataset=X.dataset_hash");
        watch(db,"r30_frozen_confirm","task_key","id=X.task_key");
    }
    // Input replacement and deletion stay legal. Invalidate only origins
    // whose evidence may have changed. Ordinary discovery is append-only.
    private static void watch(SQLiteDatabase db,String table,String primary,String where){
        if(!SchemaR27.tableExists(db,table))return;
        for(String op:new String[]{"UPDATE","DELETE","INSERT"})
            db.execSQL(watchDefinition(table,primary,where,op).replace("CREATE TRIGGER ","CREATE TRIGGER IF NOT EXISTS "));
    }
    static String confirmationInsertWatcher(String table){
        if("r30_confirm_dataset".equals(table))return watchDefinition(table,"dataset_hash","dataset=X.dataset_hash","INSERT");
        if("r30_frozen_confirm".equals(table))return watchDefinition(table,"task_key","id=X.task_key","INSERT");
        throw new IllegalArgumentException("UNKNOWN_CONFIRMATION_OWNER");
    }
    private static String watchDefinition(String table,String primary,String where,String op){
        List<String> key=new ArrayList<>();
        for(String col:primary.split(","))key.add(col+"=NEW."+col);
        boolean insert="INSERT".equals(op);
        String when=insert?" WHEN EXISTS(SELECT 1 FROM "+table+" WHERE "+String.join(" AND ",key)+")":"";
        if(op.equals("UPDATE")&&table.equals("r30_frozen_confirm"))
            when=" WHEN NEW.task_key IS NOT OLD.task_key OR NEW.packet_json IS NOT OLD.packet_json"+
                 " OR NEW.result_json IS NOT OLD.result_json OR NEW.verified IS NOT OLD.verified OR NEW.state IS NOT OLD.state"+
                 " OR NEW.completed_at IS NOT OLD.completed_at OR NEW.created_at IS NOT OLD.created_at"+
                 " OR NEW.dataset_hash IS NOT OLD.dataset_hash OR NEW.block_id IS NOT OLD.block_id OR NEW.policy_hash IS NOT OLD.policy_hash"+
                 " OR (OLD.registered_at>0 AND (NEW.registration_state IS NOT OLD.registration_state OR "+
                 "NEW.registration_experiment_id IS NOT OLD.registration_experiment_id OR NEW.registered_at IS NOT OLD.registered_at))";
        return "CREATE TRIGGER r29_watch_"+table+"_"+op+" BEFORE "+op+" ON "+table+when+
                " BEGIN UPDATE "+FENCE+" SET revision=revision+1 WHERE id=1; INSERT OR IGNORE INTO "+BAD+
                " SELECT id,'"+table+"_"+op+"' FROM "+ORIGIN+" WHERE "+where.replace("X.",insert?"NEW.":"OLD.")+"; END";
    }
    static long revision(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT revision FROM "+FENCE+" WHERE id=1",null)){
            if(!c.moveToFirst())throw new IllegalStateException("R24_CONFIRM_SOURCE_FENCE");
            return c.getLong(0);
        }
    }
    static final class Plan {
        final ControlOriginR24 source;
        final long mark;
        final String randomAbi,shuffledAbi;
        Plan(SQLiteDatabase db,FrozenConfirmationR30.Task t,java.util.function.Function<PolicySpecR27,String> abi){
            mark=revision(db);
            source=ControlOriginR24.read(db,t);
            randomAbi=source==null?null:abi.apply(t.i00.spec());
            shuffledAbi=source==null?null:abi.apply(t.nullPolicy.spec());
        }
        boolean valid(){
            return source!=null&&randomAbi!=null&&!randomAbi.isEmpty()&&shuffledAbi!=null&&!shuffledAbi.isEmpty();
        }
    }
    static boolean needsModel(FrozenConfirmationR30.Task t){
        return t.champion.spec().ast.modelPositions!=0||t.i00!=null&&t.i00.spec().ast.modelPositions!=0||
                t.nullPolicy!=null&&t.nullPolicy.spec().ast.modelPositions!=0;
    }
    static String single(SQLiteDatabase db,String role){
        try(Cursor c=db.rawQuery("SELECT policy_hash FROM r27_live_shadow WHERE status=? LIMIT 2",new String[]{role})){
            if(!c.moveToFirst())return null;
            String id=c.getString(0);return c.moveToNext()?null:id;
        }
    }
    static boolean registered(SQLiteDatabase db,String id){return origin(db,id)!=null;}
    static String owner(String role,String source){return StatsR27.sha256("R24_LIVE_CONTROL_1|"+role+"|"+source);}
    static String model(SQLiteDatabase db,String id,PolicySpecR27 spec,long first,long at){
        if(spec.ast.modelPositions==0)return "NO_MODEL";
        Map<String,Object> fields=new LinkedHashMap<>();
        if(!FutureModelRegistrationR34.fillBinding(db,id,fields))return null;
        var ref=FutureModelRegistrationR34.read(db,id);
        if(ref==null||ref.trainedThroughOrdinal>=first||ref.availableAt>at
                ||!ref.modelHash.equals(fields.get("modelHash"))||!ref.weightsHash.equals(fields.get("weightsHash"))
                ||((Number)fields.get("publishedAt")).longValue()>at)return null;
        return StatsR27.sha256(JsonR27.write(fields));
    }
    static final class Arm {
        final String id,role,origin,policy,abi,proof;
        final PolicySpecR27 spec;
        final long first,at,index;
        Arm(Cursor c,String digest){
            id=c.getString(0);role=c.getString(1);origin=c.getString(2);policy=c.getString(3);abi=c.getString(4);
            first=c.getLong(5);at=c.getLong(6);index=c.getLong(7);proof=digest;spec=PolicySpecR27.parse(c.getString(8));
        }
    }
    static boolean live(SQLiteDatabase db,String id){
        return !CertificateRevocationR30.blockedPolicy(db,"R27",id)&&!QualificationInboxR29.hasOpenConflict(db,id);
    }
    static Arm arm(SQLiteDatabase db,String id,String role,boolean create,String expectedOrigin){
        if(id==null||!id.equals(single(db,role))||!live(db,id))return null;
        String sql="SELECT s.policy_hash,s.status,o.id,s.base_policy,s.semantic_abi,c.first_ordinal,c.registered_at,"+
                "s.global_index,s.spec_json,s.temperature,o.proof,a.proof FROM r27_live_shadow s "+
                "JOIN r29_qual_calendar c ON c.experiment_id=s.policy_hash AND c.origin='REGISTERED_BEFORE_FUTURE' "+
                "AND c.registered_at=s.promoted_at JOIN r27_eprocess e ON e.policy_hash=s.policy_hash "+
                "AND e.global_index=s.global_index AND e.state=? JOIN "+ORIGIN+" o ON s.reason='REGISTERED_CONTROL:'||o.id "+
                "LEFT JOIN "+ARM+" a ON a.id=s.policy_hash AND a.role=s.status AND a.origin=o.id AND a.policy=s.base_policy "+
                "AND a.abi=s.semantic_abi AND a.first_ordinal=c.first_ordinal AND a.registered_at=c.registered_at "+
                "AND a.global_index=s.global_index WHERE s.policy_hash=? AND s.status=? AND o.id=? "+
                "AND NOT EXISTS(SELECT 1 FROM "+BAD+" b WHERE b.id=o.id)";
        try(Cursor c=db.rawQuery(sql,new String[]{STATE,id,role,expectedOrigin})){
            if(!c.moveToFirst()||!owner(role,c.getString(2)).equals(id)||c.getLong(5)<=0||c.getLong(6)<=0||c.getLong(7)<=0)return null;
            var spec=PolicySpecR27.parse(c.getString(8));
            if(!spec.policyHash().equals(c.getString(3))||c.getString(4).isEmpty())return null;
            String published=model(db,id,spec,c.getLong(5),c.getLong(6));
            if(published==null)return null;
            String digest=hash("R24_CONTROL_1",id,role,c.getString(2),c.getString(3),c.getString(4),c.getLong(5),
                    c.getLong(6),c.getLong(7),c.getString(8),c.getDouble(9),c.getString(10),published);
            if(!create&&!digest.equals(c.getString(11)))return null;
            Arm a=new Arm(c,digest);
            if(create)db.execSQL("INSERT INTO "+ARM+" VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{a.id,a.origin,role,a.policy,
                    a.abi,a.index,a.at,a.first,published,digest});
            return a;
        }
    }
    private static String origin(SQLiteDatabase db,String id){
        if(id==null)return null;
        return QualificationGapRepairR30R1.text(db,"SELECT origin FROM "+ARM+" WHERE id=?",id);
    }
    private static Arm create(SQLiteDatabase db,String role,FrozenConfirmationR30.Policy p,String task,String abi,
                              ModelSurfaceProviderR30.FrozenModelRef ref,long now){
        String id=owner(role,task);
        if(RegistrationProofR24.occupied(db,id))throw new IllegalStateException("R24_CONTROL_REUSE");
        if(p.spec().ast.modelPositions!=0&&!FutureModelRegistrationR34.register(db,id,ref,now))
            throw new IllegalStateException("R34_CONFIRM_WAIT_IMMUTABLE_PUBLICATION");
        StoreR27.insertShadow(db,p.spec(),p.temperature,"REGISTERED_CONTROL:"+task,abi,id,p.policyHash,()->now);
        db.execSQL("UPDATE r27_live_shadow SET status=? WHERE policy_hash=?",new Object[]{role,id});
        db.execSQL("UPDATE r27_eprocess SET state=? WHERE policy_hash=?",new Object[]{STATE,id});
        Arm a=arm(db,id,role,true,task);
        if(a==null)throw new IllegalStateException("R24_CONTROL_ORIGINAL");
        return a;
    }
    static final class Pair {
        final Arm random,shuffled;
        Pair(Arm a,Arm b){random=a;shuffled=b;}
        boolean ready(String candidate,long first,long at){
            return random!=null&&shuffled!=null&&random.origin.equals(shuffled.origin)
                    &&!random.policy.equals(shuffled.policy)&&!candidate.equals(random.policy)&&!candidate.equals(shuffled.policy)
                    &&random.first<=first&&shuffled.first<=first&&random.at<=at&&shuffled.at<=at;
        }
        void bind(SQLiteDatabase db,String id,String task,long first,long at,String original){
            String version;
            try(Cursor c=db.rawQuery("SELECT s.spec_json,s.semantic_abi,s.temperature,s.base_policy,e.target_rate "+
                    "FROM r27_live_shadow s JOIN r27_eprocess e ON e.policy_hash=s.policy_hash WHERE s.policy_hash=?",new String[]{id})){
                if(!c.moveToFirst())throw new IllegalStateException("R24_CONTROL_OWNER");
                version=hash(original,c.getString(0),c.getString(1),c.getDouble(2),c.getString(3),c.getDouble(4));
            }
            String proof=hash("R24_CONTROL_SCOPE_1",id,task,random.id,shuffled.id,first,at,version,random.proof,shuffled.proof);
            db.execSQL("INSERT INTO "+SCOPE+" VALUES(?,?,?,?,?,?,?,?,?,?)",new Object[]{id,task,random.id,shuffled.id,
                    first,at,version,random.proof,shuffled.proof,proof});
        }
    }
    private static void waitForPair(){throw new IllegalStateException("R24_CONFIRM_WAIT_CONTROL_ORIGINALS");}
    static Pair enroll(SQLiteDatabase db,FrozenConfirmationR30.Task t,Plan plan,String head,long first,
                       long now,ModelSurfaceProviderR30.FrozenModelRef model){
        if(plan==null||!plan.valid()||!plan.source.current(db,t,now,head,first)||revision(db)!=plan.mark)waitForPair();
        db.execSQL("INSERT INTO "+ORIGIN+" VALUES(?,?,?,?,?,?,?,?)",new Object[]{t.key,t.datasetHash,
                t.nullPolicy.evaluationDatasetHash,t.block,StatsR27.sha256(plan.source.packet),StatsR27.sha256(plan.source.report),
                plan.source.proof,plan.source.done});
        String a=single(db,BASE),b=single(db,SHUFFLED);
        int live;
        try(Cursor c=db.rawQuery("SELECT count(*) FROM r27_live_shadow WHERE status IN('CONTROL_I00','CONTROL_NULL')",null)){
            if(!c.moveToFirst())throw new IllegalStateException("R24_CONTROL_COUNT");
            live=c.getInt(0);
        }
        if(live>(a==null?0:1)+(b==null?0:1))waitForPair();
        String baseline=origin(db,a),nullTask=origin(db,b);
        Pair pair;
        if(baseline!=null&&nullTask!=null){
            if(!baseline.equals(nullTask))waitForPair();
            pair=new Pair(arm(db,a,BASE,false,baseline),arm(db,b,SHUFFLED,false,nullTask));
        }else{
            // Old ad hoc controls may continue serving research until the
            // first fully proven pair is available. Never backdate them.
            for(String old:Arrays.asList(a,b))if(old!=null){
                if(origin(db,old)!=null)waitForPair();
                db.execSQL("UPDATE r27_live_shadow SET status='LEGACY_CONTROL_PRESERVED',updated_at=? WHERE policy_hash=?",
                        new Object[]{now,old});
            }
            pair=new Pair(create(db,BASE,t.i00,t.key,plan.randomAbi,model,now),
                    create(db,SHUFFLED,t.nullPolicy,t.key,plan.shuffledAbi,model,now));
        }
        if(!pair.ready(t.champion.policyHash,first,now))waitForPair();
        return pair;
    }
    static final class Scope {
        final String id,task,proof,candidateVersion;
        final PolicySpecR27 spec;
        final Pair pair;
        final long first,at;
        Scope(Cursor c,Pair pair){
            this.pair=pair;id=c.getString(0);task=c.getString(1);first=c.getLong(4);
            at=c.getLong(5);candidateVersion=c.getString(6);proof=c.getString(9);spec=PolicySpecR27.parse(c.getString(12));
        }
        String[] ids(){return new String[]{id,pair.random.id,pair.shuffled.id};}
    }
    static Scope scope(SQLiteDatabase db,String id){
        String sql="SELECT p.*,s.base_policy,a.origin,s.spec_json,s.semantic_abi,s.temperature,e.target_rate,r.proof_hash FROM "+SCOPE+" p JOIN r27_live_shadow s ON s.policy_hash=p.id"+
                " AND s.promoted_at=p.registered_at JOIN r27_eprocess e ON e.policy_hash=s.policy_hash JOIN "+RegistrationProofR24.TABLE+
                " r ON r.experiment_id=p.id AND r.task_key=p.task "+
                "AND r.first_ordinal=p.first_ordinal AND r.global_index=s.global_index AND r.registered_at=p.registered_at "+
                "JOIN "+ARM+" a ON a.id=p.random_id JOIN "+ORIGIN+" o ON o.id=p.task "+
                "JOIN r30_frozen_confirm f ON f.task_key=p.task AND f.registration_experiment_id=p.id "+
                "AND f.registration_state='REGISTERED' AND f.registered_at=p.registered_at "+
                "AND f.policy_hash=s.base_policy AND f.state='DONE' AND f.verified=1 "+
                "WHERE p.id=? AND s.status IN('ACTIVE','ACTIVE_REPAIR1') "+
                "AND NOT EXISTS(SELECT 1 FROM "+BAD+" b WHERE b.id=p.task)";
        try(Cursor c=db.rawQuery(sql,new String[]{id})){
            if(!c.moveToFirst()||!live(db,id))return null;
            var pair=new Pair(arm(db,c.getString(2),BASE,false,c.getString(11)),
                    arm(db,c.getString(3),SHUFFLED,false,c.getString(11)));
            String version=hash(c.getString(16),c.getString(12),c.getString(13),c.getDouble(14),c.getString(10),c.getDouble(15));
            if(!version.equals(c.getString(6)))return null;
            Scope s=new Scope(c,pair);
            if(!pair.ready(c.getString(10),s.first,s.at)||!pair.random.proof.equals(c.getString(7))
                    ||!pair.shuffled.proof.equals(c.getString(8)))return null;
            String proof=hash("R24_CONTROL_SCOPE_1",id,s.task,pair.random.id,pair.shuffled.id,s.first,
                    s.at,s.candidateVersion,pair.random.proof,pair.shuffled.proof);
            if(!proof.equals(s.proof))return null;
            for(String owner:s.ids())if(PromotionLedgerR35.binding(db,owner).isEmpty())return null;
            return s;
        }
    }
    private ControlRegistryR24(){}
}
