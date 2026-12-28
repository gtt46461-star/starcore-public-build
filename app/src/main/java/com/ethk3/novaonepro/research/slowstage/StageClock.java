package com.ethk3.novaonepro.research.slowstage;

import android.content.Context;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.SystemClock;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.Closeable;
import java.io.File;
import java.util.*;

/**
 * Rev35 stage clock. Only this SQLite owner writes shadow samples. The
 * acceptance clock is taken after endTransaction returns. An absent ACK on
 * reopen never becomes an on-time action through replay.
 */
public final class StageClock implements Closeable {
    public enum Lane { EARLY, BACKGROUND }
    public static final String MODE="SHADOW_ONLY";
    interface Time { long wall(); }
    private final SQLiteDatabase db;
    private final String owner;
    private final Time time;
    private final int schema;
    private final File path;
    private java.util.function.BooleanSupplier active;
    /** A service connection cannot be transferred to another generation.
     * ACK recording remains possible after revocation for transactions which
     * already committed. */
    public synchronized void bindOwner(java.util.function.BooleanSupplier check){
        if(active!=null)throw new IllegalStateException("R35_OWNER_ALREADY_BOUND");
        active=Objects.requireNonNull(check);
        verifyOwner();
    }
    void verifyOwner(){
        if(active!=null&&!active.getAsBoolean())throw new IllegalStateException("R35_OWNER_REVOKED");
    }

