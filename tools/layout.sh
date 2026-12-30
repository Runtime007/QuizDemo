#!/bin/sh
# Change only the debug app's private layout override. ADB honors ANDROID_SERIAL.
set -eu
cd "$(dirname "$0")"
case "${1:-}" in
    demo)
        adb shell -T "run-as dev.pokeatlas sh -c 'mkdir -p files && cat > files/atlas-layout.tmp && mv files/atlas-layout.tmp files/atlas-layout.json'" < layouts/demo.json
        ;;
    reset)
        adb shell run-as dev.pokeatlas rm -f files/atlas-layout.json
        ;;
    *)
        echo "Usage: $0 demo|reset" >&2
        exit 2
        ;;
esac
adb shell am force-stop dev.pokeatlas
adb shell am start -W -n dev.pokeatlas/.MainActivity
