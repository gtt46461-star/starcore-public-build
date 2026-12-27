package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.ReplayLedgerR35;
import java.util.*;

/**
 * Close a research allocation against its one immediately following
 * generation, including allocations that did not produce an eligible
 * descendant. This path cannot mint a NEXT_USE or a qualification.
 */
final class BudgetUseR35 {
    static final String ACTIVE="budgetActionsR35",DUE="budgetDueR35";
    static final String DRAW="R35_ALLOCATION_DRAW",FIT="R35_ALLOCATION_FIT";
    static final String OP="OP_WEIGHTS",FAMILY="FAMILY_ALLOCATION",EXPERT="EXPERT_WEIGHTS";
    private static final int MAX=3;
    private BudgetUseR35(){}
    private static void check(boolean ok){
        if(!ok)throw new IllegalStateException("R35_BUDGET_IDENTITY");
    }
    private static String digest(Object o){return StatsR27.sha256(JsonR27.write(o));}
    private static int number(Object o){return Math.toIntExact(((Number)o).longValue());}

    static void retain(Map<String,Object> stats,String object,ResearchActionStoreR33.Plan plan,int generation){
        if(stats==null)return; // old standalone producer with no evolution cursor
        @SuppressWarnings("unchecked")
        var rows=(Map<String,Object>)stats.computeIfAbsent(ACTIVE,k->new TreeMap<String,Object>());
        Object key=Arrays.asList(generation,plan.key,plan.source.run,plan.afterHash);
        Object prior=rows.putIfAbsent(object,key);
        check(rows.size()<=MAX&&(prior==null||JsonR27.write(prior).equals(JsonR27.write(key))));
    }

    static final class Draw {
        int calls,produced,first=-1,used=-1;
        final Map<Integer,Integer> seats=new TreeMap<>();
        String state;
        String root;
        Map<String,Object> report(){
            var row=new LinkedHashMap<String,Object>();
            row.put("status",state);row.put("calls",calls);row.put("produced",produced);
            row.put("firstDraw",first<0?null:first);row.put("firstOutput",used<0?null:used);
            row.put("routes",root);
            return row;
        }
    }

    @SuppressWarnings("unchecked")
    static Draw draw(String object,Map<?,?> stats,boolean sameSource,boolean sameAllocation,boolean strict){
        var result=new Draw();
        var routes=(List<?>)stats.get(GeneratorRoutesR35.KEY);
        result.root=(String)routes.get(1);
        var calls=(List<List<?>>)((Map<?,?>)routes.get(0)).get("calls");
        var experts=new HashSet<String>();
        for(int i=0;i<calls.size();i++){
            var call=calls.get(i);
            var route=(String)call.get(0);
            if(OP.equals(object)){
                if(!"MUTATION".equals(route))continue;
            }else if(EXPERT.equals(object)){
                if(!"EXPERT".equals(route))continue;
            }else if(FAMILY.equals(object)){
                if(!"MECHANISM".equals(route)&&!"FAMILY".equals(route))continue;
            }else throw new IllegalArgumentException("R35_BUDGET_KIND");
            if(result.first<0)result.first=i;
            if(!EXPERT.equals(object)||experts.add((String)call.get(1)))result.calls++;
            if(call.get(4)==null||number(call.get(2))<0)continue;
            result.produced++;
            // A fallback operator is an output of the generation, but is
            // never attributed to the operator that failed to produce it.
            if(OP.equals(object)&&!call.get(1).equals(call.get(3)))continue;
            if(result.used<0)result.used=i;
            check(result.seats.put(number(call.get(2)),i)==null);
        }
        result.state=!sameSource?"SOURCE_CHANGED":
                !sameAllocation?"SUPERSEDED":
                result.calls==0?"NO_CALLS":
                result.produced==0?"EMPTY_OUTPUT":
                result.seats.isEmpty()?"OTHER_PRODUCER":
                !strict?"UNCONFIRMED_INVOCATION":"OUTPUT";
        return result;
    }

