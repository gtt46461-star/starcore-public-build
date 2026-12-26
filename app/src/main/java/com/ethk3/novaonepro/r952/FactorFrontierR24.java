package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.*;
import com.ethk3.novaonepro.strategyv2.HashingSU1;
import java.io.*;
import java.nio.ByteBuffer;
import java.util.*;
import static com.ethk3.novaonepro.r952.OpportunityPlanR24.*;
import static com.ethk3.novaonepro.r952.DevelopmentScreenR24.*;

/** QF02/DX02. Compare real development siblings with the existing A19
 * numerical kernel. Use the actual one-position 10-way score tapes and the
 * independent five scoring passes. Do not fabricate a ten-position model,
 * a probability calibrator, or a second confirmation path. */
final class FactorFrontierR24 {
    static final String GROUP="r24_factor_registration", POINT="r24_factor_point",
            FINAL="r24_factor_comparison", ACTION="r24_factor_redirect";
    static final long BUDGET_NS=GlobalResearchScheduleR932.CAPTURE_COST_US_CP11*1000L;
    static final String PRIORITY="FIXED_FIRST_ABLATION|CE_BRIER_TOP3_P95|4X30_NO_WORSE|NO_CONFIRMATION";
    static final String VERSION=HashingSU1.fields(CONTRACT,PRIORITY,POLICY,"5x120",TrainingCodeIdentityR964.SHA256);
    private FactorFrontierR24(){}
    static void install(SQLiteDatabase db){
        gaps(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+GROUP+"(pair INTEGER PRIMARY KEY,registered INTEGER NOT NULL,"+
                "first_issue TEXT NOT NULL,last_issue TEXT NOT NULL,position INTEGER NOT NULL,control TEXT NOT NULL,"+
                "variant TEXT NOT NULL,policy TEXT NOT NULL,digest TEXT UNIQUE NOT NULL,"+
                "CHECK(control<>variant AND position BETWEEN 1 AND 10 AND length(digest)=64))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+POINT+"(pair INTEGER NOT NULL,side INTEGER NOT NULL,"+
                "artifact TEXT UNIQUE NOT NULL,identity TEXT UNIQUE NOT NULL,contents TEXT NOT NULL,seal TEXT NOT NULL,"+
                "PRIMARY KEY(pair,side),CHECK(side IN (0,1) AND length(seal)=64))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+FINAL+"(pair INTEGER PRIMARY KEY,plan TEXT UNIQUE NOT NULL,"+
                "comparison TEXT UNIQUE NOT NULL,selected TEXT NOT NULL,reason TEXT NOT NULL,research_hint TEXT NOT NULL,"+
                "committed INTEGER NOT NULL,seal TEXT UNIQUE NOT NULL,CHECK(length(seal)=64))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+ACTION+"(pair INTEGER PRIMARY KEY,seal TEXT NOT NULL,baseline TEXT NOT NULL,"+
                "actual TEXT NOT NULL,variant INTEGER NOT NULL,program TEXT NOT NULL,outcome TEXT NOT NULL,at INTEGER NOT NULL,"+
                "receipt TEXT NOT NULL CHECK(length(receipt)=64))");
        for(String t:new String[]{GROUP,POINT,FINAL,ACTION}){
            for(String op:new String[]{"DELETE","UPDATE","INSERT"}){
                String key=t.equals(POINT)?"(pair=NEW.pair AND side=NEW.side) OR artifact=NEW.artifact OR identity=NEW.identity":
                        t.equals(GROUP)?"pair=NEW.pair OR digest=NEW.digest":
                        t.equals(FINAL)?"pair=NEW.pair OR plan=NEW.plan OR comparison=NEW.comparison OR seal=NEW.seal":"pair=NEW.pair";
                String guard="INSERT".equals(op)?" WHEN EXISTS(SELECT 1 FROM "+t+" WHERE "+key+")":"";
                db.execSQL("CREATE TRIGGER IF NOT EXISTS "+t+"_lock_"+op+" BEFORE "+op+" ON "+t+guard+
                        " BEGIN SELECT RAISE(ABORT,'R24_FACTOR_ORIGINAL_IMMUTABLE'); END");
            }
        }
    }
    static OpportunityPlanR24 plan(int pair,long at,int position,String cutoff,String a,String b){
        long last=TargetIssueResolver.sequenceOrdinalSU1(cutoff);
        return new OpportunityPlanR24("FACTOR_"+pair,Arrays.asList(a,b),Role.DEVELOPMENT,
                TargetIssueResolver.fromSequenceOrdinalSU1(last-N+1),cutoff,position,
                "PK10_POSITION_3_OF_10",UNKNOWN,"ALL_120_POLICY_TOP3_ASC",VERSION,BUDGET_NS,at);
    }
    static void freeze(SQLiteDatabase db,FactorStudyR24.Arm a,FactorStudyR24.Arm b,long at){
        check(db.inTransaction()&&a.side==0&&b.side==1&&a.pair==b.pair&&a.issue.equals(b.issue)
                &&a.position==b.position&&a.digit==b.digit,"PAIRED_COMMIT");
        OpportunityPlanR24 p=plan(a.pair,at,a.position,a.issue,a.proof,b.proof);
        db.execSQL("INSERT INTO "+GROUP+" VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{a.pair,at,p.first,p.last,p.position,
                a.proof,b.proof,VERSION,p.digest});
    }
    static OpportunityPlanR24 registered(SQLiteDatabase db,int pair,CancellationSignal stop){
        try(Cursor c=db.rawQuery("SELECT * FROM "+GROUP+" WHERE pair=?",new String[]{""+pair},stop)){
            check(c.moveToFirst()&&VERSION.equals(c.getString(7)),"PLAN_VERSION");
            var p=plan(pair,c.getLong(1),c.getInt(4),c.getString(3),c.getString(5),c.getString(6));
            check(p.first.equals(c.getString(2))&&p.digest.equals(c.getString(8))&&!c.moveToNext(),"PLAN_CHANGED");
            return p;
        }
    }
    /** Reconstruct the final five chronological passes. An interrupted
     * machine generation may have many earlier pages and no complete run. */
    static final class Timings {
        final long p95,median,first,completed;
        final String digest;
        Timings(SQLiteDatabase db,String artifact,String env,long generation,long[] runs,long middle,
                long after,CancellationSignal stop){
            long[] samples=new long[N*5],totals=new long[5];
            int at=samples.length;
            long until=Long.MAX_VALUE,head=-1;
            StringBuilder trace=new StringBuilder(artifact).append('|').append(env);
            String sql="SELECT generation,environment,pass_no,start_index,sample_n,timings,sum_ns,completed"+
                    " FROM "+RUN+" WHERE artifact=? AND generation<=? ORDER BY generation DESC LIMIT 600";
            try(Cursor c=db.rawQuery(sql,new String[]{artifact,""+generation},stop)){
                while(at>0&&c.moveToNext()){
                    int pass=c.getInt(2),index=c.getInt(3),count=c.getInt(4);
                    long time=c.getLong(7);
                    check(env.equals(c.getString(1))&&pass>=0&&pass<5&&index>=0&&count>0&&count<=24&&
                            index+count<=N&&pass*N+index+count==at&&time>=after&&time<=until,"TIMING_COVERAGE");
                    if(at==samples.length){head=time;check(generation==c.getLong(0),"STALE_TIMING");}
                    until=time;at-=count;
                    ByteBuffer bytes=ByteBuffer.wrap(c.getBlob(5));
                    check(bytes.remaining()==8*count,"TIMING_PAGE");
                    long sum=0;
                    for(int i=0;i<count;i++){
                        long ns=bytes.getLong();check(ns>0&&sum<=Long.MAX_VALUE-ns,"TIMING_VALUE");
                        samples[at+i]=ns;sum+=ns;
                    }
                    check(sum==c.getLong(6)&&totals[pass]<=Long.MAX_VALUE-sum,"TIMING_PAGE_SUM");
                    totals[pass]+=sum;
                    trace.append('|').append(c.getLong(0)).append('/').append(time).append('/').append(HashingSU1.bytes(bytes.array()));
                }
            }
            check(at==0&&Arrays.equals(runs,totals)&&DevelopmentScreenR24.median(totals)==middle,"TIMING_MEDIAN");
            Arrays.sort(samples);p95=samples[569];median=middle;first=until;completed=head;
            digest=HashingSU1.text(trace.toString());
        }
    }
    static final class Dates {
        final int[] truth=new int[N];
        final String identity;
        Dates(SQLiteDatabase db,OpportunityPlanR24 p,CancellationSignal stop){
            StringBuilder list=new StringBuilder(p.digest);
            int n=0;
            String sql="SELECT issue,open_time,first_seen_at,dirty,draw_hash_v2,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 "+
                    "FROM "+DrawDependencyInputCP12.SOURCE+" WHERE issue BETWEEN ? AND ? ORDER BY issue LIMIT 121";
            try(Cursor c=db.rawQuery(sql,new String[]{p.first,p.last},stop)){
                while(c.moveToNext()){
                    Models.Draw d=new Models.Draw();
                    d.issue=c.getString(0);d.openTime=c.getLong(1);
                    check(n<N&&TargetIssueResolver.sequenceOrdinalSU1(d.issue)==p.begin+n&&
                            c.getType(3)==1&&c.getInt(3)==0&&d.openTime>0&&c.getLong(2)>0&&
                            d.openTime<=p.registered&&c.getLong(2)<=p.registered,"EXPIRED_OR_MISSING_DRAW");
                    for(int j=0;j<10;j++){
                        check(c.getType(5+j)==1&&c.getLong(5+j)>=1&&c.getLong(5+j)<=10,"DIGIT");
                        d.numbers[j]=c.getInt(5+j);
                    }
                    check(DrawHashR36.sha256V2(d).equals(c.getString(4)),"DRAW_CHANGED");
                    list.append('|').append(c.getString(4)).append('/').append(c.getLong(2));
                    truth[n++]=d.numbers[p.position-1]-1;
                }
            }
            check(n==N,"MISSING_DRAW");
            identity=HashingSU1.text(list.toString());
        }
    }
    static final String ORIGINAL="SELECT f.pair,f.side,f.proof,f.candidate,f.calendar,f.input,f.ast_hash,"+
            "s.artifact,s.model,s.tape_hash,s.mask_hash,s.tape,s.ce,s.brier,s.hits,s.baseline,s.utility,s.worst,"+
            "s.b0,s.b1,s.b2,s.b3,s.committed,c.environment,c.generation,c.n1,c.n2,c.n3,c.n4,c.n5,c.median_ns,c.updated,"+
            "f.protocol,f.updated,f.evidence,f.ast,x.receipt,h.digest,h.first_issue,h.first_target,h.rows,f.arm"+
            " FROM "+FactorStudyR24.TABLE+" f JOIN "+PLAN+" p ON p.protocol=f.protocol AND p.candidate=f.candidate"+
            " AND p.role='DEVELOPMENT' AND p.input_hash=f.input AND p.structure=f.ast_hash AND p.position=f.position"+
            " AND p.calendar=f.calendar AND p.last_issue=f.source JOIN "+SCORE+" s ON s.protocol=p.protocol"+
            " AND s.role=p.role AND s.candidate=p.candidate AND s.position=p.position AND s.structure=p.structure"+
            " AND s.calendar=p.calendar AND s.mechanism=p.mechanism AND s.first_issue=p.first_issue AND s.last_issue=p.last_issue"+
            " JOIN "+CLOCK+" c ON c.artifact=s.artifact AND c.state='READY' AND c.pass_no=5"+
            " JOIN "+TrainingEvidenceR24.FIT+" x ON x.artifact=s.artifact AND x.candidate=f.candidate AND x.model=s.model"+
            " AND x.protocol=s.protocol AND x.role=s.role AND x.committed=s.committed AND x.validation_n=120 AND x.hits=s.hits"+
            " JOIN "+TrainingEvidenceR24.HISTORY+" h ON h.protocol=f.protocol AND h.candidate=f.candidate AND h.position=f.position"+
            " AND h.input_hash=f.input AND h.last_target=f.source AND h.last_issue=f.source"+
            " AND h.role='SCDEV1_ORDERED_REPLAY' AND h.cutoff_kind='INFERRED_OPEN_MINUS_ONE'"+
            " WHERE f.pair=? AND f.state='REGISTERED' AND p.policy=? AND p.first_issue=? AND p.last_issue=? AND p.position=?"+
            " AND h.abi=? ORDER BY f.side";
    static final class Point {
        final int side;
        final String artifact,candidate,env,calendar,model,program,arm;
        final Score score;
        final Timings time;
        final Audit audit;
        final double brierTop3;
        final String identity;
        final List<String> daily;
        Point(SQLiteDatabase db,Cursor c,OpportunityPlanR24 plan,Dates d,long asOf,CancellationSignal stop){
            side=c.getInt(1);artifact=c.getString(7);candidate=c.getString(3);
            calendar=c.getString(4);model=c.getString(8);program=c.getString(6);env=c.getString(23);arm=c.getString(41);
            long committed=c.getLong(22),registered=c.getLong(33);
            String member=c.getString(2),receipt=c.getString(36);
            check(side>=0&&side<=1&&plan.roster.get(side).equals(member)&&HashingSU1.text(c.getString(34)).equals(member)
                    &&sha(c.getString(5))&&sha(program)&&sha(c.getString(32))&&sha(model)&&sha(receipt)
                    &&sha(c.getString(37))&&sha(calendar)&&valid(env)&&valid(candidate)&&valid(arm)
                    &&registered>=plan.registered&&committed>=registered&&committed<=asOf,"IDENTITY_OR_CLOCK");
            check(artifact.equals(HashingSU1.text("CP8_DEV_ARTIFACT|"+candidate+"|"+c.getString(32)+"|"+model+"|"+receipt))
                    &&candidate.equals("CP12-FACTOR-"+program.substring(0,24)),"MODEL_BINDING");
            long firstTrain=TargetIssueResolver.sequenceOrdinalSU1(c.getString(39));
            check(firstTrain<plan.begin&&TargetIssueResolver.sequenceOrdinalSU1(c.getString(38))==plan.end-c.getInt(40)+1,
                    "TRAIN_BOUNDARY");
            score=new Score(c.getBlob(11),c.getString(9));
            check(score.first.equals(plan.first)&&score.last.equals(plan.last)&&score.maskHash.equals(c.getString(10))&&
                    score.ce==c.getDouble(12)&&score.brier==c.getDouble(13)&&score.hits==c.getInt(14)
                    &&score.baseline==c.getInt(15)&&score.utility==c.getDouble(16)&&score.worst==c.getDouble(17),
                    "RECOMPUTED_METRICS");
            for(int i=0;i<4;i++)check(score.blocks[i]==c.getInt(18+i),"BLOCK");
            long[] runs=new long[5];
            for(int j=0;j<5;j++)runs[j]=c.getLong(25+j);
            time=new Timings(db,artifact,env,c.getLong(24),runs,c.getLong(30),committed,stop);
            check(time.completed==c.getLong(31)&&time.completed<=asOf,"TIMING_AFTER_READ");
            var rows=new ArrayList<Cell>();
            var days=new ArrayList<String>();
            double brier=0;
            try(DataInputStream tape=new DataInputStream(new ByteArrayInputStream(score.tape))){
                for(int i=0;i<N;i++){
                    Observation o=new Observation(tape);
                    check(o.actual==d.truth[i],"WRONG_LABEL");
                    double mass=0;
                    for(int k=0;k<10;k++)if((o.mask&(1<<k))!=0)mass+=o.p[k];
                    double e=mass-(o.hit()?1:0);brier+=e*e;
                    rows.add(new Cell(o.issue,o.raw,o.actual,o.mask,true,committed));
                    days.add(o.issue+"|"+o.mask+"|"+(o.actual+1)+"|"+(o.hit()?1:0)+"|"+Double.toHexString(mass));
                }
            }catch(IOException bad){throw new IllegalArgumentException("FACTOR_TAPE",bad);}
            brierTop3=brier/N;daily=Collections.unmodifiableList(days);
            audit=plan.audit(member,program,plan.digest,Role.DEVELOPMENT,rows,Collections.singletonList(
                    new Window(firstTrain,plan.end,Role.DEVELOPMENT,c.getString(37))));
            check(audit.selected==N&&audit.hits==score.hits,"ACTUAL_DENOMINATOR");
            identity=HashingSU1.fields(plan.digest,d.identity,c.getString(32),c.getString(5),member,program,arm,
                    HashingSU1.text(c.getString(35)),calendar,artifact,model,receipt,c.getString(37),score.digest,
                    time.digest,audit.identity,""+registered,""+committed);
        }
    }
    static final class Group {
        final int pair,winner;
        final OpportunityPlanR24 plan;
        final Point[] points=new Point[2];
        final String comparison,reason,hint;
        final String[] contents=new String[2],seals=new String[2];
        final boolean[] feasible=new boolean[2];
        final String[] outcomes=new String[2];
        Group(SQLiteDatabase db,int pair,long now,CancellationSignal stop){
            this.pair=pair;
            plan=registered(db,pair,stop);
            if(SeedBindingR35.catalog(db)||FeatureProofR24.exists(db,"research_training_protocol_v2"))
                FactorSeedR35.requireMatched(db,pair);
            Dates dates=new Dates(db,plan,stop);
            String[] args={""+pair,POLICY,plan.first,plan.last,""+plan.position,TrainingCodeIdentityR964.SHA256};
            try(Cursor c=db.rawQuery(ORIGINAL.replace(FactorStudyR24.TABLE,FactorStudyR24.table(pair)),args,stop)){
                for(int i=0;i<2;i++){
                    check(c.moveToNext()&&c.getInt(1)==i,"PAIR_INCOMPLETE");
                    check(c.getString(41).equals(ModernFamilyFactoryCP12.FactorArm.values()[pair%2*2+i].name())&&
                            HashingSU1.text(c.getString(35)).equals(c.getString(6)),"ARM_OR_AST");
                    points[i]=new Point(db,c,plan,dates,now,stop);
                }
                check(!c.moveToNext(),"DUPLICATE_POINT");
            }
            Point a=points[0],b=points[1];
            check(a.env.equals(b.env)&&a.calendar.equals(b.calendar)&&!a.model.equals(b.model)&&
                    !a.artifact.equals(b.artifact)&&!a.program.equals(b.program),"PEER_MISMATCH");
            String match=plan.together(Arrays.asList(a.audit,b.audit));
            comparison=HashingSU1.fields(plan.digest,match,a.identity,b.identity);
            List<FairModelsR24.Point> values=new ArrayList<>();
            for(int i=0;i<2;i++){
                Point p=points[i];
                feasible[i]=p.time.p95<=plan.budget;
                values.add(new FairModelsR24.Point(p.audit.member,p.artifact,comparison,N,p.score.ce,
                        p.score.brier,p.score.hits/(double)N,p.time.p95));
            }
            int choice=-1;
            String decision="";
            if(!feasible[0]||!feasible[1]){
                decision="INCOMPARABLE_COST";outcomes[0]=feasible[0]?"PEER_OVER_BUDGET":"OVER_BUDGET";
                outcomes[1]=feasible[1]?"PEER_OVER_BUDGET":"OVER_BUDGET";
            }else{
                var review=FairModelsR24.paired(values,plan.roster.get(0),N,plan.budget,comparison,
                        plan.roster,Collections.emptyList());
                decision=review.reason;
                choice=plan.roster.indexOf(review.selected);
                if(choice==1&&b.score.worst<a.score.worst){choice=0;decision="WORST_BLOCK_REGRESSION";}
                if(choice==1&&b.score.maskHash.equals(a.score.maskHash)){choice=0;decision="IDENTICAL_ACTION_PATH";}
                outcomes[0]=choice==0?"RETAIN_CONTROL":"CONTROL_TRAILS";
                outcomes[1]=choice==1?"DEVELOPMENT_LEAD":decision;
            }
            winner=choice;reason=decision;
            // Redirect just one subsequent discovery slot. No search credit
            // is awarded for equal actions or an over-budget pair.
            hint=choice!=1?"":pair%2==0?"COACTIVATION":"CROSS_CONFIDENCE";
            for(int i=0;i<2;i++){
                var p=points[i];
                contents[i]=String.join("|",p.candidate,p.arm,p.program,p.model,p.audit.member,
                        p.audit.calendar,p.time.digest,p.score.digest,""+p.audit.opportunities,""+p.audit.selected,
                        ""+p.audit.hits,Double.toHexString(p.score.ce),Double.toHexString(p.score.brier),
                        Double.toHexString(p.brierTop3),Double.toHexString(p.score.worst),""+p.time.p95,""+p.time.median,
                        ""+feasible[i],""+(i==winner),outcomes[i],p.audit.reason,UNKNOWN,Arrays.toString(p.score.blocks));
                seals[i]=HashingSU1.fields(comparison,""+i,p.identity,contents[i]);
            }
        }
        String selected(){return winner<0?"":points[winner].artifact;}
        String seal(long at){return HashingSU1.fields(plan.digest,comparison,seals[0],seals[1],selected(),reason,hint,""+at);}
        boolean exactPoint(SQLiteDatabase db,int i){
            try(Cursor c=db.rawQuery("SELECT artifact,identity,contents,seal FROM "+POINT+" WHERE pair=? AND side=?",
                    new String[]{""+pair,""+i})){
                if(!c.moveToFirst())return false;
                check(points[i].artifact.equals(c.getString(0))&&points[i].identity.equals(c.getString(1))&&
                        contents[i].equals(c.getString(2))&&seals[i].equals(c.getString(3))&&!c.moveToNext(),"POINT_CONFLICT");
                return true;
            }
        }
        long committed(SQLiteDatabase db){
            try(Cursor c=db.rawQuery("SELECT plan,comparison,selected,reason,research_hint,committed,seal FROM "+FINAL+
                    " WHERE pair=?",new String[]{""+pair})){
                if(!c.moveToFirst())return 0;
                long time=c.getLong(5);
                check(time>=Math.max(points[0].time.completed,points[1].time.completed)&&plan.digest.equals(c.getString(0))
                        &&comparison.equals(c.getString(1))&&selected().equals(c.getString(2))&&reason.equals(c.getString(3))
                        &&hint.equals(c.getString(4))&&seal(time).equals(c.getString(6))&&!c.moveToNext(),"GROUP_CONFLICT");
                return time;
            }
        }
        void verify(SQLiteDatabase db,long now){
            long at=committed(db);
            check(at>0&&at<=now&&exactPoint(db,0)&&exactPoint(db,1),"MISSING_OR_EXPIRED_ORIGINAL");
        }
        boolean write(SQLiteDatabase db,long now){
            check(db.inTransaction(),"TRANSACTION");
            // Never accept a stale prepared tape. Reacquire calendars,
            // timings, owner roles, source labels and all content hashes.
            var fresh=new Group(db,pair,now,null);
            check(fresh.comparison.equals(comparison),"STALE_WINDOW");
            long previous=committed(db);
            boolean wrote=false;
            for(int i=0;i<2;i++){
                if(exactPoint(db,i))continue;
                db.execSQL("INSERT INTO "+POINT+" VALUES(?,?,?,?,?,?)",
                        new Object[]{pair,i,points[i].artifact,points[i].identity,contents[i],seals[i]});
                check(exactPoint(db,i),"INSERT_IGNORED");wrote=true;
            }
            if(previous==0){
                db.execSQL("INSERT INTO "+FINAL+" VALUES(?,?,?,?,?,?,?,?)",new Object[]{pair,plan.digest,comparison,
                        selected(),reason,hint,now,seal(now)});
                wrote=true;
            }
            verify(db,now);return wrote;
        }
    }
    static final String WAIT="r24_factor_incomplete";
    static void gaps(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+WAIT+"(pair INTEGER PRIMARY KEY,why TEXT NOT NULL,at INTEGER NOT NULL,"+
                "due INTEGER NOT NULL,attempts INTEGER NOT NULL)");
    }
    private static int next(SQLiteDatabase db,long now){
        String q="SELECT g.pair FROM "+GROUP+" g LEFT JOIN "+WAIT+" w ON g.pair=w.pair"+
                " WHERE g.policy=? AND (w.due IS NULL OR w.due<=?) AND"+
                " (NOT EXISTS(SELECT 1 FROM "+FINAL+" j WHERE j.pair=g.pair) OR"+
                " (SELECT count(*) FROM "+POINT+" k WHERE k.pair=g.pair)<>2) AND"+
                " (SELECT count(*) FROM "+FactorStudyR24.source(db)+" f JOIN "+SCORE+" s ON s.protocol=f.protocol"+
                " JOIN "+CLOCK+" c ON c.artifact=s.artifact WHERE f.pair=g.pair AND f.state='REGISTERED'"+
                " AND c.state='READY')=2 ORDER BY coalesce(w.due,0),g.pair LIMIT 1";
        try(Cursor c=db.rawQuery(q,new String[]{VERSION,""+now})){return c.moveToFirst()?c.getInt(0):-1;}
    }
    static boolean maintain(DbStore store,long deadline){
        SQLiteDatabase db=store.readable();
        if(!FeatureProofR24.exists(db,GROUP))return false;
        long now=System.currentTimeMillis();
        int pair=next(db,now);
        if(pair<0)return false;
        try(MemoryBudgetCP4.Lease lease=RuntimeMemoryGuardR811.algorithmModelBudget().acquire(2L<<20)){
            var g=new Group(db,pair,now,null);
            if(System.nanoTime()>=deadline)return false;
            ResearchWorkBudgetR927.checkpoint();
            return store.coordinatorForResearchR952().runAtomicWriteOrThrowF01("R24_TRAIN_SCREEN",tx->{
                boolean worked=g.write(tx,System.currentTimeMillis());
                tx.execSQL("DELETE FROM "+WAIT+" WHERE pair=?",new Object[]{pair});
                return worked;
            });
        }catch(IllegalStateException pressure){
            if("ALGORITHM_MEMORY_BUDGET".equals(pressure.getMessage()))return false;
            throw pressure;
        }catch(IllegalArgumentException conflict){
            String why=String.valueOf(conflict.getMessage());
            String code=why.matches("(R24_(OPPORTUNITY|SCREEN)|R35_FACTOR)_[A-Z0-9_]{1,72}")?why:"UNVERIFIED_ORIGINAL";
            if(System.nanoTime()>=deadline)return false;
            return Boolean.TRUE.equals(store.coordinatorForResearchR952().runAtomicWrite("R24_TRAIN_SCREEN",tx->{
                tx.execSQL("INSERT OR IGNORE INTO "+WAIT+" VALUES(?,?,?,0,0)",new Object[]{pair,code,now});
                tx.execSQL("UPDATE "+WAIT+" SET why=?,at=?,due=?,attempts=attempts+1 WHERE pair=?",
                        new Object[]{code,now,now+60000L,pair});
                return true;
            },false));
        }
    }
    static String receipt(int pair,String proof,String baseline,String actual,long variant,String program,String state,long at){
        return HashingSU1.fields("R24_FACTOR_USE",""+pair,proof,baseline,actual,""+variant,program,state,""+at);
    }
    static final class Hint {
        final int pair;
        final String proof,family;
        Hint(int pair,String proof,String family){this.pair=pair;this.proof=proof;this.family=family;}
        boolean current(SQLiteDatabase db,long at){
            Hint h=preferred(db,at);
            return h!=null&&h.pair==pair&&h.proof.equals(proof)&&h.family.equals(family);
        }
        void consume(SQLiteDatabase db,String baseline,String actual,long variant,String program,String state,long at){
            check(db.inTransaction(),"REDIRECT_TRANSACTION");
            db.execSQL("DELETE FROM "+WAIT+" WHERE pair=?",new Object[]{pair});
            db.execSQL("INSERT INTO "+ACTION+" VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{pair,proof,baseline,actual,variant,
                    program,state,at,receipt(pair,proof,baseline,actual,variant,program,state,at)});
        }
    }
    /** A corrupt early point must never redirect a formula, or occupy all
     * future turns. Probe exactly one outstanding item. Only a successful
     * ordinary search transaction may put a verified gap on the retry queue.
     * This does not consume the original comparison or alter either score. */
    static final class Review {
        final int pair;
        final Hint hint;
        final String seal;
        Review(int pair,String seal,Hint hint){this.pair=pair;this.seal=seal;this.hint=hint;}
        void deferIfUnchanged(SQLiteDatabase db,long at){
            check(db.inTransaction()&&hint==null,"RETRY_TRANSACTION");
            Review current=review(db,at);
            if(current==null||current.pair!=pair||current.hint!=null||!seal.equals(current.seal))return;
            String why="REDIRECT_UNVERIFIED";
            db.execSQL("INSERT OR IGNORE INTO "+WAIT+" VALUES(?,?,?,0,0)",new Object[]{pair,why,at});
            db.execSQL("UPDATE "+WAIT+" SET why=?,at=?,due=?,attempts=attempts+1 WHERE pair=?",
                    new Object[]{why,at,Math.addExact(at,60000L),pair});
        }
    }
    static Hint preferred(SQLiteDatabase db,long at){
        Review r=review(db,at);
        return r==null?null:r.hint;
    }
    static Review review(SQLiteDatabase db,long at){
        if(!FeatureProofR24.exists(db,FINAL))return null;
        int pair;String seal;
        try(Cursor c=db.rawQuery("SELECT j.pair,j.seal FROM "+FINAL+" j LEFT JOIN "+ACTION+" h ON h.pair=j.pair JOIN "+
                GROUP+" g ON g.pair=j.pair LEFT JOIN "+WAIT+" w ON w.pair=j.pair "+
                "WHERE h.pair IS NULL AND g.policy=? AND j.research_hint<>'' AND (w.due IS NULL OR w.due<=?) "+
                "ORDER BY coalesce(w.due,j.committed),j.committed,j.pair LIMIT 1",new String[]{VERSION,""+at})){
            if(!c.moveToFirst())return null;
            pair=c.getInt(0);seal=c.getString(1);
        }
        try{
            var g=new Group(db,pair,at,null);
            g.verify(db,at);
            long committed=g.committed(db);
            if(g.winner==1&&!g.hint.isEmpty()&&g.seal(committed).equals(seal))
                return new Review(pair,seal,new Hint(pair,seal,g.hint));
        }catch(IllegalArgumentException invalid){
            // Leave the immutable original available for independent readback.
        }
        return new Review(pair,seal,null);
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        if(!FeatureProofR24.exists(db,GROUP))return;
        out.put("developmentPairReadback",TrainingEvidenceR24.rows(db,
                "SELECT g.pair,g.policy,g.digest,g.first_issue,g.last_issue,j.comparison,j.selected,j.reason,"+
                "j.research_hint,j.seal,w.why,w.at,w.attempts,h.baseline,h.actual,h.program,h.outcome,"+
                "p.side,p.artifact,p.identity,p.contents,p.seal AS point_receipt FROM "+GROUP+" g LEFT JOIN "+FINAL+
                " j ON g.pair=j.pair LEFT JOIN "+POINT+" p ON p.pair=g.pair LEFT JOIN "+WAIT+" w ON g.pair=w.pair"+
                " LEFT JOIN "+ACTION+" h ON h.pair=g.pair ORDER BY g.pair DESC,p.side LIMIT 20"));
    }
}
