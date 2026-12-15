"""Deterministic offline A30 pressure population in the original SQLite schema.

No live input, trade, certificate, grant or claim. The import is deliberately
unpublished. The historical shadow rows are synthetic negative controls.
"""
from datetime import datetime, timezone, timedelta
from hashlib import sha256
from pathlib import Path
import argparse
import json
import random
import sqlite3

MARK = 'field-upgrade-fixture-history'
ARCHIVE = 'adbeffd5ebae9305cfbd2057589d882448bbf04a94e11e984eecf71bd3ca30bf'
SCOPE = 'R24_A30_OFFLINE_ONLY'
JOB = sha256((SCOPE + '|INTERRUPTED_STAGE').encode()).hexdigest()
EPOCH = datetime(2020, 1, 1, tzinfo=timezone.utc)
DAY = datetime(2026, 12, 6, tzinfo=timezone.utc)
MINUTE = timedelta(minutes=1)
HOT, SHADOW = 5000, 4080
BASE = '202612060303'
MISSING = ['20261206%04d' % k for k in range(304, 314)]
QUERIES = {
    'hot': "SELECT issue,open_time,fetch_time,first_seen_at,draw_hash_v2,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10 "
           "FROM draws WHERE source_line=? ORDER BY issue",
    'requests': "SELECT target_issue,base_issue,generation,request_hash,status,request_at,deadline_at "
                "FROM v57_analysis_request_r36 WHERE error_code=? ORDER BY target_issue",
    'shadow': "SELECT target_issue,base_issue,position,n1,n2,n3,actual_number,hit_label,record_hash,settlement_hash,"
              "decision_action,model_proven,settled FROM v57_shadow_observation_r35 WHERE runtime_version=? ORDER BY target_issue",
    'staging': "SELECT issue,ordinal,numbers,status,source_line,row_hash FROM r31_history_import_row "
               "WHERE job_id=? ORDER BY ordinal,issue",
}


def check(ok, message):
    if not ok:
        raise ValueError('A30_FIXTURE_' + message)


def digest(s):
    return sha256(s.encode()).hexdigest()


def instant(slot):
    return int(slot.timestamp()) * 1000


def code(slot):
    return slot.strftime('%Y%m%d') + '%04d' % (slot.hour * 60 + slot.minute + 1)


def draws(first, last):
    rng = random.Random(2406304)
    for offset in range(first, last + 1):
        if 304 <= offset <= 313:
            continue
        slot = DAY + (offset - 1) * MINUTE
        yield slot, code(slot), rng.sample(range(1, 11), 10)


def stage_rows(first, count):
    rng = random.Random(2406303)
    for i in range(count):
        slot = first + i * MINUTE
        numbers = ','.join(map(str, rng.sample(range(1, 11), 10)))
        issue = code(slot)
        yield (JOB, issue, (slot - EPOCH) // MINUTE + 1, numbers, 'IMPORTED', i+1,
               digest(f'{issue}|{numbers}|IMPORTED|null|{i+1}'))


