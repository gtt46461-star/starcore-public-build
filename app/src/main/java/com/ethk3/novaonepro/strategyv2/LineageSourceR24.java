package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.BuildConfig;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.LineageProgramsR24.*;
import static com.ethk3.novaonepro.strategyv2.FreezeReturnR24.hash;

/** Executed while publishing the original frozen selection. Neither the
 * historical confirmation result nor its labels are arguments to this code. */
final class LineageSourceR24 {
    static String incumbent(SQLiteDatabase db,long at){
        if(!MainlineChoiceStoreR31.ready(db))return null;
        var active=MainlineChoiceStoreR31.effectiveChoice(db,at);
        if(active==null)return "NONE";
        // The certificate digest, expiry, choice id and through ordinal roll
        // every period. Compare the actual registered executable and pinned
        // learner, so renewal cannot erase a different incumbent or make the
        // same champion look like a new mandatory comparison every minute.
        return deployedIdentity(db,active.policyHash);
    }
    static String deployedIdentity(SQLiteDatabase db,String id){
        ControlRegistryR24.Scope scope=ControlRegistryR24.scope(db,id);
        if(scope==null)return null;
        String model="STATIC";
        if(scope.spec.ast.modelPositions!=0){
            var published=FutureModelRegistrationR34.read(db,id);
            if(published==null)return null;
            model=ConfirmationQueueR24.dependency(published);
        }
        return hash("R24_DEPLOYED_MODEL_1",id,scope.proof,scope.candidateVersion,model);
    }
    static Program deployed(SQLiteDatabase db,long at){
        var active=MainlineChoiceStoreR31.effectiveChoice(db,at);
        if(active==null)return null;
        try(Cursor c=db.rawQuery("SELECT s.spec_json,s.temperature,s.base_policy FROM r27_live_shadow s "+
                "WHERE s.policy_hash=? AND s.status IN('ACTIVE','ACTIVE_REPAIR1')",new String[]{active.policyHash})){
            if(!c.moveToFirst()||!ControlRegistryR24.live(db,active.policyHash))
                throw new IllegalArgumentException("INCUMBENT_MISSING");
            var p=PolicySpecR27.parse(c.getString(0));
            if(!p.policyHash().equals(c.getString(2)))throw new IllegalArgumentException("INCUMBENT_CHANGED");
            return new Program(p,c.getDouble(1));
        }
    }
    static String lineage(SQLiteDatabase db,PolicySpecR27 child,long frozen){
        if(child.meta==null||child.meta.parents.size()>MAX_ROLES)return null;
        String h=child.policyHash();
        Set<String> expected=new TreeSet<>(child.meta.parents),seen=new TreeSet<>();
        if(expected.size()!=child.meta.parents.size()||expected.contains(h))return null;
        List<String> events=new ArrayList<>();
        try(Cursor c=db.rawQuery("SELECT parent_hash,operator,generation,role,created_at FROM r27_lineage WHERE child_hash=? "+
                "AND origin=? AND operator<>'SUCCESSION' ORDER BY parent_hash LIMIT 21",new String[]{h,RuntimeR27.LOOP})){
            while(c.moveToNext()){
                if(!seen.add(c.getString(0))||!child.meta.operator.equals(c.getString(1))||
                        c.getLong(4)<=0||c.getLong(4)>frozen)return null;
                events.add(hash(c.getString(0),c.getString(1),c.getLong(2),c.getString(3),c.getLong(4)));
            }
        }
        if(!expected.equals(seen))return null;
        List<String> roots=new ArrayList<>();
        expected.add(h);
        for(String id:expected){
            try(Cursor c=db.rawQuery("SELECT spec_json,birth_generation,dataset_hash,created_at FROM r27_policy WHERE policy_hash=?",
                    new String[]{id})){
                if(!c.moveToFirst())return null;
                var p=PolicySpecR27.parse(c.getString(0));
                if(!p.policyHash().equals(id)||c.getLong(3)<=0||c.getLong(3)>frozen)return null;
                if(id.equals(h)&&(p.meta==null||!p.meta.parents.equals(child.meta.parents)||
                        !p.meta.operator.equals(child.meta.operator)))return null;
                roots.add(hash(id,p.fullJson(),c.getLong(1),c.getString(2),c.getLong(3)));
            }
        }
        return hash("R24_LINEAGE_SOURCE_1",h,child.meta.operator,child.meta.parents,roots,events);
    }
    static Program strong(EvolutionLoopR27 loop,String child){
        EvolutionLoopR27.Member first=null;
        for(var m:loop.population){
            if(!Double.isFinite(m.u)||!Double.isFinite(m.tau)||m.tau<=0||child.equals(m.hash())||
                    m.spec.meta==null||"I00".equals(m.spec.meta.idea)||!FailureProfileR30.legal(m.spec))continue;
            if(first==null||m.u>first.u||m.u==first.u&&m.hash().compareTo(first.hash())<0)first=m;
        }
        return first==null?null:new Program(first.spec,first.tau);
    }
    static Program parent(SQLiteDatabase db,EvolutionLoopR27 loop,String id){
        for(var m:loop.population)if(id.equals(m.hash()))return new Program(m.spec,m.tau);
        for(var m:loop.archive.snapshot().values())if(id.equals(m.spec.policyHash()))return new Program(m.spec,m.tau);
        if(loop.previousChampion!=null&&id.equals(loop.previousChampion.policyHash()))
            return new Program(loop.previousChampion,loop.previousTau);
        // Membership is allowed to change. Reconstruct the old program only
        // from its retained original. Temperature fitting uses TRAIN alone.
        try(Cursor c=db.rawQuery("SELECT spec_json FROM r27_policy WHERE policy_hash=?",new String[]{id})){
            if(!c.moveToFirst())return null;
            var spec=PolicySpecR27.parse(c.getString(0));
            if(!id.equals(spec.policyHash())||!FailureProfileR30.legal(spec))return null;
            return new Program(spec,loop.context().temperature(spec));
        }
    }
    final FrozenConfirmationR30.Task t;
    final ModelSurfaceProviderR30.FrozenModelRef ref;
    final long revision;
    String current,parents,reason,model;
    LineageProgramsR24 programs;
    Map<String,Object> search=new LinkedHashMap<>();
    LineageSourceR24(SQLiteDatabase db,FrozenConfirmationR30.Task task,ModelSurfaceProviderR30.FrozenModelRef ref){
        t=task;this.ref=ref;revision=SchemaR27.liveSourceRevision(db);
    }
    LineageSourceR24 compile(SQLiteDatabase db,EvolutionLoopR27 loop){
        var child=t.champion.spec();
        try{
            if(loop.creation==null||loop.context().labels!=loop.context().data.draws||
                    !t.sourceCommit.equals(BuildConfig.SOURCE_COMMIT_R26)||!t.champion.policyHash.equals(loop.champion.policyHash())||
                    !PairedEnrollmentR24.exactPacket(t,loop.context().data))return reject("UNPROVEN_TRAIN_SELECT_CUT");
            for(String stage:CreationBudgetR31.STAGES)search.put(stage,loop.creation.total(stage));
            search.put("rankedPopulation",loop.population.size());search.put("generation",t.generation);
            search.put("selection",t.selectionProcessR31.get("selectionStateSha256"));
            search.put("strongRule","HIGHEST_FINITE_OTHER_SELECT_UTILITY_TIE_POLICY_HASH");
            if(loop.creation.total("attempts")<=0)return reject("MISSING_SEARCH_LEDGER");
            parents=lineage(db,child,t.frozenAt);
            if(parents==null)return reject("MISSING_OR_CONFLICTING_PARENTS");
            current=incumbent(db,t.frozenAt);
            if(current==null)return reject("INCUMBENT_SOURCE_UNAVAILABLE");
            var required=new ArrayList<Program>();
            for(String id:child.meta.parents){
                CooperativeContinuationR26.poll();
                required.add(parent(db,loop,id));
            }
            var prior=t.previous==null?null:new Program(t.previous.spec(),t.previous.temperature);
            programs=new LineageProgramsR24(new Program(child,t.champion.temperature),required,
                    strong(loop,t.champion.policyHash),prior,deployed(db,t.frozenAt));
            if(programs.dynamic()){
                model=PairedEnrollmentR24.modelProof(db,ref,t.frozenAt,
                        PairedEnrollmentR24.n(t.selectionProcessR31,"confirmThrough"));
                if(model==null)return reject("MODEL_NOT_PINNED_BEFORE_SELECTION");
                var active=MainlineChoiceStoreR31.effectiveChoice(db,t.frozenAt);
                if(active!=null&&programs.roles.containsKey(CURRENT)&&
                        programs.unique.get(programs.roles.get(CURRENT)).spec.ast.modelPositions!=0){
                    var deployedModel=FutureModelRegistrationR34.read(db,active.policyHash);
                    if(!model.equals(PairedEnrollmentR24.modelProof(db,deployedModel,t.frozenAt,
                            PairedEnrollmentR24.n(t.selectionProcessR31,"confirmThrough"))))
                        return reject("INCUMBENT_LEARNER_DIFFERS");
                }
            }
            return this;
        }catch(IllegalArgumentException invalid){return reject("UNSUPPORTED_COMPARISON:"+invalid.getMessage());}
    }
    LineageSourceR24 reject(String cause){reason=cause;return this;}
}
