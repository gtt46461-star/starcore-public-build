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
    private void writer(){
        ShadowDatabaseR35.settings(db,false);
        if(schema!=Integer.parseInt(scalar("PRAGMA schema_version")))
            throw new IllegalStateException("R35_SCHEMA_REOPEN");
    }
    private interface Mutation { boolean write(); }
    private Commit emit(String g,String i,String event,long at,long until,Mutation operation){
        token(g);due(i);require(at>=0&&at<=time.wall(),"clock");
        long started=SystemClock.elapsedRealtimeNanos();
        boolean inserted;
        try{
            db.beginTransaction();
            try{
                writer();
                if(!event.startsWith("MISS")&&quarantined(g))throw new IllegalStateException("R35_PROTOCOL_QUARANTINED");
                inserted=operation.write();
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
        return emit(g,i,"PLAN",at,cutoff(i,Lane.EARLY),()->insert("s35_plan","game,issue,due,at,mode",
                2,g,i,due(i),at,MODE));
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
            db.setTransactionSuccessful();return added;
        }finally{db.endTransaction();}
    }
    public synchronized Commit freeze(String g,String i,Lane lane,long at,long first,long latest,
                                      long feedback,long published,int depth,String id,String version,byte[] original){
        require(lane!=null&&depth>=12&&depth<=5000&&latest>=first&&first>=due(i)-60000,"previous");
        require(feedback>=0&&published>=feedback&&Math.max(latest,published)<at&&at<=cutoff(i,lane),"input late");
        token(id);token(version);
        byte[] frozen=bytes(original);
        require(id.equals(StatsR27.sha256(frozen)),"frame digest");
        return emit(g,i,"FRAME_"+lane,at,cutoff(i,lane),()->{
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
            return added;
        });
    }
    public synchronized Commit finish(String g,String i,Lane lane,long at,String ticket,byte[] proof){
        numbers(ticket,true);
        String[] fields=ticket.split("-");
        boolean pass="PASS".equals(ticket);
        int[] action=new int[4];
        if(!pass)for(int n=0;n<4;n++)action[n]=Integer.parseInt(fields[n]);
        byte[] decision=bytes(proof);
        return emit(g,i,"END_"+lane,at,deadline(i,lane),()->{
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
    public synchronized Model model(String game,String version){
        if("seed".equals(version))return null;
        try(Cursor c=db.rawQuery("SELECT l.issue,l.version,l.prior,m.abi,m.trained_through,m.digest,a.committed,r.at,l.checkpoint"
                +" FROM s35_learn l JOIN s35_model m ON m.game=l.game AND m.issue=l.issue"
                +" JOIN s35_receipt r ON r.game=l.game AND r.issue=l.issue"
                +" JOIN s35_ack a ON a.game=l.game AND a.issue=l.issue AND a.event='LEARN' AND a.status='DURABLE'"
                +" WHERE l.game=? AND l.version=?",new String[]{token(game),token(version)})){
            if(!c.moveToFirst())throw new IllegalStateException("R35_MODEL_UNCONFIRMED");
            return new Model(c);
        }
    }
    public synchronized Commit consume(Sample sample,long at,String parent,String next,String abi,
                                       String through,byte[] checkpoint){
        String g=sample.game,i=sample.issue;
        token(parent);token(next);token(abi);due(through);
        require(!parent.equals(next)&&!"seed".equals(next)&&through.compareTo(i)>=0,"child");
        byte[] sealed=bytes(checkpoint);String hash=StatsR27.sha256(sealed);
        return emit(g,i,"LEARN",at,Long.MAX_VALUE,()->{
            String stored=scalar("SELECT at FROM s35_learn WHERE "+OWNER,g,i);
            if(stored==null){
                Sample head=pending(g,null,at);
                if(head==null||!i.equals(head.issue)||!sample.frameId.equals(head.frameId)
                        ||!sample.revision.equals(head.revision)||!sample.result.equals(head.result)
                        ||!sample.action.equals(head.action)||sample.lane!=head.lane||!parent.equals(version(g)))
                    throw new IllegalStateException("R35_LEARN_STALE_OR_OUT_OF_ORDER");
            }
            boolean added=insert("s35_learn","game,issue,lane,at,prior,version,checkpoint",2,g,i,sample.lane.name(),
                    stored==null?at:Long.parseLong(stored),parent,next,sealed);
            if(added!=insert("s35_model","game,issue,abi,digest,trained_through",2,g,i,abi,hash,through))
                throw new IllegalStateException("R35_PARTIAL_LEARNING");
            return added;
        });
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
    @Override public synchronized void close(){db.close();}
}
