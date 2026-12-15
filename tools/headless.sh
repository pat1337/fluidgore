#!/usr/bin/env bash
# The game test on a virtual display of its own, so it runs without a monitor, over SSH, or while the screen sleeps.
# Run from the project folder; every argument goes to Gradle:
#
#   tools/headless.sh -PonlyTests=bloodMarks
#   tools/headless.sh -Plive            # a live session; drive it with java tools/Live.java from another terminal
#
# It starts a virtual KWin (Wayland) display, runs ./gradlew runClientGameTest on it, and closes the display when
# Gradle exits, returning Gradle's exit code. KWin's log goes to build/headless/kwin.log.
#
# Settings (environment): JAVA_HOME (a JDK 25 with javac; default ~/.jdks/jdk-25.0.5+8 when unset),
# HEADLESS_SIZE (default 1280x720).
set -euo pipefail

if [ "$(id -u)" = 0 ]; then
	echo "Run this as the project's owner, not root: root would leave files in build/ that Gradle cannot replace later." >&2
	exit 2
fi
if [ ! -x ./gradlew ]; then
	echo "Run this from the project folder." >&2
	exit 2
fi

export XDG_RUNTIME_DIR="${XDG_RUNTIME_DIR:-/run/user/$(id -u)}"
if [ -z "${JAVA_HOME:-}" ] && [ -d "$HOME/.jdks/jdk-25.0.5+8" ]; then
	export JAVA_HOME="$HOME/.jdks/jdk-25.0.5+8"
fi
size="${HEADLESS_SIZE:-1280x720}"
socket="wayland-fluidgore-$$"
mkdir -p build/headless

env -u DISPLAY WAYLAND_DISPLAY= kwin_wayland --virtual --socket "$socket" \
	--width "${size%x*}" --height "${size#*x}" --no-lockscreen --no-global-shortcuts \
	>build/headless/kwin.log 2>&1 &
kwin=$!
trap 'kill "$kwin" 2>/dev/null; wait "$kwin" 2>/dev/null || true' EXIT INT TERM

for _ in $(seq 40); do
	[ -S "$XDG_RUNTIME_DIR/$socket" ] && break
	if ! kill -0 "$kwin" 2>/dev/null; then
		echo "The virtual display did not start; see build/headless/kwin.log." >&2
		exit 1
	fi
	sleep 0.25
done
[ -S "$XDG_RUNTIME_DIR/$socket" ] || { echo "The virtual display did not open its socket in 10 s." >&2; exit 1; }
echo "Virtual display $socket ($size) up; running the game test."

unset DISPLAY
WAYLAND_DISPLAY="$socket" SDL_VIDEO_DRIVER=wayland ./gradlew runClientGameTest "$@"
