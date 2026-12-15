"""Mutate in-memory copies of independent Android ZIP members. Never mint a report."""
import argparse
from copy import deepcopy
import io
import json
from pathlib import Path
import sys
from zipfile import ZipFile

sys.path.insert(0,str(Path(__file__).resolve().parents[2]))
import report_review_r24 as verify


class Changed:
    def __init__(self,z,changed,alias=None):
        self.z,self.changed,self.alias=z,changed,alias
    def namelist(self):
        return self.z.namelist()+([self.alias] if self.alias else [])
    def getinfo(self,name):
        info=deepcopy(self.z.getinfo(name))
        if name in self.changed:
            info.file_size=len(self.changed[name])
        return info
    def open(self,name):
        return io.BytesIO(self.changed[name]) if name in self.changed else self.z.open(name)
    def read(self,entry):
        name=entry if isinstance(entry,str) else entry.filename
        return self.changed[name] if name in self.changed else self.z.read(name)


def test(a,z):
    ids=verify.registries(a.contracts)
    receipt='R31_SEMANTIC_RECEIPT.json'
    report='R30_REPORT.json'
    original=verify.read(z,ids,a.source,a.apk,legacy=a.prior_diagnostic)
    seen={}
    def refuse(name,error,archive=None,*,source=None,apk=None,legacy=a.prior_diagnostic):
        try:
            verify.read(archive if archive is not None else z,ids,source or a.source,apk or a.apk,legacy=legacy)
        except ValueError as e:
            if str(e)!='A30_'+error:
                raise AssertionError((name,error,str(e))) from e
            seen[name]=str(e)
        else:
            raise AssertionError('accepted '+name)
    def mutate(name,error,edit):
        # Change both report bytes and the declared hash, so the independent reader
        # must diagnose the altered semantics rather than a stale outer digest.
        d=verify.parse(z.read(report))
        s=verify.parse(z.read(receipt))
        edit(d,s)
        raw=verify.canonical(d)
        s['reportSha256']=verify.digest(raw)
        refuse(name,error,Changed(z,{report:raw,receipt:verify.canonical(s)}))
    def alternate(h):
        return ('a' if h[0]!='a' else 'b')+h[1:]
    refuse('differentApk','ARCHIVE_ORIGIN',apk=alternate(a.apk))
    refuse('differentSource','RECEIPT',source=alternate(a.source))
    refuse('zipAlias','ZIP_NAMES',Changed(z,{},'./'+report))
    refuse('zipDuplicate','ZIP_NAMES',Changed(z,{},report))
    refuse('parent','ZIP_NAMES',Changed(z,{},'../../x'))
    refuse('ambiguousKey','DUPLICATE_JSON_KEY',Changed(z,{receipt:b'{"jobId":"decoy",'+z.read(receipt).lstrip()[1:]}))
    page=next(k for k in z.namelist() if k.startswith('catalog-'))
    refuse('changedCatalogPage','CATALOG_DIGEST',Changed(z,{page:b' '+z.read(page)}))
    member='source-input-r24.json'
    refuse('changedInputManifest','PHYSICAL_SOURCE',Changed(z,{member:z.read(member)+b' '}))
    mutate('receiptJob','RECEIPT',lambda d,s:s.update(jobId='alien'))
    mutate('chapterClock','CHAPTER_ID',lambda d,s:d['chapters'][5]['snapshotWatermark'].update(factsReadAt=-2))
    mutate('metricClock','FOREIGN_SNAPSHOT',lambda d,s:d['metricResults'][1]['sourceSnapshot'].update(factsReadAt=-1))
    mutate('logicalTableCopy','TABLE_SOURCE',lambda d,s:d['researchTables'][0].update(status='changed'))
    def edited(d,k):
        return d['objectIndex'][k]['objects'][0]
    for group in verify.KINDS:
        mutate('sameLengthWrongId_'+group,'ID_SET_id',lambda d,s:edited(d,group).update(id='UNDECLARED'))
    mutate('passWithoutExecution','UNSOURCED_OBJECT_PASS',
           lambda d,s:edited(d,'researchCharts')['lifecycleR31'].update(status='PASS',ran='NOT_RUN'))
    def wrong_check(d,s):
        s['checks']['foreign']=s['checks'].pop(next(iter(s['checks'])))
    mutate('renamedCheck','CATALOG_DIGEST',wrong_check)
    def false_count(d,s):
        s['checkAssessmentR342']['execution']['EXECUTED']=777
    mutate('inventedCoverage','DOMAIN_COUNTS',false_count)
    def impersonate(d,s):
        layer=deepcopy(original['recalculated'])
        layer['metrics']['naturalRows']['Q01']=layer['metrics']['syntheticQ08']
        layer['metrics']['naturalRows']['Q01'][1]='PASS'
        s[verify.KEY]=layer
    mutate('q08AsNatural','SEPARATE_READER',impersonate)
    def altered(d,s):
        layer=deepcopy(original['recalculated'])
        layer['objects']['matrices']['rowsSha256']=alternate(layer['objects']['matrices']['rowsSha256'])
        s[verify.KEY]=layer
    mutate('foreignIndex','SEPARATE_READER',altered)
    def promote(d,s):
        layer=deepcopy(original['recalculated'])
        layer.update(independentFutureAccepted=True)
        s[verify.KEY]=layer
    mutate('engineeringAsIndependent','SEPARATE_READER',promote)
    if original['layerDelivered']:
        def source(d):
            return d['chapters'][11]['completeSnapshotEvidenceR31']['sources']['sourceJourneyR24']
        mutate('fakeConsent','JOURNEY_AUTHORITY',lambda d,s:source(d).update(canGrant=True))
        mutate('substituteJob','JOURNEY_CLOCK',lambda d,s:source(d).update(jobId='other'))
        mutate('fabricatedLearning','JOURNEY_ROLE',
               lambda d,s:source(d).update(latestRequest=dict(stage='PREDICTED_ALWAYS_WINS')))
        mutate('emptyResultWithMarket','NONEMPTY_ROLE',
               lambda d,s:source(d).update(latestResult=dict(stage='NO_EXACT_RESULT',result='f'*64)))
        mutate('impossibleDay','BAD_TARGET',
               lambda d,s:source(d).update(latestResult=dict(stage='MISSING_REQUEST',target='202602290001')))
        mutate('removeLayer','SEPARATE_READER',lambda d,s:s.pop(verify.KEY))
    else:
        refuse('legacyAsModern','SEPARATE_READER',legacy=False)
    return dict(test='ISOLATED_MUTATIONS',job=original['jobId'],reportSha256=original['reportSha256'],
                archiveSha256=verify.digest(a.report.read_bytes()),originalDelivered=original['layerDelivered'],
                originalLayerSha256=verify.digest(verify.canonical(original['recalculated'])),rejected=seen,
                passed=len(seen),independentFuture=False,formalAcceptance=False)


if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('report',type=Path)
    p.add_argument('--source',required=True)
    p.add_argument('--apk',required=True)
    p.add_argument('--contracts',type=Path,required=True)
    p.add_argument('--prior-diagnostic',action='store_true')
    a=p.parse_args()
    with ZipFile(a.report) as z:
        print(json.dumps(test(a,z),sort_keys=True,separators=(',',':')))
