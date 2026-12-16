package com.ethk3.novaonepro.r952;

import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.ethk3.novaonepro.r952.HistoricalTrainingReceiptCP12.*;

/** One feature page, one reader. No models, predictions, open files or
 * authorization are cached. The hash and lock are reacquired for every row. */
final class BoundReceiptR24 {
    private String verified, greatest;
    private long next;
    private final byte[] chunk = new byte[8192];
    private byte[] line = new byte[4096];
    private int start, limit;
    private long position;

    static final class Match {
        final Map<String,Object> fields;
        final String canonical;
        Match(Map<String,Object> fields,String canonical) {
            this.fields=fields;
            this.canonical=canonical;
        }
    }

    Match find(File root,Map<String,Object> ref,String target,long drawAt,String manifest)throws IOException {
        String hash=str(ref,"hash");
        long bytes=number(ref,"byteCount");
        try (TrainingCasCP12.LockedFile file=TrainingCasCP12.open(root,hash,TrainingCasCP12.BOUND_SUFFIX);
             InputStream in=file.open()) {
            need(file.bytes==bytes,"TRAIN_BOUND_FILE_SIZE");
            // Skip only a prefix already parsed on this exact SHA whose
            // *every* target sorts before this request. Even unordered rows
            // and duplicates retain first-match semantics.
            boolean reuse=hash.equals(verified)&&greatest.compareTo(target)<0;
            position=0;
            start=limit=0;
            if(reuse) {
                while(position<next) {
                    long n=in.skip(next-position);
                    if(n<=0||n>next-position)throw new IOException("TRAIN_BOUND_SEEK");
                    position+=n;
                }
            } else need("SCBIND1".equals(read(in)),"TRAIN_BOUND_FILE_MAGIC");
            String max=reuse?greatest:null;
            for(String raw;(raw=read(in))!=null;) {
                Map<String,Object> row=StrictCanonicalJson.readContextObject(raw);
                String issue=str(row,"target");
                if(max==null||issue.compareTo(max)>0)max=issue;
                if(!target.equals(issue))continue;
                need(number(row,"drawAt")==drawAt&&str(row,"manifestHash").equals(manifest),"TRAIN_BOUND_TARGET_CAS");
                need(StrictCanonicalJson.writeContext(row).equals(raw),"TRAIN_BOUND_NONCANONICAL");
                verified=hash;
                greatest=max;
                next=position;
                return new Match(row,raw);
            }
            return null;
        }
    }

    // Byte offsets count consumed data only, never a buffered read-ahead.
    String read(InputStream in)throws IOException {
        int size=0;
        for(;;) {
            if(start==limit) {
                start=0;
                limit=in.read(chunk);
                if(limit<0) {
                    limit=0;
                    need(size==0,"TRAIN_BOUND_TRUNCATED_LINE");
                    return null;
                }
                if(limit==0)throw new IOException("TRAIN_BOUND_STALLED");
            }
            int end=start;
            while(end<limit&&chunk[end]!='\n')end++;
            int n=end-start;
            need(n<=MAX_LINE-size,"TRAIN_BOUND_LINE_SIZE");
            if(size+n>line.length)line=Arrays.copyOf(line,Math.min(MAX_LINE,Math.max(size+n,2*line.length)));
            System.arraycopy(chunk,start,line,size,n);
            size+=n;
            position+=n;
            start=end;
            if(start==limit)continue;
            start++;
            position++;
            String value=new String(line,0,size,StandardCharsets.UTF_8);
            byte[] encoded=value.getBytes(StandardCharsets.UTF_8);
            need(size==encoded.length,"TRAIN_BOUND_UTF8");
            for(int i=0;i<size;i++)need(line[i]==encoded[i],"TRAIN_BOUND_UTF8");
            return value;
        }
    }
}
