"""Offline audit of retained 294 evidence. No issue, action, hash or model data in output."""
import argparse
from collections import Counter
import datetime
import hashlib
import json
import math
from pathlib import Path
import sys


def check(valid, name):
    if not valid:
        raise ValueError(name)


def hash_of(*fields):
    return hashlib.sha256('|'.join(map(str, fields)).encode()).hexdigest()


def seq(s):
    n = int(s[8:])
    check(len(s) == 12 and s.isdigit() and 1 <= n <= 1440, "sequence")
    return datetime.date.fromisoformat(s[:8]).toordinal() * 1440 + n


def summary(rows):
    n = len(rows)
    k = sum(int(x['hit_label']) for x in rows)
    if not n:
        return dict(n=0, hits=0, rate=None, descriptive_wilson95=None)
    p, z = k / n, 1.95996398454
    r = z * math.sqrt(p*(1-p)/n + z*z/(4*n*n))
    return dict(n=n, hits=k, rate=round(p, 6), descriptive_wilson95=[
        round((p+z*z/(2*n)+sign*r)/(1+z*z/n), 6) for sign in (-1, 1)])


def rank_stats(rows):
    ordered = sorted(rows, key=lambda x:float(x['predictability']))
    check(len({float(x['predictability']) for x in rows}) == len(rows), 'tie_requires_midrank')
    wins = [k for k,x in enumerate(ordered,1) if x['hit_label']=='1']
    n = len(wins)
    auc = (sum(wins)-n*(n+1)/2)/(n*(len(rows)-n))
    losses = max(map(len, ''.join(x['hit_label'] for x in rows).split('1')))
    return dict(descriptive_auc=round(auc,6), longest_miss_run=losses)


