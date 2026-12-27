package com.ethk3.novaonepro;

import java.io.BufferedOutputStream;
import java.io.ByteArrayOutputStream;
import java.io.DataOutputStream;
import java.io.IOException;
import java.io.OutputStream;
import java.util.zip.Deflater;
import java.util.zip.GZIPOutputStream;

/** Only for new R36 encodings. Previously persisted bytes and their recorded
 * digests are always read as issued. Both writers use the same gzip envelope.
 * Retry the original compression level only for an oversized representation. */
final class SnapshotDeflateR35 extends GZIPOutputStream {
    private SnapshotDeflateR35(OutputStream target,int level)throws IOException{
        super(target,32768);
        if(level!=Deflater.DEFAULT_COMPRESSION)def.setLevel(level);
    }
    interface Fields { void write(DataOutputStream out)throws Exception; }
    private static final class Limit extends IOException {
        Limit(int length){super("SNAPSHOT_TOO_LARGE:"+length);}
    }
    private static final class Bounded extends OutputStream {
        final ByteArrayOutputStream bytes;
        final int limit;
        Bounded(int limit){
            this.limit=limit;
            bytes=new ByteArrayOutputStream(Math.min(limit,65536));
        }
        private void capacity(int n)throws Limit{
            if(n>limit-bytes.size())throw new Limit(bytes.size()+n);
        }
        @Override public void write(byte[] block,int offset,int length)throws IOException{
            capacity(length);
            bytes.write(block,offset,length);
        }
        @Override public void write(int b)throws IOException{
            capacity(1);
            bytes.write(b);
        }
    }
    private static byte[] encode(Fields fields,int level,int limit)throws Exception{
        Bounded target=new Bounded(limit);
        try(var zip=new SnapshotDeflateR35(target,level);
                var out=new DataOutputStream(new BufferedOutputStream(zip,65536))){
            fields.write(out);
        }
        return target.bytes.toByteArray();
    }
    // Package-visible bound is for tests of the fallback and failure boundary.
    // The production caller always supplies the original schema maximum.
    static byte[] compressed(Fields fields,int limit)throws Exception{
        if(limit<20||limit>AppConfig.R36_SNAPSHOT_MAX_BYTES)throw new IllegalArgumentException("R35_SNAPSHOT_BOUND");
        try{return encode(fields,3,limit);}
        catch(Limit larger){
            try{return encode(fields,Deflater.DEFAULT_COMPRESSION,limit);}
            catch(Limit full){throw new IllegalStateException(full.getMessage(),full);}
        }
    }
}
