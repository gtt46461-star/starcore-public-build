package com.ethk3.novaonepro.r952;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.util.Arrays;
import org.robolectric.annotation.Implementation;
import org.robolectric.annotation.Implements;

/** Linux SDK 34 host shadow. This class is outside Android source sets. */
@Implements(className="com.ethk3.novaonepro.StorageCensusSU2$Allocated",isInAndroidSdk=false)
public final class HostBlocks35 {
    static {System.loadLibrary("starcore_host_blocks35");}
    private static native long allocated(byte[] path);
    @Implementation public static long bytes(File file){
        if(file==null)return -1;
        return allocated(file.getAbsolutePath().getBytes(StandardCharsets.UTF_8));
    }
    private static void compare(File file)throws Exception{
        long reference=ShadowReopenR24Host.HostBlocks.bytes(file);
        long direct=bytes(file);
        if(reference!=direct)throw new AssertionError("st_blocks mismatch "+direct+"/"+reference);
    }
    public static void main(String[] args)throws Exception{
        File root=new File(args[0]);
        if(!root.mkdir())throw new IOException("fresh fixture required");
        File f=new File(root,"1 开奖 𐊧"),link=new File(root,"symbolic");
        try{
            compare(root);compare(f);
            try(RandomAccessFile io=new RandomAccessFile(f,"rw")){
                compare(f);
                io.seek(1<<23);io.write(3);io.getFD().sync();
                compare(f);long sparse=bytes(f);
                Files.createSymbolicLink(link.toPath(),f.toPath());
                compare(link);
                byte[] page=new byte[65536];Arrays.fill(page,(byte)37);
                io.seek(0);io.write(page);io.getFD().sync();
                compare(f);
                if(bytes(f)<=sparse)throw new AssertionError("stale block count");
                io.setLength(0);io.getFD().sync();compare(f);
            }
            Files.delete(f.toPath());
            compare(link);compare(f);
            if(bytes(new File(root,"bad\0name"))!=-1L)throw new AssertionError("NUL");
            System.out.println("R35_HOST_BLOCKS_PARITY matched=9 stale=0 NUL_REFUSED");
        }finally{
            Files.deleteIfExists(link.toPath());
            Files.deleteIfExists(f.toPath());
            Files.delete(root.toPath());
        }
    }
}
