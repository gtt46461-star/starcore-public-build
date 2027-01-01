"""Strict isolated regression supplement. Never run against field reports for certification."""
from collections import Counter
import argparse
import hashlib
import json
import math
from pathlib import Path
import struct
import sys
from zipfile import ZipFile
import chart_grid
import join_check as joint
from report_check import need, parse, digest, word, count, Invalid

v = joint.v


def sha(b):
    return hashlib.sha256(b).hexdigest()


def compact(data):
    return json.dumps(data, ensure_ascii=False, separators=(',', ':'), allow_nan=False).encode()


def equal(a, b):
    return json.dumps(a, sort_keys=True) == json.dumps(b, sort_keys=True)


def artifact(folder, doc, key, limit=64 << 20):
    files = doc['_execution']['files']
    need(word(key) and key in files and digest(files[key]), 'MISSING_ARTIFACT')
    p = folder / key
    need(not Path(key).is_absolute() and folder in p.parents and p.resolve() == p
         and p.is_file() and 0 < p.stat().st_size <= limit, 'INVALID_ARTIFACT')
    with p.open('rb') as f:
        need(hashlib.file_digest(f, 'sha256').hexdigest() == files[key], 'ARTIFACT_HASH')
    return p


def grid(folder, doc):
    path = artifact(folder, doc, doc['chartGridRef'])
    chart_grid.check(doc, folder)
    g = parse(path.read_bytes())
    refs, logs = g['evidence'], {}
    for name in set(refs.values()):
        with artifact(folder, doc, name).open('rb') as f:
            for line in f:
                need(len(line) <= 4 << 20 and line.endswith(b'\n'), 'LOG_LINE')
                item = parse(line)
                key = item['key']
                need(key not in logs and refs.get(key) == name, 'LOG_INDEX')
                logs[key] = item
    need(logs.keys() == refs.keys(), 'LOG_MISSING')
    checked = set()
    for cell in g['cells']:
        for visit in cell['visits']:
            o = visit['observed']
            def lookup(key, kind):
                x = logs[key]
                need(key not in checked and x['kind'] == kind
                     and x['view'] == cell['view'] and x['case'] == cell['case']
                     and all(x[k] == visit[k] for k in ('recheckId','processSession','scopeId','step'))
                     and x['appCommit'] == g['appCommit'] and x['appTree'] == g['appTree'],
                     'VISIT_BINDING')
                checked.add(key)
                return x
            visit_log = lookup(visit['visitRef'], 'VISIT')
            q = lookup(visit['queryRef'], 'QUERY')
            need(visit_log['stateVisible'] is True and visit_log['triggeredLearning'] is False
                 and visit_log['reasonCode'] == q['reasonCode'] == visit['reasonCode'], 'VIEW_STATE')
            if cell['case'] != 'DATA':
                need(q['values'] is None, 'FALSE_DATA')
                continue
            def frame(x):
                parts = [x['buildId'], x['scopeId'], x['view'], x['role'],
                         x['sourceFrameKey'], x['originalSha256R35']]
                need(all(map(word, parts)) and x['role'] == o['role']
                     and parts[-1] == o['originalSha256R35']
                     and sha(compact(parts)) == o['frameHash'], 'FRAME_PREIMAGE')
            d = lookup(o['drawRef'], 'DRAW')
            frame(q)
            frame(d)
            need(type(q['values']) is list and len(q['values']) == visit['sampleCount']
                 and all(type(i) in (int,float) and math.isfinite(i) for i in q['values'])
                 and sha(compact(q['values'])) == visit['expectedValuesSha256']
                 and sha(compact(d['values'])) == visit['drawnValuesSha256']
                 and all(equal(d[k], o[k]) for k in ('displaySha256','drawnMarks','visibleMarks')),
                 'DRAW_VALUES')
            if o['consumed'] is True:
                use = lookup(o['consumerRef'], 'BACKGROUND_READBACK')
                frame(use)
                need(use['runId'] == o['runId'] and use['origin'] == 'BACKGROUND'
                     and word(use['receiptKey']) and digest(use['receiptSha256'])
                     and use['status'] == 'CONSUMED', 'USE_BINDING')
                proof = use['receiptJson'].encode()
                original = parse(proof)
                need(sha(proof) == use['receiptSha256']
                     and all(original[k] == use[k] for k in ('runId','receiptKey','scopeId','buildId',
                          'sourceFrameKey','originalSha256R35','view','role','status')), 'USE_ORIGINAL')
    need(checked == logs.keys(), 'UNUSED_LOG')
    return len(checked)


