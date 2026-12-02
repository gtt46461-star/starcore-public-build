"""Compare measured retained rows and dbstat bytes with this application source registry."""
import argparse
import hashlib
import json
import re
import subprocess
from pathlib import Path

parser = argparse.ArgumentParser()
parser.add_argument("repo", type=Path)
parser.add_argument("inventory", type=Path)
args = parser.parse_args()
relative = "app/src/main/java/com/ethk3/novaonepro/RetentionTableRegistryCP12.java"
source = (args.repo / relative).read_bytes()
declaration = source.decode().split("static final List<String> GROWTH_TABLES=", 1)[1].split("));", 1)[0]
names = re.findall(r'"([a-z0-9_]+)"', declaration)
assert names and len(names) == len(set(names))
inventory = json.loads(args.inventory.read_bytes())
rows, byte_counts = inventory["rows"], inventory["physicalBytesByTable"]
large = {table for table, count in rows.items() if type(count) is int and count >= 5000}
missing = sorted(large.difference(names))
remaining = sorted(((b, k) for k, b in byte_counts.items() if k not in names), reverse=True)
print(json.dumps({
    "command": "python -B compare_field_budget_registry.py <application> table-inventory220-with-bytes.json",
    "applicationCommit": subprocess.check_output(["git", "-C", str(args.repo), "rev-parse", "HEAD"], text=True).strip(),
    "registrySourceSha256": hashlib.sha256(source).hexdigest(),
    "registryPath": relative, "historicalReportSha256": inventory["originalSha256"],
    "historicalSnapshotSha256": inventory["snapshotSha256"], "censusMemberSha256": inventory["storageMemberSha256"],
    "inventorySha256": hashlib.sha256(args.inventory.read_bytes()).hexdigest(),
    "historicalTables": len(rows), "registeredOwners": len(names), "historicalTablesRetainingAtLeast5000": sorted(large),
    "unregisteredRetainingAtLeast5000": missing,
    "largestOtherPageOwners": [{"table": k, "physicalBytes": b, "retainedRows": rows.get(k)} for b, k in remaining[:10]]
}, ensure_ascii=False, indent=2))
if missing:
    raise SystemExit(1)