def populate(db, tail, count):
    check(tail in (13, 14) and 8192 <= count <= 500000, 'POPULATION')
    check(db.execute('SELECT state_value FROM app_state WHERE state_key=?', (MARK,)).fetchall() == [(ARCHIVE,)], 'TEMPLATE')
    check(db.execute('SELECT count(*) FROM app_state').fetchone() == (1,), 'NOT_EMPTY_ENGINEERING_TEMPLATE')
    for t in ('draws','trades','v57_analysis_request_r36','v57_shadow_observation_r35',
              'r31_history_import_run','r31_history_import_row'):
        check(db.execute('SELECT count(*) FROM '+t).fetchone() == (0,), 'NONEMPTY_'+t)
    last = 313 + tail
    start = last - HOT - len(MISSING) + 1
    windows = list(draws(start, last))
    check(len(windows) == HOT and windows[-tail][1] == '202612060314', 'INTERVAL')
    for i, (slot, issue, numbers) in enumerate(windows):
        wall = instant(slot)
        h = digest('R815_DRAW_V2|' + issue + '|' + '|'.join(map(str, numbers)))
        db.execute('INSERT INTO draws(issue,open_time,fetch_time,source_line,n1,n2,n3,n4,n5,n6,n7,n8,n9,n10,'
                   'raw_json,dirty,first_seen_at,draw_hash_version,draw_hash_v2) VALUES(?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?,?)',
                   (issue, wall, wall+40, SCOPE, *numbers, json.dumps(dict(engineering=True, issue=issue,
                    numbers=numbers)), 0, wall+40, 2, h))
        if i == 0 or i > SHADOW + 800:
            continue
        prev = windows[i-1][1]
        if i > SHADOW:
            request = wall - 59000
            db.execute("INSERT INTO v57_analysis_request_r36(target_issue,base_issue,status,generation,request_at,"
                       "deadline_at,started_at,finished_at,attempts,last_stage,error_code,request_hash,last_transition_at)"
                       " VALUES(?,?,'EXPIRED',?,?,?,?,?,1,?,?,?,?)", (issue,prev,i,request,wall,request+5,wall+3,
                       SCOPE,SCOPE,digest(f'R36|{prev}|{issue}|{i}|{request}'),wall+3))
            continue
        position = (i-1) % 10 + 1
        actual = numbers[position-1]
        pick = windows[i-1][2][:3]
        hit = int(actual in pick)
        record = digest(f'{SCOPE}|{prev}|{issue}|{position}|{pick}')
        request = wall - 59000
        db.execute("INSERT INTO v57_shadow_observation_r35(target_issue,game_code,base_issue,position,n1,n2,n3,"
                   "lane,decision_action,reject_code,bundle_hash,contract_hash,authorization_hash,record_hash,created_at,"
                   "model_proven,pre_draw_frozen,settled,actual_number,hit_label,settled_at,settlement_hash,runtime_version,"
                   "request_at,commit_at,deadline_at) VALUES(?,'Binance1-PK10',?,?,?,?,?,'SHADOW','SHADOW',?,?,?,?,?,?,0,1,1,?,?,?,?,?,?,?,?)",
                   (issue,prev,position,*pick,SCOPE,digest('bundle|'+record),digest('contract|'+record),'',record,
                    request+5,actual,hit,wall+100,digest(f'{SCOPE}|{record}|{actual}|{hit}'),SCOPE,request,request+5,wall))
    first = windows[0][0] - count * MINUTE
    body = sha256()
    size = 0
    for row in stage_rows(first, count):
        line = (row[1]+','+row[3]+'\n').encode('ascii')
        size += len(line)
        body.update(line)
    db.execute("INSERT INTO r31_history_import_run(job_id,source_hash,parser_abi,source_path,source_bytes,data_role,"
               "status,owner_epoch,fence,owner_pid,owner_boot,lease_elapsed_ms,created_at,cursor_line)"
               " VALUES(?,?,'R31_HISTORY_CSV_V1',?,?,'REPLAY_ONLY_CANONICAL_OLDER','STAGING',?,1,0,?,0,?,?)",
               (JOB,body.hexdigest(),SCOPE,size,SCOPE,SCOPE,instant(first),count))
    db.executemany('INSERT INTO r31_history_import_row(job_id,issue,ordinal,numbers,status,source_line,row_hash) '
                   'VALUES(?,?,?,?,?,?,?)', stage_rows(first,count))
    db.execute('INSERT INTO app_state(state_key,state_value,updated_at) VALUES(?,?,?)',
               (SCOPE, f'{tail}|{count}|{JOB}', instant(windows[-1][0])))


