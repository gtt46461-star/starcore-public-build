package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.*;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.AtomReliabilityR24.*;

/**
 * Prequential reliability for AtomNet shadow research only. Temperature
 * changes the probability distribution, never its original top three.
 * The preregistered agreement control marks a shadow pick only if the
 * ranked K3 and its frequency control overlap by at least two numbers.
 * It keeps counterfactual scores on abstentions and has no formal writer.
 */
final class AtomCalibrationR24 {
    private AtomCalibrationR24(){}
    static final String POLICY="ATOM_R24_TEMPERATURE_GRID_V1_K3_OVERLAP_2_SHADOW";
    static final String CUT="r24_atom_cal_cut",SCORE="r24_atom_cal_score";
    private static final double[] POWER={1,.5,.75,1.5,2};
    private static final int HALF=720,MIN=30;
    private static void need(boolean ok){if(!ok)throw new IllegalArgumentException("R24_ATOM_CAL_IDENTITY");}

    static void install(SQLiteDatabase db){
        db.execSQL("CREATE TABLE IF NOT EXISTS "+CUT+"(namespace TEXT NOT NULL,window_id TEXT NOT NULL,"
                +"first INTEGER NOT NULL,forecast INTEGER NOT NULL,cutoff INTEGER NOT NULL,high INTEGER NOT NULL,"
                +"complete INTEGER NOT NULL,fit BLOB NOT NULL,hash TEXT NOT NULL,PRIMARY KEY(namespace,window_id),"
                +"CHECK(complete BETWEEN 0 AND 720 AND forecast>=first+720 AND forecast<first+1440 AND high>=0))");
        db.execSQL("CREATE TABLE IF NOT EXISTS "+SCORE+"(namespace TEXT NOT NULL,target TEXT NOT NULL,position INTEGER NOT NULL,"
                +"window_id TEXT NOT NULL,ordinal INTEGER NOT NULL,role TEXT NOT NULL,receipt TEXT NOT NULL,settlement TEXT NOT NULL,"
                +"observed INTEGER NOT NULL,selected INTEGER NOT NULL,decision TEXT NOT NULL,frequency_bin INTEGER NOT NULL,"
                +"ranked_bin INTEGER NOT NULL,frequency_hit INTEGER NOT NULL,ranked_hit INTEGER NOT NULL,"
                +"identity_loss REAL NOT NULL,half_loss REAL NOT NULL,soft_loss REAL NOT NULL,sharp_loss REAL NOT NULL,double_loss REAL NOT NULL,"
                +"fit_hash TEXT NOT NULL,fit_n INTEGER NOT NULL,power REAL,class_loss REAL,class_brier REAL,"
                +"frequency_probability REAL,frequency_n INTEGER NOT NULL,action_probability REAL,action_n INTEGER NOT NULL,"
                +"settled_at INTEGER NOT NULL,recorded_at INTEGER NOT NULL,PRIMARY KEY(namespace,target,position),"
                +"CHECK(position BETWEEN 1 AND 10 AND observed BETWEEN 1 AND 10 AND settled_at<=recorded_at"
                +" AND selected IN (0,1) AND frequency_hit IN (0,1) AND ranked_hit IN (0,1)"
                +" AND frequency_bin BETWEEN 0 AND 9 AND ranked_bin BETWEEN 0 AND 9 AND fit_n BETWEEN 0 AND 720"
                +" AND ((selected=0 AND decision='UNSELECTED') OR (selected=1 AND decision IN ('SHADOW_PICK','SHADOW_ABSTAIN')))"
                +" AND role IN ('CALIBRATION','RESEARCH_CHECK')))");
        db.execSQL("CREATE INDEX IF NOT EXISTS r24_atom_score_fit ON "+SCORE+"(namespace,window_id,role,ordinal,position)");
        for(String t:new String[]{CUT,SCORE}){
            for(String op:new String[]{"UPDATE","DELETE"})
                db.execSQL("CREATE TRIGGER IF NOT EXISTS "+t+"_keep_"+op+" BEFORE "+op+" ON "+t+
                        " BEGIN SELECT RAISE(ABORT,'R24_CAL_IMMUTABLE'); END");
            db.execSQL("CREATE TRIGGER IF NOT EXISTS "+t+"_once BEFORE INSERT ON "+t+" WHEN EXISTS(SELECT 1 FROM "+t+
                    " WHERE namespace=NEW.namespace AND "+(t.equals(CUT)?"window_id=NEW.window_id":
                    "target=NEW.target AND position=NEW.position")+") BEGIN SELECT RAISE(ABORT,'R24_CAL_DUPLICATE'); END");
        }
        db.execSQL("CREATE TRIGGER IF NOT EXISTS r24_atom_cal_matching BEFORE INSERT ON "+SCORE+
                " WHEN NOT EXISTS(SELECT 1 FROM r24_atom_feedback f WHERE f.namespace=NEW.namespace AND f.target=NEW.target"
                +" AND f.position=NEW.position AND f.window_id=NEW.window_id AND f.role=NEW.role AND f.receipt=NEW.receipt"
                +" AND f.settlement=NEW.settlement AND f.observed=NEW.observed AND f.selected=NEW.selected"
                +" AND f.frequency_hit=NEW.frequency_hit AND f.ranked_hit=NEW.ranked_hit"
                +" AND f.settled_at=NEW.settled_at AND f.recorded_at=NEW.recorded_at)"
                +" BEGIN SELECT RAISE(ABORT,'R24_CAL_NO_FEEDBACK'); END");
    }
    static double[] scale(double[] raw,int index){
        need(raw.length==10&&index>=0&&index<POWER.length);
        double[] values=new double[10];
        double total=0;
        for(int i=0;i<10;i++){
            probability(raw[i]);values[i]=StrictMath.pow(raw[i],POWER[index]);total+=values[i];
        }
        need(total>0&&Double.isFinite(total));
        for(int i=0;i<10;i++)values[i]/=total;
        return values;
    }
    static int temperature(double[] loss,int n){
        need(n>=0&&n<=HALF&&loss.length==POWER.length);
        int best=0;
        for(int i=0;i<loss.length;i++){
            need(loss[i]>=0&&Double.isFinite(loss[i]));
            if(loss[i]<loss[best])best=i;
        }
        return n>=MIN?best:-1;
    }
    static String decision(Position p,boolean selected){
        return !selected?"UNSELECTED":Integer.bitCount(p.frequencyK3&p.rankedK3)>=2?"SHADOW_PICK":"SHADOW_ABSTAIN";
    }
    private static int actionBin(String decision,int bin){
        need(decision.equals("SHADOW_PICK")||decision.equals("SHADOW_ABSTAIN"));
        return (decision.equals("SHADOW_PICK")?300:310)+bin;
    }
    static final class Fit {
        final int[] count=new int[320],hits=new int[320],powers=new int[10];
        int complete;
        Fit(){Arrays.fill(powers,-1);}
        void add(int bucket,int n,int correct){
            need(bucket>=0&&bucket<320&&correct>=0&&correct<=n&&n+count[bucket]<=HALF);
            count[bucket]+=n;hits[bucket]+=correct;
        }
        void validate(){
            need(complete>=0&&complete<=HALF);
            for(int i=0;i<count.length;i++)need(count[i]>=0&&count[i]<=complete&&hits[i]>=0&&hits[i]<=count[i]);
            int winners=0;
            for(int i=0;i<10;i++){
                need(complete<MIN?powers[i]==-1:powers[i]>=0&&powers[i]<5);
                int f=0,r=0;
                for(int b=0;b<10;b++){
                    int k=10*i+b;f+=count[k];r+=count[100+k]+count[200+k];winners+=count[200+k];
                }
                need(f==complete&&r==complete);
            }
            int a=0;for(int j=300;j<320;j++)a+=count[j];
            need(winners==complete&&a==complete);
        }
        byte[] encode(){
            validate();
            try{
                ByteArrayOutputStream raw=new ByteArrayOutputStream();
                try(DataOutputStream out=new DataOutputStream(raw)){
                    out.writeInt(complete);for(int i:powers)out.writeByte(i);
                    for(int j=0;j<count.length;j++){out.writeShort(count[j]);out.writeShort(hits[j]);}
                }
                return raw.toByteArray();
            }catch(IOException e){throw new IllegalStateException(e);}
        }
        static Fit decode(byte[] raw)throws IOException{
            need(raw!=null&&raw.length==1294);
            Fit fit=new Fit();
            try(DataInputStream in=new DataInputStream(new ByteArrayInputStream(raw))){
                fit.complete=in.readInt();
                for(int j=0;j<10;j++)fit.powers[j]=in.readByte();
                for(int j=0;j<320;j++){fit.count[j]=in.readUnsignedShort();fit.hits[j]=in.readUnsignedShort();}
                need(in.read()==-1);
            }
            fit.validate();return fit;
        }
    }

