#!/usr/bin/env bash
set -euo pipefail
cd "$(dirname "$(realpath "$0")")"
case "${1:-}" in
    verify|assemble-debug) target=android-builder; cached=1d33aeb70689a340edeafae8166ec85f29636a4d4d2cc58a8dd19e49803b981d ;;
    instrumented-test) target=android-emulator; cached=3a4b8ffd2f0f29935127e54792eaffd23164a8f77c76de8ade0ffdee913b4c3d ;;
    *) echo "Usage: ./build_android.sh {verify|assemble-debug|instrumented-test}" >&2; exit 2 ;;
esac
[[ $# == 1 ]]
mkdir -p build/android/{cache,project} dist/android/debug
state="${XDG_STATE_HOME:-$HOME/.local/state}/market-viewer/android"
mkdir -p -m 700 "$state"
exec 9>"$state/build.lock"
flock 9
image="momento-android-toolchain:$target-$cached"
if ! docker image inspect "$image" >/dev/null 2>&1; then
    image="market-viewer-toolchain:$target"
    docker build --target "$target" -f docker/Dockerfile.android -t "$image" .
fi
devices=()
if [[ $1 == instrumented-test ]]; then
    [[ -c /dev/kvm ]] || { echo "The emulator needs /dev/kvm." >&2; exit 1; }
    devices+=(--device /dev/kvm --group-add "$(stat -c %g /dev/kvm)")
fi
container="market-viewer-build-$$"
trap 'docker rm -f "$container" >/dev/null 2>&1 || true' EXIT
trap 'exit 130' INT
trap 'exit 143' TERM
docker run --rm --name "$container" --init "${devices[@]}" \
    -u "$(id -u):$(id -g)" -e HOME=/state -e GRADLE_USER_HOME=/cache/gradle \
    -v "$PWD:/workspace:ro" -v "$PWD/build/android:/build" \
    -v "$PWD/build/android/cache:/cache" -v "$state:/state" -v "$PWD/dist/android:/dist" \
    -w /workspace/src/android --entrypoint bash "$image" /workspace/docker/entrypoint_android.sh "$1"
