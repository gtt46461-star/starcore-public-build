package com.ethk3.novaonepro.strategyv2;

import java.util.LinkedHashMap;
import java.util.Map;

/**
 * Two clocks, two consumers. Streaming policies only feed a label if it had
 * arrived for the very next decision. Atom replays can rebuild a longer suffix
 * at a later cutoff. Neither path fills gaps by moving the original split.
 * Legacy rows remain available to the isolated controls with no time claim.
 */
public final class CausalRowsR24 {
    public static final String ABI="R24_STREAM_BEFORE_OPEN_5000_V1";
    private final ReplayDatasetR27 data;
    private final int[] starts;
    private final boolean[] eligible;
    private final boolean legacy;
    private final int trainTo, selectTo;
    private final long trainAt, selectAt;
    public final int gaps, delayed, missing;
    CausalRowsR24(ReplayDatasetR27 d) {
        data=d;
        legacy=d.legacyIdentityR31;
        int n=d.size(), g=0, l=0, m=0;
        starts=new int[n];
        eligible=new boolean[n];
        SplitR27 split=n==0?null:SplitR27.of(d,null);
        trainTo=n==0?0:split.trainTo;
        selectTo=n==0?0:split.selectTo;
        trainAt=before(trainTo);
        selectAt=before(selectTo);
        for(int i=0;i<n;i++) {
            if((i&127)==0)ExecutionBudgetR26.poll();
            boolean live=placeholder(i);
            long at=i<trainTo?trainAt:i<selectTo?selectAt:
                    split.isolated()&&i<split.holdoutTo?before(split.endOf(i)):before(n);
            eligible[i]=legacy||live||d.recordedDrawKnownByR341(i,at);
            if(i==0)continue;
            if(!d.consecutive(i,1)){g++;starts[i]=i;continue;}
            if(!legacy&&!d.recordedDrawKnownByR341(i-1,before(i))) {
                starts[i]=i;
                if(d.knownAtR31[i-1]<=0||before(i)<=0)m++;else l++;
            } else starts[i]=starts[i-1];
        }
        gaps=g;delayed=l;missing=m;
    }
    boolean placeholder(int i){
        return i==data.size()-1&&!data.provenanceRecordedR31[i]&&"PLACEHOLDER".equals(data.issues[i]);
    }
    long before(int i) {
        if(i<data.size()&&!placeholder(i))return data.openTimeR31[i]>5000?data.openTimeR31[i]-5000:-1;
        if(i==data.size()&&i>0&&placeholder(i-1))i--;
        if(i==0)return -1;
        long open=data.openTimeR31[i-1];
        return open>0&&open<=Long.MAX_VALUE-55000?open+55000:-1;
    }
    public boolean feedsNext(int row){return row+1<starts.length&&starts[row+1]<=row;}
    public boolean label(int row){return eligible[row];}
    public int depth(int row){return row-starts[row];}
    public boolean consecutive(int row,int lag){return lag>=0&&depth(row)>=lag;}
    public boolean reset(int row){return starts[row]==row;}
    public int available(int row,int window){return Math.min(window,depth(row));}
    /** Identity for an individual as-of frame. No current number, future draw,
     * later role, snapshot hash or later label is used as feature entropy. */
    public Window window(int target,int requested,long decision,String parameters) {
        if(target<0||target>=data.size()||requested<=0||requested>10000||
            decision<=0||decision>before(target)||parameters==null||parameters.isEmpty()||data.rejectedRows!=0)
            throw new IllegalArgumentException("R24_INVALID_WINDOW");
        int start=target, seen=0;
        String reason="LIMIT";
        for(int i=target-1;i>=0&&i>=target-requested;i--){
            if((i&63)==0)ExecutionBudgetR26.poll();
            boolean known=data.recordedDrawKnownByR341(i,decision);
            if(known)seen++;
            if(i!=start-1)continue;
            if(data.ordinals[i]+1!=data.ordinals[start])reason="GAP";
            else if(!known)reason="UNKNOWN_OR_LATE";
            else start=i;
        }
        if(start==0&&target<requested)reason="START";
        StringBuilder key=new StringBuilder(ABI).append('|').append(parameters.length()).append(':').append(parameters)
            .append('|').append(data.ordinals[target]).append('|').append(decision).append('|').append(requested);
        for(int i=start;i<target;i++)addRow(key,i);
        return new Window(requested,seen,target-start,start==target?null:data.issues[target-1],reason,StatsR27.sha256(key.toString()));
    }
    public static final class Window {
        public final int requested,visible,contiguous;
        public final String lastIssue,stop,identity;
        Window(int requested,int visible,int contiguous,String lastIssue,String stop,String identity) {
            this.requested=requested;this.visible=visible;this.contiguous=contiguous;
            this.lastIssue=lastIssue;this.stop=stop;this.identity=identity;
        }
    }
    private void addRow(StringBuilder b,int i) {
        b.append('|').append(data.issues[i]).append(':').append(data.ordinals[i]).append(':')
         .append(data.openTimeR31[i]).append(':').append(data.knownAtR31[i]).append(':')
         .append(data.readerAbiR31[i]).append(':').append(data.knowledgeScopeR31[i]);
        for(int v:data.draws[i])b.append((char)('a'+v-1));
    }
    /** Training cohort identity for probe comparisons, separate from storage envelope. */
    String cohort(int to,long asOf) {
        if(to<1||to>data.size())throw new IllegalArgumentException("R24_BAD_COHORT");
        if(legacy)return data.datasetHash;
        long cutoff=Math.min(before(to),asOf);
        StringBuilder b=new StringBuilder(ABI).append('|').append(to).append('|').append(cutoff);
        for(int i=0;i<to;i++) {
            if((i&63)==0)ExecutionBudgetR26.poll();
            if(data.recordedDrawKnownByR341(i,cutoff))addRow(b,i);
            else b.append("|UNAVAILABLE@").append(data.ordinals[i]);
        }
        return StatsR27.sha256(b.toString());
    }
    public Map<String,Object> report(long capturedAt) {
        Map<String,Object> m=new LinkedHashMap<>();
        m.put("abi",ABI);m.put("source",legacy?"LEGACY_UNRECORDED":"RECORDED_REPLAY");
        m.put("trainTo",trainTo);m.put("selectTo",selectTo);
        m.put("trainCutoff",Math.min(capturedAt,trainAt));m.put("selectCutoff",Math.min(capturedAt,selectAt));
        m.put("gaps",gaps);m.put("streamLateResets",delayed);m.put("streamUnknownResets",missing);
        m.put("trainIdentity",trainTo>0&&!legacy?cohort(trainTo,capturedAt):null);
        m.put("selectionIdentity",selectTo>0&&!legacy?cohort(selectTo,capturedAt):null);
        m.put("futureEvidence",false);
        return m;
    }
}
