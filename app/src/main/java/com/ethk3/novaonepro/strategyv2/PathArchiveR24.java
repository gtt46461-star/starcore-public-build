package com.ethk3.novaonepro.strategyv2;

import android.database.sqlite.SQLiteDatabase;
import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.HistoricalDrawImportEngine;
import com.ethk3.novaonepro.TargetIssueResolver;
import java.io.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import static com.ethk3.novaonepro.strategyv2.MotionWordR24.*;

/**
 * Descriptive training source only. Its rows never enter replay, action
 * denominators, qualification or settlement. A published CSV only has a
 * publication clock: it can teach a relation AFTER its publication; it
 * cannot be scored as a prediction back when its historical draws occurred.
 */
final class PathArchiveR24 {
    static final int MAX=10000,SEED_BYTES=1710080;
    static final String SEED="f2c22c332cf43a573d77be4484b3cfa42db5251188d2558545d0baee9e112acd";
    static final String BUILT="BUNDLED_RESEARCH_ONLY",PUBLISHED="PUBLISHED_RESEARCH_ONLY",RECENT="TRAIN_PREFIX";
    final int n;
    final long[] ordinal,opened,known;
    final int[] first;
    final byte[] forward,reverse;
    final String provenance,identity;
    int gaps,late;
    private PathArchiveR24(int size,String source,String digest){
        check(size>0&&size<=MAX);n=size;provenance=source;identity=digest;
        forward=new byte[n*K];reverse=new byte[n*K];first=new int[n];
        ordinal=new long[n];known=new long[n];opened=new long[n];
    }
    private void add(int t,long ord,long when,long learned,int[] previous,int[] draw,int[] slots){
        boolean retrospective=PUBLISHED.equals(provenance);
        check(ord>0&&ReplayDatasetR27.legal(draw)&&learned>0&&(retrospective||when>5000&&learned>=when)
                &&(t==0||ord>ordinal[t-1]&&(retrospective||when>opened[t-1])));
        ordinal[t]=ord;opened[t]=when;known[t]=learned;
        if(t==0||ord!=ordinal[t-1]+1){
            first[t]=t;if(t!=0)gaps++;return;
        }
        if(!retrospective&&known[t-1]>when-5000)late++;
        first[t]=first[t-1];order(previous,slots);
        for(int j=0;j<K;j++){
            int x=slots[draw[j]-1];
            forward[t*K+j]=(byte)x;reverse[t*K+x]=(byte)j;
        }
    }
    // Require every endpoint of a movement to have been known before
    // the query. Gaps break paths regardless of window width.
    boolean visible(int t,int k){
        return k>first[t]&&k<t&&(PUBLISHED.equals(provenance)||
                known[k]<=opened[t]-5000&&known[k-1]<=opened[t]-5000);
    }
    boolean witness(int t,long cutoff){
        if(t<=first[t]||known[t]>cutoff||known[t-1]>cutoff)return false;
        return PUBLISHED.equals(provenance)||known[t-1]<=opened[t]-5000;
    }
    boolean path(int t,int word,int[] result){
        identity(result);
        for(int w=word;w!=0;w>>>=7){
            int c=w&127,k=t-lag(c);
            if(!visible(t,k))return false;
            byte[] map=(c&64)==0?forward:reverse;
            for(int j=0;j<K;j++)result[j]=map[k*K+result[j]];
        }
        return true;
    }
    boolean before(long firstTrain,long cutoff){
        if(ordinal[n-1]>=firstTrain||cutoff<=0)return false;
        for(long at:known)if(at>=cutoff)return false;
        return true;
    }
    int lower(int length){
        long begin=ordinal[n-1]-length+1;
        int i=Arrays.binarySearch(ordinal,begin);
        return i<0?~i:i;
    }
    // No uncompressed file or full row list is retained in memory. A
    // source becomes usable only after the exact decompressed byte
    // count, SHA-256, all issue coordinates and the final row agree.
    private static java.security.MessageDigest sha(){
        try{return java.security.MessageDigest.getInstance("SHA-256");}
        catch(java.security.NoSuchAlgorithmException unavailable){throw new IllegalStateException(unavailable);}
    }
    private static String hex(java.security.MessageDigest h){
        StringBuilder text=new StringBuilder(64);
        for(byte x:h.digest())text.append(Character.forDigit((x>>4)&15,16)).append(Character.forDigit(x&15,16));
        return text.toString();
    }
    private static final class VerifiedReader extends FilterInputStream {
        private final java.security.MessageDigest h=sha();
        private int used,column;
        VerifiedReader(InputStream in){super(in);}
        @Override public int read(byte[] b,int offset,int count)throws IOException{
            if(count==0)return 0;
            int n=super.read(b,offset,Math.min(count,SEED_BYTES+1-used));
            if(n<0)return -1;
            if(n==0||(used+=n)>SEED_BYTES)throw new IOException("R24_LONG_ARCHIVE");
            h.update(b,offset,n);
            for(int j=offset;j<offset+n;j++){
                if(b[j]==10||b[j]==13)column=0;
                else if(++column>1024)throw new IOException("R24_ARCHIVE_RECORD_LENGTH");
            }
            return n;
        }
        @Override public int read()throws IOException{
            byte[] b=new byte[1];
            return read(b,0,1)<0?-1:(b[0]&255);
        }
        void complete()throws IOException{
            if(used!=SEED_BYTES||!SEED.equals(hex(h)))throw new IOException("R24_ARCHIVE_IDENTITY");
        }
    }
    static PathArchiveR24 seed(InputStream in)throws IOException{
        var stream=new VerifiedReader(in);
        var archive=new PathArchiveR24(HistoricalDrawImportEngine.EXPECTED_SEED_ROWS,BUILT,SEED);
        try(var reader=new BufferedReader(new InputStreamReader(stream,StandardCharsets.UTF_8))){
            if(reader.readLine()==null)throw new IOException("R24_SHORT_ARCHIVE");
            int[] prev=null,slots=new int[K];
            for(int t=0;t<archive.n;t++){
                if((t&63)==0)CooperativeContinuationR26.poll();
                String line=reader.readLine();
                try{
                    var r=HistoricalDrawImportEngine.readResearchSeedR24(line);
                    if(r==null||!TargetIssueResolver.isValid(r.issue)||
                            t==0&&!r.issue.equals(HistoricalDrawImportEngine.FIRST_SEED_ISSUE)||
                            t==archive.n-1&&!r.issue.equals(HistoricalDrawImportEngine.LAST_SEED_ISSUE))
                        throw new IOException("R24_ARCHIVE_ROW");
                    archive.add(t,TargetIssueResolver.sequenceOrdinalSU1(r.issue),r.openTime,r.fetchTime,prev,r.numbers,slots);
                    prev=r.numbers;
                }catch(IllegalArgumentException invalid){throw new IOException("R24_ARCHIVE_ROW",invalid);}
            }
            if(reader.readLine()!=null)throw new IOException("R24_LONG_ARCHIVE");
            stream.complete();
        }
        return archive;
    }
    private PathArchiveR24(PathArchiveR24 a,String hash){
        n=a.n;provenance=a.provenance;identity=hash;
        ordinal=a.ordinal;opened=a.opened;known=a.known;first=a.first;
        forward=a.forward;reverse=a.reverse;gaps=a.gaps;late=a.late;
    }
    interface RowStream {ReplayDatasetR27.Row next();}
    static PathArchiveR24 published(List<ReplayDatasetR27.Row> rows,long firstTrain,long cutoff){
        var cursor=rows.listIterator(rows.size());
        return published(rows.size(),cursor::previous,firstTrain,cutoff);
    }
    static PathArchiveR24 published(int size,RowStream stream,long firstTrain,long cutoff){
        if(size<1000||size>MAX)return null;
        int[] slots=new int[K],prev=null;
        var h=sha();h.update("R24_EARLY_CSV".getBytes(StandardCharsets.UTF_8));
        var out=new PathArchiveR24(size,PUBLISHED,null);
        long last=0;
        for(int t=0;t<size;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            var r=stream.next();
            if(r==null||r.knownAt<=0||r.knownAt>=cutoff||r.ordinal>=firstTrain||r.ordinal<=last||
                    !"IMPORT_APP_PUBLISHED".equals(r.knowledgeScope)||!r.provenanceRecorded||
                    !ReplayDatasetR27.READER_ABI_R31.equals(r.readerAbi)||!ReplayDatasetR27.legal(r.numbers))return null;
            h.update(("|"+r.ordinal+"/"+r.knownAt+"/"+Arrays.toString(r.numbers)).getBytes(StandardCharsets.UTF_8));
            out.add(t,r.ordinal,-1,r.knownAt,prev,r.numbers,slots);
            prev=r.numbers;last=r.ordinal;
        }
        return new PathArchiveR24(out,hex(h));
    }
    static PathArchiveR24 published(SQLiteDatabase db,long firstTrain,long cutoff){
        String sql="SELECT issue,ordinal,numbers,known_at FROM (SELECT issue,ordinal,numbers,known_at FROM "+
                HistoryImportR27.publishedRowsSqlR31()+" WHERE status='IMPORTED' AND issue<? ORDER BY issue DESC LIMIT "+
                MAX+") ORDER BY issue ASC";
        String firstIssue=TargetIssueResolver.fromSequenceOrdinalSU1(firstTrain);
        try(var cursor=db.rawQuery(sql,new String[]{firstIssue})){
            var a=published(cursor.getCount(),()->cursor.moveToNext()?HistoryImportR27.importedRowR24(cursor):null,
                    firstTrain,cutoff);
            if(a!=null)check(!cursor.moveToNext());
            return a;
        }
    }
    // Only the unsealed train partition. Never traverse withheld labels.
    static PathArchiveR24 train(ReplayDatasetR27 d,int from,int to,long cutoff){
        if(from<0||to>d.size()||to-from<100||d.legacyIdentityR31||cutoff<=0)return null;
        ReplayEvaluatorR27.checkEvolutionRangeR30(to);
        int usable=0;long prior=0;
        for(int i=from;i<to;i++){
            if(!d.recordedDrawKnownByR341(i,cutoff))continue;
            if(d.openTimeR31[i]<=prior||d.openTimeR31[i]<=5000)return null;
            prior=d.openTimeR31[i];usable++;
        }
        if(usable<100)return null;
        var a=new PathArchiveR24(usable,RECENT,d.datasetHash);
        int[] slots=new int[K],prev=null;int n=0;
        for(int t=from;t<to;t++){
            if((t&127)==0)CooperativeContinuationR26.poll();
            if(!d.recordedDrawKnownByR341(t,cutoff))continue;
            a.add(n++,d.ordinals[t],d.openTimeR31[t],d.knownAtR31[t],prev,d.draws[t],slots);
            prev=d.draws[t];
        }
        return a;
    }
    interface Source {PathArchiveR24 load(long start,long cutoff)throws IOException;}
    static final class Reader implements Source {
        final DbStore store;
        final SQLiteDatabase db;
        Reader(DbStore store,SQLiteDatabase db){this.store=store;this.db=db;}
        public PathArchiveR24 load(long start,long cutoff)throws IOException{
            // No data from the live draws table. The older import has
            // its own bound even when the phone's hot table is full.
            if(HistoryImportR27.publicationSchemaReadyReadOnlyR31(db)){
                var archive=published(db,start,cutoff);
                if(archive!=null)return archive;
            }
            if(start<=TargetIssueResolver.sequenceOrdinalSU1(HistoricalDrawImportEngine.LAST_SEED_ISSUE))return null;
            try(InputStream in=HistoricalDrawImportEngine.openResearchSeedR24(store.contextForR26())){
                PathArchiveR24 a=seed(in);
                return a.before(start,cutoff)?a:null;
            }
        }
    }
}
