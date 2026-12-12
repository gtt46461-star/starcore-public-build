"""Re-run from the clean pinned app files, verified report and disposable indexes."""
from common import *
import book,breeding,clock,discover,indexcheck
def compare(name,obj):
    expected=read(R/'audit'/(name+'.json'))
    need(json.dumps(expected,sort_keys=True)==json.dumps(obj,sort_keys=True),'different replay '+name)
    print('verified '+name,flush=True)
def main(src,report):
    checked(src)
    if report:compare('book',book.run(src,report))
    with staged(src)as base:
        if report:compare('clock',clock.run(base,report))
        compare('cross',breeding.run(base))
        if report:compare('discover',discover.run(base,report))
    if report:compare('index',indexcheck.run(report))
    print(json.dumps(dict(javaFiles=len(checked(src)),report=bool(report),scope='REV23_HOST_ONLY')))
if __name__=='__main__':main(P(sys.argv[1]).resolve(),P(sys.argv[2]).resolve()if len(sys.argv)>2 else None)
