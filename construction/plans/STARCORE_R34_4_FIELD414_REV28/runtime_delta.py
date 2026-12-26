#!/usr/bin/env python3
"""Join the 414 incident queues. Read-only, Python 3.9+, ZIP or extracted folder."""
from collections import Counter, defaultdict
from contextlib import nullcontext
from hashlib import sha256
from pathlib import Path
import json
import sys
import zipfile

def check(ok, note):
    if not ok:
        raise ValueError(note)

def digest(s):
    return sha256(s.encode()).hexdigest()

def audit(d):
    check(d['snapshotSha256']=='1732b9e47ee922615e8393de852d653fa877fc903bc946a900392e61567d0917'
          and d['sourceCommit']=='e60d20a39ad3fcd6173761779d892e885d47242a','414 incident only')
    tables={q['table']:q for q in d['recentEvidence']}
    def rows(name):
        obj=tables[name]
        check(obj['complete'] is True and obj['totalRows']==len(obj['rows']),name)
        return obj['rows']
    def unique(name, key='target_issue'):
        data=rows(name)
        out={i[key]:i for i in data}
        check(len(data)==len(out),name+' duplicate')
        return out
    version='R34.2-B12-2026-12-23-577311414'
    start=int(unique('v57_runtime_epoch_r925','epoch_id')['release-577311414']['started_at'])
    draws=unique('draws','issue')
    s=unique('v57_settlement_task_r36')
    p=unique('v57_issue_projection_r926')
    o=unique('v57_shadow_observation_r35')
    r=unique('research_rolling_event_r343')
    keys={k for k,i in o.items() if i['runtime_version']==version}
    check(keys=={k for k,i in o.items() if int(i['created_at'])>=start},'version/time disagreement')
    settled={k for k in keys if o[k]['settled']=='1'}
    q=rows('r24_post_retry')
    keyed={(i['source'],i['target'],i['candidate'],i['terminal']):i for i in q}
    check(len(keyed)==len(q),'duplicate POST key')
    out={'414_shadow':len(keys),'414_settled':len(settled),
         '414_projection':Counter(p[k]['current_state'] for k in settled)}
    for i in q:
        k=i['target']
        nums=[int(draws[k]['n'+str(n)]) for n in range(1,11)]
        check(sorted(nums)==list(range(1,11)) and draws[k]['dirty']=='0','invalid draw')
        dh=digest('R815_DRAW_V2|'+k+'|'+ '|'.join(map(str,nums)))
        check(dh==draws[k]['draw_hash_v2']==s[k]['draw_hash']==i['input_hash']
              and s[k]['status']=='COMPLETED' and s[k]['settlement_hash']==i['terminal']
              and 0<int(draws[k]['open_time'])<=int(s[k]['completed_at']),'draw or settlement mismatch')
    out['all_POST_keys_with_checked_draw_and_terminal']=len(q)
    out['RETRY_due_by_last_draw_first_seen']=sum(i['state']=='RETRY' and
        int(i['wake_after'])<=int(draws[max(draws)]['first_seen_at']) for i in q)
    for source in ['BRIDGE','ROLLING']:
        out['414_'+source]=Counter(i['state']+'_attempts_'+i['attempts'] for i in
            (keyed[source,k,'',s[k]['settlement_hash']] for k in settled))
    receipts=[]
    for k in sorted(settled):
        done=keyed['ROLLING',k,'',s[k]['settlement_hash']]['state']=='DONE'
        check(done==(k in r),'rolling event vs ACK')
        if done:
            raw='|'.join(['R343_SETTLED_LEARNING_SOURCE',k,s[k]['draw_hash'],s[k]['settlement_hash'],s[k]['completed_at']])
            check(digest(raw)==r[k]['receipt_hash'] and all(r[k][f]==s[k][f] for f in
                  ('draw_hash','settlement_hash','completed_at')), 'receipt mismatch')
            receipts.append(k)
    out['414_verified_rolling_receipts']=receipts
    tasks=unique('v57_research_task_r967','task_id')
    lanes=unique('v57_research_lane_cursor_r967','lane')
    active={k:tasks[v['active_task_id']] for k,v in lanes.items()}
    check(all(t['candidate_id']=='lane:'+k and t['kind']=='MAINTENANCE' for k,t in active.items()),'lane identity')
    out['maintenance_active']=Counter(t['status'] for t in active.values())
    out['lane_desired']=Counter(t['desired_issue'] for t in lanes.values())
    out['lanes_unserved']=sorted(int(k) for k,t in lanes.items() if not t['served_issue'])
    out['lane_max_cumulative_attempts']=max((int(i['attempt_count']),k) for k,i in active.items())
    out['tasks_created_since_release_clock']=Counter(t['kind'] for t in tasks.values() if int(t['created_at'])>=start)
    out['R952_unsettled']={i['target_issue']:[s[i['target_issue']]['status'],i['target_issue'] in draws,
        ('R952',i['target_issue'],i['candidate_id'],s[i['target_issue']]['settlement_hash']) in keyed]
        for i in rows('r952_candidate_predraw') if i['settled']=='0'}
    out['R952_outbox']=Counter(i['state'] for i in rows('r952_research_outbox'))
    can=unique('v57_draw_canonical_r811')
    prov=tables['v57_draw_provenance_r811']
    check(prov['scope']=='LAST_5000_IN_STABLE_TABLE_ORDER' and len(prov['rows'])==5000,'provenance scope')
    groups=defaultdict(list)
    for x in prov['rows']:
        groups[x['parsed_issue']].append(x)
    out['tail5000_provenance_two_records_one_endpoint_one_empty']=sum(
        len(v)==2 and can[k]['source_count']=='2' and len({i['endpoint_id'] for i in v})==1
        and sum(i['raw_payload_sha256']==digest('') for i in v)==1 for k,v in groups.items())
    return out

if __name__=='__main__':
    source=Path(sys.argv[1])
    name='DIAGNOSTIC_SCOPE.json'
    with (nullcontext(None) if source.is_dir() else zipfile.ZipFile(source)) as z:
        if z:
            check(z.namelist().count(name)==1 and z.getinfo(name).file_size<90000000,'invalid member')
        print(json.dumps(audit(json.loads(z.read(name) if z else (source/name).read_bytes())),indent=2,sort_keys=True))
