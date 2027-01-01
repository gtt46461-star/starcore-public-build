"""Read through earlier verification records. Does not establish the authenticity of input receipts."""
from pathlib import Path
from report_check import need, parse, digest, count
from close_check import checksum, APP
from apk_check import CERT

def check_refs(root, doc, candidate_hash, apk_hash, commit, tree, version):
    refs=doc['apkCheckRefs']
    need(type(refs)is list and refs and all(type(k)is str for k in refs) and len(refs)==len(set(refs)),'OFFLINE_REFS')
    seen=set()
    for key in refs:
        ref=root/key
        need(ref.resolve()==ref and root in ref.parents and not Path(key).is_absolute()
             and checksum(ref)==doc['_execution']['files'][key], 'OFFLINE_EVIDENCE')
        z=parse(ref.read_bytes())
        for k,v in dict(scope='OFFLINE_APK_ONLY',candidateSha256=candidate_hash,apkSha256=apk_hash,
                        sourceCommit=commit,sourceTree=tree,applicationId=APP,certificateSha256=CERT,
                        versionCode=version,installationVerified=False,authorizationVerified=False,
                        publicationVerified=False).items():
            need(type(z[k])==type(v) and z[k]==v,'OFFLINE_'+k)
        need(digest(z['pinsSha256']) and digest(z['previousSha256']) and z['previousSha256'] not in seen
             and count(z['previousVersion']) and 0<z['previousVersion']<=z['previousMax']<version,'OFFLINE_PRIOR')
        seen.add(z['previousSha256'])
    return len(refs)

def additional(root, status, commit, tree):
    root=Path(root).resolve()
    if status['receipts']>=25:
        import flow_check
        flow_check.check(root)
        status['flowReferencesConsistent']=True
    if status['receipts']==28:
        delivery=parse((root/'delivery.json').read_bytes())
        candidate=parse((root/'candidate.json').read_bytes())
        version=parse((root/candidate['manifestRef']).read_bytes())['versionCode']
        status['offlineCheckRecords']=check_refs(root,delivery,checksum(root/'candidate.json'),
                    status['apkSha256'],commit,tree,version)
