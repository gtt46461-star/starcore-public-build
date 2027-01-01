"""S07.1 engineering evidence. No field-data, performance or Android certification."""
import join_check as joint
from report_check import digest,need,parse,word,count

CASES=('DATA','MISSING','CORRUPT','STALE')
STEPS=('OPEN','REFRESH','SWITCH_BACK','ROTATE','RESTART')

def check(doc,folder):
    e=doc['_execution']; files=e['files']; key=doc.get('chartGridRef')
    need(word(key) and key in files,'GRID_REFERENCE')
    grid=parse((folder/key).read_bytes())
    roles=joint.chart_roles()
    cells={(view,case) for view in roles for case in CASES}
    need(grid['mode']=='ISOLATED_AUTOMATION' and grid['appCommit']==e['appCommit']
         and grid['appTree']==e['appTree'] and isinstance(grid['cells'],list)
         and len(grid['cells'])==len(cells),'GRID_SCOPE')
    refs=grid['evidence']
    need(isinstance(refs,dict) and all(word(k) and v in files and v!=key for k,v in refs.items()),'GRID_SOURCE')
    seen=set();used=set()
    for cell in grid['cells']:
        view,case=cell['view'],cell['case']
        need((view,case) in cells,'GRID_DUPLICATE'); cells.remove((view,case))
        rows=cell['visits']
        need([r['step'] for r in rows]==list(STEPS),'GRID_STEPS')
        base=rows[0]; data=case=='DATA'
        for row in rows:
            o=row['observed']; rid=row['recheckId']; evidence=row['evidenceRefs']
            need(word(rid) and rid not in seen and word(row['processSession']) and
                 word(row['scopeId']) and row['scopeId']==base['scopeId'] and
                 o['view']==view and row['stateVisible'] is True and
                 row['triggeredLearning'] is False and word(row['reasonCode']),'GRID_VISIT')
            seen.add(rid)
            need(isinstance(evidence,list) and len(evidence)==len(set(evidence))
                 and set(evidence)<=refs.keys() and row['visitRef'] in evidence
                 and row['queryRef'] in evidence and row['visitRef']!=row['queryRef']
                 and row['visitRef'] not in used,'GRID_EVIDENCE')
            used.add(row['visitRef'])
            joint.chart(row,roles,set())
            if row['step']=='RESTART':
                need(row['processSession'] not in {r['processSession'] for r in rows[:-1]},'GRID_RESTART')
            if data:
                need(o['shown'] is True and o['frameHash']==o['displayFrameHash']
                     and digest(o['frameHash']) and o['drawRef'] in evidence
                     and count(row['sampleCount']) and row['sampleCount']>0
                     and digest(row['expectedValuesSha256'])
                     and row['expectedValuesSha256']==row['drawnValuesSha256']==base['expectedValuesSha256'],
                     'GRID_VALUES')
                if roles[view] in ('SELECT','TRAIN'):
                    need(o['consumed'] is True and o['consumerFrameHash']==o['frameHash']
                         and row['backgroundUse'] is True,'GRID_ACTION')
                else:need(row['backgroundUse'] is False,'GRID_READ_ONLY')
            else:
                need(o['verifiedSource'] is False and o['canDraw'] is False and o['shown'] is None
                     and o['historical'] is (case=='STALE') and o['consumed'] is None
                     and row['backgroundUse'] is False and row['reasonCode']==case
                     and row['sampleCount'] is None and row['expectedValuesSha256'] is None
                     and row['drawnValuesSha256'] is None,'GRID_UNAVAILABLE')
    need(not cells,'GRID_MISSING')
    return len(seen)
