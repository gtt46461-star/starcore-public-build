"""Paired, overlapping archival replays. Keep per-opportunity traces private."""
import argparse
import base64
import hashlib
import json
from pathlib import Path
import struct
import subprocess
from study_rules24 import sources
from restore_inputs24 import require


def suffix(encoded):
    raw=base64.b64decode(encoded,validate=True)
    offset=12+struct.unpack_from('>I',raw,8)[0]
    rows=struct.unpack_from('>I',raw,offset)[0]
    start=offset+4
    for _ in range(rows-541):
        start+=1+raw[start]+8+10+32
    payload=raw[:offset]+struct.pack('>I',541)+raw[start:-32]
    return hashlib.sha256(payload+hashlib.sha256(payload).digest()).hexdigest()


def run(a):
    original,manifest=sources(a)
    wire=''.join('\t'.join(row)+'\n' for row in original.values())
    answer=subprocess.run(['java','-Xmx1400m','-cp',a.cp,'com.ethk3.novaonepro.r952.FactorReplayR24',str(a.registry)],
                          input=wire.encode(),stdout=subprocess.PIPE,check=True)
    def group(key):
        return [json.loads(v.split(b' ',1)[1]) for v in answer.stdout.splitlines() if v.startswith(key+b' ')]
    arms,pairs,events=group(b'ARM'),group(b'PAIR'),group(b'XI')
    require((len(arms),len(pairs),len(events))==(16,8,960),'incomplete factorial')
    require(len({r['genome'] for r in pairs+events})==1,'Xi identity')
    # Rebuild the entire SCDEV1 wire independently. A shared suffix has
    # two source receipts but only one content identity.
    expected={(src,key) for src,row in original.items() for key in (src,suffix(row[2]))}
    require(len(expected)==8 and expected=={(p['source'],p['input']) for p in pairs},'source coverage')
    unique={}
    seen=set()
    for p in pairs:
        short=p['rows']==541
        require(short==(p['input']!=p['source']),'derived source identity')
        fits=[r for r in arms if (r['source'],r['input'])==(p['source'],p['input'])]
        trace=[r for r in events if (r['source'],r['input'])==(p['source'],p['input'])]
        require(len(fits)==2 and {r['design'] for r in fits}=={'WITH_INTERACTION','WITHOUT_INTERACTION'}
                and fits[0]['calendar']==fits[1]['calendar'] and fits[0]['structure']!=fits[1]['structure'],'paired graph')
        for r in fits:
            require(r['source']==p['source'] and r['rows']==p['rows'] and r['train']==(300 if short else 1200)
                    and r['matchedRows']==r['train']+120 and r['restoreMatches'] and r['gradients']>0
                    and r['initial']!=r['weights'] and r['valid']==120,'fit integrity')
        identity=hashlib.sha256(json.dumps([{k:v for k,v in t.items() if k!='source'} for t in trace],
                                            sort_keys=True).encode()).hexdigest()
        require(unique.setdefault(p['input'],identity)==identity,'duplicate suffix produced different results')
        p['firstByContent']=p['input'] not in seen
        seen.add(p['input'])
        require([t['index'] for t in trace]==list(range(120)) and len({t['issue'] for t in trace})==120,'trace')
        require(sum(t['base']!=t['interaction'] for t in trace)==p['actionDifferences'],'behavior mismatch')
        for t in trace:
            pooled=base64.b64decode(t['nextPooledF32BE'],validate=True)
            require(t['prefixN']==p['rows']-120+t['index'] and
                    (t['next']=='INSUFFICIENT_HISTORY')==(t['prefixN']<1560)==(not pooled),'Xi history')
            require(len(pooled) in (0,400) and all(bin(t[k]).count('1')==3 for k in ('base','interaction')),'table/K3')
        for field,label in (('actions','ACTION'),('unavailable','INSUFFICIENT_HISTORY'),('abstained','ABSTAIN')):
            require(p[field]==sum(t['next']==label for t in trace),'Xi gate')
        require(p['hits']==sum(t['next']=='ACTION' and t['rawLabel'] for t in trace),'Xi action denominator')
    for src in original:
        same=[r['input'] for r in pairs if r['source']==src]
        require(len(same)==2 and [t['issue'] for t in events if t['source']==src and t['input']==same[0]]==
                [t['issue'] for t in events if t['source']==src and t['input']==same[1]],'cutoff drift')
    private=a.out.with_name(a.out.stem+'-private.jsonl')
    with private.open('xb') as out:
        for t in events:
            out.write((json.dumps(t,sort_keys=True)+'\n').encode())
    data=dict(scope='HISTORICAL_DEVELOPMENT_ONLY',overlapping=True,futureCredits=0,settlements=0,
              traceSha256=hashlib.sha256(private.read_bytes()).hexdigest(),traceN=len(events),uniqueInputN=len(unique),uniqueInputs=unique,
              archives={k:manifest['archives'][k]['outer'] for k in ('173','0a0f','211')},
              registry=hashlib.sha256(a.registry.read_bytes()).hexdigest(),pairs=pairs,arms=arms)
    a.out.write_text(json.dumps(data,indent=2,sort_keys=True)+'\n')


if __name__=='__main__':
    p=argparse.ArgumentParser()
    for key in ('archives','manifest','cases','registry','out'):
        p.add_argument('--'+key,type=Path,required=True)
    p.add_argument('--cp',required=True)
    run(p.parse_args())
