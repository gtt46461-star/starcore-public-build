"""Independent mutation checks, always on an offline copy of the prepared population."""
import argparse
import json
from pathlib import Path
import sqlite3
from tempfile import TemporaryDirectory

from population_r24 import inspect, check, JOB, SCOPE
from vivo294_report_device import sized_prefix, BYTES


def validate(source, report):
    baseline=json.loads(report.read_text())
    tail=baseline['tail']
    count=baseline['counts']['staging']['rows']
    check(inspect(source,tail,count)==baseline,'BASELINE_CHANGED')
    failures=[]
    with TemporaryDirectory(dir=report.parent) as tmp:
        spare=Path(tmp)/'prefix.db'
        sized_prefix(source,spare)
        prefix=spare.stat().st_size
        check(prefix>source.stat().st_size and prefix<BYTES,'SPARSE_SIZE')
        with spare.open('r+b') as f:
            f.truncate(BYTES)
        restored=inspect(spare,tail,count)
        # The 1 GiB SQLite pending-byte page is neither live data nor on the freelist.
        # Account for it explicitly, without changing any business or index digest.
        reserved=4096 * (int(BYTES>(1<<30))-int(source.stat().st_size>(1<<30)))
        check(restored['counts']==baseline['counts'] and restored['indexSetSha256']==baseline['indexSetSha256']
              and restored['usedBytes']==baseline['usedBytes']+reserved,'LAYOUT_CHANGED')
        changed=Path(tmp)/'rewrite.db'
        for tag,sql,values in [
            ('request_hash',"UPDATE v57_analysis_request_r36 SET request_hash='foreign' WHERE generation=4100",()),
            ('late_rebind',"UPDATE draws SET open_time=open_time+1 WHERE issue='202612060314'",()),
            ('same_count_different_stage',"UPDATE r31_history_import_row SET ordinal=ordinal+1 WHERE job_id=? AND source_line=43",(JOB,)),
            ('dropped_index','DROP INDEX r31_history_import_order',()),
            ('foreign_marker',"UPDATE app_state SET state_value='foreign' WHERE state_key=?",(SCOPE,)),
            ('missing_tail',"DELETE FROM draws WHERE issue='202612060315'",()),
            ('foreign_shadow',"UPDATE v57_shadow_observation_r35 SET model_proven=1 WHERE runtime_version=?",(SCOPE,))]:
            with sqlite3.connect(source.resolve().as_uri()+'?mode=ro&immutable=1',uri=True) as src, sqlite3.connect(changed) as write:
                src.backup(write)
                write.execute(sql,values)
                check(sql.startswith('DROP') or write.execute('SELECT changes()').fetchone()[0]>0,'INEFFECTIVE_COUNTEREXAMPLE')
            try:
                result=inspect(changed,tail,count)
                check(result['counts']==baseline['counts'] and result['indexSetSha256']==baseline['indexSetSha256'],'REBOUND')
            except ValueError as invalid:
                check(str(invalid).startswith('A30_FIXTURE_'),'UNEXPECTED')
                failures.append([tag,str(invalid)])
            else:
                raise ValueError('FALSE_POSITIVE_'+tag)
    check(inspect(source,tail,count)==baseline,'MUTATED_ORIGINAL')
    return dict(tail=tail,rejected=failures,prefix=prefix,extendedBytes=BYTES,rows=count,usedBytes=restored['usedBytes'],
                scope='ISOLATED_SQLITE_ONLY',independentFuture=False)


if __name__=='__main__':
    p=argparse.ArgumentParser()
    p.add_argument('source',type=Path)
    p.add_argument('report',type=Path)
    a=p.parse_args()
    print(json.dumps(validate(a.source,a.report),sort_keys=True))
