package com.ethk3.novaonepro;

import java.util.*;

/**
 * R3.6.4 live-analysis history policy.
 *
 * <p>The 240-row value is a frozen upper bound, never a warm-up threshold. A fresh install first
 * receives only five rows from the latest endpoint. The history owner supplies the missing
 * contiguous suffix before the analysis owner can freeze its input.
 */
public final class R36AnalysisHistoryPolicyR364 {
    public static final int LEGACY_MIN_HISTORY = 12;
    public static final int MIN_SHADOW_HISTORY = 12;
    public static final int MIN_LIVE_HISTORY = 24;
    public static final int MAX_SHADOW_HISTORY = 5000;
    public static final int PREFERRED_BOOTSTRAP_HISTORY = 100;
    public static final int MAX_FROZEN_HISTORY = 240;

    private R36AnalysisHistoryPolicyR364() {}

    /** Current V51 registration. Additional model, fit or feature requirements
     * are conjunctive. A model impossible to satisfy cannot be registered. */
    public static final class Contract {
        public final String version;
        public final int minimum,features,model,calibration;
        public Contract(String version,int features,int model,int calibration) {
            if(version==null||!version.matches("[a-zA-Z0-9_.:-]{1,128}")||Math.min(features,Math.min(model,calibration))<0)
                throw new IllegalArgumentException("R35_HISTORY_REGISTRATION");
            this.version=version;this.features=features;this.model=model;this.calibration=calibration;
            minimum=Math.max(MIN_LIVE_HISTORY,Math.max(features,Math.max(model,calibration)));
            if(minimum>MAX_FROZEN_HISTORY)throw new IllegalArgumentException("R35_HISTORY_EXCEEDS_FROZEN_BOUND");
        }
        public boolean allows(int depth){return depth>=minimum;}
        public String binding(){
            return version+"|"+features+"|"+model+"|"+calibration+"|"+minimum+"|"+MAX_FROZEN_HISTORY;
        }
    }
    public static final Contract LIVE=new Contract("R35.V51.B05.1",24,12,0);
    public static boolean shadow(int depth){return depth>=MIN_SHADOW_HISTORY&&depth<=MAX_SHADOW_HISTORY;}
    public static boolean legacyReadable(int depth){return depth>=LEGACY_MIN_HISTORY&&depth<=MAX_FROZEN_HISTORY;}
    public static int observed(int contiguous,int requested){
        if(contiguous<0||requested<1||requested>MAX_SHADOW_HISTORY)throw new IllegalArgumentException("R35_HISTORY_WINDOW");
        return Math.min(contiguous,requested);
    }
    /** The previous R32 decoder required the entire minimum in one response.
     * The live restorer instead merges the committed tail with this API page
     * and offers only absent rows, nearest missing predecessor first. Raw API
     * object identities are retained for FetchLedgerR925's request binding. */
    static final class Patch {
        final List<Models.Draw> absent;
        final String gap,reason;
        final int available,duplicates;
        Patch(List<Models.Draw> absent,String gap,String reason,int available,int duplicates){
            this.absent=Collections.unmodifiableList(absent);this.gap=gap;this.reason=reason;
            this.available=available;this.duplicates=duplicates;
        }
    }
    static boolean eligible(Models.Draw d){
        return d!=null&&d.dirty==0&&d.isValid()&&TargetIssueResolver.isValid(d.issue);
    }
    static Patch patch(List<Models.Draw> durable,List<Models.Draw> page,String base,int needed){
        if(!TargetIssueResolver.isValid(base)||needed<MIN_LIVE_HISTORY||needed>MAX_FROZEN_HISTORY)
            throw new IllegalArgumentException("R35_HISTORY_TAIL_SCOPE");
        Map<String,Models.Draw> rows=new HashMap<>();Set<String> onDisk=new HashSet<>(),invalid=new HashSet<>();
        int duplicates=0;
        for(int step=0;step<2;step++){
            List<Models.Draw> input=step==0?durable:page;
            if(input==null)continue;
            for(Models.Draw d:input){
                if(d==null||!TargetIssueResolver.isValid(d.issue))continue;
                int distance=TargetIssueResolver.distance(d.issue,base);
                if(distance<0||distance>=needed)continue;
                if(!eligible(d)){invalid.add(d.issue);continue;}
                Models.Draw previous=rows.putIfAbsent(d.issue,d);
                if(previous!=null){
                    if(!Arrays.equals(d.numbers,previous.numbers)||d.openTime!=previous.openTime)
                        throw new IllegalStateException("R32_SUFFIX_REQUIRES_SOURCE_RECONCILIATION|"+d.issue);
                    duplicates++;
                }
                if(step==0)onDisk.add(d.issue);
            }
        }
        if(!onDisk.contains(base))return new Patch(Collections.emptyList(),base,"NO_DURABLE_BASE",0,duplicates);
        List<Models.Draw> missing=new ArrayList<>();
        String issue=base;
        long later=Long.MAX_VALUE;
        for(int n=0;n<needed;n++,issue=TargetIssueResolver.previous(issue)){
            Models.Draw row=rows.get(issue);
            String reason=invalid.contains(issue)?"DIRTY":row==null?"GAP":
                    row.openTime<=0||row.openTime>=later?"OPEN_ORDER":
                    row.sourceLine==null||row.sourceLine.trim().isEmpty()?"MISSING_SOURCE":"";
            if(!reason.isEmpty())return new Patch(missing,issue,reason,n,duplicates);
            later=row.openTime;
            if(!onDisk.contains(issue))missing.add(row);
        }
        return new Patch(missing,"","COMPLETE",needed,duplicates);
    }

