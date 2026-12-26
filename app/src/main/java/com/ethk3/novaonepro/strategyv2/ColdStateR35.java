package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbStore;
import java.io.IOException;
import java.io.OutputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.Arrays;
import java.util.Base64;

/** A content check across the unlocked preparation and the birth transaction.
 * Old in-row states can exceed Android's CursorWindow. A reference stays a
 * reference. Its external artifact is resolved only outside the writer. */
final class ColdStateR35 {
    private static final int CHUNK=128<<10;
    static final String COLUMNS="typeof(p.state),length(p.state),"
            +"CASE WHEN length(p.state)<="+CHUNK+" AND typeof(p.state)='blob' THEN p.state END";
    private final String type;
    private final long size;
    private final byte[] small;
    private final byte[] large;
    private final String original;

    ColdStateR35(SQLiteDatabase db,Cursor c,int column,String kind,String campaign,String id){
        type=c.getString(column);
        size=c.isNull(column+1)?-1:c.getLong(column+1);
        small=c.isNull(column+2)?null:c.getBlob(column+2);
        if("blob".equals(type)&&size>CHUNK&&size<=CheckpointArtifactsR26.MAX_BYTES){
            MessageDigest raw=digest(),encoded=digest();
            try(OutputStream out=Base64.getEncoder().wrap(new OutputStream(){
                public void write(int b){encoded.update((byte)b);}
                public void write(byte[] bytes,int start,int n){encoded.update(bytes,start,n);}
            })){
                stream(db,kind,campaign,id,raw,out);
            }catch(IOException impossible){throw new AssertionError(impossible);}
            large=raw.digest();
            StringBuilder value=new StringBuilder(64);
            for(byte b:encoded.digest())value.append(Character.forDigit((b>>>4)&15,16)).append(Character.forDigit(b&15,16));
            original=value.toString();
        }else {large=null;original=null;}
    }
    private static MessageDigest digest(){
        try{return MessageDigest.getInstance("SHA-256");}
        catch(NoSuchAlgorithmException impossible){throw new AssertionError(impossible);}
    }
    private void stream(SQLiteDatabase db,String kind,String campaign,String id,MessageDigest raw,OutputStream out)
            throws IOException{
        String source="CANDIDATE".equals(kind)?"r26_candidate WHERE policy_hash=?":"r26_expert_experiment WHERE experiment_id=?";
        for(int at=0;at<size;at+=CHUNK){
            ExecutionBudgetR26.poll();
            String sql="SELECT substr(state,CAST(? AS INTEGER),"+CHUNK+") FROM "+source+
                    " AND campaign_id=? AND typeof(state)='blob' AND length(state)=CAST(? AS INTEGER)";
            try(Cursor r=db.rawQuery(sql,new String[]{""+(at+1),id,campaign,Long.toString(size)})){
                if(!r.moveToFirst()||r.isNull(0))throw changed();
                byte[] page=r.getBlob(0);
                if(page.length!=Math.min(size-at,CHUNK)||r.moveToNext())throw changed();
                raw.update(page);
                if(out!=null)out.write(page);
            }
        }
    }
    private static ModelPublicationR31.PublicationDependencyR31 changed(){
        return new ModelPublicationR31.PublicationDependencyR31("R34_COLD_PARENT_CHANGED");
    }
    boolean current(SQLiteDatabase db,Cursor c,int index,String kind,String campaign,String id){
        if(!type.equals(c.getString(index))||size!=(c.isNull(index+1)?-1:c.getLong(index+1)))return false;
        if(large==null)return Arrays.equals(small,c.isNull(index+2)?null:c.getBlob(index+2));
        MessageDigest raw=digest();
        try{stream(db,kind,campaign,id,raw,null);}
        catch(IOException impossible){throw new AssertionError(impossible);}
        return MessageDigest.isEqual(large,raw.digest());
    }
    void requireOriginal(DbStore store,long cursor,String expected)throws IOException{
        if(size<=0){
            if(cursor>0)throw new IOException("R34_COLD_PARENT_ORIGINAL_STATE_MISSING");
            return;
        }
        if(!"blob".equals(type)||size>CheckpointArtifactsR26.MAX_BYTES)
            throw new IOException("R35_COLD_PARENT_ORIGINAL_UNSUPPORTED");
        String observed=original;
        if(large==null){
            if(small==null||small.length!=size)throw new IOException("R34_COLD_PARENT_ORIGINAL_STATE_MISSING");
            observed=LiveStateR26.hash(CheckpointArtifactsR26.resolve(store,small));
        }
        if(!observed.equals(expected))throw new IOException("R34_COLD_PARENT_ORIGINAL_STATE_HASH_MISMATCH");
    }
}
