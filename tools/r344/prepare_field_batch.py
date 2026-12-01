#!/usr/bin/env python3
"""Apply a pinned R34.4 batch using the original locked four-file version journal."""
import argparse
import datetime
import json
import re
import sys
from pathlib import Path
from zoneinfo import ZoneInfo

sys.path.append(str(Path(__file__).resolve().parents[1] / "r33"))
import advance_release_version as advance
from verify_plan_binding import git, read, require, safe
import build_identity as field


def apply(repo, plan, journal, batch, installed, published, day, resume, rebuild_of=None):
    repo = repo.resolve()
    journal = journal.absolute()
    require(installed >= 577311211 and published >= 577311211, "FIELD211_OBSERVED_VERSION_FLOOR")
    require(not journal.is_symlink() and not journal.resolve().is_relative_to(repo)
            and not journal.resolve().is_relative_to(plan.resolve()), "FIELD211_EXTERNAL_JOURNAL_REQUIRED")
    execution = field.execution_binding(repo, batch) if batch != "B00" else None
    stage = field.transport(batch)
    pin = field.mapping(batch)
    git(repo, "merge-base", "--is-ancestor", field.BASE, "HEAD")
    require(git(repo,"show",field.PLAN + ":" + field.PLAN_PATH + "/MANIFEST.json") ==
            (field.verify_plan(plan) / "MANIFEST.json").read_bytes(), "FIELD211_PLAN_GIT_IDENTITY")
    original = safe(repo, "release/field173_plan_binding.json")
    require(original.read_bytes() == git(repo,"show",field.BASE + ":release/field173_plan_binding.json"),
            "FIELD211_HISTORICAL_BINDING_CHANGED")
    binding = safe(repo, field.BINDING)
    if rebuild_of is not None:
        require(re.fullmatch(r"[a-f0-9]{40}",rebuild_of) and git(repo,"rev-parse","HEAD").decode().strip()==rebuild_of
                and json.loads(git(repo,"show",rebuild_of+":"+field.BINDING))==pin,
                "FIELD211_REBUILD_SOURCE_OR_BATCH")
    with advance.repo_version_lock(repo):
        if not resume:
            previous = read(binding) if binding.exists() else None
            if previous:
                prior_batch = previous["repairBatch"]
                require(previous == field.mapping(prior_batch) and
                        (prior_batch==batch if rebuild_of else field.BATCHES.index(batch)==field.BATCHES.index(prior_batch)+1),
                        "FIELD211_BATCH_SEQUENCE")
            else:
                require(batch == "B00", "FIELD211_FIRST_BATCH_REQUIRED")
            advance.prepare(repo, journal, installed, stage, day, "R34.2", published)
        header = read(advance.regular(journal, "JOURNAL.json"))
        require(header["stage"] == stage and header["repo"] == str(repo)
                and header.get("installedVersionObserved") == installed
                and header.get("publishedVersionObserved") == published
                and header["versionCode"] == max(installed, published, header["previousVersionCode"]) + 1,
                "FIELD211_JOURNAL_OBSERVATION_MISMATCH")
        after_manifest = advance.regular(journal, "after/" + advance.FILES[0]).read_bytes()
        release = json.loads(after_manifest)
        require(release["applicationId"] == "com.starcore.research.r13"
                and release["versionCode"] == header["versionCode"]
                and release["versionName"] == header["versionName"]
                and re.fullmatch(r"R34\.2-" + stage + r"-\d{4}-\d{2}-\d{2}-" + str(header["versionCode"]),
                                 release["versionName"]), "FIELD211_GENERATED_MANIFEST_IDENTITY")
        gen = advance.generator(repo)
        digest = advance.sha(after_manifest)
        outputs = (after_manifest, gen.prop_text(release, digest).encode(),
                   gen.java_text(release, digest).encode(), gen.host_build_config_text(release, digest).encode())
        require(all(advance.regular(journal, "after/" + name).read_bytes() == expected
                    for name, expected in zip(advance.FILES, outputs)), "FIELD211_GENERATED_BYTE_MISMATCH")
        all_before = all(advance.regular(repo, name).read_bytes() ==
                         advance.regular(journal, "before/" + name).read_bytes() for name in advance.FILES)
        record = journal / "FIELD211_PLAN.json"
        prior = field.mapping(field.BATCHES[field.BATCHES.index(batch)-1]) if batch != "B00" else None
        if rebuild_of:
            prior=pin
        journal_pin={**pin,"rebuildOf":rebuild_of} if rebuild_of else pin
        observed = read(binding) if binding.exists() else None
        if record.exists():
            require(read(advance.regular(journal, record.name)) == journal_pin, "FIELD211_JOURNAL_PLAN_MISMATCH")
        else:
            require(all_before and observed == prior and not (journal / "APPLIED.json").exists(),
                    "FIELD211_INCOMPLETE_PREPARE_CONFLICT")
            advance.atomic(record, (json.dumps(journal_pin, indent=2) + "\n").encode())
        require(observed == prior or observed == pin, "FIELD211_EXISTING_BINDING_CONFLICT")
        if execution:
            record_execution=journal/"FIELD_EXECUTION.json"
            if record_execution.exists():
                require(read(record_execution) == execution, "FIELD_EXECUTION_JOURNAL_CONFLICT")
            else:
                require(all_before, "FIELD_EXECUTION_JOURNAL_REQUIRED")
                advance.atomic(record_execution,(json.dumps(execution,indent=2)+"\n").encode())
        result = advance.apply_locked(repo, journal)
        if observed != pin:
            advance.atomic(binding, (json.dumps(pin, indent=2) + "\n").encode())
        if execution:
            advance.atomic(repo/field.EXECUTION_FILE,(json.dumps(execution,indent=2)+"\n").encode())
        return {**result, **pin}


def main():
    parser = argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--repo", type=Path, default=Path(__file__).resolve().parents[2])
    parser.add_argument("--plan", type=Path, required=True)
    parser.add_argument("--journal", type=Path, required=True)
    parser.add_argument("--batch", choices=field.BATCHES, required=True)
    parser.add_argument("--installed-version", type=int, required=True)
    parser.add_argument("--highest-known-version-code", type=int, required=True)
    parser.add_argument("--rebuild-of",help="Exact source HEAD of a same-batch candidate requiring a new version")
    parser.add_argument("--resume", action="store_true")
    args = parser.parse_args()
    day = datetime.datetime.now(ZoneInfo("Asia/Shanghai")).date().isoformat()
    print(json.dumps(apply(args.repo, args.plan, args.journal, args.batch, args.installed_version,
                           args.highest_known_version_code, day, args.resume, args.rebuild_of), indent=2))


if __name__ == "__main__":
    main()
