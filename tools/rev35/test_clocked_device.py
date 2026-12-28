"""Calendar rollover and rejection cases for the isolated 1-minute HOME runner."""
import copy
import unittest
from clocked_device import checked_window, verify_bound, verify_hold, schedule_sample, seed_receipts, failure_kinds
import sqlite3
from datetime import datetime, timezone


class ClockedDevice(unittest.TestCase):
    def setUp(self):
        self.base = int(datetime(2026,12,29,0,0,3,tzinfo=timezone.utc).timestamp()*1000)
        self.result = dict(baseIssueR35='202612281440',baseDueR35=self.base,
                persistedIssues=[dict(issue='202612290001'),dict(issue='202612290002')],
                providerGap=dict(missingIssue='202612290003',receivedIssue='202612290004'))
        self.provider = dict(configured=True,tlsRequests=6,tlsErrors=0,responseIssues={
                '202612281440':1,'202612290001':2,'202612290002':2,'202612290004':1})

    def test_keep_misses_and_denied_requests_in_separate_denominators(self):
        clocks=dict(wakes=9,earlyExplicitWakes=1,missed_tick=3,targetSlots=11,
                    missedByReason=dict(SCHEDULER_DELAY=1,NETWORK_UNAVAILABLE_BACKOFF=2),
                    recentRoundPhases={'INGEST':dict(p50Ms=221,measured=6,missing=3)},
                    roundOutcomes=dict(DRAW_INGEST_RETURNED=6,RATE_BUDGET_DENIED=2,HTTP_TOTAL_DEADLINE=1),
                    durableRoundCountsR344=dict(observed=9,newCommits=1,durableReplays=5,
                                              recoveredUnknownCommits=0,withoutDurableReadback=3,failed=1))
        self.assertEqual(2,schedule_sample(clocks)['roundOutcomes']['RATE_BUDGET_DENIED'])
        for change in (dict(targetSlots=10),dict(missedByReason={'SCHEDULER_DELAY':2}),
                       dict(roundOutcomes={'DRAW_INGEST_RETURNED':6}),dict(wakes=True),
                       dict(recentRoundPhases={'INGEST':{'p50Ms':'private'}})):
            with self.subTest(change=change),self.assertRaises(ValueError):
                schedule_sample(dict(clocks,**change))

    def test_projection_hold_covers_even_a_second_receipt_after_1500ms(self):
        clocks=dict(holdMs=6500,pauseQueued=5000,pauseDue=99000,pauseStart=99010,
                    pauseEnd=105510,writeSubmittedMono=101690,commitReturnMono=101800,
                    readbackMono=101910,dispatchMono=101940,startedMono=105530,finishedMono=105540)
        verify_hold(clocks)
        for change in (dict(holdMs=2500,pauseEnd=101510),dict(pauseStart=100100,pauseEnd=106600),
                       dict(pauseEnd=105509),dict(commitReturnMono=99005),dict(readbackMono=101780),
                       dict(dispatchMono=105510),dict(startedMono=105509),dict(finishedMono=105525)):
            with self.subTest(change=change), self.assertRaises(ValueError):
                verify_hold(dict(clocks,**change))

    def test_wrapped_failure_does_not_reduce_every_reason_to_java(self):
        msg=("java.lang.IllegalStateException: R31_DEPENDENCY_SOURCE_PROOF|depth=2"
             "|at=202612290001|cause=R35_HISTORY_VISIBILITY raw=not_for_output")
        self.assertEqual(["IllegalStateException","R31_DEPENDENCY_SOURCE_PROOF","R35_HISTORY_VISIBILITY"],
                         failure_kinds(msg))
        self.assertEqual([],failure_kinds(None))
        self.assertEqual([],failure_kinds("java.lang.unknown: private text and an untrusted request"))

    def test_exact_receipt_precedes_the_first_usable_row(self):
        db = sqlite3.connect(':memory:')
        self.addCleanup(db.close)
        db.executescript("""
            CREATE TABLE draws(issue TEXT,open_time INTEGER,first_seen_at INTEGER);
            CREATE TABLE v57_runtime_event_r926(target_issue TEXT,seq INTEGER,attempt_id TEXT,
                                                event_type TEXT,stage TEXT,created_at INTEGER);
            CREATE TABLE v57_fetch_ledger_r925(request_id TEXT,request_role TEXT,received_at INTEGER,
                                               payload_hash TEXT,response_hash TEXT);
            INSERT INTO draws VALUES('d',111,125);
            INSERT INTO v57_runtime_event_r926 VALUES('d',10,'r','FETCH_CANONICAL_BINDING_R82','DRAW_COMMIT_LINKED',140);
            INSERT INTO v57_fetch_ledger_r925 VALUES('r','BACKFILL',120,'x','x');
        """)
        self.assertEqual(dict(rows=1,links=1,requests=1),seed_receipts(db))
        for mutation in ["UPDATE v57_fetch_ledger_r925 SET request_role='LIVE'",
                         "UPDATE v57_fetch_ledger_r925 SET response_hash='foreign'",
                         "UPDATE v57_fetch_ledger_r925 SET received_at=126",
                         "UPDATE v57_runtime_event_r926 SET created_at=124",
                         "INSERT INTO v57_runtime_event_r926 VALUES('d',1,'else','FETCH_CANONICAL_BINDING_R82','DRAW_COMMIT_LINKED',135)"]:
            with self.subTest(mutation=mutation):
                db.execute(mutation)
                self.assertEqual(0,seed_receipts(db)['links'])
                db.rollback()

    def test_bound_chain_cannot_pass_on_an_early_frame_alone(self):
        state=dict(frozen=1,settled=1,ack='DURABLE',depth=24,frozenMs=3999,
                   cutoffMs=4000,returnedMs=4900,readMs=5000,deadlineMs=5000)
        good=dict(seed=dict(rows=240,links=240,requests=1),observations=[
            dict(offsetMs=dt,task='COMPLETED',firstMs=200,main=state.copy()) for dt in (0,60000)])
        verify_bound(good)
        for change in [dict(frozen=0),dict(settled=0),dict(ack='LATE_ACK'),dict(depth=23),
                       dict(frozenMs=4000),dict(cutoffMs=4001),dict(returnedMs=5001),
                       dict(readMs=5001),dict(deadlineMs=5001)]:
            item=copy.deepcopy(good)
            item['observations'][1]['main'].update(change)
            with self.subTest(change=change),self.assertRaises(ValueError):
                verify_bound(item)
        for item in [dict(good,seed=dict(rows=240,links=239,requests=1)),
                     dict(good,observations=good['observations'][:1])]:
            with self.assertRaises(ValueError):
                verify_bound(item)

    def test_day_rollover_and_repeated_requests(self):
        self.assertEqual(self.base,checked_window(self.result,self.provider))

    def test_shifted_or_repeated_rows(self):
        for change in (dict(baseDueR35=self.base+1), dict(baseIssueR35='202612280000'),
                       dict(baseIssueR35='202612281441'),
                       dict(persistedIssues=self.result['persistedIssues'][1:]*2),
                       dict(providerGap=dict(missingIssue='202612290002',receivedIssue='202612290004'))):
            with self.subTest(change=change),self.assertRaises(ValueError):
                checked_window(dict(self.result,**change),self.provider)

    def test_gap_cannot_be_backfilled_or_lost(self):
        for key in self.provider['responseIssues']:
            p = copy.deepcopy(self.provider)
            p['responseIssues']['202612290003']=p['responseIssues'].pop(key)
            with self.subTest(key=key),self.assertRaises(ValueError):
                checked_window(self.result,p)
        for change in (dict(tlsErrors=1),dict(configured=False),dict(tlsRequests=5)):
            with self.assertRaises(ValueError):
                checked_window(self.result,dict(self.provider,**change))


if __name__ == '__main__':
    unittest.main()
