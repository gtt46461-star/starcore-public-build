"""Synthetic, isolated checks. No APK, app data, credentials, device success or certificate."""
from pathlib import Path
import copy
import tempfile
import selftest16 as sample

def run(v):
    g, require = v.g, v.ensure
    negative_count, chronological_count = 0, 0
    specs = g.catalog()
    w10 = specs[-1]
    _, extra = v.final_objects(w10)
    def fixture(base, spec, final=False, wrong=False):
        base.mkdir()
        ident = dict(wave=spec['wave'],source='1'*40)
        entries = list(sample.fixture_events(spec, ident))
        table = v.objects.registry()
        overlay = extra if final else {}
        table.update(overlay)
        try:
            for j,x in enumerate(entries):
                if x['id']=='XR04' and x['kind']!='negative':
                    sample.attach(base,x)
                    continue
                if x['id'] in table:
                    sample.object_fixture(base,x)
                    if x['kind']!='negative':
                        continue
                if wrong and x['kind']=='negative':
                    x['value']['rejected']='foreign'
                x['trace']=sample.f.write(base,'original-'+str(j),g.canon(['synthetic',j]))
        finally:
            for k in overlay:
                del table[k]
        (base/'observations.jsonl').write_bytes(b'\n'.join(map(g.canon,entries)))
        g.build_index(base)
        return dict(identity=ident,cards=g.load(base/'cards.json')), entries

    with tempfile.TemporaryDirectory() as temp:
        root = Path(temp)
        # All 522 final cases supplied. Only the 165 final objects lack typed stage chains.
        raw = root/'generic'
        job, entries = fixture(raw,w10)
        v.old_cases(raw,job,w10)
        sample.reject(v.cases,raw,job,w10)
        require(len(v.objects.registry())==165,'state leaked after failed final check')
        # Confirm rejection of every individual final object rather than stopping at the first.
        table = v.objects.registry()
        table.update(extra)
        refused = 0
        try:
            for e in entries:
                if e['id'] in extra:
                    sample.reject(v.objects.check,e)
                    refused += 1
        finally:
            for k in extra:
                del table[k]
        require(refused==165*3,'incomplete final-object attack coverage')
        raw = root/'typed'
        job, entries = fixture(raw,w10,final=True)
        require(v.old_cases(raw,job,w10)==v.cases(raw,job,w10),'valid typed projection changed index')
        require(len(v.objects.registry())==165,'state leaked after successful final check')
        # Same batch evidence as above, but an unrelated rejection code substituted in W01.
        raw = root/'mismatch'
        job,_ = fixture(raw,specs[0],wrong=True)
        v.old_cases(raw,job,specs[0])
        sample.reject(v.cases,raw,job,specs[0])
    for spec in specs:
        for row in sample.fixture_events(spec,dict(wave=spec['wave'])):
            if row['kind']!='negative':
                continue
            for attack in ('other','contradictory'):
                x = copy.deepcopy(row)
                if attack=='other':
                    x['value']['rejected']='foreign'
                else:
                    x['value']['readback']['unauthorizedWrites']=1
                sample.reject(v.strict_values,x)
                negative_count += 1
    require(negative_count==3008,'negative controls')
    v.timing(sample.rich())
    for stage in ('draw','settlement','scored','excludedDraw','excludedHash'):
        x = sample.rich()
        rows = x['independent']['rows']
        if stage in ('draw','settlement'):
            x[stage]['firstSeenAt']=x[stage]['openedAt']-1
            if stage=='settlement':
                # Keep after the chosen action and earlier than the announced draw.
                x['decision']['deadline']=x['settlement']['firstSeenAt']
        elif stage=='scored':
            rows[0]['firstSeenAt']=rows[0]['openedAt']-1
        else:
            key = 'drawNumbers' if stage=='excludedDraw' else 'drawHash'
            rows[1][key]=rows[0][key]
        x['independent']['calendar']=x['proof']['calendar']=v.chain.sha(rows)
        v.chain.verify(x)
        sample.reject(v.timing,x)
        chronological_count += 1
    return dict(scope='SYNTHETIC_HOST_ONLY', device='NOT_RUN',
                originalKeys=sum(len(w['cases']) for w in specs),
                finalObjects=len(extra),finalObjectNegativeChecks=refused,
                genericFinalBatchBefore='ACCEPTED',genericFinalBatchAfter='REJECTED',
                fullTypedFinalBatch='ACCEPTED',wrongNegativeBatchBefore='ACCEPTED',
                wrongNegativeBatchAfter='REJECTED',negativeProjectionChecks=negative_count,
                chronologicalRejections=chronological_count)