def blocks(rows):
    return [rows[i*len(rows)//4:(i+1)*len(rows)//4] for i in range(4)]


def action(x):
    return [int(x[k]) for k in ('position', 'n1', 'n2', 'n3')]


def verify_direct(x, draw, task):
    i = x['target_issue']
    check(i == draw['issue'] == task['target_issue'] == task['draw_issue'], "join")
    check(0 < int(x['commit_at']) < int(draw['open_time']) == int(x['deadline_at'])
          and int(draw['open_time']) <= int(draw['first_seen_at']) <= int(x['settled_at']), 'clock')
    check(draw['n'+x['position']] == x['actual_number'], 'outcome')
    check(draw['draw_hash_v2'] == task['draw_hash'], 'draw_task')
    provenance = hash_of('R36_OOS_PROVENANCE', x['record_hash'], x['snapshot_hash'],
                         x['action_space_hash'], x['history_hash'], draw['draw_hash_v2'], draw['first_seen_at'])
    check(hash_of(provenance, x['actual_number'], x['hit_label']) == x['settlement_hash'], 'oos')


def check_model_use(a, x):
    check(a['candidate_id'] == x['candidate_id'] and a['payload_hash'] == x['model_hash']
          and a['target_issue'] < x['target_issue']
          and int(a['created_at']) < int(x['captured_at']), 'use')


def audit(args):
    code = Path('app/src/main/java/com/ethk3/novaonepro')
    anchors = {'AppConfig':'BET_COST / ODDS', 'CanonicalReasonCP12':'NO_VALID_CERTIFICATE',
               'CanonicalObservationWriterR36':'record.predictability', 'DrawHashR36':'R815_DRAW_V2|',
               'DeferredEvidenceSnapshotR36':'String bundleHash =', 'TargetIssueResolver':'ISSUES_PER_DAY = 1440',
               'OosAfterDrawWriterR36':'R36_OOS_PROVENANCE|', 'FixedResearchWindowR932':'R932_FIXED_CHAMPION|',
               'ChampionProbabilityEvidenceR82':'ORIGINAL_SELECTOR_ACTION_SCHEMA_BUNDLE_MISMATCH',
               'r952/ResearchDirectorR952':'R958_LABEL|', 'r952/MatrixSnapshotBusR952':'MATRIX1|',
               'r952/FeedbackMatrixRegistryR952':'R958_MATRIX_FEEDBACK_V2|'}
    for name, token in anchors.items():
        paths = [root/code/(name+'.java') for root in (args.source, args.candidate)]
        check(all(token in f.read_text(encoding='utf8') for f in paths), 'source_anchor')
    check('r27_live_frozen' in (args.plan/'quality/NOTES.md').read_text(encoding='utf8'), 'prior_scope')
    d = json.loads((args.field/'DIAGNOSTIC_SCOPE.json').read_text(encoding='utf8'))
    data = {row['table']:row for row in d['recentEvidence']}
    count = {row['table']:row['rows'] for row in d['tables']}
    check(len(data) == len(d['recentEvidence']), 'unique_tables')

    def read(table, key='target_issue'):
        t = data[table]
        result = {x[key]:x for x in t['rows']}
        check(t['complete'] and len(t['rows']) == len(result) == t['totalRows'] == t['exportedRows'], 'coverage')
        return result

    draw = read('draws', 'issue')
    s = read('v57_shadow_observation_r35')
    task = read('v57_settlement_task_r36')
    state = read('v57_issue_projection_r926')
    ch = read('research_champion_probability_r82')
    pred = read('r952_candidate_predraw')
    snap = read('r952_matrix_snapshot')
    feedback = read('r952_matrix_feedback')
    queue = read('r952_research_outbox')
    art = read('r952_artifact')
    result = {'role':'retained_cross_version_audit_only', 'java_anchors':len(anchors),
              'retained_table_counts':{k:count[k] for k in ['r27_live_frozen','r27_certificate',
                  'r31_mainline_choice','r31_mainline_freeze','r967_frozen_evaluation_v2','trades']}}
    for i, row in draw.items():
        numbers = [int(row['n'+str(j)]) for j in range(1,11)]
        check(sorted(numbers) == list(range(1,11)) and row['dirty'] == '0' and row['draw_hash_version'] == '2'
              and hash_of('R815_DRAW_V2', i, *numbers) == row['draw_hash_v2'], 'draw_digest')
    result['draw_status'] = []
    for group in blocks(sorted(draw)):
        result['draw_status'].append(dict(status=dict(Counter(task[i]['status'] for i in group)),
                                           shadow=summary([s[i] for i in group if i in s])))
    settled, direct, pending = [], [], []
    for i in sorted(s):
        x = s[i]
        pos, *nums = action(x)
        check(1<=pos<=10 and len(set(nums))==3 and all(1<=v<=10 for v in nums), 'action')
        check(x['lane']==x['decision_action']=='SHADOW' and x['pre_draw_frozen']=='1' and x['model_proven']=='0'
              and x['reject_code']=='MODEL_NOT_PROVEN' and float(x['selected_hit_p'])==-1, 'role')
        reason = json.loads(x['canonical_reason_json'])
        check(reason['detail_code']==x['reject_code'] and reason['code']=='NO_VALID_CERTIFICATE'
              and reason['target_issue']==i and reason['source_hash']==x['history_hash']
              and reason['entity_id']=='CANONICAL:'+x['record_hash'] and reason['attempt_id']==x['analysis_attempt_id'], 'reason')
        fields = ('policy code detail_code entity_id target_issue attempt_id source_hash observed_wall_ms '
                  'observed_elapsed_ms retryable').split()
        vals = [str(reason[k]).lower() if k=='retryable' else str(reason[k]) for k in fields]
        check(hash_of(''.join(str(len(v))+':'+v for v in vals)) == x['canonical_reason_hash'], 'reason_hash')
        check(x['base_issue']==x['history_max_issue'] and seq(i)==seq(x['base_issue'])+1
              and 0<int(x['request_at'])<=int(x['commit_at'])<int(x['deadline_at']), 'boundary')
        if x['base_issue'] in draw:
            base = draw[x['base_issue']]
            check(int(base['open_time'])+60000==int(x['deadline_at'])
                  and int(base['first_seen_at'])<=int(x['request_at']), 'base_time')
        if x['settled']=='0':
            check(i not in task and i not in draw and x['hit_label']=='-1', 'unresolved')
            pending.append(i)
            continue
        check(x['settled']=='1' and task[i]['status']=='COMPLETED'
              and int(x['settled_at'])>int(x['commit_at']) and 1<=int(x['actual_number'])<=10
              and int(x['hit_label'])==int(int(x['actual_number']) in nums), 'label')
        settled.append(x)
        if i in draw:
            verify_direct(x, draw[i], task[i])
            direct.append(x)
    check(sum(task[i]['status']=='COMPLETED' for i in draw)==len(direct), 'draw_coverage')
    result['shadow'] = dict(rows=len(s), settled=summary(settled), unresolved=len(pending),
        unresolved_states=dict(Counter(state[i]['current_state'] for i in pending)),
        direct=summary(direct), direct_with_base=sum(x['base_issue'] in draw for x in direct),
        other=summary([x for x in settled if x['target_issue'] not in draw]),
        versions_all=len(set(x['runtime_version'] for x in s.values())),
        versions_settled=len(set(x['runtime_version'] for x in settled)),
        from294=sum(x['runtime_version'].endswith('577311294') for x in s.values()),
        last_retained_release=summary([x for x in settled if x['runtime_version']==settled[-1]['runtime_version']]),
        time_quarters=[summary(g) for g in blocks(settled)], probability_known=0)
    result['score_diagnostic'] = dict(all=rank_stats(settled), quarters=[rank_stats(g) for g in blocks(settled)])
    rank = []
    for group in blocks(settled):
        ordered = sorted(group, key=lambda x:float(x['predictability']))
        rank.append([summary(b)['hits'] for b in blocks(ordered)])
    result['within_quarter_ascending_predictability_hits'] = rank
    same = []
    for i in sorted(ch):
        row, x = ch[i], s[i]
        check(action(row)==action(x) and x['settled']=='1' and int(x['commit_at'])<int(row['frozen_at'])
              <int(x['settled_at']), 'champion_match')
        proof = json.loads(row['proof_json'])
        check(hash_of(row['proof_json'])==row['proof_hash'] and action(proof)==action(row)
              and all(proof[k]==row[k] for k in 'target_issue bundle_hash input_hash selection_hash champion_prediction_hash probability calibration_hash status reason'.split()), 'champion_proof')
        check(row['status']=='MISSING' and row['reason']=='ORIGINAL_SELECTOR_ACTION_SCHEMA_BUNDLE_MISMATCH'
              and row['probability'] is None and not row['calibration_hash'] and not proof['may_authorize_real']
              and proof['original_calibration_proven'] is False and proof['original_calibration_support_n']==0
              and proof['original_calibration_ece']==1 and proof['original_calibration_selection_hash']=='UNBOUND'
              and proof['original_calibration_input_schema']=='UNBOUND'
              and row['selection_hash']!=proof['original_calibration_selection_hash'], 'champion_missing')
        same.append(x)
    late = [x for x in same if int(ch[x['target_issue']]['frozen_at'])>=int(x['deadline_at'])]
    result['champion_overlap'] = dict(same_shadow=summary(same), direct=summary([x for x in same if x['target_issue'] in draw]),
        others=summary([x for x in settled if x['target_issue'] not in ch]),
        quarters=[summary(g) for g in blocks(same)], missing_unbound=len(same), reached_shadow_deadline=len(late),
        reached_with_draw=sum(x['target_issue'] in draw for x in late))
    check(set(pred)==set(snap) and set(feedback)==set(queue)=={i for i in pred if pred[i]['settled']=='1'}
          and set(art)=={i for i in queue if queue[i]['state']=='COMPLETED'}, 'stream_scope')
    for i, p in pred.items():
        m, t = snap[i], task[i]
        check(p['evidence_role']=='TRAIN_STREAM_V2' and t['status']=='COMPLETED'
              and m['snapshot_hash']==hash_of('MATRIX1', i, m['feature_hash'], m['payload_hash'])
              and m['payload_hash']==p['snapshot_hash'] and m['state']=='PREDRAW_FROZEN'
              and 0<int(m['created_at'])<=int(p['captured_at'])<int(t['completed_at']), 'snapshot')
        mask = int(p['prediction_mask'])
        check(0<mask<1024 and mask.bit_count()==3, 'mask')
        if i in draw:
            check(int(p['captured_at'])<min(int(draw[i][k]) for k in ['open_time','first_seen_at']), 'pred_time')
        if p['settled']=='0':
            continue
        f, q = feedback[i], queue[i]
        numbers = f['actual_numbers'].split(',')
        check(sorted(map(int,numbers))==list(range(1,11)) and numbers[int(p['position'])-1]==p['actual_number']
              and numbers[int(s[i]['position'])-1]==s[i]['actual_number']
              and hash_of('R815_DRAW_V2',i,*numbers)==t['draw_hash'], 'matrix_actual')
        check(f['settlement_hash']==p['settlement_hash']==t['settlement_hash']==q['settlement_hash']
              and f['completed_at']==t['completed_at'] and f['frozen_at']==m['created_at']
              and f['snapshot_hash']==m['snapshot_hash'] and seq(f['effective_from_issue'])==seq(i)+1
              and f['label_hash']==hash_of('R958_MATRIX_LABEL',i,f['actual_numbers'],f['settlement_hash'])
              and f['feedback_hash']==hash_of('R958_MATRIX_FEEDBACK_V2',f['snapshot_hash'],f['label_hash'],f['effective_from_issue']), 'matrix_feedback')
        check(int(p['hit'])==(mask>>(int(p['actual_number'])-1))&1
              and hash_of('R958_LABEL',i,p['candidate_id'],mask,p['position'],p['actual_number'],p['settlement_hash'],p['snapshot_hash'])==p['label_hash']==q['label_hash']
              and q['model_input_hash']==p['input_hash'] and q['candidate_id']==p['candidate_id'], 'pred_label')
    lineage = {a['artifact_hash']:a for a in art.values()}
    check(len(lineage)==len(art)==len({a['parent_hash'] for a in art.values()})
          and sum(not a['parent_hash'] for a in art.values())==1, 'lineage_keys')
    for a in art.values():
        if a['parent_hash']:
            parent = lineage[a['parent_hash']]
            check(parent['candidate_id']==a['candidate_id'] and parent['target_issue']<a['target_issue']
                  and int(parent['created_at'])<int(a['created_at']), 'lineage_order')
    uses, first = [], []
    for i, a in art.items():
        check(a['training_kind']=='LEGACY_ONLINE' and a['delivery_hash']==queue[i]['delivery_hash']
              and a['candidate_id']==queue[i]['candidate_id'] and hash_of(a['model_payload'])==a['payload_hash']
              and int(a['created_at'])>=int(task[i]['completed_at']), 'artifact')
        matched = sorted(k for k,x in pred.items() if x['model_hash']==a['payload_hash'])
        for k in matched:
            check_model_use(a, pred[k])
        uses.append(len(matched))
        if matched:
            first.append(matched[0])
    check(len(set(a['payload_hash'] for a in art.values()))==len(art), 'unique_payload')
    def pairs(ids):
        cnt = Counter((int(pred[i]['hit']),int(s[i]['hit_label'])) for i in ids if pred[i]['settled']=='1')
        return dict(settled=sum(cnt.values()),both=cnt[1,1],candidate_only=cnt[1,0],shadow_only=cnt[0,1],neither=cnt[0,0])
    result['training_only'] = dict(freezes=len(pred), matrix_feedback=len(feedback), candidates=len({p['candidate_id'] for p in pred.values()}),
        pairs=pairs(feedback), pairs_with_draw=pairs(set(feedback)&set(draw)),
        pairs_same_position=pairs([i for i in feedback if pred[i]['position']==s[i]['position']]),
        paired_champion_overlap=len(set(feedback)&set(ch)), queue=dict(Counter(q['state'] for q in queue.values())),
        proof_rejected=sum(bool(x['proof_error']) for x in pred.values()), artifacts=len(art),
        open_without_error_with_draw=sum(i in draw and p['settled']=='0' and not p['proof_error'] for i,p in pred.items()),
        rejected_reached_deadline=sum(bool(p['proof_error']) and int(p['captured_at'])>=int(s[i]['deadline_at']) for i,p in pred.items()),
        use_histogram=dict(Counter(uses)), distinct_used=len(first), first_use_pairs=pairs(first))
    x = direct[0]
    i = x['target_issue']
    a = next(a for a in art.values() if a['payload_hash']==pred[first[0]]['model_hash'])
    p = pred[first[0]]
    tests = [
        (verify_direct, (dict(x,commit_at=x['deadline_at']),draw[i],task[i]), 'clock'),
        (verify_direct, (dict(x,settlement_hash=task[i]['settlement_hash']),draw[i],task[i]), 'oos'),
        (verify_direct, (x,draw[i],dict(task[i],draw_hash=''),), 'draw_task'),
        (check_model_use, (dict(a,created_at=p['captured_at']),p), 'use'),
        (check_model_use, (dict(a,candidate_id='other'),p), 'use'),
        (check_model_use, (dict(a,target_issue=p['target_issue']),p), 'use')]
    for fn, values, wanted in tests:
        try:
            fn(*values)
        except ValueError as ex:
            check(str(ex)==wanted,'unexpected_fault')
        else:
            raise ValueError('missed_fault')
    result['rejected_mutations'] = len(tests)
    return result


if __name__=='__main__':
    parser=argparse.ArgumentParser()
    for k in ('source','candidate','field','plan'):
        parser.add_argument('--'+k,type=Path,required=True)
    try:
        print(json.dumps(audit(parser.parse_args()),sort_keys=True,ensure_ascii=False))
    except Exception as ex:
        print('signal audit failed at line',__import__('traceback').extract_tb(ex.__traceback__)[-2].lineno,
              type(ex).__name__,file=sys.stderr)
        raise SystemExit(1)
