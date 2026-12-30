#!/usr/bin/env python3
"""Keeps one issue open while CI fails on master (#208).

The Master checks workflow runs this after each run of CI on a push to master, with
the JUnit reports of that run's test jobs downloaded into the directory given as the
argument, one directory per system (junit-Linux, junit-macOS, junit-Windows).

- CI failed and no issue is open: opens one that names the commit, the jobs and
  steps that failed and the tests that fail, and assigns it to ASSIGNEE.
- CI failed and the issue is open: comments with the steps and tests that this push
  made fail, apart from those that already failed; nothing when there are none.
- CI passed and the issue is open: comments and closes the issue.
- No job failed and one was cancelled, as when GitHub has no machine for it: does
  nothing, since such a run says nothing about the commit.

A step counts as failing until it runs and passes, and a test until a system where it
failed reports again. So when the build stops and no test runs, the tests that failed
before are not reported as new once it is repaired.

Nothing waits for this: it runs after CI, on its result. The body of the issue ends
with what fails, in an HTML comment that the next run reads.
"""

from __future__ import annotations

import collections
import json
import os
import re
import sys
import urllib.error
import urllib.parse
import urllib.request
import xml.etree.ElementTree as ET
from pathlib import Path

API = os.environ.get("GITHUB_API_URL", "https://api.github.com")
SERVER = os.environ.get("GITHUB_SERVER_URL", "https://github.com")
LABEL = "master-checks"
STATE = re.compile(r"<!-- master-checks (\{.*?\}) -->", re.S)
FAILED = {"failure", "timed_out"}
SYSTEMS = ["Linux", "macOS", "Windows"]
# Tests listed in an issue or a comment (the rest are counted), and remembered in it:
# with the longest names of the suite both fit in the 65,536 characters of a body.
LISTED = 100
REMEMBERED = 250
TAKES = "who updates the tests, or asks first where a failure looks unintended."


def call(method: str, path: str, body: dict | None = None) -> tuple[int, object]:
    """One request to GitHub's REST API, as (status, JSON or None)."""
    request = urllib.request.Request(
        API + path,
        method=method,
        data=None if body is None else json.dumps(body).encode(),
        headers={
            "Authorization": "Bearer " + os.environ["GITHUB_TOKEN"],
            "Accept": "application/vnd.github+json",
            "X-GitHub-Api-Version": "2022-11-28",
            "Content-Type": "application/json",
        },
    )
    try:
        with urllib.request.urlopen(request, timeout=60) as response:
            text = response.read().decode()
            return response.status, json.loads(text) if text else None
    except urllib.error.HTTPError as e:
        if e.code == 404:
            return 404, None
        raise RuntimeError(
            f"{method} {path}: HTTP {e.code} {e.read().decode()[:500]}"
        ) from e


def get(path: str) -> object:
    status, data = call("GET", path)
    if status != 200:
        raise RuntimeError(f"GET {path}: HTTP {status}")
    return data


def jobs_of(repo: str, run: dict) -> list[dict]:
    """The jobs of the run's latest attempt."""
    jobs: list[dict] = []
    page = 1
    while True:
        data = get(
            f"/repos/{repo}/actions/runs/{run['id']}/jobs?per_page=100&page={page}"
        )
        jobs += data["jobs"]
        if len(jobs) >= data["total_count"] or not data["jobs"]:
            return jobs
        page += 1


def steps_of(jobs: list[dict]) -> tuple[list[str], set[str]]:
    """The steps that failed and those that passed, each with its job."""
    failed: set[str] = set()
    passed: set[str] = set()
    for job in jobs:
        ended = [(s["name"], s.get("conclusion")) for s in job.get("steps") or []]
        if not any(conclusion in FAILED for _, conclusion in ended):
            ended.append(("the job itself", job.get("conclusion")))
        for step, conclusion in ended:
            if conclusion in FAILED:
                failed.add(f"{job['name']}: {step}")
            elif conclusion == "success":
                passed.add(f"{job['name']}: {step}")
    return sorted(failed, key=str.lower), passed - failed


