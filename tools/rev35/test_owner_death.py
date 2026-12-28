"""Negative controls for the offline Android SIGKILL readback."""
import sqlite3
import unittest

from datetime import datetime, timezone

from owner_death import audit, marker, invocation, provider_counts


class Launch(unittest.TestCase):
    def test_same_install_clean_start_then_preserve_enablement(self):
        key='a'*32
        warm=invocation('clockedServiceDiesAfterTheDrawBeforeSettlementR35',key)
        self.assertEqual(['-e','r31qRealService','true'],warm)
        for name in ('recoveredServiceClosesClockedOriginalWithNoActivityRestartR35',
                     'recoveredServiceClosesTheOriginalWithNoActivityRestart',
                     'realServiceDiesAfterTheDrawAndBeforeBackgroundSettlement'):
            self.assertEqual(warm+['-e','field173CoverProbe',key],invocation(name,key))
            with self.assertRaises(ValueError):
                invocation(name,'bad')

    def test_interrupted_provider_is_counts_only(self):
        row=dict(configured=False,connects=1,tlsErrors=1,responseIssues={},headers='never-print')
        out=provider_counts(row)
        self.assertEqual(out,dict(configured=False,connects=1,tlsErrors=1,tlsRequests=0,
                                  seedRows=0,clockHolds=0,issues=0))
        row.update(configured=True,responseIssues={'unknown':1})
        self.assertEqual(provider_counts(row)['issues'],1)
        for bad in ('never-print',-1,True):
            with self.assertRaises(ValueError):
                provider_counts(dict(row,seedRows=bad))


