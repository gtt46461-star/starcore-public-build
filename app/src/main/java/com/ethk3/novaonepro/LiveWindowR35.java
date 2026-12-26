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
