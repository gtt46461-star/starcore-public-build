"""W01 build adapter. Run after the original attach_execution, before serializing both outputs."""
import re,os,json,pathlib
def require(ok,msg):
    if not ok:raise ValueError('R24_BINDING_'+msg)
def closed(pairs):
    d={}
    for k,v in pairs:
        require(k not in d,'DUPLICATE_FIELD');d[k]=v
    return d
def attach(doc,pin,expected):
    require(type(pin)is dict and set(pin)=={'planCommit','planSha256','contractSha256','repairWave','transportStage','parentReceipt'},'KEYS')
    require('repairWaveR344' not in doc and doc['source_dirty']is False,'DOCUMENT')
    w=pin['repairWave'];parent=pin['parentReceipt']
    require(re.fullmatch('W(0[1-9]|10)',w)and expected['W']==w,'WAVE')
    require(doc['fieldRepair211']['repairBatch']=='B11' and doc['fieldRepair211']['transportStage']==pin['transportStage']=='B12','ANCESTRY')
    require(doc['source_commit']==expected['APP_COMMIT'] and doc['source_tree']==expected['APP_TREE'],'SOURCE')
    for k,name in [('planCommit','PLAN_COMMIT'),('planSha256','PLAN_SUM'),('contractSha256','CONTRACT_SUM')]:
        require(re.fullmatch('[0-9a-f]{40}' if k=='planCommit'else '[0-9a-f]{64}',pin[k]) and pin[k]==expected[name],name)
    if w=='W01':require(parent is None and expected.get('PARENT_LOCK_SUM','')=='','FIRST')
    else:require(type(parent)is str and re.fullmatch('[0-9a-f]{64}',parent) and parent==expected['PARENT_LOCK_SUM'],'PARENT')
    return dict(doc,repairWaveR344=pin.copy())
def from_environment(doc):
    p=pathlib.Path(os.environ['STARCORE_W_BINDING'])
    require(p.is_absolute()and p.is_file()and not p.is_symlink(),'PATH')
    return attach(doc,json.loads(p.read_bytes(),object_pairs_hook=closed),os.environ)

def checked(doc, repo):
    wave = (pathlib.Path(repo)/'release/repair_wave.txt').read_text().strip()
    require(os.environ.get('W') == wave, 'SOURCE_WAVE')
    require('postDeliveryRepair' in doc, 'POST_DELIVERY')
    return from_environment(doc)
