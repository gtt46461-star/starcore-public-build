"""Run from a directory containing the original log and events.jsonl."""
from pathlib import Path
import sys

base = Path(__file__).resolve().parent
sys.path.insert(0, str(base if (base / 'check_partition_history24.py').exists() else base.parent))
import check_partition_history24 as reader


def test(folder):
    expected = reader.verify(folder)
    source = reader.entries
    tests = [
        ('log', 'holdoutAccesses', 1),
        ('panels', 'formal', True),
        ('panels', 'independent', True),
        ('panels', 'length', 0x3fffffff),
        ('panels', 'counts', [0]*12),
        ('panels', 'bins', [0]*20),
        ('panels', 'groups', [-1]*4),
        ('panels', 'common', [1]*4),
        ('panels', 'overlap', [1]*5),
        ('panels', 'pair', [0]*13),
        ('panels', 'linear', [0]*13),
        ('panels', 'part', 'FUTURE'),
        ('panels', 'hash', 'bad'),
        ('replayed', 'hits', -1),
        ('replayed', 'proof', '0'),
        ('replayed', 'tape', '---'),
        ('replayed', 'hash', 'bad'),
        ('panels', 'drop', None),
        ('replayed', 'twice', None),
    ]
    for filename, field, value in tests:
        def changed(f):
            it = source(f)
            if Path(f).name == filename:
                obj = next(it)
                if field == 'twice':
                    yield obj
                    yield obj
                elif field != 'drop':
                    obj[field] = value
                    yield obj
            yield from it
        try:
            reader.entries = changed
            reader.verify(folder)
        except ValueError as ex:
            if str(ex) not in ('HOLDOUT', 'FIELDS', 'COUNTS', 'TRAIN', 'RECEIPTS',
                               'BINS', 'GROUPS', 'WIDTH', 'SCOPE', 'SELECT', 'IMPACT', 'REPEAT', 'REPLAY', 'MISSING_PANEL'):
                raise
        else:
            raise AssertionError((filename, field))
        finally:
            reader.entries = source
    assert expected == reader.verify(folder)
    print('PASS PartitionReplayR24', len(tests), 'mutations', expected['traces'], 'exposed traces')


if __name__ == '__main__':
    test(Path(sys.argv[1]))
