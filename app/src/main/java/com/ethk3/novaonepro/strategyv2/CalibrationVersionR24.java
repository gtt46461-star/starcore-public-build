package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

import static com.ethk3.novaonepro.strategyv2.StatsR27.sha256;

/** DC01. An immutable calibration is addressed by the experiment and the
 * complete input, independently of its floating point coefficients. A repeat
 * check touches neither the projection nor the certificate validity interval. */
final class CalibrationVersionR24 {
    static final String VERSION="r27_calibration_version_r24", ACTIVE="r27_calibration_active_r24",
            CHECK="r27_calibration_check_r24", LEGACY="r27_calibration_legacy_r24";
    static final String ALGORITHM="R24_PLATT_CAUSAL_1";
    static final String COLUMNS="policy_hash,method,fit_source,fit_rows,validation_rows,excluded_late,excluded_gap,"+
            "a,b,ece,ece_by_stratum,state,reason";
    static void ensure(SQLiteDatabase db){
        witness(db);
        PairedFenceR24.ensure(db);
        if(SchemaR27.tableExists(db,com.ethk3.novaonepro.DrawDependencyInputCP12.TABLE))
            com.ethk3.novaonepro.SchemaDomainCoordinatorR926.migrateEvidenceInputsR24(db);
        CalibrationCarryR24.ensure(db);
        QualificationCalibrationR24.ensure(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+VERSION+"(experiment_id TEXT NOT NULL,input_hash TEXT NOT NULL,"+
                "output_hash TEXT NOT NULL,projection_hash TEXT NOT NULL,quality_hash TEXT NOT NULL,originals TEXT NOT NULL,"+
                "published_at INTEGER NOT NULL,PRIMARY KEY(experiment_id,input_hash))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+ACTIVE+"(experiment_id TEXT PRIMARY KEY,input_hash TEXT NOT NULL,"+
                "output_hash TEXT NOT NULL,published_at INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CHECK+"(experiment_id TEXT NOT NULL,input_hash TEXT NOT NULL,"+
                "checked_at INTEGER NOT NULL,elapsed_ns INTEGER NOT NULL,checks INTEGER NOT NULL,reason TEXT NOT NULL,"+
                "conflict_hash TEXT,PRIMARY KEY(experiment_id,input_hash))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+LEGACY+"(experiment_id TEXT PRIMARY KEY,old_projection TEXT NOT NULL,"+
                "original_time INTEGER NOT NULL)");
        for(String op:new String[]{"UPDATE","DELETE","INSERT"}){
            String collision="INSERT".equals(op)?" WHEN EXISTS(SELECT 1 FROM "+VERSION+
                    " WHERE experiment_id=NEW.experiment_id AND input_hash=NEW.input_hash)":"";
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_calibration_no_"+op.toLowerCase(Locale.ROOT)+
                    " BEFORE "+op+" ON "+VERSION+collision+" BEGIN SELECT RAISE(ABORT,'R24_IMMUTABLE_CALIBRATION'); END");
        }
    }

    // Changing ancillary draw fields or an already paid freeze does not
    // always advance the replay journal. Fence those mutations separately.
    static String[] criticalDefinitions(){
        List<String> ddl=new ArrayList<>();
        String advance=" BEGIN UPDATE r27_calibration_epoch_r24 SET generation=generation+1 WHERE singleton=1; END";
        ddl.add("CREATE TRIGGER IF NOT EXISTS r24_calibration_metadata AFTER UPDATE OF _id,fetch_time,source_line,"+
                    "dirty_reason,draw_hash_version,draw_hash_v2 ON draws WHEN NEW._id IS NOT OLD._id OR NEW.fetch_time IS NOT OLD.fetch_time"+
                    " OR NEW.source_line IS NOT OLD.source_line OR NEW.dirty_reason IS NOT OLD.dirty_reason"+
                    " OR NEW.draw_hash_version IS NOT OLD.draw_hash_version OR NEW.draw_hash_v2 IS NOT OLD.draw_hash_v2"+advance);
        ddl.add("CREATE TRIGGER IF NOT EXISTS r24_calibration_retained AFTER UPDATE ON "+
                    com.ethk3.novaonepro.DrawDependencyInputCP12.TABLE+advance);
        PairedFenceR24.drawDefinitions(ddl);
        return ddl.toArray(new String[0]);
    }
    static void witness(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS r27_calibration_epoch_r24(singleton INTEGER PRIMARY KEY CHECK(singleton=1),generation INTEGER NOT NULL)");
        db.execSQL("INSERT OR IGNORE INTO r27_calibration_epoch_r24 VALUES(1,0)");
        String advance=" BEGIN UPDATE r27_calibration_epoch_r24 SET generation=generation+1 WHERE singleton=1; END";
        for(String op:new String[]{"UPDATE","DELETE"}){
            String tag=op.toLowerCase(Locale.ROOT);
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_calibration_paid_"+tag+" AFTER "+op+
                    " ON r27_live_frozen WHEN OLD.settled_at>0 AND EXISTS(SELECT 1 FROM r29_qual_receipt q"+
                    " WHERE q.experiment_id=OLD.policy_hash AND q.target_ordinal=OLD.target_ordinal)"+advance);
            db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_calibration_task_"+tag+" AFTER "+op+
                    " ON r30_frozen_confirm WHEN OLD.registered_at>0"+("UPDATE".equals(op)?
                            " AND (NEW.packet_json IS NOT OLD.packet_json OR NEW.result_json IS NOT OLD.result_json"+
                            " OR NEW.verified IS NOT OLD.verified OR NEW.registration_state IS NOT OLD.registration_state"+
                            " OR NEW.registered_at IS NOT OLD.registered_at OR NEW.registration_experiment_id IS NOT OLD.registration_experiment_id)":"")+advance);
        }
    }
    static long epoch(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT generation FROM r27_calibration_epoch_r24 WHERE singleton=1",null)){
            need(c.moveToFirst(),"CALIBRATION_EPOCH_MISSING");
            return c.getLong(0);
        }
    }
    static class Gap extends IllegalStateException {Gap(String reason){super(reason);}}
    static void need(boolean valid,String reason){if(!valid)throw new Gap(reason);}
    static String hash(Object... input){return sha256(JsonR27.write(Arrays.asList(input)));}
    static Object real(double d){return Double.isFinite(d)?(d==0?0.0:d):null;}
    static Object[] values(String policy,CalibrationRowsR27.Result r){
        return new Object[]{policy,r.method,r.fitSource,(long)r.fitRows,(long)r.validationRows,(long)r.excludedLate,
                (long)r.excludedGap,real(r.a),real(r.b),real(r.ece),JsonR27.write(r.eceByStratum),r.state,r.reason};
    }
    static Object[] raw(Cursor c){
        return new Object[]{c.getString(0),c.getString(1),c.getString(2),c.getLong(3),c.getLong(4),c.getLong(5),
                c.getLong(6),c.isNull(7)?null:real(c.getDouble(7)),c.isNull(8)?null:real(c.getDouble(8)),
                c.isNull(9)?null:real(c.getDouble(9)),c.getString(10),c.getString(11),c.getString(12)};
    }
    static final class Head {
        final String input,output,prior,quality,originals,token;
        final long published;
        final boolean blocked;
        Head(SQLiteDatabase db,String id){
            String[] key={id};
            try(Cursor c=db.rawQuery("SELECT "+COLUMNS+",updated_at FROM r27_calibration WHERE policy_hash=?",key)){
                if(c.moveToFirst()){
                    prior=JsonR27.write(Arrays.asList(raw(c)));published=c.getLong(13);
                }else{prior=null;published=0;}
            }
            try(Cursor c=db.rawQuery("SELECT a.input_hash,a.output_hash,a.published_at,v.projection_hash,v.quality_hash,"+
                    "v.originals,k.conflict_hash FROM "+ACTIVE+" a LEFT JOIN "+VERSION+
                    " v ON v.experiment_id=a.experiment_id AND v.input_hash=a.input_hash AND v.output_hash=a.output_hash"+
                    " AND v.published_at=a.published_at LEFT JOIN "+CHECK+" k ON k.experiment_id=a.experiment_id"+
                    " AND k.input_hash=a.input_hash WHERE a.experiment_id=?",key)){
                if(c.moveToFirst()){
                    input=c.getString(0);output=c.getString(1);quality=c.getString(4);originals=c.getString(5);
                    blocked=!c.isNull(6);
                    need(prior!=null&&published>0&&published==c.getLong(2)&&originals!=null&&input.equals(sha256(originals))
                            &&sha256(prior).equals(c.getString(3))&&output.equals(hash(ALGORITHM,c.getString(3),quality)),
                            "CALIBRATION_PROJECTION_OR_ORIGINAL_CONFLICT");
                }else{input=output=quality=originals=null;blocked=false;}
            }
            token=hash(input,output,published,prior,blocked);
        }
    }

    /** Everything checked again inside the existing, fenced R27 queue is
     * addressable by key. Replay, model loading, hashes of the individual
     * labels and statistical fitting stay outside the writer. */
    static final class Source {
        final String policy,dataset,abi,registration,model,header,paidEpoch;
        final long revision,pin,witness;
        final ClosedSegmentR24 prefix;
        final Map<String,Object> binding;
        final Head head;

        Source(SQLiteDatabase db,LiveShadowsR27.Shadow owner,EvalContextR27 ctx){
            policy=owner.id;abi=owner.semanticAbi;
            head=new Head(db,policy);
            paidEpoch=PairedFenceR24.epoch(db);
            if(ctx==null){
                need(head.input!=null&&!head.blocked,"WAIT_CALIBRATION_BASE");
                var original=(Map<?,?>)JsonR27.parse(head.originals);
                need(original.get("dataset") instanceof String,"WAIT_CALIBRATION_PIN");
                dataset=(String)original.get("dataset");
            }else dataset=ctx.data.datasetHash;
            revision=SchemaR27.liveSourceRevision(db);witness=epoch(db);
            need(revision>=0&&SchemaR27.liveSourceTriggersValid(db),"CALIBRATION_SOURCE_UNAVAILABLE");
            prefix=ClosedSegmentR24.read(db,policy);
            need(prefix!=null&&prefix.n>0,"WAIT_CONSUMED_PREFIX");
            registration=registration(db,owner);
            need(active(db,policy,abi,registration),"CALIBRATION_EXPERIMENT_CHANGED");
            pin=ResearchInputPinR30R1.admittedRevisionR341(db,dataset);
            header=header(db,dataset,ctx==null?null:ctx.data);
            try{binding=MainlineModelBindingR31.capture(db,policy,owner.spec,owner.tau,abi,null);}
            catch(IllegalStateException changed){
                if("R31_MAINLINE_SHADOW_STATE_CHANGED".equals(changed.getMessage()))
                    throw new Gap("CALIBRATION_EXPERIMENT_CHANGED");
                throw changed;
            }
            need("BOUND".equals(binding.get("state")),"WAIT_CALIBRATION_MODEL");
            model=String.valueOf(binding.get("bindingSha256"));
            if(owner.spec.ast.modelPositions!=0){
                var ref=FutureModelRegistrationR34.read(db,policy);
                need(ref!=null&&ref.weightsHash.equals(binding.get("weightsHash"))
                        &&((Number)binding.get("trainedThroughOrdinal")).longValue()<prefix.first,
                        "WAIT_CALIBRATION_ORIGINAL_WEIGHTS");
            }
        }
        void check(SQLiteDatabase db){
            need(head.token.equals(new Head(db,policy).token),"CALIBRATION_RETRY_HEAD");
            need(SchemaR27.liveSourceRevision(db)==revision&&witness==epoch(db),"CALIBRATION_SOURCE_CHANGED");
            need(prefix.current(db),"CALIBRATION_PREFIX_CHANGED");
            need(paidEpoch.equals(PairedFenceR24.epoch(db)),"CALIBRATION_PAID_ORIGINAL_CHANGED");
            need(header.equals(header(db,dataset,null))&&pin==ResearchInputPinR30R1.admittedRevisionR341(db,dataset),
                    "CALIBRATION_PIN_CHANGED");
            need(MainlineModelBindingR31.stillCommitted(db,binding)&&active(db,policy,abi,registration),
                    "CALIBRATION_EXPERIMENT_CHANGED");
        }
    }
    private static String header(SQLiteDatabase db,String dataset,ReplayDatasetR27 d){
        try(Cursor c=db.rawQuery("SELECT from_issue,to_issue,rows,segments,split FROM r27_replay_dataset WHERE dataset_hash=?",
                new String[]{dataset})){
            need(c.moveToFirst(),"WAIT_CALIBRATION_DATASET");
            if(d!=null){
                var original=SplitR27.of(d,null);
                need(d.size()>0&&d.issues[0].equals(c.getString(0))&&d.issues[d.size()-1].equals(c.getString(1))
                        &&d.size()==c.getLong(2)&&d.segments()==c.getLong(3)&&(original.describe().equals(c.getString(4))
                        ||SplitR27.of(d,Collections.singleton(original.holdoutBlock)).describe().equals(c.getString(4))),
                        "CALIBRATION_DATASET_IDENTITY");
            }
            return hash(dataset,c.getString(0),c.getString(1),c.getLong(2),c.getLong(3),c.getString(4));
        }
    }
    /** Historic registrations can be read without republishing. A new
     * version needs the originating packet and its verified registration. */
    private static String registration(SQLiteDatabase db,LiveShadowsR27.Shadow s){
        try(Cursor c=db.rawQuery("SELECT f.packet_json,p.proof_hash FROM "+RegistrationProofR24.TABLE+
                " p JOIN r30_frozen_confirm f ON f.task_key=p.task_key WHERE p.experiment_id=?",new String[]{s.id})){
            need(c.moveToFirst(),"WAIT_REGISTRATION_ORIGINAL");
            var t=FrozenConfirmationR30.Task.parse(c.getString(0));
            String proof=RegistrationProofR24.reopen(db,t,s.semanticAbi);
            need(proof!=null&&proof.equals(c.getString(1))&&s.spec.fullJson().equals(t.champion.spec().fullJson())
                    &&Double.compare(s.tau,t.champion.temperature)==0,"CALIBRATION_REGISTRATION_CONFLICT");
            return proof;
        }
    }
    private static boolean active(SQLiteDatabase db,String policy,String abi,String registration){
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+RegistrationProofR24.TABLE+" p JOIN r27_live_shadow s"+
                " ON s.policy_hash=p.experiment_id AND s.global_index=p.global_index AND s.promoted_at=p.registered_at"+
                " JOIN r30_frozen_confirm f ON f.task_key=p.task_key AND f.registration_experiment_id=s.policy_hash"+
                " AND f.registered_at=p.registered_at AND f.registration_state='REGISTERED' AND f.state='DONE' AND f.verified=1"+
                " WHERE p.experiment_id=? AND p.proof_hash=? AND s.semantic_abi=? AND s.status IN ('ACTIVE','ACTIVE_REPAIR1')",
                new String[]{policy,registration,abi})){return c.moveToFirst();}
    }

    static final class Fit {
        final Source source;
        final String input,originals;
        final CalibrationRowsR27.Result result;
        final CalibrationCarryR24 pages;
        Fit(SQLiteDatabase db,LiveShadowsR27.Shadow owner,EvalContextR27 ctx){
            source=new Source(db,owner,ctx);
            if(ctx==null){
                var prior=(Map<?,?>)JsonR27.parse(source.head.originals);
                var refs=new LinkedHashMap<String,Object>();
                for(var item:prior.entrySet())refs.put((String)item.getKey(),item.getValue());
                var paid=source.prefix;
                need(CalibrationCarryR24.FORMAT.equals(prior.get("pageFormat"))&&
                        QualificationCalibrationR24.CONTRACT.equals(prior.get("validationContract"))&&
                        ALGORITHM.equals(prior.get("algorithm"))&&source.policy.equals(prior.get("policy"))&&
                        source.abi.equals(prior.get("semanticABI"))&&source.registration.equals(prior.get("registration"))&&
                        Double.toHexString(owner.tau).equals(prior.get("tau"))&&source.model.equals(prior.get("modelBinding"))&&
                        source.header.equals(prior.get("datasetHeader"))&&Long.valueOf(source.pin).equals(prior.get("pinRevision"))&&
                        Long.valueOf(source.witness).equals(prior.get("evidenceEpoch"))&&source.paidEpoch.equals(prior.get("paidEpoch"))&&
                        Long.valueOf(paid.first).equals(prior.get("first"))&&Long.valueOf(paid.globalIndex).equals(prior.get("publishedIndex"))&&
                        prior.get("through") instanceof Long&&prior.get("fitRowsAvailable") instanceof Long&&
                        paid.through==(Long)prior.get("through")+1,"CALIBRATION_CARRY_REBUILD_REQUIRED");
                refs.put("sourceRevision",source.revision);refs.put("through",paid.through);
                refs.put("prefix",paid.digest);refs.put("validationFrom",Math.max(paid.first,paid.through-4999));
                pages=new CalibrationCarryR24(db,source,owner.spec.position,null,refs,prior);
                originals=JsonR27.write(refs);input=sha256(originals);
                result=CalibrationRowsR27.fitRolling(pages.rows);
                return;
            }
            ReplayDatasetR27 data=ctx.data;SplitR27 split=ctx.split;
            long version=ctx.cache.modelSourceVersion();
            // Only the raw calibration interval can seed this rolling fit.
            // The selecting and sealed labels remain out of reach. Do not
            // reclassify the original SELECT pages of a historic pin.
            int begin=split.isolated()?split.selectTo:split.selectFrom;
            int end=split.isolated()?split.calibrationTo:split.selectTo;
            String fitRole=split.isolated()?"H_CALIBRATE_ACT":"H_SELECT_ACT";
            ReplayEvaluatorR27.Trace trace=split.isolated()
                    ?ReplayEvaluatorR27.run(owner.spec,ctx.cache,ctx.labels,owner.tau,begin,end)
                    :ctx.selectTrace(owner.spec,owner.tau);
            need(owner.spec.ast.modelPositions==0||ctx.cache.modelSourceVersion()==version,"CALIBRATION_REPLAY_MODEL_CHANGED");
            List<CalibrationRowsR27.Row> rows=new ArrayList<>();
            StringBuilder labels=new StringBuilder(fitRole);
            int last=-1;
            for(int t=begin;t<end;t++){
                if((t&31)==0)CooperativeContinuationR26.poll();
                if(data.ordinals[t]>=source.prefix.first)break;
                if(trace.skipped[t]||!trace.act[t])continue;
                int pos=trace.at(t),actual=data.draws[t][pos-1];
                // The replay trace stores zero-based array slots. Draws
                // and the live freeze protocol store one-based numbers.
                int a=trace.k3[3*t]+1,b=trace.k3[3*t+1]+1,c=trace.k3[3*t+2]+1;
                need(a>=1&&a<b&&b<c&&c<=10,"CALIBRATION_REPLAY_ACTION");
                int y=a==actual||b==actual||c==actual?1:0;
                need(y==trace.hit[t]&&LiveInputR24.exact(data.issues[t],data.ordinals[t])
                        &&Arrays.equals(ctx.labels[t],data.draws[t])&&Double.isFinite(trace.pHit[t])
                        &&trace.pHit[t]>=0&&trace.pHit[t]<=1,"CALIBRATION_REPLAY_IDENTITY");
                rows.add(new CalibrationRowsR27.Row(data.issues[t],"REPLAY",0,0,trace.pHit[t],y,pos,true,true,data.ordinals[t]));
                labels.append('|').append(data.ordinals[t]).append(':').append(pos).append(':')
                        .append(a).append(',').append(b).append(',').append(c).append(':').append(actual).append(':')
                        .append(Double.toHexString(trace.pHit[t])).append(':').append(y);
                last=t;
            }
            Map<String,Object> refs=new LinkedHashMap<>();
            refs.put("validationContract",QualificationCalibrationR24.CONTRACT);
            refs.put("algorithm",ALGORITHM);refs.put("policy",source.policy);
            refs.put("semanticABI",source.abi);refs.put("tau",Double.toHexString(owner.tau));
            refs.put("modelBinding",source.model);refs.put("registration",source.registration);
            refs.put("first",source.prefix.first);refs.put("publishedIndex",source.prefix.globalIndex);
            refs.put("sourceRevision",source.revision);refs.put("evidenceEpoch",source.witness);refs.put("pinRevision",source.pin);
            refs.put("dataset",source.dataset);refs.put("datasetHeader",source.header);
            refs.put("provenance",data.provenanceHashR31);refs.put("split",split.describe());
            refs.put("fitHash",sha256(labels.toString()));refs.put("fitRole",fitRole);
            refs.put("fitRowsAvailable",(long)rows.size());refs.put("fitThrough",last<0?-1L:data.ordinals[last]);
            refs.put("fitRows",(long)CalibrationRowsR27.FIT);refs.put("embargo",(long)CalibrationRowsR27.EMBARGO);
            refs.put("requiredValidation",(long)CalibrationRowsR27.VALIDATION);
            refs.put("prefix",source.prefix.digest);refs.put("through",source.prefix.through);
            refs.put("validationFrom",Math.max(source.prefix.first,source.prefix.through-4999));
            pages=new CalibrationCarryR24(db,source,owner.spec.position,rows,refs,null);
            originals=JsonR27.write(refs);input=sha256(originals);
            result=CalibrationRowsR27.fitRolling(pages.rows);
        }
    }

    private static String quality(Fit fit){
        var r=fit.result;
        Map<String,Object> m=new LinkedHashMap<>(r.quality);
        m.put("policyHash",fit.source.policy);m.put("datasetHash",fit.source.dataset);
        m.put("through",fit.source.prefix.through);m.put("inputHash",fit.input);
        m.put("state",r.state);m.put("reason",r.reason);
        // Full-window metrics and an ordered commitment over every evaluation.
        // Keep the recent detail page below Android's cursor and bind limits.
        List<Object> page=new ArrayList<>();String chain=sha256(ALGORITHM);
        for(int i=0;i<r.evaluations.size();i++){
            if((i&7)==0)CooperativeContinuationR26.poll();
            var e=r.evaluations.get(i).json();
            chain=sha256(chain+"|"+JsonR27.write(e));
            if(i>=r.evaluations.size()-96)page.add(e);
        }
        m.put("evaluationDigest",chain);m.put("evaluationCount",(long)r.evaluations.size());
        m.put("detailStart",(long)r.evaluations.size()-page.size());m.put("rollingEvaluations",page);
        return JsonR27.write(m);
    }

    private static final String NOW="(CAST(strftime('%s','now') AS INTEGER)*1000+"+
            "CAST(substr(strftime('%f','now'),4,3) AS INTEGER))";
    private static void check(ResearchWriteQueueR27.Batch b,String id,String input,long started,String reason,String conflict){
        long elapsed=Math.max(0,System.nanoTime()-started);
        b.add("INSERT OR IGNORE INTO "+CHECK+" VALUES(?,?,0,0,0,'PENDING',NULL)",id,input);
        b.add("UPDATE "+CHECK+" SET checked_at="+NOW+",elapsed_ns=?,checks=checks+1,"+
                "reason=CASE WHEN conflict_hash IS NULL THEN ? ELSE reason END,conflict_hash=coalesce(conflict_hash,?)"+
                " WHERE experiment_id=? AND input_hash=?",elapsed,reason,conflict,id,input);
    }
    static String prepare(ResearchWriteQueueR27.Batch b,Fit fit,long started){
        Source s=fit.source;String id=s.policy,input=fit.input;
        Object[] values=values(id,fit.result);
        String projection=hash(values),chart=quality(fit),chartHash=sha256(chart);
        String metrics=QualificationCalibrationR24.summary(fit);
        String quality=QualificationCalibrationR24.seal(id,input,chartHash,metrics);
        String output=hash(ALGORITHM,projection,quality);
        Head before=s.head;
        b.guardBefore(db->{s.check(db);return 0;});
        if(input.equals(before.input)){
            boolean conflict=before.blocked||!output.equals(before.output);
            String reason=conflict?"CALIBRATION_OUTPUT_CONFLICT":"IDENTICAL_CHECK";
            if(!conflict&&fit.pages.refreshed>0)fit.pages.append(b,id);
            check(b,id,input,started,reason,conflict?output:null);
            b.guardAfter(db->{
                Head h=new Head(db,id);
                need(h.published==before.published&&h.output.equals(before.output)&&h.blocked==conflict,
                        "CALIBRATION_CHECK_RECEIPT");
                return 0;
            });
            return reason;
        }
        if(before.input==null&&before.prior!=null)
            b.add("INSERT INTO "+LEGACY+" VALUES(?,?,?)",id,before.prior,before.published);
        fit.pages.append(b,id);
        b.add("INSERT INTO "+VERSION+" VALUES(?,?,?,?,?,?,"+NOW+")",id,input,output,projection,quality,fit.originals);
        b.add("INSERT INTO "+QualificationCalibrationR24.TABLE+" VALUES(?,?,?,?,?,?)",
                QualificationCalibrationR24.id(id,input),id,input,chartHash,metrics,quality);
        String time="(SELECT published_at FROM "+VERSION+" WHERE experiment_id=? AND input_hash=?)";
        if(before.input==null)
            b.add("INSERT INTO "+ACTIVE+" VALUES(?,?,?,"+time+")",id,input,output,id,input);
        else
            b.add("UPDATE "+ACTIVE+" SET input_hash=?,output_hash=?,published_at="+time+
                    " WHERE experiment_id=? AND input_hash=? AND output_hash=? AND published_at=?",
                    input,output,id,input,id,before.input,before.output,before.published);
        if(before.prior==null){
            Object[] args=Arrays.copyOf(values,values.length+2);
            args[values.length]=id;args[values.length+1]=input;
            b.add("INSERT INTO r27_calibration("+COLUMNS+",updated_at) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,"+time+")",args);
        }else{
            b.add("UPDATE r27_calibration SET method=?,fit_source=?,fit_rows=?,validation_rows=?,excluded_late=?,"+
                    "excluded_gap=?,a=?,b=?,ece=?,ece_by_stratum=?,state=?,reason=?,updated_at="+time+
                    " WHERE policy_hash=? AND updated_at=?",values[1],values[2],values[3],values[4],values[5],values[6],
                    values[7],values[8],values[9],values[10],values[11],values[12],id,input,id,before.published);
        }
        b.add("INSERT OR REPLACE INTO r27_chart_cache VALUES('calibration-r30',?,?,"+time+")",id,chart,id,input);
        check(b,id,input,started,"PUBLISHED",null);
        b.guardAfter(db->{
            Head h=new Head(db,id);
            need(!h.blocked&&h.published>=before.published&&input.equals(h.input)&&output.equals(h.output),
                    "CALIBRATION_CAS_WRITE_FAILED");
            return 0;
        });
        return "PUBLISHED";
    }
    static String append(SQLiteDatabase db,ResearchWriteQueueR27.Batch b,LiveShadowsR27.Shadow owner,EvalContextR27 ctx){
        long started=System.nanoTime();
        Fit fit;
        try{fit=new Fit(db,owner,ctx);}
        catch(ResearchStoreR30R1.StaleResearch|ModelSurfaceProviderR30.Blocked missing){
            String reason=missing instanceof ResearchStoreR30R1.StaleResearch?"WAIT_CALIBRATION_PIN":"WAIT_CALIBRATION_MODEL";
            check(b,owner.id,"WAIT",started,reason,null);
            return reason;
        }catch(Gap gap){
            check(b,owner.id,"WAIT",started,gap.getMessage(),null);
            return gap.getMessage();
        }
        return prepare(b,fit,started);
    }

    /** Both issuance and subsequent consumption call this method. Checking a
     * calibrator cannot move the freeze boundary or renew the original issue. */
    static boolean bind(SQLiteDatabase db,String policy,Map<String,Object> target){
        if(!SchemaR27.tableExists(db,ACTIVE))return false;
        try{
            Head h=new Head(db,policy);
            if(h.input==null||h.blocked||!Long.valueOf(h.published).equals(target.get("updatedAt")))return false;
            Map<?,?> refs=(Map<?,?>)JsonR27.parse(h.originals);
            String dataset=(String)refs.get("dataset"),abi=(String)refs.get("semanticABI");
            ClosedSegmentR24 prefix=ClosedSegmentR24.read(db,policy);
            if(!ALGORITHM.equals(refs.get("algorithm"))||!policy.equals(refs.get("policy"))
                    ||prefix==null||!prefix.digest.equals(refs.get("prefix"))||!SchemaR27.liveSourceTriggersValid(db)
                    ||!Long.valueOf(SchemaR27.liveSourceRevision(db)).equals(refs.get("sourceRevision"))
                    ||!Long.valueOf(epoch(db)).equals(refs.get("evidenceEpoch"))
                    ||!CalibrationCarryR24.FORMAT.equals(refs.get("pageFormat"))
                    ||!PairedFenceR24.epoch(db).equals(refs.get("paidEpoch"))
                    ||!Long.valueOf(ResearchInputPinR30R1.admittedRevisionR341(db,dataset)).equals(refs.get("pinRevision"))
                    ||!header(db,dataset,null).equals(refs.get("datasetHeader"))
                    ||!active(db,policy,abi,(String)refs.get("registration")))return false;
            try(Cursor c=db.rawQuery("SELECT spec_json,temperature FROM r27_live_shadow WHERE policy_hash=?",new String[]{policy})){
                if(!c.moveToFirst())return false;
                var model=MainlineModelBindingR31.capture(db,policy,PolicySpecR27.parse(c.getString(0)),c.getDouble(1),abi,null);
                if(!"BOUND".equals(model.get("state"))||!refs.get("modelBinding").equals(model.get("bindingSha256")))return false;
            }
            if(!QualificationCalibrationR24.CONTRACT.equals(refs.get("validationContract")))return false;
            var quality=QualificationCalibrationR24.read(db,policy,h);
            if(quality==null)return false;
            target.put(QualificationCalibrationR24.KEY,quality);
            target.put("version",ALGORITHM);target.put("inputSha256",h.input);target.put("outputSha256",h.output);
            target.put("datasetHash",dataset);target.put("sourceRevision",refs.get("sourceRevision"));
            target.put("prefixDigest",prefix.digest);target.put("prefixThrough",prefix.through);
            target.put("validationDigest",refs.get("validation"));target.put("modelBinding",refs.get("modelBinding"));
            return true;
        }catch(Gap|ResearchStoreR30R1.StaleResearch unavailable){return false;}
    }
}
