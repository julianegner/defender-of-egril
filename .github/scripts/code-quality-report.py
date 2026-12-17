#!/usr/bin/env python3
"""Builds the issue body for unused-code findings from Qodana and Detekt SARIF reports.

Writes the Markdown body to --out and the total number of unused-code findings
to the GITHUB_OUTPUT file (if set), so the workflow can skip issue creation
when there is nothing to do.
"""
import argparse
import collections
import json
import os
import sys

QODANA_UNUSED_RULES = {
    "UnusedSymbol",
    "UnusedVariable",
    "UnusedReceiverParameter",
    "VariableNeverRead",
    "AssignedValueIsNeverRead",
}
QODANA_IMPORT_RULE = "KotlinUnusedImport"
DETEKT_RULE_PREFIX = "detekt.style.Unused"
MAX_BODY_CHARS = 60000
SOURCE_PREFIXES = ("frontend/composeApp/src/commonMain/kotlin/", "commonMain/kotlin/")


def load_results(path):
    if not path or not os.path.isfile(path):
        return None
    with open(path, encoding="utf-8") as f:
        data = json.load(f)
    return [r for run in data.get("runs", []) for r in run.get("results", [])]


def location(result):
    loc = result.get("locations", [{}])[0].get("physicalLocation", {})
    uri = loc.get("artifactLocation", {}).get("uri", "?")
    line = loc.get("region", {}).get("startLine", "?")
    for prefix in SOURCE_PREFIXES:
        if uri.startswith(prefix):
            uri = uri[len(prefix):]
            break
    return uri, line


def short_path(uri):
    return uri.replace("frontend/composeApp/src/", "")


def main():
    parser = argparse.ArgumentParser()
    parser.add_argument("--qodana", help="path to qodana.sarif.json")
    parser.add_argument("--detekt", help="path to detekt.sarif")
    parser.add_argument("--run-url", required=True)
    parser.add_argument("--out", required=True)
    args = parser.parse_args()

    qodana = load_results(args.qodana)
    detekt = load_results(args.detekt)
    if qodana is None:
        print("::warning::Qodana SARIF report not found; reporting without Qodana results.")
        qodana = []
    if detekt is None:
        print("::warning::Detekt SARIF report not found; reporting without Detekt results.")
        detekt = []

    qodana_unused = [r for r in qodana if r.get("ruleId") in QODANA_UNUSED_RULES]
    qodana_imports = [r for r in qodana if r.get("ruleId") == QODANA_IMPORT_RULE]
    detekt_unused = [r for r in detekt if r.get("ruleId", "").startswith(DETEKT_RULE_PREFIX)]
    detekt_by_rule = collections.Counter(r["ruleId"] for r in detekt_unused)
    total = len(qodana_unused) + len(qodana_imports) + len(detekt_unused)

    lines = [
        "## Automated unused-code scan",
        "",
        f"Source: [workflow run]({args.run_url}) (Detekt + Qodana). Results are also listed under Security → Code scanning (categories `detekt` and `qodana`).",
        "",
        "### Summary",
        "",
        f"- Qodana: {len(qodana_unused)} unused symbols, variables, receivers or assignments; {len(qodana_imports)} unused imports",
        f"- Detekt: {len(detekt_unused)} findings ("
        + ", ".join(f"{rule.replace(DETEKT_RULE_PREFIX, 'Unused')}: {count}" for rule, count in sorted(detekt_by_rule.items()))
        + ")",
        "",
        "### Instructions for the coding agent",
        "",
        "1. Reproduce the findings: `./gradlew detekt --no-daemon` and the Qodana run (`docker run jetbrains/qodana-jvm-community:2026.3`). Reports: `build/reports/detekt/detekt.sarif` and `qodana.sarif.json`.",
        "2. Remove unused imports first. This is mechanical and low risk.",
        "3. Work through the remaining checklist items. Before deleting anything, check that it is not used from platform source sets (`iosMain`, `androidMain`, `desktopMain`, `wasmJsMain`), from Swift code (`frontend/iosApp`, e.g. `MainViewController`), or via reflection or serialization.",
        "4. Unused parameters and receivers: keep them if they are part of a callback, interface, or Compose signature that must stay stable.",
        "5. Do not change behavior. Only remove code; do not refactor.",
        "6. Run `./gradlew test` and make sure `./gradlew detekt` does not report new findings.",
        "7. Split the work into several PRs by area if useful, and reference this issue in each PR.",
        "",
    ]

    if qodana_unused:
        lines += ["### Checklist: Qodana unused symbols, variables, receivers and assignments", ""]
        for r in sorted(qodana_unused, key=lambda r: (location(r)[0], int(location(r)[1]) if str(location(r)[1]).isdigit() else 0)):
            uri, line = location(r)
            lines.append(f"- [ ] `{short_path(uri)}:{line}` ({r['ruleId']}): {r.get('message', {}).get('text', '')}")
        lines.append("")

    per_file = collections.Counter()
    for r in qodana_imports + detekt_unused:
        if r.get("ruleId") in (QODANA_IMPORT_RULE,) or r.get("ruleId", "").endswith("UnusedImports"):
            per_file[location(r)[0]] += 1
    if per_file:
        lines += [
            "### Checklist: unused imports per file",
            "",
            "Counts are approximate: Qodana and Detekt report the same imports.",
            "",
        ]
        for uri, count in sorted(per_file.items()):
            lines.append(f"- [ ] `{short_path(uri)}` ({count})")
        lines.append("")

    detekt_other = [r for r in detekt_unused if not r.get("ruleId", "").endswith("UnusedImports")]
    if detekt_other:
        lines += ["### Checklist: Detekt unused parameters and members", ""]
        for r in sorted(detekt_other, key=lambda r: (location(r)[0], str(location(r)[1]))):
            uri, line = location(r)
            lines.append(f"- [ ] `{short_path(uri)}:{line}` ({r['ruleId'].replace(DETEKT_RULE_PREFIX, 'Unused')}): {r.get('message', {}).get('text', '')}")
        lines.append("")

    # GitHub limits issue bodies to 65536 characters; keep well below that.
    body = "\n".join(lines) + "\n"
    if len(body) > MAX_BODY_CHARS:
        cut = body.rfind("\n", 0, MAX_BODY_CHARS)
        body = body[:cut] + (
            "\n\n> The list was truncated to fit the GitHub issue size limit. "
            "All findings are listed under Security → Code scanning (categories `detekt` and `qodana`)."
            "\n"
        )
    with open(args.out, "w", encoding="utf-8") as f:
        f.write(body)

    print(f"Total unused-code findings: {total}")
    output_file = os.environ.get("GITHUB_OUTPUT")
    if output_file:
        with open(output_file, "a", encoding="utf-8") as f:
            f.write(f"count={total}\n")
    return 0


if __name__ == "__main__":
    sys.exit(main())
