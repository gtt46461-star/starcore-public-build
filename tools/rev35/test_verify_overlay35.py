"""Exercise the receipt reader with synthetic dictionaries only. No real signing or upgrade claim."""
import datetime
import hashlib
import json
from pathlib import Path
import random
import sys
import unittest
from unittest.mock import patch

sys.path.insert(0,str(Path(__file__).resolve().parent))
import verify_overlay35 as reader


def reference_population():
    start=datetime.datetime(2026,10,1,tzinfo=datetime.timezone(datetime.timedelta(hours=8)))
    rng=random.Random(240294)
    data=[]
    for i in range(5000):
        at=start+datetime.timedelta(minutes=i)
        issue=at.strftime('%Y%m%d')+f'{i%1440+1:04d}'
        label='R815_DRAW_V2|'+issue+'|'+'|'.join(map(str,rng.sample(range(1,11),10)))
        data.append([issue,int(at.timestamp())*1000,hashlib.sha256(label.encode()).hexdigest()])
    return hashlib.sha256((json.dumps(data,indent=2,ensure_ascii=False,sort_keys=True)+'\n').encode()).hexdigest()


class Readback(unittest.TestCase):
    @classmethod
    def setUpClass(cls):
        cls.population=reference_population()

    def setUp(self):
        self.identity=dict(sourceCommit='2'*40,versionCode=577311415,
            versionName='R34.2-B12-2026-12-27-577311415',publishable=False,
            applicationId=reader.APP,databaseName=reader.DATABASE,buildType='overlay',
            expectedCertificateSha256=reader.CERT,debuggable=False,publishedWave=None)
        self.signed=dict(self.identity,apkSha256='a'*64,testApkSha256='b'*64,workflowRun='42',
                         controller='c'*40,sourceCleanAfterBuild=True)
        prior=dict(previousVersion=577311414,previousSha256=reader.PREVIOUS,
            nextVersion=577311415,nextSha256='a'*64,uidPreserved=True,databaseIdPreserved=True,
            rows=5000,trades=0,drawDigest=self.population,adbInstallReplace=True,offlineEmulator=True,
            ordinaryLaunchMs=[141,132])
        self.upgrade=dict(scope='OFFLINE_API_34_SYNTHETIC_DATABASE_REAL_APKS',source='2'*40,
            versionCode=577311415,runtimeVersionBeforeTest=self.identity['versionName'],apkSha256='a'*64,
            originalVersion=577311294,uidPreserved=True,databaseIdPreserved=True,installedByteMatch=True,
            originalApk='4801b5db8315d55b284a1cb25765ed7040975f3bf51c08275c98270cfcd003be',
            originalHistorySha256=self.population,probe='W01_294_FIXED',integrity='ok',
            unassistedFirstOpen=True,trades=0,online=False,independentFuture=False,
            formalSettlement=None,deviceVerified=False,publishedWave=None,
            tables={'draws':{'originalRows':5000,'missingRows':0}},launchMs=[193,101],previousOverlay=prior)

    def check(self):
        reader.verify_receipts(self.identity,'a'*64,self.signed,self.upgrade,'42','c'*40)

    def test_consistent_receipts(self):
        self.check()

    def test_mutually_agreeing_substitute_history_must_fail(self):
        self.upgrade['originalHistorySha256']=self.upgrade['previousOverlay']['drawDigest']='d'*64
        with self.assertRaises(ValueError):
            self.check()

    def test_upgrade_provenance_and_two_real_cold_start_measurements(self):
        for field,value in [('originalApk','d'*64),('probe','OTHER'),('uidPreserved',1),
                ('databaseIdPreserved',False),('trades',1),('integrity','bad'),
                ('launchMs','12'),('launchMs',[0,None]),('launchMs',[True,1]),
                ('launchMs',[1]),('launchMs',[-1,8]),('launchMs',[2.5,2])]:
            with self.subTest(field=field,value=value),patch.dict(self.upgrade,{field:value}):
                with self.assertRaises(ValueError):self.check()
        for field,value in [('previousSha256','d'*64),('nextSha256','e'*64),
                ('ordinaryLaunchMs',[None,None]),('ordinaryLaunchMs',[10]),('rows',4999),
                ('adbInstallReplace',False),('offlineEmulator',0)]:
            with self.subTest(field=field),patch.dict(self.upgrade['previousOverlay'],{field:value}):
                with self.assertRaises(ValueError):self.check()

    def test_controller_and_signer_boundaries(self):
        for k,v in [('apkSha256','c'*64),('testApkSha256','a'*64),('sourceCommit','d'*40),
                ('controller','0'*40),('workflowRun',42),('expectedCertificateSha256','a'*64),
                ('publishable',True),('buildType','inspection'),('sourceCleanAfterBuild',False)]:
            with self.subTest(field=k),patch.dict(self.signed,{k:v}):
                with self.assertRaises(ValueError):self.check()

    def test_duplicate_json_and_nonfinite_fail(self):
        for raw in ['{"a":1,"a":1}','{"a":{"b":2,"b":3}}','{"a":NaN}','[Infinity]']:
            with self.assertRaises(ValueError):reader.parse(raw)


if __name__=='__main__':
    unittest.main()
