package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.AtomReplayR27;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.*;
import java.util.*;
import java.util.zip.*;
import static com.ethk3.novaonepro.strategyv2.AtomReliabilityR24.*;

/** The original vector, not a later reconstruction, supplies the eventual online update.
 * Input availability, model availability, freeze and settlement use different clocks.
 * Calibration is prequential research only. It confers no permission to act. */
public final class AtomPredrawR24 {
    private static final int FORMAT=0x24060001;
    private static final int WIDTH=182;
    static final String LIVE="FIRST_FREEZE",REBUILD="REBUILT_FOR_TRAINING_ONLY";
    private AtomPredrawR24(){}

    public static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS r24_atom_predraw(namespace TEXT NOT NULL,target TEXT NOT NULL,"
            +"ordinal INTEGER NOT NULL,window_id TEXT NOT NULL,kind TEXT NOT NULL,model TEXT NOT NULL,"
            +"through_ordinal INTEGER NOT NULL,model_at INTEGER NOT NULL,revision INTEGER NOT NULL,schema_revision INTEGER NOT NULL,"
            +"cutoff INTEGER NOT NULL,latest_known INTEGER NOT NULL,frozen_at INTEGER NOT NULL,deadline INTEGER NOT NULL,"
            +"history TEXT NOT NULL,clock TEXT NOT NULL,manifest TEXT NOT NULL,depth INTEGER NOT NULL,"
            +"chosen_position INTEGER NOT NULL,inputs BLOB NOT NULL,receipt TEXT NOT NULL,"
            +"PRIMARY KEY(namespace,target),UNIQUE(namespace,ordinal))");
        db.execSQL("CREATE TABLE IF NOT EXISTS r24_atom_feedback(namespace TEXT NOT NULL,target TEXT NOT NULL,"
            +"position INTEGER NOT NULL,window_id TEXT NOT NULL,role TEXT NOT NULL,receipt TEXT NOT NULL,settlement TEXT NOT NULL,"
            +"observed INTEGER NOT NULL,p_hit REAL NOT NULL,frequency_mask INTEGER NOT NULL,frequency_hit INTEGER NOT NULL,"
            +"ranked_mass REAL NOT NULL,ranked_mask INTEGER NOT NULL,ranked_hit INTEGER NOT NULL,selected INTEGER NOT NULL,"
            +"class_logloss REAL NOT NULL,class_brier REAL NOT NULL,calibrated REAL,calibration_n INTEGER NOT NULL,"
            +"source_revision INTEGER NOT NULL,settled_at INTEGER NOT NULL,recorded_at INTEGER NOT NULL,"
            +"PRIMARY KEY(namespace,target,position))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_atom_calibration ON r24_atom_feedback(namespace,window_id,role,selected,recorded_at)");
        for(String table:new String[]{"r24_atom_predraw","r24_atom_feedback"}){
            for(String command:new String[]{"UPDATE","DELETE"})
                db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_no_"+command+" BEFORE "+command+" ON "+table+
                    " BEGIN SELECT RAISE(ABORT,'R24_ATOM_ORIGINAL'); END");
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+table+"_no_replace BEFORE INSERT ON "+table+" WHEN EXISTS"
                +"(SELECT 1 FROM "+table+" WHERE namespace=NEW.namespace AND "+
                (table.endsWith("predraw")?"(target=NEW.target OR ordinal=NEW.ordinal)":"target=NEW.target AND position=NEW.position")+
                ") BEGIN SELECT RAISE(ABORT,'R24_ATOM_SECOND_FREEZE'); END");
        }
    }

    static final class Inputs {
        final double[][] values=new double[10][];
        final Position[] predictions=new Position[10];
        final int[] frequency=new int[10];
        final int[] priorN=new int[10],priorHits=new int[10];
        int chosen=-1;
        boolean live;
        String receipt,history;
        long cutoff,revision;
        static Inputs from(AtomReplayR27.Frame f){
            if(f.rows()!=10||f.from<24||f.from>480)throw new IllegalArgumentException("R24_PREDRAW_PREFIX");
            Inputs a=new Inputs();
            for(int k=0;k<10;k++){
                if(f.values[k]==null||f.position[k]!=k+1)throw new IllegalArgumentException("R24_PREDRAW_POSITION");
                a.values[k]=AtomNetR27.positionedInput(AtomReplayR27.features(f.values[k],f.present[k],true),k+1);
                a.frequency[k]=mask(f.k3[k]);
            }
            return a;
        }
        byte[] encode(){
            try{
                ByteArrayOutputStream b=new ByteArrayOutputStream();
                try(DataOutputStream o=new DataOutputStream(new DeflaterOutputStream(b))){
                    o.writeInt(FORMAT);o.writeBoolean(live);o.writeInt(chosen);
                    for(int j=0;j<10;j++){
                        if(values[j].length!=WIDTH)throw new IllegalStateException("R24_INPUT_WIDTH");
                        o.writeInt(frequency[j]);
                        for(double v:values[j])o.writeDouble(v);
                        if(live){
                            o.writeDouble(predictions[j].frequencyHit);
                            for(double v:predictions[j].classes())o.writeDouble(v);
                            o.writeInt(priorN[j]);o.writeInt(priorHits[j]);
                        }
                    }
                }
                return b.toByteArray();
            }catch(IOException e){throw new IllegalStateException(e);}
        }
        static Inputs decode(byte[] blob){
            if(blob==null||blob.length>20000)throw new IllegalArgumentException("R24_INPUT_BOUND");
            Inputs a=new Inputs();
            try(DataInputStream in=new DataInputStream(new InflaterInputStream(new ByteArrayInputStream(blob)))){
                if(in.readInt()!=FORMAT)throw new IOException("format");
                a.live=in.readBoolean();a.chosen=in.readInt();
                for(int j=0;j<10;j++){
                    int m=in.readInt();
                    if(m<1||m>=1024||Integer.bitCount(m)!=3)throw new IOException("frequency");
                    a.frequency[j]=m;a.values[j]=new double[WIDTH];
                    for(int k=0;k<WIDTH;k++){
                        double v=in.readDouble();
                        if(!Double.isFinite(v)||k>=WIDTH-10&&v!=(k==WIDTH-10+j?1:0))throw new IOException("onehot");
                        a.values[j][k]=v;
                    }
                    if(a.live){
                        double freq=in.readDouble();double[] p=new double[10];
                        for(int k=0;k<10;k++)p[k]=in.readDouble();
                        a.predictions[j]=new Position(freq,p,m);
                        a.priorN[j]=in.readInt();a.priorHits[j]=in.readInt();
                        calibrated(a.priorN[j],a.priorHits[j]);
                    }
                }
                if(a.chosen!=(a.live?choose(a.predictions):-1)||in.read()!=-1)throw new IOException("choice");
                return a;
            }catch(IOException e){throw new IllegalArgumentException("R24_PREDRAW_DECODE",e);}
        }
    }

    /** Calibration is fit only on positions in the first, registered 720-issue half
     * of this particular window. It is fixed during the second half. Never pool
     * winner and non-winner probabilities or use later-arriving outcomes. */
    static void calibrate(SQLiteDatabase db,String namespace,OnlineResearchWindowR30R1.Window window,long ordinal,long cutoff,Inputs values){
        values.chosen=choose(values.predictions);
        if(window==null||ordinal<window.first+720)return;
        int[][][] n=new int[2][10][10],hits=new int[2][10][10];
        try(Cursor c=db.rawQuery("SELECT position,selected,CAST(ranked_mass*10 AS INTEGER),count(*),sum(ranked_hit)"
                +" FROM r24_atom_feedback WHERE namespace=? AND window_id=? AND role='CALIBRATION'"
                +" AND recorded_at<? AND settled_at<? GROUP BY 1,2,3",
                new String[]{namespace,window.id,""+cutoff,""+cutoff})){
            while(c.moveToNext()){
                int pos=c.getInt(0)-1,chosen=c.getInt(1),bin=Math.min(9,c.getInt(2));
                n[chosen][pos][bin]+=c.getInt(3);hits[chosen][pos][bin]+=c.getInt(4);
            }
        }
        for(int j=0;j<10;j++){
            int b=bin(values.predictions[j].rankedMass),which=values.chosen==j?1:0;
            values.priorN[j]=n[which][j][b];values.priorHits[j]=hits[which][j][b];
        }
    }
    static String receipt(Object[] v){
        String[] parts=new String[21];
        parts[0]=ABI;
        for(int i=0;i<20;i++){
            if(v[i]==null)throw new IllegalArgumentException("R24_NULL_PREDRAW_FIELD");
            parts[i+1]=i==19?HashingSU1.bytes((byte[])v[i]):v[i].toString();
        }
        return HashingSU1.fields(parts);
    }
    static void stage(ResearchWriteQueueR27.Batch batch,AtomNetSessionR30 s,ReplayDatasetR27 data,int target,
            AtomReplayR27.VisibleFrame visible,Inputs inputs,long decision,long at,long open,long revision,long schema,
            OnlineResearchWindowR30R1.Window window,ModelSurfaceProviderR30.FrozenModelRef model){
        long ordinal=data.ordinals[target];
        if(decision>open-LiveShadowsR27.FREEZE_MARGIN_MS||visible.lastKnownAt>decision||revision<0||schema<0
                ||at<decision||inputs.live!=(model!=null)||model!=null&&(at>=open-LiveShadowsR27.FREEZE_MARGIN_MS
                ||model.availableAt>decision||model.trainedThroughOrdinal>=ordinal||inputs.chosen!=choose(inputs.predictions)))
            throw new IllegalArgumentException("R24_PREDRAW_CLOCK_OR_MODEL");
        CausalRowsR24.Window proof=data.causal.window(target,AtomReplayR27.HISTORY,decision,AtomInputPlanR23.MANIFEST);
        if(proof.contiguous!=visible.frame.from||proof.contiguous<24)throw new IllegalArgumentException("R24_PREDRAW_HISTORY");
        inputs.history=visible.historyHash;inputs.cutoff=decision;inputs.revision=revision;
        Object[] v={s.datasetHash,data.issues[target],ordinal,window==null?"":window.id,inputs.live?LIVE:REBUILD,
                model==null?"":model.modelHash,model==null?-1L:model.trainedThroughOrdinal,model==null?-1L:model.availableAt,
                revision,schema,decision,visible.lastKnownAt,at,open,inputs.history,proof.identity,AtomInputPlanR23.MANIFEST,
                proof.contiguous,inputs.chosen+1,inputs.encode(),""};
        inputs.receipt=receipt(v);v[20]=inputs.receipt;
        batch.add("INSERT INTO r24_atom_predraw VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",v);
        String namespace=s.datasetHash,issue=data.issues[target],expected=inputs.receipt;
        boolean live=inputs.live;
        batch.guardAfter(tx->{
            try(Cursor c=tx.rawQuery("SELECT receipt FROM r24_atom_predraw WHERE namespace=? AND target=?",
                    new String[]{namespace,issue})){
                if(!c.moveToFirst()||!expected.equals(c.getString(0)))return -1;
            }
            if(live)try(Cursor c=tx.rawQuery("SELECT count(*) FROM r30_atomnet_forecast WHERE target_issue=? AND "
                    +"model_hash=? AND frozen_at=? AND deadline_at=? AND position BETWEEN 1 AND 10",
                    new String[]{issue,model.modelHash,""+at,""+open})){
                if(!c.moveToFirst()||c.getInt(0)!=10)return -1;
            }
            return 0;
        });
    }
    static Inputs load(SQLiteDatabase db,AtomNetSessionR30 s,OnlineResearchWindowR30R1.Label label){
        try(Cursor c=db.rawQuery("SELECT namespace,target,ordinal,window_id,kind,model,through_ordinal,model_at,"
                +"revision,schema_revision,cutoff,latest_known,frozen_at,deadline,history,clock,manifest,depth,"
                +"chosen_position,inputs,receipt FROM r24_atom_predraw WHERE namespace=? AND target=?",
                new String[]{s.datasetHash,label.issue})){
            if(!c.moveToFirst())return null;
            Object[] record=new Object[20];
            for(int i=0;i<19;i++)record[i]=c.getString(i);
            record[19]=c.getBlob(19);
            String proof=receipt(record);
            Inputs v=Inputs.decode((byte[])record[19]);
            v.receipt=proof;v.cutoff=c.getLong(10);v.revision=c.getLong(8);v.history=c.getString(14);
            if(!proof.equals(c.getString(20))||!label.window.id.equals(c.getString(3))||label.open!=c.getLong(13)
                    ||!s.featureManifest.equals(c.getString(16))||!label.issue.equals(c.getString(1))
                    ||c.getLong(2)!=TargetIssueResolver.sequenceOrdinalSU1(label.issue)||v.revision<0||c.getLong(9)<0
                    ||v.cutoff>label.open-LiveShadowsR27.FREEZE_MARGIN_MS||c.getLong(11)>v.cutoff||c.getLong(12)<v.cutoff
                    ||!c.getString(4).equals(v.live?LIVE:REBUILD)||c.getInt(17)<24||c.getInt(17)>480
                    ||v.chosen+1!=c.getInt(18)||v.live&&(c.getLong(12)>=label.open-LiveShadowsR27.FREEZE_MARGIN_MS
                        ||c.getLong(7)>v.cutoff||c.getLong(6)>=c.getLong(2)||c.getLong(12)<label.window.registeredAt))
                throw new IllegalStateException("R24_FIRST_FREEZE_READBACK");
            if(v.live)verifyOriginal(db,label.issue,v,c.getString(5),c.getLong(6),c.getLong(12),label.open);
            return v;
        }
    }
    static void verifyOriginal(SQLiteDatabase db,String target,Inputs v,String model,long through,long frozen,long open){
        try(Cursor c=db.rawQuery("SELECT position,p_class_json,p_hit FROM r30_atomnet_forecast"
                +" WHERE target_issue=? AND model_hash=? AND trained_through_ordinal=? AND frozen_at=? AND deadline_at=?"
                +" ORDER BY position",new String[]{target,model,""+through,""+frozen,""+open})){
            int j=0;
            while(c.moveToNext()){
                if(j>=10||c.getInt(0)!=j+1||c.getDouble(2)!=v.predictions[j].frequencyHit)
                    throw new IllegalStateException("R24_ORIGINAL_HIT_HEAD");
                List<Object> expected=new ArrayList<>();
                for(double p:v.predictions[j++].classes())expected.add(p);
                if(!JsonR27.write(expected).equals(c.getString(1)))throw new IllegalStateException("R24_ORIGINAL_CLASS_HEAD");
            }
            if(j!=10)throw new IllegalStateException("R24_ORIGINAL_COUNT");
        }
    }
    static void feedback(ResearchWriteQueueR27.Batch b,AtomNetSessionR30 s,OnlineResearchWindowR30R1.Label label,
            Inputs inputs,int j,int cls,long revision,long at){
        if(!inputs.live||!label.authoritative()||label.settledAt>at)throw new IllegalArgumentException("R24_NONLIVE_FEEDBACK");
        Position p=inputs.predictions[j];
        long ordinal=TargetIssueResolver.sequenceOrdinalSU1(label.issue);
        String role=ordinal<label.window.first+720?"CALIBRATION":"RESEARCH_CHECK";
        b.add("INSERT INTO r24_atom_feedback VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
            s.datasetHash,label.issue,j+1,label.window.id,role,inputs.receipt,label.settlementHash,cls+1,
            p.frequencyHit,p.frequencyK3,hit(p.frequencyK3,cls),p.rankedMass,p.rankedK3,hit(p.rankedK3,cls),
            j==inputs.chosen?1:0,p.classLoss(cls),p.classBrier(cls),calibrated(inputs.priorN[j],inputs.priorHits[j]),
            inputs.priorN[j],revision,label.settledAt,at);
    }
}
