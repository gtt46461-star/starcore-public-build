"""Negative controls for parent replay, determinant, feedback and slots."""
from pathlib import Path
import sys


base = Path(__file__).resolve().parent
sys.path.insert(0, str(base if (base / 'check_design_history24.py').exists() else base.parent))
import check_design_history24 as reader


def test(folder):
    expected = reader.verify(folder)
    source = reader.entries
    tests = [
        ('pairs', 'formal', True, 'SCOPE'),
        ('pairs', 'independent', True, 'SCOPE'),
        ('pairs', 'drop', None, 'MISSING'),
        ('pairs', 'twice', None, 'DUPLICATE'),
        ('pairs', 'left', 'wrong', 'BIND'),
        ('pairs', 'right', 'wrong', 'BIND'),
        ('pairs', 'first', [1]*8, 'REPLAY'),
        ('pairs', 'second', [0]*8, 'REPLAY'),
        ('log', 'holdoutAccesses', 1, 'HOLDOUT'),
        ('log', 'births', 127, 'QUOTA'),
        ('log', 'fusionInvocations', -1, 'CALLS'),
        ('log', 'actionSlotsR24', [1, 2], 'SLOTS'),
        ('log', 'setSearchR24.dataset', '', 'TICKET'),
        ('log', 'setSearchR24.formal', True, 'TICKET'),
        ('log', 'setSearchR24.pairedDesignR24.role', 'set_exchange', 'KIND'),
        ('log', 'setSearchR24.pairedDesignR24.firstJoint', -1, 'DETERMINANT'),
        ('log', 'setSearchR24.roleDesignsR24.set_innovation.pairedDesignR24.secondLag', -1, 'DETERMINANT'),
        ('log', 'setSearchR24.disagreements', -1, 'SUPPORT'),
        ('log', 'setSearchR24.seal', '0', 'SEAL'),
        ('log', 'setSearchR24.recent', [], 'FEEDBACK'),
        ('log', 'setFitR24_set_partition.source', 'bad', 'BRIDGE'),
        ('log', 'setFitR24_set_innovation.generation', -1, 'BRIDGE'),
        ('log', 'setFitR24_set_cover.target', 0, 'BRIDGE'),
        ('log', 'setFitR24_set_exchange.left', '', 'BRIDGE'),
    ]
    for filename, field, value, reason in tests:
        def changed(f):
            done = False
            for row in source(f):
                if not done and Path(f).name == filename:
                    if field in ('drop', 'twice'):
                        done = True
                        if field == 'drop':
                            continue
                        yield row
                    else:
                        fields = field.split('.')
                        obj = row
                        for name in fields[:-1]:
                            obj = obj.get(name, {})
                        k = fields[-1]
                        if k in obj and obj[k] != value:
                            obj[k] = value
                            done = True
                yield row
        try:
            reader.entries = changed
            reader.verify(folder)
        except ValueError as ex:
            if str(ex) != reason:
                raise
        else:
            raise AssertionError(field)
        finally:
            reader.entries = source
    assert reader.verify(folder) == expected
    print('PASS DesignReplayR24', len(tests), 'mutations', expected['pairs'], 'pairs')


if __name__ == '__main__':
    test(Path(sys.argv[1]))