class Recovery(unittest.TestCase):
    def setUp(self):
        self.db=sqlite3.connect(':memory:')
        self.addCleanup(self.db.close)
        self.source='a'*40
        issue='202610310241'
        identity='00000000-0000-4000-8000-000000000001'
        self.warm=dict(sourceCommit=self.source,processEpoch='b'*24,freezeHash='c'*64,elapsedMs=2300,
                       pid=101,issue=issue,databaseIdentity=identity,event='WARM_COMMITTED_BEFORE_SIGKILL')
        self.cold=dict(self.warm,processEpoch='d'*24,elapsedMs=2600,pid=102,settlementHash='e'*64,
                       event='COLD_OWNER_COMMITTED_ORIGINAL')
        def table(name,keys,*values):
            self.db.execute('CREATE TABLE '+name+'('+keys+')')
            self.db.execute('INSERT INTO '+name+' VALUES('+','.join('?'*len(values))+')',values)
        table('r341_observation_database','id,identity',1,identity)
        table('draws','issue,dirty,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10',issue,0,*range(1,11))
        table('v57_shadow_observation_r35','target_issue,position,n1,n2,n3,actual_number,hit_label,pre_draw_frozen,settled,record_hash',
              issue,4,3,4,5,4,1,1,1,self.warm['freezeHash'])
        table('v57_oos_label_r35','target_issue,position,n1,n2,n3,actual_number,hit_label,pre_draw_frozen',
              issue,4,3,4,5,4,1,1)
        table('v57_settlement_task_r36','target_issue,status,settlement_hash',issue,'COMPLETED',self.cold['settlementHash'])
        table('r341_runtime_event_scope','event_id,process_epoch,source_commit,database_identity',
              3,self.cold['processEpoch'],self.source,identity)
        table('v57_runtime_event_r926','event_id,target_issue,event_type,stage',3,issue,'SETTLED','COMPLETED')
        self.db.execute('CREATE TABLE trades(id)')
        self.db.commit()

    def outcome(self,**changes):
        return audit(self.db,self.source,self.warm,dict(self.cold,**changes))

    def test_recovery_with_one_hit_and_one_miss(self):
        self.assertEqual(300,self.outcome()['elapsedMs'])
        for table in ('v57_shadow_observation_r35','v57_oos_label_r35'):
            self.db.execute('UPDATE '+table+' SET n2=1,hit_label=0')
        self.assertEqual(1,self.outcome()['uniqueLabels'])

    def test_clocked_process_must_match_its_issue(self):
        due=int(datetime(2026,12,28,13,20,3,tzinfo=timezone.utc).timestamp()*1000)
        warm=dict(self.warm,issue='202612280800',clockedDue=due,noLabel=True)
        marker(warm,self.source,False)
        for change in (dict(clockedDue=due+1),dict(noLabel=False),dict(issue='202612290800'),
                       dict(issue='202612280000'),dict(issue='202612281441'),dict(issue='202610310241')):
            with self.subTest(change=change),self.assertRaises(ValueError):
                marker(dict(warm,**change),self.source,False)

    def test_clocked_freeze_and_first_http_receipt_are_not_replaceable(self):
        due=int(datetime(2026,12,28,13,20,3,tzinfo=timezone.utc).timestamp()*1000)
        issue='202612280800'
        self.warm.update(issue=issue,clockedDue=due,noLabel=True)
        self.cold.update(issue=issue)
        self.db.execute('UPDATE draws SET issue=?',(issue,))
        for table in ('v57_shadow_observation_r35','v57_oos_label_r35','v57_settlement_task_r36','v57_runtime_event_r926'):
            self.db.execute('UPDATE '+table+' SET target_issue=?',(issue,))
        self.db.executescript("""
            ALTER TABLE draws ADD COLUMN open_time;
            ALTER TABLE draws ADD COLUMN first_seen_at;
            ALTER TABLE v57_shadow_observation_r35 ADD COLUMN commit_at;
            ALTER TABLE v57_runtime_event_r926 ADD COLUMN seq;
            ALTER TABLE v57_runtime_event_r926 ADD COLUMN created_at;
            ALTER TABLE v57_runtime_event_r926 ADD COLUMN attempt_id;
            CREATE TABLE v57_fetch_ledger_r925(request_id,request_role,received_at,response_hash,payload_hash,status,latest_issue);
        """)
        self.db.execute('UPDATE draws SET open_time=?,first_seen_at=?',(due,due+215))
        self.db.execute('UPDATE v57_shadow_observation_r35 SET commit_at=?',(due-59000,))
        self.db.execute('INSERT INTO v57_runtime_event_r926 VALUES(1,?,?,?,?,?,?)',
                       (issue,'FETCH_CANONICAL_BINDING_R82','DRAW_COMMIT_LINKED',1,due+300,'first'))
        self.db.execute('INSERT INTO v57_fetch_ledger_r925 VALUES (?,?,?,?,?,?,?)',
                       ('first','LIVE',due+210,'same','same','HTTP_PAYLOAD_ACCEPTED',issue))
        self.db.commit()
        self.assertTrue(self.outcome()['writerChanged'])
        for statement in ('UPDATE draws SET first_seen_at=first_seen_at-6',
                   'UPDATE v57_shadow_observation_r35 SET commit_at=commit_at+4001',
                   'UPDATE v57_fetch_ledger_r925 SET payload_hash="wrong"',
                   'UPDATE v57_fetch_ledger_r925 SET request_role="BACKFILL"',
                   'UPDATE v57_fetch_ledger_r925 SET latest_issue="202612280801"',
                   'UPDATE v57_fetch_ledger_r925 SET status="HTTP_BAD"',
                   'UPDATE v57_fetch_ledger_r925 SET received_at=received_at-211',
                   'INSERT INTO v57_runtime_event_r926 SELECT 0,target_issue,event_type,stage,0,created_at,"absent" FROM v57_runtime_event_r926 WHERE seq=1'):
            self.db.execute(statement)
            with self.subTest(statement=statement),self.assertRaises(ValueError):
                self.outcome()
            self.db.rollback()

    def test_wrong_process_or_later_freeze(self):
        for change in [dict(pid=101),dict(processEpoch='b'*24),dict(freezeHash='a'*64),dict(elapsedMs=1000),
                       dict(sourceCommit='d'*40),dict(issue='202610310242'),dict(settlementHash='a'*64),
                       dict(databaseIdentity='00000000-0000-4000-8000-000000000002')]:
            with self.subTest(change=change),self.assertRaises(ValueError):
                self.outcome(**change)

    def test_cold_database_disagrees_with_successful_marker(self):
        for sql in ('INSERT INTO v57_oos_label_r35 SELECT * FROM v57_oos_label_r35',
                'INSERT INTO v57_runtime_event_r926 SELECT * FROM v57_runtime_event_r926',
                'UPDATE v57_settlement_task_r36 SET status="PENDING"',
                'UPDATE v57_shadow_observation_r35 SET hit_label=0',
                'UPDATE v57_shadow_observation_r35 SET n2=n1',
                'UPDATE v57_oos_label_r35 SET actual_number=1',
                'UPDATE draws SET dirty=1','UPDATE draws SET n4=5,n5=4',
                'DELETE FROM r341_runtime_event_scope',
                'UPDATE r341_runtime_event_scope SET source_commit="stale"',
                'INSERT INTO trades VALUES(1)'):
            self.db.execute(sql)
            with self.subTest(sql=sql),self.assertRaises(ValueError):
                self.outcome()
            self.db.rollback()


if __name__=='__main__':
    unittest.main()