def allocation(b, chart, root):
    """Read original strings from r33_research_applied and r30r1_research_measure."""
    o = chart['observed']
    run = o['runId']
    g = b['generation']
    need(count(g) and o['consumed'] is True and o['consumerRef'] == b['receiptRef']
         and o['frameHash'] == sha(compact([b['buildId'], root['scopeId'], 'R08', 'TRAIN',
                                          b['sourceFrameKey'], o['originalSha256R35']]))
         and word(b['sourceFrameKey']), 'R08_FRAME')
    after = sha(b['appliedJson'].encode())
    key = sha(f'R33_ACTION1|{run}|R08|BUDGET_APPLIED|MAIN_REPAIR1|GEN:{g}|FAMILY_ALLOCATION|{after}'.encode())
    n, draw, fit = (parse(b[k].encode()) for k in ('nextUseJson','drawJson','fitJson'))
    alloc = parse(b['appliedJson'].encode())
    need(key == b['consumeKey'] == n['actionReceipt'] and n['sourceRun'] == run
         and n['role'] == 'TRAIN' and n['view'] == 'R08' and equal(n['generation'],g+1)
         and digest(n['beforeHash']) and n['beforeHash'] != after == n['afterHash']
         and digest(n['inputHash']) and digest(n['productHash'])
         and b['inputHash'] == n['inputHash'] and b['productHash'] == n['productHash']
         and type(alloc) is dict and alloc and all(map(count, alloc.values())) and sum(alloc.values()) > 0
         and equal(alloc,n['actualAllocation']) and equal(alloc,n['actualInvocations']), 'NEXT_USE')
    for x in (draw, fit):
        need(x['key'] == key and x['run'] == run and x['after'] == after
             and equal(x['generation'],g+1) and x['scope'] == 'DEVELOPMENT_ONLY'
             and x['object'] == 'FAMILY_ALLOCATION', 'BUDGET_ID')
    need(draw['readRun'] == run and draw['actual'] == after
         and draw['nextUse'] == sha(b['nextUseJson'].encode())
         and draw['status'] == 'OUTPUT' and count(draw['calls']) and count(draw['produced'])
         and 0 < draw['produced'] <= draw['calls'] and count(draw['firstOutput'])
         and fit['draw'] == sha(b['drawJson'].encode()) and fit['dataset'] == root['datasetHash']
         and fit['status'] in ('PAIRED','NO_COMMON_WINDOW')
         and any(count(row[0]) and count(row[1]) and digest(row[2]) and row[4] in ('APPLIED','REPLAY')
                 and row[2] == b['fitChild'] for row in fit['results']), 'BUDGET_OUTPUT')


