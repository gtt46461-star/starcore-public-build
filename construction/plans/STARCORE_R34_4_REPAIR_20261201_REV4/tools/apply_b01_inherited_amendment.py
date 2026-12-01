"""Migrate a blocked B01 ledger from the immutable parent to its test-only inherited Android regression addendum."""
import argparse
import copy
from pathlib import Path
from batch_guard import atomic, digest, git, locked, need, now, policy, read, validate_ledger

def main():
    parser = argparse.ArgumentParser(description=__doc__)
    for key in ('old-plan', 'plan', 'ledger', 'repo'):
        parser.add_argument('--' + key, type=Path, required=True)
    parser.add_argument('--expected-ledger-sha256', required=True)
    args = parser.parse_args()
    prior, old_seal = policy(args.old_plan)
    updated, new_seal = policy(args.plan)
    amendment = updated['b01InheritedRegressionAmendment']
    need(amendment['id'] == 'REV4-B01-INHERITED-1' and amendment['parentCommit'] == '8b003d850a5525b2f0c0b3d17e8e4c94af1f36f2' and amendment['parentPolicySha256'] == old_seal, 'PARENT_POLICY_MISMATCH')
    need(git(args.repo, 'show', amendment['parentCommit']+':'+prior['policyPath']+'/EXECUTION_POLICY.json') ==
         (args.old_plan/'EXECUTION_POLICY.json').read_bytes(), 'PARENT_COMMIT_MISMATCH')
    new_commit = git(args.plan, 'rev-parse', 'HEAD').decode().strip()
    need(git(args.repo,'show',new_commit+':'+updated['policyPath']+'/EXECUTION_POLICY.json') ==
         (args.plan/'EXECUTION_POLICY.json').read_bytes(), 'AMENDMENT_COMMIT_MISMATCH')
    expected = copy.deepcopy(prior)
    methods = amendment['methods']
    need(methods == {'app/src/androidTest/java/com/ethk3/novaonepro/R341DatabaseTestCases.java': ['slicedWrites']}, 'EXACT_METHODS_REQUIRED')
    expected['batches'][1]['allowedFiles'] = sorted(set(expected['batches'][1]['allowedFiles']) | set(methods))
    expected['b01InheritedRegressionAmendment'] = amendment
    need(updated == expected, 'AMENDMENT_CHANGES_OTHER_CONTRACTS')
    with locked(args.ledger):
        need(digest(args.ledger.read_bytes()) == args.expected_ledger_sha256,'LEDGER_PARENT_BYTES_CHANGED')
        ledger=read(args.ledger)
        need(validate_ledger(ledger,prior,old_seal)=='B01' and ledger['batches']['B01']['status']=='BLOCKED',
             'BLOCKED_B01_REQUIRED')
        need(all(ledger['batches'][f'B{i:02d}']['status']=='NOT_STARTED' for i in range(2,12)), 'LATER_BATCH_STARTED')
        ledger['policySha256']=new_seal
        ledger['events'].append(dict(at=now(),operation='AMEND_B01_INHERITED_REGRESSION',batch='B01',beforeLedgerSha256=args.expected_ledger_sha256,
            parentCommit=amendment['parentCommit'],policyCommit=new_commit,parentPolicySha256=old_seal,policySha256=new_seal))
        need(validate_ledger(ledger,updated,new_seal)=='B01','NEW_LEDGER_INVALID')
        atomic(args.ledger,ledger)
    print(new_seal)

if __name__=='__main__':
    main()
