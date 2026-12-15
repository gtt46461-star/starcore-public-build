"""Transport parsing only. These are invalid business records."""
import sys
import unittest
from pathlib import Path

sys.path.insert(0,str(Path(__file__).resolve().parents[2]))
from device_journeys24 import packets,sha,TEST,TARGET,isolated


class Transport(unittest.TestCase):
    nonce="12345678"*4

    def frame(self):
        title="INSTRUMENTATION_STATUS: "
        code="INSTRUMENTATION_STATUS_CODE: "
        scope="journey-"+self.nonce
        start=[title+"class="+TEST,title+"test="+TARGET.split("#")[1]]
        lines=start+[code+"1"]
        for n in range(4):
            left='{"sender":%d}'%n
            right='{"independent":%d}'%n
            tag=sha((scope+"\n"+left+"\n"+right).encode())
            lines.extend([title+"r344Readback24="+right,title+"r344JourneyScope="+scope,
                          title+"r344JourneyPair="+tag,title+"r344Journey24="+left,code+"2"])
        lines.extend(start+[code+"0","INSTRUMENTATION_RESULT: stream=","","OK (1 test)","","INSTRUMENTATION_CODE: -1"])
        return ("\r\n".join(lines)+"\r\n").encode()

    def test_crlf_reordered_bundle_keys_are_read_without_inference(self):
        records=packets(self.frame(),self.nonce)
        self.assertEqual([{"write":{"sender":n},"read":{"independent":n}} for n in range(4)],records)
        # Transport validity cannot establish a journey.
        with self.assertRaises((ValueError,KeyError)):
            isolated(records,"a"*40,"producer")

    def test_rejects_cross_run_or_partial_stream(self):
        frame=self.frame()
        line=frame.splitlines(keepends=True)[3]
        for bad in (
                frame+frame,frame.replace(b"sender",b"writer",1),frame.replace(line,b"",1),
                frame.replace(line,line+line,1),frame.replace(b"CODE: 2",b"CODE: 0",1),
                frame.replace(b"CODE: -1",b"CODE: 0"),frame.replace(b"OK (1 test)",b""),
                frame.replace(b"journey-",b"second-",1),frame[:1000],frame+b"FAILURES!!!\n"):
            with self.assertRaises(ValueError):
                packets(bad,self.nonce)
        with self.assertRaises(ValueError):
            packets(frame,"0"*32)


if __name__=="__main__":
    unittest.main()
