"""Synthetic only. This runner does not exercise Android, a real model, or a real authorization."""
from copy import deepcopy
from pathlib import Path
import struct
import tempfile
from zipfile import ZipFile
import chart_grid_test as cg
import join_test as jt
from flow_check import check, sha, compact, Invalid, v, joint, grid


def put(root, d, name, data):
    (root / name).write_bytes(data)
    d['_execution']['files'][name] = sha(data)
    return name


def chart_fixture(root,c):
    put(root,c,'records.jsonl',b'test')
    g,save = cg.fixture(c,root)
    assert joint.chart_roles() and cg.grid.check(c,root)==940
    try:
        grid(root,c)
    except Invalid as err:
        assert str(err)=='LOG_LINE'
    else:
        raise AssertionError('four byte log')
    logs=[]
    for cell in g['cells']:
        for x in cell['visits']:
            o=x['observed']
            def add(key,kind,**kw):
                item=dict(key=key,kind=kind,view=cell['view'],case=cell['case'],
                          appCommit=g['appCommit'],appTree=g['appTree'],**kw)
                item.update({k:x[k] for k in ('recheckId','processSession','scopeId','step')})
                logs.append(item)
            add(x['visitRef'],'VISIT',stateVisible=True,triggeredLearning=False,reasonCode=x['reasonCode'])
            if cell['case']!='DATA':
                add(x['queryRef'],'QUERY',values=None,reasonCode=x['reasonCode'])
                continue
            fields=dict(buildId='prod',sourceFrameKey=x['recheckId'],role=o['role'],
                        originalSha256R35=o['originalSha256R35'])
            frame=sha(compact(['prod',x['scopeId'],o['view'],o['role'],x['recheckId'],o['originalSha256R35']]))
            o.update(frameHash=frame,displayFrameHash=frame)
            x.update(expectedValuesSha256=sha(b'[7]'),drawnValuesSha256=sha(b'[7]'))
            add(x['queryRef'],'QUERY',values=[7],reasonCode=x['reasonCode'],**fields)
            add(o['drawRef'],'DRAW',values=[7],visibleMarks=1,drawnMarks=1,displaySha256=o['displaySha256'],**fields)
            if o['consumed']:
                o['consumerFrameHash']=frame
                add(o['consumerRef'],'BACKGROUND_READBACK',origin='BACKGROUND',status='CONSUMED',
                    receiptKey=x['recheckId'],runId=o['runId'],**fields)
                row=logs[-1]
                payload=compact({k:row[k] for k in ('runId','receiptKey','scopeId','buildId',
                      'sourceFrameKey','originalSha256R35','view','role','status')})
                row.update(receiptJson=payload.decode(),receiptSha256=sha(payload))
    save()
    return logs


def budget(data):
    o=jt.finding(data,'R08')['observed']
    frame=sha(compact(['prod','demo','R08','TRAIN','source',o['originalSha256R35']]))
    o.update(frameHash=frame,displayFrameHash=frame,consumerFrameHash=frame)
    run=o['runId']
    alloc={'family':1}
    applied=compact(alloc)
    after=sha(applied)
    key=sha(f'R33_ACTION1|{run}|R08|BUDGET_APPLIED|MAIN_REPAIR1|GEN:2|FAMILY_ALLOCATION|{after}'.encode())
    nxt=dict(sourceRun=run,actionReceipt=key,view='R08',role='TRAIN',generation=3,
             inputHash='1'*64,productHash='2'*64,beforeHash='3'*64,afterHash=after,
             actualAllocation=alloc,actualInvocations=alloc)
    base=dict(run=run,key=key,generation=3,scope='DEVELOPMENT_ONLY',object='FAMILY_ALLOCATION',after=after)
    draw=dict(base,readRun=run,actual=after,nextUse=sha(compact(nxt)),status='OUTPUT',
              calls=1,produced=1,firstOutput=0)
    fit=dict(base,draw=sha(compact(draw)),dataset=data[v.ROOT]['datasetHash'],status='NO_COMMON_WINDOW',
             results=[[0,0,'a'*64,'TEST','APPLIED',None]])
    return dict(buildId='prod',sourceFrameKey='source',receiptRef=o['consumerRef'],generation=2,
                inputHash='1'*64,productHash='2'*64,consumeKey=key,fitChild='a'*64,appliedJson=applied.decode(),nextUseJson=compact(nxt).decode(),
                drawJson=compact(draw).decode(),fitJson=compact(fit).decode())


