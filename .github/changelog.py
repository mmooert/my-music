"""Builds the app's changelog from the git history: what each version added.
Output (newest first):
@48 3.7.1
- line
"""
import re, subprocess, sys

def git(*a):
    return subprocess.run(["git", *a], capture_output=True, text=True).stdout

versions = {}  # code -> [name, [lines]]
order = []
for sha in git("log", "--reverse", "--format=%H").split():
    gradle = git("show", f"{sha}:app/build.gradle")
    mc = re.search(r"versionCode\s+(\d+)", gradle)
    mn = re.search(r'versionName\s+"([^"]+)"', gradle)
    if not mc:
        continue
    code, name = int(mc.group(1)), mn.group(1) if mn else "?"
    body = git("log", "-1", "--format=%B", sha)
    lines = [l.strip() for l in body.splitlines()]
    bullets = [l for l in lines if l.startswith("- ") and not l.lower().startswith("- version")]
    if not bullets and lines:
        bullets = ["- " + lines[0]]
    if code not in versions:
        versions[code] = [name, []]
        order.append(code)
    versions[code][0] = name
    for b in bullets:
        if b not in versions[code][1]:
            versions[code][1].append(b)

out = []
for code in sorted(order, reverse=True)[:60]:
    name, bullets = versions[code]
    out.append(f"@{code} {name}")
    out.extend(bullets)
sys.stdout.write("\n".join(out) + "\n")
