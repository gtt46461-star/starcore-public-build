package com.ethk3.novaonepro.strategyv2;

import java.io.*;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.*;
import java.util.function.BooleanSupplier;

/** Candidate source discovery is read-only. A damaged tier cannot hide a verified
 * independent tier. Only the exact recovery owner can admit intake proofs or files. */
final class RecoverySourceR24 {
    final String tier,hash;
    final long length;
    final List<File> blocked;
    private RecoverySourceR24(String tier,String hash,long length,List<File> blocked){
        this.tier=tier;this.hash=hash;this.length=length;
        this.blocked=Collections.unmodifiableList(new ArrayList<>(blocked));
    }
    static void check(BooleanSupplier active)throws InterruptedIOException{
        if(Thread.currentThread().isInterrupted()||!active.getAsBoolean())throw new InterruptedIOException("R24_CAS_VERIFY_YIELD");
    }
    private static MessageDigest digest(){
        try{return MessageDigest.getInstance("SHA-256");}catch(NoSuchAlgorithmException e){throw new AssertionError(e);}
    }
    static long verify(InputStream in,String hash,BooleanSupplier active)throws IOException{
        MessageDigest digest=digest();
        byte[] block=new byte[32768];
        long count=0;
        for(;;){
            check(active);
            int n=in.read(block);
            if(n==-1)break;
            count+=n;
            if(count>ColdCheckpointR324.MAX_RAW)throw new IOException("R24_CAS_SIZE");
            digest.update(block,0,n);
        }
        if(count<1||!hash.equals(hex(digest.digest())))throw new IOException("R24_CAS_HASH");
        return count;
    }
    static String hex(byte[] bytes){
        StringBuilder s=new StringBuilder();
        for(byte b:bytes)s.append(Character.forDigit((b>>4)&15,16)).append(Character.forDigit(b&15,16));
        return s.toString();
    }
    static RecoverySourceR24 find(File root,File intake,String hash,BooleanSupplier active)throws IOException{
        List<File> bad=new ArrayList<>();
        File hot=ColdCheckpointR324.hotFile(root,hash);
        File cold=ColdCheckpointR324.coldFile(root,hash);
        for(File f:new File[]{hot,cold,intake}){
            if(f==null)continue;
            check(active);
            if(!f.getCanonicalFile().equals(f.getAbsoluteFile()))throw new IOException("R24_CAS_PATH");
            if(!f.exists())continue;
            if(!f.isFile())throw new IOException("R24_CAS_NOT_FILE");
            boolean archive=f.equals(cold);
            try(InputStream input=archive?ColdCheckpointR324.openCold(f,hash):new BufferedInputStream(new FileInputStream(f))){
                long size=verify(input,hash,active);
                return new RecoverySourceR24(archive?"COLD":f.equals(hot)?"HOT":"INTAKE",hash,size,bad);
            }catch(InterruptedIOException pause){throw pause;}
            catch(FileNotFoundException moved){if(f.exists())throw moved;}
            catch(IOException failure){
                if(f.equals(intake)&&"R24_CAS_HASH".equals(failure.getMessage()))
                    throw new IOException("EXACT_OLD_HASH_MISMATCH; SOURCE_RETAINED",failure);
                bad.add(f);
            }
        }
        if(bad.isEmpty())throw new FileNotFoundException("NO_EXACT_BYTES_IN_HOT_COLD_OR_RECOVERY_INTAKE; OLD_IDENTITY_PRESERVED");
        throw new IOException("R24_CAS_NO_VALID_COPY_PRESERVED:"+bad.size());
    }
    byte[] read(File root,File intake,BooleanSupplier active)throws IOException{
        File f="COLD".equals(tier)?ColdCheckpointR324.coldFile(root,hash):
                "HOT".equals(tier)?ColdCheckpointR324.hotFile(root,hash):intake;
        if(!f.getCanonicalFile().equals(f.getAbsoluteFile()))throw new IOException("R24_CAS_PATH");
        byte[] body=new byte[(int)length];
        try(InputStream input="COLD".equals(tier)?ColdCheckpointR324.openCold(f,hash):new FileInputStream(f)){
            for(int i=0;i<body.length;){
                check(active);int n=input.read(body,i,Math.min(32768,body.length-i));
                if(n<0)throw new IOException("R24_CAS_SOURCE_SHRANK");
                i+=n;
            }
            if(input.read()!=-1||!hash.equals(hex(digest().digest(body))))throw new IOException("R24_CAS_SOURCE_CHANGED");
        }
        return body;
    }
}
