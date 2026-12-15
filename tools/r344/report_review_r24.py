"""Independent A30 readback. No signing, formal receipt or future authority."""
import argparse
from collections import Counter
from hashlib import sha256
import json
import math
from pathlib import Path, PurePosixPath
import re
from zipfile import ZipFile

ID_HASH = 'a0056b0c45d712a1a9bf3a882755b4d9716a2c1b6a1da51c6b7d195e7c5c90e1'
R16 = '0cbc3c40486fe62eaee7b86bbc0de3b50fb0b4f005d70f705471080c69444df6'
KINDS = dict(legacyCharts='LEGACY_CHART', researchCharts='RESEARCH_CHART', logicalTables='LOGICAL_TABLE',
             matrices='MATRIX', capabilities='CAPABILITY')
KEY = 'readbackLayersR24'
CONTROL = 'Q08'


def check(ok, why):
    if not ok:
        raise ValueError('A30_' + why)


def digest(buf):
    return sha256(buf).hexdigest()


def canonical(obj):
    return json.dumps(obj, sort_keys=True, ensure_ascii=False, separators=(',', ':'), allow_nan=False).encode()


def parse(raw):
    def mapping(pairs):
        result = dict(pairs)
        check(len(result)==len(pairs), 'DUPLICATE_JSON_KEY')
        return result
    def reject(_):
        raise ValueError('A30_NONFINITE')
    return json.loads(raw, object_pairs_hook=mapping, parse_constant=reject)


def registries(original=None):
    raw=(Path(__file__).parent/'testing/coverage/ids_r16.json').read_bytes()
    check(digest(raw)==ID_HASH, 'CONTRACT_IDS')
    meta=parse(raw)
    check(meta['contractSha256']==R16, 'CONTRACT_SOURCE')
    seen=meta['registries']
    if original is not None:
        data=Path(original).read_bytes()
        check(digest(data)==R16, 'PLAN')
        keys=[]
        for wave in parse(data):
            keys.extend(x['key'] for x in wave['cases'] if x['key'].startswith(('OBJECT/','CHECK/','METRIC/')))
        requested=[('OBJECT/'+name if name in KINDS else name)+'/'+key for name,ids in seen.items() for key in ids]
        check(len(set(keys))==305 and sorted(keys)==sorted(requested),'REGISTRY_REPLAY')
    return seen


def exact(rows,field,wanted):
    check(isinstance(rows,list),'EXPECTED_ARRAY')
    found={r[field]:r for r in rows}
    check(len(rows)==len(found)==len(wanted) and set(found)==set(wanted),'ID_SET_'+field)
    return found



def check_view(rows,ids):
    check(set(rows)==set(ids['CHECK']), 'CHECK_SET')
    states=Counter()
    complete=0
    ordered={}
    for k,r in rows.items():
        state,done=r['execution_state'],r['completes_contract']
        check(state in ('EXECUTED','READ_ERROR','CANCELLED') and type(done) is bool
              and (state=='EXECUTED' or not done),'EXECUTION')
        check(all(isinstance(r[v],str) and r[v] for v in ('health','domain_outcome')),'DOMAIN')
        complete+=done
        states[state]+=1
        ordered[k]=[state,done,r['domain_outcome'],r['health']]
    return dict(registered=len(rows),execution=dict(states),completedContracts=complete,
                rowsSha256=digest(canonical(ordered)))


