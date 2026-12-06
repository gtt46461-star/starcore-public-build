#!/usr/bin/env python3
"""Verify all 18 chart designs against the canonical field snapshot, existing plan and immutable application sources."""
import argparse
import json
from functools import lru_cache
from pathlib import Path
import sys
sys.dont_write_bytecode=True
from verify_revision6 import check
from verify_plan import APP, ROOT, data, git, require
from reopen_research_294 import audit, read
import app_tree_integrity

def verify(source,report):
    result=check(source,report)
    projections=data('research_294.json')
    obj={o['id']:o for o in data('object_actions.json') if o['group']=='researchCharts'}
    rows=[r for n in ('c01.json','c07.json','c13.json') for r in data(n)]
    require([r['id'] for r in rows]==[f'R{i:02}' for i in range(1,19)],'18 ordered chart specifications')
    ro={'R11','R14','R18'}
    require({k for k,r in projections['charts'].items() if not r['actionApplicable']}==ro,'formal read-only chart set')
    require(sum(r['viewFrameRef'] for r in projections['charts'].values())==17,'historical references')
    require(all(r['currentProduced']==r['bornConsumption']==r['otherConsumption']==0 for r in projections['charts'].values()),'current-source evidence changed')
    require(obj['R06']['actualProducer296']=='r27-study-r1' and all(o['actualProducer296']=='r27-observatory-r1' for k,o in obj.items() if k!='R06'),'producer ownership')
    anchor_count=0
    @lru_cache(None)
    def lines(path):
        return git(source,'show',APP+':'+path).decode().splitlines()
    for row in rows:
        key=row['id']
        require(all(isinstance(row[field],str) and row[field].strip() for field in ('title','input','intervention','consumer','accept','reject')),'missing scientific spec '+key)
        require(row['intervention']==obj[key]['nextAction'] and row['accept']==obj[key]['verificationEntry'] and row['reject']==obj[key]['rejectionExample'],'card and scientific object index differ '+key)
        require(row['sourceAnchors'],'missing source anchors')
        for a in row['sourceAnchors']:
            anchor_count+=1
            require(a['path'].startswith('app/src/main/java/') and a['line']>0 and a['needle'].strip(),'source anchor incomplete')
            if source:require(a['needle'] in lines(a['path'])[a['line']-1],key+' incorrect source anchor '+str(a))
    app=data('app_tree_integrity.json')
    if source:require(app_tree_integrity.verify(source,None)==app,'full application byte-read')
    if report:require(audit(report)==projections,'chart / label / historical input replay mismatch')
    if report:
        raw=read(report)
        doc=raw['R30_REPORT.json']
        cov=data('report_coverage.json')
        checks=raw['R31_SEMANTIC_RECEIPT.json']['checks']
        expected={(k,v['execution_state'],v['domain_outcome'],v['completes_contract']) for k,v in checks.items()}
        require(expected=={(r['id'],r['execution'],r['outcome'],r['complete']) for r in cov['checks']},'96 checks including exact execution/outcome')
        measures={r['id']:r for r in doc['metricResults']}
        require(set(measures)=={r['id'] for r in cov['metrics']},'44 raw metric ids')
        for m in cov['metrics']:
            src=measures[m['id']]
            require(m['measurement']==src['status'] and m['evaluation']==doc['metricStatusLayersR344']['perMetric'][m['id']]['r31EvaluationStatus'],'metric layers '+m['id'])
            for key in ('value','sampleCount','numerator','denominator','missingReason'):
                require(m.get(key)==src.get(key),'metric source '+key+' '+m['id'])
        require({(r['id'],r['status']) for r in cov['diagnosisRules']}=={(r['id'],r['status']) for r in doc['diagnosis']['findings']},'raw diagnostic rules')
        review=data('object_actions.json')
        groups={r['group'] for r in review}
        require({(g,r['id']) for g in groups for r in doc['objectIndex'][g]['objects']}=={(r['group'],r['id']) for r in review},'exact source ids for all 165 objects')
    r18=next(r for r in rows if r['id']=='R18')
    require(all('decideV50' not in a['needle'] for a in r18['sourceAnchors']) and {'decideV51B12','verifyAuthorized'}<={a['needle'] for a in r18['sourceAnchors']},'R18 must observe the actual V51 route')
    result.update(rev7ResearchCards=18,chartAnchorReferences=anchor_count,actionCapable=15,formalReadOnly=3,
                  appPathsByteChecked=app['pathCount'] if source else None,
                  candidateLabelDigestsReopened=projections['candidateRows']['labelHashMatches'] if report else None)
    return result

if __name__=='__main__':
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--source',type=Path);parser.add_argument('--report',type=Path)
    a=parser.parse_args()
    print(json.dumps(verify(a.source,a.report),ensure_ascii=False,indent=2))
