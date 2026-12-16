"""Small unit controls. No R19 evidence is written; all fixtures are local."""
from contextlib import closing
from copy import deepcopy
from pathlib import Path
import sqlite3
import sys
import tempfile
import unittest

if __package__ and '.' in __package__:
    from .. import capture24 as c
else:
    sys.path.insert(0,str(Path(__file__).resolve().parents[1]))
    import capture24 as c


class IndependentRoleTest(unittest.TestCase):
    def setUp(self):
        self.work=dict(wave='UNIT',revision22=dict(TEST=dict(measure='units',minimum=1)),
                       revision23=dict(TEST=dict(wave='UNIT',ids=['start','next'],
                       measure='units',field='balance',pinned={'start':2})))
        self.reg={}
        self.producer=[]
        tmp=tempfile.TemporaryDirectory()
        self.addCleanup(tmp.cleanup)
        self.path=Path(tmp.name)/'read back #1.sqlite'
        with closing(sqlite3.connect(self.path)) as db,db:
            db.execute('create table readback(source,card,scenario,result_json,artifact_sha256)')
            for k,amount in [('start',2),('next',8)]:
                inputs=dict(left=amount+1,debit=1)
                owner=dict(delta=amount)
                reader=dict(start=amount+3,stop=3)
                h=c.sha(c.canon([k,inputs]))
                self.reg[k]=dict(input=inputs,artifactSha256=h,producerSha256=c.sha(c.canon(owner)),
                                 consumerSha256=c.sha(c.canon(reader)))
                self.producer.append(c.canon(dict(scenario=k,business=owner,artifactSha256=h)))
                db.execute('insert into readback values(?,?,?,?,?)',
                           ('unit','TEST',k,c.canon(reader),h))

    @staticmethod
    def report(x):
        return dict(balance=x,details=dict(delta=x))

    def trace(self,role):
        return dict(kind=role,protocol='R19_CASE_1',binding=dict(origin='TEST'),
                    capture=[dict(key='older',actual=1)])

    def join(self,role='producer',trace=None,project=None,oracle=None,raw=None):
        if raw is None:
            raw=(c.produce(self.producer) if role=='producer'
                 else c.readback(self.path,'unit','TEST'))
        if project is None:
            project=(lambda k,v:self.report(v['delta'])) if role=='producer' else (
                lambda k,v:self.report(v['start']-v['stop']))
        if oracle is None:
            oracle=lambda k,v:self.report(v['left']-v['debit'])
        return c.extend(self.work,trace or self.trace(role),role,self.reg,raw,project,oracle)

    def test_roles_recompute_different_orders_keep_prior_and_minimum(self):
        before=self.path.read_bytes()
        first=self.join()
        second=self.join('consumer')
        self.assertNotEqual(first['cases23'][0]['scenario'],second['cases23'][0]['scenario'])
        self.assertEqual(first['capture'],second['capture'])
        prior,volume,mismatch,receipt=first['capture']
        self.assertEqual((prior['key'],volume['expected'],volume['actual'],mismatch['actual']),
                         ('older',1,2,0))
        self.assertEqual(len(set(receipt['actual'])),2)
        self.assertEqual(receipt['actual'],receipt['expected'])
        self.assertEqual(self.path.read_bytes(),before)

    def test_mismatch_is_visible_not_overwritten(self):
        r=self.join(project=lambda k,v:self.report(v['delta']+(k=='next')))
        self.assertEqual(r['capture'][-2]['actual'],1)
        self.assertNotEqual(r['capture'][-1]['actual'],r['capture'][-1]['expected'])

    def test_contract_and_role_binding(self):
        for trace in [self.trace('consumer'),self.join(),dict(self.trace('producer'),protocol='other'),
                      dict(self.trace('producer'),capture=self.join()['capture'])]:
            with self.subTest(trace=trace),self.assertRaises(ValueError):
                self.join(trace=trace)

    def test_missing_duplicate_foreign_and_changed_values(self):
        a,b=list(c.produce(self.producer))
        for raw in [[a],[a,b,a],[a,('unknown',*b[1:])],[a,(b[0],b[1],a[2])],
                    [a,(b[0],dict(delta=9),b[2])],list(c.readback(self.path,'unit','TEST'))]:
            with self.subTest(raw=raw),self.assertRaises(ValueError):
                self.join(raw=iter(raw))
        self.reg['next']['artifactSha256']='?'
        with self.assertRaises(ValueError):
            self.join(raw=[a,(b[0],b[1],'?')])

    def test_invalid_values_on_both_paths(self):
        for invalid in [None,True,{},[],float('inf'),float('nan'),' ',dict(x=[])]:
            for side in ('project','oracle'):
                with self.subTest(side=side,value=invalid),self.assertRaises(ValueError):
                    self.join(**{side:lambda k,v:self.report(invalid)})
        with self.assertRaisesRegex(ValueError,'pinned'):
            self.join(project=lambda k,v:self.report(1))

    def test_oracle_and_measurement_cannot_mutate_input_by_alias(self):
        old=deepcopy(self.reg)
        def reference(k,v):
            n=v.pop('left')-v.pop('debit')
            return self.report(n)
        def project(k,v):
            return self.report(v.pop('delta'))
        r=self.join(oracle=reference,project=project)
        self.assertEqual(old,self.reg)
        self.assertEqual(r['cases23'][0]['input'],self.reg['start']['input'])
        r['cases23'][0]['input'].clear()
        self.assertEqual(old,self.reg)

    def test_claims_agree_with_underlying_values(self):
        for card,decision,data in [
                ('A20',1,dict(left=32,right=32)),('A20',1,dict(left=128,right=8)),
                ('A21','CHANGED',dict(unchanged=0,sameWindow=False)),
                ('A21','CHANGED',dict(unchanged=1,sameWindow=0)),('A21','NEW',dict(accepted=1)),
                ('A24','MEASURED',dict(seeds=128,errors=[0]*127)),
                ('A24','MEASURED',dict(seeds=128,errors=[0]*127+[1]))]:
            with self.subTest(card=card,decision=decision),self.assertRaises(ValueError):
                c.check_details(card,True,decision,data)
        c.check_details('A20',True,-1,dict(left=32,right=8))
        c.check_details('A21',False,'CHANGED',dict(unchanged=0,sameWindow=0))
        c.check_details('A24',True,'MEASURED',dict(seeds=128,errors=[0]*128))

    def test_input_cannot_change_contract(self):
        for place,k,v in [('revision22','measure','new'),('revision23','ids',['start','next','next']),
                          ('revision23','wave','other')]:
            old=deepcopy(self.work)
            self.work[place]['TEST'][k]=v
            with self.subTest(key=k),self.assertRaises(ValueError):
                self.join()
            self.work=old
        with self.assertRaises(ValueError):
            c.load(b'{"a":1,"a":2}')


if __name__=='__main__':
    unittest.main()
