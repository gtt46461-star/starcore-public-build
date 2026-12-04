"""Exercise the actual campaign DDL and F15 read predicate with Android text bindings."""
import argparse
import json
import re
import sqlite3
from pathlib import Path

p=argparse.ArgumentParser()
p.add_argument('source',type=Path)
args=p.parse_args()
scope=args.source/'app/src/main/java/com/ethk3/novaonepro/strategyv2'
schema=(scope/'StrategySchemaSU2.java').read_text()
sql=''.join(re.findall(r'"([^"]*)"',(scope/'MatrixStoreSU2.java').read_text().split('String selected=',1)[1].split(';',1)[0]))
db=sqlite3.connect(':memory:')
db.execute(re.search(r'"(CREATE TABLE IF NOT EXISTS su2_campaign\(.*?)",',schema)[1])
campaign="INSERT INTO su2_campaign(campaign_id,through_sequence,dev_start,dev_end,val_start,val_end,generations,population,status,started_at) VALUES(?,?,?,?,?,?,1,?,'RUNNING',?)"
try:db.execute(campaign,('invalid',3400,1500,2800,2800,3400,1,1))
except sqlite3.IntegrityError as e:
    assert 'population BETWEEN 8 AND 64' in str(e);print(str(e))
else:raise AssertionError('invalid population admitted')
db.execute(campaign,('admitted',3400,1500,2800,2800,3400,8,1))
assert db.execute('SELECT population FROM su2_campaign').fetchall()==[(8,)]
db.execute('CREATE TABLE su2_matrix_snapshot(genome_key TEXT,checkpoint_sequence INTEGER,available_at INTEGER)')
db.execute('CREATE TABLE su2_live_decision(genome_key TEXT,sequence_ordinal INTEGER,act INTEGER,frozen_at INTEGER,target_open_time INTEGER,hit INTEGER,settled_at INTEGER)')
db.executemany('INSERT INTO su2_matrix_snapshot VALUES(?,?,?)',[('a',100,200),('a',105,500),('b',120,180)])
db.executemany('INSERT INTO su2_live_decision VALUES(?,?,?,?,?,?,?)',[('a',125,1,300,310,None,None),('a',130,1,505,510,0,520),('b',125,1,300,310,1,320)])
read=lambda genome,checkpoint:db.execute('SELECT sequence_ordinal,hit'+sql+' ORDER BY sequence_ordinal',(genome,'99','140',str(checkpoint))).fetchall()
def observed():return {'earlier':read('a',100),'later':read('a',105),'other':read('b',120)}
r=observed();print(json.dumps(r));assert r=={'earlier':[(125,None)],'later':[(130,0)],'other':[(125,1)]}
db.execute("UPDATE su2_live_decision SET hit=1,settled_at=320 WHERE genome_key='a' AND sequence_ordinal=125")
assert read('a',100)==[(125,1)] and read('a',105)==[(130,0)]
print('Committed settlement reopened on its original checkpoint')
