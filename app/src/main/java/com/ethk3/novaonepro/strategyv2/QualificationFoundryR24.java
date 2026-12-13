package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.QualificationCaseR24.*;
import static com.ethk3.novaonepro.strategyv2.QualificationTrialR24.*;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.require;
import static com.ethk3.novaonepro.strategyv2.ResearchDutyR24.hash;
import static com.ethk3.novaonepro.strategyv2.StructuralProposalR26.Proposal;

/**
 * R26 owner of independent development after a sealed failure. Component
 * screening is a contrast, not a birth of an improved policy. Only a later
 * snapshot may register the measured intervention with HypothesisStoreR31.
 */
public final class QualificationFoundryR24 {
    private QualificationFoundryR24(){}
    public static final String STEP="R24_QUALIFICATION_FOUNDRY_1";
    static final String ARM="r24_qualification_arm",PAGE="r24_qualification_page";
    static final String SCREEN="WAIT_ABLATION",ADAPT="WAIT_R26",RECHECK="WAIT_MEASURED_RETEST",
            TRAIN="PROGRAM_AWAITS_TRAINING",SCORING="ABLATION_AWAITS_TRAINING";
    static final String SCHEMA="R24_ARCHIVED_QUALIFICATION_STUDY",MEASURE="R24_SCREEN_ONLY:";
    static final String PREREG="R24_COMPONENT_SCREEN_V1",READY="WAIT_NEW_CONFIRMATION";
    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+ARM+"(trial TEXT,arm TEXT,campaign TEXT NOT NULL,policy TEXT NOT NULL,"
                +"canonical TEXT NOT NULL,operation TEXT NOT NULL,role TEXT NOT NULL,PRIMARY KEY(trial,arm),"
                +"UNIQUE(campaign,trial,policy)) WITHOUT ROWID");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_qualification_lookup ON "+ARM+"(campaign,policy)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+PAGE+"(trial TEXT,policy TEXT,start INTEGER,stop INTEGER NOT NULL,"
                +"checkpoint TEXT NOT NULL,payload TEXT NOT NULL,digest TEXT NOT NULL,PRIMARY KEY(trial,policy,start),"
                +"CHECK(stop-start BETWEEN 1 AND 16)) WITHOUT ROWID");
        for(String table:new String[]{ARM,PAGE})for(String op:new String[]{"UPDATE","DELETE"})
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_"+op+" BEFORE "+op+" ON "+table+
                    " BEGIN SELECT RAISE(ABORT,'R24_IMMUTABLE_TRIAL_INPUT'); END");
    }
    static boolean installedR26(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE name='"+ARM+"' AND type='table'",null)){
            return c.moveToFirst();
        }
    }
    static final class Removal {
        final ModelGenomeSU2 drop,single;
        final String component;
        final boolean singleIsOriginal;
        Removal(ModelGenomeSU2 drop,ModelGenomeSU2 single,String component,boolean singleIsOriginal){
            this.drop=drop;this.single=single;this.component=component;this.singleIsOriginal=singleIsOriginal;
        }
    }
    private static ModelGenomeSU2 sub(ModelGenomeSU2 base,List<ModelGenomeSU2.Member> retained){
        return new ModelGenomeSU2(retained,retained.size()==1?"STATIC":base.pool,
                base.sink,base.gate,base.coverage,base.metaC,base.calibrated);
    }
    static Removal removal(ModelGenomeSU2 parent,int look){
        if(parent.members.size()>1){
            // The index is registered independently of all subsequent outcomes.
            // No choice of an offending component has been made here.
            int index=(look-1)%parent.members.size();
            List<ModelGenomeSU2.Member> retained=new ArrayList<>(parent.members);
            ModelGenomeSU2.Member member=retained.remove(index);
            ModelGenomeSU2 single=sub(parent,Collections.singletonList(member)),drop=sub(parent,retained);
            if(single.key().equals(drop.key()))return null;
            return new Removal(drop,single,"MEMBER_"+index+"_"+single.key(),false);
        }
        List<Proposal> available=new ArrayList<>();
        for(Proposal p:StructuralProposalR26.mechanismChildren(parent))
            if(StructuralProposalR26.control(p.genome)&&!p.genome.key().equals(parent.key()))available.add(p);
        if(available.isEmpty())return null;
        Proposal p=available.get((look-1)%available.size());
        // The original is itself a single learner. The third arm is an
        // additional one-family reference with the same gate and schedule.
        ModelGenomeSU2 alternate=FamilyRegistryR26.genome("R26F01".equals(parent.members.get(0).kind)?"F02":"F01");
        return new Removal(p.genome,sub(parent,alternate.members),p.operation,true);
    }

    static final class Study {
        final Original o;
        final String before,metadata,component,prior,blocked;
        final ResearchHypothesisR31.Hypothesis h;
        final Map<String,Proposal> arms=new LinkedHashMap<>();
        final Map<String,Object> programs=new LinkedHashMap<>();
        final boolean screen;
        Study(Original original,String state,String previous,String snapshot,long through){
            o=original;before=state;prior=previous;
            screen=SCREEN.equals(before);
            boolean retest=RECHECK.equals(before);
            require((screen||retest)?PAIR.equals(o.reason):ADAPT.equals(state)
                    &&(CAL.equals(o.reason)||COVERAGE.equals(o.reason)),"ARCHIVE_ROUTE");
            require(retest==ResearchDutyR24.hex(prior),"ARCHIVE_PRIOR");
            ModelGenomeSU2 source=ModelGenomeSU2.parse(o.program);
            Removal r=PAIR.equals(o.reason)?removal(source,o.look):null;
            component=r==null?"":r.component;
            h=o.hypothesis(retest?component:"");
            ModelGenomeSU2 changed=null;
            if(!screen&&!retest){
                List<Proposal> edit=FailureDirectedResearchR26.routeR31(source,h);
                if(edit.size()==1)changed=edit.get(0).genome;
            }else if(r!=null)changed=r.drop;
            ModelGenomeSU2 parent=source.bindBirth(snapshot,through);
            ModelGenomeSU2 child=changed==null?null:changed.bindBirth(snapshot,through);
            ModelGenomeSU2 single=screen&&r!=null?r.single.bindBirth(snapshot,through):null;
            if(child==null||parent.key().equals(child.key())||screen&&(single==null
                    ||single.key().equals(parent.key())||single.key().equals(child.key())))
                blocked=PAIR.equals(o.reason)?"DISTINCT_COMPONENT_CONTRAST_REQUIRED":
                        CAL.equals(o.reason)?"REQUIRES_DIFFERENT_CALIBRATION_OPERATOR":"REQUIRES_HIGHER_COVERAGE_TIER";
            else if(!screen&&StructuralProposalR26.control(child))blocked="MEASURED_CONTROL_REQUIRES_EXECUTABLE_REPLACEMENT";
            else blocked="";
            Map<String,Object> m=new LinkedHashMap<>();
            m.put("schema",SCHEMA);m.put("adapter",ADAPTER);m.put("sourceRole","REVEALED_FAILED_LOOK");
            m.put("sourceId",o.id);m.put("sourceState",before);m.put("executionCommit",o.version);
            m.put("parentPolicy",o.policy);m.put("failureEvidenceDigest",o.proof);m.put("failureReason",o.reason);
            m.put("failureWindowToExclusive",o.end);m.put("failureActs",o.a.verdict.acts);
            m.put("researchSnapshot",snapshot);m.put("sourceThrough",through);
            m.put("componentProbe",component);m.put("priorResult",prior);m.put("hypothesisR31",h.json());
            m.put("inheritsEvidence",false);m.put("selector","FIRST_REGISTERED_MEMBER_BY_LOOK");
            m.put("blocker",blocked);
            if(screen){
                m.put("dispatchR31",PREREG);
                m.put("originalIsSingle",r!=null&&r.singleIsOriginal);
                m.put("costControl","SAME_WEIGHTS_AND_GATE_CYCLIC_K3_OFFSET_ONE_VS_ZERO");
                m.put("criterion","200_COMMON_ACTIONS_NET_GAIN_POSITIVE_VS_PARENT_SINGLE_AND_COST");
            }else if(h.supported()){
                ResearchHypothesisR31.Registry registry=new ResearchHypothesisR31.Registry();
                registry.register(h);
                m.put("dispatchR31",registry.dispatch(h));m.put("criterion",h.prediction);
                if(child!=null)m.put("targetRate",child.coverage);
            }
            List<Map<String,Object>> children=new ArrayList<>();
            if(blocked.isEmpty()){
                add(m,children,"FULL",parent,"PRESERVE_PARENT_STRUCTURE","NO_OP");
                if(screen){
                    add(m,children,"DROP",child,"MASK_COMPONENT_IN_CONTROL","MEASUREMENT_ONLY");
                    add(m,children,"SINGLE",single,"SINGLE_FAMILY_CONTROL","MEASUREMENT_ONLY");
                }else{
                    require(h.supported(),"INVALID_MEASURED_HYPOTHESIS");
                    add(m,children,"EDIT",child,h.action,retest?"STRUCTURAL_CANDIDATE":"PARAMETER_VARIANT");
                }
            }
            m.put("children",children);metadata=JsonR27.write(m);
        }
        private void add(Map<String,Object> event,List<Map<String,Object>> list,String role,
                         ModelGenomeSU2 fresh,String op,String category){
            Map<String,Object> e=new LinkedHashMap<>(event);
            e.put("childPolicy",fresh.key());e.put("operator",op);e.put("category",category);e.put("role",role);
            Proposal p=new Proposal(fresh,o.policy,(screen?MEASURE:"FAILURE_GUIDED_V1:")+JsonR27.write(e),
                    screen?"MEASUREMENT_ONLY":category);
            arms.put(role,p);programs.put(role,fresh.text());
            Map<String,Object> entry=new LinkedHashMap<>();
            entry.put("policy",fresh.key());entry.put("operator",op);entry.put("category",category);
            list.add(entry);
        }
        Contract trial(String snapshot,long revision,long first,long through,long opened,int n){
            return new Contract(o,R26,before,h.id,snapshot,revision,first,through,opened,n*3/5,n-n*3/5,
                    JsonR27.write(programs),metadata);
        }
    }
    @SuppressWarnings("unchecked") private static Map<String,Object> obj(String s){
        return (Map<String,Object>)JsonR27.parse(s);
    }
    /** A measurement has to have been sealed before the independent retest starts. */
    static String prior(SQLiteDatabase db,Original o,String status,long first,long opened){
        if(!RECHECK.equals(status))return "";
        try(Cursor c=db.rawQuery("SELECT p.last,p.proof,r.state,r.summary,r.proof,r.finished FROM "+WORK+
                " w JOIN "+PLAN+" p ON p.id=w.trial JOIN "+RESULT+" r ON r.id=p.id WHERE w.id=? AND p.case_id=?"
                +" AND w.status=? AND p.owner_proof=? AND p.stage=? AND p.engine=?",
                new String[]{o.id,o.id,status,o.proof,SCREEN,R26})){
            require(c.moveToFirst()&&RECHECK.equals(c.getString(2))&&hash(c.getString(1),RECHECK,c.getString(3))
                    .equals(c.getString(4)),"MISSING_ABLATION");
            Map<String,Object> summary=obj(c.getString(3));
            Removal r=removal(ModelGenomeSU2.parse(o.program),o.look);
            require(r!=null&&r.component.equals(summary.get("component"))&&Boolean.TRUE.equals(summary.get("gain"))
                    &&ROLE.equals(summary.get("role")),"MEASUREMENT_CHANGED");
            return c.getLong(0)<first&&c.getLong(5)<opened?c.getString(4):null;
        }
    }
    static ResearchHypothesisR31.Hypothesis contract(SQLiteDatabase db,Map<String,Object> m){
        String state=(String)m.get("sourceState");
        Original o=read(db,(String)m.get("sourceId"),(String)m.get("failureEvidenceDigest"),state);
        Study s=new Study(o,state,(String)m.get("priorResult"),(String)m.get("researchSnapshot"),
                ((Number)m.get("sourceThrough")).longValue());
        require(!s.screen&&s.blocked.isEmpty()&&s.metadata.equals(JsonR27.write(m)),"ARCHIVE_CONTRACT");
        return s.h;
    }

    static void prepare(SQLiteDatabase db,ModelPublicationR31.Plan plan,FoundryCampaignR26.Snapshot s,
                        String snapshot,int reserved,List<Proposal> proposals)throws IOException{
        int n=s.draws.length,from=n*3/5;
        if(n-from<200||!installedR26(db)||s.ordinal[from]+n-from-1!=s.through
                ||!HypothesisStoreR31.canAdmitResearchR31(db,n,reserved+1))return;
        String[] routes={RECHECK,SCREEN,ADAPT};
        // Oldest due first. A previously measured case can be held for a new
        // window without obstructing another failure class.
        Original winner=null;Study selected=null;
        for(String state:routes){
            Original o=QualificationCaseR24.next(db,state,s.ordinal[from],s.opened[from]);
            if(o==null||winner!=null&&winner.revealed<=o.revealed)continue;
            String previous=prior(db,o,state,s.ordinal[from],s.opened[from]);
            if(previous==null)continue;
            Study study=new Study(o,state,previous,snapshot,s.through);
            if(!study.screen&&study.arms.containsKey("EDIT")){
                String key=study.arms.get("EDIT").genome.key();
                boolean bound=false;
                for(Proposal other:proposals)if(other.operation.startsWith("FAILURE_GUIDED_V1:")
                        &&key.equals(other.genome.key()))bound=true;
                if(bound)continue;
            }
            winner=o;selected=study;
        }
        if(selected==null)return;
        plan.put("QUALIFICATION_DUTY",winner.id,winner.id,winner.proof,selected.before,selected.metadata);
        proposals.addAll(selected.arms.values());
    }
    static void publish(SQLiteDatabase db,ModelPublicationR31.Plan p,Object[] root,Object[] item){
        String campaign=(String)root[0],snapshot=(String)root[1],state=(String)item[2];
        long through=((Number)root[2]).longValue(),first=((Number)root[11]).longValue(),
                opened=((Number)root[12]).longValue();
        int n=((Number)root[9]).intValue();
        Original o=read(db,(String)item[0],(String)item[1],state);
        String previous=prior(db,o,state,first,opened);
        require(db.inTransaction()&&p.count("QUALIFICATION_DUTY")==1&&previous!=null&&p.now>=opened
                &&o.revealed<opened&&o.end<=first&&n-n*3/5>=200&&snapshot.equals(p.source)
                &&HypothesisStoreR31.canAdmitResearchR31(db,n,1),"QUALIFICATION_BOUNDARY");
        Study study=new Study(o,state,previous,snapshot,through);
        require(study.metadata.equals(item[3]),"ARCHIVED_ATTEMPT_CHANGED");
        if(!study.blocked.isEmpty()){
            advance(db,o,state,"WAIT_ADAPTER",study.blocked,study.h.id,previous,p.now);
            return;
        }
        Contract t=study.trial(snapshot,p.sourceGeneration,first,through,opened,n);
        t.store(db,p.now);
        for(String name:study.arms.keySet()){
            Proposal a=study.arms.get(name);
            String key=a.genome.key();
            try(Cursor c=db.rawQuery("SELECT 1 FROM r26_evolution e JOIN r26_candidate x USING(campaign_id,policy_hash)"
                    +" WHERE e.campaign_id=? AND e.policy_hash=? AND e.parent=? AND e.operation=? AND e.category=?"
                    +" AND x.canonical_text=? AND x.cursor=0 AND x.status='READY'",new String[]{campaign,key,
                        o.policy,a.operation,a.category,a.genome.text()})){
                require(c.moveToFirst(),"QUALIFICATION_ARM");
            }
            db.execSQL("INSERT INTO "+ARM+" VALUES(?,?,?,?,?,?,?)",
                    new Object[]{t.id,name,campaign,key,a.genome.text(),a.operation,ROLE});
        }
        if(!study.screen)
            HypothesisStoreR31.registerWithinR31(db,campaign,snapshot,n,(String)root[10],through,study.metadata,p.now);
        advance(db,o,state,study.screen?SCORING:TRAIN,"AWAIT_ALL_SAME_SELECT_CHECKPOINTS",t.hypothesis,t.id,p.now);
    }
    static String tracker(SQLiteDatabase db,String campaign,String policy){
        if(!installedR26(db))return null;
        try(Cursor c=db.rawQuery("SELECT a.trial FROM "+ARM+" a JOIN "+WORK+" w ON a.trial=w.trial"
                +" WHERE a.campaign=? AND a.policy=? AND w.status=? AND a.role=?",
                new String[]{campaign,policy,SCORING,ROLE})){
            return c.moveToFirst()?c.getString(0):null;
        }
    }
    static boolean dedicated(SQLiteDatabase db,String campaign,String policy){
        try(Cursor c=db.rawQuery("SELECT 1 FROM r26_candidate WHERE campaign_id=? AND policy_hash=?"
                +" AND instr(operation,?)=1",new String[]{campaign,policy,MEASURE})){
            return c.moveToFirst();
        }
    }
    static void page(SQLiteDatabase db,String campaign,String policy,String id,
                     List<HypothesisStoreR31.Sample> rows,FoundryCampaignR26.Snapshot s,String checkpoint){
        if(rows.isEmpty())return;
        int from=rows.get(0).index,to=from+rows.size(),offset=s.draws.length*3/5;
        if(!id.equals(tracker(db,campaign,policy)))return; // Conflict quarantined concurrently.
        require(db.inTransaction()&&from>=offset&&rows.size()<=16&&to<=s.draws.length
                &&ResearchDutyR24.hex(checkpoint),"SCREEN_BOUNDS");
        List<Object> samples=new ArrayList<>();
        for(HypothesisStoreR31.Sample r:rows){
            require(r.index==from+samples.size()&&r.ordinal==s.ordinal[r.index]&&r.position>=1&&r.position<=10
                    &&r.mask>0&&r.mask<1024&&Integer.bitCount(r.mask)==3,"SCREEN_ROW");
            int label=s.draws[r.index][r.position-1]-1;
            require(label>=0&&label<10&&r.hit==((r.mask&(1<<label))!=0),"SCREEN_SETTLEMENT");
            samples.add(Arrays.asList(r.ordinal,r.position,r.mask,r.act,label));
        }
        String body=JsonR27.write(samples);
        db.execSQL("INSERT INTO "+PAGE+" VALUES(?,?,?,?,?,?,?)",new Object[]{id,policy,from,to,checkpoint,body,
                hash(id,policy,from,to,checkpoint,body)});
    }

    private static final class Trace {
        final double[] utility;
        final boolean[] active;
        final List<String> hashes=new ArrayList<>();
        int seen,acts,hits;
        long cpu;
        Trace(int n){utility=new double[n];active=new boolean[n];}
        void add(boolean act,int mask,int digit,int offset){
            int projected=((mask<<offset)|(mask>>>(10-offset)))&1023;
            boolean hit=(projected&(1<<digit))!=0;
            active[seen]=act;
            if(act){
                acts++;if(hit)hits++;
                utility[seen]=(hit?1:0)-StatsR27.BASE;
            }
            seen++;
        }
        List<Object> summary(){return Arrays.asList(seen,acts,hits,cpu,hash(hashes));}
    }
    private static int num(Object v){return ((Number)v).intValue();}
    private static long lng(Object v){return ((Number)v).longValue();}
    private static Trace trace(SQLiteDatabase db,String campaign,Contract t,String policy,Trace sham){
        Trace out=new Trace(t.n);
        try(Cursor c=db.rawQuery("SELECT a.start,a.stop,a.checkpoint,a.payload,a.digest,r.through_sample "
                +"FROM "+PAGE+" a LEFT JOIN r26_checkpoint_receipt r ON r.checkpoint_hash=a.checkpoint"
                +" AND r.policy_hash=a.policy AND r.snapshot_hash=? AND r.scope='EXPOSED_HISTORY'"
                +" WHERE a.trial=? AND a.policy=? ORDER BY a.start",new String[]{campaign,t.id,policy})){
            while(c.moveToNext()){
                ExecutionBudgetR26.poll();
                int start=c.getInt(0),stop=c.getInt(1);
                String key=c.getString(2),body=c.getString(3),proof=c.getString(4);
                require(start==out.seen+t.offset&&stop<=t.offset+t.n&&stop==c.getInt(5)
                        &&hash(t.id,policy,start,stop,key,body).equals(proof),"MUTATED_CONTRAST");
                List<?> page=(List<?>)JsonR27.parse(body);
                require(page.size()==stop-start,"TRUNCATED_CONTRAST");
                out.hashes.add(proof);
                for(Object row:page){
                    List<?> r=(List<?>)row;
                    int pos=num(r.get(1)),mask=num(r.get(2)),label=num(r.get(4));
                    boolean act=(Boolean)r.get(3);
                    require(lng(r.get(0))==t.first+out.seen&&pos>=1&&pos<=10&&mask>0&&mask<1024
                            &&Integer.bitCount(mask)==3&&label>=0&&label<10,"CONTRAST_ORDINAL");
                    out.add(act,mask,label,0);
                    if(sham!=null)sham.add(act,mask,label,1);
                }
            }
        }
        if(sham!=null)sham.hashes.addAll(out.hashes);
        return out;
    }
    private static String guard(SQLiteDatabase db,String campaign,Contract t,long[] cpu,boolean[] complete){
        List<Object> rows=new ArrayList<>();
        Map<String,Object> programs=obj(t.programs);
        for(String role:programs.keySet()){
            String program=(String)programs.get(role),key=ModelGenomeSU2.parse(program).key();
            try(Cursor c=db.rawQuery("SELECT x.status,x.cursor,x.state_hash,x.checkpoint_hash,x.service_cpu_ms,"
                    +"x.canonical_text,a.canonical,a.policy,a.operation FROM "+ARM+" a JOIN r26_candidate x "
                    +"ON x.policy_hash=a.policy AND x.campaign_id=a.campaign WHERE a.trial=? AND a.arm=?"
                    +" AND a.campaign=? AND a.role=?",new String[]{t.id,role,campaign,ROLE})){
                require(c.moveToFirst()&&key.equals(c.getString(7))&&program.equals(c.getString(5))
                        &&program.equals(c.getString(6)),"SCREEN_PROGRAM_CHANGED");
                int i=rows.size();
                cpu[i]=c.getLong(4);
                String status=c.getString(0);
                complete[0]&=(status.equals("DONE")||SCREEN.equals(t.stage)&&status.equals("SCREEN_DONE"))
                        &&c.getInt(1)==t.offset+t.n&&cpu[i]>0&&ResearchDutyR24.hex(c.getString(2))
                        &&ResearchDutyR24.hex(c.getString(3));
                rows.add(Arrays.asList(role,key,status,c.getInt(1),c.getString(2),c.getString(3),cpu[i],c.getString(8)));
            }
        }
        return hash(t.proof,campaign,rows);
    }
    private static final String SHORT="INCOMPLETE_DEVELOPMENT",NO_GAIN="TRAINED_NO_GAIN";
    private static String screen(SQLiteDatabase db,String campaign,Contract t,long[] cpu,Map<String,Object> summary){
        Trace cost=new Trace(t.n);
        Map<String,Trace> data=new LinkedHashMap<>();
        Map<String,Object> programs=obj(t.programs);
        int i=0;
        for(String arm:programs.keySet()){
            String policy=ModelGenomeSU2.parse((String)programs.get(arm)).key();
            Trace a=trace(db,campaign,t,policy,arm.equals("DROP")?cost:null);
            a.cpu=cpu[i++];data.put(arm,a);
            summary.put(arm,a.summary());
            if(a.seen!=t.n)return SHORT;
        }
        Trace full=data.get("FULL"),drop=data.get("DROP"),single=data.get("SINGLE");
        cost.cpu=drop.cpu;
        summary.put("COST_ROTATE_K3",cost.summary());
        summary.put("component",obj(t.contract).get("componentProbe"));
        int common=0;
        double[] gross=new double[3],paired=new double[3];
        Trace[] controls={full,single,cost};
        for(int j=0;j<t.n;j++){
            boolean shared=drop.active[j]&&full.active[j]&&single.active[j];
            if(shared)common++;
            for(int k=0;k<controls.length;k++){
                double gain=drop.utility[j]-controls[k].utility[j];
                gross[k]+=gain;
                if(shared)paired[k]+=gain;
            }
        }
        boolean gain=common>=200;
        for(int k=0;k<3;k++){
            // CPU cost uses the same rule as the ordinary SELECT ledger.
            double penalty=drop.cpu/60000.0;
            gain&=gross[k]>penalty&&paired[k]>penalty;
            summary.put("vs_"+new String[]{"full","single","cost"}[k],Arrays.asList(
                    (gross[k]-penalty)/t.n,common==0?null:(paired[k]-penalty)/common));
        }
        summary.put("common",common);summary.put("gain",gain);
        return common<200?"INSUFFICIENT_PAIRED_ACTIONS":gain?RECHECK:NO_GAIN;
    }

    private static final class Calibration {
        final long[] n=new long[10];
        final double[] residual=new double[10];
        int seen;
        void record(double p,boolean hit){
            require(Double.isFinite(p)&&p>=0&&p<=1,"BAD_CALIBRATION_FORECAST");
            int k=Math.min(9,(int)(p*10));
            n[k]++;residual[k]+=p-(hit?1:0);seen++;
        }
        double ece(){
            double sum=0;for(double r:residual)sum+=Math.abs(r);
            return sum/seen;
        }
    }
    private static boolean betterCalibration(SQLiteDatabase db,String campaign,Contract t,Map<String,Object> r,
                                             Map<String,Object> summary){
        Calibration edit=new Calibration(),full=new Calibration();
        try(Cursor c=db.rawQuery("SELECT a.phat,a.hit,b.phat,b.hit FROM r31_hypothesis_select a"
                +" JOIN r31_hypothesis_select b USING(campaign_id,sample_index,ordinal,snapshot_hash,position)"
                +" WHERE a.campaign_id=? AND a.policy_hash=? AND b.policy_hash=? AND a.snapshot_hash=?"
                +" AND a.phat IS NOT NULL AND b.phat IS NOT NULL ORDER BY a.sample_index",
                new String[]{campaign,(String)r.get("child"),(String)r.get("control"),t.source})){
            while(c.moveToNext()){
                edit.record(c.getDouble(0),c.getInt(1)==1);
                full.record(c.getDouble(2),c.getInt(3)==1);
            }
        }
        summary.put("pairedPositions",edit.seen);
        if(edit.seen<200)return false;
        summary.put("editECE10",edit.ece());summary.put("parentECE10",full.ece());
        return edit.ece()<full.ece();
    }
    private static String paired(SQLiteDatabase db,String campaign,Contract t,String outcomes,Map<String,Object> summary){
        Map<String,Object> m=obj(t.contract);
        for(Object row:(List<?>)JsonR27.parse(outcomes)){
            String raw=JsonR27.write(row);
            Map<String,Object> r=obj(raw);
            if(!t.hypothesis.equals(r.get("hypothesis")))continue;
            require(Objects.equals(campaign,r.get("campaign"))&&t.source.equals(r.get("snapshot"))
                    &&"SELECT".equals(r.get("role"))&&num(r.get("expectedRows"))==t.n,"WRONG_OUTCOME");
            summary.put("receipt",StatsR27.sha256(raw));summary.put("child",r.get("child"));
            summary.put("parent",r.get("control"));summary.put("state",r.get("state"));
            if(!"PAIRED_SELECT_COMPLETE".equals(r.get("state"))||num(r.get("pairedRows"))!=t.n)return SHORT;
            double gain=((Number)r.get("netCredit")).doubleValue();
            boolean ok=gain>=0;
            if(COVERAGE.equals(t.o.reason))ok&=num(r.get("childActs"))>num(r.get("controlActs"))
                    &&num(r.get("childActs"))>=t.n*((Number)m.get("targetRate")).doubleValue();
            if(CAL.equals(t.o.reason)){
                boolean better=betterCalibration(db,campaign,t,r,summary);
                if(num(summary.get("pairedPositions"))<200)return "INSUFFICIENT_SAME_POSITION_SUPPORT";
                ok&=better;
            }
            summary.put("netDevelopmentGain",gain);
            summary.put("gain",ok);
            return ok?READY:NO_GAIN;
        }
        throw new IllegalStateException("R24_QUALIFICATION_OUTCOME_MISSING");
    }
    static Contract pending(SQLiteDatabase db,String campaign){
        if(!installedR26(db))return null;
        try(Cursor c=db.rawQuery("SELECT p.id,p.case_id,p.owner_proof,p.stage,p.hypothesis,p.source,p.revision,"
                +"p.first,p.last,p.opening,p.offset,p.expected,p.programs,p.contract,w.status,p.version"
                +" FROM "+ARM+" a JOIN "+PLAN+" p ON a.trial=p.id JOIN "+WORK+" w ON p.id=w.trial"
                +" WHERE a.campaign=? AND a.arm='FULL' AND p.engine=? AND w.status IN (?,?)",
                new String[]{campaign,R26,SCORING,TRAIN})){
            if(!c.moveToFirst())return null;
            Original o=read(db,c.getString(1),c.getString(2),c.getString(14));
            Contract t=new Contract(o,R26,c.getString(3),c.getString(4),c.getString(5),c.getLong(6),c.getLong(7),
                    c.getLong(8),c.getLong(9),c.getInt(10),c.getInt(11),c.getString(12),c.getString(13),c.getString(15));
            require(t.id.equals(c.getString(0))&&!c.moveToNext(),"UNEXPECTED_FOUNDRY_OWNER");
            t.check(db);
            return t;
        }
    }
    /** Abandonment must not strand a permanent training obligation. Keep
     * every partial program and all its receipts. Only the original stage is
     * requeued, never a promoted state or an assumed positive outcome. */
    static void interrupted(SQLiteDatabase db,String campaign,long at){
        Contract t=pending(db,campaign);
        if(t==null)return;
        String cause;
        try(Cursor c=db.rawQuery("SELECT status FROM r26_foundry WHERE campaign_id=? AND snapshot_hash=?",
                new String[]{campaign,t.source})){
            require(c.moveToFirst(),"MISSING_TRIAL_SOURCE");
            cause=c.getString(0);
            if("RUNNING".equals(cause)||"DONE".equals(cause))return;
        }
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("campaign",campaign);m.put("role",ROLE);m.put("gain",false);m.put("reason",cause);
        String prior="";
        if(RECHECK.equals(t.stage)){
            try(Cursor c=db.rawQuery("SELECT p.id FROM "+PLAN+" p JOIN "+RESULT+" r USING(id)"
                    +" WHERE p.case_id=? AND p.owner_proof=? AND r.proof=? AND r.state=?",
                    new String[]{t.o.id,t.o.proof,(String)obj(t.contract).get("priorResult"),RECHECK})){
                require(c.moveToFirst(),"MISSING_SCREEN_ORIGINAL");prior=c.getString(0);
            }
        }
        end(db,t,SCREEN.equals(t.stage)?SCORING:TRAIN,"EXPIRED_BEFORE_TRAINING",cause,m,at);
        advance(db,t.o,"EXPIRED_BEFORE_TRAINING",t.stage,"FRESH_SNAPSHOT_REQUIRED",t.hypothesis,prior,at);
    }
    /** A dedicated archived study cannot join shadow admission until its
     * receipt is complete. A pre-existing canonical seed retains its own
     * pathway. The ordinary shadow owner still preregisters a fresh window. */
    static String shadowFilter(SQLiteDatabase db){
        return installedR26(db)?" AND (instr(a.operation,'"+SCHEMA+"')=0 OR EXISTS(SELECT 1 FROM "+ARM+
                " q JOIN "+RESULT+" r ON q.trial=r.id JOIN "+WORK+" w ON q.trial=w.trial"
                +" WHERE q.campaign=a.campaign_id AND q.policy=a.policy_hash AND q.arm='EDIT'"
                +" AND r.state='"+READY+"' AND w.status=r.state)) ":"";
    }
    static void prepareFinish(SQLiteDatabase db,ModelPublicationR31.Plan p,String campaign,String outcomes){
        Contract t=pending(db,campaign);
        if(t==null)return;
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("campaign",campaign);result.put("role",ROLE);result.put("formal",false);
        result.put("source",t.source);result.put("first",t.first);result.put("last",t.last);
        boolean[] complete={true};long[] cpu=new long[3];
        String immutable=guard(db,campaign,t,cpu,complete);
        result.put("trainingComplete",complete[0]);
        String state=!complete[0]?SHORT:SCREEN.equals(t.stage)?screen(db,campaign,t,cpu,result)
                :paired(db,campaign,t,outcomes,result);
        p.put("QUALIFICATION_FINISH",t.id,t.id,t.proof,immutable,state,JsonR27.write(result));
    }
    static void finish(SQLiteDatabase db,ModelPublicationR31.Plan p,String campaign){
        Contract t=pending(db,campaign);
        if(t==null)return; // Source may be quarantined after preparation.
        ModelPublicationR31.Item item=p.item("QUALIFICATION_FINISH",t.id);
        require(item!=null&&p.count("QUALIFICATION_FINISH")==1&&t.source.equals(p.source),"MISSING_FINISH");
        Object[] v=item.values;
        boolean[] complete={true};
        require(t.id.equals(v[0])&&t.proof.equals(v[1])&&guard(db,campaign,t,new long[3],complete).equals(v[2]),
                "STALE_FINISH");
        String state=(String)v[3];
        Map<String,Object> result=obj((String)v[4]);
        boolean screen=SCREEN.equals(t.stage);
        require(ROLE.equals(result.get("role"))&&t.source.equals(result.get("source"))
                &&campaign.equals(result.get("campaign"))&&(complete[0]||SHORT.equals(state))
                &&(!READY.equals(state)||!screen)&&(!RECHECK.equals(state)||screen),"UNSAFE_RESULT");
        if(complete[0]&&!screen){
            try(Cursor c=db.rawQuery("SELECT payload,payload_hash FROM r31_hypothesis_outcome WHERE campaign_id=?"
                    +" AND child_policy=? AND hypothesis_id=? AND role='SELECT'",
                    new String[]{campaign,(String)result.get("child"),t.hypothesis})){
                require(c.moveToFirst()&&StatsR27.sha256(c.getString(0)).equals(c.getString(1))
                        &&c.getString(1).equals(result.get("receipt")),"RECEIPT_MISMATCH");
            }
        }
        end(db,t,screen?SCORING:TRAIN,state,RECHECK.equals(state)?"FRESH_NONOVERLAPPING_COMPONENT_RETEST":
                READY.equals(state)?"FRESH_SEALED_CONFIRMATION_REQUIRED":"NO_INHERITED_QUALIFICATION",result,p.now);
    }
}
