#!/usr/bin/env python3
"""Exercise the two sequential patch files on an isolated exact 222 source file."""
import argparse
import ast
from collections import Counter
import copy
import hashlib
import io
import json
import os
from pathlib import Path
import re
import subprocess
import tempfile
import unittest
from unittest.mock import patch
import zipfile


def sha(data):
    return hashlib.sha256(data).hexdigest()


def require(condition, message):
    if not condition:
        raise ValueError(message)


def setup_candidate(rev3, overlay, temp):
    target = temp / 'tools/r344/b01_report_cases.py'
    target.parent.mkdir(parents=True)
    source = (rev3 / 'audit/source222/tools/r344/b01_report_cases.py').read_bytes()
    require(sha(source) == 'bd384e7314042a25efff4a123176ed4dac8c70be5c61a3ce5b7f2e5291582daf', '222_SOURCE')
    target.write_bytes(source)
    subprocess.run(['git', 'init', '-q', str(temp)], check=True)
    for change, expected in (
        (rev3 / 'candidates/B01_CHECK_IDENTITIES.patch',
         '1a89d055f360f1deb18fa88e5b844ecbd547247ea4d50289126cffb910aff2c4'),
        (overlay, '8625b3beb7075c0b56e99a6afc003496fc4a586bda9b2815622164ff099e919e'),
    ):
        argv = ['git', '-C', str(temp), 'apply']
        subprocess.run(argv + ['--check', str(change)], check=True)
        subprocess.run(argv + [str(change)], check=True)
        require(sha(target.read_bytes()) == expected, 'CANDIDATE_POSTIMAGE')
    # Load only these complete, unmodified functions; the Android tools are never invoked on host.
    wanted = {'read_semantics', 'verify_semantics', 'verify_check_rows', 'unique_object'}
    funcs = [node for node in ast.parse(target.read_text()).body
             if isinstance(node, ast.FunctionDef) and node.name in wanted]
    require({node.name for node in funcs} == wanted, 'CANDIDATE_METHODS')
    namespace = dict(require=require, json=json, hashlib=hashlib, Counter=Counter, os=os, Path=Path, re=re)
    exec(compile(ast.Module(body=funcs, type_ignores=[]), str(target), 'exec'), namespace)
    return namespace


def regenerate_fixtures(receipt):
    assessment = receipt['checkAssessmentR342']
    for col, summary in (('execution_state', 'execution'), ('domain_outcome', 'evidenceConclusion')):
        assessment[summary] = dict(Counter(r[col] for r in receipt['checks'].values()))


