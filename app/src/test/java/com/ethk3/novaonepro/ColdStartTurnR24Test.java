package com.ethk3.novaonepro;

import org.junit.Test;
import static org.junit.Assert.*;
import static com.ethk3.novaonepro.DatabaseCoordinator.WriteClass.*;

public class ColdStartTurnR24Test {
    @Test public void activeCalendarKeepsUnanchoredSchemaWorkOutOfTheScheduledOpening() {
        for(String issue:new String[]{"202612251440","202612260001","202612311440","202701010001"}){
            long p=com.ethk3.novaonepro.research.slowstage.StageClock.due(issue);
            assertEquals(issue,com.ethk3.novaonepro.research.slowstage.StageClock.targetAt(p-1));
            assertEquals(59999L,com.ethk3.novaonepro.research.slowstage.StageClock.elapsedInMinute(p-1));
            assertEquals(0L,com.ethk3.novaonepro.research.slowstage.StageClock.elapsedInMinute(p));
            for(long offset:new long[]{-5000L,-1L,0L,3999L,4000L,4999L}){
                assertTrue(DatabaseCoordinator.calendarReservedR35(p+offset,false,0L));
                assertTrue(DatabaseCoordinator.calendarReservedR35(p+offset,true,5L));
            }
            for(long offset:new long[]{-5001L,5000L,30000L}){
                assertFalse(DatabaseCoordinator.calendarReservedR35(p+offset,false,0L));
            }
            // API 29 cold-start trace. A 23621 ms unit began 13417 ms before P.
            assertTrue(DatabaseCoordinator.calendarReservedR35(p-13417L,true,0L));
            assertTrue(DatabaseCoordinator.calendarReservedR35(p-28621L,true,23621L));
            assertFalse(DatabaseCoordinator.calendarReservedR35(p-28622L,true,23621L));
            assertTrue(DatabaseCoordinator.calendarReservedR35(p-18000L,true,2L));
            assertFalse(DatabaseCoordinator.calendarReservedR35(p-18001L,true,2L));
            assertFalse(DatabaseCoordinator.calendarReservedR35(p-30001L,true,0L));
            for(long cost:new long[]{0L,-1L,1L,23621L,70000L,Long.MAX_VALUE}) {
                assertTrue(DatabaseCoordinator.calendarReservedR35(p-1L,true,cost));
                assertFalse(DatabaseCoordinator.calendarReservedR35(p+5000L,true,cost));
                assertFalse(DatabaseCoordinator.calendarReservedR35(p+29999L,true,cost));
            }
        }
        assertFalse(DatabaseCoordinator.calendarReservedR35(0L,true,0L));
        assertFalse(DatabaseCoordinator.calendarReservedR35(Long.MIN_VALUE,false,100L));
    }

    @Test public void onlyAFreshMatchingOriginalAnchorCanYieldAndItsQuietWindowExpires() {
        String issue = "202612010845";
        long start = 50000L - AppConfig.REALTIME_OPEN_PREPARE_SEC * 1000L;
        long end = 50000L + AppConfig.R811_LIVE_QUIET_MS;
        var a = CountdownProjectionR971.Anchor.received(issue, 4L, "boot", 1010000L, 50000L, 40000L);
        for (long at : new long[] {start, 49999L, 50000L, end - 1}) {
            assertTrue(CountdownClock.insideOpeningR24(a, issue, 4L, "boot", at));
            assertFalse(CountdownClock.insideOpeningR24(a, issue, 5L, "boot", at));
            assertFalse(CountdownClock.insideOpeningR24(a, "202612010846", 4L, "boot", at));
            assertFalse(CountdownClock.insideOpeningR24(a, issue, 4L, "restart", at));
            assertFalse(CountdownClock.insideOpeningR24(null, issue, 4L, "boot", at));
        }
        for (long at : new long[] {39999L, start - 1, end, 300000L})
            assertFalse(CountdownClock.insideOpeningR24(a, issue, 4L, "boot", at));
        var future = CountdownProjectionR971.Anchor.received(issue, 4, "boot", 1010000L, 50000L, 50001L);
        assertFalse(CountdownClock.insideOpeningR24(future, issue, 4L, "boot", 50000L));
    }

    @Test public void yieldIsExactAndCannotInterfereWithAReentrantOrLiveWrite() {
        int yielding = 0;
        String[] names = {"R34_RUNTIME_BASE", "R31_LEGACY_SCHEMA_PREPARE", "R26_SU2_SCHEMA",
                "R967_LANE_CLAIM", "R34_RETENTION_UNIT", "R932_DOMAIN_ROUTE", "R914_DRAW_HISTORY_BATCH",
                "R366_ANALYSIS_CLAIM", "R914_SETTLEMENT_HANDOFF_CURRENT", "R31_WRITER_HOLD_FAULT",
                "R34_RUNTIME_BASE_OTHER", "R967_LANE_CLAIM_REPLAY", "", null};
        for (DatabaseCoordinator.WriteClass kind : DatabaseCoordinator.WriteClass.values()) {
            for (int i = 0; i < names.length; ++i) {
                assertFalse(DatabaseCoordinator.deferColdStartR24(kind, names[i], true));
                boolean expected = (kind == MIGRATION && i < 3) || (kind == RESEARCH_CONTROL && i == 3);
                boolean actual = DatabaseCoordinator.deferColdStartR24(kind, names[i], false);
                assertEquals(kind + "/" + names[i], expected, actual);
                if (actual) ++yielding;
            }
        }
        assertEquals(4, yielding);
    }

