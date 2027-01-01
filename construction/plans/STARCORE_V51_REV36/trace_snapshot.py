"""Offline diagnostic projection. Never declares a live trade, an execution proof or approval."""
from collections import Counter,defaultdict
from datetime import datetime,timezone
from pathlib import Path
import json,sys,hashlib,zipfile,re,argparse
from report_check import need,parse,digest
def clock(issue):
    need(type(issue)==str and re.fullmatch('2[0-9]{11}',issue) and 1<=int(issue[8:])<=1440,'SERIAL')
    return int(datetime.strptime(issue[:8],'%Y%m%d').replace(tzinfo=timezone.utc).timestamp())*1000+int(issue[8:])*60000+3000
def timing(rows):
    # Late rows may enter later windows. They do not qualify their own immediate successor.
    unique={}
    for r in rows:
        p=clock(r['issue'])
        need(p not in unique,'DUPLICATE_DRAW')
        unique[p]=r
    counts=Counter()
    for p,r in unique.items():
        o=int(r['open_time']);f=int(r['fetch_time'])
        if abs(p-o)>999:counts['offCalendar']+=1;continue
        c=min(p+4000,o+4000)
        if f<max(p,o):counts['before']+=1;continue
        if f>=c:counts['late']+=1;continue
        counts['inTime']+=1
        for n in (12,24,96,127,240,384):
            def eligible(q):
                row=unique.get(q)
                if not row:return False
                at=int(row['open_time'])
                return abs(q-at)<=999 and max(q,at)<=int(row['fetch_time'])<c and str(row['dirty'])=='0' and row['source_line'] in ('PRIMARY','BACKUP')
            if all(eligible(p-60000*k) for k in range(n)):counts['suffix'+str(n)]+=1
            else:break
    return {k:counts[k] for k in ('before','late','offCalendar','inTime','suffix12','suffix24','suffix96','suffix127','suffix240','suffix384')}
def bridge(settle,post):
    refs={};observed=defaultdict(Counter);distinct=set();pair=defaultdict(set)
    for x in settle:
        k=(x['target_issue'],x['settlement_hash'],x['draw_hash'])
        need(k not in refs,'DUPLICATE_SETTLE')
        refs[k]=x
    for r in post:
        key=tuple(r[n]for n in ('source','target','candidate','terminal'))
        need(key not in distinct,'DUPLICATE_DELIVERY')
        distinct.add(key)
        source,target,candidate,terminal=key
        lane=observed[source]
        lane['rows']+=1
        lane[r['state']]+=1
        if r['state']=='RETRY' and int(r['attempts'])==0:lane['retryZeroAttempts']+=1
        if source not in ('ROLLING','BRIDGE') or candidate!='':continue
        k=target,terminal,r['input_hash']
        v=refs.get(k)
        if not v or v['status']!='COMPLETED' or int(v['completed_at'])<=0 or not digest(terminal) or not digest(r['input_hash']):
            lane['missingExactCompleted']+=1;continue
        lane['exactCompleted']+=1
        if r['state']=='RETRY':
            lane['exactRetry']+=1;pair[k].add(source)
            if int(r['attempts'])==0:lane['exactRetryZeroAttempts']+=1
    return {'bySource':dict(observed),'retryDistinctCompleted':len(pair),'bothRetry':sum(len(v)==2 for v in pair.values())}
def extract(d):
    fields={}
    for r in d['recentEvidence']:
        need(r['table'] not in fields,'DUPLICATE_PROJECTION')
        fields[r['table']]=r
    tables={r['table']:r for r in d['tables']}
    need(len(tables)==len(d['tables']),'DUPLICATE_TABLE')
    def allrows(name):
        item=fields[name]
        need(item['scope']=='ALL_ROWS_FULL_METADATA_TEXT' and len(item['rows'])==tables[name]['rows'],'INCOMPLETE:'+name)
        return item['rows']
    s=allrows('v57_settlement_task_r36')
    q=allrows('r24_post_retry')
    a=allrows('v57_shadow_observation_r35')
    f=allrows('research_family_creation_cp12')
    t=allrows('r24_training_slice')
    draws=allrows('draws')
    p=allrows('v57_issue_projection_r926')
    req=tables['v57_analysis_request_r36']
    need(all(x['game_code']=='Binance1-PK10' for x in p+a),'WRONG_SCOPE')
    status=[x for x in req['states'] if x['column']=='status']
    need(sum(x['rows'] for x in status)==req['rows'] and len(status)==len(set(x['value']for x in status)),'REQUEST_CENSUS')
    return dict(scope='MIXED_HISTORY_METADATA_ONLY',snapshot=d['snapshotSha256'],source=d['sourceCommit'],
        tables=len(tables),drawRows=len(draws),drawClockProxy=timing(draws),
        requestStatus={x['value']:x['rows'] for x in status},issueProjection=Counter(x['current_state'] for x in p),
        settlementStatus=Counter(x['status']for x in s),settlementCodes=Counter(x['terminal_code'] or 'EMPTY' for x in s),
        delivery=bridge(s,q),shadowReject=Counter(x['reject_code'] for x in a),
        shadowLanes=Counter(x['lane']for x in a),creation=Counter(x['state']for x in f),
        families=Counter(x['family']for x in f),uniqueAst=len(set(x['ast_hash']for x in f)),
        trainingSlices=[{k:x[k]for k in ('slot','phase','reason','attempts','claims','commits')}for x in t],
        tableCounts={n:tables[n]['rows'] for n in ['r24_training_page','r24_training_applied','research_rolling_event_r343','research_rolling_version_r343','research_certificate_r929','research_mainline_contribution_r929']})
def probe(path):
    with zipfile.ZipFile(path) as z:
        need(len(z.namelist())==len(set(z.namelist())),'AMBIGUOUS_ZIP')
        for n,limit in [('DIAGNOSTIC_SCOPE.json',384<<20),('R31_SEMANTIC_RECEIPT.json',4<<20),('R30_REPORT.json',128<<20)]:
            need(0<z.getinfo(n).file_size<=limit,'PROFILE_OR_SIZE')
        h=parse(z.read('R31_SEMANTIC_RECEIPT.json'))
        d=parse(z.read('DIAGNOSTIC_SCOPE.json'))
        need(h['reportSha256']==hashlib.sha256(z.read('R30_REPORT.json')).hexdigest() and h['sourceCommit']==d['sourceCommit']
             and digest(d['snapshotSha256']) and h['snapshotSha256']==d['snapshotSha256'],'SNAPSHOT')
        return extract(d)
if __name__=='__main__':
    ap=argparse.ArgumentParser();ap.add_argument('zipfile',type=Path);arg=ap.parse_args()
    try:print(json.dumps(probe(arg.zipfile),ensure_ascii=False,indent=2))
    except (ValueError,KeyError,TypeError,OSError,zipfile.BadZipFile,RuntimeError) as e:
        print('UNVERIFIED',type(e).__name__,str(e)[:120],file=sys.stderr);sys.exit(1)
