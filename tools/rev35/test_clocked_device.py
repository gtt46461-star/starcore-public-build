"""Calendar rollover and rejection cases for the isolated 1-minute HOME runner."""
import copy
import unittest
from clocked_device import checked_window
from datetime import datetime, timezone


class ClockedDevice(unittest.TestCase):
    def setUp(self):
        self.base = int(datetime(2026,12,29,0,0,3,tzinfo=timezone.utc).timestamp()*1000)
        self.result = dict(baseIssueR35='202612281440',baseDueR35=self.base,
                persistedIssues=[dict(issue='202612290001'),dict(issue='202612290002')],
                providerGap=dict(missingIssue='202612290003',receivedIssue='202612290004'))
        self.provider = dict(configured=True,tlsRequests=6,tlsErrors=0,responseIssues={
                '202612281440':1,'202612290001':2,'202612290002':2,'202612290004':1})

    def test_day_rollover_and_repeated_requests(self):
        self.assertEqual(self.base,checked_window(self.result,self.provider))

    def test_shifted_or_repeated_rows(self):
        for change in (dict(baseDueR35=self.base+1), dict(baseIssueR35='202612280000'),
                       dict(baseIssueR35='202612281441'),
                       dict(persistedIssues=self.result['persistedIssues'][1:]*2),
                       dict(providerGap=dict(missingIssue='202612290002',receivedIssue='202612290004'))):
            with self.subTest(change=change),self.assertRaises(ValueError):
                checked_window(dict(self.result,**change),self.provider)

    def test_gap_cannot_be_backfilled_or_lost(self):
        for key in self.provider['responseIssues']:
            p = copy.deepcopy(self.provider)
            p['responseIssues']['202612290003']=p['responseIssues'].pop(key)
            with self.subTest(key=key),self.assertRaises(ValueError):
                checked_window(self.result,p)
        for change in (dict(tlsErrors=1),dict(configured=False),dict(tlsRequests=5)):
            with self.assertRaises(ValueError):
                checked_window(self.result,dict(self.provider,**change))


if __name__ == '__main__':
    unittest.main()
