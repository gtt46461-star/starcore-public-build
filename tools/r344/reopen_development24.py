"""Isolated historical input. Keep each first-seen clock within its own archive."""
from pathlib import Path
import argparse,datetime,hashlib,io,json,sys,zipfile,re

FILE='construction/STARCORE_R31_FINAL_20261104/evidence/original_report'
SCOPE='4709eed5dfb79b7e9c44a2ec21d102b1f9f9b17f65b382c22ec298276de064af'
REPORT='d652fd3f94c9b515ff9be281e567bbfda70f82091c9b1a979c00286fbd4f5431'
def require(ok,why):
    if not ok:raise ValueError(why)

def sha(b):return hashlib.sha256(b).hexdigest()

def checked(data,scope,report):
    require(sha(data)==scope and len(report)==64,'SCOPE')
    x=json.loads(data)
    table,=[t for t in x['recentEvidence'] if t['table']=='draws']
    require(table['complete'] is True and len(table['rows'])==int(table['totalRows'])==int(table['exportedRows'])==5000,'PARTIAL')
    result=[];prev=-1
    for v in sorted(table['rows'],key=lambda x:x['issue']):
        issue=v['issue']
        require(bool(re.fullmatch('[0-9]{12}',issue)) and 1<=int(issue[-4:])<=1440,'ISSUE')
        seq=datetime.datetime.strptime(issue[:8],'%Y%m%d').toordinal()*1440+int(issue[-4:])
        nums=[int(v['n'+str(i)]) for i in range(1,11)]
        opened,seen=int(v['open_time']),int(v['first_seen_at'])
        require(v['dirty']=='0' and seen>=opened>0 and sorted(nums)==list(range(1,11)),'DRAW')
        canon='R815_DRAW_V2|'+issue+'|'+'|'.join(map(str,nums))
        require(v['draw_hash_version']=='2' and sha(canon.encode('ascii'))==v['draw_hash_v2'],'DRAW_V2')
        require(prev<seq and (not result or opened>result[-1][1]),'TIME_ORDER')
        prev=seq
        result.append((issue,opened,seen,*nums))
    return result

def r31(source):
    folder=source/FILE
    entries=[json.loads(x) for x in (folder/'ARCHIVE_MANIFEST.jsonl').read_text().splitlines()]
    for name,h in [('R30_REPORT.json',REPORT),('DIAGNOSTIC_SCOPE.json',SCOPE)]:
        item,=[x for x in entries if x['kind']=='member' and x.get('name')==name]
        b=(folder/name).read_bytes()
        require(len(b)==item['raw_bytes'] and sha(b)==h==item['raw_sha256'],'MEMBER')
    return checked(b,SCOPE,REPORT)

def all_sources(source,folder,manifest):
    archives=json.loads(manifest.read_bytes())['archives']
    require(len(archives)==7,'SEVEN')
    for code,meta in sorted(archives.items()):
        raw=(folder/(code+'.zip')).read_bytes()
        require(sha(raw)==meta['outer'],'OUTER')
        with zipfile.ZipFile(io.BytesIO(raw)) as z:
            name,=[n for n in z.namelist() if n.endswith('/STARCORE_FULL_REPORT.zip')]
            inner=z.read(name)
        require(sha(inner)==meta['inner'],'INNER')
        with zipfile.ZipFile(io.BytesIO(inner)) as z:
            b=z.read('DIAGNOSTIC_SCOPE.json')
            h=sha(z.read('R30_REPORT.json'))
            require(h==meta['report'],'REPORT')
        yield code,checked(b,sha(b),h)
    yield 'e31',r31(source)

def main():
    parser=argparse.ArgumentParser()
    for k in ('source','folder','manifest'):parser.add_argument(k,type=Path)
    export=parser.add_mutually_exclusive_group()
    export.add_argument('--stream',action='store_true')
    export.add_argument('--android',action='store_true')
    a=parser.parse_args()
    require(not (a.stream or a.android) or not sys.stdout.isatty(),'PIPE_INTO_READER')
    groups=list(all_sources(a.source,a.folder,a.manifest))
    index={};stats=[]
    for i,(code,rows) in enumerate(groups):
        before=len(index)
        for issue,opened,known,*numbers in rows:
            require(index.setdefault(issue,numbers)==numbers,'CONFLICT')
        stats.append(dict(frame=i,count=len(rows),additional=len(index)-before,
                          observedBeforeNext=sum(r[2]<=s[1]-5000 for r,s in zip(rows,rows[1:])),
                          digest=sha(json.dumps(rows,separators=(',',':')).encode())))
    print(json.dumps(dict(scope='EXPOSED_DEVELOPMENT_ONLY',distinct=len(index),frames=stats,
                          independent=False,formal=False)),file=sys.stderr)
    if a.android:
        require(groups[1][0]=='173' and stats[1]['digest']=='4ecc8d2d0504cae89b5339f429cac8c06ed3f175470af8478508c157e830d505','ANDROID_FRAME')
        for issue,opened,seen,*digits in groups[1][1]:
            day=datetime.datetime.strptime(issue[:8],'%Y%m%d').date()
            ordinal=(day-datetime.date(2020,1,1)).days*1440+int(issue[-4:])
            print(issue,ordinal,opened,seen,*digits)
    if a.stream:
        for code,rows in groups:
            print(code)
            for row in rows:print(*row)

if __name__=='__main__':main()