def inspect(path, tail, count):
    with sqlite3.connect(path.resolve().as_uri()+'?mode=ro&immutable=1',uri=True) as db:
        check(db.execute('PRAGMA quick_check').fetchall()==[('ok',)],'INTEGRITY')
        check(db.execute('SELECT state_value FROM app_state WHERE state_key=?',(SCOPE,)).fetchall()
              == [(f'{tail}|{count}|{JOB}',)],'ROOT')
        check(db.execute('SELECT count(*) FROM trades').fetchone()==(0,), 'TRADE')
        check(db.execute('SELECT data_role,status,cursor_line,publish_seq FROM r31_history_import_run WHERE job_id=?',
                         (JOB,)).fetchall()==[('REPLAY_ONLY_CANONICAL_OLDER','STAGING',count,0)], 'STAGING_SCOPE')
        check(db.execute('SELECT count(*) FROM draws WHERE issue BETWEEN ? AND ?', (MISSING[0],MISSING[-1])).fetchone()
              ==(0,), 'MISSING_RANGE')
        check(db.execute('SELECT count(*) FROM draws WHERE issue>? AND dirty=0', (BASE,)).fetchone()==(tail,), 'TAIL')
        expected={'hot': HOT, 'staging':count, 'requests':800, 'shadow':SHADOW}
        result={}
        for key, query in QUERIES.items():
            h=sha256()
            n=0
            arg=(JOB if key=='staging' else SCOPE,)
            for row in db.execute(query,arg):
                n+=1
                if key=='shadow':
                    check(row[-3:]==('SHADOW',0,1) and row[7]==int(row[6] in row[3:6]), 'SHADOW')
                if key=='staging':
                    check(row[5]==digest(f'{row[0]}|{row[2]}|IMPORTED|null|{row[4]}') and row[4]==n, 'STAGING')
                if key=='hot':
                    check(sorted(row[5:])==list(range(1,11)) and
                          row[4]==digest('R815_DRAW_V2|'+row[0]+'|'+'|'.join(map(str,row[5:]))), 'DRAW')
                if key=='requests':
                    check(row[4]=='EXPIRED' and row[3]==digest(f'R36|{row[1]}|{row[0]}|{row[2]}|{row[5]}'), 'REQUEST')
                h.update(('|'.join(map(str,row))+'\n').encode('ascii'))
            check(n==expected[key], 'COUNT_'+key)
            result[key]=dict(rows=n,sha256=h.hexdigest())
        indices=db.execute("SELECT name FROM sqlite_master WHERE type='index' ORDER BY name").fetchall()
        plans=[r[3] for r in db.execute('EXPLAIN QUERY PLAN '+QUERIES['staging'],(JOB,))]
        check(any('r31_history_import_order' in x for x in plans),'ORDER_INDEX')
        pages,free,size=(db.execute('PRAGMA '+name).fetchone()[0] for name in ('page_count','freelist_count','page_size'))
        return dict(scope=SCOPE,independentFuture=False,formalSettlement=None,firstGap=MISSING[0],lastGap=MISSING[-1],
                    tail=tail,counts=result,tradeRows=0,usedBytes=(pages-free)*size,freePages=free,indexCount=len(indices),
                    indexSetSha256=digest('\n'.join(a[0] for a in indices)),stagingPlan=plans)


def make(source, destination, tail, count):
    check(source.is_file() and source.resolve()!=destination.resolve(), 'SOURCE')
    # Never edit a device database or restore a partially generated fixture in place.
    with destination.open('xb'):
        pass
    with sqlite3.connect(source.resolve().as_uri()+'?mode=ro&immutable=1',uri=True) as prior, sqlite3.connect(destination) as db:
        prior.backup(db)
        db.execute('PRAGMA journal_mode=DELETE')
        db.execute('PRAGMA foreign_keys=ON')
        db.execute('BEGIN IMMEDIATE')
        populate(db,tail,count)
    return inspect(destination,tail,count)


if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('source',type=Path)
    p.add_argument('destination',type=Path)
    p.add_argument('--tail',type=int,choices=[13,14],required=True)
    p.add_argument('--count',type=int,default=131072)
    a=p.parse_args()
    print(json.dumps(make(a.source,a.destination,a.tail,a.count),sort_keys=True))
