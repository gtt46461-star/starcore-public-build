"""Pure host regression. The archive supplies only the R16 budget payload; simulations are labeled separately."""
from pathlib import Path as P
import argparse, subprocess, hashlib, tempfile, json, runpy, shutil
DIR=P(__file__).resolve().parent
J=P('app/src/main/java/com/ethk3/novaonepro')
def need(ok,why):
    if not ok: raise ValueError(why)
def section(s,start,stop):
    return s[s.index(start):s.index(stop,s.index(start))]
def java(root,name):
    path=root/J/(name+'.java')
    return (path if path.is_file() else path.parent/'strategyv2'/path.name).read_text()
def parts(root):
    obs=java(root,'ResearchObservatoryR30R1')
    ctx=java(root,'ResearchContextR30R1')
    repo=java(root,'ResearchWorkbenchRepositoryR30R1')
    start=' // R16 uses cumulative,' if 'budgetCostsR19' in obs else ' static void classifyFrameR335('
    body=(section(obs,' static Map<String,Object> map()', ' static Map<String,Object> header(')+
          section(obs,' @SuppressWarnings("unchecked") static List<Object> points(', ' static Map<String,Object> blocked(')+
          section(obs,start,' static void appendHeadR335(')+
          repo[repo.index('    static Panel missing('):].rstrip()[:-1])
    budget=section(obs,'   List<Map<String,Object>> costs=rt==null?', 'f.put("admittedResearchChildren"')
    threshold=section(ctx,' private PolicySpecR27 calibrationFrameR335(', 'double fitted=').split('return null;',1)[1].replace('ResearchObservatoryR30R1.','')
    need('if(Boolean.FALSE.equals(frame.get("usableResearchProduct")))continue;' in ctx,'consumer contract')
    return body,budget,threshold
def probe(folder,root,patched,retained):
    d=folder/'compiled';d.mkdir()
    for name in ['V51ChecksumEngine','ResearchVisualDataR82','ReportSourceStateR341','StatsR27','JsonR27','ResearchFrameBoundR30R1','ResearchGraphSpecsR30R1','ResearchMeasureKindR31']:
        (d/(name+'.java')).write_text(java(root,name))
    (d/'ResearchResultContractR31.java').write_text('\n'.join(java(root,'ResearchResultContractR31').splitlines()[:37])+'\n}')
    (d/'MatrixRegistryR30.java').write_text('package com.ethk3.novaonepro.strategyv2; import java.util.*; class MatrixRegistryR30{static class Definition{String namespace,kind;} static List<Definition> all(){throw new AssertionError();}}')
    if patched:
        for name in ('ResearchContextR30R1','ResearchObservatoryR30R1'):
            p=J/'strategyv2'/(name+'.java')
            (folder/p).parent.mkdir(exist_ok=True,parents=True)
            shutil.copyfile(root/p,folder/p)
        subprocess.run(['git','apply','--whitespace=error',str(DIR/'research.patch')],check=True,cwd=folder)
        for name in ('ResearchWorkbenchRepositoryR30R1',):
            shutil.copyfile(root/J/(name+'.java'),folder/J/(name+'.java'))
    body,budget,threshold=parts(folder if patched else root)
    source=(DIR/'ChartHost19.java').read_text().replace('// PRODUCTION_BODY',body).replace('// PRODUCTION_BUDGET',budget).replace('// PRODUCTION_THRESHOLD',threshold)
    (d/'ChartHost19.java').write_text(source)
    (d/'budget.json').write_text(json.dumps(retained,ensure_ascii=False))
    subprocess.run(['java','-m','jdk.compiler/com.sun.tools.javac.Main','-proc:none','-encoding','UTF-8','-d',str(d),*map(str,sorted(d.glob('*.java')))],check=True)
    return json.loads(subprocess.check_output(['java','-cp',str(d),'com.ethk3.novaonepro.strategyv2.ChartHost19',str(d/'budget.json')]))
def main(a):
    old=runpy.run_path(str(a.plan/'chart/test.py'))
    fields,payloads,_=old['field'](a.field)
    need(fields['historicalPayloadFacts']['R16cpuRecords']==13,'294 source')
    b=payloads['R16']['frame']
    need('session_id FROM r30r1_task_progress' not in parts(a.candidate)[1],'candidate drift')
    need(all(x in java(a.candidate,'ResearchStoreR30R1') for x in ('session_id','r30r1_task_progress')),'column unavailable')
    need('session' in java(a.candidate,'ResearchPoolR27'),'producer drift')
    out={}
    for tag,root,patched in [('base',a.source,False),('candidate',a.candidate,False),('patched',a.candidate,True)]:
        with tempfile.TemporaryDirectory() as tmp:out[tag]=probe(P(tmp),root,patched,b)
    pre=out['candidate'];post=out['patched']
    need(out['base']==pre,'base vs candidate difference')
    for key in ['costOnly','disjoint']:
        need(pre[key]==[False,0,1,True] and post[key]==[True,1,1,True],key)
    for key in ['matching','duplicateCost']:
        need(post[key]==[True,1,1,True],key)
    need(pre['pendingWithStaleSession']==12 and post['pendingWithStaleSession']==-1,'stale pending')
    need(post['conflictingCost']=='RESOURCE_CONFLICTING_TASK_CPU' and post['unknown']==[False,0,0,False] and post['zero']==[True,1,0,False],'cost shape')
    need(pre['retainedR16Projection']==[True,6,15,True] and post['retainedR16Projection']==[True,6,13,True],'historical projection')
    for key in ['rebuildFromCostsAndSixProgressKeysAssumeSame','rebuildFromCostsAndSixProgressKeysAssumePrior']:
        need(pre[key]==[True,6,15,True] and post[key]==[True,13,13,True],key)
    for k in ['n19','n20','n199','inconsistentSupport','impossibleProbability']:
        need(post[k][2:]==[0,False,'NONE'],k)
    for k in ['wrongPosition','inconsistentSupport','impossibleProbability']:
        need(pre[k][-1]=='POSITIVE' and post[k][-1]=='NONE',k)
    need(pre['n200base'][-1]=='NONE' and post['n200base'][-1]=='POSITIVE','5% boundary')
    need(post['n200under'][-1]=='NONE' and post['n200negative'][-1]=='NEGATIVE' and post['n200over'][-1]=='POSITIVE','threshold')
    return dict(scope='HOST_PRODUCTION_METHODS_WITH_CURSOR_FIXTURES_NOT_ANDROID',patch=hashlib.sha256((DIR/'research.patch').read_bytes()).hexdigest(),results=out)
if __name__=='__main__':
    p=argparse.ArgumentParser()
    for k in ['plan','source','candidate','field']:p.add_argument('--'+k,type=P,required=True)
    print(json.dumps(main(p.parse_args()),indent=2,sort_keys=True))
