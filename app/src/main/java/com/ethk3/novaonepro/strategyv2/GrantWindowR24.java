package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.GrantR24.*;
import static com.ethk3.novaonepro.strategyv2.GrantPacketR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchObservatoryR30R1.*;

/** R16. Read actual worker increments, never queued CPU or requested quantum.
 * A window with mixed parents, a missing execution, or immature development
 * cannot supply a yield for reordering another task. */
final class GrantWindowR24 {
    static final int MAX_EXECUTIONS=512,MAX_BIRTHS=512;
    final GrantR24 g;
    final Map<String,Row> rows=new LinkedHashMap<>();
    final Map<String,Object> data=map();
    final Set<String> children=new HashSet<>();
    long cpu,units,capped,failed,progress,parked,produced,used,missingCpu,protectedSlices,total,granted;
    int trained,accepted,aged,matureAccepted,unlinked,mixed,qualified,ambiguous;
    String cohort;
    boolean closed,partial;
    Double yield;
    GrantWindowR24(GrantR24 g){
        this.g=g;
        data.put("task",g.task);data.put("session",g.session);data.put("sourceRun",g.run);
        data.put("sourceView",g.view);data.put("budgetVersion",g.token);data.put("action",g.action);
        data.put("changed",g.action==null?0:1);data.put("requestedMs",g.request);data.put("previousMs",g.before);
        data.put("prepared",g.prepared);
    }
    private void add(Row r){
        require(rows.put(r.key(),r)==null,"DUPLICATE_EXECUTION");
        if(r.cpu!=null){cpu=Math.addExact(cpu,r.cpu);if(r.cpu>0)used++;}
        else missingCpu++;
        units=Math.addExact(units,r.units);
        if(r.artifact!=null)produced++;
        if(r.granted==100)capped++;
        granted+=r.granted;
        if(r.pressure!=0||r.heat.startsWith("THERMAL_LIMITED")||r.heat.startsWith("THERMAL_CRITICAL"))protectedSlices++;
        if(r.units>0)progress++;
        if("PARKED".equals(r.outcome))parked++;
        if("FAILED".equals(r.outcome))failed++;
    }
    private void readUses(SQLiteDatabase db){
        String[] id={Long.toString(g.id)};
        try(Cursor c=db.rawQuery("SELECT (SELECT count(*) FROM "+EXEC+" WHERE grant_id=?1)+"+
                "(SELECT coalesce(sum(n),0) FROM "+PAGE+" WHERE grant_id=?1)",id)){
            require(c.moveToFirst(),"WINDOW_SIZE");total=c.getLong(0);
        }
        try(Cursor c=db.rawQuery("SELECT "+FIELDS+" FROM "+EXEC+" WHERE grant_id=? ORDER BY fence DESC,seq DESC LIMIT "+MAX_EXECUTIONS,id)){
            while(c.moveToNext())add(raw(c,g));
        }
        try(Cursor c=db.rawQuery("SELECT "+PACKED+" FROM "+PAGE+" WHERE grant_id=? ORDER BY first_fence DESC,first_seq DESC LIMIT 16",id)){
            while(rows.size()<MAX_EXECUTIONS&&c.moveToNext()){
                List<Row> page=open(c,g);
                for(int i=page.size()-1;i>=0&&rows.size()<MAX_EXECUTIONS;i--)add(page.get(i));
            }
        }
        partial=total!=rows.size();
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+TABLE+" WHERE session=? AND task=? AND id>? LIMIT 1",
                new String[]{g.session,g.task,id[0]})){closed=c.moveToFirst();}
    }
    private static final String CHILDREN="SELECT b.child,b.dataset,b.generation,b.fence,b.seq,b.mixed,b.born,b.train_through,b.select_through,b.trained,"+
            "p.policy_hash,e.research_accepted,e.prospective_qualified,s.n_sched,d.finished_at,q.state,q.n,q.acts,q.hits,q.last_ordinal "+
            "FROM "+CHILD+" b LEFT JOIN r27_policy p ON p.policy_hash=b.child AND p.dataset_hash=b.dataset AND "+
            "p.birth_generation=b.generation AND p.created_at=b.born AND p.state<>'REJECTED' "+
            "LEFT JOIN r26_evolution e ON e.policy_hash=b.child AND e.attempt_id='R27:'||?1||':BORN:'||b.child "+
            "AND e.campaign_id='R27_'||?1||'_G'||b.generation "+
            "LEFT JOIN r27_replay_score s ON s.policy_hash=b.child AND s.dataset_hash=b.dataset AND s.split='H_SELECT' "+
            "LEFT JOIN r27_generation d ON d.dataset_hash=b.dataset AND d.loop=?1 AND d.generation=b.generation "+
            "LEFT JOIN r27_eprocess q ON q.policy_hash=b.child WHERE b.grant_id=?2 ORDER BY b.fence,b.seq LIMIT "+(MAX_BIRTHS+1);
    private void readChildren(SQLiteDatabase db,boolean details){
        Set<String> excluded=ReplayGrantR35.excluded(db,g);
        unlinked+=excluded.size();
        if(excluded.size()>MAX_BIRTHS)partial=true;
        String id=Long.toString(g.id);
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+CHILD+" WHERE grant_id=? LIMIT 1",new String[]{id})){
            if(!c.moveToFirst())return;
        }
        List<Object> refs=new ArrayList<>();
        try(Cursor c=db.rawQuery(CHILDREN,new String[]{RuntimeR27.LOOP,id})){
            int seen=0;
            while(c.moveToNext()){
                if(++seen>MAX_BIRTHS){partial=true;break;}
                if(excluded.contains(c.getString(0)))continue;
                Row r=rows.get(c.getLong(3)+"/"+c.getLong(4));
                if(r==null||r.units<1||c.isNull(10)||c.isNull(11)){unlinked++;continue;}
                String key=c.getString(0);
                if(!"r27-evolution".equals(g.task)&&!GrantProducerR24.original(db,g,key,c.getInt(2),r.fence,r.seq)){
                    unlinked++;continue;
                }
                if(!children.add(key)){ambiguous++;continue;}
                if(c.getInt(5)!=0)mixed++;
                boolean fit=!c.isNull(9)&&c.getLong(9)>=c.getLong(6)&&!c.isNull(7)&&c.getLong(7)<c.getLong(8);
                boolean admitted=c.getInt(11)==1&&fit&&c.getLong(13)>0;
                boolean mature=fit&&!c.isNull(14)&&c.getLong(14)>=c.getLong(9);
                if(fit)trained++;
                if(admitted)accepted++;
                if(mature){aged++;if(admitted)matureAccepted++;}
                if(c.getInt(11)!=0&&!admitted)ambiguous++;
                if(admitted&&c.getInt(12)==1&&SequentialQualificationR27.QUALIFIED.equals(c.getString(15))&&
                        c.getLong(16)>=c.getLong(17)&&c.getLong(17)>0&&c.getLong(17)>=c.getLong(18)&&
                        c.getLong(19)>c.getLong(8))qualified++;
                String age=c.getString(1)+"/"+c.getLong(7)+"/"+c.getLong(8);
                if(cohort==null)cohort=age;else if(!cohort.equals(age))ambiguous++;
                if(details&&refs.size()<16)refs.add(Arrays.asList(key,r.key(),c.getLong(2),fit,admitted,mature));
            }
        }
        if(details)data.put("childExecutionLinks",refs);
    }
    static GrantWindowR24 read(SQLiteDatabase db,GrantR24 g,boolean details){
        GrantWindowR24 w=new GrantWindowR24(g);
        BudgetAuditR24.original(db,g);
        w.readUses(db);w.readChildren(db,details);w.finish(details);
        return w;
    }
    private void finish(boolean details){
        String status=partial?"PARTIAL_READ":mixed+ambiguous+unlinked!=0?"UNRESOLVED_ATTRIBUTION":
                !closed?"OPEN":cpu==0||missingCpu>0?"UNKNOWN_CPU":
                children.isEmpty()?"NO_OFFSPRING_COHORT":aged!=children.size()?"PENDING":"COMPLETE";
        if("COMPLETE".equals(status))yield=matureAccepted*1e9/cpu;
        data.put("status",status);data.put("closed",closed);data.put("stored",total);data.put("read",rows.size());
        // Only link an execution that used the changed quantum. A thermal
        // override can have the same number of milliseconds by coincidence.
        if(g.action!=null&&g.request!=g.before){
            Row first=null;
            for(Row row:rows.values()){
                if(row.executed<g.prepared||row.pressure!=0||row.granted!=g.request||
                        row.cpu==null||row.cpu<=0||row.units<=0||!"PROGRESS".equals(row.outcome))continue;
                if(first==null||row.fence<first.fence||row.fence==first.fence&&row.seq<first.seq)first=row;
            }
            if(first!=null){
                Map<String,Object> receipt=map();
                receipt.put("action",g.action);receipt.put("run",g.run);receipt.put("view",g.view);
                receipt.put("session",g.session);receipt.put("task",g.task);receipt.put("version",g.token);
                receipt.put("fence",first.fence);receipt.put("seq",first.seq);receipt.put("proof",first.digest);
                receipt.put("grantedMs",first.granted);receipt.put("executed",first.executed);
                receipt.put("cpuNs",first.cpu);receipt.put("units",first.units);
                data.put("workReceiptR35",receipt);
            }
        }
        data.put("grantedMs",granted);data.put("grants100",capped);data.put("grants200",rows.size()-capped);
        data.put("protection",protectedSlices);data.put("positiveCpuExecutions",used);
        data.put("observedCpuNs",cpu);data.put("unknownCpu",missingCpu);
        data.put("progress",progress);data.put("products",produced);data.put("parked",parked);data.put("failed",failed);
        data.put("wait",rows.size()-progress-parked-failed);data.put("workUnits",units);
        data.put("born",children.size());data.put("trained",trained);data.put("accepted",accepted);
        data.put("mature",aged);data.put("pending",children.size()-aged);data.put("acceptedAtCutoff",matureAccepted);
        data.put("mixed",mixed);data.put("unlinked",unlinked);data.put("ambiguous",ambiguous);
        data.put("prospectiveFlagWithEprocess",qualified);
        data.put("independentConfirmation",null);data.put("formalAuthority",false);
        data.put("acceptedPerCpuSecond",yield);data.put("cohort",cohort);
        if(details){
            List<Object> latest=new ArrayList<>();
            for(Row r:rows.values()){
                if(latest.size()==8)break;
                latest.add(r.values());
            }
            data.put("lastExecutions",latest);data.put("executionFields",FIELDS);
        }
    }
    static Map<String,Double> comparable(Collection<GrantWindowR24> windows){
        Map<String,Map<String,Double>> byInput=new LinkedHashMap<>();
        Set<String> unique=new HashSet<>();
        for(GrantWindowR24 w:windows){
            if(w.yield==null||!unique.add(w.g.task))continue;
            String key=w.g.session+"/"+w.g.run+"/"+w.cohort;
            byInput.computeIfAbsent(key,unused->new TreeMap<>()).put(w.g.task,w.yield);
        }
        for(Map<String,Double> m:byInput.values())if(m.size()>1)return Collections.unmodifiableMap(m);
        return Collections.emptyMap();
    }
    private static List<GrantR24> headers(SQLiteDatabase db,String where,String[] args,int limit,long from){
        List<GrantR24> page=new ArrayList<>();
        try(Cursor q=db.rawQuery("SELECT "+COLUMNS+" FROM "+TABLE+" g "+where+" ORDER BY g.id DESC LIMIT "+limit+" OFFSET "+from,args)){
            while(q.moveToNext())page.add(new GrantR24(q));
        }
        return page;
    }
    static Map<String,Double> efficiency(SQLiteDatabase db,String session){
        String where="WHERE g.session=? AND EXISTS(SELECT 1 FROM "+CHILD+" b WHERE b.grant_id=g.id) AND "+
                "EXISTS(SELECT 1 FROM "+TABLE+" n WHERE n.session=g.session AND n.task=g.task AND n.id>g.id)";
        List<GrantR24> candidates=headers(db,where,new String[]{session},12,0);
        Map<String,Integer> runs=new HashMap<>();
        for(GrantR24 g:candidates)runs.put(g.run,runs.getOrDefault(g.run,0)+1);
        List<GrantWindowR24> verified=new ArrayList<>();
        for(GrantR24 g:candidates)if(runs.get(g.run)>1){
            CooperativeContinuationR26.poll();verified.add(read(db,g,false));
        }
        return comparable(verified);
    }
    private static Map<String,Object> window(SQLiteDatabase db,GrantR24 g,boolean details){
        try{return read(db,g,details).data;}
        catch(IllegalArgumentException|IllegalStateException invalid){
            Map<String,Object> failed=new GrantWindowR24(g).data;
            failed.put("status","ORIGINAL_UNVERIFIED");failed.put("reason",ReportResearchConsumptionR343.reason(invalid));
            failed.put("changed",null);return failed;
        }
    }
    static Map<String,Object> recent(SQLiteDatabase db,String session,String view,int limit){
        Map<String,Object> ledger=map();
        String scope;
        String[] args;
        if(session!=null){
            scope="WHERE g.session=?";
            args=new String[]{session};
        }else{
            scope="WHERE g.view=? AND EXISTS(SELECT 1 FROM r30r1_analysis_run r WHERE r.run_id=g.run AND r.source_commit=?)";
            args=new String[]{view,com.ethk3.novaonepro.BuildConfig.SOURCE_COMMIT_R26};
        }
        try{
            List<GrantR24> headers=headers(db,scope,args,limit+1,0);
            List<Object> windows=new ArrayList<>();
            for(GrantR24 g:headers){
                if(windows.size()>=limit)break;
                CooperativeContinuationR26.poll();windows.add(window(db,g,false));
            }
            ledger.put("status","RECENT_ORIGINAL_WINDOWS");ledger.put("windows",windows);ledger.put("hasEarlier",headers.size()>limit);
        }catch(RuntimeException rejected){
            if(rejected instanceof java.util.concurrent.CancellationException)throw rejected;
            ledger.put("status","UNAVAILABLE");ledger.put("reason",ReportResearchConsumptionR343.reason(rejected));
        }
        return ledger;
    }
    static void page(SQLiteDatabase db,Map<String,Object> f,String filter,long from,int limit){
        boolean all=filter==null||filter.isEmpty();
        String where=all?"":"WHERE (g.task=? OR g.version=? OR g.session=? OR g.run=? OR g.view=? OR g.action=? OR "+
                "EXISTS(SELECT 1 FROM "+CHILD+" b WHERE b.grant_id=g.id AND b.child=?))";
        String[] args=all?null:Collections.nCopies(7,filter).toArray(new String[0]);
        long count;
        try(Cursor q=db.rawQuery("SELECT count(*) FROM "+TABLE+" g "+where,args)){q.moveToFirst();count=q.getLong(0);}
        List<Object> windows=new ArrayList<>();
        for(GrantR24 g:headers(db,where,args,limit,from)){
            CooperativeContinuationR26.poll();
            Map<String,Object> row=window(db,g,true);windows.add(row);
            Object ns=row.get("observedCpuNs");
            Map<String,Object> p=point(g.task,ns==null?null:((Number)ns).longValue()/1e6,
                    ns==null?-1:((Number)row.get("read")).longValue(),g.view+" · "+row.get("status"));
            p.put("version",g.token);p.put("allocation",row);points(f).add(p);
        }
        f.put("totalRows",count);f.put("pageRows",(long)windows.size());f.put("moreOriginals",count>from+windows.size());
        f.put("sourceRecords",windows);f.put("formalReadOnly",false);
        f.put("status",count==0?"EMPTY":"READ_ONLY");
    }
}
