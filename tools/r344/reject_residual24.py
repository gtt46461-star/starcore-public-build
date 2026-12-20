"""Negative readback tests. Takes the same three arguments as check_residual24.py."""
from copy import deepcopy
from pathlib import Path
import sys
from check_residual24 import records, residual, transport


def reject(fn, record, original, path, replacement):
    tampered = deepcopy(record)
    p = tampered
    for k in path[:-1]:
        p = p[k]
    if p[path[-1]] == replacement:
        raise RuntimeError("mutation did not change field")
    p[path[-1]] = replacement
    try:
        fn(tampered, original)
    except ValueError as exc:
        if str(exc).startswith("R24_HISTORY_"):
            return 1
        raise
    raise RuntimeError("tampering accepted for " + str(path))


def main():
    inputs, residuals, kernels = (records(Path(a)) for a in sys.argv[1:])
    tests = 0
    for k, original in inputs.items():
        a, b = residuals[k], kernels[k]
        residual(a, original)
        transport(b, original)
        for fn, block in ((residual, a), (transport, b)):
            for key, value in (("dataset", "0"*64), ("formal", True), ("selectEnd", 5001)):
                tests += reject(fn, block, original, [key], value)
        j = next(i for i, x in enumerate(a["trials"]) if "candidate" in x)
        fields = [(["candidate", "hits"], -1), (["residualGrowthR24", "parent"], "0"*64),
                  (["residualGrowthR24", "cut"], a["selectEnd"]), (["liveComparisons"], -10),
                  (["pairParent", "advantage"], not a["trials"][j]["pairParent"]["advantage"]),
                  (["pairFrequency", "commonActions"], -1), (["pairIntersection", "against"], "0"*64)]
        for path, value in fields:
            tests += reject(residual, a, original, ["trials", j]+path, value)
        j = next(i for i, x in enumerate(b["positions"]) if "candidate" in x)
        for path, value in [(["anchor"], 11), (["target"], 12), (["candidate", "coverage"], -1.),
                            (["beforeCalibration", "FROZEN"], -1.), (["pending"], 65), (["prefixCells"], 0)]:
            tests += reject(transport, b, original, ["positions", j]+path, value)
    print("Rejected", tests, "altered historical summaries")


if __name__ == "__main__":
    main()
