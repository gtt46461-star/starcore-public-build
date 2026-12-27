#!/usr/bin/env python3
"""Negative checks use temporary views over a read-only cold copy."""
from pathlib import Path
import runpy
import sys
import sqlite3

verify=runpy.run_path(str(Path(__file__).with_name("read-handoff.py")))["inspect"]
uri=Path(sys.argv[1]).resolve(strict=True).as_uri()+"?mode=ro"
with sqlite3.connect(uri,uri=True) as db:
    if not verify(db)["adjacent"]:
        raise ValueError("NEED_ADJACENT_FIXTURE")
    changes=[
        ("r35_analysis_binding","validated","cutoff","TIMING"),
        ("r35_canonical_ack","read_at","read_at+6000","TIMING"),
        ("r35_engine_evidence","valid","0","ENGINES"),
        ("v51_selected_action","n2","n1","ACTION"),
        ("v57_shadow_observation_r35","hit_label","1-hit_label","SHADOW_SETTLEMENT"),
        ("r24_training_input_scan","consumed","128","PAGES"),
        ("r24_dev_version","optimizer","X'00'","OPTIMIZER_BYTES"),
        ("r24_dev_version","model","model||'a'","MODEL_BYTES"),
        ("r24_dev_predraw","probabilities","'1.0'","FRAME"),
        ("r24_dev_predraw","version","'never_published'","VERSION_CONSUMPTION"),
        ("r24_dev_receipt","gradient_loss","gradient_loss+1.0","LOSS"),
        ("r24_dev_receipt","before_steps","before_steps+1","PREDECESSOR"),
        ("r24_dev_receipt","after_hash","before_hash","PUBLICATION"),
        ("r24_dev_readback","readback_hash","'unbound'","PUBLICATION"),
        ("r24_dev_readback","verified_at","1","CLOCK_SEPARATION"),
        ("r958_frozen_predraw","hit","1-hit","FROZEN_LABEL"),
        ("r958_frozen_predraw","settled","0","FROZEN_LABEL"),
        ("r24_dev_head","train_n","train_n+1","HEAD"),
    ]
    for table,key,replacement,expected in changes:
        fields=[r[1] for r in db.execute(f"PRAGMA table_info({table})")]
        sql=", ".join(f"{replacement} AS {k}" if k==key else k for k in fields)
        db.execute(f"CREATE TEMP VIEW {table} AS SELECT {sql} FROM main.{table}")
        try:
            verify(db)
        except ValueError as e:
            if str(e)!=expected:
                raise
            print(table,key,"rejected",e)
        else:
            raise AssertionError(f"Accepted {table}.{key}")
        finally:
            db.execute(f"DROP VIEW temp.{table}")
    if not verify(db)["adjacent"]:
        raise ValueError("ORIGINAL_CHANGED")
    print("reopened original OK", len(changes), "negative probes")
