"""Negative controls for the offline Android SIGKILL readback."""
import sqlite3
import unittest

from owner_death import audit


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