def object_views(document,ids):
    groups={}
    tables=exact(document['researchTables'],'id',ids['logicalTables'])
    index=document['objectIndex']
    for category,kind in KINDS.items():
        data=index[category]
        items=exact(data['objects'],'id',ids[category])
        check(all(type(data[k]) is int and data[k]==len(items) for k in ('total','expected','shown'))
              and type(data['omitted']) is int and data['omitted']==0,'OBJECT_SCOPE')
        ordered={}
        states=Counter()
        shown=used=produced=executed=0
        for k,r in items.items():
            check(r['objectKind']==kind,'OBJECT_KIND')
            if category=='logicalTables':
                check(canonical(tables[k])==canonical({f:r[f] for f in tables[k]}),'TABLE_SOURCE')
                ordered[k]=[r.get(f) for f in ('status','receiptSha256','returnedRows','totalMatchingRows','readSourceVersion')]
                shown += type(r.get('returnedRows')) is int and r['returnedRows']>0
                verdict=r['status']
            else:
                life=r['lifecycleR31']
                check(k==r['objectId']==life['id'] and kind==life['kind'],'OBJECT_OWNER')
                ordered[k]=[life[f] for f in ('ran','produced','consumed','effective','status')]
                ran,made,consume,effect,verdict=ordered[k]
                check(all(isinstance(v,str) and v for v in ordered[k]),'LIFECYCLE_MISSING')
                check(verdict!='PASS' or (ran=='COMMITTED' and made=='VALUES' and effect in ('YES','NOT_APPLICABLE')),
                      'UNSOURCED_OBJECT_PASS')
                executed+=ran=='COMMITTED'
                produced+=made=='VALUES'
                used+=consume=='YES'
            states[verdict]+=1
        stats=dict(registered=len(items),states=dict(states),rowsSha256=digest(canonical(ordered)))
        if category=='logicalTables':
            stats.update(nonemptyPages=shown)
        else:
            stats.update(committed=executed, produced=produced, consumed=used)
        groups[category]=stats
    return groups


def metric_record(r):
    k,detail,definition=r['metricId'],r['r31Evaluation'],r['r31Definition']
    n,owner,den=r['sampleCount'],r.get('sourceReceiptSha256'),r['denominator']
    role=detail.get('role')
    valid=(r.get('sourceReceiptKind')=='VERIFIED_ORIGINAL_MEASUREMENT'
           and isinstance(owner,str) and bool(re.fullmatch('[0-9a-f]{64}',owner))
           and detail.get('receiptHash')==owner and type(den) in (int,float) and math.isfinite(den) and den>0
           and type(n) is int and n>=definition['minimumSample']
           and (not k.startswith('Q') or role==('SYNTHETIC' if k==CONTROL else 'NATURAL_FUTURE')))
    return [r['status'],detail['status'],role,n,owner,valid]


def metric_view(d,ids,w):
    layers=d['metricStatusLayersR344']
    visible=layers['perMetric']
    metrics=exact(d['metricResults'],'metricId',ids['METRIC'])
    check(set(metrics)==set(visible) and not layers['errors'],'METRIC_DISPLAY')
    measured=Counter()
    evaluated=Counter()
    ordered={}
    invalid=[]
    for k,r in metrics.items():
        detail,definition=r['r31Evaluation'],r['r31Definition']
        check(k==r['id']==detail['id']==definition['id'] and
              detail['version']==r['definitionVersion']==definition['version'],'METRIC_SCOPE')
        check(w==r['sourceSnapshot'],'FOREIGN_SNAPSHOT')
        current,verdict=r['status'],detail['status']
        measured[current]+=1
        evaluated[verdict]+=1
        shown=visible[k]
        den=r['denominator']
        check(shown['measurementStatus']==current and shown['r31EvaluationStatus']==verdict
              and canonical(shown['denominator'])==canonical(den),'METRIC_PRESENTATION')
        ordered[k]=metric_record(r)
        valid=ordered[k][-1]
        if 'PASS' in (current,verdict) and not valid:
            invalid.append(k)
    check(dict(measured)==layers['measurementStatusCounts'] and
          dict(evaluated)==layers['r31EvaluationStatusCounts'],'HISTOGRAM')
    natural={k:r for k,r in ordered.items() if k.startswith('Q') and k!=CONTROL}
    check(len(natural)==7 and d['evidenceAssessmentR33']['naturalQuality']['status']==d['naturalQuality']
          and d['evidenceAssessmentR33']['physicalDevice']['status']==d['physicalDevice'],'QUALITY_SCOPE')
    return dict(registered=len(metrics),measurements=dict(measured),evaluations=dict(evaluated),
                unsupportedClaims=sorted(invalid),rowsSha256=digest(canonical(ordered)),reportedNaturalState=d['naturalQuality'],
                naturalRows=natural,syntheticQ08=ordered[CONTROL],reportedDeviceState=d['physicalDevice'])


