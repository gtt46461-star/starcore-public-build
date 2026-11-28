"""Compare the stopped disposable emulator's original rows before and after a cover install."""
import re
import sqlite3


KEYS = {
    "r341_observation_database": ("singleton", "identity"),
    "draws": ("issue", "open_time", "draw_hash_v2"),
    "v48_model_artifact": ("model_id", "checksum"),
    "r26_certificate_protocol": ("certificate_id", "protocol", "evidence_digest"),
    "r27_holdout_exposure": ("block_id", "policy_hash", "looked_at"),
    "r26_certificate_revocation": ("certificate_id", "reason", "revoked_at"),
}


def capture(adb, serial, directory, package, name):
    if not re.fullmatch(r'emulator-[0-9]+',serial) or not re.fullmatch(r'[A-Za-z0-9_.-]+',name):
        raise ValueError("FIELD211_DISPOSABLE_DATABASE_SCOPE")
    directory.mkdir(exist_ok=False)
    root=f"/data/user/0/{package}/databases"
    # force-stop is confined to the caller's disposable emulator, never used on the handset.
    adb(serial,'shell','am','force-stop',package)
    files=adb(serial,'shell','ls','-1',root).splitlines()
    if name not in files:
        raise ValueError("FIELD211_INSTALLED_DATABASE_MISSING")
    for leaf in (name,name+"-wal",name+"-journal"):
        if leaf in files:
            adb(serial,'pull',root+'/'+leaf,directory/leaf)
    return directory/name


def verify(before, after):
    proof={}
    with sqlite3.connect(before.resolve().as_uri()+"?mode=ro", uri=True) as db:
        db.execute("ATTACH DATABASE ? AS candidate",(after.resolve().as_uri()+"?mode=ro",))
        for schema in ("main","candidate"):
            if db.execute("PRAGMA "+schema+".quick_check").fetchall()!=[("ok",)]:
                raise ValueError("FIELD211_UPGRADE_DATABASE_INTEGRITY:"+schema)
        for table, keys in KEYS.items():
            cols=",".join(keys)
            original=db.execute("SELECT count(*) FROM "+table).fetchone()[0]
            absent=db.execute(f"SELECT {cols} FROM main.{table} EXCEPT SELECT {cols} FROM candidate.{table} LIMIT 1").fetchone()
            if absent is not None or (table=="r341_observation_database" and original!=1):
                raise ValueError("FIELD211_UPGRADE_ORIGINAL_LOST:"+table)
            proof[table]={"columns":list(keys),"originalRows":original,"missingRows":0,
                          "scope":"ORIGINAL_ROWS_READ_BACK" if original else "NO_ORIGINAL_ROWS_IN_FIXTURE"}
        table="v57_batch34_alpha_ledger_r930"
        lost=db.execute(f"""SELECT o.family FROM main.{table} o LEFT JOIN candidate.{table} n ON o.family=n.family
                       WHERE n.family IS NULL OR n.global_index<o.global_index OR n.initial_alpha IS NOT o.initial_alpha LIMIT 1""").fetchone()
        if lost is not None:
            raise ValueError("FIELD211_UPGRADE_ALPHA_REGRESSION")
        proof[table]={"originalRows":db.execute("SELECT count(*) FROM main."+table).fetchone()[0],
                      "missingOrRegressed":0,"scope":"FAMILY_INITIAL_ALPHA_AND_MONOTONE_INDEX"}
        db_id=db.execute("SELECT identity FROM main.r341_observation_database WHERE singleton=1").fetchone()[0]
    return {"databaseIdentity":db_id,"tables":proof,"scope":"STOPPED_DISPOSABLE_API34_DATA_WITH_WAL"}
