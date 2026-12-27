package com.ethk3.novaonepro.r952;

import com.ethk3.novaonepro.DbStore;
import com.ethk3.novaonepro.Models;
import com.ethk3.novaonepro.TargetIssueResolver;
import com.ethk3.novaonepro.V51ChecksumEngine;
import java.util.*;

/** Fixed history identity. The public legacy List API returns defensive Draw copies. */
public final class PITSnapshotContractR952 {
    public final String targetIssue,snapshotHash,firstIssue,lastIssue;
    public final List<Models.Draw> history;
    // One big-endian record per visible issue, owned by this immutable snapshot.
    // Absolute reads do not share a mutable cursor across workers. Hash a slice
    // directly rather than serializing and parsing the same issues for each matrix.
    static final int RECORD_BYTES_R24=34;
    private final String[] matrixIssues;
    // Snapshot-owned strings never alias a caller's mutable Draw. Share only the
    // verified length, never a timestamp, qualification, target or model result.
    // Zero means not inspected. Any concurrent first scans are equivalent.
    private volatile int verifiedPrefixLengthR24;
    private int contiguousRowsR24(){
        int length=verifiedPrefixLengthR24;
        if(length!=0)return length;
        length=1;
        while(length<matrixIssues.length
                &&TargetIssueResolver.exact(matrixIssues[length],matrixIssues[length-1]).valid)length++;
        verifiedPrefixLengthR24=length;
        return length;
    }
    private final byte[] records;
    private final java.nio.ByteBuffer clock;
    String issueAtR24(int i){return matrixIssues[i];}
    long openAtR24(int i){return clock.getLong(i*RECORD_BYTES_R24+8);}
    int numberAtR24(int i,int position){return records[RECORD_BYTES_R24*i+24+position-1];}
    String visiblePrefixR24(int required,long end){
        if(required<1||required>matrixIssues.length||required>5000)throw new IllegalArgumentException("WAIT_MATRIX_HISTORY");
        MatrixWarmR24.check(end);
        String digest=MatrixProjectionCP12.bytesHash(records,required*RECORD_BYTES_R24);
        MatrixWarmR24.check(end);
        return digest;
    }
    private PITSnapshotContractR952(String target,ArrayList<Models.Draw> rows,String hash) {
        targetIssue=target;snapshotHash=hash;
        firstIssue=rows.get(rows.size()-1).issue;lastIssue=rows.get(0).issue;
        final int count=rows.size();
        matrixIssues=new String[count];records=new byte[count*RECORD_BYTES_R24];
        java.nio.ByteBuffer packed=java.nio.ByteBuffer.wrap(records);
        for(int i=0;i<count;i++){
            Models.Draw row=rows.get(i);
            matrixIssues[i]=row.issue;
            packed.putLong(Long.parseLong(row.issue)).putLong(row.openTime).putLong(row.fetchTime);
            for(int n=0;n<10;n++)packed.put((byte)row.numbers[n]);
        }
        clock=packed.asReadOnlyBuffer();
        history=Collections.unmodifiableList(new AbstractList<Models.Draw>() {
            public Models.Draw get(int i){
                if(i<0||i>=count)throw new IndexOutOfBoundsException();
                Models.Draw row=new Models.Draw();
                row.issue=matrixIssues[i];row.openTime=openAtR24(i);row.fetchTime=clock.getLong(i*RECORD_BYTES_R24+16);
                row.sourceLine="";
                for(int n=0;n<10;n++)row.numbers[n]=numberAtR24(i,n+1);
                return row;
            }
            public int size(){return count;}
        });
    }
    public static PITSnapshotContractR952 capture(DbStore store,String target,int lookback) {
        if(store==null||!TargetIssueResolver.isValid(target))throw new IllegalArgumentException("R952_PIT_INPUT");
        if(store.getDrawByIssue(target)!=null)throw new IllegalStateException("R952_POST_DRAW_FREEZE_REJECTED");
        List<Models.Draw> loaded=store.getDrawsBeforeIssue(target,Math.max(20,Math.min(5000,lookback)));
        if(loaded==null)throw new IllegalStateException("R952_PIT_HISTORY_UNAVAILABLE");
        ArrayList<Models.Draw> valid=new ArrayList<Models.Draw>();
        for(Models.Draw row:loaded) {
            if(row==null||!row.isValid()||row.dirty!=0)continue;
            if(row.issue.compareTo(target)>=0)throw new IllegalStateException("R952_PIT_SOURCE_NOT_BEFORE_TARGET");
            valid.add(row);
        }
        return prepare(target,valid,null);
    }
    /** Replay checks the original frozen hash; it never asks the current DB whether target is drawn. */
    public static PITSnapshotContractR952 fromFrozenHistory(String target,List<Models.Draw> source,String expectedHash) {
        if(expectedHash==null||!expectedHash.matches("[0-9a-f]{64}"))throw new IllegalArgumentException("FROZEN_PIT_HASH");
        return prepare(target,source,expectedHash);
    }
    private static PITSnapshotContractR952 prepare(String target,List<Models.Draw> source,String expectedHash) {
        if(!TargetIssueResolver.isValid(target)||source==null||source.size()<20||source.size()>5000)
            throw new IllegalArgumentException("FROZEN_PIT_BOUND");
        ArrayList<Models.Draw> rows=new ArrayList<Models.Draw>(source.size());
        for(Models.Draw sourceRow:source) {
            if(sourceRow==null)throw new IllegalArgumentException("FROZEN_PIT_INVALID");
            Models.Draw row=copyDraw(sourceRow);
            if(!row.isValid()||row.dirty!=0||!TargetIssueResolver.isValid(row.issue)||row.issue.compareTo(target)>=0)
                throw new IllegalArgumentException("FROZEN_PIT_INVALID");
            rows.add(row);
        }
        Collections.sort(rows,new Comparator<Models.Draw>(){public int compare(Models.Draw a,Models.Draw b){return b.issue.compareTo(a.issue);}});
        StringBuilder text=new StringBuilder(32+43*rows.size()).append("R958_PIT_V2|").append(target);String previous=null;
        for(Models.Draw row:rows){
            if(row.issue.equals(previous))throw new IllegalArgumentException("R958_PIT_DUPLICATE_SOURCE");
            text.append('|').append(row.issue).append(':');row.appendNumbersR24(text);previous=row.issue;
        }
        String hash=V51ChecksumEngine.sha256(text.toString());
        if(expectedHash!=null&&!hash.equals(expectedHash))throw new IllegalArgumentException("FROZEN_PIT_HASH");
        return new PITSnapshotContractR952(target,rows,hash);
    }
    /** R27.3: the newest run of consecutive draws (at least 20), newest first. A fresh install back-fills history with
     * provider gaps; requiring all 5000 rows to be consecutive failed every SU1 frame (HISTORY_SEQUENCE_GAP) and
     * quarantined incumbent-forecast on device. Deterministic for a given history, so preparation and freeze agree. */
    public PITSnapshotContractR952 newestContiguous() {
        int k=contiguousRowsR24();
        if(k==history.size()||k<20)return this;
        return prepare(targetIssue,new ArrayList<Models.Draw>(history.subList(0,k)),null);
    }
    /** Research lookups may overfetch to the shared 5000-row bound. Exclude
     * everything before a gap. The model's declared support is still mandatory.
     * Never use this operation to change a previously sealed replay. */
    public PITSnapshotContractR952 graphHistoryR35(int required) {
        if(required<0||required>5000)throw new IllegalArgumentException("FROZEN_PIT_BOUND");
        PITSnapshotContractR952 visible=newestContiguous();
        visible.requireConsecutive();
        if(visible.history.size()<required)throw new IllegalArgumentException("INSUFFICIENT_HISTORY");
        return visible;
    }
    /** The whole bound analysis source must verify, including rows outside
     * the primitive's window. No reconstruction from the current draws table. */
    public static PITSnapshotContractR952 liveHistoryR35(String target,List<Models.Draw> source,int required) {
        if(required<0||required>5000||source==null||source.size()<Math.max(24,required))
            throw new IllegalArgumentException("INSUFFICIENT_HISTORY");
        PITSnapshotContractR952 visible=prepare(target,source,null);
        visible.requireConsecutive();
        return visible;
    }
    /** Modern temporal atoms require contiguous support and the immediately previous draw. */
    private volatile boolean checkedRunR35;
    public void requireConsecutive() {
        if(checkedRunR35)return;
        if(!TargetIssueResolver.exact(lastIssue,targetIssue).valid)throw new IllegalArgumentException("PIT_TARGET_GAP");
        if(contiguousRowsR24()!=matrixIssues.length)throw new IllegalArgumentException("HISTORY_SEQUENCE_GAP");
        checkedRunR35=true;
    }
    private static Models.Draw copyDraw(Models.Draw source){
        int[] numbers=source.numbers;
        if(numbers==null||numbers.length!=10)throw new IllegalArgumentException("FROZEN_PIT_INVALID");
        Models.Draw copy=new Models.Draw();copy.issue=source.issue;copy.openTime=source.openTime;
        copy.fetchTime=source.fetchTime;copy.dirty=source.dirty;copy.numbers=Arrays.copyOf(numbers,10);
        // Provider rawJson/sourceLine are not PIT features and must not pin unbounded payloads.
        copy.rawJson="";copy.sourceLine="";return copy;
    }
}