    @Test public void ordinaryReplayRequiresTheSameUnexpiredTargetAndSession() {
        String issue="202612010845";
        var anchor=CountdownProjectionR971.Anchor.received(issue,4,"boot",1010000,50000,40000);
        assertTrue(CountdownClock.beforeTargetR24(anchor,issue,4,"boot",40000));
        assertTrue(CountdownClock.beforeTargetR24(anchor,issue,4,"boot",49999));
        for(long at:new long[]{39999,50000,50001,230000})
            assertFalse(CountdownClock.beforeTargetR24(anchor,issue,4,"boot",at));
        assertFalse(CountdownClock.beforeTargetR24(null,issue,4,"boot",42000));
        assertFalse(CountdownClock.beforeTargetR24(anchor,"202612010846",4,"boot",42000));
        assertFalse(CountdownClock.beforeTargetR24(anchor,issue,5,"boot",42000));
        assertFalse(CountdownClock.beforeTargetR24(anchor,issue,4,"restart",42000));
    }

    @SuppressWarnings("unchecked")
    @Test public void recoveryEvidenceNeverFeedsScheduledCountsOrAliasesAMutableMap(){
        var cadence=new AutoFetchService.PollCadenceR31();
        java.util.Map<String,Object> sample=new java.util.LinkedHashMap<>();
        sample.put("writeOutcome","NEW_COMMIT");
        sample.put("source","HISTORY_FRESH");
        for(int i=0;i<18;i++)cadence.retainRecoveryR24(sample,"target"+i,"SAVED",100L+i);
        sample.clear();
        var snapshot=cadence.snapshot();
        var saved=(java.util.List<java.util.Map<String,Object>>)snapshot.get("recentRecoveryClocksR24");
        assertEquals(16,saved.size());
        assertEquals(102L,saved.get(0).get("finishedMono"));
        assertEquals("target2",saved.get(0).get("target"));
        assertEquals("NEW_COMMIT",saved.get(15).get("writeOutcome"));
        assertThrows(UnsupportedOperationException.class,()->saved.get(0).put("source","LATEST"));
        for(Object count:((java.util.Map<?,?>)snapshot.get("durableRoundCountsR344")).values())
            assertEquals(0L,count);
        sample.put("writeOutcome","DURABLE_REPLAY");
        cadence.retainRound(sample,"target17","DRAW_INGEST_RETURNED",118L);
        var counts=(java.util.Map<?,?>)cadence.snapshot().get("durableRoundCountsR344");
        assertEquals(1L,counts.get("observed"));
        assertEquals(1L,counts.get("durableReplays"));
        assertEquals(0L,counts.get("newCommits"));
    }

    @Test public void firstCommitOnlyKeepsWhatRemainsOfTheActualOpening(){
        var first=CountdownClock.CommitWindowR24.next(null,100,50000L,50800L,90000L,"boot");
        assertNotNull(first);
        assertFalse(first.active(89999L,"boot"));
        assertTrue(first.active(90000L,"boot"));
        assertTrue(first.active(94199L,"boot"));
        assertFalse(first.active(94200L,"boot"));
        assertFalse(first.active(90100L,"new-boot"));
        for(long id:new long[]{-1,0,99,100})
            assertSame(first,CountdownClock.CommitWindowR24.next(first,id,51000,51001,90800,"boot"));
        assertSame(first,CountdownClock.CommitWindowR24.next(first,101,0,51001,90800,"boot"));
        assertSame(first,CountdownClock.CommitWindowR24.next(first,101,50000,51001,90800,""));
        assertSame(first,CountdownClock.CommitWindowR24.next(first,101,50000,51001,90800,null));
        assertSame(first,CountdownClock.CommitWindowR24.next(first,101,50000,51001,89999,"boot"));
        assertSame(first,CountdownClock.CommitWindowR24.next(first,101,51002,51001,91101,"boot"));
        assertSame(first,CountdownClock.CommitWindowR24.next(first,101,51001,56001,98000,"boot"));
        var next=CountdownClock.CommitWindowR24.next(first,102,170000,174999,200000,"boot");
        assertNotSame(first,next);
        assertTrue(next.active(200000,"boot"));
        assertFalse(next.active(200001,"boot"));
    }

    @Test public void onlyTheFourIndependentSchemaUnitsDeferInTheAdditionalWindow(){
        int actual=0;
        for(var kind:DatabaseCoordinator.WriteClass.values()){
            for(String op:new String[]{"R26_RUNTIME_SCHEMA","R26_STRATEGY_STORAGE_UNIT",
                    "R31_LIFECYCLE_SCHEMA_UNIT","R958_RESEARCH_SCHEMA_STEP"}){
                assertFalse(DatabaseCoordinator.timedSchemaR24(kind,op,true));
                assertFalse(DatabaseCoordinator.timedSchemaR24(kind,op+"_REPLAY",false));
                boolean candidate=DatabaseCoordinator.timedSchemaR24(kind,op,false);
                assertEquals(kind==MIGRATION,candidate);
                if(candidate)actual++;
            }
            for(String op:new String[]{"R914_DRAW_HISTORY_BATCH","R914_SETTLEMENT_HANDOFF_CURRENT",
                    "R31_WRITER_HOLD_FAULT","R932_DOMAIN_ROUTE","R26_SU2_SCHEMA",null,""})
                assertFalse(DatabaseCoordinator.timedSchemaR24(kind,op,false));
        }
        assertEquals(4,actual);
    }
}
