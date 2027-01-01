"""Synthetic structural tests only. These fixtures provide no Android draw evidence."""
from pathlib import Path
import tempfile,json,hashlib
import chart_grid as grid
from report_check import Invalid

def fixture(doc,folder):
    e=doc['_execution']; files=e['files']
    cells=[]; refs={}; log=next(iter(files))
    for v,role in grid.joint.chart_roles().items():
        for case in grid.CASES:
            rows=[]; cells.append(dict(view=v,case=case,visits=rows))
            for step in grid.STEPS:
                r=v+'-'+case+'-'+step; valid=case=='DATA'
                action=valid and role in ('TRAIN','SELECT')
                frame=hashlib.sha256((v+step).encode()).hexdigest() if valid else None
                names=[r+'/visit',r+'/query']
                if valid:names.append(r+'/draw')
                if action:names.append(r+'/use')
                refs.update({n:log for n in names})
                o=dict(view=v,role=role,verifiedSource=valid,canDraw=valid,historical=case=='STALE',
                       displaySha256=frame,originalSha256R35=frame,shown=True if valid else None,
                       visibleMarks=1 if valid else None,drawnMarks=1 if valid else None,
                       runId=frame,consumed=True if action else None,consumerRef=r+'/use' if action else None,
                       frameHash=frame,displayFrameHash=frame,consumerFrameHash=frame if action else None,
                       drawRef=r+'/draw' if valid else None)
                value='7'*64 if valid else None
                rows.append(dict(step=step,observed=o,recheckId=r,scopeId=v,processSession='2' if step=='RESTART' else '1',
                                 evidenceRefs=names,visitRef=names[0],queryRef=names[1],sampleCount=1 if valid else None,
                                 expectedValuesSha256=value,drawnValuesSha256=value,reasonCode=case,
                                 stateVisible=True,triggeredLearning=False,backgroundUse=action))
    g=dict(mode='ISOLATED_AUTOMATION',appCommit=e['appCommit'],appTree=e['appTree'],cells=cells,evidence=refs)
    p=folder/'grid-fixture.json';doc['chartGridRef']=p.name
    def write():
        data=json.dumps(g).encode();p.write_bytes(data);files[p.name]=hashlib.sha256(data).hexdigest()
    write()
    return g,write

def main():
    with tempfile.TemporaryDirectory() as tmp:
        folder=Path(tmp);log=folder/'dummy';log.write_bytes(b'test')
        d=dict(_execution=dict(appCommit='1'*40,appTree='2'*40,files={log.name:hashlib.sha256(b'test').hexdigest()}))
        g,write=fixture(d,folder)
        if grid.check(d,folder)!=940:raise AssertionError()
        cells=g['cells']
        row=lambda v,c='DATA':next(x for x in cells if x['view']==v and x['case']==c)['visits'][-1]
        trials=[(g,'mode','FIELD'),(cells[1],'case','DATA'),(row('status'),'processSession','1'),
                (row('R08')['observed'],'role','SELECT'),(row('R18'),'backgroundUse',True),
                (row('R06'),'drawnValuesSha256','8'*64),(row('R11','STALE')['observed'],'historical',False),
                (row('R07')['observed'],'visibleMarks',0),(row('R09'),'triggeredLearning',True),
                (row('R08'),'backgroundUse',False),(row('R05'),'visitRef','missing'),
                (row('R02')['observed'],'consumerFrameHash','4'*64)]
        for obj,k,bad in trials:
            old=obj[k];obj[k]=bad;write()
            try:grid.check(d,folder)
            except Invalid:pass
            else:raise AssertionError(k)
            obj[k]=old
        print('GRID FIXTURE OK 188 cells, 940 visits, 12 rejections. No Android observations.')
if __name__=='__main__':main()
