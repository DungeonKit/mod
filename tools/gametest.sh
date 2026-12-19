#!/usr/bin/env bash
# Starts the real game with the mod and saves screenshots to build/run/clientGameTest/screenshots (src/gametest).
#   tools/gametest.sh [all|run|screens|fresh]   run: two staged floor 7 runs, screens: /dk and /dk gui (all: both);
#   fresh (alone): a never-touched config, every stage of a run in each theme at GUI scales 4 and 2 (docs/DEFAULTS.md)
# Nothing shows on the desktop: SDL draws off screen, and Mesa's software renderer keeps it off the real GPU, which once
# reported a lost device here. No network (only loopback), no account, no sound. The game gets 10 minutes (fresh plays four themes; screens stages every themed screen in each theme) and ends with this
# script, whatever happens.
set -eu
part="${1:-all}"
case "$part" in all|run|screens|fresh) ;; *) echo "usage: $0 [all|run|screens|fresh]" >&2; exit 2 ;; esac
cd "$(dirname "$0")/.."
# One game test at a time on this machine (for example from several checkouts): parallel runs share the CPU and miss their timeouts.
exec 9>/tmp/dungeonkit-gametest.lock
flock 9
export JAVA_HOME="${JAVA_HOME:-$HOME/.local/opt/jdk-25.0.5.1+2}"
./gradlew --offline --console=plain prepareClientGameTest </dev/null
# Vulkan, not OpenGL: Mesa's software OpenGL crashes when SDL loads it off screen (25.0.7).
vk=/usr/share/vulkan/icd.d/lvp_icd.json
[[ -f $vk ]] || { echo "No software Vulkan here ($vk, package mesa-vulkan-drivers)" >&2; exit 1; }
args="$PWD/build/gametest/launch.args"
rm -rf build/run/clientGameTest
mkdir -p build/run/clientGameTest
cd build/run/clientGameTest
ulimit -c 0
# Own user, network and process namespace: --keep-caps is for "lo" only, and --kill-child takes the game along.
env -u DISPLAY -u WAYLAND_DISPLAY SDL_VIDEO_DRIVER=offscreen ALSOFT_DRIVERS=null LP_NUM_THREADS=6 \
	LIBGL_ALWAYS_SOFTWARE=1 VK_DRIVER_FILES="$vk" \
	nice timeout --kill-after=10 600 \
	unshare --map-current-user --keep-caps --net --pid --fork --kill-child --mount-proc \
	sh -c 'ip link set lo up && exec "$0" "$@"' "$JAVA_HOME/bin/java" "-Ddungeonkit.gametest=$part" "@$args" --graphicsBackend VULKAN </dev/null

# The game can end with 0 although the test failed: only the test's own file counts.
[[ -f passed ]] || { echo "The game test did not pass, see build/run/clientGameTest/logs/latest.log" >&2; exit 1; }
grep -q 'Using graphics device: llvmpipe' logs/latest.log || { echo "Passed, but not on the software renderer: check the script" >&2; exit 1; }
echo "Passed. Pictures: build/run/clientGameTest/screenshots"