def training(folder, doc, t, birth, model, events):
    need(t['status'] == 'APPLIED' and birth['status'] == 'BORN'
         and t['creationRef'] == birth['creationRef'] == model['creationRef']
         and t['trainingRef'] == model['trainingRef']
         and digest(birth['parentHash']) and digest(birth['childHash'])
         and birth['parentHash'] != birth['childHash'] == model['childHash']
         and digest(birth['receiptHash']) and birth['receiptHash'] == model['birthReceiptHash']
         and count(birth['generation']) and birth['generation'] > 0
         and digest(t['splitHash']) and t['splitHash'] == model['splitHash']
         and digest(t['datasetHash']) and t['datasetHash'] == model['datasetHash']
         and count(t['trainEndSeq']) and t['appliedRows'] > 0, 'BIRTH_TRAIN')
    full = parse(artifact(folder,doc,model['programRef']).read_bytes())
    parent = parse(artifact(folder,doc,model['parentProgramRef']).read_bytes())
    need(full['policyHash'] == birth['childHash'] and parent['policyHash'] == birth['parentHash']
         and digest(full['structureHash']) and digest(parent['structureHash'])
         and full['structureHash'] != parent['structureHash']
         and full['structureHash'] == model['coldStructureHash']
         and digest(model['behaviorHash']) and digest(model['parentBehaviorHash'])
         and model['behaviorHash'] != model['parentBehaviorHash'], 'NOVELTY_WITNESS')
    batch = model['batch']
    need(type(batch) is list and len(batch)==16 and len({x['origin'] for x in batch})==16
         and t['appliedRows']==t['consumedRows']==16, 'BATCH_SIZE')
    latest = 0
    for x in batch:
        need(count(x['origin']) and count(x['target']) and count(x['h']) and x['h'] in (1,5,10)
             and x['origin'] + x['h'] == x['target'] and digest(x['labelHash'])
             and count(x['sealedMs']) and count(x['matureMs'])
             and x['sealedMs'] < x['matureMs'] <= model['updatedMs'], 'IMMATURE_LABEL')
        latest = max(latest, x['target'])
    need(latest == t['trainEndSeq'] and len({x['sampleKey'] for x in batch})==16
         and all(word(x['sampleKey']) for x in batch), 'BATCH_KEYS')
    files = {k:artifact(folder,doc,model[k]).read_bytes()
             for k in ('beforeRef','publishedRef','coldReadRef')}
    need(files['beforeRef'] != files['publishedRef'] and len({model[k] for k in files}) == 3 and files['coldReadRef'] == files['publishedRef']
         and sha(files['publishedRef']) == t['artifactHash'] == model['loadedHash']
         and sha(files['beforeRef']) == model['parentArtifactHash']
         and word(model['publishSession']) and word(model['loadSession'])
         and model['publishSession'] != model['loadSession'], 'COLD_RELOAD')
    # One nonzero double precision coordinate in a fixed G6 online test step.
    def weight(key, off):
        need(count(off) and off+8 <= len(files[key]), 'WEIGHT_RANGE')
        return struct.unpack_from('>d', files[key], off)[0]
    before = weight('beforeRef', model['beforeOffset'])
    after = weight('publishedRef', model['afterOffset'])
    grad, m, var = model['clippedGradient'], model['m'], model['v']
    step = model['step']
    need(count(step) and step > 0 and all(type(x) in (int,float) and math.isfinite(x)
         for x in (before,after,grad,m,var)) and 0 < abs(grad) <= 1 and var >= 0, 'GRADIENT')
    mh = (.9*m+.1*grad)/(1-.9**step)
    vh = (.999*var+.001*grad*grad)/(1-.999**step)
    expected = before - .0001*mh/(math.sqrt(vh)+1e-8)
    need(abs(before-after) > 1e-10 and abs(expected-after) <= 1e-12, 'WEIGHT_UPDATE')
    uses = [x for x in events if x['trainingRef'] == t['trainingRef']]
    need(uses and uses[0]['issued'] and all(x['blockerRef'] is None and x['creationRef'] == birth['creationRef']
                      and x['artifactReadyMs'] == model['publishedMs'] for x in uses), 'FORMAL_USE')
    x = uses[0]
    need(count(model['updatedMs']) and count(model['publishedMs']) and count(model['loadedMs'])
         and model['updatedMs'] <= model['publishedMs'] <= model['loadedMs'] < x['freezeMs']
         and t['trainEndSeq'] < x['seq'] == model['firstSeq']
         and model['actionRef'] == x['actionRef'] and equal(model['ticket'],x['ticket'])
         and digest(model['forwardHash']) and model['forwardHash'] == model['replayHash']
         and digest(model['disabledHash']) and model['disabledHash'] != model['forwardHash'], 'FIRST_USE')