def ordinal(s):
    from datetime import date
    check(type(s) is str and bool(re.fullmatch('[0-9]{12}',s)) and 1<=int(s[-4:])<=1440,
          'BAD_TARGET')
    try:
        return date(int(s[:4]),int(s[4:6]),int(s[6:8])).toordinal()*1440+int(s[-4:])
    except ValueError:
        raise ValueError('A30_BAD_TARGET') from None


def role_scope(role,r):
    stage=r['stage']
    blank={'currentOpportunity':'NO_CLEAN_BASE','latestRequest':'NO_REQUEST','latestResult':'NO_EXACT_RESULT'}
    if blank[role]==stage:
        check(set(r)=={'stage'},'NONEMPTY_ROLE')
        return
    if stage=='UNVERIFIED_SOURCE':
        check(type(r.get('reason')) is str and bool(re.fullmatch('[A-Z][A-Z0-9_]{1,75}',r['reason']))
              and set(r)<=set(('stage','target','reason')),'UNVERIFIED_ROLE')
        return
    if stage=='STALE_BASE':
        check(len(r)==4 and role=='currentOpportunity' and type(r.get('missing')) is int and 0<r['missing']<2147483647
              and ordinal(r['target'])==ordinal(r['base'])+r['missing']+1,'STALE_BASE')
        return
    check(stage in ('MISSING_REQUEST','MISSING_OPENING','MISSING_CANONICAL','NO_FORMAL_ACTION','PENDING_SETTLEMENT',
                    'SETTLED_FEEDBACK_INCOMPLETE','SETTLED_UPDATED_AND_USED')
          and 'target' in r,'JOURNEY_ROLE')
    if stage=='MISSING_REQUEST':
        check(set(r)=={'stage','target'},'MISSING_REQUEST')
        return
    check(ordinal(r['target'])==ordinal(r['base'])+1 and type(r.get('requestAt')) is int and r['requestAt']>0
          and re.fullmatch('[0-9a-f]{64}',r.get('requestToken','')),'REQUEST_BINDING')
    settled=stage.startswith('SETTLED_')
    check(all(settled==(k in r) for k in ('learning','result','settledAt','committedAt','hit','net')),'PARTIAL_RESULT')
    if settled:
        check(type(r.get('serviceBound')) is bool and
              all(re.fullmatch('[0-9a-f]{64}',r[k]) for k in ('proof','result','certificate','version')),'MISSING_ORIGINAL')
        times=[r[k] for k in ('requestAt','frozenAt','committedAt','settledAt')]
        check(all(type(v) is int and v>0 for v in times) and times==sorted(times),'SETTLEMENT_ORDER')
        check((r['learning'].get('state')=='UPDATED_AND_USED')==(stage=='SETTLED_UPDATED_AND_USED'),
              'TRANSFER_STATE')


