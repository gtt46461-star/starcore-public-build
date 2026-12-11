#!/usr/bin/env python3
"""Join per-source role, bytecode, type and candidate DEX evidence, retaining unresolved endpoints."""
import argparse
import csv
import gzip
from pathlib import Path
from scan_source import BASE,save_tsv
def read(path,key):
    with gzip.open(path,"rt",encoding="utf-8") as f:
        return {row[key]:row for row in csv.DictReader(f,delimiter="\t")}
def run(out):
    old=read(BASE/"audit/java_inventory_app.tsv.gz","path"); roles=read(BASE/"audit/role_union.tsv.gz","path")
    dex=read(BASE/"audit/star_dex_sources.tsv.gz","source_path"); modern=read(out/"java_roles.tsv.gz","path")
    if old.keys()!=modern.keys() or old.keys()!=dex.keys():raise ValueError("different source sets")
    rows=[["file_id","path","git_blob","methods","explicit_methods","possible_methods","external_field_source_files","dex_definitions","dex_source_matches","owner_waves","original_card_ids","role_hint","prior_exception_port","candidate_receiver_to_test","prior_specific_acceptance","static_evidence","runtime_individual_status"]]
    for p,n in sorted(modern.items(),key=lambda t:int(t[1]["file_id"])):
        a=old[p];d=dex[p];r=roles.get(p,{})
        if n["blob"]!=a["git_blob"] or n["blob"]!=d["git_blob"] or r and n["blob"]!=r["git_blob"]:raise ValueError(p)
        grade="DIRECT_METHOD_PATH" if int(n["explicit_path_methods"]) else "POSSIBLE_DISPATCH_OR_CALLBACK" if int(n["possible_path_methods"]) else "FIELD_REFERENCE_ONLY_IN_THIS_MODEL" if int(n["distinct_external_field_sources"]) else "NO_WITNESS_IN_THIS_MODEL"
        rows.append([n["file_id"],p,n["blob"],n["methods"],n["explicit_path_methods"],n["possible_path_methods"],n["distinct_external_field_sources"],d["definitions"],d["sourcefile_matches"],n["review_waves"],a["rev5_cards"],a["role_hint"],r.get("port_to_investigate",""),a["receiving_port_to_test"],r.get("acceptance",""),grade,"REQUIRES_SCENARIO_AND_OBJECT_READBACK"])
    save_tsv(out/"file_review.tsv.gz",rows)
if __name__=="__main__":
    p=argparse.ArgumentParser(description=__doc__);p.add_argument("--out",type=Path,required=True);run(p.parse_args().out)
