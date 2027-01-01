from close_links import *
from report_check import Invalid
import tempfile,json

def main():
    with tempfile.TemporaryDirectory()as d:
        root=Path(d)
        a,b,c,t='1'*64,'2'*64,'3'*40,'4'*40
        p=root/'offline.json'
        doc={'apkCheckRefs':[p.name],'_execution':{'files':{}}}
        obj=dict(scope='OFFLINE_APK_ONLY',candidateSha256=a,apkSha256=b,sourceCommit=c,sourceTree=t,
                 applicationId=APP,certificateSha256=CERT,versionCode=577311423,previousMax=577311422,
                 installationVerified=False,authorizationVerified=False,publicationVerified=False,
                 pinsSha256='8'*64,previousSha256='9'*64,previousVersion=577311414)
        def run(**kw):
            p.write_text(json.dumps(dict(obj,**kw)))
            doc['_execution']['files'][p.name]=checksum(p)
            return check_refs(root,doc,a,b,c,t,577311423)
        assert run()==1
        for change in [dict(certificateSha256='7'*64),dict(authorizationVerified=True),
                        dict(candidateSha256=b),dict(apkSha256=a),dict(previousMax=577311423)]:
            try:run(**change)
            except Invalid:continue
            raise ValueError('unexpected pass')
        for keys in [[],[p.name,p.name]]:
            doc['apkCheckRefs']=keys
            try:run()
            except Invalid:continue
            raise ValueError('unexpected pass')
    print('S08.2 cross-reference fixtures OK, 7 negative cases. No package signed.')
if __name__=='__main__':main()
