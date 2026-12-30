"""Check an OpenAPI file, and optionally compare it with the spec exported from the running app.

Usage:
    python scripts/check-spec.py docs/openapi.yaml
    python scripts/check-spec.py docs/openapi.yaml backend/target/openapi.generated.yaml

Needs PyYAML (pip install pyyaml). Exit code 1 when something is wrong.
"""
import re
import sys

import yaml

METHODS = ("get", "post", "put", "delete", "patch")


def load(path):
    with open(path, encoding="utf-8") as handle:
        text = handle.read()
    return yaml.safe_load(text), text


def operations(spec):
    return {(path, method): op.get("operationId")
            for path, item in spec["paths"].items() for method, op in item.items() if method in METHODS}


def main(argv):
    if len(argv) < 2:
        print(__doc__)
        return 2
    spec, text = load(argv[1])
    schemas = set(spec["components"]["schemas"])
    missing = sorted({ref for ref in re.findall(r"#/components/schemas/(\w+)", text) if ref not in schemas})
    ops = operations(spec)
    ids = list(ops.values())
    duplicates = sorted({i for i in ids if ids.count(i) > 1})
    print(f"paths: {len(spec['paths'])}  operations: {len(ops)}  schemas: {len(schemas)}")
    print("unresolved refs:", missing or "none")
    print("duplicate operationIds:", duplicates or "none")
    ok = not missing and not duplicates

    if len(argv) > 2:
        other, _ = load(argv[2])
        other_ops = operations(other)
        only_hand = sorted(set(ops) - set(other_ops))
        only_gen = sorted(set(other_ops) - set(ops))
        id_diffs = [(k, ops[k], other_ops[k]) for k in ops if k in other_ops and ops[k] != other_ops[k]]
        schemas_other = other["components"]["schemas"]
        prop_diffs = []
        for name in sorted(schemas & set(schemas_other)):
            a = set(spec["components"]["schemas"][name].get("properties", {}))
            b = set(schemas_other[name].get("properties", {}))
            if a != b:
                prop_diffs.append((name, sorted(a ^ b)))
        print("only in", argv[1], ":", only_hand or "none")
        print("only in", argv[2], ":", only_gen or "none")
        print("operationId differences:", id_diffs or "none")
        print("schemas only in first:", sorted(schemas - set(schemas_other)) or "none")
        print("schemas only in second:", sorted(set(schemas_other) - schemas) or "none")
        print("property differences:", prop_diffs or "none")
        ok = ok and not (only_hand or only_gen or id_diffs or prop_diffs)

    print("RESULT:", "OK" if ok else "PROBLEMS FOUND")
    return 0 if ok else 1


if __name__ == "__main__":
    sys.exit(main(sys.argv))
