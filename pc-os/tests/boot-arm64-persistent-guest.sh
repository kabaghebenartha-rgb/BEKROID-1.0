#!/usr/bin/env bash
# End-to-end check for the persistent ARM64 Bekroid PC OS guest disk.
set -euo pipefail

IMAGES_DIR="${1:-buildroot/output/images}"
KERNEL="$IMAGES_DIR/Image"
ROOT_DISK="$IMAGES_DIR/rootfs.ext4"
LOG_FILE="$(mktemp "${TMPDIR:-/tmp}/bekroid-arm64-boot.XXXXXX.log")"
trap 'rm -f "$LOG_FILE"' EXIT

if [[ ! -s "$KERNEL" ]]; then
  echo "FAIL: ARM64 kernel image is missing: $KERNEL" >&2
  exit 1
fi

if [[ ! -s "$ROOT_DISK" ]]; then
  echo "FAIL: persistent ARM64 ext4 root disk is missing: $ROOT_DISK" >&2
  exit 1
fi

# Buildroot exposes rootfs.ext4 as a symlink to its rootfs.ext2 image.
# Follow the symlink and inspect the filesystem signature, not the link text.
FILESYSTEM_TYPE="$(blkid -p -s TYPE -o value "$ROOT_DISK" 2>/dev/null || true)"
if [[ "$FILESYSTEM_TYPE" != "ext4" ]]; then
  echo "FAIL: ARM64 root disk must be an ext4 filesystem (detected: ${FILESYSTEM_TYPE:-unknown})" >&2
  file -L "$ROOT_DISK" >&2 || true
  exit 1
fi

set +e
timeout 60s qemu-system-aarch64 \
  -machine virt -cpu cortex-a57 -m 512 -smp 1 \
  -kernel "$KERNEL" \
  -append "root=/dev/vda rw rootwait console=ttyAMA0,115200" \
  -drive if=none,file="$ROOT_DISK",format=raw,id=bekroid-root \
  -device virtio-blk-device,drive=bekroid-root \
  -display none -serial "file:$LOG_FILE" -monitor none -no-reboot
QEMU_STATUS=$?
set -e

if [[ "$QEMU_STATUS" -ne 124 && "$QEMU_STATUS" -ne 0 ]]; then
  echo "FAIL: QEMU exited with status $QEMU_STATUS" >&2
  cat "$LOG_FILE" >&2
  exit "$QEMU_STATUS"
fi

if ! grep -Fq "bekroid-pc login:" "$LOG_FILE"; then
  echo "FAIL: Bekroid did not reach the login prompt from its persistent ext4 disk" >&2
  cat "$LOG_FILE" >&2
  exit 1
fi

echo "PASS: ARM64 Bekroid PC OS booted from a persistent ext4 virtio disk."
cat "$LOG_FILE"
