"""Run the frozen projection suite against the current application's real Python entry points."""
import argparse
import json
import os
from pathlib import Path
import sys
import unittest

parser = argparse.ArgumentParser()
parser.add_argument('app', type=Path)
parser.add_argument('plan', type=Path)
args = parser.parse_args()
sys.path[:0] = [str(args.app / 'tools/r344'), str(args.app / 'tools/r33'), str(args.plan / 'validation')]
import b01_report_cases
import test_b01_report_semantics as suite

report = args.plan / 'audit/report220'
suite.RAW = (report / 'R31_SEMANTIC_RECEIPT.json').read_bytes()
assert suite.sha(suite.RAW) == '8bbba4d03a10026894d9799aa3cbc711ee2d3de449843852310e07614102140f'
suite.RECEIPT = json.loads(suite.RAW)
suite.MANIFEST = json.loads((report / 'source-manifest.json').read_bytes())
suite.METHODS = vars(b01_report_cases)
os.environ.setdefault('STARCORE_FIELD211_PLAN_ROOT',str(args.plan.parent / 'STARCORE_R34_4_REPAIR_20261128_COMPLETE'))
result = unittest.TextTestRunner(verbosity=2).run(unittest.defaultTestLoader.loadTestsFromTestCase(suite.SignedReportProjectionTest))
sys.exit(0 if result.wasSuccessful() else 1)
