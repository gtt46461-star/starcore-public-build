package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.FrozenRouteLedger.Arm;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.util.*;
import static com.ethk3.novaonepro.TrialStateR35.*;

/** Each treatment has its own model, cursor and predraw choice. The enclosing
 * publication is atomic, so an incomplete set never enters a comparison. */
public final class TrialArmsR35 {
    private static final String COLS="game,issue,arm,prior,version,seen,expert_steps,slow_steps,early_steps,"
            +"decision,applied_model,result_model,selected,hit,reason,naive,naive_hit,natural_ticket,natural_hit,"
            +"slow_ticket,slow_hit,primary_ticket,primary_hit,rescue,rescue_hit,through";
    private static final String INSERT="INSERT INTO s35_trial_arm("+COLS+") VALUES("
            +String.join(",",Collections.nCopies(26,"?"))+")";
    private static final String GAME=StageClock.PROTOCOL;
    private final Map<Arm,Object[]> rows=new EnumMap<>(Arm.class);
    private final String issue;
    private static int hit(int ticket,int[] y){return ticket<0?-1:ResearchSurfaceR35.hit(ticket,y)?1:0;}
    private static String version(Arm a,long seen,String model){
        return StatsR27.sha256(SCOPE+"|arm|"+a.name()+"|"+seen+"|"+model);
    }
    TrialArmsR35(String issue,TrialStateR35.Models before,TrialStateR35.Models after,Decisions past,int[] y){
        this.issue=issue;
        need(past.input.due==StageClock.due(issue)&&after.count==before.count+1,"ARM_INPUT");
        for(Arm arm:ARMS){
            var a=before.get(arm);var b=after.get(arm);var d=past.get(arm);
            boolean early=past.input.early&&arm!=Arm.frozen;
            need(a.arm==arm&&b.arm==arm&&d.arm==arm&&d.input==past.input,"ARM_OWNER");
            need(b.through>=a.through&&b.slow.count-a.slow.count==(early||arm.slow?1:0)
                    &&b.bank.count-a.bank.count==(early||arm.expert?1:0)
                    &&b.dynamics.labels-a.dynamics.labels==(early?1:0),"ARM_STEPS");
            String parent=StatsR27.sha256(a.encode()),result=StatsR27.sha256(b.encode());
            if(!early&&!arm.slow)need(parent.equals(result),"ARM_FROZEN");
            rows.put(arm,new Object[]{GAME,issue,arm.name(),version(arm,before.count,parent),
                    version(arm,after.count,result),after.count,b.bank.count,b.slow.count,b.dynamics.labels,
                    d.id,d.modelHash,result,d.selected,hit(d.selected,y),d.why,d.input.naive,hit(d.input.naive,y),
                    d.natural,hit(d.natural,y),d.slow,hit(d.slow,y),d.primary,hit(d.primary,y),d.rescue,hit(d.rescue,y),b.through});
        }
    }
    /** A zlib revision may change the container bytes. The original wire
     * digest and every uncompressed weight must both remain exact. */
    public static boolean sameCheckpoint(byte[] wire,String storedDigest,byte[] recomputed){
        if(wire==null||wire.length==0||wire.length>1048576||!StatsR27.sha256(wire).equals(storedDigest))return false;
        return Arrays.equals(wire,recomputed)||Arrays.equals(unpack(wire),unpack(recomputed));
    }
    public void write(SQLiteDatabase db,String i,boolean fresh){
        need(issue.equals(i)&&db.inTransaction(),"ARM_TRANSACTION");
        try(Cursor c=db.rawQuery("SELECT legacy,state FROM s35_trial_wait WHERE game=? AND issue=?",new String[]{GAME,i})){
            need(c.moveToFirst(),"ARM_QUEUE");
            if(!fresh&&c.getInt(0)==1)return;
            need(c.getInt(0)==0&&(!fresh||c.getInt(1)==1),"ARM_QUEUE_STATE");
        }
        if(fresh)for(Object[] row:rows.values())db.execSQL(INSERT,row);
        EnumSet<Arm> found=EnumSet.noneOf(Arm.class);
        try(Cursor c=db.rawQuery("SELECT "+COLS+" FROM s35_trial_arm WHERE game=? AND issue=?",new String[]{GAME,i})){
            while(c.moveToNext()){
                Arm arm=Arm.valueOf(c.getString(2));need(found.add(arm),"ARM_REPEATED");
                Object[] match=rows.get(arm);
                for(int k=0;k<match.length;k++)need(match[k].toString().equals(c.getString(k)),"ARM_READBACK");
            }
        }
        need(found.size()==ARMS.length,"ARM_MISSING");
    }
    public static final class Heads {
        private final boolean legacy;
        private final Map<Arm,String> versions=new EnumMap<>(Arm.class);
        public Heads(SQLiteDatabase db,String issue){
            boolean old=false;
            try(Cursor c=db.rawQuery("SELECT w.legacy,w.state,r.arm,r.version,r.result_model,r.seen FROM s35_trial_wait w "
                    +"LEFT JOIN s35_trial_arm r USING(game,issue) WHERE w.game=? AND w.issue=?",new String[]{GAME,issue})){
                need(c.moveToFirst(),"ARM_NO_QUEUE");
                old=c.getInt(0)!=0;
                need(c.getInt(1)==2,"ARM_WAIT_RETURN");
                if(old)need(c.isNull(2),"ARM_LEGACY");
                else do{
                    need(!c.isNull(2),"ARM_NO_RECEIPT");
                    Arm a=Arm.valueOf(c.getString(2));String saved=c.getString(3);
                    need(saved.equals(version(a,c.getLong(5),c.getString(4)))&&versions.put(a,saved)==null,"ARM_VERSION");
                }while(c.moveToNext());
            }
            legacy=old;
            need(old||versions.size()==ARMS.length,"ARM_COUNT");
        }
        void check(TrialStateR35.Models next){
            if(legacy)return;
            for(Arm a:ARMS)need(versions.get(a).equals(version(a,next.count,StatsR27.sha256(next.get(a).encode()))),"ARM_HEAD");
        }
    }
}
