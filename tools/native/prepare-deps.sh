#!/usr/bin/env bash
# Fetch the exact third-party revisions used by .github/workflows/android-build.yml.
# FEX may be a true Git submodule (mode 160000) or a vendored source snapshot.
# The Stage 7.4 GitHub-ready package tracks external/fex as ordinary source files.
set -euo pipefail

here=$(cd "$(dirname "$0")/../.." && pwd)
DEPS=${1:-${NC_DEPS:-$here/native-deps}}
HAKUX_FEX_DIR=${HAKUX_FEX_DIR:-$here/external/fex}
mkdir -p "$DEPS"
command -v git >/dev/null 2>&1 || { echo "prepare-deps: git is required" >&2; exit 1; }

clone_at() {
  local url=$1 dest=$2 rev=$3
  if [ -d "$dest/.git" ]; then
    echo "==> Updating $(basename "$dest") to $rev"
    git -C "$dest" fetch --tags origin
  else
    if [ -e "$dest" ] && [ -n "$(find "$dest" -mindepth 1 -maxdepth 1 -print -quit 2>/dev/null)" ]; then
      echo "prepare-deps: refusing to replace non-Git directory: $dest" >&2
      exit 1
    fi
    echo "==> Cloning $(basename "$dest")"
    git clone "$url" "$dest"
  fi
  # Some pinned revisions are commit IDs that are not advertised by a tag.
  # Ask the remote for the exact object before checkout, but keep the script
  # idempotent if the server refuses a redundant SHA fetch.
  git -C "$dest" fetch origin "$rev" 2>/dev/null || true
  git -C "$dest" checkout --detach "$rev"
}

clone_at https://github.com/zeux/volk.git "$DEPS/volk" 1.4.304
clone_at https://github.com/KhronosGroup/glslang.git "$DEPS/glslang" 16.1.0
clone_at https://github.com/KhronosGroup/SPIRV-Reflect.git "$DEPS/spirv_reflect" vulkan-sdk-1.4.328.0
clone_at https://github.com/GPUOpen-LibrariesAndSDKs/VulkanMemoryAllocator.git "$DEPS/vma" v3.3.0
clone_at https://github.com/libsdl-org/SDL.git "$DEPS/SDL3" release-3.4.18

ADRENO="$DEPS/adrenotools"
if [ -d "$ADRENO/.git" ]; then
  git -C "$ADRENO" fetch --tags origin
else
  if [ -e "$ADRENO" ] && [ -n "$(find "$ADRENO" -mindepth 1 -maxdepth 1 -print -quit 2>/dev/null)" ]; then
    echo "prepare-deps: refusing to replace non-Git directory: $ADRENO" >&2
    exit 1
  fi
  git clone --recursive https://github.com/bylaws/libadrenotools.git "$ADRENO"
fi
git -C "$ADRENO" fetch origin 8fae8ce254dfc1344527e05301e43f37dea2df80 2>/dev/null || true
git -C "$ADRENO" checkout --detach 8fae8ce254dfc1344527e05301e43f37dea2df80
git -C "$ADRENO" submodule update --init --recursive
PATCH="$here/tools/native/adrenotools-kgsl-context-priority.patch"
if git -C "$ADRENO" apply --reverse --check "$PATCH" >/dev/null 2>&1; then
  echo "==> adrenotools patch already applied"
else
  git -C "$ADRENO" apply --check "$PATCH"
  git -C "$ADRENO" apply "$PATCH"
fi

mkdir -p "$DEPS/root/subprojects"
clone_at https://github.com/xemu-project/nv2a_vsh_cpu.git \
  "$DEPS/root/subprojects/nv2a_vsh_cpu" 561fe80da57a881f89000256b459440c0178a7ce
clone_at https://gitlab.freedesktop.org/slirp/libslirp.git "$DEPS/libslirp" 26be815b

# Initialize FEX nested submodules only when external/fex is an actual Gitlink.
# In this Stage 7.4 publish package, external/fex is deliberately tracked as a
# vendored source snapshot: the imported ZIP contains the FEX code but cannot
# preserve the upstream Gitlink commit IDs. The source/header preflight below
# validates the vendored paths needed by this build.
if git -C "$here" rev-parse --show-toplevel >/dev/null 2>&1; then
  if git -C "$here" ls-files --stage -- external/fex | awk '$1 == "160000" { found=1 } END { exit !found }'; then
    echo "==> Initializing FEX Git submodule and nested dependencies"
    git -C "$here" submodule update --init external/fex
    git -C "$here/external/fex" submodule update --init \
      External/fmt External/range-v3 External/rpmalloc External/unordered_dense \
      External/xxhash Source/Common/cpp-optparse
  else
    echo "==> Using vendored FEX source snapshot tracked in this repository"
  fi
