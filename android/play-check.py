#!/usr/bin/env python3
"""Play checks through the publisher service account. Never prints the token.

  python3 android/play-check.py                 track releases and crash/ANR issues (read only)
  python3 android/play-check.py share FILE.aab  private install link (internal app sharing, no release)
"""
import json, os, subprocess, sys, urllib.error, urllib.request

PKG = "com.elsewheremusic.app"
CFG = os.path.expanduser("~/.config/gcloud-elsewhere")
ENV = dict(os.environ, CLOUDSDK_CONFIG=CFG,
           GOOGLE_APPLICATION_CREDENTIALS=f"{CFG}/application_default_credentials.json")
API = "https://androidpublisher.googleapis.com"
PUB = f"{API}/androidpublisher/v3/applications/{PKG}"
REP = f"https://playdeveloperreporting.googleapis.com/v1beta1/apps/{PKG}"


def token_for(scope):
    r = subprocess.run(["gcloud", "auth", "application-default", "print-access-token", f"--scopes={scope}"],
                       env=ENV, capture_output=True, text=True)
    if r.returncode:
        raise SystemExit("Login failed: " + r.stderr.strip()[-300:])
    return r.stdout.strip()


def call(url, token, method="GET", data=None, ctype="application/json"):
    req = urllib.request.Request(url, method=method, data=data,
                                 headers={"Authorization": f"Bearer {token}", "Content-Type": ctype})
    with urllib.request.urlopen(req, timeout=300) as r:
        raw = r.read()
    return json.loads(raw) if raw else {}


def why(e):
    try:
        return f"{e.code} {json.load(e)['error']['message'][:300]}"
    except Exception:
        return str(e)


def tracks():
    t = token_for("https://www.googleapis.com/auth/androidpublisher")
    edit = call(f"{PUB}/edits", t, "POST", b"{}")["id"]
    try:
        for track in call(f"{PUB}/edits/{edit}/tracks", t).get("tracks", []):
            for r in track.get("releases", []):
                print(f"  {track['track']:<12} {r.get('name', '?'):<14} codes={r.get('versionCodes')} {r.get('status')}")
    finally:
        call(f"{PUB}/edits/{edit}", t, "DELETE")  # never committed


def issues():
    t = token_for("https://www.googleapis.com/auth/playdeveloperreporting")
    found = call(f"{REP}/errorIssues:search?pageSize=10", t).get("errorIssues", [])
    for i in found:
        print(f"  {i.get('type')} reports={i.get('errorReportCount')} users={i.get('distinctUsers')} {i.get('cause', '')[:120]}")
    if not found:
        print("  no crash or ANR issues returned")


def share(path):
    t = token_for("https://www.googleapis.com/auth/androidpublisher")
    with open(path, "rb") as f:
        data = f.read()
    url = f"{API}/upload/androidpublisher/v3/applications/internalappsharing/{PKG}/artifacts/bundle?uploadType=media"
    print("  link:", call(url, t, "POST", data, "application/octet-stream").get("downloadUrl"))


jobs = ([("Private link", lambda: share(sys.argv[2]))] if sys.argv[1:2] == ["share"]
        else [("Tracks", tracks), ("Crashes and ANRs", issues)])
for title, fn in jobs:
    print(title)
    try:
        fn()
    except urllib.error.HTTPError as e:
        print("  refused:", why(e))