def failing_tests(reports: Path) -> tuple[dict[str, dict], set[str]]:
    """The failing tests, by class and name, and the systems that sent reports.

    Of each test: how many times it fails, and where. JUnit's reports name a case of
    a parameterized test without its method, so a class can report a name more than
    once: ExpContractTest fails three times as "[104] PragmaExpMatch".
    """
    tests: dict[str, dict] = {}
    reported: set[str] = set()
    for directory in sorted(p for p in reports.glob("junit-*") if p.is_dir()):
        system = directory.name[len("junit-") :]
        times: collections.Counter[str] = collections.Counter()
        for report in sorted(directory.rglob("*.xml")):
            reported.add(system)
            for case in ET.parse(report).getroot().iter("testcase"):
                if case.find("failure") is not None or case.find("error") is not None:
                    times[f"{case.get('classname')} > {case.get('name')}"] += 1
        for name, n in times.items():
            test = tests.setdefault(name, {"times": 0, "systems": []})
            test["times"] = max(test["times"], n)
            test["systems"].append(system)
    for test in tests.values():
        test["systems"].sort(
            key=lambda s: (SYSTEMS.index(s) if s in SYSTEMS else len(SYSTEMS), s)
        )
    return dict(sorted(tests.items())), reported


def cases(tests: dict[str, dict]) -> int:
    return sum(test["times"] for test in tests.values())


def tests_list(tests: dict[str, dict]) -> str:
    lines = []
    for name, test in list(tests.items())[:LISTED]:
        times = f" ({test['times']} times)" if test["times"] > 1 else ""
        lines.append(f"- `{name}`{times}: {', '.join(test['systems'])}")
    if len(tests) > LISTED:
        lines.append(f"- and {len(tests) - LISTED} more, in the run's test reports")
    return "\n".join(lines)


def what_failed(steps: list[str], tests: dict[str, dict]) -> str:
    parts = []
    if steps:
        parts.append("**Jobs and steps**\n\n" + "\n".join(f"- {s}" for s in steps))
    if tests:
        parts.append(f"**Tests** ({cases(tests)})\n\n" + tests_list(tests))
    return "\n\n".join(parts)


def tests_now(tests: dict[str, dict], reported: set[str]) -> str:
    """How many tests fail in this run, or that it has no reports."""
    if not reported:
        return "This run has no test reports."
    n = cases(tests)
    return f"{n} test{'' if n == 1 else 's'} fail{'s' if n == 1 else ''} in this run."


def commit_of(run: dict) -> str:
    title = (run.get("head_commit") or {}).get("message", "").split("\n")[0]
    return f"`{run['head_sha'][:7]}` ({title})" if title else f"`{run['head_sha'][:7]}`"


def run_link(run: dict) -> str:
    return f"[CI #{run['run_number']}]({run['html_url']})"


def state_of(issue: dict) -> dict:
    found = STATE.search(issue.get("body") or "")
    try:
        return json.loads(found.group(1)) if found else {}
    except json.JSONDecodeError:
        return {}


def with_state(body: str, run: dict, steps: list[str], tests: dict[str, dict]) -> str:
    state = {
        "run": [run["run_number"], run.get("run_attempt", 1)],
        "steps": steps,
        "tests": dict(list(tests.items())[:REMEMBERED]),
    }
    # A name with "-->" in it would end the comment early.
    kept = json.dumps(state).replace(">", "\\u003e")
    mark = f"<!-- master-checks {kept} -->"
    return (
        STATE.sub(lambda _: mark, body) if STATE.search(body) else f"{body}\n\n{mark}"
    )


def seen(state: dict, run: dict) -> bool:
    """Whether the issue already reflects this run or a later one."""
    last = state.get("run") or [0, 0]
    return (run["run_number"], run.get("run_attempt", 1)) <= tuple(last)


def open_issue(repo: str) -> dict | None:
    query = urllib.parse.urlencode({"state": "open", "labels": LABEL, "per_page": 100})
    issues = [
        i
        for i in get(f"/repos/{repo}/issues?{query}")
        if STATE.search(i.get("body") or "")
    ]
    return min(issues, key=lambda i: i["number"]) if issues else None


def passed_since(repo: str, run: dict) -> bool:
    """Whether a later run of CI on a push to master has already passed."""
    query = urllib.parse.urlencode(
        {"branch": "master", "event": "push", "status": "success", "per_page": 1}
    )
    later = get(f"/repos/{repo}/actions/workflows/{run['workflow_id']}/runs?{query}")[
        "workflow_runs"
    ]
    return bool(later) and later[0]["run_number"] > run["run_number"]


def ensure_label(repo: str) -> None:
    if call("GET", f"/repos/{repo}/labels/{LABEL}")[0] == 404:
        call(
            "POST",
            f"/repos/{repo}/labels",
            {"name": LABEL, "color": "d73a4a", "description": "CI fails on master"},
        )