    private static final class Action {
        final String key,object,run,after;
        final long through;
        final int generation;
        Action(SQLiteDatabase db,String object,List<?> token,int generation){
            this.object=object;this.generation=generation;
            check(token.size()==4&&number(token.get(0))==generation-1);
            key=(String)token.get(1);run=(String)token.get(2);after=(String)token.get(3);
            try(Cursor a=db.rawQuery("SELECT view_id,object_key,after_hash,applied_json,latest_label_ordinal "+
                    "FROM r33_research_applied WHERE consume_key=? AND source_run=? AND action_kind='BUDGET_APPLIED'",
                    new String[]{key,run})){
                check(a.moveToFirst());
                String view=a.getString(0),target=a.getString(1);
                check(target.equals(RuntimeR27.LOOP+"|GEN:"+(generation-1)+"|"+object)
                        &&after.equals(a.getString(2))&&after.equals(StatsR27.sha256(a.getString(3)))
                        &&key.equals(StatsR27.sha256("R33_ACTION1|"+run+"|"+view+"|BUDGET_APPLIED|"+target+"|"+after)));
                through=a.getLong(4);
            }
        }
        String text(SQLiteDatabase db,String kind){
            try(Cursor q=db.rawQuery("SELECT payload_json FROM r30r1_research_measure WHERE run_id=? AND measure_key=? AND parent_hash=?",
                    new String[]{run,kind+":"+key+":"+generation,key})){
                return q.moveToFirst()?q.getString(0):null;
            }
        }
        void save(SQLiteDatabase db,String kind,Map<String,Object> body){
            body.put("object",object);body.put("key",key);body.put("run",run);body.put("generation",generation);
            body.put("after",after);body.put("through",through);body.put("scope","DEVELOPMENT_ONLY");
            String json=JsonR27.write(body);
            check(db.inTransaction());
            if(text(db,kind)==null)
                db.execSQL("INSERT INTO r30r1_research_measure VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",
                        new Object[]{run,kind+":"+key+":"+generation,kind,key,"ORIGINAL_EVOLUTION_CURSOR",
                                through,through,0,null,null,null,json});
            check(json.equals(text(db,kind)));
        }
    }

    @SuppressWarnings("unchecked")
    static void stage(ResearchWriteQueueR27.Batch b,Map<String,Object> stats,int g,ResearchContextR30R1 research){
        if(!stats.containsKey(DUE))return;
        var due=(Map<String,List<?>>)stats.get(DUE);
        check(due.size()<=MAX);
        b.grantRowsR35+=due.size();
        // Derive the terminal outcome from the published cursor. A callback
        // before an unsuccessful publication cannot leave an observation.
        Map<String,String> reads=new TreeMap<>();
        for(String object:due.keySet())reads.put(object,research==null?null:research.appliedSourceR35(object));
        String root=(String)((List<?>)stats.get(GeneratorRoutesR35.KEY)).get(1);
        b.guardAfter(db->{
            try(Cursor c=db.rawQuery("SELECT snapshot FROM r27_evolution_cursor WHERE loop=? AND generation=? AND step=3",
                    new String[]{RuntimeR27.LOOP,String.valueOf(g)})){
                check(c.moveToFirst());
                var cursor=(Map<?,?>)JsonR27.parse(EvolutionPublicationStoreR31.resolveSnapshot(db,c.getString(0)));
                var actual=(Map<?,?>)cursor.get("genStats");
                check(number(cursor.get("generation"))==g&&number(cursor.get("step"))==3
                        &&digest(due).equals(digest(actual.get(DUE)))&&GeneratorRoutesR35.checked(actual,root));
                for(var row:due.entrySet()){
                    var action=new Action(db,row.getKey(),row.getValue(),g);
                    String allocation=ResearchContextR30R1.allocationJsonR344(cursor,action.object);
                    String strict=action.text(db,"NEXT_USE");
                    boolean same=action.run.equals(reads.get(action.object));
                    boolean exact=action.after.equals(StatsR27.sha256(allocation));
                    boolean confirmed=strict!=null&&same&&exact;
                    if(confirmed){
                        var proof=(Map<?,?>)JsonR27.parse(strict);
                        check(action.run.equals(proof.get("sourceRun"))&&action.key.equals(proof.get("actionReceipt"))
                                &&number(proof.get("generation"))==g&&allocation.equals(JsonR27.write(proof.get("actualAllocation"))));
                    }
                    var calls=draw(action.object,actual,same,exact,confirmed);
                    var record=calls.report();
                    record.put("readRun",reads.get(action.object));record.put("actual",StatsR27.sha256(allocation));
                    record.put("nextUse",confirmed?StatsR27.sha256(strict):null);
                    action.save(db,DRAW,record);
                }
            }
            return 0;
        });
    }

