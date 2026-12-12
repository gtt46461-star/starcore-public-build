"""Crosswalk the 165 report objects to sources, DEX file screens and exact acceptance keys.
Proposed routes are deliberately disjoint from observations in the original report.
"""
from pathlib import Path
import argparse,json,hashlib,csv,io
from collections import Counter,defaultdict
R=Path(__file__).resolve().parents[1]
def need(cond,msg):
    if not cond:raise ValueError(msg)
def contract(group,i):
    if group=='logicalTables':return 'TABLE','TABLE_SOURCE_AUDIT','UI04'
    if group=='legacyCharts':
        if i=='p15_paired_improvement_r30':return 'PANEL','INDEPENDENT_QUALIFICATION','UI05'
        if i.startswith('r83_'):return 'PANEL','TABLE_SOURCE_AUDIT','UI03'
        return 'PANEL','TABLE_SOURCE_AUDIT','FR04'
    if group=='researchCharts':
        if i in ['R11','R14','R18']:
            return 'RESEARCH_READ',dict(R11='INDEPENDENT_QUALIFICATION',R14='TEN_POSITION_TRAINING_SURFACE',R18='DECISION_SETTLEMENT')[i],'FR04'
        return 'RESEARCH_ACT','RESEARCH_ACTION_CONSUMPTION',dict(R06='FR02',R13='UI02',R16='FR03').get(i,'FR01')
    if group=='matrices' or i.startswith('MATRIX:'):
        return 'MATRIX','RESEARCH_ACTION_CONSUMPTION' if 'RESOURCE' in i or 'EVOLUTION' in i else 'TEN_POSITION_TRAINING_SURFACE','MX04' if 'R930:' in i else 'EN02'
    if i=='ATOMNET' or i=='F23':return 'MODEL','TEN_POSITION_TRAINING_SURFACE','DG02'
    if i.startswith('F'):return 'FAMILY','TRAINING_FAMILY_EXECUTION','DG01' if i=='F17' else 'EN03'
    if i.startswith('E'):return 'EXPERT','TRAINING_FAMILY_EXECUTION','DG02'
    if i=='I00':return 'CONTROL','CAPABILITY_NEED_DISCOVERY','QF02'
    if i.startswith('I'):return 'IDEA','CAPABILITY_NEED_DISCOVERY','DG04'
    raise ValueError(i)
def run(source,field,table=None):
    prev=R.with_name('STARCORE_R34_4_FIELD294_REV15')
    old=[i for w in json.loads((prev/'audit/contracts15.json').read_bytes()) for i in w['cases']]
    keys={c['key']:c for c in old if c['kind']=='object'}
    dex={r['source']:r for r in csv.DictReader((R/'audit/dex16.tsv').open(),delimiter='\t')}
    report=json.loads((field/'UPGRADE_DIAGNOSIS.json').read_bytes())['capabilityRepairR32']
    cases={c['needKey']:c for c in report['improvementCasesR335']['cases']}
    observed=defaultdict(list)
    for n in report['capabilityNeedDiagnosticsR335']['needResults']:
        for x in n['relatedObjectObservations']:observed[x['objectKey']].append(n['needKey'])
    gap=Counter();by=Counter();groups=Counter();methods=Counter();screens=Counter();ran=Counter()
    rows=[];seen=set();types={}
    for x in report['rows']:
        group=x['group'];i=x['id'];k=group+':'+i;key='OBJECT/'+group+'/'+i
        c=cases[k];a=keys[key]
        need(k not in seen and x['sourceFile']==c['sourceFile'] and x['sourceMethod']==c['sourceMethod'] and c['caseKey']==a['caseKey'],k)
        seen.add(k)
        p=x['sourceFile'];method=x['sourceMethod'];raw=(source/p).read_bytes()
        need(method=='<init>' or method in raw.decode(),p)
        typ,default,reason=contract(group,i)
        trace=sorted(observed.get(k,[]));need('NEED/'+default in {v['key'] for v in old},default)
        screen=dex[p]['triage']
        gap[x['firstKnownGap']]+=1;by[typ]+=1;groups[group]+=1;methods[(p,method)]+=1;screens[screen]+=1
        ran[str(x.get('ran'))]+=1
        rows.append([key,a['owner'],a['caseKey'],x['firstKnownGap'],str(x.get('ran','FIELD_ABSENT')),c['rootCauseStatus'],
            p,method,hashlib.sha256(raw).hexdigest(),screen,'+'.join(trace) or 'NONE',typ,default,reason])
        types[key]=typ
    need(len(keys)==len(rows)==len(seen)==len(cases)==165 and set(observed)<=seen,'incomplete object scope')
    header='key owner currentCaseKey firstGap294 ran294 causeEvidence294 sourceFile sourceMethod sha256_296 fileTriage296 originalNeedEdges proposedCheckType proposedReviewArea exampleTest'.split()
    buf=io.StringIO();wr=csv.writer(buf,delimiter='\t',lineterminator='\n');wr.writerow(header);wr.writerows(sorted(rows))
    raw=buf.getvalue().encode()
    if table:table.write_bytes(raw)
    return dict(scope='REPORTED_EDGES_SEPARATE_FROM_REVIEW_ROUTES',rows=len(rows),knownEdges=sum(map(len,observed.values())),
       withDirectObservation=len(observed),proposedOnly=len(seen-set(observed)),proposedRoles=by,groups=groups,
       gaps=gap,fileTriage=screens,ranValues=ran,distinctReportedSourceMethodPairs=len(methods),sha256=hashlib.sha256(raw).hexdigest())
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ['source','field','table']:p.add_argument('--'+k,type=Path,required=k!='table')
    print(json.dumps(run(**vars(p.parse_args())),sort_keys=True,indent=2))
