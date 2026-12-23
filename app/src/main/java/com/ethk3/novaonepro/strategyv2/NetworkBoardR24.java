package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.os.CancellationSignal;
import android.os.OperationCanceledException;
import com.ethk3.novaonepro.SettlementTaskStoreR36;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.AtomPredrawR24.*;

/**
 * Read-only card for the ten-head AtomNet. Keep preregistered model
 * opportunities, rebuilt training inputs and paid actions separate.
 * One read snapshot, one namespace, at most 60 input receipts.
 */
public final class NetworkBoardR24 {
    private NetworkBoardR24(){}
    public static final class Draw {
        public final String issue,model,receipt;
        public final int chosen,depth;
        public final long ordinal,at;
        private final int[] masks=new int[10];
        private final double[] mass=new double[10];
        public int mask(int i){return masks[i];}
        public double mass(int i){return mass[i];}
        private int confirmed,observed;
        private String role="";
        private boolean linked;
        public int feedback(){return confirmed;}
        public boolean complete(){return linked&&confirmed==10;}
        public int opened(){return complete()?observed:0;}
        public boolean hit(){return complete()&&AtomReliabilityR24.hit(mask(chosen-1),observed-1)==1;}
        public String phase(){return role;}
        public String status(){
            if(role.isEmpty())return "登记窗外 · 仅展示预测";
            if(!linked)return "暂缺登记凭证";
            if(confirmed==0)return "等待反馈";
            if(confirmed<10)return "已回写 "+confirmed+"/10 位";
            return "开出 "+observed+" · "+(hit()?"命中":"未中");
        }
        Draw(Cursor c,Inputs v){
            issue=c.getString(1);ordinal=c.getLong(2);model=c.getString(5);at=c.getLong(12);
            depth=c.getInt(17);chosen=v.chosen+1;receipt=c.getString(20);
            for(int k=0;k<10;k++){
                masks[k]=v.predictions[k].rankedK3;
                mass[k]=v.predictions[k].rankedMass;
            }
        }
    }
    public static final class Page {
        public final List<Draw> draws;
        public final int scans,rebuilt,invalid;
        public final boolean error;
        private Page(List<Draw> rows,int checked,int training,int bad,boolean failed){
            draws=Collections.unmodifiableList(rows);
            scans=checked;rebuilt=training;invalid=bad;error=failed;
        }
        public String score(String role){
            int n=0,h=0,pending=0;
            for(Draw d:draws)if(role.equals(d.role)){
                if(!d.complete()){pending++;continue;}
                n++;if(d.hit())h++;
            }
            return n==0?(pending==0?"无记录":"待结"):String.format(Locale.ROOT,"%d/%d · %.1f%%",h,n,100.*h/n);
        }
    }
    private static void check(boolean valid){
        if(!valid)throw new IllegalArgumentException("R24_NETWORK_CARD_EVIDENCE");
    }
    private static boolean table(SQLiteDatabase db,String name,CancellationSignal signal){
        try(Cursor c=db.rawQuery("SELECT 1 FROM sqlite_master WHERE type='table' AND name=?",new String[]{name},signal)){
            return c.moveToFirst();
        }
    }
    public static Page read(SQLiteDatabase db,CancellationSignal signal){
        signal.throwIfCanceled();
        List<Draw> out=new ArrayList<>();
        int scanned=0,rebuilt=0,bad=0;
        try{
            if(!table(db,"r24_atom_predraw",signal))return null;
            String sql="SELECT namespace,target,ordinal,window_id,kind,model,through_ordinal,model_at,revision,schema_revision,"
                    +"cutoff,latest_known,frozen_at,deadline,history,clock,manifest,depth,chosen_position,"
                    +"CASE WHEN length(inputs)<=20000 THEN inputs END,receipt FROM r24_atom_predraw ORDER BY rowid DESC LIMIT 60";
            String owner=null;
            try(Cursor c=db.rawQuery(sql,null,signal)){
                while(c.moveToNext()){
                    signal.throwIfCanceled();
                    if(owner==null)owner=c.getString(0);
                    if(!Objects.equals(owner,c.getString(0)))continue;
                    scanned++;
                    try{
                        Draw r=readOne(db,signal,c);
                        if(r==null)rebuilt++;else out.add(r);
                    }catch(OperationCanceledException stop){throw stop;}
                    catch(IllegalStateException|IllegalArgumentException broken){bad++;}
                }
            }
            out.sort((a,b)->Long.compare(b.ordinal,a.ordinal));
            return new Page(out,scanned,rebuilt,bad,false);
        }catch(OperationCanceledException stop){throw stop;}
        catch(RuntimeException unavailable){
            // Do not mix a partial cursor and a fresh snapshot.
            return new Page(Collections.emptyList(),0,0,0,true);
        }
    }
    private static Draw readOne(SQLiteDatabase db,CancellationSignal signal,Cursor c){
        Object[] cells=new Object[20];
        for(int j=0;j<19;j++)cells[j]=c.getString(j);
        check(!c.isNull(19));cells[19]=c.getBlob(19);
        String ns=c.getString(0),issue=c.getString(1),window=c.getString(3);
        check(receipt(cells).equals(c.getString(20))&&AtomInputPlanR23.MANIFEST.equals(c.getString(16)));
        Inputs v=Inputs.decode((byte[])cells[19]);
        long t=c.getLong(2),cutoff=c.getLong(10),at=c.getLong(12),deadline=c.getLong(13);
        check(t==TargetIssueResolver.sequenceOrdinalSU1(issue)&&c.getLong(8)>=0&&c.getLong(9)>=0
                &&cutoff>0&&c.getLong(11)>0&&c.getLong(11)<=cutoff&&cutoff<=at
                &&cutoff<=deadline-LiveShadowsR27.FREEZE_MARGIN_MS&&c.getInt(17)>=24&&c.getInt(17)<=480
                &&v.chosen+1==c.getInt(18)&&(v.live?LIVE:REBUILD).equals(c.getString(4)));
        if(!v.live)return null;
        check(c.getString(5).matches("[0-9a-f]{64}")&&c.getLong(6)<t&&c.getLong(7)<=cutoff
                &&at<deadline-LiveShadowsR27.FREEZE_MARGIN_MS);
        verifyOriginal(db,issue,v,c.getString(5),c.getLong(6),at,deadline);
        Draw r=new Draw(c,v);
        if(window.isEmpty())return r;
        r.role="UNVERIFIED";
        var w=OnlineResearchWindowR30R1.find(db,ns,t);
        if(w==null||!w.id.equals(window)||w.registeredAt>cutoff)return r;
        r.role=t<w.first+720?"CALIBRATION":"RESEARCH_CHECK";
        v.cutoff=cutoff;v.receipt=r.receipt;
        matchFeedback(db,signal,ns,w,r,v,deadline);
        return r;
    }
    private static void matchFeedback(SQLiteDatabase db,CancellationSignal signal,String ns,
            OnlineResearchWindowR30R1.Window w,Draw r,Inputs v,long deadline){
        int mask=0;long settled=-1;String receipt=null;
        int[] opened=new int[10];
        String sql="SELECT position,window_id,role,receipt,settlement,observed,p_hit,frequency_mask,frequency_hit,"
                +"ranked_mass,ranked_mask,ranked_hit,selected,settled_at,recorded_at FROM r24_atom_feedback "
                +"WHERE namespace=? AND target=? ORDER BY position";
        try(Cursor c=db.rawQuery(sql,new String[]{ns,r.issue},signal)){
            while(c.moveToNext()){
                for(int k=0;k<15;k++)check(!c.isNull(k));
                int j=r.confirmed;
                check(j<10&&c.getInt(0)==j+1&&w.id.equals(c.getString(1))&&r.role.equals(c.getString(2))
                        &&r.receipt.equals(c.getString(3)));
                int cls=c.getInt(5)-1;
                check(cls>=0&&cls<10&&(mask&(1<<cls))==0);
                mask|=1<<cls;opened[j]=cls+1;
                if(j==0){receipt=c.getString(4);settled=c.getLong(13);}
                var p=v.predictions[j];
                check(receipt.equals(c.getString(4))&&settled==c.getLong(13)&&settled>=deadline&&c.getLong(14)>=settled
                        &&p.frequencyHit==c.getDouble(6)&&p.frequencyK3==c.getInt(7)
                        &&c.getInt(8)==AtomReliabilityR24.hit(p.frequencyK3,cls)
                        &&p.rankedMass==c.getDouble(9)&&p.rankedK3==c.getInt(10)
                        &&c.getInt(11)==AtomReliabilityR24.hit(p.rankedK3,cls)
                        &&c.getInt(12)==(j==v.chosen?1:0));
                r.confirmed++;
            }
        }
        if(r.confirmed<10){r.linked=true;return;}
        check(mask==1023);
        try(Cursor c=db.rawQuery("SELECT first_seen_at,draw_hash_v2,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 FROM draws "
                +"WHERE dirty=0 AND issue=? AND open_time=?",new String[]{r.issue,""+deadline},signal)){
            check(c.moveToFirst());
            var label=new OnlineResearchWindowR30R1.Label(r.issue,deadline,c.getLong(0),w,c.getString(1),receipt,settled,
                    SettlementTaskStoreR36.COMPLETED);
            check(label.authoritative()&&OnlineResearchWindowR30R1.matchesSettledLabel(db,label));
            for(int i=0;i<10;i++)check(opened[i]==c.getInt(i+2));
            check(!c.moveToNext());
            AtomCalibrationR24.restore(db,ns,label,v);
            r.observed=opened[v.chosen];
            r.linked=true;
        }
    }
}
