package com.ethk3.novaonepro;

import com.ethk3.novaonepro.research.slowstage.StageClock;

/** Previous scheduled time is the anchor. Network completion, first seen,
 * a retry and the display countdown never move the acceptance boundary. */
final class LiveWindowR35 {
    final String base,target;
    final long planned,open,cutoff,deadline;
    private LiveWindowR35(Models.Draw draw,String target){
        this.base=draw.issue;this.target=target;
        this.open=draw.openTime;planned=StageClock.due(target)-60000L;
        deadline=StageClock.effectiveDeadline(base,open,target);
        cutoff=Math.min(planned+4000L,deadline-1000L);
    }
    static LiveWindowR35 verified(Models.Draw draw,String target){
        if(!R36AnalysisHistoryPolicyR364.eligible(draw)
                ||!AppConfig.LOTTERY_CODE.equals(DatabaseCoordinator.GAME_CODE)
                ||!StageClock.matchesCalendar(AppConfig.LOTTERY_CODE,draw.issue,draw.openTime,target))return null;
        return new LiveWindowR35(draw,target);
    }
    static long deadline(Models.Draw base,String target){
        LiveWindowR35 w=verified(base,target);
        return w==null?0L:w.deadline;
    }
    static long deadline(String base,long open,String target){
        if(!StageClock.matchesCalendar(AppConfig.LOTTERY_CODE,base,open,target))return 0L;
        return StageClock.effectiveDeadline(base,open,target);
    }
    static String endpoint(String line){
        if(AppConfig.API_LINE_PRIMARY.equals(line))return BinanceGameContract.primary().endpoint();
        if(AppConfig.API_LINE_BACKUP.equals(line))return BinanceGameContract.backup().endpoint();
        return "";
    }
    static boolean supports(Models.Draw d,long planned,long cutoff){
        return R36AnalysisHistoryPolicyR364.eligible(d)&&d.id>0&&!endpoint(d.sourceLine).isEmpty()
                &&d.openTime>=planned-999L&&d.openTime<=planned+999L
                &&d.fetchTime>=Math.max(planned,d.openTime)&&d.fetchTime<cutoff;
    }

    // Validate the full segment, not only the most recent issue. Ambiguous
    // duplicates invalidate the chosen segment even when a clean copy exists.
    static void validate(java.util.List<Models.Draw> raw,java.util.List<Models.Draw> rows,
                         AnalysisSingleFlightR36.Request r){
        LiveWindowR35 window=verified(rows.get(rows.size()-1),r.targetIssue);
        if(window==null||window.open+60000L!=r.deadlineAt||!window.base.equals(r.baseIssue)
                ||r.requestAt<Math.max(window.planned,window.open)||r.requestAt>=window.cutoff)
            throw new IllegalStateException("R35_HISTORY_CLOCK");
        java.util.Map<String,Models.Draw> chosen=new java.util.HashMap<>();
        long planned=window.planned;
        for(int n=rows.size()-1;n>=0;n--,planned-=60000L){
            Models.Draw d=rows.get(n);
            if(!supports(d,planned,window.cutoff))throw new IllegalStateException("R35_HISTORY_VISIBILITY|"+d.issue);
            chosen.put(d.issue,d);
        }
        for(Models.Draw d:raw){
            Models.Draw original=d==null?null:chosen.get(d.issue);
            if(original!=null&&(!R36AnalysisHistoryPolicyR364.eligible(d)||original.openTime!=d.openTime
                    ||original.fetchTime!=d.fetchTime||original.id!=d.id||!original.sourceLine.equals(d.sourceLine)
                    ||!java.util.Arrays.equals(original.numbers,d.numbers)))
                throw new IllegalStateException("R35_HISTORY_AMBIGUOUS|"+d.issue);
        }
    }

    // R24 authority, proof and replay all identify the original one-minute
    // period by open+60 s. Preserve that key. A second, tighter deadline is
    // a hard limit on computation, writes and acks, never a fresh duration.
    static long end(String base,String target,long period){
        if(period<=60000L||!TargetIssueResolver.exact(base,target).valid)return 0;
        return deadline(base,period-60000L,target);
    }
    static long admit(Models.Draw head,String target){
        LiveWindowR35 w=verified(head,target);
        return w!=null&&w.collecting()?TargetIssueResolver.predrawDeadlineWallR20261008(head):0;
    }
    static boolean stable(long drift){return drift>=-250L&&drift<=250L;}
    boolean collecting(long now,long wallSkew){
        return now>=Math.max(planned,open)&&now<cutoff&&stable(wallSkew);
    }
    boolean collecting(){return collecting(TimeSourceR811.wallNowMs(),TimeSourceR811.detectSkew().deltaMs);}
    boolean canFreeze(long latest,long at,long drift){
        return latest>=Math.max(planned,open)&&latest<at&&at<=cutoff&&stable(drift);
    }
    boolean onTime(long returned,long drift){
        return returned>=Math.max(planned,open)&&returned<=deadline&&stable(drift);
    }
}
