"""Compare the V20 pristine pass with the original ordered additive program on SQLite."""
from pathlib import Path
import argparse
import hashlib
import json
import sqlite3
import tempfile
from check_cold_schema24 import declarations, replay

SNAPSHOT = Path(__file__).parent / 'testing/coverage/v20-original-layout-r24.json'


def require(ok, label):
    if not ok:
        raise ValueError(label)


def verify_fixture(snapshot):
    raw = SNAPSHOT.read_bytes()
    require(hashlib.sha256(raw).hexdigest() == '4ed9ed584750cf0d9e8e46d33a8ad7a341bbf1e495086c4eb655cac3553ba9f8', 'ORIGINAL_FIXTURE_DIGEST')
    require(len(snapshot['columns']) == 155 and len(snapshot['tables']) == 16, 'ORIGINAL_SHAPE')
    require(len(set(snapshot['tables'])) == 16 and
            len(set(x.split()[0] for x in snapshot['columns'])) == 155, 'ORIGINAL_UNIQUE')


def tail(s):
    return ([('G', t, s['generic']) for t in s['tables']] +
            [('V', t, c) for t in s['tables'] for c in s['columns']])


def calls(steps):
    return ['\t'.join(('C', t, x, x) if k == 'G' else ('A', t, x)) for k, t, x in steps]


def checked(merged, expected):
    original = tail(expected)
    n = len(original)
    steps = [tuple(line.split('\t')) for line in merged[-n:]]
    require([x for x in steps if x[0] == 'V'] == original[16:], 'V20_DECLARATION_DRIFT')
    require([(tag, table) for tag, table, text in steps[:16]] ==
            [('G', t) for t in expected['tables']], 'V20_BASE_ORDER')
    require(len(set(x[2] for x in steps[:16])) == 1, 'GENERIC_DIVERGENCE')
    return merged[:-n], steps


def compare(before, after, scope):
    a, x, first = replay(before, True)
    b, y, next_run = replay(after, True)
    require(x == y, scope + '_PRAGMA_COLUMNS')
    require(a == b, scope + '_SQL_AND_INDEXES')
    return dict(original=first, revised=next_run, tables=len(x), entries=len(a),
                columns=sum(map(len, x.values())),
                schemaSha256=hashlib.sha256(json.dumps([a, x], sort_keys=True).encode()).hexdigest())


def run(classpath):
    s = json.loads(SNAPSHOT.read_bytes())
    verify_fixture(s)
    helper = Path('app/src/main/java/com/ethk3/novaonepro/DbHelper.java').read_text()
    with tempfile.TemporaryDirectory() as tmp:
        prior = declarations(helper, classpath, Path(tmp))
        current = declarations(helper, classpath, Path(tmp), runtime_v20=True)
    base, steps = checked(current, s)
    baseline = calls(tail(s))
    migrated = calls(steps)
    result = compare(prior + baseline, base + migrated, 'PRISTINE')
    require(result['original']['alters'] > 2000 and result['revised']['alters'] == 0, 'COLD_REPLAY')
    # Nonempty historical layouts must keep earlier definitions including a conflicting
    # default and the non-generic primary key. Rerunning the entire unit is idempotent.
    partial = []
    for i, table in enumerate(s['tables']):
        schema = 'legacy_key TEXT PRIMARY KEY, position INTEGER DEFAULT 93, target_issue TEXT'
        partial.extend(['\t'.join(('C', table, schema, schema)),
                        "S\t-\tINSERT INTO " + table + "(legacy_key) VALUES('retained-" + str(i) + "')"])
    partial_result = compare(partial + baseline, partial + migrated + migrated, 'HISTORICAL')
    require(partial_result['original']['alters'] == partial_result['revised']['alters'] > 0, 'KEEP_MIGRATION')
    for program in (baseline, migrated):
        for i, table in enumerate(s['tables']):
            db = sqlite3.connect(':memory:')
            try:
                for j, line in enumerate(partial[2*i:2*i+2]):
                    _, _, text, *_ = line.split('\t')
                    db.execute(('CREATE TABLE '+table+' ('+text+')') if not j else text)
                found = {x[1] for x in db.execute('PRAGMA table_info('+table+')')}
                for line in program:
                    tag, owner, text, *_ = line.split('\t')
                    if table != owner:
                        continue
                    if tag == 'C':
                        db.execute('CREATE TABLE IF NOT EXISTS '+owner+' ('+text+')')
                    elif text.split()[0] not in found:
                        db.execute('ALTER TABLE '+owner+' ADD COLUMN '+text)
                        found.add(text.split()[0])
                require(db.execute('SELECT legacy_key,position FROM '+table).fetchall() ==
                        [('retained-'+str(i), 93)], 'ORIGINAL_ROW_OR_DEFAULT')
                require(db.execute('PRAGMA integrity_check').fetchall() == [('ok',)], 'SQLITE_INTEGRITY')
            finally:
                db.close()
    rejected = []
    for key, damaged in [
        ('missing', current[:-1]),
        ('reordered', current[:-2] + current[-2:][::-1]),
        ('changed-default', current[:-1] + [current[-1]+' DEFAULT 1']),
        ('same-length-substitution', current[:-1] + [current[-2]]),
    ]:
        try:
            checked(damaged, s)
        except ValueError:
            rejected.append(key)
        else:
            raise AssertionError('UNDETECTED_'+key)
    return dict(scope='HOST_SQLITE_V20_NEW_AND_NONEMPTY', sqlite=sqlite3.sqlite_version,
                historical=partial_result, pristine=result, rejected=rejected,
                sourceBefore=s['originalSource'], oldRowsRetained=16, releaseAccepted=False)


if __name__ == '__main__':
    p = argparse.ArgumentParser()
    p.add_argument('classes')
    print(json.dumps(run(p.parse_args().classes), sort_keys=True))
