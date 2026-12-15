"""Isolated byte transport fault cases. These ZIPs are not app observations."""
import hashlib
import io
import json
from pathlib import Path
import tempfile
import unittest
import zipfile
from provider_restore_r24 import LIMIT, NAME, reopen


def digest(raw):
    return hashlib.sha256(raw).hexdigest()


def data(obj):
    return json.dumps(obj,separators=(',',':')).encode()


def package(size):
    target = io.BytesIO()
    with zipfile.ZipFile(target,'w',compression=zipfile.ZIP_STORED) as z:
        for path in ('source-input-r24.json','source-manifest.json','R30_REPORT.json','R31_SEMANTIC_RECEIPT.json'):
            z.writestr(path,b'{}')
        header = target.tell()
        z.writestr('load.bin',b'0'*max(1,size-header))
    return target.getvalue()


class Transport(unittest.TestCase):
    def setUp(self):
        self.small = package(5000)
        self.large = package(LIMIT+1)

    def run_case(self, raw, fault='', expected=None):
        flags = dict(evidenceComplete=True,checksComplete=True,allChecksPassed=False)
        job = digest(b'isolated transport')
        manifest = digest(b'isolated snapshot')
        state = dict(jobId=job,stage='READY_TO_SHARE',mode='FULL_REPORT',publishedDir='archive',manifestSha=manifest,**flags)
        n = (len(raw)+LIMIT-1)//LIMIT
        index = dict(flags,jobId=job,manifestSha256=manifest,totalVolumeBytes=len(raw),expectedVolumes=n,
                     exportedVolumes=n,omittedVolumes=0,partBytes=LIMIT,files=[])
        if n>1:
            index.update(format='SCREPORT_ZIP_PARTS_R30_1',zipBytes=len(raw),zipSha256=digest(raw))
        else:
            index['format']='SCREPORT_SINGLE_ZIP_R992'
        payload={}
        for i in range(n):
            name = NAME+(f'.part{i+1:02}' if n>1 else '')
            member = raw[i*LIMIT:(i+1)*LIMIT]
            payload['delivery/'+name]=member
            item = dict(name=name, path='delivery/'+name, bytes=len(member), sha256=digest(member),
                        kind='ZIP_PART' if n>1 else 'SINGLE_ZIP')
            if n>1:
                item.update(partNumber=i+1,offset=i*LIMIT)
            index['files'].append(item)
        last = index['files'][-1]
        key = last['path']
        if fault=='order': index['files'].reverse()
        if fault=='offset': last['offset']-=1
        if fault=='foreign': state['jobId']=digest(b'foreign')
        if fault=='volume': payload[key]=b'X'+payload[key][1:]
        if fault=='length': payload[key]=payload[key][:-1]
        if fault=='extra': payload[key]+=b'!'
        if fault=='metadata': index['checksComplete']=False
        if fault=='missing': index['files'].pop()
        if fault=='not_ready': state['stage']='VERIFYING'
        if fault=='path': last['path']='delivery/../foreign'
        if fault=='ordinal': last['partNumber']=True
        payload['delivery/index.json']=data(index)
        if fault=='duplicate': payload['delivery/index.json']=b'{"files":[],'+payload['delivery/index.json'][1:]
        seal = dict(jobId=job,relativeDir='archive',manifestSha256=manifest,evidenceComplete=True,
                    deliveryIndexSha256=digest(payload['delivery/index.json']))
        if fault=='index': seal['deliveryIndexSha256']=digest(b'foreign')
        if fault=='seal': seal['jobId']=digest(b'foreign')
        payload.update({'published.json':data(seal),'job.json':data(state)})
        expected_hash=digest(raw) if fault!='whole' else digest(b'wrong')
        def read(name):
            return io.BytesIO(payload[name])
        with tempfile.TemporaryDirectory() as d:
            def check():
                return reopen(read,d,job,len(raw),expected_hash)
            report=Path(d)/'private.zip'
            if expected:
                with self.assertRaisesRegex(ValueError,'^'+expected+'$'):check()
                self.assertFalse(report.exists())
                self.assertFalse((Path(d)/'transport.json').exists())
            else:
                self.assertEqual(n,len(check()['volumes']))
                self.assertEqual(digest(raw),digest(report.read_bytes()))
                with self.assertRaisesRegex(ValueError,'KEEP_ORIGINAL'):check()
                self.assertEqual(digest(raw),digest(report.read_bytes()))

    def test_one_and_many(self):
        self.run_case(self.small)
        self.run_case(self.large)

    def test_refusals(self):
        cases={'order':'VOLUME_PATH','offset':'VOLUME_ORDER','foreign':'UNRELATED_JOB','volume':'VOLUME_DIGEST',
               'length':'SHORT_VOLUME','extra':'LONG_VOLUME','missing':'SPLIT_PLAN','not_ready':'UNRELATED_JOB',
               'metadata':'JOB_STATE','path':'VOLUME_PATH','ordinal':'VOLUME_ORDER','duplicate':'DUPLICATE_KEY',
               'index':'INDEX_BINDING','seal':'INDEX_BINDING','whole':'SPLIT_IDENTITY'}
        for fault,reason in cases.items():
            with self.subTest(cause=fault):
                self.run_case(self.large,fault,reason)
        self.run_case(self.small,'whole','AGGREGATE')


if __name__ == '__main__':
    unittest.main()
