#!/usr/bin/env python3
"""Host reproduction, pinned production Java/JNI/vendor sources. Only temporary fixtures are written."""
import argparse
import hashlib
import json
import os
from pathlib import Path
import shutil
import sqlite3
import subprocess
import tempfile

parser = argparse.ArgumentParser()
parser.add_argument("source", type=Path)
parser.add_argument("--jni-include", type=Path, help="JDK include directory when a JRE supplies the compiler module without JNI headers")
args = parser.parse_args()
root = args.source.resolve()
cpp = root / "app/src/main/cpp"
base = root / "app/src/main/java/com/ethk3/novaonepro"
with tempfile.TemporaryDirectory() as t:
    work = Path(t)
    jhome = Path(shutil.which("java")).resolve().parents[1]
    inc = args.jni_include or (jhome / "include")
    lib = work / "libstarcore_report_cp4.so"
    deps = [p for d in ("common","compress","decompress") for p in sorted((cpp / "vendor/zstd/lib" / d).glob("*.c"))]
    subprocess.run(["cc","-O0","-shared","-fPIC","-std=gnu11","-DSQLITE_THREADSAFE=1","-DSQLITE_TEMP_STORE=1","-DSQLITE_DEFAULT_MEMSTATUS=1","-DSQLITE_OMIT_LOAD_EXTENSION=1","-DZSTD_DISABLE_ASM=1",f"-I{inc}",f"-I{inc}/linux",f"-I{cpp}/vendor",f"-I{cpp}/vendor/zstd/lib",str(cpp/"report_native_cp4.c"),str(cpp/"vendor/sqlite3.c"),*map(str,deps),"-lm","-ldl","-lpthread","-o",str(lib)],check=True)
    stubs = {
      "android/os/StatFs.java": """package android.os; public final class StatFs {
       private final java.io.File root; public StatFs(String p){ root=new java.io.File(p); }
       public long getAvailableBytes(){ return root.getUsableSpace(); }
      }""",
      "Peers.java": """package com.ethk3.novaonepro; import java.io.*; import java.util.*;
       class SourceReadLeaseR82 implements AutoCloseable { static SourceReadLeaseR82 exclusive(File f){throw new AssertionError();} public void close(){} }
       class StorageBudgetR31 { static class Reservation { void beforeChunk(long n){} void reconcile() throws IOException {throw new IOException("INJECT_RECONCILE");} } }
       class DatabaseCoordinator { static boolean isClosedOfflineOwnerR31(){return true;} }
       class StorageRestoreProofR31 { static String receiptRefusal(Properties p){return null;} static void requireRecordingAuthority(File db,Properties p){throw new AssertionError();} }
       class ReportNativeCP4 { static native long trainingCasBytes0(String d,long now,boolean clean); }
      """,
      "Probe.java": """package com.ethk3.novaonepro; import java.io.*; import java.nio.file.*; import java.util.*;
       public class Probe {
        interface Step { void run() throws IOException; }
        static String rejects(Step fn){try{fn.run();throw new AssertionError("expected refusal");}catch(IOException e){return e.getMessage();}}
        public static void main(String[] a) throws Exception {
          System.load(a[0]); File db=new File(a[1]), cand=new File(a[1]+".r82-rebuilt");
          File rec=new File(a[1]+".r82-backup-receipt"), old=new File(a[1]+".r82-original-backup"), journal=new File(a[1]+".r82-maintenance-journal");
          String before=StorageMaintenanceFileR82.sha256(db);
          System.out.println("first="+rejects(()->StorageMaintenanceFileR82.rebuildAndSwap(db,new StorageBudgetR31.Reservation())));
          System.out.println("strandedCandidate="+cand.isFile()+",candidateBytes="+cand.length()+",journal="+journal.exists());
          System.out.println("recover="+StorageMaintenanceFileR82.recover(db));
          System.out.println("retry="+rejects(()->StorageMaintenanceFileR82.rebuildAndSwap(db)));
          if(!StorageMaintenanceFileR82.sha256(db).equals(before))throw new AssertionError("changed original");
          System.out.println("copiedSqlite="+cand.getPath());
          File db2=new File(a[2]); File backup2=new File(a[2]+".r82-original-backup");File rec2=new File(a[2]+".r82-backup-receipt");
          Files.copy(db2.toPath(),backup2.toPath());Properties p=new Properties();for(String k:StorageMaintenanceFileR82.RESTORE_PROOF_KEYS_R31)p.setProperty(k,"PASS_HOST_PERMITTED");
          p.setProperty("database",db2.getCanonicalPath());p.setProperty("source_sha256",StorageMaintenanceFileR82.sha256(backup2));
          p.setProperty("restore_active_sha256",StorageMaintenanceFileR82.sha256(db2));StorageMaintenanceFileR82.write(rec2,p);
          StorageMaintenanceFileR82.directorySyncR31=path->{throw new IOException("INJECT_AFTER_UNLINK");};
          System.out.println("cleanup="+rejects(()->StorageMaintenanceFileR82.deleteVerifiedBackup(db2)));
          System.out.println("backup="+backup2.exists()+",receipt="+rec2.exists());
          System.out.println("cleanupRetry="+rejects(()->StorageMaintenanceFileR82.deleteVerifiedBackup(db2)));
          System.out.println("rebuildRetry="+rejects(()->StorageMaintenanceFileR82.rebuildAndSwap(db2)));
          System.out.println("casNativeReported="+ReportNativeCP4.trainingCasBytes0(a[3],System.currentTimeMillis(),false));
        }
       }""",
    }
    for name,body in stubs.items():
        dest = work / name; dest.parent.mkdir(parents=True,exist_ok=True); dest.write_text(body)
    subprocess.run(["java","-m","jdk.compiler/com.sun.tools.javac.Main","-d",str(work),str(base/"StorageMaintenanceFileR82.java"),*(str(work/name) for name in stubs)],check=True)
    db = work / "db"; db2 = work / "db2"
    for f in (db,db2):
        with sqlite3.connect(f) as c:
            c.executescript("PRAGMA encoding='UTF-16le';PRAGMA user_version=36;CREATE TABLE receipt(id INTEGER PRIMARY KEY AUTOINCREMENT,value TEXT);INSERT INTO receipt(value) VALUES('真实样本');CREATE TABLE future(key TEXT PRIMARY KEY,value BLOB) WITHOUT ROWID;INSERT INTO future VALUES('hold',X'0011');")
    cas = work / "cas"; cas.mkdir()
    for i in range(32):
        body=f"fixture number {i:02d}".encode()
        dest=cas/(hashlib.sha256(body).hexdigest()+".scdev")
        dest.write_bytes(body)
    observed=subprocess.check_output(["java","-cp",str(work),"com.ethk3.novaonepro.Probe",str(lib),str(db),str(db2),str(cas)],text=True)
    result=dict(line.split("=",1) for line in observed.splitlines())
    with sqlite3.connect(result.pop("copiedSqlite")) as c:
        assert c.execute("PRAGMA encoding").fetchone()==("UTF-16le",)
        assert c.execute("SELECT rowid,id,value FROM receipt").fetchone()==(1,1,"真实样本")
        assert c.execute("SELECT value FROM future").fetchone()==(bytes.fromhex("0011"),)
    result["verifiedCandidate"] = "UTF-16le, rowid, TEXT, WITHOUT ROWID, BLOB"
    result["casLogical"]=sum(p.stat().st_size for p in cas.iterdir())
    result["casAllocated"]=sum(p.stat().st_blocks*512 for p in cas.iterdir())
    assert result["first"]=="INJECT_RECONCILE" and result["strandedCandidate"].startswith("true,") and result["strandedCandidate"].endswith("journal=false")
    assert result["recover"]=="NO_PENDING_SWAP" and result["retry"]=="unowned rebuilt file exists; preserved"
    assert result["cleanup"]=="INJECT_AFTER_UNLINK" and result["backup"]=="false,receipt=true"
    assert result["cleanupRetry"]=="original backup is missing or checksum differs" and result["rebuildRetry"]=="retained backup must be handled before another rebuild"
    assert int(result["casNativeReported"])==result["casLogical"]
    print(json.dumps(result, indent=2, ensure_ascii=False))
