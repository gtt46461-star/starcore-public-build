"""Bind a release build to the original chain, never to a private verification."""
import hashlib
import json
import os
from pathlib import Path
import re
import subprocess
import sys

PLAN = '932a83f347b49353f8639c205fcf583885ea9213'
SUM = '16f8ee759565eccebbb9d38876e68d09abad339330c7b379dd7cce5a6e39e4d6'
CONTRACT = '0cbc3c40486fe62eaee7b86bbc0de3b50fb0b4f005d70f705471080c69444df6'
ORIGINALS = ('candidate.json', 'changes.json', 'candidate.lock.json', 'receipt.json', 'published.lock.json')


def require(ok, msg):
    if not ok:
        raise ValueError('R24_BINDING_' + msg)


def closed(pairs):
    result = {}
    for key, value in pairs:
        require(key not in result, 'DUPLICATE_FIELD')
        result[key] = value
    return result


def attach(doc, pin, expected):
    require(type(pin) is dict and set(pin) == {
        'planCommit', 'planSha256', 'contractSha256', 'repairWave', 'transportStage', 'parentReceipt'
    }, 'KEYS')
    require(not {'inspectionOnly', 'overlayVerification', 'repairWaveR344'}.intersection(doc)
            and doc.get('source_dirty') is False, 'DOCUMENT')
    w, parent = pin['repairWave'], pin['parentReceipt']
    require(isinstance(w, str) and re.fullmatch('W(0[1-9]|10)', w) and expected.get('W') == w, 'WAVE')
    field = doc['fieldRepair211']
    require(field['repairBatch'] == 'B11' and field['transportStage'] == pin['transportStage'] == 'B12'
            and doc['postDeliveryRepair']['versionCode'] == 577311293, 'ANCESTRY')
    require(field['sourceCommit'] == doc['source_commit'] == expected.get('APP_COMMIT')
            and field['sourceTree'] == doc['source_tree'] == expected.get('APP_TREE')
            and all(re.fullmatch('[0-9a-f]{40}', doc[key]) for key in ('source_commit', 'source_tree')), 'SOURCE')
    code = field['versionCode']
    require(field['applicationId'] == 'com.starcore.research.r13'
            and type(code) is int and 577311414 < code <= 2100000000
            and re.fullmatch(r'R34\.2-B12-\d{4}-\d{2}-\d{2}-' + str(code), field['versionName']), 'VERSION')
    for key, name, value in [('planCommit', 'PLAN_COMMIT', PLAN), ('planSha256', 'PLAN_SUM', SUM),
                             ('contractSha256', 'CONTRACT_SUM', CONTRACT)]:
        require(pin[key] == expected.get(name) == value, name)
    if w == 'W01':
        require(parent is None and expected.get('PARENT_LOCK_SUM', '') == '', 'FIRST')
    else:
        require(type(parent) is str and re.fullmatch('[0-9a-f]{64}', parent)
                and parent == expected.get('PARENT_LOCK_SUM'), 'PARENT')
    return dict(doc, repairWaveR344=pin.copy())


def original(path):
    require(path.is_absolute() and path.resolve() == path and path.is_file()
            and path.stat().st_size > 0, 'MISSING_OR_ALIASED_' + path.parent.name + '_' + path.name)
    return path.read_bytes()


def verify_published(repo, evidence, wave):
    # Use the complete predecessor verifier. It checks APK signatures, the
    # installed bytes in the ZIP, all card joins and the published downloads.
    require(os.environ.get('PLAN_REPO') and os.environ.get('ANDROID_BUILD_TOOLS'), 'REVIEW_INPUTS')
    plan = Path(os.environ['PLAN_REPO']).resolve()
    script = plan/'construction/plans/STARCORE_R34_4_FIELD294_REV24/tools/wave24.py'
    git = ['git', '-C', str(plan)]
    require(subprocess.check_output(git + ['rev-parse', 'HEAD']).decode().strip() == PLAN
            and not subprocess.check_output(git + ['status', '--porcelain'])
            and original(script) == subprocess.check_output(git + ['show', PLAN + ':' + str(script.relative_to(plan))]),
            'PLAN_CHECKOUT')
    command = [sys.executable, '-I', '-B', str(script), 'published', wave,
               '--source', str(repo), '--evidence', str(evidence), '--plan-repo', str(plan),
               '--plan-commit', PLAN, '--build-tools', os.environ['ANDROID_BUILD_TOOLS']]
    if os.environ.get('R24_FIELD_DIR'):
        command += ['--field-dir', os.environ['R24_FIELD_DIR']]
    try:
        return json.loads(subprocess.check_output(command), object_pairs_hook=closed)['results']
    except subprocess.CalledProcessError as error:
        raise ValueError('R24_BINDING_PREDECESSOR_VERIFICATION_' + wave) from error


def check_chain(repo, evidence, pin, code):
    waves = ['W%02d' % i for i in range(1, int(pin['repairWave'][1:]))]
    if not waves:
        return
    # Do this before invoking the original verifier. Its publication mode can
    # freeze a missing final lock, which would be wrong during a build.
    paths = [evidence / wave / name for wave in waves for name in ORIGINALS]
    before = {p: hashlib.sha256(original(p)).hexdigest() for p in paths}
    require(before[evidence / waves[-1] / 'published.lock.json'] == pin['parentReceipt'], 'LOCK')
    verified = verify_published(repo, evidence, waves[-1])
    require(len(verified) == len(waves), 'INCOMPLETE_CHAIN')
    for wave, row in zip(waves, verified):
        require(row['wave'] == wave and row['deliveryState'] == 'PUBLISHED_READBACK'
                and row['result'] == 'RECEIPT_INTEGRITY_AND_JOINS_OK'
                and row['androidApkVerification'] == 'VERIFIED'
                and row['publishedLock'] == before[evidence / wave / 'published.lock.json'], 'READBACK_' + wave)
    previous = json.loads(original(evidence / waves[-1] / 'receipt.json'), object_pairs_hook=closed)['identity']
    require(type(previous['version']) is int and previous['version'] < code, 'PREDECESSOR_VERSION')
    require(all(hashlib.sha256(original(p)).hexdigest() == before[p] for p in paths), 'CHAIN_CHANGED')


def from_environment(doc, repo=None):
    p = Path(os.environ['STARCORE_W_BINDING'])
    raw = original(p)
    pin = json.loads(raw, object_pairs_hook=closed)
    result = attach(doc, pin, os.environ)
    require(p.name == 'binding.json' and p.parent.name == pin['repairWave'], 'PATH')
    check_chain(Path(repo or os.environ['APP']).resolve(), p.parent.parent,
                pin, doc['fieldRepair211']['versionCode'])
    require(original(p) == raw, 'BINDING_CHANGED')
    return result


def checked(doc, repo):
    wave = (Path(repo)/'release/repair_wave.txt').read_text().strip()
    require(os.environ.get('W') == wave, 'SOURCE_WAVE')
    require('postDeliveryRepair' in doc, 'POST_DELIVERY')
    return from_environment(doc, repo)
