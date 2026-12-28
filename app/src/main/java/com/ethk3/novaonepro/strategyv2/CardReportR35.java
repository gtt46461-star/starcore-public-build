package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import com.ethk3.novaonepro.CardLedgerR35;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.CardRowsR35.require;
import static com.ethk3.novaonepro.strategyv2.CardFactoryR35.Plan;
import static com.ethk3.novaonepro.strategyv2.CardFieldR35.LAWS;
import static com.ethk3.novaonepro.strategyv2.CardEvidenceR35.*;
import static com.ethk3.novaonepro.strategyv2.CardWindowR35.*;

/** One immutable development calendar, including every rejected slot.
 * Recount the original votes and removal outcomes. No fresh inference,
 * cohort selection or permission is derived from this report. */
final class CardReportR35 {
    static final String KEY="cardDevelopmentR35";
    private CardReportR35(){}
    private static final class Pair {
        int runs,better,win,loss,miss,both,unmatched;
        final int[] net=new int[BLOCKS];
        boolean accept(Tape child,Tape reference){
            runs++;
            boolean strict=child.dominates(reference);
            if(strict)better++;
            int[][] cells=child.paired(reference);
            for(int j=0;j<BLOCKS;j++){
                int[] c=cells[j];
                win+=c[0];loss+=c[1];miss+=c[2];both+=c[3];unmatched+=c[4];
                net[j]+=child.net(j)-reference.net(j);
            }
            return strict;
        }
        Object result(){
            var m=new LinkedHashMap<String,Object>();
            require(win+loss+miss+both+unmatched==runs*VALIDATE);
            m.put("compared",runs);m.put("strictGains",better);
            m.put("rescues",win);m.put("regressions",loss);
            m.put("commonMisses",miss);m.put("commonHits",both);
            m.put("notBothActive",unmatched);m.put("netTenthsByBlock",net);
            return m;
        }
    }
    private static final class Arm {
        final Map<String,Pair> controls=new LinkedHashMap<>();
        final Map<String,Integer> reasons=new TreeMap<>(),laws=new TreeMap<>();
        final int[] net=new int[BLOCKS],earned=new int[LAWS.length],draws=new int[LAWS.length];
        int count,acts,hits,worst,strict;
        double squared;
        boolean compare(String name,Tape child,DataInputStream in)throws IOException{
            return controls.computeIfAbsent(name,k->new Pair()).accept(child,tape(in));
        }
        void accept(Object[] row,int index)throws IOException{
            require(LAWS[index].name().equals(row[5])&&LAWS[index].kernel.equals(row[6]));
            draws[index]++;
            String status=(String)row[11];
            Integer prior=reasons.get(status);reasons.put(status,prior==null?1:prior+1);
            String law=(String)row[5];
            prior=laws.get(law);laws.put(law,prior==null?1:prior+1);
            int n=((List<?>)JsonR27.parse((String)row[9])).size();
            require(n>=0&&n<=2&&row[8].equals(n==2?"FUSE":n==1?"MUTATE":"SEED"));
            try(var in=new DataInputStream(new ByteArrayInputStream((byte[])row[18]))){
                require(in.readInt()==CardPacketR35.MAGIC);
                CardTreeR35.Node.valueOf(in.readUTF());
                require(in.readLong()>0&&in.readUTF().length()==64);
                coefficients(in,n);Actions.read(in);CardPacketR35.proposals(in);
                for(int i=0;i<n;i++){
                    require(in.readUTF().length()==64&&in.readUTF().length()==64);
                    coefficients(in,n-1);CardPacketR35.proposals(in);
                }
                Tape child=tape(in);
                int used=0;
                for(int j=0;j<BLOCKS;j++){
                    net[j]+=child.net(j);used+=child.acts[j];squared+=child.squared[j];
                }
                require(child.total==(int)row[14]&&used==(int)row[13]&&child.maxMiss==(int)row[15]);
                count++;acts+=used;hits+=child.total;worst=Math.max(worst,child.maxMiss);
                Tape naive=tape(in);
                CardPacketR35.checkNaive(naive);
                boolean gain=controls.computeIfAbsent("NAIVE",k->new Pair()).accept(child,naive);
                if(gain&&"DISTINCT_TRAIN_EFFECT".equals(status))earned[index]++;
                gain&=compare("FROZEN_FIELD",child,in);
                for(int i=0;i<n;i++){
                    gain&=compare("PARENT_"+i,child,in);gain&=compare("DROP_"+i,child,in);
                }
                if(n==2)gain&=compare("EQUAL_PARENTS",child,in);
                require(in.read()==-1&&(gain?1:0)==(int)row[16]);
                if(gain)strict++;
            }
        }
        Map<String,Object> result(Object aggregate){
            require(JsonR27.write(net).equals(JsonR27.write(aggregate)));
            var m=new LinkedHashMap<String,Object>();
            m.put("trials",count);m.put("opportunities",count*VALIDATE);
            m.put("acts",acts);m.put("hits",hits);m.put("worstWithinTrialStreak",worst);
            m.put("brier",acts==0?null:squared/acts);m.put("netTenthsByBlock",net);
            m.put("allControlsImproved",strict);m.put("status",reasons);m.put("mechanisms",laws);
            var pairs=new LinkedHashMap<String,Object>();
            for(var p:controls.entrySet())pairs.put(p.getKey(),p.getValue().result());
            m.put("controls",pairs);
            return m;
        }
    }
    private static void coefficients(DataInputStream in,int n)throws IOException{
        int k=4+2*n+(n==2?1:0);
        require(in.readInt()==8*k);
        for(int i=0;i<k;i++)require(Math.abs(in.readDouble())<=4);
    }
    private static Tape tape(DataInputStream in)throws IOException{
        var t=new Tape();
        for(int i=0;i<VALIDATE;i++){
            int code=in.readUnsignedShort(),label=in.readByte();
            t.record(i,code,in.readDouble(),label);
        }
        return t;
    }
    private static Map<String,Object> state(String value,String reason){
        var m=new LinkedHashMap<String,Object>();
        m.put("state",value);m.put("reason",reason);
        m.put("formal",false);m.put("scope","LAST_SEALED_TRAIN_CALENDAR_ONLY");
        return m;
    }
    private static void same(Object expected,Object actual){
        require(JsonR27.write(expected).equals(JsonR27.write(actual)));
    }
    private static Plan previous(SQLiteDatabase db,Object[] head,CancellationSignal cancel){
        if((long)head[3]==1L)return new Plan();
        // Only consult the immediately preceding allocation in this sealed
        // series. No model construction or fitting is needed to read quotas.
        try(Cursor c=db.rawQuery("SELECT series,round,write_plan,details,last FROM "+CardLedgerR35.EPOCH
                +" WHERE receipt=?",new String[]{(String)head[1]},cancel)){
            require(c.moveToFirst()&&head[2].equals(c.getString(0))&&c.getLong(1)==(long)head[3]-1
                    &&head[12].equals(c.getString(2))&&c.getLong(4)<(long)head[9]);
            var prior=(Map<?,?>)JsonR27.parse(c.getString(3));
            int[] weights=Plan.neutral();
            var raw=(List<?>)prior.get("next");
            require(raw.size()==weights.length);
            for(int i=0;i<weights.length;i++)weights[i]=Math.toIntExact(((Number)raw.get(i)).longValue());
            same(weights,raw);
            int strikes=Math.toIntExact(((Number)prior.get("strikes")).longValue());
            same(strikes,prior.get("strikes"));
            return new Plan(weights,strikes);
        }
    }
    private static void checkAllocation(Object[] head,Map<?,?> info,Plan prior,Arm a,Arm b,boolean absent,int changed){
        same(a.draws,info.get("adaptive"));same(b.draws,info.get("fixed"));same(a.earned,info.get("earned"));
        same(a.net,info.get("pairedAdaptive"));same(b.net,info.get("pairedFixed"));
        require(changed==(long)head[17]);
        Plan next=absent?new Plan():CardFactoryR35.allocate(prior,a.earned,a.draws,a.net,b.net);
        String outcome=absent?"QUARANTINE_GAP_OR_LATE":CardFactoryR35.reason(prior,next,a.net,b.net);
        same(next.weight,info.get("next"));same(next.strikes,info.get("strikes"));
        require(next.key.equals(head[13])&&outcome.equals(head[15])
                &&Objects.equals(CardFactoryR35.route(outcome,a.earned),info.get("route")));
    }
    static Map<String,Object> capture(SQLiteDatabase db,boolean fixed,CancellationSignal cancel){
        if(cancel!=null)cancel.throwIfCanceled();
        if(!fixed)return state("UNKNOWN","FIXED_SNAPSHOT_REQUIRED");
        try{
            if(!SchemaR27.tableExists(db,CardLedgerR35.EPOCH))return state("UNKNOWN","NO_STUDY_SCHEMA");
            CardLedgerR35.verify(db);
            Object[] head;
            try(Cursor c=db.rawQuery("SELECT * FROM "+CardLedgerR35.EPOCH+" ORDER BY last DESC LIMIT 1",null,cancel)){
                if(!c.moveToFirst())return state("PENDING","NO_PRIOR_TRAIN_CALENDAR");
                head=CardPublicationR35.read(c);
            }
            int slots=Math.toIntExact((long)head[16]);
            require(slots>=4&&slots<=CardFactoryR35.MAX&&slots%4==0);
            Map<?,?> info=(Map<?,?>)JsonR27.parse((String)head[18]);
            Plan baseline=new Plan(),prior=previous(db,head,cancel);
            same(prior.weight,info.get("read"));
            int round=Math.toIntExact((long)head[3]),changed=0;
            long seed=CardFactoryR35.seed((String)head[6],(long)head[9],round);
            same(seed,info.get("seed"));
            String episode=CardFactoryR35.episode((String)head[4],(String)head[6],round,slots,
                    (long)head[9],prior.key,(String)head[1]);
            require(prior.key.equals(head[12])&&episode.equals(head[11]));
            String expected=(String)head[0];
            List<String> keys=new ArrayList<>();
            var feedback=new Arm();var fixedArm=new Arm();
            for(;;){
                if(cancel!=null)cancel.throwIfCanceled();
                var page=CardPublicationR35.page(db,expected,keys.size(),cancel);
                for(Object[] row:page){
                    int index=keys.size();boolean adaptive=index<slots;
                    require(index<slots*2&&row[3].equals(adaptive?"FEEDBACK":"FIXED"));
                    if(index==0)require(row[4].equals(head[14]));
                    int slot=index%slots;
                    Plan plan=adaptive?prior:baseline;
                    int law=plan.draw(slot,seed,slots);
                    require(CardFactoryR35.trial(episode,!adaptive,plan,slot).equals(row[0]));
                    if(adaptive&&law!=baseline.draw(slot,seed,slots))changed++;
                    (adaptive?feedback:fixedArm).accept(row,law);
                    keys.add((String)row[17]);
                }
                if(page.size()<8)break;
            }
            boolean absent=((byte[])head[19]).length==0;
            require(keys.size()==(absent?0:slots*2)&&expected.equals(CardPublicationR35.seal(head,keys)));
            checkAllocation(head,info,prior,feedback,fixedArm,absent,changed);
            require("TRAIN_ONLY".equals(info.get("scope"))&&Boolean.FALSE.equals(info.get("formal")));
            var m=state(absent?"QUARANTINED":"RECORDED_TRAIN_ONLY",(String)head[15]);
            m.put("receipt",expected);m.put("prior",head[1]);m.put("round",head[3]);m.put("source",head[4]);
            m.put("dataset",head[5]);m.put("prefix",head[7]);m.put("first",head[9]);m.put("through",head[10]);
            m.put("readPlan",head[12]);m.put("nextPlan",head[13]);m.put("firstUse",head[14]);
            m.put("changedSlots",head[17]);m.put("allocation",info);
            if(!absent){
                var arms=new LinkedHashMap<String,Object>();
                arms.put("FEEDBACK",feedback.result(info.get("pairedAdaptive")));
                arms.put("FIXED",fixedArm.result(info.get("pairedFixed")));
                m.put("arms",arms);
            }
            if(cancel!=null)cancel.throwIfCanceled();
            return m;
        }catch(android.os.OperationCanceledException|java.util.concurrent.CancellationException e){throw e;}
        catch(RuntimeException|IOException e){
            if(cancel!=null)cancel.throwIfCanceled();
            Error fatal=FailureDispositionR31.processFatalCause(e);
            if(fatal!=null)throw fatal;
            return state("SOURCE_CHANGED","STUDY_UNAVAILABLE_"+e.getClass().getSimpleName());
        }
    }
}
