"""Create a fresh iPhone for the host tests and print only its UDID to stdout."""

import json
import subprocess
import sys


def major_minor(version):
    major, _, minor = version.partition(".")
    return int(major), int(minor.split(".")[0] or 0)


def select_iphone(runtimes, sdk):
    for runtime in sorted(runtimes, key=lambda r: major_minor(r["version"]), reverse=True):
        if not runtime["identifier"].startswith("com.apple.CoreSimulator.SimRuntime.iOS-"):
            continue
        if not runtime.get("isAvailable") or not (26, 0) <= major_minor(runtime["version"]) <= major_minor(sdk):
            continue
        for device in runtime.get("supportedDeviceTypes", []):
            if device["name"].startswith("iPhone"):
                return device["identifier"], runtime["identifier"]
    raise SystemExit(f"No installed iOS 26+ iPhone runtime compatible with the selected simulator SDK ({sdk})")


def main():
    sdk = subprocess.check_output(["xcrun", "--sdk", "iphonesimulator", "--show-sdk-version"], text=True).strip()
    runtimes = json.loads(subprocess.check_output(["xcrun", "simctl", "list", "runtimes", "-j"]))["runtimes"]
    device, runtime = select_iphone(runtimes, sdk)
    print(f"Creating test simulator: {device}, {runtime}", file=sys.stderr)
    subprocess.run(["xcrun", "simctl", "create", "Trail Sense CI", device, runtime], check=True)


if __name__ == "__main__":
    main()
