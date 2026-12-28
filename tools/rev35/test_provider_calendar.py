"""Offline checks for the scheduled B04 provider. No device or network required."""
from datetime import datetime, timedelta, timezone
from pathlib import Path
import sys
import unittest

sys.path.insert(0, str(Path(__file__).resolve().parents[1] / "r344"))
from b04_realtime_cases import provider_slot_r35, provider_window_r35


class ProviderCalendar35(unittest.TestCase):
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


if __name__ == "__main__":
    unittest.main()
