"""Run from a directory containing the original log and events.jsonl."""
from pathlib import Path
import sys

base = Path(__file__).resolve().parent
sys.path.insert(0, str(base if (base / 'check_innovation_history24.py').exists() else base.parent))
import check_innovation_history24 as reader


def test(folder):
    expected = reader.verify(folder)
    source = reader.entries
    tests = [
        ('log', 'holdoutAccesses', 1),
        ('panels', 'formal', True),
        ('panels', 'independent', True),
        ('panels', 'settled', 0x3fffffff),
        ('panels', 'counts', [0]*8),
        ('panels', 'ages', [1]*5),
        ('panels', 'tree', [1]*9),
        ('panels', 'edits', [1]+[0]*8),
        ('panels', 'edits', [-1]*9),
        ('panels', 'maxDepth', 13),
        ('panels', 'paired', [0]*13),
        ('panels', 'saved', 0x3fffffff),
        ('panels', 'reversals', 0x3fffffff),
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
                               'DECISIONS', 'ROUTING', 'TREE_LOG', 'TREE_SCOPE', 'TREE', 'IMPACT', 'REPEAT', 'REPLAY', 'MISSING_PANEL'):
                raise
        else:
            raise AssertionError((filename, field))
        finally:
            reader.entries = source
    assert expected == reader.verify(folder)
    print('PASS InnovationReplayR24', len(tests), 'mutations', expected['traces'], 'exposed traces')


if __name__ == '__main__':
    test(Path(sys.argv[1]))
