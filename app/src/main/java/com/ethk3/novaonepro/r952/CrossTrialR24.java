package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.r952.CandidateCompilerR952.Program;
import com.ethk3.novaonepro.r952.DevelopmentProductionCP12.FeatureAtomHistoryR79;
import com.ethk3.novaonepro.r952.DevelopmentProductionCP12.PreparedProtocol;
import com.ethk3.novaonepro.r952.DevelopmentTrainerCP9.Row;
import com.ethk3.novaonepro.r952.EvolutionControllerR952.Action;
import com.ethk3.novaonepro.r952.MutationGraphCP12.Proposal;
import java.io.IOException;
import java.util.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;

/** The crossover probe is a development-only test of whether both inputs
 * reach a numerical consumer. Neither a win nor a forecast is inferred.
 * The Director and the original CP9 trainer still own every child. */
public final class CrossTrialR24 {
    private CrossTrialR24(){}
    static final String TABLE="r24_cross_probe",RESULT="r24_cross_control";
    static final int N=16;
    public static final String POLICY="R24_SPLICE_1|TRAIN_TAIL_16|RBF_PAST_ONLY|DROP_EACH|ORIGINALS|DRAW_ONLY|NO_AUTHORITY";
    private static final String[] ROLES={"PRIMARY","DONOR","CHILD","NO_DONOR","NO_PRIMARY","NO_MATRIX","NO_UPDATE"};

    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TABLE+"(action TEXT NOT NULL,protocol TEXT NOT NULL,plan TEXT NOT NULL,"
                +"slot INTEGER NOT NULL,issue TEXT NOT NULL,raw TEXT NOT NULL,digest TEXT NOT NULL,ns INTEGER NOT NULL,"
                +"PRIMARY KEY(action,slot),UNIQUE(action,issue))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+RESULT+"(action TEXT PRIMARY KEY,plan TEXT NOT NULL,"
                +"input_hash TEXT NOT NULL,ast_hash TEXT NOT NULL,verdict TEXT NOT NULL,evidence TEXT NOT NULL,"
                +"digest TEXT NOT NULL,at_ms INTEGER NOT NULL)");
        for(String table:new String[]{TABLE,RESULT})for(String op:new String[]{"UPDATE","DELETE"})
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_"+op+" BEFORE "+op+" ON "+table+
                    " BEGIN SELECT RAISE(ABORT,'R24_CROSS_IMMUTABLE'); END");
    }
    private static void need(boolean ok,String what){if(!ok)throw new IllegalStateException("R24_CROSS_"+what);}
    static final class Mapping {
        final String removed,source;final Map<String,String> moved;
        Mapping(String removed,String source,Map<String,String> moved){
            this.removed=removed;this.source=source;this.moved=Collections.unmodifiableMap(new TreeMap<>(moved));
        }
    }
    private static boolean local(CandidateAstR952 ast){
        if(ast==null||ast.formatVersion!=3||ast.graphSpec.featureOutputIds.isEmpty()||!ast.graphSpec.experts.isEmpty()
                ||!ast.graphSpec.manifest.bindingHashes.isEmpty()||!ast.graphSpec.manifest.summarySpecRefs.isEmpty())return false;
        for(MatrixBindingsCP12.Ref ref:MatrixBindingsCP12.validate(ast,ast.graphSpec.manifest))
            if(!MatrixHistoricalDrawCP12.isDrawRefCP12(ref))return false;
        return true;
    }
    /** Alternate on a predeclared calendar, before looking at any development
     * score. Keep fixed mixing available, including single-output parents. */
    public static boolean offer(CandidateAstR952 left,CandidateAstR952 right,String issue){
        if(!TargetIssueResolver.isValid(issue)||!local(left)||!local(right)||left.position!=right.position
                ||!left.graphSpec.game.equals(right.graphSpec.game)||left.structuralHash.equals(right.structuralHash)
                ||left.graphSpec.featureOutputIds.size()<2)return false;
        if((TargetIssueResolver.sequenceOrdinalSU1(issue)/60)%2!=0)return false;
        for(String a:left.graphSpec.featureOutputIds)for(String b:right.graphSpec.featureOutputIds){
            Map<String,Object> l=node(left,a),r=node(right,b);
            if(l.get("outputType").equals(r.get("outputType"))&&l.get("unit").equals(r.get("unit"))
                    &&l.get("stage").equals(r.get("stage")))return true;
        }
        return false;
    }
    @SuppressWarnings("unchecked")
    private static Map<String,Object> node(CandidateAstR952 ast,String id){
        return (Map<String,Object>)((List<?>)ast.graphSpec.canonicalObject().get("nodes")).get(Integer.parseInt(id.substring(1)));
    }
    private static Program compile(CandidateAstR952 ast,List<AtomSpecCP4> registry){
        List<AtomSpecCP4> used=MutationGraphCP12.usedSpecs(ast,registry);
        for(AtomSpecCP4 a:used)need(!"RETIRED".equals(a.state)&&!a.requiresBinding&&!a.requiresSummary,"UNAVAILABLE_ATOM");
        return CandidateCompilerR952.compile(ast,ast.graphSpec.manifest,used);
    }
    static CandidateAstR952 plain(CandidateAstR952 ast,List<AtomSpecCP4> specs){
        if(ast.graphSpec.manifest.matrixSpecRefs.isEmpty())return ast;
        Map<String,Object> root=MutationGraphCP12.deep(ast.graphSpec.canonicalObject());
        @SuppressWarnings("unchecked") Map<String,Object> m=(Map<String,Object>)root.get("featureManifest");
        m.put("matrixSpecRefs",new ArrayList<>());MutationGraphCP12.rebuildManifest(root,specs);
        return CandidateAstR952.parse("AST3:"+StrictCanonicalJson.write(root));
    }
    static final class Plan {
        final Program left,right,child,plain;
        final Mapping edge;
        final int at,donor;
        final Map<String,Object> proof=new TreeMap<>();
        Plan(CandidateAstR952 a,CandidateAstR952 b,String action,Proposal q,List<AtomSpecCP4> specs){
            need(local(a)&&local(b)&&local(q.ast)&&a.position==b.position&&a.position==q.ast.position
                    &&a.graphSpec.game.equals(b.graphSpec.game)&&!a.structuralHash.equals(b.structuralHash),"PAIR_TYPE");
            edge=MutationGraphCP12.replayCross(a,b,action,q,specs);
            left=compile(a,specs);right=compile(b,specs);child=compile(q.ast,specs);
            plain=child.manifest.matrixSpecRefs.isEmpty()?child:compile(plain(q.ast,specs),specs);
            at=a.graphSpec.featureOutputIds.indexOf(edge.removed);donor=b.graphSpec.featureOutputIds.indexOf(edge.source);
            need(at>=0&&donor>=0&&a.graphSpec.featureOutputIds.size()>1
                    &&Objects.equals(q.ast.graphSpec.featureOutputIds.get(at),edge.moved.get(edge.source)),"LOST_BRANCH");
            GraphMeaningR24 first=new GraphMeaningR24(a,specs),second=new GraphMeaningR24(b,specs),
                    combined=new GraphMeaningR24(q.ast,specs);
            need(!combined.parameters.equals(first.parameters)&&!combined.parameters.equals(second.parameters)
                    &&!first.parameters.equals(second.parameters),"SEMANTIC_COPY");
            proof.put("policy",POLICY);proof.put("action",action);proof.put("attempt",q.attempt);
            proof.put("primary",a.structuralHash);proof.put("donor",b.structuralHash);proof.put("child",q.ast.structuralHash);
            proof.put("primary_program",first.parameters);proof.put("donor_program",second.parameters);
            proof.put("child_program",combined.parameters);proof.put("without_matrix",plain.ast.structuralHash);
            proof.put("replaced",edge.removed);proof.put("root",edge.source);proof.put("transplant",edge.moved);
            proof.put("history",Arrays.asList(left.manifest.requiredHistory,right.manifest.requiredHistory,child.manifest.requiredHistory));
            proof.put("matrix_references",Arrays.asList(left.manifest.matrixSpecRefs.size(),right.manifest.matrixSpecRefs.size(),
                    child.manifest.matrixSpecRefs.size()));proof.put("position",a.position);
        }
        int history(){return Math.max(20,Math.max(Math.max(left.manifest.requiredHistory,right.manifest.requiredHistory),
                Math.max(child.manifest.requiredHistory,plain.manifest.requiredHistory)));}
        String key(String protocol,String input,int end){
            return sha256(StrictCanonicalJson.writeContext(proof)+'|'+protocol+'|'+input+'|'+end);
        }
    }
    private static List<String> features(Row row){
        double[] v=row.valuesCopy();boolean[] seen=row.presentCopy();List<String> out=new ArrayList<>();
        need(v.length==seen.length&&v.length>=1&&v.length<=80,"WIDTH");
        for(int i=0;i<v.length;i++){
            need(Double.isFinite(v[i]),"NONFINITE");
            out.add(seen[i]?Double.toHexString(v[i]):"MISSING");
        }
        return out;
    }
    static final class Frame {
        final String issue,raw;final int actual;
        final List<List<String>> values=new ArrayList<>();
        Frame(String json,Plan plan){
            raw=json;Map<String,Object> m=StrictCanonicalJson.readContextObject(json);
            issue=(String)m.get("issue");actual=((Number)m.get("actual")).intValue();
            need(actual>=1&&actual<=10&&TargetIssueResolver.isValid(issue),"TARGET");
            for(String role:new String[]{"PRIMARY","DONOR","CHILD","NO_MATRIX"}){
                List<String> data=new ArrayList<>();
                for(Object token:(List<?>)m.get(role))data.add((String)token);
                values.add(data);
            }
            List<String> left=values.get(0),donor=values.get(1),child=values.get(2);
            need(child.size()==left.size()&&left.size()==plan.left.ast.graphSpec.featureOutputIds.size()
                    &&donor.size()==plan.right.ast.graphSpec.featureOutputIds.size()&&values.get(3).size()==child.size(),"DIMENSIONS");
            for(int k=0;k<child.size();k++)need(child.get(k).equals(k==plan.at?donor.get(plan.donor):left.get(k)),"EDGE_VALUE");
            List<String> without=new ArrayList<>(child);String selected=without.remove(plan.at);
            values.add(3,without);values.add(4,Collections.singletonList(selected));
            values.add(child);
        }
    }
    static Frame compute(Plan plan,DevelopmentInputCP9.Input input,int i,String id)throws IOException{
        need(i>=plan.history()&&i<input.rowCount()-121,"TRAIN_ONLY");
        Map<String,Object> m=new TreeMap<>();m.put("issue",input.issue(i));
        List<String> receipts=new ArrayList<>();int actual=-1;
        Program[] programs={plan.left,plan.right,plan.child,plan.plain};
        String[] roles={"PRIMARY","DONOR","CHILD","NO_MATRIX"};Row last=null;
        for(int arm=0;arm<programs.length;arm++){
            Program p=programs[arm];Row row;
            if(arm==3&&p==plan.child)row=last;
            else try(FeatureAtomHistoryR79 history=new FeatureAtomHistoryR79(input,p.ast.position,
                    RuntimeMemoryGuardR811.algorithmAtomMatrixBudget(),TrainingEvidenceR24.DEV)){
                row=DevelopmentProductionCP12.probeRowR24(p,input,i,history,sha256(id+'|'+roles[arm]));
            }
            need(input.issue(i).equals(row.issue)&&(actual<0||actual==row.actual),"ALIGNMENT");
            actual=row.actual;receipts.add(row.inputHash);m.put(roles[arm],features(row));last=row;
        }
        m.put("actual",actual);m.put("input_receipts",receipts);
        return new Frame(StrictCanonicalJson.writeContext(m),plan);
    }
    /** Same Laplace-smoothed kernel classifier in every arm. Compare the
     * current row to earlier rows only. Missing inputs have a distinct state. */
    private static double distance(List<String> a,List<String> b){
        double sum=0;need(a.size()==b.size()&&!a.isEmpty(),"PROBE_SHAPE");
        for(int k=0;k<a.size();k++){
            String x=a.get(k),y=b.get(k);
            if(x.equals(y))continue;
            if("MISSING".equals(x)||"MISSING".equals(y))sum+=1;
            else {
                double d=StrictMath.atan(Double.parseDouble(x))-StrictMath.atan(Double.parseDouble(y));
                sum+=d*d;
            }
        }
        return sum;
    }
    static double[] probability(List<Frame> frames,int k,int role){
        List<String> current=frames.get(k).values.get(role);
        double[] p=new double[10];Arrays.fill(p,1);double total=10;
        if(role!=6)for(int i=0;i<k;i++){
            Frame old=frames.get(i);
            double w=StrictMath.exp(-4*distance(current,old.values.get(role)));
            p[old.actual-1]+=w;total+=w;
        }
        for(int j=0;j<10;j++)p[j]/=total;
        return p;
    }
    static int best(double[] p){
        int mask=0;
        for(int k=0;k<3;k++){
            int best=-1;
            for(int i=0;i<p.length;i++)if((mask&(1<<i))==0&&(best<0||p[i]>p[best]))best=i;
            mask|=1<<best;
        }
        return mask;
    }
    static final class Result {
        final String verdict,json,digest;
        final boolean eligible;
        Result(Plan plan,List<Frame> frames,String key,long ns){
            need(frames.size()==N,"COMMON_CALENDAR");
            double[] loss=new double[ROLES.length],delta=new double[ROLES.length];
            int[] switched=new int[ROLES.length],hits=new int[ROLES.length];
            String[] paths=new String[ROLES.length];Arrays.fill(paths,"");
            int matrixRows=0;String root=key,previous="";
            for(int i=0;i<N;i++){
                Frame row=frames.get(i);
                need(previous.compareTo(row.issue)<0,"CALENDAR_ORDER");previous=row.issue;
                root=sha256(root+'|'+row.raw);
                if(!row.values.get(2).equals(row.values.get(5)))matrixRows++;
                double[] c=probability(frames,i,2);
                for(int r=0;r<ROLES.length;r++){
                    double[] p=probability(frames,i,r);
                    int mask=best(p);
                    if(best(c)!=mask)switched[r]++;
                    if((mask&(1<<(row.actual-1)))!=0)hits[r]++;
                    loss[r]-=StrictMath.log(p[row.actual-1]);
                    StringBuilder trace=new StringBuilder(paths[r]).append('|').append(row.issue).append('|').append(mask);
                    for(int k=0;k<10;k++){
                        delta[r]+=Math.abs(p[k]-c[k]);trace.append('|').append(Double.toHexString(p[k]));
                    }
                    paths[r]=sha256(trace.toString());
                }
            }
            verdict=delta[3]<=1e-10?"NO_DONOR_RESPONSE":delta[4]<=1e-10?"NO_PRIMARY_RESPONSE":
                    delta[0]<=1e-10||delta[1]<=1e-10?"PARENT_COPY":paths[0].equals(paths[1])?"SAME_TRAJECTORY":
                    delta[6]<=1e-10?"NO_UPDATE_EFFECT":plan.child!=plan.plain&&(matrixRows==0||delta[5]<=1e-10)?
                    "MATRIX_NOT_CONSUMED":"BOTH_BRANCHES_MEASURED";
            eligible="BOTH_BRANCHES_MEASURED".equals(verdict);
            Map<String,Object> m=new TreeMap<>(plan.proof);m.put("verdict",verdict);m.put("samples",N);
            m.put("train_first",frames.get(0).issue);m.put("train_last",previous);m.put("row_digest",root);
            m.put("plan",key);m.put("row_compute_ns",ns);m.put("matrix_changed",matrixRows);
            m.put("allows_qualification",false);m.put("independent_future",false);m.put("gain_confirmed",false);
            m.put("only_next_stage",eligible?"REGISTER_FOR_TRAINING":"RETAIN_ORIGINALS");
            for(int r=0;r<ROLES.length;r++){
                Map<String,Object> metrics=new TreeMap<>();metrics.put("ce",Double.toHexString(loss[r]/N));
                metrics.put("hits",hits[r]);metrics.put("changed_k3",switched[r]);metrics.put("path",paths[r]);
                metrics.put("distance_to_child",Double.toHexString(delta[r]));m.put(ROLES[r],metrics);
            }
            json=StrictCanonicalJson.writeContext(m);digest=sha256(json);
        }
    }
    static final class Page {
        final Plan plan;final String key,action,protocol,input;final List<Frame> frames=new ArrayList<>();
        final List<Long> costs=new ArrayList<>();int first;long ns;
        Page(Plan plan,String action,String protocol,String input,int end){
            this.plan=plan;this.action=action;this.protocol=protocol;this.input=input;
            key=plan.key(protocol,input,end);
        }
        void restore(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT slot,issue,raw,digest,ns,protocol,plan FROM "+TABLE+
                    " WHERE action=? ORDER BY slot LIMIT 17",new String[]{action})){
                while(c.moveToNext()){
                    int i=frames.size();String raw=c.getString(2);
                    need(i<N&&i==c.getInt(0)&&protocol.equals(c.getString(5))&&key.equals(c.getString(6))
                            &&c.getLong(4)>0&&digest(i,raw,c.getLong(4)).equals(c.getString(3)),"ROW_BINDING");
                    Frame f=new Frame(raw,plan);need(f.issue.equals(c.getString(1)),"ROW_ISSUE");
                    frames.add(f);costs.add(c.getLong(4));ns=Math.addExact(ns,c.getLong(4));
                }
            }
            first=frames.size();
        }
        String digest(int slot,String raw,long elapsed){return sha256(key+'|'+slot+'|'+raw+'|'+elapsed);}
        void add(DevelopmentInputCP9.Input data,int end)throws IOException{
            int i=frames.size();
            need(i<N&&end<=data.rowCount()-121&&end-N>=plan.history()&&input.equals(data.inputHash),"TRAIN_CALENDAR");
            if(i>0)need(frames.get(i-1).issue.equals(data.issue(end-N+i-1)),"INPUT_REOPEN");
            long start=System.nanoTime();
            Frame row=compute(plan,data,end-N+i,key);
            long cost=System.nanoTime()-start;need(cost>0,"TIMER");
            frames.add(row);costs.add(cost);ns+=cost;
        }
        void save(SQLiteDatabase db,Result completed){
            need(db.inTransaction()&&frames.size()>first,"WRITE_TX");
            for(int i=first;i<frames.size();i++){
                Frame f=frames.get(i);long cost=costs.get(i);
                db.execSQL("INSERT INTO "+TABLE+" VALUES(?,?,?,?,?,?,?,?)",new Object[]{
                        action,protocol,key,i,f.issue,f.raw,digest(i,f.raw,cost),cost});
            }
            if(completed!=null){
                need(frames.size()==N,"RESULT_TOO_EARLY");
                db.execSQL("INSERT INTO "+RESULT+" VALUES(?,?,?,?,?,?,?,?)",new Object[]{action,key,input,
                        plan.child.ast.structuralHash,completed.verdict,completed.json,completed.digest,System.currentTimeMillis()});
            }
        }
    }
    static void verify(SQLiteDatabase db,String action,String input,String child,Result result){
        try(Cursor c=db.rawQuery("SELECT verdict,evidence,digest,plan FROM "+RESULT+
                " WHERE action=? AND input_hash=? AND ast_hash=? AND "+N+"=(SELECT count(*) FROM "+TABLE+
                " r WHERE r.action="+RESULT+".action AND r.plan="+RESULT+".plan)",new String[]{action,input,child})){
            need(c.moveToFirst()&&sha256(c.getString(1)).equals(c.getString(2)),"COMMITTED_CONTROL");
            Map<String,Object> m=StrictCanonicalJson.readContextObject(c.getString(1));
            need(c.getString(3).equals(m.get("plan"))&&c.getString(0).equals(m.get("verdict"))
                    &&action.equals(m.get("action"))&&child.equals(m.get("child"))&&POLICY.equals(m.get("policy")),"CONTROL_ID");
            if(result==null)need("BOTH_BRANCHES_MEASURED".equals(c.getString(0)),"CONTROL_REQUIRED");
            else need(result.digest.equals(c.getString(2))&&result.json.equals(c.getString(1)),"CONTROL_REPLAY");
        }
    }
    static Result advance(DbStore store,ResearchTaskQueueR967.Lease lease,Action action,PreparedProtocol prepared,
                          Plan plan,long deadline)throws IOException{
        Page page=new Page(plan,action.id,action.protocol,prepared.inputHash,prepared.trainEnd);
        page.restore(store.readable());
        if(page.first==N){
            Result result=new Result(plan,page.frames,page.key,page.ns);
            verify(store.readable(),action.id,prepared.inputHash,plan.child.ast.structuralHash,result);
            return result;
        }
        try(DevelopmentInputCP9.Input data=prepared.crossInputR24()){
            need(data.rowCount()==prepared.rows&&data.issue(prepared.rows-1).equals(prepared.lastIssue),"SOURCE");
            while(page.frames.size()<N&&page.frames.size()-page.first<4){
                if(page.frames.size()>page.first&&System.nanoTime()+12_000_000L>=deadline)break;
                try{ResearchWorkBudgetR927.checkpoint();if(System.nanoTime()>=deadline)throw new DevelopmentProductionCP12.Wait("TIME_BUDGET_EXCEEDED");page.add(data,prepared.trainEnd);}
                catch(ResearchWorkBudgetR927.Yield|DevelopmentProductionCP12.Wait pause){
                    if(page.frames.size()==page.first)throw pause;
                    break;
                }
            }
        }
        final Result complete=page.frames.size()<N?null:new Result(plan,page.frames,page.key,page.ns);
        store.coordinatorForResearchR952().runAtomicWrite("R24_PAIRED_CROSS_CONTROL",db->{
            if(!ResearchTaskQueueR967.owns(db,lease))return false;
            Action current=EvolutionControllerR952.readAction(db,lease);
            need("PROPOSED".equals(current.state)&&action.fingerprint.equals(current.fingerprint),"ACTION");
            if(prepared.historyGeneration!=DevelopmentProductionCP12.historyGeneration(db))
                throw new DevelopmentProductionCP12.Wait("TRAIN_HISTORY_CHANGED");
            page.save(db,complete);
            if(!ResearchTaskQueueR967.yield(db,lease,lease.cursor,"R24_CROSS_"+page.frames.size(),0))
                throw new IllegalStateException("R24_CROSS_LEASE");
            return true;
        },false);
        // The next claimant independently reads and replays the committed control.
        return null;
    }
}
