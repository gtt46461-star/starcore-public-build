package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.LineageLedgerR24.*;
import static com.ethk3.novaonepro.strategyv2.LineageReviewR24.*;

/** A necessary restriction on the original R27 gate. This class cannot select a
 * policy, issue a certificate or write a formal prediction. */
final class LineageDecisionR24 {
    static ModelSurfaceProviderR30.FrozenModelRef pinned(SQLiteDatabase db,FrozenConfirmationR30.Task task,
                                                        ModelSurfaceProviderR30.FrozenModelRef fallback){
        if(task.champion.spec().ast.modelPositions==0||!exists(db))return fallback;
        if(number(db,"SELECT 1 FROM "+REQUEST+" WHERE id=? AND state='FILED'",task.key)<0)return fallback;
        Entry e=read(db,task.key);
        if(e==null||!e.packet.equals(StatsR27.sha256(task.json()))||!e.versions(db)||
                !e.programs.child.spec.fullJson().equals(task.champion.spec().fullJson())||
                Double.compare(task.champion.temperature,e.programs.child.tau)!=0)return null;
        return FutureModelRegistrationR34.read(db,key(task.key,e.programs.child.key));
    }
    static final class Result {
        final String reason;
        final Map<String,Object> binding;
        Result(String reason){this.reason=reason;binding=null;}
        Result(ControlRegistryR24.Scope scope,Window w,String proof){
            reason=null;
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("protocol",LineageContrastR24.METHOD);m.put("task",scope.task);
            m.put("experiment",scope.id);m.put("candidateProof",scope.proof);
            m.put("registeredArms",(long)w.e.arms);m.put("requiredComparisons",(long)w.e.tests);
            m.put("ticket",w.e.ticket);m.put("registration",w.e.receipt);m.put("contract",w.seal);
            m.put("from",w.from);m.put("through",w.to);m.put("incumbent",w.e.doc.get("prior"));
            m.put("decisionProof",proof);m.put("authority","ADDITIONAL_REQUIREMENT_ONLY");
            binding=Collections.unmodifiableMap(m);
        }
    }
    static Result evaluate(SQLiteDatabase db,ControlRegistryR24.Scope scope,long through,long at){
        if(scope==null||!exists(db))return new Result("ORIGINAL_CONTROLS");
        String task=scope.task;
        try(Cursor c=db.rawQuery("SELECT r.state,s.reason,x.decision,x.first_ordinal,x.through_ordinal FROM "+REQUEST+
                " r LEFT JOIN "+STOP+" s ON s.id=r.id LEFT JOIN "+CLOSED+" x ON x.id=r.id WHERE r.id=?",new String[]{task})){
            if(!c.moveToFirst())return new Result("NOT_PREREGISTERED");
            if(!"FILED".equals(c.getString(0)))return new Result("NOT_FILED_"+c.getString(0));
            if(!c.isNull(1))return new Result("INELIGIBLE_"+c.getString(1));
            if(c.isNull(2))return new Result("PENDING_FIXED_WINDOW");
            if(!PASS.equals(c.getString(2)))return new Result("COMPARISONS_"+c.getString(2));
            if(c.getLong(3)<scope.first||c.getLong(4)>through)return new Result("OUTSIDE_FUTURE");
        }
        long from=number(db,"SELECT first_ordinal FROM "+CLOSED+" WHERE id=?",task);
        var w=open(db,from);
        if(w==null||!task.equals(w.e.task)||!scope.spec.fullJson().equals(w.e.programs.child.spec.fullJson()))
            return new Result("PROGRAM_CHANGED");
        if(!w.e.programs.hasSourceControls())return new Result("MISSING_SURVIVOR_SELECTOR_CONTROL");
        String proof=checked(db,new Work(db,w),PASS,at);
        if(proof==null)return new Result("PROOF_EXPIRED");
        try(Cursor c=db.rawQuery("SELECT s.spec_json,s.temperature,s.semantic_abi,f.packet_json FROM r27_live_shadow s"+
                " JOIN r30_frozen_confirm f ON f.registration_experiment_id=s.policy_hash WHERE s.policy_hash=?"+
                " AND f.task_key=? AND f.registered_at=s.promoted_at AND f.registration_state='REGISTERED'"+
                " AND f.state='DONE' AND f.verified=1",new String[]{scope.id,task})){
            if(!c.moveToFirst()||!scope.spec.fullJson().equals(c.getString(0))||
                    Double.compare(c.getDouble(1),w.e.programs.child.tau)!=0||
                    !w.e.packet.equals(StatsR27.sha256(c.getString(3))))return new Result("DIFFERENT_EXPERIMENT");
            try{
                var t=FrozenConfirmationR30.Task.parse(c.getString(3));
                if(!task.equals(t.key)||!scope.spec.fullJson().equals(t.champion.spec().fullJson())||
                        RegistrationProofR24.reopen(db,t,c.getString(2))==null)return new Result("REGISTRATION_CHANGED");
            }catch(IllegalArgumentException|ClassCastException bad){return new Result("REGISTRATION_MALFORMED");}
        }
        if(scope.spec.ast.modelPositions!=0){
            var ref=FutureModelRegistrationR34.read(db,scope.id);
            var match=PairedEnrollmentR24.modelProof(db,ref,PairedEnrollmentR24.n(w.e.doc,"offerTime"),
                    PairedEnrollmentR24.n(w.e.doc,"confirmThrough"));
            if(match==null||!match.equals(w.e.doc.get("model")))return new Result("PUBLICATION_CHANGED");
        }
        if(!MainlineChoiceStoreR31.ready(db))return new Result("NO_INCUMBENT_AUTHORITY");
        var incumbent=MainlineChoiceStoreR31.effectiveChoice(db,at);
        if(incumbent!=null&&!scope.id.equals(incumbent.policyHash)){
            String prior=LineageSourceR24.deployedIdentity(db,incumbent.policyHash);
            if(prior==null||!prior.equals(w.e.doc.get("prior"))||
                    !w.e.programs.roles.containsKey(LineageProgramsR24.CURRENT))
                return new Result("DIFFERENT_INCUMBENT");
        }
        return new Result(scope,w,proof);
    }
    static boolean valid(SQLiteDatabase db,String id,Object bound,long through,long at){
        if(!(bound instanceof Map))return false;
        var result=evaluate(db,ControlRegistryR24.scope(db,id),through,at);
        return result.reason==null&&result.binding.equals(bound);
    }
    private LineageDecisionR24(){}
}
