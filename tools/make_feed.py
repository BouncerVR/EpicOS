#!/usr/bin/env python3
"""Stages a release for the update feed.

Reads the version out of build.sh, copies the built APK into site/public and
rewrites latest.json to advertise it. Run it after ./build.sh, then deploy the
site folder. Usage: python3 tools/make_feed.py ["release notes"]
"""
import hashlib
import json
import os
import re
import shutil
import sys

HERE = os.path.dirname(os.path.abspath(__file__))
ROOT = os.path.join(HERE, "..")
SITE = os.path.join(ROOT, "site", "public")
FEED_BASE = "https://site-c0714dc1eddf490f93214697617b6e06.freebuff.page"


def version() -> tuple:
    text = open(os.path.join(ROOT, "build.sh"), encoding="utf-8").read()
    name = re.search(r'VERSION_NAME="([^"]+)"', text).group(1)
    code = int(re.search(r'VERSION_CODE="(\d+)"', text).group(1))
    return name, code


def main() -> None:
    name, code = version()
    apk = os.path.join(ROOT, "dist", "EpicOS-%s.apk" % name)
    if not os.path.exists(apk):
        raise SystemExit("build it first: %s is missing" % apk)

    os.makedirs(SITE, exist_ok=True)
    for existing in os.listdir(SITE):
        if existing.startswith("EpicOS-") and existing.endswith(".apk"):
            os.remove(os.path.join(SITE, existing))
    shutil.copy2(apk, os.path.join(SITE, os.path.basename(apk)))

    notes = sys.argv[1] if len(sys.argv) > 1 else "Epic OS %s" % name
    with open(apk, "rb") as handle:
        digest = hashlib.sha256(handle.read()).hexdigest()

    feed = {
        "versionCode": code,
        "sha256": digest,
        "versionName": name,
        "url": "%s/%s" % (FEED_BASE, os.path.basename(apk)),
        "notes": notes,
    }
    with open(os.path.join(SITE, "latest.json"), "w", encoding="utf-8") as handle:
        json.dump(feed, handle, indent=2)
        handle.write("\n")
    print(json.dumps(feed, indent=2))
    print("\nstage deployed with: sites_deploy preview -> site/manifest.json")


if __name__ == "__main__":
    main()