def fixture(root,d):
    a,b=jt.fixture('1.?')
    p=struct.pack('>d',0.5)
    w=struct.pack('>d',0.5-.0001*.3/(.3+1e-8))
    a[v.EVENT][0].update(trainingRef='t',creationRef='c')
    a[v.EVENT][1]['reasonCode']='GATE_REJECTED'
    a[v.CREATION]=[dict(scopeId='demo',creationRef='c',runId='3'*64,proposalId='p',parentHash='4'*64,
                        childHash='5'*64,factorRefs=[],generation=1,seed=0,budget=1,consumerVersion='1',
                        receiptHash='6'*64,status='BORN',reasonCode='TEST')]
    a[v.TRAINING]=[dict(scopeId='demo',trainingRef='t',creationRef='c',datasetHash='e'*64,splitHash='7'*64,
                        trainEndSeq=398,validationStartSeq=399,seed=0,artifactHash=sha(w),consumedRows=16,
                        appliedRows=16,status='APPLIED',reasonCode='TEST')]
    keys=dict(INPUT_CLOCK=['0','1','2'],ENGINE_GROUP=[e+'/'+k for e in ('0','1','2')
             for k in ('WINDOW','TREND','BREAK','CYCLE','DRIFT')],POST_DELIVERY=['0/ROLLING','0/BRIDGE'],
             TRAIN_PROGRESS=['t'],FIRST_USE=['act0'],QUALITY_GAP=['demo'])
    rows={}
    for f in a[v.FINDING]:
        if f['stage'] in joint.PIPE:
            f['observed']['sourceUnitRef']='s1'
            stage=f['stage']
            f['observed'].update(ok=len(keys[stage]),eligible=len(keys[stage]))
            f['evidenceRefs']=keys[stage]
            rows[stage]=[dict(key=k,state='ok',evidenceRef=k) for k in keys[stage]]
            if stage=='QUALITY_GAP':
                f['observed'].update(gaps=dict(needIssues=0,needHits=0,unclosed=1))
    bgt=budget(a)
    members=jt.pack(a,b)
    r=v.parse(members[v.ROOT])
    events=[v.parse(x) for x in members[v.EVENT].splitlines()]
    pub=events[0]['artifactReadyMs']
    model=dict(trainingRef='t',creationRef='c',childHash='5'*64,birthReceiptHash='6'*64,splitHash='7'*64,
               datasetHash='e'*64,beforeRef=put(root,d,'before.bin',p),publishedRef=put(root,d,'pub.bin',w),
               coldReadRef=put(root,d,'read.bin',w),parentArtifactHash=sha(p),loadedHash=sha(w),
               publishSession='p1',loadSession='p2',beforeOffset=0,afterOffset=0,clippedGradient=.3,
               m=0,v=0,step=1,updatedMs=pub-10,publishedMs=pub,loadedMs=pub,firstSeq=400,
               actionRef='act0',ticket=events[0]['ticket'],forwardHash='8'*64,replayHash='8'*64,disabledHash='9'*64)
    model.update(programRef=put(root,d,'graph.json',compact(dict(policyHash='5'*64,structureHash='2'*64))),
                 parentProgramRef=put(root,d,'parent.json',compact(dict(policyHash='4'*64,structureHash='1'*64))),
                 coldStructureHash='2'*64,behaviorHash='5'*64,parentBehaviorHash='6'*64)
    model['batch']=[dict(sampleKey='s'+str(i),origin=382+i,target=383+i,h=1,labelHash='a'*64,
                         sealedMs=pub-20,matureMs=pub-15) for i in range(16)]
    trace=dict(stageRows=rows,mode='ISOLATED_AUTOMATION',externalDispatches=0,buildId='prod',decisions=events,
               model=model,budget=bgt,**{k:r[k] for k in ('jobId','scopeId','snapshotSha256','cutoffMs')})
    return a,b,trace


