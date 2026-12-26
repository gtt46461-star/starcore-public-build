package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.KernelLedgerR35;
import java.io.*;
import java.nio.ByteBuffer;
import java.security.*;
import java.util.*;
import static com.ethk3.novaonepro.KernelLedgerR35.*;

/** Immutable evidence of the first forecast and its corresponding update. Captures
 * are made outside the writer and become visible only with the candidate CAS. */
final class KernelExecutionR35 {
    private final ModelGenomeSU2 genome;
    private final ModelLiveSU2.Hub hub;
    private final long start;
    private final String role;
    private final Row[] rows;
    private String pooled;
    private ModelLiveSU2.Decision decision;
    private long issue;
    private boolean complete;
    private static final class Row {
        final KernelIdentityR35 id;
        final String initial;
        final long updates;
        String next,result;
        byte[] probabilities;
        Row(ModelGenomeSU2.Member m,OnlineModelsSU2.Model model)throws IOException{
            id=ModelReplaySU2.describeR35(m,model);initial=digest(model);updates=count(model);
        }
    }
    private static long count(OnlineModelsSU2.Model model){
        if(model instanceof TrainingDiagnosticsR26)return ((TrainingDiagnosticsR26)model).completedTrainingUpdates();
        if(model instanceof StatisticalTrainingDiagnosticsR26)return ((StatisticalTrainingDiagnosticsR26)model).completedTrainingUpdates();
        return -1;
    }
    private static String digest(OnlineModelsSU2.Model model)throws IOException{
        MessageDigest d;
        try{d=MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
        try(DataOutputStream stream=new DataOutputStream(new BufferedOutputStream(new OutputStream(){
            public void write(int b){d.update((byte)b);}
            public void write(byte[] b,int off,int len){d.update(b,off,len);}
        },8192))){model.write(stream);}
        StringBuilder out=new StringBuilder(64);
        for(byte x:d.digest())out.append(Character.forDigit(x>>4&15,16)).append(Character.forDigit(x&15,16));
        return out.toString();
    }
    static byte[] probabilities(float[][] table,boolean normalized){
        if(table==null||table.length!=10)throw new IllegalArgumentException("R35_KERNEL_AXES");
        ByteBuffer b=ByteBuffer.allocate(400);
        for(float[] row:table){
            if(row==null||row.length!=10)throw new IllegalArgumentException("R35_KERNEL_DIGITS");
            double sum=0;
            for(float x:row){
                if(!Float.isFinite(x)||x<0||x>1)throw new IllegalArgumentException("R35_KERNEL_PROBABILITY");
                sum+=x;b.putFloat(x);
            }
            if(normalized&&Math.abs(sum-1)>1e-5)throw new IllegalArgumentException("R35_KERNEL_NORMALIZATION");
        }
        return b.array();
    }
    KernelExecutionR35(ModelGenomeSU2 g,ModelLiveSU2.Hub hub,boolean dedicated)throws IOException{
        this.hub=hub;genome=g;start=hub.t;
        role=dedicated?"QUALIFICATION_SCREEN":StructuralProposalR26.control(g)?"CONTROL":"CANDIDATE";
        rows=new Row[g.members.size()];
        for(int i=0;i<rows.length;i++){
            ModelGenomeSU2.Member m=g.members.get(i);
            rows[i]=new Row(m,hub.models.get(m.modelKey()));
        }
    }
    void predict(long issue,ModelLiveSU2.Decision d,float[][] table){
        if(decision!=null||!hub.predicted||hub.t!=start||d.position<1||d.position>10||
                d.mask<=0||d.mask>1023||Integer.bitCount(d.mask)!=3)throw new IllegalStateException("R35_KERNEL_ORDER");
        this.issue=issue;decision=d;pooled=StatsR27.sha256(probabilities(table,false));
        for(int i=0;i<rows.length;i++)rows[i].probabilities=probabilities(hub.p.get(genome.members.get(i).modelKey()),true);
    }
    void updated()throws IOException{
        if(complete||decision==null||hub.predicted||hub.t!=start+1)throw new IllegalStateException("R35_KERNEL_STEP");
        for(int i=0;i<rows.length;i++){
            Row row=rows[i];
            OnlineModelsSU2.Model model=hub.models.get(genome.members.get(i).modelKey());
            row.next=digest(model);
            row.result=!row.id.recognized?"UNRESOLVED_EXECUTABLE":row.initial.equals(row.next)?"NO_STATE_CHANGE":
                    row.updates<0?"OBSERVED_TRANSITION":count(model)==row.updates+1?"TRAINED":"NO_OPTIMIZER_STEP";
        }
        complete=true;
    }

    void publish(SQLiteDatabase db,String campaign,String snapshot,String checkpoint){
        if(!complete)throw new IllegalStateException("R35_KERNEL_UNFINISHED");
        KernelLedgerR35.require(db);
        String policy=genome.key(),abi,parent,state;
        long through;int step;
        try(Cursor c=db.rawQuery("SELECT f.source_through,f.numerical_abi,COALESCE(c.parent,''),r.through_sample,r.state_hash "
                +"FROM r26_candidate c JOIN r26_foundry f ON f.campaign_id=c.campaign_id "
                +"JOIN r26_checkpoint_receipt r ON r.checkpoint_hash=c.checkpoint_hash AND r.policy_hash=c.policy_hash "
                +"AND r.snapshot_hash=c.campaign_id AND r.state_hash=c.state_hash AND r.through_sample=c.cursor "
                +"WHERE c.campaign_id=? AND c.policy_hash=? AND c.canonical_text=? AND f.snapshot_hash=? AND c.checkpoint_hash=? "
                +"AND r.scope='EXPOSED_HISTORY' AND c.cursor>0",new String[]{campaign,policy,genome.text(),snapshot,checkpoint})){
            if(!c.moveToFirst())throw new IllegalStateException("R35_KERNEL_UNCOMMITTED_CHECKPOINT");
            through=c.getLong(0);abi=c.getString(1);parent=c.getString(2);step=c.getInt(3);state=c.getString(4);
        }
        for(int i=0;i<rows.length;i++){
            ModelGenomeSU2.Member m=genome.members.get(i);Row r=rows[i];KernelIdentityR35 id=r.id;
            db.execSQL("INSERT INTO "+USE+" VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)",
                    new Object[]{campaign,policy,i,snapshot,through,abi,parent,m.modelKey(),m.kind,role,rows.length,
                            id.topology,id.kernel,id.graph,id.law,id.initialization,id.parameters,genome.text(),
                            r.initial,issue,r.probabilities,pooled,decision.position,decision.mask,decision.act?1:0,
                            r.next,checkpoint,step,state,r.result});
            // A first execution is a resource-accounting fact. This is never a
            // novelty, validation or promotion decision, even when behavior differs.
            if(!role.equals("QUALIFICATION_SCREEN")&&("TRAINED".equals(r.result)||"OBSERVED_TRANSITION".equals(r.result)))
                db.execSQL("INSERT INTO "+FIRST+" SELECT ?,?,?,?,?,? WHERE NOT EXISTS(SELECT 1 FROM "+FIRST+" WHERE topology=?)",
                        new Object[]{id.topology,campaign,policy,i,id.kernel,checkpoint,id.topology});
        }
    }
}
