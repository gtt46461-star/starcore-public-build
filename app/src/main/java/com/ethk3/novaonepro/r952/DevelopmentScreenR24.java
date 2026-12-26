package com.ethk3.novaonepro.r952;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.*;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.V51ChecksumEngine.sha256;
import static com.ethk3.novaonepro.r952.CandidateCompilerR952.*;

/** Development-only queue ordering. Never writes a certificate, live candidate
 * state or forecast. A rank without all five timing sequences is incomplete. */
public final class DevelopmentScreenR24 {
    private DevelopmentScreenR24(){}
    static final String PLAN="r24_screen_plan",SCORE="r24_screen_score",CLOCK="r24_screen_clock",
            LOSS="r24_screen_loss",RETIRE="r24_screen_retire",ROUTE="r24_screen_route",DIRTY="r24_screen_compare";
    static final String POLICY=sha256("R24_ORDERED_DEV_PARETO_1|PK10|TOP3_ASC_TIES|120|4X30|0.30|CE_MIN"
            +"|UTILITY_MAX|WORST_MAX|SAME_ENV_5_MEDIAN_MIN|TWO_DISJOINT|CE_UTILITY_TIME_AST|DEVELOPMENT_ONLY");
    static void need(boolean b,String code){if(!b)throw new IllegalArgumentException("R24_SCREEN_"+code);}
    static final class Plan {
        final String role,mechanism,structure,calendar,first,last;
        final int position;
        final GraphMeaningR24 meaning;
        final AtomPathR35.Plan factors;
        Plan(DevelopmentInputCP9.Input data,DevelopmentInputCP9.Split s,CandidateAstR952 ast,String role,List<AtomSpecCP4> specs){
            this.role=role;position=ast.position;
            meaning=new GraphMeaningR24(ast,specs);
            factors=new AtomPathR35.Plan(ast,specs);
            mechanism=meaning.mechanism;
            structure=ast.structuralHash;first=data.issue(s.validationFirst);last=data.issue(s.validationEnd-1);
            StringBuilder events=new StringBuilder(POLICY).append('|').append(role).append('|').append(position)
                    .append('|').append(data.header.game).append('|').append(data.header.scheduleRevision)
                    .append('|').append(TrainingCodeIdentityR964.SHA256);
            for(int i=s.validationFirst;i<s.validationEnd;i++){
                events.append('|').append(data.issue(i)).append('/').append(data.openTime(i)-1);
                for(int p=1;p<=10;p++)events.append('/').append(data.actual(i,p));
            }
            calendar=sha256(events.toString());
        }
        void bind(Map<String,Object> p){
            p.put("screenPolicy",POLICY);p.put("screenCalendar",calendar);
            p.put("screenMechanism",mechanism);p.put("screenRole",role);
        }
        void insert(SQLiteDatabase db,String candidate,String protocol,String input){
            need(db.inTransaction(),"PLAN_TX");
            db.execSQL("INSERT INTO "+PLAN+" VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{protocol,candidate,input,
                    role,mechanism,structure,position,first,last,calendar,POLICY});
            CreationLedgerR24.bind(db,protocol,candidate,input,role,structure,meaning);
            factors.commit(db,protocol);
        }
    }
    static int mask(double[] p){
        need(p.length==10,"WIDTH");int mask=0;
        for(int k=0;k<3;k++){
            int best=-1;
            for(int i=0;i<10;i++)if((mask&(1<<i))==0&&(best<0||p[i]>p[best]))best=i;
            mask|=1<<best;
        }
        return mask;
    }
    static final class Observation {
        final String issue,raw;
        final int actual,mask;
        final double[] p=new double[10];
        Observation(DataInputStream in)throws IOException{
            issue=in.readUTF();raw=in.readUTF();
            need(TargetIssueResolver.isValid(issue)&&raw.length()==64,"INPUT");
            double sum=0;
            for(int i=0;i<10;i++){
                double a=in.readDouble();need(Double.isFinite(a)&&a>=0&&a<=1,"PROBABILITY");sum+=a;p[i]=a;
            }
            need(Math.abs(sum-1)<1e-8,"MASS");
            actual=in.readUnsignedByte();need(actual<10,"LABEL");mask=mask(p);
        }
        boolean hit(){return (mask&(1<<actual))!=0;}
    }
    static final class Score {
        final byte[] tape;
        final String digest,first,last,maskHash,probabilityHash;
        final int distinctActions;
        final double ce,brier,utility,worst;
        final int hits,baseline;
        final int[] blocks=new int[4];
        Score(byte[] original,String hash){
            need(original!=null&&original.length<=24000,"TAPE");
            tape=original.clone();digest=TrainingCasCP12.hex(TrainingCasCP12.sha().digest(tape));
            need(digest.equals(hash),"DIGEST");
            DataInputStream in=new DataInputStream(new ByteArrayInputStream(tape));
            String start="",prior="";int n=0,uniform=0;
            double loss=0,lossComp=0,br=0,brComp=0;
            StringBuilder masks=new StringBuilder(120*5);
            java.security.MessageDigest probabilities=TrainingCasCP12.sha();
            boolean[] distinct=new boolean[1024];int count=0;
            try{
                for(int i=0;i<120;i++){
                    Observation r=new Observation(in);
                    if(i==0)start=r.issue;else need(TargetIssueResolver.exact(prior,r.issue).valid,"GAP");
                    prior=r.issue;
                    if(r.hit()){n++;blocks[i/30]++;}
                    if(r.actual<3)uniform++;
                    masks.append(r.mask).append('|');
                    if(!distinct[r.mask]){distinct[r.mask]=true;count++;}
                    for(double value:r.p){
                        long bits=Double.doubleToLongBits(value);
                        for(int bit=56;bit>=0;bit-=8)probabilities.update((byte)(bits>>>bit));
                    }
                    double cross=-Math.log(Math.max(1e-15,r.p[r.actual])),row=0;
                    for(int k=0;k<10;k++){double e=r.p[k]-(k==r.actual?1:0);row+=e*e/10;}
                    double a=cross-lossComp,t=loss+a;lossComp=(t-loss)-a;loss=t;
                    a=row-brComp;t=br+a;brComp=(t-br)-a;br=t;
                }
                need(in.read()==-1,"TRAILING");
            }catch(IOException ex){throw new IllegalArgumentException("R24_SCREEN_TRUNCATED",ex);}
            distinctActions=count;probabilityHash=TrainingCasCP12.hex(probabilities.digest());
            first=start;last=prior;hits=n;baseline=uniform;ce=loss/120;brier=br/120;
            int min=30;for(int k:blocks)min=Math.min(k,min);
            utility=n/120.0-.30;worst=min/30.0-.30;maskHash=sha256(masks.toString());
        }
        void insert(SQLiteDatabase db,String artifact,String candidate,String role,String protocol,String model,long now){
            need(db.inTransaction(),"SCORE_TX");
            // Older in-flight programs have no predeclared comparison contract.
            // Retain their development product but never backdate a screen.
            db.execSQL("INSERT INTO "+SCORE+" SELECT ?,p.candidate,p.role,p.mechanism,p.structure,p.position,p.calendar,"
                    +"p.first_issue,p.last_issue,p.protocol,?,?,?,?,?,?,?,?,?,?,?,?,?,?,? FROM "+PLAN+" p"
                    +" WHERE p.protocol=? AND p.candidate=? AND p.role=? AND p.first_issue=? AND p.last_issue=? AND p.policy=?",
                    new Object[]{artifact,model,digest,maskHash,tape,ce,brier,hits,baseline,utility,worst,
                            blocks[0],blocks[1],blocks[2],blocks[3],now,protocol,candidate,role,first,last,POLICY});
            if(DevelopmentProductionCP12.changed(db)==1){
                db.execSQL("INSERT INTO "+CLOCK+"(artifact) VALUES(?)",new Object[]{artifact});
                CreationLedgerR24.record(db,artifact,protocol,this,now);
            }
        }
    }
    static boolean dominates(double[] a,double[] b){
        need(a.length==4&&b.length==4,"METRIC_COUNT");
        for(int i=0;i<4;i++)if(!Double.isFinite(a[i])||!Double.isFinite(b[i]))return false;
        return a[3]>0&&b[3]>0&&a[0]<=b[0]&&a[1]>=b[1]&&a[2]>=b[2]&&a[3]<=b[3]
                &&(a[0]<b[0]||a[1]>b[1]||a[2]>b[2]||a[3]<b[3]);
    }
    static long median(long[] ns){
        need(ns.length==5,"RUNS");
        long[] copy=ns.clone();Arrays.sort(copy);need(copy[0]>0,"MISSING_TIME");return copy[2];
    }
    static final String RUN="r24_screen_timing",TURN="r24_screen_turn";
    static void install(SQLiteDatabase db){
        CreationLedgerR24.install(db);
        db.execSQL("CREATE TABLE IF NOT EXISTS "+PLAN+"(protocol TEXT PRIMARY KEY,candidate TEXT NOT NULL,"
                +"input_hash TEXT NOT NULL,role TEXT NOT NULL,mechanism TEXT NOT NULL,structure TEXT NOT NULL,"
                +"position INTEGER NOT NULL CHECK(position BETWEEN 1 AND 10),first_issue TEXT NOT NULL,"
                +"last_issue TEXT NOT NULL,calendar TEXT NOT NULL,policy TEXT NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SCORE+"(artifact TEXT PRIMARY KEY,candidate TEXT NOT NULL,"
                +"role TEXT NOT NULL,mechanism TEXT NOT NULL,structure TEXT NOT NULL,position INTEGER NOT NULL,"
                +"calendar TEXT NOT NULL,first_issue TEXT NOT NULL,last_issue TEXT NOT NULL,"
                +"protocol TEXT UNIQUE NOT NULL REFERENCES "+PLAN+"(protocol),model TEXT NOT NULL,"
                +"tape_hash TEXT NOT NULL,mask_hash TEXT NOT NULL,tape BLOB NOT NULL CHECK(length(tape) BETWEEN 1 AND 24000),"
                +"ce REAL NOT NULL,brier REAL NOT NULL,hits INTEGER NOT NULL,baseline INTEGER NOT NULL,"
                +"utility REAL NOT NULL,worst REAL NOT NULL,b0 INTEGER NOT NULL,b1 INTEGER NOT NULL,"
                +"b2 INTEGER NOT NULL,b3 INTEGER NOT NULL,committed INTEGER NOT NULL,"
                +"CHECK(hits=b0+b1+b2+b3 AND hits BETWEEN 0 AND 120 AND baseline BETWEEN 0 AND 120))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_screen_peers ON "+SCORE+"(calendar,role,position,mechanism,artifact)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CLOCK+"(artifact TEXT PRIMARY KEY REFERENCES "+SCORE+"(artifact),"
                +"environment TEXT NOT NULL DEFAULT '',generation INTEGER NOT NULL DEFAULT 0,pass_no INTEGER NOT NULL DEFAULT 0,"
                +"next_index INTEGER NOT NULL DEFAULT 0,accumulated INTEGER NOT NULL DEFAULT 0,"
                +"n1 INTEGER,n2 INTEGER,n3 INTEGER,n4 INTEGER,n5 INTEGER,median_ns INTEGER,"
                +"state TEXT NOT NULL DEFAULT 'OPEN',updated INTEGER NOT NULL DEFAULT 0,retry_at INTEGER NOT NULL DEFAULT 0,"
                +"reason TEXT NOT NULL DEFAULT '',CHECK(next_index BETWEEN 0 AND 119 AND pass_no BETWEEN 0 AND 5),"
                +"CHECK((state='READY' AND pass_no=5 AND median_ns>0 AND median_ns IS NOT NULL)"
                +" OR (state IN('OPEN','WAIT','CONFLICT') AND median_ns IS NULL AND pass_no<5)))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_screen_due ON "+CLOCK+"(retry_at,updated) WHERE state IN('OPEN','WAIT')");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+RUN+"(artifact TEXT NOT NULL,generation INTEGER NOT NULL,"
                +"environment TEXT NOT NULL,pass_no INTEGER NOT NULL,start_index INTEGER NOT NULL,"
                +"sample_n INTEGER NOT NULL CHECK(sample_n BETWEEN 1 AND 24),timings BLOB NOT NULL,"
                +"sum_ns INTEGER NOT NULL CHECK(sum_ns>0),completed INTEGER NOT NULL,"
                +"CHECK(length(timings)=8*sample_n),PRIMARY KEY(artifact,generation))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+DIRTY+"(ordinal INTEGER PRIMARY KEY AUTOINCREMENT,"
                +"artifact TEXT UNIQUE NOT NULL,cursor TEXT NOT NULL DEFAULT '',done INTEGER NOT NULL DEFAULT 0)");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_screen_work ON "+DIRTY+"(done,ordinal)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+LOSS+"(loser TEXT PRIMARY KEY,peer TEXT NOT NULL,candidate TEXT NOT NULL,"
                +"role TEXT NOT NULL,mechanism TEXT NOT NULL,first_issue TEXT NOT NULL,last_issue TEXT NOT NULL,"
                +"environment TEXT NOT NULL,policy TEXT NOT NULL,recorded INTEGER NOT NULL,CHECK(loser<>peer))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_screen_again ON "+LOSS+
                "(candidate,role,mechanism,environment,policy,first_issue,last_issue)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+RETIRE+"(candidate TEXT NOT NULL,role TEXT NOT NULL,mechanism TEXT NOT NULL,"
                +"window1 TEXT NOT NULL,window2 TEXT NOT NULL,policy TEXT NOT NULL,recorded INTEGER NOT NULL,"
                +"CHECK(window1<>window2),PRIMARY KEY(candidate,role,mechanism,policy))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+ROUTE+"(mechanism TEXT PRIMARY KEY,last_turn INTEGER NOT NULL)");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+TURN+"(ordinal INTEGER PRIMARY KEY AUTOINCREMENT,candidate TEXT NOT NULL,"
                +"mechanism TEXT NOT NULL,artifact TEXT NOT NULL,pending INTEGER NOT NULL,previous INTEGER NOT NULL,"
                +"waiting_ms INTEGER NOT NULL,offered INTEGER NOT NULL,served INTEGER NOT NULL DEFAULT 0,version TEXT)");
        for(String table:new String[]{PLAN,SCORE,RUN,LOSS,RETIRE}){
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_stable BEFORE UPDATE ON "+table
                    +" BEGIN SELECT RAISE(ABORT,'R24_SCREEN_IMMUTABLE'); END");
        }
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_screen_finished BEFORE UPDATE ON "+CLOCK
                +" WHEN OLD.state IN('READY','CONFLICT') OR NEW.artifact<>OLD.artifact OR NEW.generation<>OLD.generation+1"
                +" BEGIN SELECT RAISE(ABORT,'R24_SCREEN_CLOCK_OWNER'); END");
    }

    /** The random installation token never enters a report. Restored databases
     * and new runtimes cannot silently complete another device's timing set. */
    static synchronized String environment(File root)throws IOException{
        if(root==null||!root.isDirectory())throw new IOException("R24_SCREEN_NO_PRIVATE_PATH");
        try(RandomAccessFile token=new RandomAccessFile(new File(root,"screen_r24.install"),"rw");
                java.nio.channels.FileLock lock=token.getChannel().lock()){
            if(token.length()==0){
                token.writeUTF(UUID.randomUUID().toString());token.getFD().sync();
            }
            token.seek(0);
            String id=token.readUTF();
            if(id.length()!=36||token.getFilePointer()!=token.length())throw new IOException("R24_SCREEN_ENV");
            return sha256(id+'|'+android.os.Build.FINGERPRINT+'|'+android.os.Build.VERSION.SDK_INT+'|'
                    +System.getProperty("os.arch")+'|'+Runtime.getRuntime().availableProcessors()+'|'
                    +TrainingCodeIdentityR964.SHA256+'|'+POLICY);
        }
    }
    static final class Clock {
        final String artifact,env;
        final long generation;
        int pass,index;
        long total;
        final long[] runs=new long[5];
        Clock(Cursor c,String device){
            artifact=c.getString(0);generation=c.getLong(1);env=device;
            if(device.equals(c.getString(2))){
                pass=c.getInt(3);index=c.getInt(4);total=c.getLong(5);
                for(int i=0;i<pass;i++)runs[i]=c.getLong(i+6);
            }
        }
        static Clock read(SQLiteDatabase db,String device,long now){
            try(Cursor c=db.rawQuery("SELECT artifact,generation,environment,pass_no,next_index,accumulated,"
                    +"n1,n2,n3,n4,n5 FROM "+CLOCK+" WHERE state IN('OPEN','WAIT') AND retry_at<=?"
                    +" ORDER BY retry_at,updated,artifact LIMIT 1",new String[]{Long.toString(now)})){
                return c.moveToFirst()?new Clock(c,device):null;
            }
        }
        boolean save(SQLiteDatabase db,long[] sample,String reason,boolean conflict,long now){
            need(db.inTransaction(),"CLOCK_TX");
            int n=sample.length;
            need(n<=24&&index+n<=120&&(n>0?reason.isEmpty():!reason.isEmpty()),"PAGE");
            int previous=pass,from=index;
            long sum=0;
            java.nio.ByteBuffer times=java.nio.ByteBuffer.allocate(8*n);
            for(long ns:sample){
                need(ns>0&&sum<=Long.MAX_VALUE-ns,"TIME");
                times.putLong(ns);sum+=ns;
            }
            need(total<=Long.MAX_VALUE-sum,"TOTAL");
            long elapsed=total+sum;
            int next=from+n,run=previous;
            long[] result=runs.clone();
            if(next==120){result[run++]=elapsed;elapsed=0;next=0;}
            Long median=run==5?median(result):null;
            String state=conflict?"CONFLICT":n==0?"WAIT":run==5?"READY":"OPEN";
            db.execSQL("UPDATE "+CLOCK+" SET environment=?,generation=generation+1,pass_no=?,next_index=?,"
                    +"accumulated=?,n1=?,n2=?,n3=?,n4=?,n5=?,median_ns=?,state=?,updated=?,retry_at=?,reason=?"
                    +" WHERE artifact=? AND generation=? AND state IN('OPEN','WAIT')",
                    new Object[]{env,run,next,elapsed,result[0],result[1],result[2],result[3],result[4],median,
                            state,now,n==0?now+60000L:now,reason,artifact,generation});
            if(DevelopmentProductionCP12.changed(db)!=1)return false;
            if(n>0)db.execSQL("INSERT INTO "+RUN+" VALUES(?,?,?,?,?,?,?,?,?)",
                    new Object[]{artifact,generation+1,env,previous,from,n,times.array(),sum,now});
            if(run==5)db.execSQL("INSERT INTO "+DIRTY+"(artifact) VALUES(?)",new Object[]{artifact});
            return true;
        }
    }
    static double[] vector(DevelopmentTrainerCP9.Row row,Modern m){
        double[] v=row.valuesCopy();boolean[] mask=row.presentCopy();int f=m.featureN;
        if(f==0){need(v.length==m.inputDimension,"MODEL_DIM");return v;}
        need(v.length==f,"MODEL_WIDTH");
        double[] mu=m.means(),sd=m.standardDeviations(),x=new double[2*f];
        for(int i=0;i<f;i++)if(mask[i]){
            x[i]=(v[i]-mu[i])/sd[i];x[f+i]=1;need(Double.isFinite(x[i]),"NONFINITE");
        }
        return x;
    }
    static long time(DevelopmentTrainerCP9.Row row,Modern m,Observation expected){
        need(row.issue.equals(expected.issue)&&row.inputHash.equals(expected.raw)
                &&row.actual-1==expected.actual,"FEATURE_OR_LABEL");
        long start=System.nanoTime();
        double[] p=m.probabilities(vector(row,m));
        int selected=mask(p);
        long took=System.nanoTime()-start;
        need(Arrays.equals(p,expected.p)&&selected==expected.mask,"PREDICTION_CHANGED");
        return took;
    }
    // null means that the bounded owner yielded before the first sample.
    // Missing original inputs never generate an artificial cost of zero.
    static long[] sample(SQLiteDatabase db,Clock clock,long deadline)throws IOException{
        String sql="SELECT s.role,s.candidate,s.protocol,s.model,s.tape_hash,s.tape,p.input_hash,f.train_n"
                +" FROM "+SCORE+" s JOIN "+PLAN+" p ON s.protocol=p.protocol AND p.policy=?"
                +" JOIN "+TrainingEvidenceR24.FIT+" f ON f.artifact=s.artifact AND f.role=s.role"
                +" AND f.candidate=s.candidate AND f.protocol=s.protocol AND f.model=s.model WHERE s.artifact=?";
        boolean rolling;
        String candidate,protocol,modelHash,inputHash,task;
        int train;
        byte[] tape;
        try(Cursor c=db.rawQuery(sql,new String[]{POLICY,clock.artifact})){
            if(!c.moveToFirst())return new long[0];
            rolling=TrainingEvidenceR24.ROLL.equals(c.getString(0));candidate=c.getString(1);
            need(rolling||TrainingEvidenceR24.DEV.equals(c.getString(0)),"ROLE");
            protocol=c.getString(2);modelHash=c.getString(3);inputHash=c.getString(6);train=c.getInt(7);
            tape=c.getBlob(5);need(TrainingCasCP12.hex(TrainingCasCP12.sha().digest(tape)).equals(c.getString(4)),"TAPE_HASH");
        }
        String select=rolling?"SELECT model_payload FROM "+RollingLearnerR343.VERSION
                +" WHERE version_id=? AND candidate_id=? AND model_hash=? AND state='COMPLETE'":
                "SELECT model_payload FROM r952_artifact WHERE artifact_hash=? AND candidate_id=? AND payload_hash=?";
        Modern m;
        try(Cursor c=db.rawQuery(select,new String[]{clock.artifact,candidate,modelHash})){
            if(!c.moveToFirst()||c.isNull(0)||c.getString(0).isEmpty())return new long[0];
            Model model=Model.parse(c.getString(0));need(modelHash.equals(model.hash()),"MODEL_DIGEST");
            m=model.modern();need(m.uniqueTrainN==train,"ROW_COUNT");
        }
        try(Cursor c=db.rawQuery("SELECT task_id FROM "+ResearchTaskQueueR967.TABLE+
                " WHERE kind=? AND candidate_id=? AND stream_seq=? AND input_hash=? AND status='COMPLETED' LIMIT 2",
                new String[]{rolling?RollingLearnerR343.KIND:"TRAIN_CANDIDATE",
                        rolling?clock.artifact:candidate,protocol,inputHash})){
            if(!c.moveToFirst())return new long[0];
            task=c.getString(0);need(!c.moveToNext(),"AMBIGUOUS_PROGRAM");
        }
        int from=train+clock.index,until=train+Math.min(120,clock.index+24);
        String query=rolling?"SELECT row_index,target_issue,actual,raw_hash,payload,row_hash,source_hash FROM "
                +RollingLearnerR343.FEATURE+" WHERE version_id=?":
                "SELECT row_index,target_issue,actual_number,raw_row_hash,feature_payload,feature_hash,source_receipt_hash"
                +" FROM research_training_feature_row_cp11 WHERE role='VALIDATION' AND task_id=?";
        long[] times=new long[until-from];int n=0;
        DataInputStream in=new DataInputStream(new ByteArrayInputStream(tape));
        for(int i=0;i<clock.index;i++)new Observation(in);
        try(Cursor c=db.rawQuery(query+" AND row_index>=? AND row_index<? ORDER BY row_index",
                new String[]{rolling?clock.artifact:task,Integer.toString(from),Integer.toString(until)})){
            while(n<times.length){
                if(System.nanoTime()+30_000_000L>=deadline)return n==0?null:Arrays.copyOf(times,n);
                ResearchWorkBudgetR927.checkpoint();
                if(!c.moveToNext())return n==0?new long[0]:Arrays.copyOf(times,n);
                String issue=c.getString(1),raw=c.getString(3);
                int index=c.getInt(0),actual=c.getInt(2);byte[] payload=c.getBlob(4);
                need(index==from+n&&DevelopmentProductionCP12.featureHashCP12(task,protocol,inputHash,index,
                        "VALIDATION",issue,actual,c.getString(6),raw,payload).equals(c.getString(5)),"SOURCE_CHANGED");
                long elapsed=time(DevelopmentProductionCP12.decode(issue,raw,actual,payload),m,new Observation(in));
                if(elapsed<1)return new long[0];
                times[n++]=elapsed;
            }
        }
        if(until==train+120)need(in.read()==-1,"EXTRA_OUTPUT");
        return times;
    }

    private static boolean pending(SQLiteDatabase db){
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+DIRTY+" WHERE done=0 LIMIT 1",null)){return c.moveToFirst();}
    }
    static boolean compare(SQLiteDatabase db,long now){
        need(db.inTransaction(),"COMPARE_OWNER");
        String current,after;
        long ticket;
        try(Cursor c=db.rawQuery("SELECT ordinal,artifact,cursor FROM "+DIRTY
                +" WHERE done=0 ORDER BY ordinal LIMIT 1",null)){
            if(!c.moveToFirst())return false;
            ticket=c.getLong(0);current=c.getString(1);after=c.getString(2);
        }
        // Compare both directions exactly once as the later cost becomes available.
        // A migration, an incomplete run or a different calendar is never a loss.
        String sql="SELECT b.artifact,a.ce,a.utility,a.worst,x.median_ns,b.ce,b.utility,b.worst,y.median_ns"
                +" FROM "+SCORE+" a JOIN "+CLOCK+" x ON a.artifact=x.artifact"
                +" JOIN "+SCORE+" b ON b.role=a.role AND b.mechanism=a.mechanism AND b.calendar=a.calendar"
                +" AND b.position=a.position AND b.candidate<>a.candidate AND b.first_issue=a.first_issue"
                +" AND b.last_issue=a.last_issue JOIN "+CLOCK+" y ON b.artifact=y.artifact"
                +" JOIN "+DIRTY+" u ON b.artifact=u.artifact AND u.ordinal<?"
                +" WHERE a.artifact=? AND x.state='READY' AND y.state='READY' AND x.environment=y.environment"
                +" AND b.artifact>? ORDER BY b.artifact LIMIT 8";
        List<String[]> dominated=new ArrayList<>();
        int checked=0;
        try(Cursor c=db.rawQuery(sql,new String[]{Long.toString(ticket),current,after})){
            while(c.moveToNext()){
                ResearchWorkBudgetR927.checkpoint();
                checked++;after=c.getString(0);
                double[] a={c.getDouble(1),c.getDouble(2),c.getDouble(3),c.getDouble(4)};
                double[] b={c.getDouble(5),c.getDouble(6),c.getDouble(7),c.getDouble(8)};
                if(dominates(a,b))dominated.add(new String[]{after,current});
                else if(dominates(b,a))dominated.add(new String[]{current,after});
            }
        }
        for(String[] pair:dominated){
            ResearchWorkBudgetR927.checkpoint();
            String loser=pair[0];
            db.execSQL("INSERT OR IGNORE INTO "+LOSS+" SELECT s.artifact,?,s.candidate,s.role,s.mechanism,"
                    +"s.first_issue,s.last_issue,c.environment,?,? FROM "+SCORE+" s JOIN "+CLOCK+" c"
                    +" ON c.artifact=s.artifact WHERE s.artifact=?",
                    new Object[]{pair[1],POLICY,now,loser});
            if(DevelopmentProductionCP12.changed(db)==0)continue;
            RuleReactionR24.request(db,loser,"PARETO_DOMINATED",now);
            db.execSQL("INSERT OR IGNORE INTO "+RETIRE+" SELECT a.candidate,a.role,a.mechanism,"
                    +"CASE WHEN a.first_issue<b.first_issue THEN a.loser ELSE b.loser END,"
                    +"CASE WHEN a.first_issue<b.first_issue THEN b.loser ELSE a.loser END,a.policy,?"
                    +" FROM "+LOSS+" a JOIN "+LOSS+" b ON b.candidate=a.candidate AND b.role=a.role"
                    +" AND b.mechanism=a.mechanism AND a.policy=b.policy AND a.environment=b.environment"
                    +" AND (a.first_issue>b.last_issue OR b.first_issue>a.last_issue)"
                    +" WHERE a.loser=? ORDER BY b.first_issue,b.loser LIMIT 1",new Object[]{now,loser});
        }
        db.execSQL("UPDATE "+DIRTY+" SET cursor=?,done=? WHERE ordinal=? AND done=0",
                new Object[]{after,checked<8?1:0,ticket});
        need(DevelopmentProductionCP12.changed(db)==1,"COMPARE_CAS");
        return true;
    }

    static boolean maintain(DbStore store,long deadline){
        if(System.nanoTime()+65_000_000L>=deadline)return false;
        SQLiteDatabase db=store.readable();
        if(FactorFrontierR24.maintain(store,deadline))return true;
        if(pending(db))return Boolean.TRUE.equals(store.coordinatorForResearchR952().runAtomicWrite(
                "R24_TRAIN_SCREEN",w->compare(w,System.currentTimeMillis()),false));
        long now=System.currentTimeMillis();
        try(Cursor c=db.rawQuery("SELECT 1 FROM "+CLOCK+" WHERE state IN('OPEN','WAIT') AND retry_at<=? LIMIT 1",
                new String[]{Long.toString(now)})){if(!c.moveToFirst())return false;}
        String machine;
        try{machine=environment(store.contextForR26().getNoBackupFilesDir());}
        catch(IOException unavailable){return false;}
        Clock clock=Clock.read(db,machine,now);
        if(clock==null)return false;
        long[] page;String error="";
        try(MemoryBudgetCP4.Lease reserved=RuntimeMemoryGuardR811.algorithmModelBudget().acquire(4L*1024*1024)){
            page=sample(db,clock,deadline);
            if(page==null)return false;
        }catch(IllegalArgumentException|IOException conflict){
            String reason=conflict.getMessage();
            error=reason!=null&&reason.startsWith("R24_SCREEN_")?reason:"R24_SCREEN_ORIGINAL_FORMAT";
            page=new long[0];
        }catch(IllegalStateException pressure){
            if("ALGORITHM_MEMORY_BUDGET".equals(pressure.getMessage()))return false;
            throw pressure;
        }
        if(System.nanoTime()>=deadline)return false;
        final long[] recorded=page;
        final boolean conflict=!error.isEmpty();
        final String reason=conflict?error:page.length==0?"MISSING_ORIGINAL_OR_CLOCK":"";
        return Boolean.TRUE.equals(store.coordinatorForResearchR952().runAtomicWrite("R24_TRAIN_SCREEN",
                w->clock.save(w,recorded,reason,conflict,System.currentTimeMillis()),false));
    }

    // Per-mechanism rotation and oldest-offer fairness precede development
    // tie-breaks. No live/frozen parent or outstanding duty is removed.
    static final String PRIORITY="COALESCE(r.last_turn,0),COALESCE(z.last_offer_at,0),"
            +"CASE WHEN retired.candidate IS NOT NULL THEN 2 WHEN loss.loser IS NOT NULL THEN 1 ELSE 0 END,"
            +"COALESCE(s.role,''),COALESCE(s.calendar,''),COALESCE(s.position,0),"
            +"CASE WHEN t.state='READY' THEN 0 ELSE 1 END,"
            +"CASE WHEN t.state='READY' THEN s.ce END,CASE WHEN t.state='READY' THEN -s.utility END,"
            +"t.median_ns,c.structural_hash,c.candidate_id";
    static final String OWNER=" FROM r952_candidate c JOIN research_training_protocol_v2 p ON p.candidate_id=c.candidate_id"
            +" JOIN research_development_receipt_v2 d ON d.protocol_hash=p.protocol_hash"
            +" LEFT JOIN "+RollingLearnerR343.HEAD+" h ON h.candidate_id=c.candidate_id";
    static final String ELIGIBLE=" WHERE (h.last_reason IS NULL OR h.last_reason='' OR h.updated_at<?1)"
            +" AND c.ast LIKE 'AST3:%' AND c.state NOT IN('QUARANTINED','QUALITY_PRUNED','RESOURCE_RETIRED')"
            +" AND COALESCE(NULLIF(h.through_issue,''),p.validation_last)<?2"
            +" AND NOT EXISTS(SELECT 1 FROM "+RollingLearnerR343.VERSION+" v WHERE v.candidate_id=c.candidate_id"
            +" AND v.state IN('FEATURES','TRAINING'))";
    static final String LAST="COALESCE(NULLIF(h.version_id,''),d.artifact_hash)";
    static final String ORDERED="SELECT c.candidate_id,c.ast,c.structural_hash,COALESCE(h.version_id,''),"
            +"COALESCE(NULLIF(h.through_issue,''),p.validation_last),p.protocol_hash,d.receipt_hash,"
            +"COALESCE(s.mechanism,'UNSCREENED'),"+LAST+",(SELECT count(*)"+OWNER+ELIGIBLE+"),"
            +"COALESCE(z.last_offer_at,0),c.created_at"+OWNER
            +" LEFT JOIN "+RollingDutyR24.INDEX+" z ON z.candidate=c.candidate_id"
            +" LEFT JOIN "+SCORE+" s ON s.artifact="+LAST+" AND s.candidate=c.candidate_id"
            +" LEFT JOIN "+CLOCK+" t ON t.artifact=s.artifact LEFT JOIN "+LOSS+" loss ON loss.loser=s.artifact"
            +" LEFT JOIN "+ROUTE+" r ON r.mechanism=COALESCE(s.mechanism,'UNSCREENED')"
            +" LEFT JOIN "+RETIRE+" retired ON retired.candidate=s.candidate AND retired.role=s.role"
            +" AND retired.mechanism=s.mechanism AND retired.policy='"+POLICY+"'"+ELIGIBLE+" ORDER BY "+PRIORITY+" LIMIT 16";
    static List<String[]> order(SQLiteDatabase db,long now,String latest){
        List<String[]> rows=new ArrayList<>();
        try(Cursor c=db.rawQuery(ORDERED,new String[]{Long.toString(now-1000),latest})){
            while(c.moveToNext()){
                String[] values=new String[12];
                for(int i=0;i<values.length;i++)values[i]=c.getString(i);
                rows.add(values);
            }
        }
        return rows;
    }
    static RollingDutyR24.Job offer(SQLiteDatabase db,String[] id,long now){
        if(!RollingDutyR24.sameSource(db,id))return null;
        long last=Long.parseLong(id[10]);
        try(Cursor c=db.rawQuery("SELECT last_offer_at FROM "+RollingDutyR24.INDEX+" WHERE candidate=?",new String[]{id[0]})){
            if((c.moveToFirst()?c.getLong(0):0L)!=last)return null;
        }
        RollingDutyR24.Job job=RollingDutyR24.offer(db,id,now);
        long age=Math.max(0,now-(last>0?last:Long.parseLong(id[11])));
        db.execSQL("INSERT INTO "+TURN+"(candidate,mechanism,artifact,pending,previous,waiting_ms,offered)"
                +" VALUES(?,?,?,?,?,?,?)",new Object[]{id[0],id[7],id[8],Integer.parseInt(id[9]),last,age,now});
        long turn;
        try(Cursor c=db.rawQuery("SELECT last_insert_rowid()",null)){need(c.moveToFirst(),"TURN");turn=c.getLong(0);}
        db.execSQL("INSERT OR REPLACE INTO "+ROUTE+" VALUES(?,?)",new Object[]{id[7],turn});
        if(job!=null)job.turnR24=turn;
        return job;
    }
    static void served(SQLiteDatabase db,RollingDutyR24.Job job,String version){
        if(job.turnR24<=0)return;
        db.execSQL("UPDATE "+TURN+" SET served=1,version=? WHERE ordinal=? AND candidate=? AND served=0",
                new Object[]{version,job.turnR24,job.candidate});
        need(DevelopmentProductionCP12.changed(db)==1,"TURN_CAS");
    }
    static void report(SQLiteDatabase db,Map<String,Object> out){
        out.put("screenPolicy",POLICY);
        out.put("screenScope","ORDERED_DEVELOPMENT_ONLY_NOT_CERTIFICATE_OR_FUTURE");
        out.put("screenCounts",TrainingEvidenceR24.rows(db,"SELECT s.role,s.mechanism,t.state,t.reason,"
                +"count(*) AS programs,sum(t.pass_no) AS cost_runs,sum(t.next_index) AS pending_tail_n,"
                +"count(l.loser) AS losses FROM "+SCORE+" s JOIN "+CLOCK+" t ON s.artifact=t.artifact"
                +" LEFT JOIN "+LOSS+" l ON l.loser=s.artifact GROUP BY s.role,s.mechanism,t.state,t.reason"));
        out.put("screenDevelopment",TrainingEvidenceR24.rows(db,"SELECT s.artifact,s.candidate,s.role,s.mechanism,"
                +"s.calendar,s.first_issue,s.last_issue,s.tape_hash,s.mask_hash,s.ce,s.brier AS brier10,s.hits,"
                +"120 AS actions,0 AS abstain,120 AS opportunities,s.baseline AS uniform_tie_hits,"
                +"2.302585092994046 AS uniform_ce,0.09 AS uniform_brier10,s.utility,s.worst,s.b0,s.b1,s.b2,s.b3,"
                +"t.environment,t.state,t.n1,t.n2,t.n3,t.n4,t.n5,t.median_ns,l.peer FROM "+SCORE+" s JOIN "+CLOCK
                +" t ON s.artifact=t.artifact LEFT JOIN "+LOSS+" l ON l.loser=s.artifact"
                +" ORDER BY s.committed DESC,s.artifact LIMIT 32"));
        out.put("screenArchives",TrainingEvidenceR24.rows(db,"SELECT r.*,a.peer AS comparison1,b.peer AS comparison2,"
                +"a.first_issue AS first1,a.last_issue AS cutoff1,b.first_issue AS first2,b.last_issue AS cutoff2"
                +" FROM "+RETIRE+" r JOIN "+LOSS+" a ON a.loser=r.window1 JOIN "+LOSS+" b ON b.loser=r.window2"
                +" ORDER BY r.recorded DESC,r.candidate LIMIT 32"));
        out.put("screenService",TrainingEvidenceR24.rows(db,"SELECT * FROM "+TURN+" ORDER BY ordinal DESC LIMIT 32"));
    }
}