def main():
    if not __debug__:
        raise RuntimeError('enable assertions')
    with tempfile.TemporaryDirectory() as tmp:
        root=Path(tmp)
        empty,source=jt.fixture('1.?')
        probe=root/'empty.zip'
        with ZipFile(probe,'w') as z:
            for k,part in jt.pack(empty,source).items():
                z.writestr(k,part)
        assert not empty[v.TRAINING] and joint.check(probe)['consumedResearch']==15
        assert next(x for x in empty[v.FINDING] if x['stage']=='FIRST_USE')['observed']['ok']==1
        def doc(ticket):
            return dict(_execution=dict(ticket=ticket,appCommit='c'*40,appTree='4'*40,planCommit='a'*40,files={}))
        c,d=doc('S07.1'),doc('S07.2')
        logs=chart_fixture(root,c)
        a,b,trace=fixture(root,d)
        def save_logs():
            put(root,c,'records.jsonl',b''.join(compact(row)+b'\n' for row in logs))
            (root/'charts.json').write_bytes(compact(c))
        def save_report():
            path=root/'report.zip'
            with ZipFile(path,'w') as z:
                for k,vv in jt.pack(a,b).items():
                    z.writestr(k,vv)
            joint.check(path)
            d['flowReportRef']=put(root,d,path.name,path.read_bytes())
            trace['reportHash']=sha(path.read_bytes())
        def run():
            d['flowRef']=put(root,d,'flow.json',compact(trace))
            (root/'restart.json').write_bytes(compact(d))
            return check(root)
        save_logs()
        save_report()
        assert run()['gridRecords']==2190
        rejected=['LOG_LINE']
        def bad(obj,key,value,reason,save=None):
            old=deepcopy(obj[key])
            obj[key]=value
            if save:save()
            try:
                run()
            except Invalid as e:
                assert str(e)==reason, (reason, str(e))
                rejected.append(reason)
            else:
                raise AssertionError(reason)
            finally:
                obj[key]=old
                if save:save()
        def log(kind):
            return next(x for x in logs if x['kind']==kind)
        bad(log('DRAW'),'sourceFrameKey','other','FRAME_PREIMAGE',save_logs)
        bad(log('DRAW'),'values',[0],'DRAW_VALUES',save_logs)
        bad(log('BACKGROUND_READBACK'),'origin','VISIT','USE_BINDING',save_logs)
        bad(log('QUERY'),'processSession','wrong','VISIT_BINDING',save_logs)
        bad(log('BACKGROUND_READBACK'),'receiptSha256','7'*64,'USE_ORIGINAL',save_logs)
        bad(trace,'externalDispatches',1,'FLOW_SCOPE')
        bad(trace,'decisions',trace['decisions'][:-1],'DECISION_LEDGER')
        m=trace['model']
        for key,value,reason in [('firstSeq',401,'FIRST_USE'),('loadSession','p1','COLD_RELOAD'),
                ('clippedGradient',0,'GRADIENT'),('clippedGradient',-.3,'WEIGHT_UPDATE'),
                ('disabledHash','8'*64,'FIRST_USE'),('childHash','1'*64,'BIRTH_TRAIN')]:
            bad(m,key,value,reason)
        bad(m,'parentBehaviorHash',m['behaviorHash'],'NOVELTY_WITNESS')
        bad(m,'coldStructureHash','4'*64,'NOVELTY_WITNESS')
        bad(m['batch'][0],'matureMs',m['publishedMs'],'IMMATURE_LABEL')
        bad(m['batch'][0],'origin',383,'BATCH_SIZE')
        bad(trace['stageRows']['ENGINE_GROUP'][0],'key','X','STAGE_DENOMINATOR')
        bad(trace['stageRows']['POST_DELIVERY'][0],'state','failed','STAGE_DETAIL')
        gap=next(x for x in a[v.FINDING] if x['stage']=='QUALITY_GAP')
        bad(gap['observed']['gaps'],'unclosed',0,'QUALITY_GAP',save_report)
        bgt=trace['budget']
        bad(bgt,'generation',3,'NEXT_USE')
        bad(bgt,'sourceFrameKey','earlier','R08_FRAME')
        bad(bgt,'fitJson',bgt['fitJson'].replace('APPLIED','UNMATCHED'),'BUDGET_OUTPUT')
        orig=deepcopy(bgt)
        bgt['drawJson']=orig['drawJson'].replace('OUTPUT','NO_CALLS')
        bad(bgt,'fitJson',orig['fitJson'].replace(sha(orig['drawJson'].encode()),sha(bgt['drawJson'].encode())),'BUDGET_OUTPUT')
        trace['budget']=orig
        bad(a[v.TRAINING][0],'status','REJECTED','BIRTH_TRAIN',save_report)
        bad(a[v.CREATION][0],'status','DUPLICATE','BIRTH_TRAIN',save_report)
        bad(trace['stageRows']['FIRST_USE'][0],'key','wrong','DIAGNOSIS_LINK')
        assert run()['gridRecords']==2190
        assert len(rejected)==28
        print('FLOW FIXTURE OK 2190 records, 28 rejections incl. four-byte log. Synthetic only.')


if __name__=='__main__':
    main()
