"""Collect the R24 four-route, single-run original APK control.

This module never installs or changes a package. Use only on an isolated
offline test device already provisioned with the two same-signed APKs.
It deliberately cannot convert a host, diagnostic or field trace to a pass.
"""
import argparse
from pathlib import Path
import re
import secrets
import subprocess
import zipfile

if __package__:
    from .capture24 import canon, load, sha
    from .journey_capture24 import isolated, require
else:
    from capture24 import canon, load, sha
    from journey_capture24 import isolated, require

APP = "com.starcore.research.r13"
CERT = "d8d8cee7f406267b2bf18fc9aef0c6ab760423cf205ccd6613dd44085bcc74e7"
TEST = "com.ethk3.novaonepro.DeviceJourneysR24AndroidTest"
TARGET = TEST+"#fourOwnersWithIndependentReads"
RUNNER = APP+".test/com.ethk3.novaonepro.R30FaultAndroidRunner"
KEYS = {"r344JourneyScope","r344JourneyPair","r344Journey24","r344Readback24"}


def packets(body,nonce):
    """Only accept complete pairs within one sendStatus call, in order."""
    require(re.fullmatch("[0-9a-f]{32}",nonce),"nonce")
    scope="journey-"+nonce
    entries=[]
    fields={}
    codes=[]
    exit_codes=[]
    lines=body.decode("utf-8",errors="strict").splitlines()
    for line in lines:
        if line.startswith("INSTRUMENTATION_STATUS: "):
            name,sep,value=line[24:].partition("=")
            if name in KEYS:
                require(sep and name not in fields,"duplicate member")
                fields[name]=value
            elif name.startswith("r344"):
                raise ValueError("unexpected event")
        elif line.startswith("INSTRUMENTATION_STATUS_CODE: "):
            code=int(line.split(": ",1)[1])
            codes.append(code)
            if fields or code==2:
                require(code==2 and set(fields)==KEYS,"unpaired original")
                require(fields["r344JourneyScope"]==scope,"sandbox changed")
                event=fields["r344Journey24"]
                read=fields["r344Readback24"]
                require(sha((scope+"\n"+event+"\n"+read).encode())==fields["r344JourneyPair"],"pair digest")
                entries.append({"write":load(event),"read":load(read)})
                fields={}
        elif line.startswith("INSTRUMENTATION_CODE: "):
            exit_codes.append(line)
        elif line.startswith(("INSTRUMENTATION_FAILED","INSTRUMENTATION_ABORTED","FAILURES!!!")):
            raise ValueError("failed invocation")
    require(not fields and exit_codes==["INSTRUMENTATION_CODE: -1"] and codes==[1,2,2,2,2,0],"complete invocation")
    require(lines.count("INSTRUMENTATION_STATUS: class="+TEST)==2 and
            lines.count("INSTRUMENTATION_STATUS: test="+TARGET.split("#")[1])==2 and
            lines.count("OK (1 test)")==1,"test selector")
    return entries


def original(path,tools,package):
    signatures=subprocess.check_output([tools/"apksigner","verify","--print-certs",path],text=True,timeout=90)
    certs=re.findall(r"^Signer #[0-9]+ certificate SHA-256 digest: ([a-f0-9]{64})$",signatures,re.M)
    require(certs==[CERT],"original certificate required")
    badge=subprocess.check_output([tools/"aapt","dump","badging",path],text=True,timeout=60)
    require(badge.startswith("package: name='"+package+"' "),"package")
    return sha(path.read_bytes())


def collect(device,app,tests,tools,output,source):
    require(re.fullmatch("[0-9a-f]{40}",source) and device,"source or device")
    digests={APP:original(app,tools,APP),APP+".test":original(tests,tools,APP+".test")}
    with zipfile.ZipFile(app) as archive:
        build=load(archive.read("assets/diagnostics/build-identity-r334.json"))
    require(build["source_commit"]==source and build["source_dirty"] is False,"candidate mismatch")
    cmd=["adb","-s",device,"shell"]

    def check_installed():
        for package,digest in digests.items():
            result=subprocess.check_output(cmd+["pm","path",package],timeout=30,text=True).strip()
            require(re.fullmatch(r"package:/[a-zA-Z0-9/_=~+.-]+\.apk",result),"single installed APK")
            match=subprocess.check_output(cmd+["sha256sum",result[8:]],text=True,timeout=120)
            require(match.split()[0]==digest,"package changed")

    check_installed()
    output.mkdir(exist_ok=False,parents=True)
    nonce=secrets.token_hex(16)
    action=cmd+["am","instrument","-w","-r","-e","class",TARGET,"-e","r30Sandbox","journey-"+nonce,
                "-e","r344JourneyBatch",nonce,RUNNER]
    request=dict(argv=action,source=source,nonce=nonce,packages=digests,certificate=CERT)
    (output/"invocation.json").write_bytes(canon(request))
    log=output/"device.log"
    with log.open("xb") as out:
        subprocess.run(action,stdout=out,stderr=subprocess.STDOUT,check=True)
    check_installed()
    raw=log.read_bytes()
    records=packets(raw,nonce)
    for role in ("producer","consumer"):
        isolated(records,source,role)
    packed=canon(records)
    (output/"originals.json").write_bytes(packed)
    result=dict(source=source,journeys24Sha256=sha(packed),invocationSha256=sha(canon(request)),
                deviceLogSha256=sha(raw),mode="ISOLATED_APP",independentFuture=False,formalSettlement=False)
    (output/"capture.json").write_bytes(canon(result))
    print(canon(result).decode())


if __name__=="__main__":
    parser=argparse.ArgumentParser(description=__doc__)
    parser.add_argument("--offline-lab-serial",dest="device",required=True)
    parser.add_argument("--source",required=True)
    for name in ("app","tests","tools","output"):
        parser.add_argument("--"+name,required=True,type=Path)
    collect(**vars(parser.parse_args()))
