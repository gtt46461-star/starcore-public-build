"""Mutate a private copy of the original trace routes, never the underlying ledger."""
import csv
import io
import os
from pathlib import Path
import unittest
from tools.rev35 import trace


@unittest.skipUnless('REV35_ROUTE' in os.environ,'original 414 route.csv required')
class RouteChecks(unittest.TestCase):
    def setUp(self):
        self.raw=Path(os.environ['REV35_ROUTE']).read_bytes()
        self.rows=trace.decode_rows(self.raw)

    def encode(self):
        out=io.StringIO()
        writer=csv.DictWriter(out,self.rows[0].keys())
        writer.writeheader()
        writer.writerows(self.rows)
        return out.getvalue().encode()

    def test_two_way(self):
        rows,files=trace.check_routes(self.raw)
        self.assertEqual((5202,299),(len(rows),len(files)))
        self.assertEqual(29,len(list(trace.changes(trace.BASE+'^',trace.BASE))))

    def test_duplicate_cross_batch(self):
        self.rows[1].update(self.rows[0])
        self.rows[1]['primary']='F07'
        with self.assertRaisesRegex(ValueError,'duplicate'):
            trace.check_routes(self.encode())

    def test_one_way(self):
        row=next(r for r in self.rows if r['kind']=='FILE' and r['bindings'])
        row['bindings']=''
        with self.assertRaisesRegex(ValueError,'orphan'):
            trace.check_routes(self.encode())