def diagnose(trace, findings, spans, events, model):
    stages = {x['stage']:x for x in findings.values() if x['stage'] in joint.PIPE}
    rows = trace['stageRows']
    need(rows.keys() == stages.keys(), 'STAGE_SET')
    counts = ('ok','pending','failed','unknown','excluded')
    for stage, record in stages.items():
        o = record['observed']
        cases = rows[stage]
        actual = Counter(x['state'] for x in cases)
        need(cases and actual.keys() <= set(counts) and all(actual[k] == o[k] for k in counts)
             and len({x['key'] for x in cases}) == len(cases)
             and all(word(x['key']) and x['evidenceRef'] in record['evidenceRefs'] for x in cases)
             and o['sourceUnitRef'] in spans, 'STAGE_DETAIL')
    def keys(stage, state=None):
        return {x['key'] for x in rows[stage] if state is None or x['state']==state}
    need(keys('INPUT_CLOCK') == {x['eventId'] for x in events}
         and keys('ENGINE_GROUP') == {x['eventId']+'/'+k for x in events
             for k in ('WINDOW','TREND','BREAK','CYCLE','DRIFT')}
         and keys('POST_DELIVERY') == {x['settlementRef']+'/'+k for x in events if x['hit'] is not None
             for k in ('ROLLING','BRIDGE')}, 'STAGE_DENOMINATOR')
    for stage, ref in [('TRAIN_PROGRESS',model['trainingRef']),('FIRST_USE',model['actionRef'])]:
        need(ref in keys(stage,'ok') and ref in stages[stage]['evidenceRefs'], 'DIAGNOSIS_LINK')
    issued = [x for x in events if x['issued']]
    settled = [x for x in issued if x['hit'] is not None]
    gap = dict(needIssues=max(0,(3*len(events)+9)//10-len(issued)),
               needHits=max(0,(36*len(settled)+99)//100-sum(x['hit'] for x in settled)),
               unclosed=len(issued)-len(settled))
    need(equal(gap, stages['QUALITY_GAP']['observed']['gaps']), 'QUALITY_GAP')


def check(directory):
    folder = Path(directory).resolve()
    charts, restart = (parse((folder/k).read_bytes()) for k in ('charts.json','restart.json'))
    e = restart['_execution']
    need(all(e[k] == charts['_execution'][k] for k in ('appCommit','appTree','planCommit'))
         and e['ticket'] == 'S07.2' and charts['_execution']['ticket'] == 'S07.1', 'CANDIDATE')
    n = grid(folder,charts)
    path = artifact(folder,restart,restart['flowReportRef'], 2<<30)
    joint.check(path)
    trace = parse(artifact(folder,restart,restart['flowRef']).read_bytes())
    with ZipFile(path) as z:
        r, idx = v.root(z), parse(z.read(joint.s.INDEX))
        need(trace['mode'] == 'ISOLATED_AUTOMATION' and trace['externalDispatches'] == 0
             and count(trace['externalDispatches']) and trace['reportHash'] == e['files'][restart['flowReportRef']]
             and all(equal(trace[k],r[k]) for k in ('jobId','scopeId','snapshotSha256','cutoffMs'))
             and trace['buildId'] == idx['buildId'] == trace['budget']['buildId']
             and r['sourceCommit'] == e['appCommit'] and idx['sourceTree'] == e['appTree'], 'FLOW_SCOPE')
        def rows(name):
            return [x for x in v.stream(z,name,r['members'][name]) if x['scopeId'] == r['scopeId']]
        events = rows(v.EVENT)
        findings = {x['findingId']:x for x in rows(v.FINDING)}
        births = {x['creationRef']:x for x in rows(v.CREATION)}
        trains = {x['trainingRef']:x for x in rows(v.TRAINING)}
        spans = {x['spanId'] for x in joint.s.rows(z,joint.s.SPANS,idx)}
    need(equal(trace['decisions'],events) and any(x['issued'] and x['hit'] is not None for x in events)
         and any(x['issued'] and x['hit'] is None for x in events)
         and any(not x['issued'] and x['reasonCode'] == 'GATE_REJECTED' for x in events), 'DECISION_LEDGER')
    r08 = next(x for x in findings.values() if x['stage']=='CHART' and x['observed']['view']=='R08')
    allocation(trace['budget'],r08,r)
    model = trace['model']
    training(folder,restart,trains[model['trainingRef']],births[model['creationRef']],model,events)
    diagnose(trace, findings, spans, events, model)
    return dict(gridRecords=n, events=len(events), allocationWitnesses=1, trainingWitnesses=1,
                authorizationVerified=False, fieldVerified=False)


def main():
    p = argparse.ArgumentParser()
    p.add_argument('folder')
    try:
        result = check(p.parse_args().folder)
    except Exception as e:
        print('UNVERIFIED',str(e) if isinstance(e,Invalid) else type(e).__name__,file=sys.stderr)
        return 1
    print('ISOLATED_CONSISTENCY_ONLY',json.dumps(result))
    return 0


if __name__ == '__main__':
    sys.exit(main())