    public static int validCount(List<Models.Draw> history) {
        if (history == null) return 0;
        int count = 0;
        for (int i = 0; i < history.size(); i++) {
            Models.Draw draw = history.get(i);
            if (eligible(draw)) count++;
        }
        return count;
    }

    public static boolean needsBootstrap(int validRows) {
        return !LIVE.allows(validRows);
    }

    /** Legacy complete-page decoder for existing R32 artifacts only. */
    static List<Models.Draw> bootstrapSuffixR32(List<Models.Draw> page, String base) {
        if (page == null || !TargetIssueResolver.isValid(base)) return java.util.Collections.emptyList();
        java.util.ArrayList<Models.Draw> window = new java.util.ArrayList<>();
        for (Models.Draw draw : page) {
            if (draw == null || draw.dirty != 0 || !draw.isValid() || !TargetIssueResolver.isValid(draw.issue)) continue;
            int distance = TargetIssueResolver.distance(draw.issue, base);
            if (distance >= 0 && distance < LEGACY_MIN_HISTORY) window.add(draw);
        }
        HistoryIntegrityVerifierR815.Result verified = HistoryIntegrityVerifierR815.verifyAscending(window);
        if (verified.hasHardConflict() || !base.equals(verified.maxIssue)
                || verified.contiguousSuffix != LEGACY_MIN_HISTORY) return java.util.Collections.emptyList();
        return verified.contiguousSuffixAscending();
    }

    public static boolean usable(int validRows) {
        return LIVE.allows(validRows);
    }

    /** Bootstrap is driven by the latest exact suffix, not by total rows scattered across gaps. */
    public static int contiguousSuffixCount(List<Models.Draw> history, String baseIssue) {
        if (history == null || !TargetIssueResolver.isValid(baseIssue)) return 0;
        // DbStore returns an ascending snapshot. Check the entire order so a
        // conflict even before the last gap still takes the canonical path.
        // Only a count is consumed here. R82 source validation and the final
        // frozen input still compute and recheck their own identities.
        int suffix = 0;
        String prior = null;
        for (Models.Draw draw : history) {
            if (!eligible(draw) || TargetIssueResolver.isAfter(draw.issue, baseIssue)) continue;
            int step = prior == null ? 1 : TargetIssueResolver.distance(prior, draw.issue);
            if (step <= 0) return canonicalSuffix(history, baseIssue);
            suffix = step == 1 ? suffix + 1 : 1;
            prior = draw.issue;
        }
        return baseIssue.equals(prior) ? suffix : 0;
    }

    private static int canonicalSuffix(List<Models.Draw> history, String baseIssue) {
        List<Models.Draw> clean = new ArrayList<>();
        for (Models.Draw draw : history) {
            if (eligible(draw) && !TargetIssueResolver.isAfter(draw.issue, baseIssue)) clean.add(draw);
        }
        HistoryIntegrityVerifierR815.Result verified =
                HistoryIntegrityVerifierR815.verifyAscending(clean);
        return baseIssue.equals(verified.maxIssue) && !verified.hasHardConflict()
                ? verified.contiguousSuffix
                : 0;
    }
}
