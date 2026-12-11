"""Classify historical test evidence by original Git bytes and inspect a signed candidate archive."""
import argparse
from collections import Counter
import csv
import gzip
import hashlib
import io
import json
from pathlib import Path
import subprocess
import zipfile
APP='3d1743718be7905fd700856f6a336e26afe9f7c9'
APK='e2afdd0be34339754710773533933dc08bde7db537c012748b45ab7e5e138a47'
ZIP='1ae6d757e00630ee747ff00576a7294506f4cdd1c8c879b0a12c5bd3a2e85bae'
def main():
    p=argparse.ArgumentParser()
    p.add_argument('--app', type=Path, required=True)
    p.add_argument('--index',type=Path,required=True,help='source_file_analysis.tsv.gz')
    p.add_argument('--signed-zip',type=Path,required=True,help='field-296-signed.zip from run 47619764818')
    a=p.parse_args()
    with gzip.open(a.index,'rt') as f:
        rows=[r for r in csv.DictReader(f,delimiter='\t') if 'application' in r['roles'].split('|') and r['kind'] in {'xml','json','jsonl'} and r['check_result'] in {'empty_json_artifact','zero_filled_json_artifact','parse_failed'}]
    def git(*args):return subprocess.check_output(['git','-C',str(a.app),*args])
    blobs={}
    counts=Counter()
    for r in rows:
        h=r['git_blob']
        if h not in blobs:blobs[h]=git('cat-file','blob',h)
        data=blobs[h]; cls=r['check_result']
        prefix='verification/r3251-construction/owner4/'
        if not data and (prefix in r['path'] and '/control-metadata/entry-bound/' in r['path']): k='intentionalEntryLimitFiles'
        elif not data:k='otherEmptyJSONL'
        elif not data.strip(b'\0') and prefix in r['path'] and '/control-metadata/' in r['path']:k='intentionalByteLimitFiles'
        elif data==b'{BROKEN' and prefix in r['path']:k='intentionalBrokenInput'
        elif cls=='parse_failed':
            lines=data.splitlines()
            diag=0;doc=0
            for line in lines:
                try:json.loads(line);doc+=1
                except(ValueError,UnicodeError): diag+=1
            if len(lines)==2 and doc==diag==1 and any(l.startswith(b'Picked up JAVA_TOOL_OPTIONS:') for l in lines):k='JSONPlusJVMStderr'
            elif not doc and b'NoSuchMethodError' in data:k='failedOldHostABI'
            elif doc and diag and r['kind']=='jsonl':k='oldMixedJSONLLog'
            else:raise AssertionError((r['path'],doc,diag))
        else:raise AssertionError(r)
        counts[k]+=1
    cases=json.loads(json.dumps(dict(counts)))
    expected={'intentionalEntryLimitFiles':6147,'otherEmptyJSONL':3,'intentionalByteLimitFiles':99,'intentionalBrokenInput':3,'JSONPlusJVMStderr':35,'failedOldHostABI':1,'oldMixedJSONLLog':8}
    assert cases==expected,cases
    sink=git('show',APP+':tools/r31/storage_host/R31ReportSinkHostTest.java')
    assert all(s in sink for s in [b'new byte[4096]',b'new byte[65536]',b'n<2049',b'new byte[0]',b'writeAtomic(orphanIntent,"{BROKEN")',b'unreadableIntentsPreserved'])
    zip_bytes=a.signed_zip.read_bytes(); assert hashlib.sha256(zip_bytes).hexdigest()==ZIP
    with zipfile.ZipFile(io.BytesIO(zip_bytes)) as z:
        apk=z.read('STARCORE-577311296-3d1743718be7-release.apk')
    assert hashlib.sha256(apk).hexdigest()==APK
    with zipfile.ZipFile(io.BytesIO(apk)) as z:
        members=z.namelist(); bad=[x for x in members if any(q in x for q in ('bound-host-artifacts','baseline-golden','hard-quota','entry-bound'))]
        assert not bad
    print(json.dumps({'source':APP,'countsByPath':cases,'xmlAnomaliesThisSet':sum(r['kind']=='xml' for r in rows),'APKEntries':len(members),'fixtureAPKEntries':len(bad),'candidateAPKHash':APK},indent=2))
if __name__=='__main__':main()
