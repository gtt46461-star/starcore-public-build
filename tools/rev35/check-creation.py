"""Independent, read-only check for the saved synthetic development databases."""
import argparse,hashlib,json,sqlite3,contextlib
from pathlib import Path
from datetime import datetime,timezone
def digest(text):
    return hashlib.sha256(text.encode() if isinstance(text,str) else text).hexdigest()
def fields(values):
    return digest(''.join(f'{len(str(v).encode())}:{v}' for v in values))
def one(cursor):
    row=cursor.fetchone()
    assert row is not None and cursor.fetchone() is None
    return row

def check(filename,ideas,strategies):
    with contextlib.closing(sqlite3.connect(filename.resolve().as_uri()+'?mode=ro',uri=True)) as db:
        db.row_factory=sqlite3.Row
        db.execute('PRAGMA query_only=ON')
        assert one(db.execute('PRAGMA integrity_check'))[0]=='ok'
        assert not db.execute('PRAGMA foreign_key_check').fetchall()
        assert one(db.execute('SELECT count(*) FROM r29_qual_receipt'))[0]==0
        draws=list(db.execute('SELECT * FROM draws ORDER BY issue'))
        assert len(draws)==2400
        for i,r in enumerate(draws):
            midnight=int(datetime.strptime(r['issue'][:8],'%Y%m%d').replace(tzinfo=timezone.utc).timestamp())
            assert r['open_time']==midnight*1000+60000*int(r['issue'][8:])+3000
            assert r['first_seen_at']==r['open_time']+(69000 if i==99 else 600)
            assert not i or draws[i-1]['open_time']+60000==r['open_time']
            assert not r['dirty'] and sorted(r[4:])==list(range(1,11))
        dataset=one(db.execute('SELECT DISTINCT dataset FROM r24_formula_execution'))[0]
        counts=dict(db.execute('SELECT state,count(*) FROM r27_policy GROUP BY state'))
        proofs={}
        for r in db.execute('SELECT * FROM r24_formula_execution'):
            assert fields(['r24_formula_execution',*list(r)[:-1]])==r['proof'],r['policy']
            assert 0<=r['hits']<=r['acts']<=r['select_n'] and r['train_to']<r['select_from']
            assert 0<=max(r['fit_n'],r['changed_n'])<=r['train_n']
            if r['acts'] and (r['fit_n'] or r['changed_n']):
                proofs[(r['policy'],r['dataset'],r['generation'])]=r
        unique=set()
        for r in db.execute("SELECT * FROM r24_formula_catalog f JOIN r27_policy p ON f.policy=p.policy_hash WHERE p.state='BORN' AND f.source='OBSERVED_PROBE'"):
            link=(r['policy'],r['dataset_hash'],r['birth_generation'])
            if link not in proofs: continue
            unique.add((r['probe'],r['actions']))
            if r['idea'] and r['idea']!='DESCRIPTOR_ONLY_NO_STRUCTURAL_FORMULA':
                ideas.add(r['idea'])
                strategies.add(r['strategy'])
        assert len(unique)>=10
        studies=[]
        for row in db.execute('SELECT * FROM r24_study_development'):
            key=(row['child'],row['dataset'],row['generation'])
            rec=proofs[key]
            assert digest(row['detail'])==row['checksum']
            detail=json.loads(row['detail'])
            assert detail['independentFuture']==False and detail['scope']=='DEVELOPMENT_SELECT_ONLY'
            assert detail['trainingId']==row['training_id']==digest('TRAIN_AND_SELECT_R24_1|'+'|'.join(map(str,[row['proposal'],*key])))
            e=detail['executionR35']
            assert e['trainedAndUsed'] and e['proof']==rec['proof'] and e['trace']==rec['trace']
            assert detail['actions']==rec['acts'] and detail['hits']==rec['hits']
            use=one(db.execute('SELECT * FROM r30r1_consume WHERE proposal_id=?',(row['proposal'],)))
            assert use['receipt_hash']==digest('|'.join(map(str,[row['proposal'],row['child'],row['generation'],use['consumer_version']])))
            proposal=one(db.execute('SELECT * FROM r30r1_proposal WHERE proposal_id=?',(row['proposal'],)))
            assert digest(proposal['payload_json'])==proposal['payload_hash'] and proposal['state']=='CONSUMED'
            data=json.loads(proposal['payload_json'])
            actual=one(db.execute("SELECT spec_json FROM r27_policy WHERE policy_hash=? AND dataset_hash=? AND birth_generation=? AND state='BORN'",key))[0]
            assert json.loads(actual)==json.loads(data['candidate']) and data['candidateHash']==row['child']
            assert use['child_policy_hash']==row['child'] and use['source_generation']==row['generation']
            plan=data['actionContractR31']
            for run in data['sourceRuns']:
                result=one(db.execute("SELECT r.summary_json,m.payload_json FROM r30r1_analysis_run r JOIN r30r1_research_measure m USING(run_id) WHERE r.run_id=? AND m.measure_key=? AND r.status='COMMITTED' AND r.dataset_hash=? AND r.role='SELECT'",(run,plan['sourceViews'][run],row['dataset'])))
                assert result[0]==result[1] and digest(result[0])==plan['sourceHashes'][run]
                if plan['sourceViews'][run]=='MATRIX:CROSS_POSITION_FLOW':
                    edge=plan['crossSelectionR24']
                    tensor=json.loads(result[1])['frame']
                    i=tensor['rows'].index('targetPosition'+str(edge['target']))
                    j=tensor['columns'].index('sourcePosition'+str(edge['source'])+'@lag'+str(edge['lag']))
                    assert edge['run']==run and edge['source']!=edge['target'] and edge['policyHash']==row['child']
                    for attr in ('values','present','support'):
                        assert tensor[attr][i][j]==edge[attr]
                    arm=plan['ablations'][0]
                    assert arm['budgetWith']==arm['budgetWithout'] and arm['withHash']==row['child']!=arm['withoutHash']
                    assert arm['role']=='SELECT' and not arm['formalEvidenceInherited']
                    studies.append(dict(policy=row['child'],fit=rec['fit_n'],updates=rec['changed_n'],scored=rec['select_n'],actions=rec['acts'],hits=rec['hits'],source=edge['column'],target=edge['target'],support=edge['support'],delta=edge['values'],proposal=row['proposal'],receipt=use['receipt_hash'],evidence=rec['proof'],comparison={k:arm[k] for k in ['meanGain','lower95','upper95','evaluatedCalendarIssues','completeBlocks','effectiveness']}))
        assert studies
        return dict(name=filename.name,dataset=dataset,first=draws[0]['issue'],last=draws[-1]['issue'],sha256=digest(filename.read_bytes()),states=counts,executedAndActed=len(proofs),distinctProbes=len(unique),studies=studies)

if __name__=='__main__':
    if not __debug__: raise RuntimeError('Run without -O')
    parser=argparse.ArgumentParser()
    parser.add_argument('directory',type=Path)
    parser.add_argument('--count',type=int,default=3)
    a=parser.parse_args()
    ideas,strategies=set(),set()
    verified=[check(a.directory/f'synthetic-round-{i}.db',ideas,strategies) for i in range(a.count)]
    assert len(set(x['dataset'] for x in verified))==len(verified)
    assert all(x['last']<y['first'] for x,y in zip(verified,verified[1:]))
    assert len(ideas)>=6 and len(strategies)>=20
    print(json.dumps(dict(synthetic=True,scope='SELECT',independentFuture=False,distinctIdeasServed=len(ideas),distinctStrategiesServed=len(strategies),rounds=verified),indent=2,ensure_ascii=False))