def journey_view(sources,w):
    if 'sourceJourneyR24' not in sources:
        return dict(stage='NOT_CAPTURED')
    row=sources['sourceJourneyR24']
    check(row['format']=='R24_SOURCE_JOURNEY_1' and row.get('canGrant') is False and
          row.get('canClaimFuture') is False,'JOURNEY_AUTHORITY')
    stage=row['stage']
    view=dict(stage=stage)
    roles=('currentOpportunity','latestRequest','latestResult')
    if stage=='UNPINNED':
        check(not set(roles).intersection(row),'JOURNEY_NOT_PINNED')
        return view
    check(stage=='SNAPSHOT_READ' and row['jobId']==w['reportJobId'] and
          row['snapshotSha256']==w['sourceManifest']['snapshotSha256'] and
          row['sourceCommit']==w['sourceCommit'] and row['factsReadAt']==w['factsReadAt'],'JOURNEY_CLOCK')
    targets={}
    for role in roles:
        detail=row[role]
        role_scope(role,detail)
        check(detail.get('requestAt',0)<=row['factsReadAt'] and detail.get('settledAt',0)<=row['factsReadAt'],
              'FUTURE_REQUEST_OR_RESULT')
        view[role]=detail['stage']
        target=detail.get('target')
        if target is not None:
            check(ordinal(target)>0
                  and targets.setdefault(target,detail)==detail,'AMBIGUOUS_TARGET')
        if detail['stage']=='SETTLED_UPDATED_AND_USED':
            proof=detail['learning']
            clock=[detail[k] for k in ('requestAt','frozenAt','committedAt','settledAt')]
            clock+=[proof[k] for k in ('postedAt','updatedAt','usedAt')]+[row['factsReadAt']]
            check(all(type(v) is int and v>0 for v in clock) and sorted(clock)==clock and
                  proof['state']=='UPDATED_AND_USED' and proof['learningBase']!=proof['nextModel']
                  and ordinal(proof['usedFor'])>ordinal(target) and type(detail.get('serviceBound')) is bool,'TRANSFER_ORDER')
    view['evidenceRef']='R30_REPORT.json#/chapters/11/completeSnapshotEvidenceR31/sources/sourceJourneyR24'
    return view


def derive(d, checks, ids):
    w=d['snapshotWatermark']
    chapters=d['chapters']
    check([r['sectionId'] for r in chapters]==['R30_%02d'%i for i in range(1,13)] and
          all(row['snapshotWatermark']==w for row in chapters),'CHAPTER_ID')
    snapshot=chapters[11]['completeSnapshotEvidenceR31']
    check(snapshot['snapshotWatermark']==w and d['metricStatusLayersR344']==chapters[11]['metricStatusLayersR344'],
          'CHAPTER_WATERMARK')
    index=d['objectIndex']
    if w.get('status')!='UNKNOWN_CAPTURE_FAILED':
        check(index['sourceSnapshot']==w['factsReadAt']==snapshot['facts']['factsReadAt']
              and w['sourceCommit']==index['sourceCommit'],'OBJECT_SNAPSHOT')
    return dict(format='R24_REOPENED_LAYERS_1',jobId=w['reportJobId'],snapshotSha256=w['sourceManifest']['snapshotSha256'],
                execution=check_view(checks,ids),objects=object_views(d,ids),metrics=metric_view(d,ids,w),
                journey=journey_view(snapshot['sources'],w),canGrant=False,independentFutureAccepted=False)


def read_catalog(z,receipt):
    rows={}
    total=0
    pages=sorted(n for n in z.namelist() if re.fullmatch(r'catalog-[0-9]{4,}\.jsonl',n))
    check(len(pages)==receipt['catalogPages'] and pages,'CATALOG_PAGES')
    check(len(set(int(Path(n).stem[8:]) for n in pages))==len(pages),'CATALOG_ALIAS')
    for name in pages:
        h=sha256()
        with z.open(name) as page:
            while True:
                line=page.readline(131074)
                if not line:
                    break
                check(len(line)<=131073,'CATALOG_ROW_BOUND')
                h.update(line)
                row=parse(line)
                if row.get('kind')!='check_result':
                    continue
                check(row['id'] not in rows,'DUPLICATE_CHECK')
                rows[row['id']]={k:row[k] for k in ('execution_state','domain_outcome','health','completes_contract')}
        total ^= int(digest((name+'\0'+h.hexdigest()).encode()),16)
    check('%064x'%total==receipt['catalogHashXor'] and canonical(rows)==canonical(receipt['checks']),'CATALOG_DIGEST')
    return rows


