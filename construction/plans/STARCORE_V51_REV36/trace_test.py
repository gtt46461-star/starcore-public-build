import unittest
from trace_snapshot import timing,clock,bridge
from report_check import Invalid

def row(i):
    issue="20261201%04d"%i
    p=clock(issue)
    return dict(issue=issue,open_time=p,fetch_time=p+3000,dirty=0,source_line="PRIMARY")
class TestTrace(unittest.TestCase):
    def test_roll(self):
        self.assertEqual(clock("202612020001")-clock("202612011440"),60000)
        with self.assertRaises(Invalid):clock("202612010000")
        with self.assertRaises(Invalid):timing([row(1),row(1)])
    def test_visibility(self):
        r=[row(i) for i in range(1,386)]
        r[0]['fetch_time']+=1000
        t=timing(r)
        self.assertEqual((t['late'],t['inTime'],t['suffix24'],t['suffix384']),(1,384,362,2))
        r[1]['open_time']-=999;r[1]['fetch_time']+=1
        r[2]['open_time']+=1000
        self.assertEqual(timing(r)['late'],2)
        self.assertEqual(timing(r)['offCalendar'],1)
    def test_gap(self):
        r=[row(i) for i in range(1,241)]
        self.assertEqual(timing(r)['suffix240'],1)
        del r[49]
        self.assertEqual(timing(r)['suffix240'],0)
    def test_queue(self):
        t=dict(target_issue="x",settlement_hash="1"*64,draw_hash="2"*64,status='COMPLETED',completed_at='55')
        q=dict(target='x',terminal='1'*64,input_hash='2'*64,source='BRIDGE',state='RETRY',candidate='',attempts='0')
        q2=dict(q,source='ROLLING')
        a=bridge([t],[q,q2])
        self.assertEqual((a['bothRetry'],a['retryDistinctCompleted']),(1,1))
        q2['input_hash']='3'*64
        a=bridge([t],[q,q2])
        self.assertEqual(a['bothRetry'],0)
        self.assertEqual(a['bySource']['ROLLING']['missingExactCompleted'],1)
        self.assertEqual(bridge([dict(t,status='PENDING')],[q])['retryDistinctCompleted'],0)
        with self.assertRaises(Invalid):bridge([t],[q,q])
        with self.assertRaises(Invalid):bridge([t,t],[q])
    def test_doc_sql(self):
        import sqlite3
        from pathlib import Path
        query=Path(__file__).with_name('runtime.md').read_text(encoding='utf8').split('```sql\n')[1].split('```')[0]
        db=sqlite3.connect(':memory:')
        db.executescript("""
        CREATE TABLE v57_settlement_task_r36(target_issue,settlement_hash,draw_hash,status,completed_at);
        CREATE TABLE r24_post_retry(target,source,terminal,input_hash,state,attempts,generation,wake_after,lease_until,updated_at,candidate);
        CREATE TABLE r35_post_delivery(source,target,terminal,input,completed);
        """)
        for i in range(260):
            k=str(10000+i)
            db.execute('INSERT INTO v57_settlement_task_r36 VALUES(?,?,?,?,?)',(k,'a'*64,'d'*64,'COMPLETED',55))
            for route in ('ROLLING','BRIDGE'):
                db.execute('INSERT INTO r24_post_retry VALUES(?,?,?,?,?,?,?,?,?,?,?)',(k,route,'a'*64,'d'*64,'RETRY',0,1,0,0,12,''))
        db.execute("UPDATE r24_post_retry SET state='DONE' WHERE target='10000'")
        db.execute("INSERT INTO r35_post_delivery VALUES('BRIDGE','10000',?,?,55)",('a'*64,'d'*64))
        db.execute("UPDATE r24_post_retry SET input_hash='mismatch' WHERE target='10001'")
        key=('','','');result=[];pages=[]
        while True:
            batch=list(db.execute(query,key))
            if not batch:break
            key=batch[-1][:3]
            pages.append(len(batch));result+=batch
        self.assertEqual(pages,[256,256,8])
        self.assertEqual(len(set(x[:3] for x in result)),520)
        self.assertEqual([x[-1] for x in result[:5]],['CHECK_RECEIVER_PROOF','INCONSISTENT_ACK','NO_EXACT_TERMINAL','NO_EXACT_TERMINAL','NO_CLAIM_RECORDED'])
        db.close()

if __name__=='__main__':unittest.main(verbosity=2)