    private static Map<String,String> training(SQLiteDatabase db,String dataset,int g,int cap){
        var result=new LinkedHashMap<String,String>();
        ReplayLedgerR35.require(db);
        String sql="SELECT child,result FROM "+ReplayLedgerR35.FIT+" WHERE dataset=? AND generation=? LIMIT "+(cap+1);
        try(Cursor c=db.rawQuery(sql,new String[]{dataset,Integer.toString(g)})){
            while(c.moveToNext())check(result.put(c.getString(0),c.getString(1))==null);
        }
        check(result.size()<=cap);
        return result;
    }
    /** Retain both signs. This projection is for reconstruction and never
     * enters the operator credit book a second time. */
    static String close(Draw draw,List<Map<String,Object>> trials,Map<String,String> grants,Map<String,Object> report){
        if(!"OUTPUT".equals(draw.state))return draw.state;
        var rows=new ArrayList<Object>();
        boolean trained=false,mixed=false,unknown=false,paired=false;
        for(var claim:draw.seats.entrySet()){
            var trial=trials.get(claim.getKey());
            check(number(trial.get("attempt"))==claim.getValue());
            String child=(String)trial.get("child");
            String result=(String)trial.get("result");
            String link="NOT_TRAINED";
            Object gain=null;
            if(child!=null&&trial.get("units")!=null&&"BORN".equals(trial.get("gate"))){
                trained=true;
                link=grants.getOrDefault(child,"UNMATCHED");
                if("MIXED".equals(link))mixed=true;
                else if(!"APPLIED".equals(link)&&!"REPLAY".equals(link))unknown=true;
                else if(DevelopmentPairsR35.COMPLETE.equals(result)){
                    gain=trial.get("mean");paired=true;
                }
            }
            rows.add(Arrays.asList(claim.getValue(),claim.getKey(),child,result,link,gain));
        }
        report.put("results",rows);
        if(!trained)return "NO_TRAINING";
        if(mixed)return "MIXED_GRANT";
        if(unknown)return "UNRESOLVED_GRANT";
        return paired?"PAIRED":"NO_COMMON_WINDOW";
    }

    @SuppressWarnings("unchecked")
    static void finish(ResearchWriteQueueR27.Batch b,Map<String,Object> stats,String dataset,int g,
                       List<Map<String,Object>> trials){
        if(!stats.containsKey(DUE))return;
        var due=(Map<String,List<?>>)stats.get(DUE);
        check(due.size()<=MAX);
        b.grantRowsR35+=due.size();
        b.guardAfter(db->{
            var grants=training(db,dataset,g,trials.size());
            for(var token:due.entrySet()){
                var action=new Action(db,token.getKey(),token.getValue(),g);
                var text=action.text(db,DRAW);
                check(text!=null);
                var before=(Map<?,?>)JsonR27.parse(text);
                var draws=draw(action.object,stats,action.run.equals(before.get("readRun")),
                        action.after.equals(before.get("actual")),before.get("nextUse")!=null);
                for(var field:draws.report().entrySet())
                    check(JsonR27.write(field.getValue()).equals(JsonR27.write(before.get(field.getKey()))));
                var report=new LinkedHashMap<String,Object>();
                report.put("draw",StatsR27.sha256(text));
                report.put("dataset",dataset);
                report.put("cohort",((List<?>)stats.get(DevelopmentPairsR35.KEY)).get(1));
                report.put("status",close(draws,trials,grants,report));
                action.save(db,FIT,report);
            }
            return 0;
        });
    }
}