def read(z, ids, source, apk, *, legacy=False):
    names=z.namelist()
    check(len(names)==len(set(names)) and all(n and not n.startswith('/') and '\\' not in n and
          '..' not in PurePosixPath(n).parts and str(PurePosixPath(n))==n.rstrip('/') for n in names),'ZIP_NAMES')
    def payload(name,limit=1024*1024):
        entry=z.getinfo(name)
        check(0<entry.file_size<=limit,'SIZE_'+name)
        return z.read(entry)
    receipt_raw=payload('R31_SEMANTIC_RECEIPT.json')
    s=parse(receipt_raw)
    raw=payload('R30_REPORT.json',128*1024*1024)
    doc=parse(raw)
    w=doc['snapshotWatermark']
    check(re.fullmatch('[0-9a-f]{40}',source) and re.fullmatch('[0-9a-f]{64}',apk) and
          s['sourceCommit']==w['sourceCommit']==source and s['reportSha256']==digest(raw) and
          s['jobId']==w['reportJobId'] and s['metrics']==44 and s['chapters']==12,'RECEIPT')
    manifest_raw=payload('source-manifest.json')
    written=parse(manifest_raw)
    m=w['sourceManifest']
    check(s['snapshotSha256']==written['snapshotSha256']==m['snapshotSha256'] and
          written['apkSha256']==m['apkSha256']==apk,'ARCHIVE_ORIGIN')
    checks=read_catalog(z,s)
    actual=derive(doc,checks,ids)
    x=actual['execution']
    counts=x['execution']
    check(counts==s['checkAssessmentR342']['execution'] and
          dict(Counter(c['domain_outcome'] for c in checks.values()))==s['checkAssessmentR342']['evidenceConclusion'],
          'DOMAIN_COUNTS')
    if 'coverageR24' in written or not legacy:
        src=payload('source-input-r24.json')
        details=written['coverageR24']
        check(s['sourceInputSha256R24']==digest(src) and s['sourceOutputSha256R24']==digest(manifest_raw)
              and m['coverageR24']==details and details==dict(registered=96,
              snapshotSha256=s['snapshotSha256'],jobId=s['jobId'],inputMember='source-input-r24.json',
              inputSha256=digest(src),executed=counts.get('EXECUTED',0),readErrors=counts.get('READ_ERROR',0),
              cancelled=counts.get('CANCELLED',0)),'PHYSICAL_SOURCE')
        original=parse(src)
        check({k:v for k,v in written.items() if k not in ('coverage','coverageR24')}==
              {k:v for k,v in original.items() if k!='coverage'} and 'coverageR24' not in original,'SOURCE_REPLACEMENT')
    if KEY in s or not legacy:
        check(not actual['metrics']['unsupportedClaims'],'UNSUPPORTED_PASS')
        check(KEY in s and canonical(s[KEY])==canonical(actual),'SEPARATE_READER')
        check(actual['journey']['stage']=='SNAPSHOT_READ','MISSING_JOURNEY')
    return dict(jobId=s['jobId'],snapshotSha256=s['snapshotSha256'],source=source,apk=apk,
                semanticSha256=digest(receipt_raw),reportSha256=digest(raw),recalculated=actual,
                layerDelivered=KEY in s,scope='DIAGNOSTIC_READBACK_ONLY',waveAccepted=False)

if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('report',type=Path)
    p.add_argument('--source',required=True)
    p.add_argument('--apk',required=True)
    p.add_argument('--contracts',type=Path,required=True)
    p.add_argument('--prior-diagnostic',action='store_true',help='Report missing layers explicitly on pre-A30 archives')
    a=p.parse_args()
    with ZipFile(a.report) as archive:
        result=read(archive,registries(a.contracts),a.source,a.apk,legacy=a.prior_diagnostic)
    print(canonical(result).decode())
