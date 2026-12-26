package com.ethk3.novaonepro;

import android.app.ActivityManager;
import android.content.Context;
import android.os.Build;
import java.nio.ByteBuffer;
import java.util.*;
import java.util.zip.CRC32;

/** Prior OS exit rows have no release ID. From API 30 the OS can carry
 * 128 bytes supplied by the affected process. No provider data is stored. */
final class ProcessExitR35 {
    private static final int MAGIC=0x53333501;
    private ProcessExitR35(){}
    private static void append(ByteBuffer out,String hex,int n){
        if(hex==null||hex.length()!=2*n||!hex.matches("[0-9a-f]+"))throw new IllegalArgumentException("R35_EXIT_ID");
        for(int i=0;i<n;i++)out.put((byte)Integer.parseInt(hex.substring(i*2,i*2+2),16));
    }
    private static String take(ByteBuffer in,int n){
        StringBuilder out=new StringBuilder(n*2);
        for(int i=0;i<n;i++){
            byte b=in.get();out.append(Character.forDigit(b>>>4&15,16)).append(Character.forDigit(b&15,16));
        }
        return out.toString();
    }
    static byte[] encode(RuntimeObservationScopeR341 owner,int pid,String process){
        if(!owner.identified()||owner.sqlWatermark!=null||pid<1||process==null||process.isEmpty())
            throw new IllegalArgumentException("R35_EXIT_SCOPE");
        ByteBuffer out=ByteBuffer.allocate(128);
        out.putInt(MAGIC).putInt(pid).putLong(owner.sampleWallAt).putLong(owner.sampleMonoAt);
        append(out,owner.releaseId,32);append(out,owner.sourceCommit,20);
        append(out,V51ChecksumEngine.sha256(owner.bootId).substring(0,32),16);
        append(out,owner.processEpoch,12);
        UUID db=UUID.fromString(owner.databaseIdentity);
        out.putLong(db.getMostSignificantBits()).putLong(db.getLeastSignificantBits());
        append(out,V51ChecksumEngine.sha256(process).substring(0,8),4);
        CRC32 crc=new CRC32();crc.update(out.array(),0,124);out.putInt((int)crc.getValue());
        return out.array();
    }
    static Map<String,Object> decode(byte[] raw,int pid,String process,long exit){
        if(raw==null||raw.length!=128||pid<=0||process==null||process.isEmpty())return null;
        ByteBuffer in=ByteBuffer.wrap(raw);
        CRC32 crc=new CRC32();crc.update(raw,0,124);
        if((int)crc.getValue()!=in.getInt(124)||in.getInt()!=MAGIC||in.getInt()!=pid)return null;
        long wall=in.getLong(),mono=in.getLong();
        if(wall<=0||mono<0||wall>exit)return null;
        Map<String,Object> result=new LinkedHashMap<>();
        result.put("source","APPLICATION_EXIT_INFO_PROCESS_STATE_SUMMARY_R35");
        result.put("boundWallMs",wall);result.put("boundElapsedMs",mono);
        result.put("releaseId",take(in,32));result.put("sourceCommit",take(in,20));
        result.put("bootSha256Prefix",take(in,16));result.put("processEpoch",take(in,12));
        result.put("databaseIdentity",new UUID(in.getLong(),in.getLong()).toString());
        if(!take(in,4).equals(V51ChecksumEngine.sha256(process).substring(0,8)))return null;
        return result;
    }
    static String install(Context app,RuntimeObservationScopeR341 scope){
        if(Build.VERSION.SDK_INT<30)return "UNAVAILABLE_BELOW_API_30";
        try{
            ActivityManager am=(ActivityManager)app.getSystemService(Context.ACTIVITY_SERVICE);
            if(am==null)return "UNKNOWN_ACTIVITY_MANAGER";
            am.setProcessStateSummary(encode(scope,android.os.Process.myPid(),android.app.Application.getProcessName()));
            return "SUBMITTED_TO_SYSTEM_AWAITING_EXIT_READBACK";
        }catch(RuntimeException unavailable){return "UNAVAILABLE_"+unavailable.getClass().getSimpleName();}
    }
}