else
  echo "==> No top-level Git metadata; validating the vendored FEX source snapshot"
fi

echo "Native dependencies prepared at: $DEPS"

# Confirm that every source/header consumed by CMake and the host tests exists.
# A successful git checkout alone is not enough: upstream projects sometimes
# change submodule layouts or omit generated/vendor files in source archives.
required_paths=(
  "$DEPS/volk/volk.c"
  "$DEPS/volk/volk.h"
  "$DEPS/glslang/CMakeLists.txt"
  "$DEPS/spirv_reflect/spirv_reflect.c"
  "$DEPS/spirv_reflect/spirv_reflect.h"
  "$DEPS/vma/include/vk_mem_alloc.h"
  "$DEPS/root/subprojects/nv2a_vsh_cpu/src/nv2a_vsh_disassembler.c"
  "$DEPS/root/subprojects/nv2a_vsh_cpu/src/nv2a_vsh_cpu.c"
  "$DEPS/root/subprojects/nv2a_vsh_cpu/src/nv2a_vsh_emulator.c"
  "$DEPS/root/subprojects/nv2a_vsh_cpu/src/nv2a_vsh_emulator_execution_state.c"
  "$DEPS/libslirp/src/libslirp.h"
  "$DEPS/libslirp/src/libslirp-version.h.in"
  "$DEPS/libslirp/src/arp_table.c"
  "$DEPS/libslirp/src/bootp.c"
  "$DEPS/libslirp/src/cksum.c"
  "$DEPS/libslirp/src/dhcpv6.c"
  "$DEPS/libslirp/src/dnssearch.c"
  "$DEPS/libslirp/src/if.c"
  "$DEPS/libslirp/src/ip6_icmp.c"
  "$DEPS/libslirp/src/ip6_input.c"
  "$DEPS/libslirp/src/ip6_output.c"
  "$DEPS/libslirp/src/ip_icmp.c"
  "$DEPS/libslirp/src/ip_input.c"
  "$DEPS/libslirp/src/ip_output.c"
  "$DEPS/libslirp/src/mbuf.c"
  "$DEPS/libslirp/src/misc.c"
  "$DEPS/libslirp/src/ncsi.c"
  "$DEPS/libslirp/src/ndp_table.c"
  "$DEPS/libslirp/src/sbuf.c"
  "$DEPS/libslirp/src/slirp.c"
  "$DEPS/libslirp/src/socket.c"
  "$DEPS/libslirp/src/state.c"
  "$DEPS/libslirp/src/stream.c"
  "$DEPS/libslirp/src/tcp_input.c"
  "$DEPS/libslirp/src/tcp_output.c"
  "$DEPS/libslirp/src/tcp_subr.c"
  "$DEPS/libslirp/src/tcp_timer.c"
  "$DEPS/libslirp/src/tftp.c"
  "$DEPS/libslirp/src/udp.c"
  "$DEPS/libslirp/src/udp6.c"
  "$DEPS/libslirp/src/util.c"
  "$DEPS/libslirp/src/version.c"
  "$DEPS/libslirp/src/vmstate.c"
  "$DEPS/SDL3/CMakeLists.txt"
  "$DEPS/SDL3/src/video/khronos/vulkan/vulkan.h"
  "$HAKUX_FEX_DIR/CMakeLists.txt"
  "$HAKUX_FEX_DIR/Source/Common/HostFeatures.cpp"
  "$HAKUX_FEX_DIR/Source/Common/CPUInfo.cpp"
  "$HAKUX_FEX_DIR/Source/Common/Linux/LinuxVersion.cpp"
  "$HAKUX_FEX_DIR/External/fmt/include/fmt/format.h"
  "$HAKUX_FEX_DIR/External/range-v3/include/range/v3/all.hpp"
  "$HAKUX_FEX_DIR/External/rpmalloc/rpmalloc/rpmalloc.h"
  "$HAKUX_FEX_DIR/External/unordered_dense/include/ankerl/unordered_dense.h"
  "$HAKUX_FEX_DIR/External/xxhash/xxhash.h"
  "$HAKUX_FEX_DIR/Source/Common/cpp-optparse/CMakeLists.txt"
)
missing=()
for path in "${required_paths[@]}"; do
  [ -e "$path" ] || missing+=("$path")
done
if [ "${#missing[@]}" -gt 0 ]; then
  printf 'prepare-deps: dependency checkout is incomplete; missing paths:\n' >&2
  printf '  %s\n' "${missing[@]}" >&2
  exit 1
fi

echo "Native dependency source/header preflight: OK"
