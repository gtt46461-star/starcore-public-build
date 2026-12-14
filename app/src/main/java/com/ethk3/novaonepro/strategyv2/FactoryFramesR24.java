package com.ethk3.novaonepro.strategyv2;

import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import java.util.*;

/** Oversized compressed factory cells are a tiny manifest plus individually
 * bounded, ordered base64 frames. The parent CAS and frames share the same
 * transaction. Never delete a trial or inflate within the writer. */
final class FactoryFramesR24 {
    static final String PANEL="r24-factory-frame",FORMAT="R24_FACTORY_GZIP_FRAMES_1";
    static final int FRAME=384*1024,COMPRESSED_MAX=2*1024*1024,ENCODED_MAX=4*((COMPRESSED_MAX+2)/3);
    static final int PARTS=(ENCODED_MAX+FRAME-1)/FRAME;
    static void split(Map<String,Object> record,List<String> frames,String payload){
        if(payload.length()>ENCODED_MAX||!frames.isEmpty())throw new IllegalArgumentException("R24_FACTORY_FRAME_BOUND");
        List<String> hashes=new ArrayList<>();
        for(int i=0;i<payload.length();i+=FRAME){
            String part=payload.substring(i,Math.min(i+FRAME,payload.length()));
            hashes.add(StatsR27.sha256(part));frames.add(part);
        }
        record.put("storage",FORMAT);record.put("frameChars",payload.length());record.put("frameDigests",hashes);
    }
    static String original(ResearchWriteQueueR27.Batch batch,String id,String raw,long at){
        return save(batch,id,raw,at,false);
    }
    static String checkpoint(ResearchWriteQueueR27.Batch batch,String id,String raw,long at){
        return save(batch,id,raw,at,true);
    }
    private static String prefix(String id,boolean checkpoint){
        return StatsR27.sha256((checkpoint?"CHECKPOINT/":"TRIAL/")+id)+"/";
    }
    private static String save(ResearchWriteQueueR27.Batch batch,String id,String raw,long at,boolean checkpoint){
        List<String> frames=new ArrayList<>();
        String encoded=raw.length()<120*1024?FactoryStateCodecR31.encode(raw):FactoryStateCodecR31.pack(raw,frames);
        String prefix=prefix(id,checkpoint);
        if(checkpoint)batch.add("DELETE FROM r27_chart_cache WHERE panel_id=? AND key>=? AND key<?",PANEL,prefix,prefix+"~");
        if(!frames.isEmpty()){
            var record=EvidenceContractStoreR31.map(encoded);
            record.put("owner",prefix);encoded=JsonR27.write(record);
            for(int i=0;i<frames.size();i++)
                batch.add("INSERT INTO r27_chart_cache VALUES(?,?,?,?)",PANEL,prefix+i,frames.get(i),at);
        }
        return encoded;
    }
    private static String read(SQLiteDatabase db,String key){
        try(Cursor c=db.rawQuery("SELECT CASE WHEN length(CAST(payload_json AS BLOB))<="+FRAME+
                " THEN payload_json END FROM r27_chart_cache WHERE panel_id=? AND key=?",new String[]{PANEL,key})){
            if(c.moveToFirst()&&!c.isNull(0))return c.getString(0);
            return null;
        }
    }
    static String open(SQLiteDatabase db,ResearchWriteQueueR27.Batch batch,String id,String encoded,boolean checkpoint){
        if(encoded==null||!encoded.contains(FORMAT))return FactoryStateCodecR31.decode(encoded);
        if(encoded.length()>16384)throw new IllegalArgumentException("R24_FACTORY_MANIFEST_BOUND");
        var manifest=EvidenceContractStoreR31.map(encoded);
        String prefix=prefix(id,checkpoint);
        if(!FORMAT.equals(manifest.get("storage"))||!prefix.equals(manifest.get("owner"))||
                !(manifest.get("frameDigests") instanceof List)||!(manifest.get("frameChars") instanceof Long))
            throw new IllegalArgumentException("R24_FACTORY_MANIFEST");
        var hashes=(List<?>)manifest.get("frameDigests");
        long total=(Long)manifest.get("frameChars");
        if(total<=360*1024*4/3||total>ENCODED_MAX||hashes.size()!=(total+FRAME-1)/FRAME||hashes.size()>PARTS)
            throw new IllegalArgumentException("R24_FACTORY_FRAME_COUNT");
        StringBuilder bytes=new StringBuilder((int)total);
        for(int i=0;i<hashes.size();i++){
            String key=prefix+i;
            String frame=read(db,key);
            if(frame==null||frame.length()!=Math.min(FRAME,total-bytes.length())||!StatsR27.sha256(frame).equals(hashes.get(i)))
                throw new IllegalArgumentException("R24_FACTORY_FRAME_HASH");
            if(batch!=null)batch.guardBefore(w->frame.equals(read(w,key))?0:-1);
            bytes.append(frame);
        }
        return FactoryStateCodecR31.unpack(encoded,bytes.toString());
    }
    private FactoryFramesR24(){}
}
