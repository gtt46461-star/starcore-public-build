"""Offline checks for the scheduled B04 provider. No device or network required."""
from datetime import datetime, timedelta, timezone
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "r344"))
from b04_realtime_cases import running_slot_r35, running_rows_r35, provider_slot_r35, provider_window_r35, history_seed_r35, synchronized_slot_r35


class ProviderCalendar35(unittest.TestCase):
    def test_first_history_is_complete_and_issued_across_midnight(self):
        base = 1440 * 2200 + 4
        opened = 1577836803000 + base * 60000
        for stamp in (opened - 120000, opened - 60001):
            batch = history_seed_r35(base, opened, stamp)
            self.assertEqual(240, len(batch))
            self.assertEqual(240, len({r["betNo"] for r in batch}))
            for i, item in enumerate(batch):
                due = opened - (241 - i) * 60000
                self.assertLessEqual(due, stamp)
                self.assertEqual(due, item["openTime"])
                m = datetime.fromtimestamp(due / 1000, timezone.utc) - timedelta(minutes=1)
                self.assertEqual(m.strftime("%Y%m%d") + f"{m.hour*60+m.minute+1:04}", item["betNo"])
                self.assertEqual(list(range(1,11)), sorted(map(int, item["openNumber"].split(","))))
        for now in (opened - 120001, opened - 60000, opened, opened + 1):
            with self.assertRaises(ValueError):
                history_seed_r35(base, opened, now)
        with self.assertRaises(ValueError):
            history_seed_r35(base + 1, opened, opened - 120000)

    def test_all_start_offsets_seed_only_observed_draws(self):
        first = 1577836863000
        for elapsed in range(60000):
            now = 1798416000000 + elapsed
            # The old B04 fixture dates an ordinal using its launch wall.
            old = (now-1577836800000)//60000+1
            self.assertGreater(abs(first+(old-1)*60000-now), 999)
            self.assertFalse(provider_window_r35(old, now, now))
            base = (now+60000-first)//60000+2
            opened = first+(base-1)*60000
            self.assertTrue(provider_window_r35(base, opened, now))
            self.assertLessEqual(opened-120000, now)
            self.assertEqual(-2, provider_slot_r35(opened, now))

    def test_no_early_delivery_when_the_host_crosses_a_minute_before_the_device(self):
        opened=1798462743000
        for offset in (-1,0,1,2,4):
            due=opened+offset*60000
            previous=2 if offset==4 else offset-1
            for early in (1,125,134,999,3999):
                self.assertEqual(previous,synchronized_slot_r35(opened,due+20,due-early,previous))
                self.assertEqual(previous,synchronized_slot_r35(opened,due-early,due+20,previous))
            self.assertEqual(offset,synchronized_slot_r35(opened,due,due,previous))
            with self.assertRaisesRegex(ValueError,"CLOCK_REGRESSION"):
                synchronized_slot_r35(opened,due+100,due-134,offset)

    def test_only_issued_rows_and_no_fabricated_missing_slot(self):
        opened = 1798416003000
        for delta, expected in ((-120000,-2),(-60001,-2),(-60000,-1),(-1,-1),(0,0),
                                (59999,0),(60000,1),(119999,1),(120000,2),(180000,2),
                                (239999,2),(240000,4),(310000,4)):
            self.assertEqual(expected, provider_slot_r35(opened, opened+delta))
            self.assertLessEqual(expected*60000, delta)
        with self.assertRaisesRegex(ValueError, "PROVIDER_BEFORE_SEED"):
            provider_slot_r35(opened, opened-120001)

    def test_midnight_leap_day_and_forged_windows(self):
        epoch = datetime(2020,1,1,tzinfo=timezone.utc)
        for day in (datetime(2024,2,29,tzinfo=timezone.utc), datetime(2026,12,31,tzinfo=timezone.utc)):
            for serial in (1,1439,1440,1441):
                ordinal = (day-epoch).days*1440 + serial
                opened = int((day+timedelta(minutes=serial, seconds=3)).timestamp()*1000)
                self.assertTrue(provider_window_r35(ordinal, opened, opened-60000))
                for delta in (-60000,-1,1,60000):
                    self.assertFalse(provider_window_r35(ordinal, opened+delta, opened-60000))
                self.assertFalse(provider_window_r35(ordinal-1, opened, opened-1))
                self.assertFalse(provider_window_r35(ordinal, opened, opened))
                self.assertFalse(provider_window_r35(ordinal, opened, opened-120001))


    def test_sustained_calendar_never_uses_the_early_or_regressed_clock(self):
        base = 1577836803000 + 3405678 * 60000
        for i in range(-1, 435):
            edge = base + i * 60000
            for host, mobile in ((edge-1, edge+10), (edge+10, edge-1)):
                self.assertEqual(i-1, running_slot_r35(base, host, mobile, i-1))
            self.assertEqual(i, running_slot_r35(base, edge, edge, i-1))
            with self.assertRaises(ValueError):
                running_slot_r35(base, edge, edge-1, i)
        self.assertEqual(2, provider_slot_r35(base, base+180000))
        self.assertEqual(4, provider_slot_r35(base, base+3600000))

    def test_sustained_limit_and_daily_backfill_never_cross_first_or_visible(self):
        day = 1440 * 2200
        stamp = datetime(2020,1,1,tzinfo=timezone.utc) + timedelta(days=2200)
        request = b'GET /data?code=Binance1-PK10&limit=5 HTTP/1.1'
        rows = running_rows_r35(day-300, day+2, request)
        self.assertEqual(5,len(rows))
        self.assertEqual(['1438','1439','1440','0001','0002'],[r['betNo'][-4:] for r in rows])
        def date(d):
            wire=stamp+timedelta(days=d)
            return running_rows_r35(day-300, day+2, b'GET /data?date='+wire.strftime('%Y-%m-%d').encode()+b'&code=x HTTP/1.1')
        self.assertEqual(rows[-2:],date(0))
        self.assertEqual(301,len(date(-1)))
        self.assertEqual([],date(1))
        self.assertEqual([],date(-2))
        self.assertEqual(rows[-2:],running_rows_r35(day+1,day+2,request))
        base=day+4
        opened=1577836803000+base*60000
        self.assertEqual(history_seed_r35(base, opened, opened-95000)[-5:],rows)
        for q in (b'limit=0',b'limit=101',b'limit=5&limit=7',b'unknown=7',b'date=2026-09-31',
                  b'date=2026-10-25&limit=5'):
            with self.assertRaises(ValueError):
                running_rows_r35(day,day+1,b'GET /data?'+q+b' HTTP/1.1')


if __name__ == "__main__":
    unittest.main()