def assignable(repo: str, login: str) -> bool:
    return bool(login) and call("GET", f"/repos/{repo}/assignees/{login}")[0] == 204


def main() -> int:
    repo = os.environ["GITHUB_REPOSITORY"]
    login = os.environ.get("ASSIGNEE", "")
    reports = Path(sys.argv[1] if len(sys.argv) > 1 else "junit")
    run = get(f"/repos/{repo}/actions/runs/{os.environ['RUN_ID']}")
    jobs = jobs_of(repo, run)
    conclusions = {job.get("conclusion") for job in jobs}
    issue = open_issue(repo)
    seen_jobs = ", ".join(sorted(map(str, conclusions)))
    print(f"CI #{run['run_number']} on {run['head_sha'][:7]}: jobs {seen_jobs}")

    if conclusions & FAILED:
        steps, passed = steps_of(jobs)
        tests, reported = failing_tests(reports)
        if issue is None:
            if passed_since(repo, run):
                print("A later run of CI on master has passed; nothing to open.")
                return 0
            ensure_label(repo)
            who = login if assignable(repo, login) else ""
            note = (
                f"Assigned to {login}, {TAKES}"
                if who
                else (f"For @{login}, {TAKES}" if login else "")
            )
            body = "\n\n".join(
                part
                for part in [
                    f"CI fails on master since {commit_of(run)}, in {run_link(run)}.",
                    what_failed(steps, tests),
                    "" if reported else tests_now(tests, reported),
                    note,
                    "Each later push that makes something else fail adds a comment "
                    "here. The issue closes when CI passes on master again. "
                    "Opened by the Master checks workflow (#208).",
                ]
                if part
            )
            data = {
                "title": f"CI fails on master since {run['head_sha'][:7]}",
                "labels": [LABEL],
            }
            data["body"] = with_state(body, run, steps, tests)
            if who:
                data["assignees"] = [who]
            _, created = call("POST", f"/repos/{repo}/issues", data)
            print(f"Opened #{created['number']}.")
            return 0
        state = state_of(issue)
        if seen(state, run):
            print(
                f"#{issue['number']} already reflects CI #{run['run_number']} or later."
            )
            return 0
        known_steps, known_tests = state.get("steps") or [], state.get("tests") or {}
        new_steps = [s for s in steps if s not in known_steps]
        new_tests = {
            name: test
            for name, test in tests.items()
            if test["times"] > known_tests.get(name, {"times": 0})["times"]
        }
        if len(known_tests) >= REMEMBERED:
            new_tests = {}  # more fail than the issue remembers: any may be an old one
        if new_steps or new_tests:
            comment = "\n\n".join(
                [
                    f"{commit_of(run)}, in {run_link(run)}, made these fail as well:",
                    what_failed(new_steps, new_tests),
                    tests_now(tests, reported),
                ]
            )
            call(
                "POST",
                f"/repos/{repo}/issues/{issue['number']}/comments",
                {"body": comment},
            )
            print(f"Commented on #{issue['number']}.")
        else:
            print(f"Nothing new fails; #{issue['number']} left as it is.")
        # Still failing, for all this run shows: steps that did not run, and tests
        # that failed only on systems that sent no reports.
        steps = sorted({*steps, *known_steps} - passed, key=str.lower)
        silent = {
            name: test
            for name, test in known_tests.items()
            if not reported & set(test["systems"])
        }
        call(
            "PATCH",
            f"/repos/{repo}/issues/{issue['number']}",
            {"body": with_state(issue["body"], run, steps, {**silent, **tests})},
        )
        return 0

    if run.get("conclusion") != "success" or conclusions - {
        "success",
        "skipped",
        "neutral",
    }:
        print(
            "No job failed and the run did not pass (a job was cancelled): no change."
        )
        return 0
    if issue is None:
        print("CI passed and no issue is open.")
        return 0
    if seen(state_of(issue), run):
        print(f"#{issue['number']} already reflects a later run.")
        return 0
    call(
        "POST",
        f"/repos/{repo}/issues/{issue['number']}/comments",
        {"body": f"CI passes on master again at {commit_of(run)}, in {run_link(run)}."},
    )
    call(
        "PATCH",
        f"/repos/{repo}/issues/{issue['number']}",
        {"state": "closed", "state_reason": "completed"},
    )
    print(f"Closed #{issue['number']}.")
    return 0


if __name__ == "__main__":
    sys.exit(main())
