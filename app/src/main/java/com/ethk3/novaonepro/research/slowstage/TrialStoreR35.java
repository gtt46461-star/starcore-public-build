package com.ethk3.novaonepro.research.slowstage;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import com.ethk3.novaonepro.TrialArmsR35;
import java.util.*;
import static com.ethk3.novaonepro.research.slowstage.StageClock.*;

/**
 * Typed access to the StageClock connection. Trial input shares the original
 * frame transaction. Research results have their own return stamps and never
 * replace the original selected action. A missing action stamp is final.
 */
public final class TrialStoreR35 {
    public static final String ACTION="TRIAL_ACTION",INLINE="TRIAL_INLINE",LEARN="TRIAL_LEARN";
    private static final String G=PROTOCOL;
    private final StageClock owner;
    private final SQLiteDatabase db;
    TrialStoreR35(StageClock owner,SQLiteDatabase db){this.owner=owner;this.db=db;}
    private static void need(boolean ok,String what){
        if(!ok)throw new IllegalStateException("R35_TRIAL_"+what);
    }
    private static String hash(byte[] b){
        need(b!=null&&b.length>0&&b.length<=1048576,"RECORD_SIZE");
        return StatsR27.sha256(b);
    }
    private String value(String q,String... args){return ShadowDatabaseR35.value(db,q,args);}
    private static String key(String s){need(s!=null&&s.matches("[a-f0-9]{64}"),"DIGEST");return s;}
    private static String session(String s){need(s!=null&&!s.isEmpty()&&s.length()<=128,"SESSION");return s;}
    public static final class Seal {
        public final String issue,frame,prior,session,digest;
        public final Lane lane;
        public final long published,observed,cut,deadline;
        private final byte[] data;
        public Seal(String i,Lane l,String id,String version,long at,long seen,long cut,long end,String session,byte[] body){
            issue=i;lane=l;frame=key(id);prior="seed".equals(version)?version:key(version);
            this.session=session(session);published=at;observed=seen;this.cut=cut;deadline=end;
            data=body.clone();digest=hash(data);
            need(at>0&&at<seen&&seen<cut&&cut<=cutoff(i,l)&&end>=cut&&end<=deadline(i,l),"TIMES");
        }
        public byte[] copy(){return data.clone();}
    }
    public Seal input(String i,Lane l){
        synchronized(owner){
            try(Cursor c=db.rawQuery("SELECT frame,prior,published,observed,cut,deadline,session,digest,body "
                    +"FROM s35_trial_input WHERE game=? AND issue=? AND lane=?",new String[]{G,i,l.name()})){
                if(!c.moveToFirst())return null;
                Seal seal=new Seal(i,l,c.getString(0),c.getString(1),c.getLong(2),c.getLong(3),c.getLong(4),c.getLong(5),
                        c.getString(6),c.getBlob(8));
                need(seal.digest.equals(c.getString(7)),"SEAL_HASH");
                return seal;
            }
        }
    }
    void bind(String game,String i,Lane l,String id,long cut,long now,boolean fresh,Seal s){
        need(db.inTransaction()&&G.equals(game)&&i.equals(s.issue)&&l==s.lane&&id.equals(s.frame)
            &&cut==s.cut&&s.observed<=now,"BIND");
        if(fresh){
            need(s.prior.equals(head()),"CHANGED_PARENT");
            db.execSQL("INSERT INTO s35_trial_input VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                G,i,l.name(),id,s.prior,s.published,s.observed,cut,s.deadline,s.session,s.digest,s.data});
        }
        Seal read=input(i,l);
        need(read!=null&&read.digest.equals(s.digest)&&read.frame.equals(id)&&read.prior.equals(s.prior)
             &&read.published==s.published&&read.session.equals(s.session)&&read.observed==s.observed
             &&read.cut==s.cut&&read.deadline==s.deadline,"INPUT_READBACK");
    }

    public static final class Record {
        public final String issue,reason,digest,temporary,sample;
        public final long returned,elapsed;
        private final byte[] data;
        private Record(Cursor c,Commit ack){
            issue=c.getString(0);reason=c.getString(1);digest=c.getString(2);data=c.getBlob(3);
            temporary=c.getString(4);sample=c.getString(5);elapsed=c.getLong(6);returned=ack.returned;
            need(hash(data).equals(digest),"HASH");
        }
        public byte[] copy(){return data.clone();}
    }
    public Record action(String issue){return record(issue,false);}
    public Record projection(String issue){return record(issue,true);}
    private Record record(String i,boolean inline){
        synchronized(owner){
            try(Cursor c=db.rawQuery((inline?"SELECT issue,reason,digest,body,temporary_hash,sample,elapsed FROM s35_trial_inline":
                    "SELECT issue,diagnosis,digest,body,'','',0 FROM s35_trial_action")+
                    " WHERE game=? AND issue=?",new String[]{G,i})){
                if(!c.moveToFirst())return null;
                Commit ack=owner.readAck(G,i,inline?INLINE:ACTION);
                return ack.durable()?new Record(c,ack):null;
            }
        }
    }
    public boolean attempted(String issue,boolean projection){
        synchronized(owner){
            String table=projection?"s35_trial_inline":"s35_trial_action";
            return value("SELECT 1 FROM "+table+" WHERE game=? AND issue=?",G,issue)!=null;
        }
    }

    public String head(){
        synchronized(owner){
            // Use exactly the append order enforced by s35_trial_learn_guard.
            // Wall time alone can select an older record after a clock rollback.
            String v=value("SELECT version FROM s35_trial_learn WHERE game=? ORDER BY rowid DESC LIMIT 1",G);
            return v==null?"seed":v;
        }
    }
    private void requireParentAt(String parent,long at){
        if("seed".equals(parent))return;
        // Reject a missing/late acknowledgement as well as a child dated
        // before the parent. This must be checked again inside the writer.
        need(value("SELECT 1 FROM s35_trial_learn p JOIN s35_ack a USING(game,issue)"
                +" WHERE p.game=? AND p.version=? AND a.event='TRIAL_LEARN' AND a.status='DURABLE'"
                +" AND p.at<=a.committed AND a.committed<CAST(? AS INTEGER)",G,key(parent),Long.toString(at))!=null,
                "PARENT_TIME");
    }
    public static final class Checkpoint {
        public final String issue,prior,version,revision,assessment,digest;
        public final long published,through;
        public final boolean continuous;
        private final byte[] bytes;
        public final TrialArmsR35.Heads arms;
        private Checkpoint(Cursor c,Commit stamp,SQLiteDatabase db){
            issue=c.getString(0);prior=c.getString(1);version=c.getString(2);revision=c.getString(3);
            assessment=c.getString(4);digest=c.getString(5);through=c.getLong(6);continuous=c.getInt(7)==1;
            bytes=c.getBlob(8);published=stamp.returned;
            need(stamp.durable()&&published>=c.getLong(9)&&hash(bytes).equals(digest),"MODEL_UNCONFIRMED");
            arms=new TrialArmsR35.Heads(db,issue);
        }
        public byte[] copy(){return bytes.clone();}
    }
    public Checkpoint model(String version){
        if("seed".equals(version))return null;
        synchronized(owner){
            try(Cursor c=db.rawQuery("SELECT issue,prior,version,revision,assessment,digest,through,continuous,body,at"
                    +" FROM s35_trial_learn WHERE game=? AND version=?",new String[]{G,key(version)})){
                need(c.moveToFirst(),"MISSING_VERSION");
                requireParentAt(c.getString(1),c.getLong(9));
                return new Checkpoint(c,owner.readAck(G,c.getString(0),LEARN),db);
            }
        }
    }
    public String versionFor(String i){
        synchronized(owner){return value("SELECT version FROM s35_trial_learn WHERE game=? AND issue=?",G,i);}
    }
    public static final class Snapshot {
        public final Checkpoint head;
        public final Record last,projected;
        public final Sample pending;
        public final long ack;
        public final int debts;
        public final List<byte[]> observations;
        private Snapshot(Checkpoint m,Record a,Record b,Sample pending,long ack,int debts,List<byte[]> observations){
            head=m;last=a;projected=b;this.pending=pending;this.ack=ack;this.debts=debts;
            this.observations=Collections.unmodifiableList(observations);
        }
    }
    // One pre-cut transaction. No LIMIT 1 on the debt query. Count also
    // includes earlier actions whose settlement has not arrived yet.
    public Snapshot snapshot(String issue,String previous,long before,boolean nominate){
        synchronized(owner){
            need(due(issue)-due(previous)==60000&&!db.inTransaction(),"SNAPSHOT");
            db.beginTransaction();
            try{
                owner.verifyOwner();owner.writer();
                need(!owner.quarantined(G),"QUARANTINED");
                Checkpoint m=model(head());
                need(m==null||m.published<before&&m.through<due(issue),"STALE_MODEL");
                String last=value("SELECT t.issue FROM s35_trial_action t JOIN s35_ack a USING(game,issue) "
                        +"WHERE t.game=? AND t.issue<? AND a.event='TRIAL_ACTION' AND a.status='DURABLE' "
                        +"ORDER BY t.issue DESC LIMIT 1",G,issue);
                Record a=last==null?null:action(last),b=last==null?null:projection(last);
                need((a==null||a.returned<before)&&(b==null||b.returned<before),"PREVIOUS_TIME");
                int debts=Integer.parseInt(value("SELECT count(*) FROM s35_trial_wait WHERE game=? AND state=0 AND issue<?",G,issue));
                Sample pending=debts==1&&previous.equals(last)?owner.pending(G,previous,before):null;
                long ack=pending==null?0:owner.readAck(G,previous,"RECEIPT").returned;
                List<byte[]> recent=new ArrayList<>();
                if(nominate)try(Cursor c=db.rawQuery("SELECT l.observation FROM s35_trial_learn l "
                        +"JOIN s35_ack a USING(game,issue) WHERE l.game=? AND l.issue<? AND length(l.observation)>0 "
                        +"AND a.event='TRIAL_LEARN' AND a.status='DURABLE' AND a.committed<? "
                        +"ORDER BY l.issue DESC LIMIT 768",new String[]{G,issue,String.valueOf(before)})){
                    while(c.moveToNext())recent.add(c.getBlob(0));
                    Collections.reverse(recent);
                }
                owner.verifyOwner();
                db.setTransactionSuccessful();
                return new Snapshot(m,a,b,pending,ack,debts,recent);
            }finally{db.endTransaction();}
        }
    }
    public boolean needsSelection(){
        synchronized(owner){
            String n=value("SELECT n FROM s35_trial_action JOIN s35_ack USING(game,issue) WHERE game=? "
                    +"AND event='TRIAL_ACTION' AND status='DURABLE' ORDER BY issue DESC LIMIT 1",G);
            return n!=null&&Integer.parseInt(n)%192==0&&Integer.parseInt(n)>0;
        }
    }
    public Commit finish(Seal s,long at,boolean early,int n,String reason,byte[] proof){
        synchronized(owner){
            String digest=hash(proof);String i=s.issue;
            need(at<=s.deadline&&at>=s.observed&&n>=0,"DEADLINE");
            return owner.emit(G,i,ACTION,at,s.deadline,()->{
                var original=input(i,s.lane);
                need(original!=null&&original.digest.equals(s.digest)&&s.prior.equals(head())&&
                        owner.readAck(G,i,"END_"+s.lane).durable()&&owner.selectedLane(G,i)==s.lane,"UNSELECTED");
                need(!attempted(i,false),"SECOND_ACTION");
                db.execSQL("INSERT INTO s35_trial_action VALUES(?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                        G,i,s.lane.name(),s.frame,at,early?1:0,n,s.prior,reason,digest,proof});
                return true;
            });
        }
    }
    public Commit project(Seal s,long at,String reason,long elapsed,String sample,String temporary,byte[] proof){
        synchronized(owner){
            String digest=hash(proof);String i=s.issue;
            need(at>=s.cut&&at<=s.deadline&&s.lane==Lane.EARLY&&elapsed>=0,"PROJECTION_TIME");
            if("TEMPORARY_ONLY".equals(reason)){key(sample);key(temporary);}else need(temporary.isEmpty(),"TEMPORARY");
            return owner.emit(G,i,INLINE,at,s.deadline,()->{
                need(action(i)!=null&&s.prior.equals(head())&&input(i,s.lane).digest.equals(s.digest)&&!attempted(i,true),"INLINE_CAS");
                db.execSQL("INSERT INTO s35_trial_inline VALUES(?,?,?,?,?,?,?,?,?)",new Object[]{
                        G,i,at,reason,elapsed,sample,temporary,digest,proof});
                return true;
            });
        }
    }

    private static final String UNACKNOWLEDGED="SELECT issue FROM s35_trial_wait WHERE game=? AND state=1 ORDER BY issue LIMIT 1";
    public String next(long before){
        synchronized(owner){
            String interrupted=value(UNACKNOWLEDGED,G);
            if(interrupted!=null)return interrupted;
            // Drive from the indexed unfinished subset. Unavailable or
            // unconfirmed actions remain debt and cannot earn a feedback step.
            return value("SELECT w.issue FROM s35_trial_wait w CROSS JOIN s35_learn l USING(game,issue) "
                    +"CROSS JOIN s35_ack a USING(game,issue) CROSS JOIN s35_trial_selected t USING(game,issue) "
                    +"WHERE w.game=? AND w.state=0 AND a.event='LEARN' AND a.status='DURABLE' "
                    +"AND a.committed<? ORDER BY l.at,l.rowid LIMIT 1",G,String.valueOf(before));
        }
    }
    public String parentOf(String issue){
        synchronized(owner){return value("SELECT prior FROM s35_trial_learn WHERE game=? AND issue=?",G,issue);}
    }
    public List<String> learnedThrough(String issue){
        synchronized(owner){
            List<String> out=new ArrayList<>();
            try(Cursor c=db.rawQuery("SELECT l.issue FROM s35_trial_learn l JOIN s35_ack a USING(game,issue) "
                    +"WHERE l.game=? AND l.issue<=? AND a.event='TRIAL_LEARN' AND a.status='DURABLE' ORDER BY l.issue",
                    new String[]{G,issue})){
                while(c.moveToNext())out.add(c.getString(0));
            }
            return out;
        }
    }
    public Commit publish(Sample s,long at,String prior,String version,long through,boolean continuous,
                          String assessment,byte[] checkpoint,byte[] observation,TrialArmsR35 arms){
        String i=s.issue;
        String digest=hash(checkpoint);key(assessment);key(version);
        need(G.equals(s.game)&&through>=due(i)&&s.received<at&&observation!=null&&observation.length<=1024,"PUBLICATION");
        synchronized(owner){
            Commit result=owner.emit(G,i,LEARN,at,Long.MAX_VALUE,()->{
                Sample current=owner.recorded(G,i);
                need(current!=null&&s.revision.equals(current.revision)&&s.drawHash.equals(current.drawHash)
                    &&s.result.equals(current.result)&&s.frameId.equals(current.frameId)&&s.lane==current.lane
                    &&s.firstVisible==current.firstVisible&&s.settled==current.settled&&s.received==current.received
                    &&s.completed==current.completed&&s.action.equals(current.action)
                    &&owner.readAck(G,i,"RECEIPT").durable()&&owner.readAck(G,i,"LEARN").durable()
                    &&owner.readAck(G,i,"LEARN").returned<=at&&action(i)!=null,"RECEIPT");
                if(versionFor(i)!=null){
                    try(Cursor c=db.rawQuery("SELECT prior,version,revision,through,continuous,assessment,digest,body,observation,at "
                            +"FROM s35_trial_learn WHERE game=? AND issue=?",new String[]{G,i})){
                        need(c.moveToFirst()&&prior.equals(c.getString(0))&&version.equals(c.getString(1))
                            &&s.revision.equals(c.getString(2))&&through==c.getLong(3)&&c.getInt(4)==(continuous?1:0)
                            &&assessment.equals(c.getString(5))&&TrialArmsR35.sameCheckpoint(c.getBlob(7),c.getString(6),checkpoint)
                            &&Arrays.equals(observation,c.getBlob(8))&&at>=c.getLong(9),"REPLAY_MISMATCH");
                        requireParentAt(prior,c.getLong(9));
                    }
                    arms.write(db,i,false);
                    return false;
                }
                need(prior.equals(head())&&value(UNACKNOWLEDGED,G)==null&&i.equals(next(at+1)),"UPDATE_CAS");
                requireParentAt(prior,at);
                db.execSQL("INSERT INTO s35_trial_learn VALUES(?,?,?,?,?,?,?,?,?,?,?,?)",new Object[]{
                    G,i,at,prior,version,s.revision,through,continuous?1:0,assessment,digest,checkpoint,observation});
                arms.write(db,i,true);
                return true;
            });
            if(result.inserted||result.returned>=0)return result;
            // An interrupted write gets a conservative availability bound
            // only after independently recomputing all bytes above.
            db.beginTransaction();
            try{
                owner.verifyOwner();owner.writer();
                need(i.equals(value(UNACKNOWLEDGED,G))&&version.equals(head())&&!owner.quarantined(G),"REOPEN");
                db.execSQL("INSERT INTO s35_ack VALUES(?,?,?,?,0,'DURABLE')",new Object[]{G,i,LEARN,at});
                db.execSQL("INSERT INTO s35_reopened VALUES(?,?,?,?,?)",new Object[]{G,i,LEARN,at,assessment});
                owner.verifyOwner();db.setTransactionSuccessful();
            }finally{db.endTransaction();}
            return owner.readAck(G,i,LEARN);
        }
    }
}
