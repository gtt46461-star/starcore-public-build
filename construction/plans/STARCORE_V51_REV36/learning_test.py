"""Independent finite fixtures for S03–S05. No Android or qualification assertions."""
from math import comb
import unittest


def allocate(total, used, new_first=True, enabled=True, older_open=True):
    """Take discretionary seats after existing commitments, before DiscoveryTurn."""
    free = max(0, total-used)
    if not enabled or not free:
        return 0, new_first
    if free == 1 and older_open:
        return int(new_first), not new_first
    return min(12, max(1, free//4)), new_first


def seats(total, used, grant, cursor, admissible, attempts_left=48):
    """Only the new arm uses this allocation. Unused seats return to the old queue."""
    room = max(0, min(12, total - used, grant))
    accepted, seen, refused = [], [], 0
    while len(accepted) < room and len(seen) < min(48, attempts_left) and refused < 13:
        op = cursor
        cursor = (cursor + 1) % 13
        seen.append(op)
        if admissible(op):
            accepted.append(op)
            refused = 0
        else:
            refused += 1
    return cursor, seen, accepted


def batch(events):
    """One immutable run, arm, revision lineage and lane. Events are in commit order."""
    pending, origins, consumed = [], set(), set()
    for seq, (tick, origin, head, revision) in enumerate(events):
        if head not in (0, 1, 5, 10) or tick < origin + max(1, head):
            raise ValueError('immature or invalid head')
        key = origin, head, revision
        if key in consumed:
            continue
        consumed.add(key)
        pending.append((tick, origin, head, revision, seq))
        origins.add(origin)
        if len(origins) == 16:
            yield tuple(sorted(pending))
            pending, origins = [], set()


def arm_quality(arm):
    """One row per proposed calendar point. '-' means no ticket, '?' unresolved."""
    if not arm or any(v not in (0, 1, '-', '?') for v in arm) or '?' in arm:
        return False
    tickets = [v for v in arm if v != '-']
    if 10*len(tickets) < 3*len(arm) or 100*sum(tickets) < 36*len(tickets):
        return False
    return len(tickets) >= 250 and min(sum(tickets[i:i+250]) for i in range(len(tickets)-249)) >= 88


def trial(rows, j):
    """Input in ordinal order: (ordinal, parent, child). Additional research criteria only."""
    if type(j) is not int or j < 1 or len(rows) != 4320:
        return 'BOUNDARY'
    if any(k != rows[0][0]+i or a not in (0,1,'-') or b not in (0,1,'-')
           for i,(k,a,b) in enumerate(rows)):
        return 'INCOMPLETE'
    for n in range(0,4320,1440):
        s = rows[n:n+1440]
        if not arm_quality([b for k,a,b in s]):
            return 'SEGMENT'
        pairs = [b-a for k,a,b in s if a!='-' and b!='-']
        if len(pairs)<250 or sum(pairs)<=0:
            return 'PAIRED'
    if not arm_quality([b for k,a,b in rows]):
        return 'ACROSS'
    def value(v):
        return 0 if v=='-' else 100*v-36
    if sum(value(b)-value(a) for k,a,b in rows)<0:
        return 'V36'
    delta=[b-a for k,a,b in rows if a!='-' and b!='-' and a!=b][:250]
    if len(delta)<250:
        return 'DISCORDANT'
    tail=sum(comb(250,k) for k in range(delta.count(1),251))
    return 'REFERENCE_PASS' if 100*j*(j+1)*tail <= 2**250 else 'BUDGET'


class Learning(unittest.TestCase):
    def test_flexible_seats_before_discovery(self):
        total, used = 128, 125
        self.assertEqual(allocate(total, used+3)[0], 0)
        self.assertEqual(allocate(total, used)[0], 1)
        self.assertEqual(allocate(total, used, enabled=False), (0,True))
        self.assertEqual(allocate(128,128), (0,True))
        self.assertEqual(allocate(128,129), (0,True))
        self.assertEqual(allocate(128,127,False,older_open=False), (1,False))
        for free in range(2,129):
            offer, _ = allocate(total,total-free)
            self.assertTrue(1 <= offer <= 12 and offer < free)
            self.assertEqual(offer, min(12,max(1,free//4)))
        new_first, cursor, granted, old = True, 0, [], 0
        for i in range(26):
            quota, new_first = allocate(total,total-1,new_first)
            cursor, _, accepted = seats(total,total-1,quota,cursor,lambda _:True)
            granted.extend(accepted)
            old += 1-len(accepted)
            if i==8:
                cursor, new_first = int(str(cursor)), bool(int(new_first))
            self.assertEqual(allocate(total,total,new_first),(0,new_first))
        self.assertEqual((granted,old),(list(range(13)),13))
        quota, _ = allocate(total,used)
        _, seen, accepted = seats(total,used,quota,0,lambda _:False)
        self.assertEqual((len(seen),total-used-len(accepted)),(13,3))

    def test_fill_and_restart(self):
        cursor=0
        for i in range(13):
            before, seen, seats_used = seats(20,19,1,cursor,lambda _:True)
            self.assertEqual((seen,seats_used),([i],[i]))
            cursor=int(str(before))
        self.assertEqual(cursor,0)
        self.assertEqual(seats(20,20,1,7,lambda _:True),(7,[],[]))
        self.assertEqual(seats(20,21,3,7,lambda _:True),(7,[],[]))
        self.assertEqual(seats(20,18,0,2,lambda _:True),(2,[],[]))
        self.assertEqual(len(seats(50,0,20,0,lambda _:False)[1]),13)
        self.assertEqual(len(seats(50,0,20,0,lambda _:True)[2]),12)
        self.assertEqual(len(seats(50,0,20,0,lambda x:x==0)[1]),48)

    def test_delays(self):
        events=[(100,i,0,0) for i in range(15)]
        events += [(100,3,h,0) for h in (1,5,5)]
        self.assertFalse(list(batch(events)))
        events += [(100,15,0,0),(100,3,10,0),(100,3,5,0)]
        events += [(101,i,1,0) for i in range(16,31)]
        one, two = list(batch(events))
        self.assertEqual((len(one),len(two)),(18,16))
        self.assertEqual([k[2] for k in one if k[1]==3],[0,1,5])
        self.assertEqual([k[2] for k in two if k[1]==3],[10])
        with self.assertRaises(ValueError):
            list(batch([(9,0,10,0)]))

    def test_cross_boundary(self):
        a=[1]*1340+[0]*100
        b=list(reversed(a))
        self.assertTrue(arm_quality(a) and arm_quality(b))
        rows=[(i,0,c) for i,c in enumerate(a+b+a)]
        self.assertEqual(trial(rows,1),'ACROSS')

    def test_first_discordant_pairs(self):
        # The last 4,070 are highly favorable. They may not replace early losses.
        def stream(b):
            return [(i,int(b<=i<250),int(i<b or i>=250)) for i in range(4320)]
        self.assertEqual(trial(stream(145),1),'BUDGET')
        self.assertEqual(trial(stream(146),1),'REFERENCE_PASS')
        self.assertEqual(trial(stream(146),2),'BUDGET')
        self.assertEqual(trial(stream(149),2),'REFERENCE_PASS')
        self.assertEqual(trial(stream(250)[:-1],1),'BOUNDARY')
        r=stream(250)
        r[566]=(565,0,1)
        self.assertEqual(trial(r,1),'INCOMPLETE')
        r[566]=(566,0,'?')
        self.assertEqual(trial(r,1),'INCOMPLETE')
        self.assertEqual(trial([(i,int(i%1440!=0),1) for i in range(4320)],1),'DISCORDANT')

    def test_frequency_and_settlement(self):
        self.assertTrue(arm_quality([1]*432+['-']*1008))
        self.assertFalse(arm_quality([1]*431+['-']*1009))
        self.assertFalse(arm_quality([1]*431+['?']+['-']*1008))
        self.assertFalse(arm_quality([1]*87+[0]*163+[1]*250))
        self.assertTrue(arm_quality([1]*88+[0]*162+[1]*250))


if __name__ == '__main__':
    unittest.main(verbosity=2)