    public static StageClock open(Context context,SQLiteDatabase business){
        String owner=ShadowDatabaseR35.identity(business);
        return new StageClock(ShadowDatabaseR35.file(context,owner),owner,System::currentTimeMillis);
    }
    StageClock(File path,String owner,Time time){
        this.path=path;
        this.owner=owner;
        this.time=time;
        db=ShadowDatabaseR35.open(path,owner);
        schema=Integer.parseInt(scalar("PRAGMA schema_version"));
    }
    private String scalar(String query,String... args){return ShadowDatabaseR35.value(db,query,args);}
    private static void require(boolean b,String reason) {
        if(!b) throw new IllegalArgumentException(reason);
    }
    private static String token(String s) {
        require(s!=null && s.matches("[a-zA-Z0-9_.:-]{1,128}"),"token");
        return s;
    }
    // Research calendar, day serial 0001..1440. Supply a verified game calendar in production.
    public static long due(String issue) {
        require(issue!=null && issue.matches("[2][0-9]{11}"),"issue");
        int n=Integer.parseInt(issue.substring(8));
        require(n>=1 && n<=1440,"serial");
        GregorianCalendar c=new GregorianCalendar(TimeZone.getTimeZone("UTC"),Locale.US);
        c.setLenient(false); c.clear();
        c.set(Integer.parseInt(issue.substring(0,4)),Integer.parseInt(issue.substring(4,6))-1,
              Integer.parseInt(issue.substring(6,8)));
        return c.getTimeInMillis()+n*60000L+3000L;
    }
    public static long deadline(String i,Lane l) {
        require(l!=null,"lane");
        return due(i)-(l==Lane.EARLY?55000L:5000L);
    }
    public static long cutoff(String i,Lane l) {
        return deadline(i,l)-(l==Lane.EARLY?1000L:0L);
    }
    private static void numbers(String body,boolean ticket) {
        require(body!=null,"null vector");
        if(ticket&&"PASS".equals(body))return;
        String[] x=body.split("-",-1);
        require(x.length==(ticket?4:10),"length");
        boolean[] used=new boolean[11];
        for(int j=0;j<x.length;j++){
            int a=Integer.parseInt(x[j]);
            require(a>=1&&a<=10&&Integer.toString(a).equals(x[j])&&!used[a],"invalid number");
            if(!ticket||j!=0)used[a]=true;
            if(ticket&&j>=2)require(a>Integer.parseInt(x[j-1]),"ticket order");
        }
    }
    private static final String OWNER="game=? AND issue=?";
    private static final String TRACK=OWNER+" AND lane=?";
    public static final class Commit {
        public final boolean inserted;
        public final String state;
        public final long returned,elapsedNanos;
        Commit(boolean inserted,String state,long wall,long duration){
            this.inserted=inserted;this.state=state;returned=wall;elapsedNanos=duration;
        }
        public boolean durable(){return "DURABLE".equals(state);}
    }
    private static final class Conflict extends IllegalStateException {
        final String before,after;
        Conflict(String before,String after){
            super("R35_IMMUTABLE_EVENT_CONFLICT");this.before=before;this.after=after;
        }
    }
    private static String digest(Object[] values){
        StringBuilder out=new StringBuilder();
        for(Object value:values){
            String field=value instanceof byte[]?StatsR27.sha256((byte[])value):String.valueOf(value);
            out.append('|').append(field.length()).append('|').append(field);
        }
        return StatsR27.sha256(out.toString());
    }
    private static byte[] bytes(byte[] value){
        require(value!=null&&value.length>0&&value.length<=1024*1024,"sealed bytes");
        return value.clone();
    }
    /** The table and columns are constant owner definitions, never caller SQL. */
    private boolean insert(String table,String columns,int keys,Object... row){
        String[] args=new String[keys];
        for(int i=0;i<keys;i++)args[i]=(String)row[i];
        String query="SELECT "+columns+" FROM "+table+" WHERE "+(keys==2?OWNER:TRACK);
        if(same(query,args,row))return false;
        db.execSQL("INSERT INTO "+table+"("+columns+") VALUES("+String.join(",",Collections.nCopies(row.length,"?"))+")",row);
        if(!same(query,args,row))throw new IllegalStateException("R35_WRITER_READBACK_FAILED");
        return true;
    }
    private boolean same(String query,String[] args,Object[] row){
        try(Cursor c=db.rawQuery(query,args)){
            if(!c.moveToFirst())return false;
            Object[] original=new Object[row.length];boolean match=true;
            for(int i=0;i<row.length;i++){
                original[i]=row[i] instanceof byte[]?c.getBlob(i):c.getString(i);
                match&=row[i] instanceof byte[]?Arrays.equals((byte[])row[i],(byte[])original[i])
                        :String.valueOf(row[i]).equals(original[i]);
            }
            if(!match||c.moveToNext())throw new Conflict(digest(original),digest(row));
            return true;
        }
    }
    void writer(){
        ShadowDatabaseR35.settings(db,false);
        if(schema!=Integer.parseInt(scalar("PRAGMA schema_version")))
            throw new IllegalStateException("R35_SCHEMA_REOPEN");
    }
    interface Mutation { boolean write(); }
    public TrialStoreR35 trials(){return new TrialStoreR35(this,db);}
    Commit emit(String g,String i,String event,long at,long until,Mutation operation){
        token(g);due(i);require(at>=0&&at<=time.wall(),"clock");
        long started=SystemClock.elapsedRealtimeNanos();
        boolean inserted;
        try{
            db.beginTransaction();
            try{
                writer();
                if(!event.startsWith("MISS")&&quarantined(g))throw new IllegalStateException("R35_PROTOCOL_QUARANTINED");
                verifyOwner();
                inserted=operation.write();
                verifyOwner();
                db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }catch(Conflict changed){
            isolate(g,i,event,changed.before,changed.after,changed.getMessage());
            throw changed;
        }
        long returned=time.wall(),elapsed=Math.max(0L,SystemClock.elapsedRealtimeNanos()-started);
        if(!inserted)return readAck(g,i,event);
        String state=returned<at?"UNCERTAIN":returned>until?"LATE_ACK":"DURABLE";
        db.beginTransaction();
        try{
            writer();
            db.execSQL("INSERT INTO s35_ack(game,issue,event,committed,elapsed_ns,status) VALUES(?,?,?,?,?,?)",
                    new Object[]{g,i,event,returned,elapsed,state});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        Commit ack=readAck(g,i,event);
        if(ack.returned!=returned||ack.elapsedNanos!=elapsed||!state.equals(ack.state))
            throw new IllegalStateException("R35_ACK_READBACK");
        return new Commit(true,state,returned,elapsed);
    }
    public synchronized Commit readAck(String g,String i,String event){
        try(Cursor c=db.rawQuery("SELECT status,committed,elapsed_ns FROM s35_ack WHERE "+OWNER+" AND event=?",
                new String[]{token(g),i,event})){
            if(!c.moveToFirst())return new Commit(false,"UNCERTAIN",-1L,-1L);
            return new Commit(false,c.getString(0),c.getLong(1),c.getLong(2));
        }
    }
    public synchronized void isolate(String g,String i,String kind,String before,String after,String reason){
        token(g);due(i);token(kind);
        db.beginTransaction();
        try{
            writer();
            db.execSQL("INSERT OR IGNORE INTO s35_conflict VALUES(?,?,?,?,?,?,?)",
                    new Object[]{g,i,kind,time.wall(),before,after,reason});
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    public synchronized boolean quarantined(String g){
        return scalar("SELECT 1 FROM s35_conflict WHERE game=? LIMIT 1",token(g))!=null;
    }
    private void needAck(String g,String i,String event){
        Commit ack=readAck(g,i,event);
        if(!ack.durable())throw new IllegalStateException("R35_UNCONFIRMED_"+event);
    }

    public synchronized Commit plan(String g,String i,long at){
        return emit(g,i,"PLAN",at,cutoff(i,Lane.EARLY),()->{
            String original=scalar("SELECT at FROM s35_plan WHERE "+OWNER,g,i);
            long first=original==null?at:Long.parseLong(original);
            require(first<=at,"plan clock regression");
            return insert("s35_plan","game,issue,due,at,mode",2,g,i,due(i),first,MODE);
        });
    }
    /** A late cold start records a missing opportunity at detection time. Never
     * forge a pre-cutoff plan to increase the apparent early coverage. */
    public synchronized boolean gap(String g,String i,long detected,String reason){
        token(g);long target=due(i);require(detected>target-56000&&detected<=time.wall(),"cold gap");
        db.beginTransaction();
        try{
            writer();
            if(scalar("SELECT 1 FROM s35_gap WHERE "+OWNER,g,i)!=null)return false;
            boolean added=insert("s35_gap","game,issue,due,detected,reason",2,g,i,target,detected,token(reason));
            verifyOwner();
            db.setTransactionSuccessful();return added;
        }finally{db.endTransaction();}
    }
    public String owner(){return owner;}
    /** Publish immutable initial parameters once. On every open the verified
     * read supplies a conservative availability bound for the new process. */
    public synchronized long seed(String game,String abi,byte[] initial){
        byte[] value=bytes(initial);
        String key=token(game),hash=StatsR27.sha256(value);
        Object[] fields={key,token(abi),hash,value};
        String sql="SELECT game,abi,digest,body FROM s35_seed WHERE game=?";
        String[] args={key};
        if(!same(sql,args,fields)){
            db.beginTransaction();
            try{
                writer();verifyOwner();
                db.execSQL("INSERT INTO s35_seed VALUES(?,?,?,?)",fields);
                verifyOwner();db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        if(!same(sql,args,fields))throw new IllegalStateException("R35_SEED_NOT_DURABLE");
        return time.wall();
    }
    // These are shared immutable pieces, never a frame or an observation.
    // Publication of a frame and its ordered list of hashes stays atomic.
    public synchronized int retain(Map<String,byte[]> chunks){
        require(chunks.size()<=80,"block count");
        Map<String,byte[]> missing=new LinkedHashMap<>();
        for(Map.Entry<String,byte[]> item:chunks.entrySet()){
            byte[] b=bytes(item.getValue());
            require(b.length<=16384&&item.getKey().equals(StatsR27.sha256(b)),"slice digest");
            try(Cursor c=db.rawQuery("SELECT body FROM s35_slice WHERE digest=?",new String[]{item.getKey()})){
                if(!c.moveToFirst())missing.put(item.getKey(),b);
                else if(!Arrays.equals(b,c.getBlob(0)))throw new IllegalStateException("R35_SLICE_CHANGED");
            }
        }
        Iterator<Map.Entry<String,byte[]>> it=missing.entrySet().iterator();
        while(it.hasNext()){
            db.beginTransaction();
            try{
                writer();verifyOwner();
                for(int n=0;n<8&&it.hasNext();n++){
                    Map.Entry<String,byte[]> e=it.next();
                    db.execSQL("INSERT INTO s35_slice VALUES(?,?)",new Object[]{e.getKey(),e.getValue()});
                }
                verifyOwner();db.setTransactionSuccessful();
            }finally{db.endTransaction();}
        }
        for(String hash:missing.keySet())slice(hash);
        return missing.size();
    }
    public synchronized byte[] slice(String hash){
        try(Cursor c=db.rawQuery("SELECT body FROM s35_slice WHERE digest=?",new String[]{token(hash)})){
            if(!c.moveToFirst())throw new IllegalStateException("R35_SLICE_MISSING");
            byte[] body=c.getBlob(0);
            if(!hash.equals(StatsR27.sha256(body)))throw new IllegalStateException("R35_SLICE_CHANGED");
            return body;
        }
    }
    public static final class Frame {
        public final String id,version;
        public final long at,first,latest,feedback,published;
        public final int depth;
        Frame(Cursor row){
            id=row.getString(0);version=row.getString(1);
            at=row.getLong(2);first=row.getLong(3);latest=row.getLong(4);
            feedback=row.getLong(5);published=row.getLong(6);depth=row.getInt(7);
        }
    }
    public synchronized Frame frame(String game,String issue,Lane lane){
        try(Cursor c=db.rawQuery("SELECT frame_id,version,at,prior_first,latest,feedback,published,depth FROM s35_frame WHERE "
                +TRACK,new String[]{token(game),issue,lane.name()})){
            if(!c.moveToFirst())return null;
            needAck(game,issue,"FRAME_"+lane);
            return new Frame(c);
        }
    }
    public synchronized Commit freeze(String g,String i,Lane lane,long at,long first,long latest,
                                      long feedback,long published,int depth,String id,String version,byte[] original){
        return freeze(g,i,lane,at,first,latest,feedback,published,depth,id,version,original,cutoff(i,lane));
    }
    public synchronized Commit freeze(String g,String i,Lane lane,long at,long first,long latest,
                                      long feedback,long published,int depth,String id,String version,byte[] original,long until){
        return freeze(g,i,lane,at,first,latest,feedback,published,depth,id,version,original,until,null);
    }
    public synchronized Commit freeze(String g,String i,Lane lane,long at,long first,long latest,
                                      long feedback,long published,int depth,String id,String version,
                                      byte[] original,long until,TrialStoreR35.Seal trial){
        require(until<=cutoff(i,lane)&&at<=until,"effective cutoff");
        require(lane!=null&&depth>=12&&depth<=5000&&latest>=first&&first>=due(i)-60000,"previous");
        require(feedback>=0&&published>=feedback&&Math.max(latest,published)<at&&at<=cutoff(i,lane),"input late");
        token(id);token(version);
        byte[] frozen=bytes(original);
        require(id.equals(StatsR27.sha256(frozen)),"frame digest");
        return emit(g,i,"FRAME_"+lane,at,until,()->{
            needAck(g,i,"PLAN");
            if(!"seed".equals(version)){
                String trained=scalar("SELECT issue FROM s35_learn WHERE game=? AND version=?",g,version);
                if(trained==null)throw new IllegalStateException("R35_NO_PARENT");
                needAck(g,trained,"LEARN");
                require(readAck(g,trained,"LEARN").returned<=published,"unpublished");
            }
            boolean added=insert("s35_frame","game,issue,lane,at,prior_first,latest,feedback,published,depth,frame_id,version",
                    3,g,i,lane.name(),at,first,latest,feedback,published,depth,id,version);
            if(added!=insert("s35_input","game,issue,lane,snapshot,digest",3,g,i,lane.name(),frozen,id))
                throw new IllegalStateException("R35_PARTIAL_FRAME");
            if(trial!=null)trials().bind(g,i,lane,id,until,at,added,trial);
            return added;
        });
    }
    public synchronized Commit finish(String g,String i,Lane lane,long at,String ticket,byte[] proof){
        return finish(g,i,lane,at,ticket,proof,deadline(i,lane));
    }
    public synchronized Commit finish(String g,String i,Lane lane,long at,String ticket,byte[] proof,long until){
        require(until<=deadline(i,lane)&&at<=until,"effective deadline");
        numbers(ticket,true);
        String[] fields=ticket.split("-");
        boolean pass="PASS".equals(ticket);
        int[] action=new int[4];
        if(!pass)for(int n=0;n<4;n++)action[n]=Integer.parseInt(fields[n]);
        byte[] decision=bytes(proof);
        return emit(g,i,"END_"+lane,at,until,()->{
            needAck(g,i,"FRAME_"+lane);
            boolean added=insert("s35_end","game,issue,lane,at,state,pos,n1,n2,n3",3,g,i,lane.name(),at,
                    pass?"PASS":"SHADOW",action[0],action[1],action[2],action[3]);
            if(added!=insert("s35_action","game,issue,lane,proof,digest",3,g,i,lane.name(),decision,StatsR27.sha256(decision)))
                throw new IllegalStateException("R35_PARTIAL_ACTION");
            return added;
        });
    }
    public synchronized Commit miss(String g,String i,Lane lane,long at){
        require(at>deadline(i,lane),"premature miss");
        return emit(g,i,"MISS_"+lane,at,Long.MAX_VALUE,()->insert("s35_end","game,issue,lane,at,state,pos,n1,n2,n3",
                3,g,i,lane.name(),at,"MISSED",0,0,0,0));
    }
    public static String compact(String result){
        numbers(result,false);
        StringBuilder out=new StringBuilder(10);
        for(String s:result.split("-"))out.append("10".equals(s)?"A":s);
        return out.toString();
    }
    public static String expanded(String compact){
        require(compact!=null&&compact.length()==10,"permutation");
        StringBuilder out=new StringBuilder();
        for(int n=0;n<10;n++){
            char x=compact.charAt(n);
            if(n!=0)out.append('-');
            out.append(x=='A'?"10":String.valueOf(x));
        }
        numbers(out.toString(),false);
        return out.toString();
    }
    /** Exact preceding issue on the fast path, bounded oldest-first seeks
     * outside it. An unavailable old draw cannot pin a newer dispatch. */
    public synchronized List<String> unreceived(String game,String after,String through,int limit){
        due(through);token(game);if(!after.isEmpty())due(after);
        require(limit>0&&limit<=16,"receipt page");
        ArrayList<String> result=new ArrayList<>();
        if(quarantined(game))return result;
        try(Cursor c=db.rawQuery("SELECT p.issue FROM s35_selected p"
                +" JOIN s35_ack a ON a.game=p.game AND a.issue=p.issue AND a.event='END_'||p.lane"
                +" WHERE p.game=? AND p.issue>? AND p.issue<=? AND a.status='DURABLE' AND p.real_allowed=0"
                +" AND NOT EXISTS(SELECT 1 FROM s35_receipt r WHERE r.game=p.game AND r.issue=p.issue)"
                +" ORDER BY p.issue LIMIT ?",new String[]{game,after,through,Integer.toString(limit)})){
            while(c.moveToNext())result.add(c.getString(0));
        }
        return result;
    }
    public synchronized Lane selectedLane(String game,String issue){
        String lane=scalar("SELECT lane FROM s35_selected WHERE "+OWNER,token(game),issue);
        return lane==null?null:Lane.valueOf(lane);
    }

    public synchronized Commit receipt(String g,String i,long received,long firstVisible,String result,
                                       String revision,String drawHash,long settled){
        String vector=compact(result);token(revision);token(drawHash);
        require(settled>=firstVisible&&settled<=received&&firstVisible>=due(i),"settlement clock");
        return emit(g,i,"RECEIPT",received,Long.MAX_VALUE,()->{
            // Redelivery can be later than the original write. Immutable source
            // identity, authoritative times and result must still match exactly.
            String stored=scalar("SELECT at FROM s35_receipt WHERE "+OWNER,g,i);
            long at=stored==null?received:Long.parseLong(stored);
            boolean added=insert("s35_receipt","game,issue,at,first_visible,result",2,g,i,at,firstVisible,vector);
            if(added!=insert("s35_source","game,issue,revision,draw_hash,settled,owner",2,g,i,revision,drawHash,settled,owner))
                throw new IllegalStateException("R35_PARTIAL_RECEIPT");
            return added;
        });
    }
    public static final class Sample {
        public final Lane lane;
        public final String game,issue,frameId,frozenVersion,action,result,revision,drawHash;
        public final long firstVisible,received,settled,completed;
        public final int depth;
        Sample(Cursor c){
            game=c.getString(0);issue=c.getString(1);lane=Lane.valueOf(c.getString(2));
            frameId=c.getString(3);frozenVersion=c.getString(4);
            action="PASS".equals(c.getString(5))?"PASS":c.getInt(6)+"-"+c.getInt(7)+"-"+c.getInt(8)+"-"+c.getInt(9);
            numbers(action,true);
            result=expanded(c.getString(10));firstVisible=c.getLong(11);received=c.getLong(12);completed=c.getLong(13);
            revision=c.getString(14);drawHash=c.getString(15);settled=c.getLong(16);depth=c.getInt(17);
        }
    }
    private static final String PENDING="SELECT p.game,p.issue,p.lane,p.frame_id,p.version,p.state,p.pos,p.n1,p.n2,p.n3,"
            +"p.result,p.first_visible,p.received,p.at,s.revision,s.draw_hash,s.settled,p.depth FROM s35_pending p"
            +" JOIN s35_source s ON s.game=p.game AND s.issue=p.issue"
            +" JOIN s35_ack a ON a.game=p.game AND a.issue=p.issue AND a.event='END_'||p.lane"
            +" JOIN s35_ack r ON r.game=p.game AND r.issue=p.issue AND r.event='RECEIPT'"
            +" WHERE p.game=? AND p.received<? AND p.at<? AND a.committed<? AND r.committed<?"
            +" AND a.status='DURABLE' AND r.status='DURABLE' AND s.owner=?";
    public synchronized Sample pending(String game,String issue,long before){
        if(issue!=null)due(issue);
        if(quarantined(game))return null;
        String limit=String.valueOf(before);
        String[] args=issue==null?new String[]{game,limit,limit,limit,limit,owner}
                :new String[]{game,limit,limit,limit,limit,owner,issue};
        try(Cursor c=db.rawQuery(PENDING+(issue==null?"":" AND p.issue=?")+" ORDER BY p.received,p.issue LIMIT 1",args)){
            return c.moveToFirst()?new Sample(c):null;
        }
    }
    public synchronized byte[] original(String game,String issue,Lane lane,boolean input){
        String sql=input?"SELECT snapshot,digest FROM s35_input":"SELECT proof,digest FROM s35_action";
        try(Cursor c=db.rawQuery(sql+" WHERE "+TRACK,new String[]{game,issue,lane.name()})){
            if(!c.moveToFirst())throw new IllegalStateException("R35_SEALED_BYTES_MISSING");
            byte[] raw=c.getBlob(0);
            if(!StatsR27.sha256(raw).equals(c.getString(1)))throw new IllegalStateException("R35_SEALED_BYTES_DAMAGED");
            return raw;
        }
    }
    public static final class Model {
        public final String issue,version,prior,abi,through,digest;
        public final long published,feedback;
        private final byte[] sealed;
        private Model(Cursor c){
            issue=c.getString(0);version=c.getString(1);prior=c.getString(2);abi=c.getString(3);
            through=c.getString(4);digest=c.getString(5);published=c.getLong(6);feedback=c.getLong(7);sealed=c.getBlob(8);
            if(!StatsR27.sha256(sealed).equals(digest)||published<feedback)
                throw new IllegalStateException("R35_MODEL_DAMAGED");
        }
        public byte[] bytes(){return sealed.clone();}
    }
    public synchronized String version(String game){
        String head=scalar("SELECT version FROM s35_learn WHERE game=? ORDER BY at DESC,rowid DESC LIMIT 1",token(game));
        return head==null?"seed":head;
    }
    private void requireParentAt(String game,String parent,long at){
        if("seed".equals(parent))return;
        // s35_clock covers the body but not the later COMMIT observation.
        // Recheck that observation under the same lock as the child insert.
        if(scalar("SELECT 1 FROM s35_learn p JOIN s35_ack a USING(game,issue)"
                +" WHERE p.game=? AND p.version=? AND a.event='LEARN' AND a.status='DURABLE'"
                +" AND p.at<=a.committed AND a.committed<CAST(? AS INTEGER)",
                game,parent,String.valueOf(at))==null)
            throw new IllegalStateException("R35_LEARN_PARENT_TIME");
    }
    public synchronized Model model(String game,String version){
        if("seed".equals(version))return null;
        try(Cursor c=db.rawQuery("SELECT l.issue,l.version,l.prior,m.abi,m.trained_through,m.digest,a.committed,r.at,l.checkpoint,l.at"
                +" FROM s35_learn l JOIN s35_model m ON m.game=l.game AND m.issue=l.issue"
                +" JOIN s35_receipt r ON r.game=l.game AND r.issue=l.issue"
                +" JOIN s35_ack a ON a.game=l.game AND a.issue=l.issue AND a.event='LEARN' AND a.status='DURABLE'"
                +" WHERE l.game=? AND l.version=?",new String[]{token(game),token(version)})){
            if(!c.moveToFirst()||c.getLong(6)<c.getLong(9))throw new IllegalStateException("R35_MODEL_UNCONFIRMED");
            requireParentAt(game,c.getString(2),c.getLong(9));
            return new Model(c);
        }
    }
    public static final class Evaluation {
        public final String actionHash,proof;
        public final double crossEntropy,brier,mass;
        public final int actual,hit;
        public Evaluation(String actionHash,double crossEntropy,double brier,double mass,int actual,int hit,String proof){
            require(actionHash.matches("[0-9a-f]{64}")&&proof.matches("[0-9a-f]{64}")
                    &&crossEntropy>=0d&&Double.isFinite(crossEntropy)&&brier>=0d&&brier<=2d
                    &&((hit==-1&&mass==0d&&actual==0)||(hit>=0&&hit<=1&&actual>=1&&actual<=10&&mass>=0d&&mass<=1d)),
                    "invalid assessment");
            this.actionHash=actionHash;this.crossEntropy=crossEntropy;this.brier=brier;this.mass=mass;
            this.actual=actual;this.hit=hit;this.proof=proof;
        }
    }
    public synchronized Commit consume(Sample sample,long at,String parent,String next,String abi,
                                       String through,byte[] checkpoint){
        return consume(sample,at,parent,next,abi,through,checkpoint,null);
    }
    public synchronized Commit consume(Sample sample,long at,String parent,String next,String abi,
                                       String through,byte[] checkpoint,Evaluation evaluation){
        String g=sample.game,i=sample.issue;
        require(!PROTOCOL.equals(g)||evaluation!=null,"unassessed protocol");
        if(evaluation!=null)require((evaluation.hit==-1)=="PASS".equals(sample.action)
                &&evaluation.actionHash.equals(scalar("SELECT digest FROM s35_action WHERE "+TRACK,g,i,sample.lane.name())),
                "assessment action");
        token(parent);token(next);token(abi);due(through);
        require(!parent.equals(next)&&!"seed".equals(next)&&through.compareTo(i)>=0,"child");
        byte[] sealed=bytes(checkpoint);String hash=StatsR27.sha256(sealed);
        Commit result=emit(g,i,"LEARN",at,Long.MAX_VALUE,()->{
            String stored=scalar("SELECT at FROM s35_learn WHERE "+OWNER,g,i);
            if(stored==null){
                Sample head=pending(g,null,at);
                if(head==null||!i.equals(head.issue)||!sample.frameId.equals(head.frameId)
                        ||!sample.revision.equals(head.revision)||!sample.result.equals(head.result)
                        ||!sample.action.equals(head.action)||sample.lane!=head.lane||!parent.equals(version(g)))
                    throw new IllegalStateException("R35_LEARN_STALE_OR_OUT_OF_ORDER");
            }
            long originalAt=stored==null?at:Long.parseLong(stored);
            if(stored==null)requireParentAt(g,parent,originalAt);
            boolean added=insert("s35_learn","game,issue,lane,at,prior,version,checkpoint",2,g,i,sample.lane.name(),
                    originalAt,parent,next,sealed);
            // A changed retry must first cross the immutable-body comparison
            // so it still records a conflict and quarantines this protocol.
            if(!added)requireParentAt(g,parent,originalAt);
            if(added!=insert("s35_model","game,issue,abi,digest,trained_through",2,g,i,abi,hash,through))
                throw new IllegalStateException("R35_PARTIAL_LEARNING");
            if(evaluation!=null&&added!=insert("s35_score","game,issue,frame,action_hash,frozen_version,revision,"
                    +"cross_entropy,brier,probability,actual,hit,proof",2,g,i,sample.frameId,evaluation.actionHash,
                    sample.frozenVersion,sample.revision,Double.toHexString(evaluation.crossEntropy),
                    Double.toHexString(evaluation.brier),Double.toHexString(evaluation.mass),evaluation.actual,
                    evaluation.hit,evaluation.proof))throw new IllegalStateException("R35_PARTIAL_ASSESSMENT");
            return added;
        });
        // No standalone LEARN acknowledgement API. Even recovery must replay
        // the immutable assessment, parent, version and checkpoint bytes.
        return evaluation!=null&&!result.inserted&&result.returned<0L
                ?observed(sample,"LEARN",evaluation.proof):result;
    }
    public synchronized String assessment(String game,String issue){
        return scalar("SELECT proof FROM s35_score WHERE "+OWNER,token(game),issue);
    }
    private static final String RECORDED="SELECT p.game,p.issue,p.lane,p.frame_id,p.version,p.state,p.pos,p.n1,p.n2,p.n3,"
            +"r.result,r.first_visible,r.at,p.at,s.revision,s.draw_hash,s.settled,p.depth FROM s35_selected p"
            +" JOIN s35_receipt r USING(game,issue) JOIN s35_source s USING(game,issue)"
            +" JOIN s35_ack a ON a.game=p.game AND a.issue=p.issue AND a.event='END_'||p.lane"
            +" WHERE p.game=? AND s.owner=? AND a.status='DURABLE'";
    public synchronized Sample recorded(String game,String issue){
        due(issue);
        try(Cursor c=db.rawQuery(RECORDED+" AND p.issue=?",new String[]{token(game),owner,issue})){
            return c.moveToFirst()?new Sample(c):null;
        }
    }
    public synchronized String interrupted(String game,String event){
        require("LEARN".equals(event)||"RECEIPT".equals(event),"recover event");
        String from="LEARN".equals(event)?"s35_learn":"s35_receipt";
        return scalar("SELECT r.issue FROM "+from+" r WHERE r.game=? AND NOT EXISTS(SELECT 1 FROM s35_ack a"
                +" WHERE a.game=r.game AND a.issue=r.issue AND a.event=?) ORDER BY r.at,r.issue LIMIT 1",token(game),event);
    }
    public synchronized String prior(String game,String issue){
        return scalar("SELECT prior FROM s35_learn WHERE "+OWNER,token(game),issue);
    }
    /** A process died after the business COMMIT but before its local return
     * stamp. Only receipts and re-evaluated checkpoints can acquire a later
     * observation bound. Never turn an unobserved EARLY action into a hit. */
    public synchronized Commit observedReceipt(Sample sample){
        return observed(sample,"RECEIPT",sample.revision);
    }
    private Commit observed(Sample sample,String event,String proof){
        String game=sample.game,issue=sample.issue;
        boolean learn="LEARN".equals(event);
        require((learn||"RECEIPT".equals(event))&&proof.matches("[0-9a-f]{64}"),"recovery");
        long at=time.wall();
        db.beginTransaction();
        try{
            writer();verifyOwner();
            require(!quarantined(game)&&at>=sample.received&&at>=sample.settled,"recovery time");
            if(readAck(game,issue,event).returned<0){
                Sample row=recorded(game,issue);
                require(row!=null&&row.received==sample.received&&row.revision.equals(sample.revision)
                        &&row.result.equals(sample.result)&&row.frameId.equals(sample.frameId)
                        &&row.completed==sample.completed&&row.firstVisible==sample.firstVisible&&row.lane==sample.lane
                        &&row.frozenVersion.equals(sample.frozenVersion)&&row.settled==sample.settled&&row.depth==sample.depth
                        &&row.action.equals(sample.action)&&row.drawHash.equals(sample.drawHash),"recovery input");
                if(learn){
                    needAck(game,issue,"RECEIPT");
                    require(proof.equals(assessment(game,issue))&&at>=Long.parseLong(scalar(
                            "SELECT at FROM s35_learn WHERE "+OWNER,game,issue)),"recovery checkpoint");
                }else require(proof.equals(row.revision),"recovery revision");
                db.execSQL("INSERT INTO s35_ack VALUES(?,?,?,?,0,'DURABLE')",new Object[]{game,issue,event,at});
                db.execSQL("INSERT INTO s35_reopened VALUES(?,?,?,?,?)",new Object[]{game,issue,event,at,proof});
            }
            verifyOwner();db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        return readAck(game,issue,event);
    }

    public synchronized boolean learned(String g,String i){
        return scalar("SELECT 1 FROM s35_learn WHERE "+OWNER,g,i)!=null;
    }
    public synchronized String status(String g,String i,Lane lane){
        token(g);due(i);require(lane!=null,"lane");
        String[] args={g,i,lane.name()};
        try(Cursor c=db.rawQuery("SELECT state,pos,n1,n2,n3 FROM s35_end WHERE "+TRACK,args)){
            if(c.moveToFirst())return "SHADOW".equals(c.getString(0))
                    ?c.getInt(1)+"-"+c.getInt(2)+"-"+c.getInt(3)+"-"+c.getInt(4):c.getString(0);
        }
        if(scalar("SELECT 1 FROM s35_frame WHERE "+TRACK,args)!=null)return "FROZEN";
        if(scalar("SELECT 1 FROM s35_gap WHERE "+OWNER,g,i)!=null)return "MISSED";
        return scalar("SELECT 1 FROM s35_plan WHERE "+OWNER,g,i)==null?"ABSENT":"WAIT";
    }
    /** Bounded, calendar-ordered recovery. Re-querying an already closed lane
     * never produces a second action. Cold start does not recreate lost frames. */
    public synchronized int recover(String game,long now,int limit){
        require(limit>=1&&limit<=128&&now<=time.wall(),"recovery");
        int count=0;
        for(Lane lane:Lane.values()){
            if(count==limit)break;
            List<String> issues=new ArrayList<>();
            try(Cursor c=db.rawQuery("SELECT issue FROM s35_plan p WHERE game=? AND due<? AND NOT EXISTS"
                    +"(SELECT 1 FROM s35_end e WHERE e.game=p.game AND e.issue=p.issue AND e.lane=?)"
                    +" ORDER BY due LIMIT ?",new String[]{token(game),Long.toString(now+(lane==Lane.EARLY?55000:5000)),
                    lane.name(),Integer.toString(limit-count)})){
                while(c.moveToNext())issues.add(c.getString(0));
            }
            for(String issue:issues)if(miss(game,issue,lane,now).inserted)count++;
        }
        return count;
    }
    /** Recoverable business calendar in the research database. No persisted
     * elapsed clock is applied to a different boot or service generation. */
    public synchronized void session(String game,String session,long generation,String process,String boot,
                                     String release,long at,long mono,String kind){
        token(game);token(session);token(process);token(kind);
        require(generation>0&&at>0&&at<=time.wall()&&mono>=0&&boot!=null&&!boot.isEmpty()&&boot.length()<=256
                &&release!=null&&release.matches("[a-f0-9]{64}"),"session");
        String[] key={game,session,kind};
        db.beginTransaction();
        try{
            writer();
            String sql="SELECT game,session,generation,process,boot,release,at,mono,kind FROM s35_session"
                    +" WHERE game=? AND session=? AND kind=?";
            Object[] args={game,session,generation,process,boot,release,at,mono,kind};
            if(!same(sql,key,args)){
                if(!"START".equals(kind)){
                    String start=scalar("SELECT mono FROM s35_session WHERE game=? AND session=? AND process=?"
                            +" AND boot=? AND release=? AND generation=? AND kind='START'",
                            game,session,process,boot,release,Long.toString(generation));
                    require(start!=null&&Long.parseLong(start)<=mono,"missing session");
                }
                db.execSQL("INSERT INTO s35_session VALUES(?,?,?,?,?,?,?,?,?)",args);
                if(!same(sql,key,args))throw new IllegalStateException("R35_SESSION_READBACK");
            }
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
    }
    public synchronized boolean note(String game,String issue,String stage,String reason){
        token(game);due(issue);token(stage);token(reason);
        String sql="SELECT reason FROM s35_notice WHERE game=? AND issue=? AND stage=?";
        if(scalar(sql,game,issue,stage)!=null)return false;
        db.beginTransaction();
        try{
            writer();
            db.execSQL("INSERT OR IGNORE INTO s35_notice VALUES(?,?,?,?,?)",new Object[]{game,issue,stage,time.wall(),reason});
            boolean inserted="1".equals(scalar("SELECT changes()"));
            db.setTransactionSuccessful();return inserted;
        }finally{db.endTransaction();}
    }
    static final long ORIGIN=1577836803000L;
    public static final String PROTOCOL="Binance1-PK10.rev35.utc3.all.v1";
    /** Lock-free minute phase of this protocol for background admission only.
     * Does not select a target, attest an opening or extend an EARLY deadline. */
    public static long elapsedInMinute(long wall){
        return wall<ORIGIN ? -1L : (wall-ORIGIN)%60000L;
    }

    public static String targetAt(long wall){
        require(wall>=ORIGIN,"epoch");
        long ordinal=(wall-ORIGIN)/60000L+1L;
        String issue=com.ethk3.novaonepro.TargetIssueResolver.fromSequenceOrdinalSU1(ordinal);
        require(due(issue)==ORIGIN+ordinal*60000L,"calendar");
        return issue;
    }
    /** A display fallback or an API date parameter must never set P.
     * Check the actual normalized provider timestamp and the canonical issue
     * sequence independently. An earlier actual opening can only tighten time. */
    public static boolean matchesCalendar(String game,String previous,long open,String target){
        if(!"Binance1-PK10".equals(game)||!com.ethk3.novaonepro.TargetIssueResolver.exact(previous,target).valid)return false;
        long p=due(target)-60000L;
        return due(previous)==p && open>=p-999L && open<=p+999L;
    }
    public static long effectiveDeadline(String previous,long open,String target){
        if(!matchesCalendar("Binance1-PK10",previous,open,target))throw new IllegalArgumentException("R35_CALENDAR_MISMATCH");
        return Math.min(deadline(target,Lane.EARLY),open+5000L);
    }

    private boolean known(String game,String issue){
        return scalar("SELECT 1 FROM s35_plan WHERE "+OWNER+" UNION ALL SELECT 1 FROM s35_gap WHERE "+OWNER+" LIMIT 1",
                game,issue,game,issue)!=null;
    }
    private String gapReason(String game,long due){
        String kind=scalar("SELECT kind FROM s35_session WHERE game=? AND at<=? ORDER BY at DESC,rowid DESC LIMIT 1",
                game,Long.toString(due-60000L));
        if("STOPPED".equals(kind))return "USER_STOPPED";
        return kind==null?"COLD_START":"NO_ACTIVE_PLAN";
    }
    /** Advance only across exact plans or durable missed opportunities. The
     * cursor is disposable, each skipped minute remains an immutable gap.
     * The bound limits recovery work in a single real-time service turn. */
    private int fillGaps(String g,long now,long until,int limit){
        String previous=scalar("SELECT due FROM s35_contiguous WHERE game=?",g);
        if(previous!=null&&Long.parseLong(previous)>=until)return 0;
        long earliest=0;
        if(previous==null){
            String start=scalar("SELECT min(d) FROM (SELECT min(due) d FROM s35_plan WHERE game=?"
                    +" UNION ALL SELECT min(due) d FROM s35_gap WHERE game=?)",g,g);
            if(start==null)return 0;
            earliest=Long.parseLong(start);
            if(earliest>until)return 0;
        }
        int count=0;
        db.beginTransaction();
        try{
            writer();
            long last=previous==null?earliest-60000L:Long.parseLong(previous);
            if(!Objects.equals(previous,scalar("SELECT due FROM s35_contiguous WHERE game=?",g)))return 0;
            for(int n=0;n<limit&&last<until;n++){
                long next=last+60000L;
                String target=targetAt(next-60000L);
                if(!known(g,target)){
                    if(now<=next-56000L)break;
                    insert("s35_gap","game,issue,due,detected,reason",2,g,target,next,now,gapReason(g,next));
                    count++;
                }
                if(previous==null&&n==0){
                    db.execSQL("INSERT INTO s35_contiguous VALUES(?,?,?,?)",new Object[]{g,next,target,earliest});
                }else{
                    db.execSQL("UPDATE s35_contiguous SET due=?,issue=? WHERE game=? AND due=?",
                            new Object[]{next,target,g,last});
                }
                if(!"1".equals(scalar("SELECT changes()")))throw new IllegalStateException("R35_COVERAGE_CAS");
                last=next;
            }
            verifyOwner();
            db.setTransactionSuccessful();
        }finally{db.endTransaction();}
        return count;
    }
    public static final class Turn {
        public final String target,identity,early,background,pending;
        public final int plans,expired,gaps;
        public final long through;
        Turn(String target,String identity,String early,String background,String pending,
                int plans,int expired,int gaps,long through){
            this.target=target;this.identity=identity;this.early=early;this.background=background;
            this.pending=pending;this.plans=plans;this.expired=expired;this.gaps=gaps;this.through=through;
        }
    }
    public synchronized Turn advance(String game,long now,int limit){
        verifyOwner();
        require(limit>0&&limit<=32&&now<=time.wall(),"calendar turn");
        token(game);
        String value=Long.toString(now);
        if(scalar("SELECT 1 FROM s35_clock WHERE game=? AND at>? UNION ALL SELECT 1 FROM s35_session"
                +" WHERE game=? AND at>? LIMIT 1",game,value,game,value)!=null)
            throw new IllegalStateException("R35_CLOCK_REGRESSION");
        String target=targetAt(now);
        long t=due(target);
        int planned=0,gaps=0;
        boolean urgent=now<=deadline(target,Lane.EARLY);
        // A bound calendar is the service's serial stage owner. PLAN and its return ACK both
        // fsync. Keep a second upcoming minute ready during idle time, including UTC rollover.
        // A cold start in P..P+5 can still open this target but must not wait on a future PLAN.
        // Standalone replay retains its original current-plus-next cadence.
        int horizon=active==null?2:(urgent?1:3);
        String issue=target;
        for(int n=0;n<horizon;n++){
            if(n>0)issue=com.ethk3.novaonepro.TargetIssueResolver.next(issue).targetIssue;
            if(known(game,issue))continue;
            long observed=active==null||n==0?now:time.wall();
            require(observed>=now,"plan clock regression");
            if(n>0&&observed>=t)break;
            if(observed<=cutoff(issue,Lane.EARLY)){
                Commit ack=plan(game,issue,observed);
                if(!ack.durable())note(game,issue,"PLAN_ACK",ack.state);
                if(ack.inserted)planned++;
            }else if(gap(game,issue,observed,gapReason(game,due(issue))))gaps++;
        }
        int expired=0;
        if(!urgent){
            for(Lane lane:Lane.values()){
                if(now<=deadline(target,lane))continue;
                String state=status(game,target,lane);
                if(("WAIT".equals(state)||"FROZEN".equals(state))&&miss(game,target,lane,now).inserted)expired++;
            }
            expired+=recover(game,now,limit);
            gaps+=fillGaps(game,now,t,limit);
        }
        String at=scalar("SELECT at FROM s35_plan WHERE "+OWNER,game,target);
        String id=at==null?"":StatsR27.sha256(owner+"|"+game+"|"+target+"|"+t+"|"+at+"|"+MODE);
        String through=scalar("SELECT due FROM s35_contiguous WHERE game=?",game);
        Sample head=urgent?null:pending(game,null,now);
        return new Turn(target,id,status(game,target,Lane.EARLY),status(game,target,Lane.BACKGROUND),
                head==null?null:head.issue,planned,expired,gaps,through==null?0:Long.parseLong(through));
    }

    @Override public synchronized void close(){db.close();}
}
