"""Exercise the actual asset generator in a disposable checkout. No key or phone data."""
import gzip
import hashlib
import json
import os
from pathlib import Path
import shutil
import subprocess
import sys
from tempfile import TemporaryDirectory
import unittest
import zipfile

ROOT = Path(__file__).resolve().parents[2]


class ConstructionInputs(unittest.TestCase):
    def setUp(self):
        self.d = TemporaryDirectory()
        self.addCleanup(self.d.cleanup)
        self.root = Path(self.d.name)
        self.data = self.root / 'construction/r997'
        self.out = self.root / 'app/build/generated/assets/r997/diagnostics'
        for p in ['construction/r997/REQUIREMENTS_LEDGER.csv.gz', 'construction/r997/CARD_LEDGER.csv.gz',
                  'construction/r997/SUBITEMS.csv', 'scripts/r997_construction_assets.py',
                  'release/release_manifest.json', 'release/repair_wave.txt']:
            (self.root / p).parent.mkdir(parents=True, exist_ok=True)
            shutil.copyfile(ROOT / p, self.root / p)
        self.git('init', '-q')
        self.git('add', '.')
        self.git('-c', 'user.name=Fixture', '-c', 'user.email=test@example.invalid',
                 'commit', '-qm', 'isolated test inputs')

    def git(self, *args):
        return subprocess.check_output(['git', *args], cwd=self.root, text=True).strip()

    def generate(self):
        env = os.environ.copy()
        env.pop('STARCORE_SOURCE_RECEIPT', None)
        return subprocess.run([sys.executable, '-B', 'scripts/r997_construction_assets.py'],
                              cwd=self.root, env=env, capture_output=True, text=True)

    def test_conflicting_ignored_file_cannot_change_claims(self):
        value = gzip.decompress((self.data / 'REQUIREMENTS_LEDGER.csv.gz').read_bytes())
        alter = value.replace('未检查'.encode(), '已验证'.encode(), 1)
        self.assertNotEqual(alter, value)
        (self.data / 'REQUIREMENTS_LEDGER.csv').write_bytes(alter)
        result = self.generate()
        print('r997-source-conflict', result.returncode, result.stderr.strip(), result.stdout.strip())
        self.assertNotEqual(result.returncode, 0)
        self.assertIn('R997_CONFLICTING_LEDGER_INPUT', result.stderr)
        self.assertFalse((self.out / 'construction-current-IDENTITY.json').exists())

    def test_preserve_original_and_reopen_twice(self):
        prior = None
        for attempt in range(2):
            status = self.generate()
            self.assertEqual(0, status.returncode, status.stderr)
            archive = self.root / ('fixture%d.zip' % attempt)
            with zipfile.ZipFile(archive, 'w', zipfile.ZIP_DEFLATED) as writer:
                for path in sorted(self.out.iterdir()):
                    writer.write(path, path.name)
            with zipfile.ZipFile(archive) as reader:
                self.assertIsNone(reader.testzip())
                self.assertEqual(len(set(reader.namelist())), len(reader.namelist()))
                proof = json.loads(reader.read('construction-current-IDENTITY.json'))
                self.assertEqual(proof['sourceCommit'], self.git('rev-parse', 'HEAD'))
                self.assertEqual(proof['sourceTree'], self.git('rev-parse', 'HEAD^{tree}'))
                for name, key in [('REQUIREMENTS_1832.csv', 'requirementLedgerSha256'),
                                  ('CARDS_299.csv', 'cardLedgerSha256'), ('SUBITEMS.csv', 'subitemsSha256')]:
                    value = reader.read('construction-current-' + name)
                    self.assertTrue(value)
                    self.assertEqual(hashlib.sha256(value).hexdigest(), proof[key])
                build = json.loads(reader.read('construction-rev35.json'))
                self.assertEqual(proof['sourceTree'],build['sourceTree'])
                for name, digest in build['historicalAssets'].items():
                    self.assertEqual(hashlib.sha256(reader.read(name)).hexdigest(), digest)
                if prior:
                    self.assertEqual(prior, proof)
                prior = proof
                print('asset-archive', attempt, proof['requirementLedgerSha256'], proof['states'])
