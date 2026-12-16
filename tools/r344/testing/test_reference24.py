"""Analytic, offline controls for descriptor replay. No strategy or future results."""
from copy import deepcopy
import hashlib
import json
import math
from pathlib import Path
import sys
import unittest

if __package__ and '.' in __package__:
    from .. import check_words24 as audit
else:
    sys.path.insert(0, str(Path(__file__).resolve().parents[1]))
    import check_words24 as audit


def freeze(r):
    fields = ['descriptorChallenge', r['fitRows'], r['compared'], r['winner'], r['candidate']]
    r['frozen'] = hashlib.sha256(json.dumps(fields, separators=(',', ':')).encode()).hexdigest()


class DescriptorCase(unittest.TestCase):
    def setUp(self):
        self.rows = [tuple(range(10)) for _ in range(11)]
        for i in range(20):
            last = self.rows[-1]
            self.rows.append(last[1:]+last[:1])
        self.test = audit.ReferenceReplay(self.rows, list(range(31)), list(range(1, 31)))
        # One hot indicator. The gap between standardized on and off is
        # 10/3. The first 20 labels contain exactly ten repeats.
        self.best = .5
        base = math.log(math.exp(5/3)+9)
        self.expected = base*20-10*5/3
        self.loss = base*5
        self.expr = '(zscore (cross 1 1))'
        self.candidate = '(add (zscore (trans1)) (zscore (cross 1 1)))'
        self.r = dict(compared=[[self.expr, self.expected, self.best]], fitRows=20, winner=0,
                      candidate=self.candidate)
        freeze(self.r)
        step = dict(inputs=2, relationWidth=1, controlWidth=0, best=self.candidate, chosen=self.candidate)
        self.f = dict(atoms=['(cross 1 1)', '(trans1)'], target=1, maxInputs=2, search=[step],
                      descriptorChallenge=self.r, result='NO_COMPRESSION_GAIN')

    def test_grid_and_replacement_after_refreezing(self):
        self.assertEqual(1, self.test.check(self.f, 0))
        for field, value in enumerate(('(zscore (cross 1 2))', self.expected+.01, 1.)):
            f = deepcopy(self.f)
            r = f['descriptorChallenge']
            r['compared'][0][field] = value
            freeze(r)
            with self.assertRaises(ValueError):
                self.test.check(f, 0)
        self.r['candidate'] = self.expr
        freeze(self.r)
        with self.assertRaises(ValueError):
            self.test.check(self.f, 0)

    def test_two_held_segments_are_recomputed(self):
        delta = self.loss-5*math.log(10)
        margin = (math.exp(5/3)+2)/(math.exp(5/3)+9)-.3
        self.f.update(vetoFullRows=10, expression=self.candidate, vetoGainNats=[0., -2.],
                      result='CHRONOLOGICAL_REVERSAL')
        self.r.update(arm=dict(removed='DESCRIPTOR_REFERENCE', remaining=self.expr, margin=margin,
                               fitTemperature=self.best),
                      controlLossNats=[self.loss]*2, incrementNats=[delta, delta-2], bothImproved=False)
        self.assertEqual(1, self.test.check(self.f, 0))
        for field, value in [('bothImproved', True), ('incrementNats', [delta, delta]),
                             ('controlLossNats', [self.loss+.01, self.loss])]:
            other = deepcopy(self.f)
            other['descriptorChallenge'][field] = value
            with self.assertRaises(ValueError):
                self.test.check(other, 0)
        self.rows[27] = self.rows[26]
        with self.assertRaisesRegex(ValueError, 'DESC_HELD_LOSS'):
            self.test.check(self.f, 0)

    def test_grammar_and_wrong_archive_axis(self):
        for term in ('(slot_match 1)', '(gap 11)', '(cross 2 0)', '(c NaN)', '(foo)', '(gap 1) (gap 2)'):
            with self.assertRaises(ValueError):
                audit.descriptor_tree(term)
        with self.assertRaisesRegex(ValueError, 'DESC_FIT'):
            self.test.check(self.f, 1)


if __name__ == '__main__':
    unittest.main()