    /** Fit once at the first real second-half forecast, outside the writer.
     * A label requires all ten rows in the same namespace and settlement.
     * An old label obtained later cannot move this cut. */
    static Fit fit(SQLiteDatabase db,String ns,String window,long first,long cutoff,long high){
        Fit fit=new Fit();
        int[] support=new int[10];double[][] loss=new double[10][5];
        String sql="WITH admitted AS (SELECT * FROM "+SCORE+" WHERE namespace=? AND window_id=?"
                +" AND role='CALIBRATION' AND ordinal>=? AND ordinal<? AND settled_at<? AND recorded_at<? AND rowid<=?),"
                +" whole AS (SELECT ordinal FROM admitted GROUP BY ordinal HAVING count(*)=10 AND count(DISTINCT position)=10"
                +" AND min(target)=max(target) AND min(receipt)=max(receipt) AND min(settlement)=max(settlement)"
                +" AND count(DISTINCT observed)=10 AND sum(selected)=1)"
                +" SELECT position,frequency_bin,ranked_bin,selected,decision,count(*),sum(frequency_hit),sum(ranked_hit),"
                +"sum(identity_loss),sum(half_loss),sum(soft_loss),sum(sharp_loss),sum(double_loss)"
                +" FROM admitted JOIN whole USING(ordinal) GROUP BY 1,2,3,4,5 ORDER BY 1,2,3,4,5";
        try(Cursor c=db.rawQuery(sql,new String[]{ns,window,""+first,""+(first+HALF),""+cutoff,""+cutoff,""+high})){
            while(c.moveToNext()){
                int j=c.getInt(0)-1,f=c.getInt(1),b=c.getInt(2),s=c.getInt(3),n=c.getInt(5);
                need(j>=0&&j<10&&f>=0&&f<10&&b>=0&&b<10&&(s==0||s==1));
                fit.add(10*j+f,n,c.getInt(6));
                fit.add(100+s*100+10*j+b,n,c.getInt(7));
                if(s==1)fit.add(actionBin(c.getString(4),b),n,c.getInt(7));
                support[j]+=n;
                for(int t=0;t<5;t++)loss[j][t]+=c.getDouble(8+t);
            }
        }
        fit.complete=support[0];
        for(int j=0;j<10;j++){
            need(support[j]==fit.complete);fit.powers[j]=temperature(loss[j],fit.complete);
        }
        fit.validate();return fit;
    }
    static final class Cut {
        final String namespace,window,hash;
        final long first,forecast,cutoff,high;
        final Fit fit;
        final byte[] payload;
        final boolean fresh;
        Cut(String ns,String window,long first,long forecast,long cutoff,long high,Fit fit,boolean fresh){
            this.namespace=ns;this.window=window;this.first=first;this.forecast=forecast;this.cutoff=cutoff;
            this.high=high;this.fit=fit;this.fresh=fresh;this.payload=fit.encode();
            need(forecast>=first+HALF&&forecast<first+2*HALF&&cutoff>0&&high>=0);
            hash=HashingSU1.fields(POLICY,ns,window,""+first,""+forecast,""+cutoff,""+high,HashingSU1.bytes(payload));
        }
        void stage(ResearchWriteQueueR27.Batch batch){
            if(fresh)batch.add("INSERT INTO "+CUT+" VALUES(?,?,?,?,?,?,?,?,?)",
                    namespace,window,first,forecast,cutoff,high,fit.complete,payload,hash);
            batch.guardAfter(tx->{
                try(Cursor c=tx.rawQuery("SELECT hash FROM "+CUT+" WHERE namespace=? AND window_id=?",new String[]{namespace,window})){
                    return c.moveToFirst()&&hash.equals(c.getString(0))?0:-1;
                }
            });
        }
        void apply(AtomPredrawR24.Inputs v,boolean verify){
            for(int j=0;j<10;j++){
                int bucket=(j==v.chosen?200:100)+10*j+bin(v.predictions[j].rankedMass);
                if(verify)need(v.priorN[j]==fit.count[bucket]&&v.priorHits[j]==fit.hits[bucket]);
                else{v.priorN[j]=fit.count[bucket];v.priorHits[j]=fit.hits[bucket];}
            }
        }
    }
    static Cut read(SQLiteDatabase db,String ns,OnlineResearchWindowR30R1.Window window,long ordinal,long cutoff){
        need(ordinal>=window.first+HALF&&ordinal<=window.last);
        try(Cursor c=db.rawQuery("SELECT first,forecast,cutoff,high,complete,fit,hash FROM "+CUT+
                " WHERE namespace=? AND window_id=?",new String[]{ns,window.id})){
            if(!c.moveToFirst())return null;
            Fit fit=Fit.decode(c.getBlob(5));
            Cut cut=new Cut(ns,window.id,c.getLong(0),c.getLong(1),c.getLong(2),c.getLong(3),fit,false);
            need(window.first==cut.first&&cut.forecast<=ordinal&&cut.cutoff<=cutoff&&cut.cutoff>=window.registeredAt
                    &&cut.fit.complete==c.getInt(4)&&cut.hash.equals(c.getString(6)));
            return cut;
        }catch(IOException e){throw new IllegalArgumentException("R24_ATOM_CAL_DECODE",e);}
    }
    static void prepare(SQLiteDatabase db,String ns,OnlineResearchWindowR30R1.Window window,long ordinal,long cutoff,
                        AtomPredrawR24.Inputs inputs){
        inputs.chosen=choose(inputs.predictions);
        if(window==null)return;
        need(inputs.live&&ordinal>=window.first&&ordinal<=window.last&&cutoff>=window.registeredAt);
        inputs.calibration="";
        if(ordinal<window.first+HALF)return;
        Cut cut=read(db,ns,window,ordinal,cutoff);
        if(cut==null){
            long high;
            try(Cursor c=db.rawQuery("SELECT ifnull(max(rowid),0) FROM "+SCORE,null)){
                need(c.moveToFirst());high=c.getLong(0);
            }
            cut=new Cut(ns,window.id,window.first,ordinal,cutoff,high,fit(db,ns,window.id,window.first,cutoff,high),true);
        }
        inputs.cut=cut;inputs.calibration=cut.hash;cut.apply(inputs,false);
    }
    static void restore(SQLiteDatabase db,String ns,OnlineResearchWindowR30R1.Label label,AtomPredrawR24.Inputs inputs){
        if(inputs.calibration==null)return; // V1 PIT bytes predate the separate scores
        need(inputs.live);
        long ordinal=TargetIssueResolver.sequenceOrdinalSU1(label.issue);
        if(ordinal<label.window.first+HALF){need(inputs.calibration.isEmpty());return;}
        Cut cut=read(db,ns,label.window,ordinal,inputs.cutoff);
        need(cut!=null&&inputs.calibration.equals(cut.hash));
        cut.apply(inputs,true);inputs.cut=cut;
    }
    static void feedback(ResearchWriteQueueR27.Batch batch,String ns,OnlineResearchWindowR30R1.Label label,
                         AtomPredrawR24.Inputs inputs,int j,int cls,long now,String role){
        if(inputs.calibration==null)return;
        long ordinal=TargetIssueResolver.sequenceOrdinalSU1(label.issue);
        boolean training=ordinal<label.window.first+HALF,selected=inputs.chosen==j;
        need(inputs.live&&label.authoritative()&&label.settledAt<=now&&ordinal>=label.window.first&&ordinal<=label.window.last);
        need(training?inputs.cut==null&&inputs.calibration.isEmpty()&&role.equals("CALIBRATION"):
                inputs.cut!=null&&inputs.cut.hash.equals(inputs.calibration)&&inputs.cut.namespace.equals(ns)
                &&inputs.cut.window.equals(label.window.id)&&role.equals("RESEARCH_CHECK"));
        Fit fit=inputs.cut==null?null:inputs.cut.fit;
        Position p=inputs.predictions[j];String decision=decision(p,selected);
        double[] raw=p.classes(),loss=new double[5];
        Double postLoss=null,brier=null;
        int power=fit==null?-1:fit.powers[j];
        for(int t=0;t<5;t++){
            double[] q=t==0?raw:scale(raw,t);
            loss[t]=-StrictMath.log(Math.max(1e-12,q[cls]));
            if(t==power){
                double sum=0;
                for(int k=0;k<10;k++){double e=q[k]-(k==cls?1:0);sum+=e*e;}
                postLoss=loss[t];brier=sum;
            }
        }
        int f=bin(p.frequencyHit),b=bin(p.rankedMass),fb=10*j+f;
        int n=fit==null?0:fit.count[fb],h=fit==null?0:fit.hits[fb],an=0,ah=0;
        if(selected&&fit!=null){
            int key=actionBin(decision,b);an=fit.count[key];ah=fit.hits[key];
        }
        batch.add("INSERT INTO "+SCORE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                ns,label.issue,j+1,label.window.id,ordinal,role,inputs.receipt,label.settlementHash,cls+1,
                selected?1:0,decision,f,b,hit(p.frequencyK3,cls),hit(p.rankedK3,cls),loss[0],loss[1],loss[2],loss[3],loss[4],
                inputs.calibration,fit==null?0:fit.complete,power<0?null:POWER[power],postLoss,brier,
                calibrated(n,h),n,calibrated(an,ah),an,label.settledAt,now);
    }
    /** One actual namespace/window at a time. No pooling validation and calibration,
     * no counting an abstention as a settled action, no pseudo-future score. */
    static Map<String,Object> report(SQLiteDatabase db){
        Map<String,Object> out=new LinkedHashMap<>();
        out.put("scope","ATOM_SHADOW_ONLY");out.put("policy",POLICY);
        out.put("formalAuthority",false);out.put("minimumSupport",MIN);
        String ns,window;
        try(Cursor c=db.rawQuery("SELECT namespace,window_id FROM "+SCORE+" ORDER BY rowid DESC LIMIT 1",null)){
            if(!c.moveToFirst()){out.put("state","NO_SETTLED_SHADOW");return out;}
            ns=c.getString(0);window=c.getString(1);
        }
        out.put("namespace",ns);out.put("window",window);
        try(Cursor c=db.rawQuery("SELECT first,forecast,cutoff,high,complete,hash FROM "+CUT+
                " WHERE namespace=? AND window_id=?",new String[]{ns,window})){
            if(c.moveToFirst()){
                out.put("first",c.getLong(0));out.put("firstCheckForecast",c.getLong(1));out.put("cutoff",c.getLong(2));
                out.put("high",c.getLong(3));out.put("completeCalibrationIssues",c.getInt(4));out.put("fitHash",c.getString(5));
            }
        }
        String base=" FROM "+SCORE+" s JOIN r24_atom_feedback f ON f.namespace=s.namespace AND f.target=s.target"
                +" AND f.position=s.position AND f.receipt=s.receipt AND f.settlement=s.settlement"
                +" WHERE s.namespace=? AND s.window_id=? ";
        out.put("positionHeads",rows(db,"SELECT s.role,s.position,s.selected,count(*) AS observations,"
                +"sum(s.ranked_hit) AS ranked_hits,sum(s.frequency_hit) AS frequency_hits,"
                +"avg(f.p_hit) AS raw_frequency,avg(f.ranked_mass) AS raw_ranked,"
                +"avg(f.class_logloss) AS original_loss,avg(f.class_brier) AS original_brier,"
                +"count(s.class_loss) AS scaled_n,avg(s.class_loss) AS scaled_loss,avg(s.class_brier) AS scaled_brier,"
                +"min(s.power) AS inverse_temperature,count(f.calibrated) AS ranked_n,avg(f.calibrated) AS ranked_probability,"
                +"avg(CASE WHEN f.calibrated IS NOT NULL THEN s.ranked_hit END) AS matched_ranked_rate,"
                +"count(s.frequency_probability) AS frequency_n,avg(s.frequency_probability) AS frequency_probability,"
                +"avg(CASE WHEN s.frequency_probability IS NOT NULL THEN s.frequency_hit END) AS matched_frequency_rate"
                +base+"GROUP BY 1,2,3 ORDER BY 1,2,3",ns,window));
        out.put("shadowChoice",rows(db,"SELECT s.role,s.decision,count(*) AS opportunities,"
                +"sum(CASE WHEN s.decision='SHADOW_PICK' THEN s.ranked_hit ELSE 0 END) AS shadow_pick_hits,"
                +"sum(s.ranked_hit) AS counterfactual_all_hits,count(s.action_probability) AS supported,"
                +"avg(s.action_probability) AS conditional_probability,"
                +"avg(CASE WHEN s.action_probability IS NOT NULL THEN s.ranked_hit END) AS matched_rate"
                +base+"AND s.selected=1 GROUP BY 1,2 ORDER BY 1,2",ns,window));
        return out;
    }
    private static List<Map<String,Object>> rows(SQLiteDatabase db,String sql,String ns,String window){
        List<Map<String,Object>> out=new ArrayList<>();
        try(Cursor c=db.rawQuery(sql,new String[]{ns,window})){
            while(c.moveToNext()){
                Map<String,Object> row=new LinkedHashMap<>();
                for(int k=0;k<c.getColumnCount();k++){
                    Object v;
                    switch(c.getType(k)){
                        case Cursor.FIELD_TYPE_NULL:v=null;break;
                        case Cursor.FIELD_TYPE_INTEGER:v=c.getLong(k);break;
                        case Cursor.FIELD_TYPE_FLOAT:v=c.getDouble(k);break;
                        default:v=c.getString(k);
                    }
                    row.put(c.getColumnName(k),v);
                }
                out.add(row);
            }
        }
        return out;
    }
}
