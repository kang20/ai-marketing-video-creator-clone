import argparse
import json
import pathlib
import re
import sys

NEXT = pathlib.Path(__file__).resolve().parent.parent
REQUIREMENTS = NEXT.parent / "docs" / "requirements"
VERIFICATION_LINE = re.compile(r"^- \\?\(([a-z]+-\d{3})\\?\) \\?\[(성공|실패)\\?\] (.+)$")
ANNOTATION = re.compile(r"@Verification\((.*?)\)\s*\n")
ID = re.compile(r'"([a-z]+-\d{3})"')
METHOD = re.compile(r"\bvoid\s+(\w+)\s*\(")


def verifications(domain):
    path = REQUIREMENTS / f"{domain}.md"
    found = []
    errors = []
    section = None
    in_verification = False
    sections_without = []
    has_verification = False
    in_code = False
    for number, raw in enumerate(path.read_text(encoding="utf-8").splitlines(), 1):
        if raw.lstrip().startswith("```"):
            in_code = not in_code
            continue
        if in_code:
            continue
        if raw.startswith("## ") or raw.startswith("### "):
            if section and not has_verification:
                sections_without.append(section)
            section = raw[4:].strip() if raw.startswith("### ") else None
            in_verification = False
            has_verification = False
            continue
        if raw.startswith("#### "):
            in_verification = raw.strip() == "#### 검증"
            has_verification = has_verification or in_verification
            continue
        if not in_verification or not raw.startswith("- "):
            continue
        match = VERIFICATION_LINE.match(raw)
        if not match or not match.group(1).startswith(f"{domain}-"):
            errors.append(f"{path.name}:{number} 형식이 다르다 — {raw}")
            continue
        found.append((section, match.group(1), match.group(2), match.group(3)))
    if section and not has_verification:
        sections_without.append(section)
    seen = set()
    for _, vid, _, _ in found:
        if vid in seen:
            errors.append(f"{vid} 가 두 번 나온다")
        seen.add(vid)
    return found, sections_without, errors


def annotations(domain):
    found = {}
    for path in NEXT.glob("**/src/test*/**/*.java"):
        source = path.read_text(encoding="utf-8")
        for match in ANNOTATION.finditer(source):
            method = METHOD.search(source, match.end())
            where = f"{path.stem}.{method.group(1) if method else '?'}"
            for vid in ID.findall(match.group(1)):
                if vid.startswith(f"{domain}-"):
                    found.setdefault(vid, []).append(where)
    return found


def main():
    parser = argparse.ArgumentParser(description="요구 분석서의 검증 번호와 테스트의 @Verification 을 대조한다")
    parser.add_argument("domain")
    parser.add_argument("--verbose", "-v", action="store_true", help="덮인 검증과 테스트도 보인다")
    parser.add_argument("--strict", action="store_true", help="테스트 없는 검증이 있으면 실패한다")
    parser.add_argument("--json", action="store_true", help="에이전트용 JSON 으로 출력한다")
    args = parser.parse_args()
    sys.stdout.reconfigure(encoding="utf-8")

    items, sections_without, errors = verifications(args.domain)
    covered = annotations(args.domain)
    known = {vid for _, vid, _, _ in items}

    strays = {vid: where for vid, where in covered.items() if vid not in known}
    if args.json:
        report = {
            "domain": args.domain,
            "verifications": [
                {"id": vid, "section": section, "kind": kind, "text": text, "tests": covered.get(vid, [])}
                for section, vid, kind, text in items
            ],
            "uncovered": [vid for _, vid, _, _ in items if not covered.get(vid)],
            "strays": strays,
            "sectionsWithoutVerification": sections_without,
            "errors": errors,
        }
        print(json.dumps(report, ensure_ascii=False, indent=2))
        failed = strays or errors or (args.strict and report["uncovered"])
        sys.exit(1 if failed else 0)

    uncovered = 0
    current = None
    for section, vid, kind, text in items:
        tests = covered.get(vid, [])
        if not tests:
            uncovered += 1
        if not tests or args.verbose:
            if section != current:
                print(f"\n### {section}")
                current = section
            print(f"  {'✔' if tests else '✖'} {vid} [{kind}] {text}")
            if args.verbose:
                for test in tests:
                    print(f"      └ {test}")

    if strays:
        print("\n### 요구 분석서에 없는 검증 번호")
        for vid, where in sorted(strays.items()):
            print(f"  ? {vid} — {', '.join(where)}")
    if sections_without:
        print("\n### 검증 절이 없는 요구")
        for section in sections_without:
            print(f"  - {section}")
    for error in errors:
        print(f"  ! {error}")

    success = sum(1 for _, _, kind, _ in items if kind == "성공")
    print(f"\n{args.domain}: 검증 {len(items)}건 (성공 {success} · 실패 {len(items) - success})"
        f" · 테스트 있음 {len(items) - uncovered} · 없음 {uncovered}"
        f" · 어긋난 번호 {len(strays)} · 형식 오류 {len(errors)}")
    failed = strays or errors or (args.strict and uncovered)
    sys.exit(1 if failed else 0)


if __name__ == "__main__":
    main()
