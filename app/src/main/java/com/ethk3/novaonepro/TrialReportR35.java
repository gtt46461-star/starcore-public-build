package com.ethk3.novaonepro;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.FrozenRouteLedger.Arm;
import com.ethk3.novaonepro.research.slowstage.StageClock;
import com.ethk3.novaonepro.strategyv2.StatsR27;
import java.io.*;
import java.util.*;
import org.json.*;
import static com.ethk3.novaonepro.TrialStateR35.*;

/** Read the small decision wires, never refit a model while exporting. Only
 * recomputed labels matching all eight immutable arm records earn paired credit. */
final class TrialReportR35 {
    private TrialReportR35(){}
    private static final String G=StageClock.PROTOCOL;
    private static int hit(int ticket,int[] labels){
        return ticket<0?-1:ResearchSurfaceR35.hit(ticket,labels)?1:0;
    }
    private static final class Proof {
        final String id,model,reason,signal;
        final int natural,slow,naive,primary,selected,rescue,parent;
        final boolean available,alarm,pulse;
        final double risk;
        Proof(byte[] bytes,Arm arm,GenePoolR35 genes,long due,long cut,boolean early)throws IOException{
            id=StatsR27.sha256(bytes);
            try(var in=new DataInputStream(new ByteArrayInputStream(bytes))){
                need(arm.name().equals(in.readUTF()),"REPORT_ARM");
                model=in.readUTF();in.readUTF();in.readUTF();
                need((arm==Arm.evolve?genes.digest():"").equals(in.readUTF())
                        &&in.readLong()==due&&in.readLong()==cut&&in.readBoolean()==early,"REPORT_CLOCK");
                available=in.readBoolean();alarm=in.readBoolean();pulse=in.readBoolean();
                in.readLong();in.readLong();
                natural=in.readShort();slow=in.readShort();int on=in.readShort(),off=in.readShort();
                naive=in.readShort();rescue=in.readShort();primary=in.readShort();selected=in.readShort();
                risk=in.readDouble();
                need(Double.isFinite(risk)&&risk>=0&&(available||risk==0)
                        &&alarm==(available&&risk>=StructuralAlarmR35.THRESHOLD)
                        &&pulse==((early||arm.pulse)&&alarm&&on!=off),"REPORT_RISK");
                for(int j=0;j<9;j++)need(Double.isFinite(in.readDouble()),"REPORT_NUMBER");
                double gene=in.readDouble();
                signal=in.readUTF();reason=in.readUTF();
                for(int i=0;i<16;i++)need(Double.isFinite(in.readDouble()),"REPORT_CONTRAST");
                double[] terms=new double[48];
                for(int j=0;j<terms.length;j++){
                    terms[j]=in.readDouble();need(Double.isFinite(terms[j]),"REPORT_TERM");
                }
                need(in.read()==-1&&Double.compare(gene,arm==Arm.evolve?genes.value(terms):0)==0,"REPORT_GENE");
                boolean switchable="SLOW".equals(reason)||"GENE_NATURAL".equals(reason);
                need((!switchable||primary==slow)&&selected==(switchable&&gene<0?natural:primary),"REPORT_CHOICE");
                // Replay the same fixed selector and same model input. Only
                // the last generation's formula is removed. No extra fitting.
                parent=arm==Arm.evolve&&genes.generations()>0
                        ?(switchable&&genes.precedingValue(terms)<0?natural:primary):-1;
            }
        }
    }
    private static final class SetOfArms {
        final String binding;
        final Prior after;
        final Map<Arm,Proof> proofs=new EnumMap<>(Arm.class);
        SetOfArms(DataInputStream in,long due,long cut,boolean early)throws IOException{
            need("decisions".equals(in.readUTF()),"REPORT_BODY");binding=in.readUTF();
            after=Prior.decode(in);
            for(Arm a:ARMS)proofs.put(a,new Proof(blob(in),a,after.genes,due,cut,early));
        }
    }
    private static byte[] bytes(Cursor c,int i){
        need(!c.isNull(i),"REPORT_BOUND");
        byte[] b=c.getBlob(i);
        need(b.length>0&&b.length<=524288&&StatsR27.sha256(b).equals(c.getString(i+1)),"REPORT_HASH");
        return b;
    }
    static void inspect(SQLiteDatabase db,JSONObject row,int[] truth)throws Exception{
        String issue=row.getString("issue");
        String[] key={G,issue};
        long due=row.getLong("due");boolean early=row.getBoolean("early");
        SetOfArms set;
        final long cut;
        try(Cursor c=db.rawQuery("SELECT t.frame,t.n,t.early,t.committed,f.cut,f.digest,f.deadline,"+
                "CASE WHEN length(t.body)<=524288 THEN t.body END,t.digest,t.diagnosis,t.lane,"+
                "CASE WHEN length(f.body)<=524288 THEN f.body END FROM s35_trial_selected t "+
                "JOIN s35_trial_input f USING(game,issue,lane) WHERE t.game=? AND t.issue=?",key)){
            if(!c.moveToFirst()){row.put("study","NO_DURABLE_ACTION");return;}
            cut=c.getLong(4);long at=c.getLong(3);
            need(row.getString("frame").equals(c.getString(0))&&early==(c.getInt(2)==1)
                    &&row.getString("lane").equals(c.getString(10))&&at<=c.getLong(6)
                    &&cut<=StageClock.cutoff(issue,StageClock.Lane.valueOf(c.getString(10)))
                    &&!c.isNull(11)&&StatsR27.sha256(c.getBlob(11)).equals(c.getString(5)),"REPORT_FRAME");
            set=read(unpack(bytes(c,7)),in->new SetOfArms(in,due,cut,early));
            need(set.after.n==c.getInt(1)&&set.binding.equals(c.getString(5)),"REPORT_BINDING");
            row.put("decisionDigest",c.getString(8)).put("trialReturned",at)
                    .put("projectionEligibility",RuntimeScenarioRecorderR341.redact(c.getString(9)));
        }
        var evolve=set.proofs.get(Arm.evolve);
        int depth=set.after.genes.generations();
        // Edge one is the four fixed starting forms nominated with zero labels.
        // A generation number is an evaluation period, never a promotion.
        String kind=depth<=1?"INITIAL":set.after.genes.support<GenePoolR35.MIN?"UNDERPOWERED":
                set.after.genes.parent()==0?"RETAINED":"ALTERNATE";
        row.put("generation",Math.max(0,depth-1)).put("lineageDepth",depth)
                .put("support",set.after.genes.support).put("selection",kind)
                .put("sealedAt",set.after.genes.asOf).put("tree",set.after.genes.digest())
                .put("priorEarlyCount",set.after.n-(early?1:0)).put("evolveDecision",evolve.id)
                .put("riskState",evolve.available?"OBSERVED":"INSUFFICIENT_HISTORY")
                .put("decisionReason",evolve.reason).put("direction",evolve.signal);
        if(evolve.available)row.put("risk",evolve.risk).put("alarm",evolve.alarm).put("pulse",evolve.pulse);
        if(truth==null){row.put("study","NO_MATCHED_LABEL");return;}
        try(Cursor c=db.rawQuery("SELECT t.reason,CASE WHEN length(t.body)<=524288 THEN t.body END,t.digest,"+
                "a.status,t.elapsed FROM s35_trial_inline t LEFT JOIN s35_ack a ON t.game=a.game AND t.issue=a.issue "+
                "AND a.event='TRIAL_INLINE' WHERE t.game=? AND t.issue=?",key)){
            if(c.moveToFirst()){
                String why=c.getString(0);
                if(!"DURABLE".equals(c.getString(3)))row.put("inlineState","UNCONFIRMED");
                else{
                    row.put("inlineState",RuntimeScenarioRecorderR341.redact(why)).put("inlineElapsed",c.getLong(4));
                    if("TEMPORARY_ONLY".equals(why)){
                        Proof temp=read(bytes(c,1),in->{
                            need("projection".equals(in.readUTF())&&set.binding.equals(in.readUTF()),"REPORT_INLINE");
                            in.readLong();
                            return new Proof(blob(in),Arm.inline,set.after.genes,due,cut,early);
                        });
                        set.proofs.put(Arm.inline,temp);
                    }
                }
            }
        }
        Map<Arm,JSONObject> rows=new EnumMap<>(Arm.class);
        try(Cursor c=db.rawQuery("SELECT arm,decision,applied_model,selected,hit,reason,naive,naive_hit,"+
                "natural_ticket,natural_hit,slow_ticket,slow_hit,primary_ticket,primary_hit,rescue,rescue_hit,"+
                "frame,revision,version,prior,early,available,real_allowed FROM s35_trial_arm_settled "+
                "WHERE game=? AND issue=? ORDER BY arm LIMIT 9",key)){
            while(c.moveToNext()){
                Arm arm=Arm.valueOf(c.getString(0));
                Proof p=set.proofs.get(arm);
                need(!rows.containsKey(arm)&&p.id.equals(c.getString(1))&&p.model.equals(c.getString(2))
                        &&p.reason.equals(c.getString(5))&&row.getString("frame").equals(c.getString(16))
                        &&row.getString("revision").equals(c.getString(17))&&early==(c.getInt(20)==1)
                        &&c.getInt(22)==0,"REPORT_PATH");
                int[] fields={3,6,8,10,12,14},tickets={p.selected,p.naive,p.natural,p.slow,p.primary,p.rescue};
                for(int i=0;i<fields.length;i++){
                    int j=fields[i];need(c.getInt(j)==tickets[i]&&c.getInt(j+1)==hit(tickets[i],truth),"REPORT_LABEL");
                }
                rows.put(arm,new JSONObject().put("arm",arm.name()).put("decision",p.id)
                        .put("version",c.getString(18)).put("prior",c.getString(19)).put("selected",p.selected)
                        .put("hit",c.getInt(4)).put("returned",c.getLong(21)));
            }
        }
        if(rows.isEmpty()){row.put("study","NO_CONFIRMED_ARM_SET");return;}
        need(rows.size()==ARMS.length,"REPORT_ALL_ARMS");
        row.put("arms",new JSONArray(rows.values())).put("study","RECHECKED")
                .put("naiveHit",hit(evolve.naive,truth)).put("originalHit",hit(evolve.primary,truth))
                .put("childHit",hit(evolve.selected,truth)).put("frozenHit",hit(set.proofs.get(Arm.frozen).selected,truth));
        if(depth>1)row.put("parentHit",hit(evolve.parent,truth));
    }
}