class SignedReportProjectionTest(unittest.TestCase):
    def setUp(self):
        self.receipt = copy.deepcopy(RECEIPT)

    def read(self, raw=None):
        archive = io.BytesIO()
        with zipfile.ZipFile(archive, 'w') as z:
            z.writestr('R31_SEMANTIC_RECEIPT.json', raw if raw is not None else json.dumps(self.receipt))
        with zipfile.ZipFile(archive) as z:
            # Index completeness covers requested files, independent of 018 / business.
            return METHODS['read_semantics'](z, MANIFEST, {'evidenceComplete': True})

    def check(self, facts, *, normal=False):
        # The 220 producer predates the 222 pin labels. Supply the 222 missing-clock
        # fixture explicitly for checks exercising full signed-candidate validation.
        facts = dict(facts, pin=None, pinState='UNKNOWN_CLOCK_FIXTURE')
        return METHODS['verify_semantics'](facts, self.receipt['sourceCommit'],
                                            self.receipt['snapshotSha256'], raw=False, normal_export=normal)

    def successful_018(self, outcome='OBSERVED', health='OBSERVED'):
        self.receipt['checks']['RSEC-018'].update(execution_state='EXECUTED', domain_outcome=outcome,
                                                   health=health, completes_contract=True)
        regenerate_fixtures(self.receipt)

    def test_real_220_preserves_95_and_read_error(self):
        result = self.read(RAW)
        self.assertEqual(result['receiptSha256'], sha(RAW))
        self.assertEqual(result['assessment']['execution'], {'EXECUTED': 95, 'READ_ERROR': 1})
        self.assertEqual(result['checkRows']['RSEC-018']['execution_state'], 'READ_ERROR')

    def test_normal_018_timeout_rejected_even_when_totals_are_correct(self):
        with self.assertRaisesRegex(ValueError, 'B01_NORMAL_EXPORT_CHECK_READ_FAILED:RSEC-018'):
            self.check(self.read(), normal=True)

    def test_normal_018_success_leaves_unproven_business_intact(self):
        self.successful_018()
        result = self.read()
        self.assertEqual(result['observedChecks']['RSEC-009']['health'], 'NOT_PROVEN')
        self.check(result, normal=True)

    def test_negative_dependency_or_slice_cancellation_retains_typed_outcomes(self):
        for state, outcome in [('READ_ERROR', 'SOURCE_UNAVAILABLE'), ('CANCELLED', 'CANCELLED')]:
            with self.subTest(state=state):
                self.receipt['checks']['RSEC-018'].update(execution_state=state, domain_outcome=outcome,
                                                           health='UNKNOWN', completes_contract=False)
                regenerate_fixtures(self.receipt)
                result = self.read()
                self.check(result)
                with self.assertRaisesRegex(ValueError, 'B01_NORMAL_EXPORT_CHECK_READ_FAILED:RSEC-018'):
                    self.check(result, normal=True)

    def test_unreadable_source_disguised_as_executed_fails_normal_only(self):
        for outcome in ('SOURCE_UNAVAILABLE', 'READ_ERROR', 'SCHEMA_PENDING'):
            with self.subTest(outcome=outcome):
                self.successful_018(outcome, 'UNKNOWN')
                result = self.read()
                self.check(result)
                with self.assertRaisesRegex(ValueError, 'B01_NORMAL_EXPORT_CHECK_READ_FAILED:RSEC-018'):
                    self.check(result, normal=True)

    def test_normal_009_and_010_regressions_rejected(self):
        for key in ('RSEC-009', 'RSEC-010'):
            with self.subTest(key=key):
                self.receipt = copy.deepcopy(RECEIPT)
                self.successful_018()
                self.receipt['checks'][key].update(execution_state='READ_ERROR', domain_outcome='READ_ERROR',
                                                    health='UNKNOWN', completes_contract=False)
                regenerate_fixtures(self.receipt)
                with self.assertRaisesRegex(ValueError, 'B01_NORMAL_EXPORT_CHECK_READ_FAILED:' + key):
                    self.check(self.read(), normal=True)

    def test_raw_duplicate_check_id_rejected(self):
        raw = RAW.replace(b'"RSEC-018":{', b'"RSEC-018":{},"RSEC-018":{', 1)
        self.assertNotEqual(raw, RAW)
        with self.assertRaisesRegex(ValueError, 'B01_DUPLICATE_SEMANTIC_KEY:RSEC-018'):
            self.read(raw)

    def test_same_size_id_substitution_rejected(self):
        self.receipt['checks']['RSEC-999'] = self.receipt['checks'].pop('RSEC-301')
        with self.assertRaisesRegex(ValueError, 'B01_REPORT_CHECK_IDENTITIES'):
            self.read()

    def test_manipulated_state_summary_still_totaling_96_rejected(self):
        self.receipt['checkAssessmentR342']['execution'] = {'EXECUTED': 96}
        with self.assertRaisesRegex(ValueError, 'B01_REPORT_ROW_SUMMARY_MISMATCH:execution'):
            self.read()

    def test_manipulated_outcome_summary_still_totaling_96_rejected(self):
        counts = self.receipt['checkAssessmentR342']['evidenceConclusion']
        counts['OBSERVED'] += 1
        counts['FAIL'] -= 1
        with self.assertRaisesRegex(ValueError, 'B01_REPORT_ROW_SUMMARY_MISMATCH:evidenceConclusion'):
            self.read()

    def test_boolean_counter_equal_to_one_rejected(self):
        self.receipt['checkAssessmentR342']['execution']['READ_ERROR'] = True
        with self.assertRaisesRegex(ValueError, 'B01_REPORT_ROW_SUMMARY_MISMATCH:execution'):
            self.read()

    def test_cancelled_claiming_complete_rejected(self):
        self.receipt['checks']['RSEC-018'].update(execution_state='CANCELLED', completes_contract=True)
        regenerate_fixtures(self.receipt)
        with self.assertRaisesRegex(ValueError, 'B01_INVALID_CHECK_ROW'):
            self.read()

    def test_retained_three_samples_cannot_contradict_full_rows(self):
        facts = self.read()
        facts['observedChecks'] = dict(facts['observedChecks'], **{'RSEC-018': dict(facts['checkRows']['RSEC-009'])})
        with self.assertRaisesRegex(ValueError, 'B01_SEMANTIC_CHECK_REFERENCES'):
            self.check(facts)

    def test_changed_saved_row_outside_sample_rejected_at_revalidation(self):
        facts = self.read()
        facts['checkRows']['RSEC-301']['domain_outcome'] = 'ALTERED'
        with self.assertRaisesRegex(ValueError, 'B01_REPORT_ROW_SUMMARY_MISMATCH:evidenceConclusion'):
            self.check(facts)

    def test_unsealed_registry_rejected(self):
        with tempfile.TemporaryDirectory() as temp:
            base = Path(temp)
            (base / 'coverage').mkdir()
            (base / 'coverage/CHECK_RESPONSIBILITY.json').write_bytes(b'[]')
            with patch.dict(os.environ, {'STARCORE_FIELD211_PLAN_ROOT': str(base)}):
                with self.assertRaisesRegex(ValueError, 'B01_FROZEN_CHECK_REGISTRY_CHANGED'):
                    self.read()


if __name__ == '__main__':
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument('--plan', type=Path, default=Path(__file__).resolve().parents[1], help='Current plan directory containing the frozen 222 input and both patches.')
    parser.add_argument('--patch', type=Path, default=Path(__file__).resolve().parents[1] / 'candidates/B01_REPORT_SEMANTICS.patch')
    args = parser.parse_args()
    rev3 = args.plan.resolve()
    rev2 = rev3.parent / 'STARCORE_R34_4_REPAIR_20261128_COMPLETE'
    RAW = (rev3 / 'audit/report220/R31_SEMANTIC_RECEIPT.json').read_bytes()
    require(sha(RAW) == '8bbba4d03a10026894d9799aa3cbc711ee2d3de449843852310e07614102140f', '220_RECEIPT')
    RECEIPT = json.loads(RAW)
    MANIFEST = json.loads((rev3 / 'audit/report220/source-manifest.json').read_bytes())
    with tempfile.TemporaryDirectory() as temp, patch.dict(os.environ, {'STARCORE_FIELD211_PLAN_ROOT': str(rev2)}):
        METHODS = setup_candidate(rev3, args.patch.resolve(), Path(temp))
        tests = unittest.defaultTestLoader.loadTestsFromTestCase(SignedReportProjectionTest)
        result = unittest.TextTestRunner(verbosity=2).run(tests)
        raise SystemExit(0 if result.wasSuccessful() else 1)
