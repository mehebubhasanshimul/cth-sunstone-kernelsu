#!/usr/bin/env python3
"""Replace kernel in a boot header v3/v4 image, preserving ramdisk + os_version.
Usage: repack-boot.py STOCK_BOOT NEW_KERNEL OUTPUT
Does NOT flash anything. Verifies ANDROID! magic, header, partition size cap.
Note: v4 signature (if any) is dropped; unlocked bootloader expected.
Keep the stock boot.img untouched for rollback."""
import hashlib
import os
import struct
import sys

PAGE = 4096
BOOT_PARTITION_SIZE = 134217728  # 128 MiB, sunstone boot


def align(n):
    return ((n + PAGE - 1) // PAGE) * PAGE


def main():
    if len(sys.argv) != 4:
        sys.exit(__doc__)
    stock, kernel, out = sys.argv[1:4]
    if os.path.abspath(stock) == os.path.abspath(out):
        sys.exit("ERROR: output must differ from stock boot (keep rollback intact)")
    data = open(stock, "rb").read()
    k = open(kernel, "rb").read()
    if not k:
        sys.exit("ERROR: kernel file is empty")
    if data[:8] != b"ANDROID!":
        sys.exit("ERROR: not a boot image (bad magic)")
    k_size, r_size, os_ver, hdr_size = struct.unpack_from("<IIII", data, 8)
    (ver,) = struct.unpack_from("<I", data, 40)
    print(f"header v{ver} kernel={k_size} ramdisk={r_size} "
          f"os_version={os_ver:#x} header_size={hdr_size}")
    if ver not in (3, 4):
        sys.exit(f"ERROR: unsupported header v{ver}")
    if hdr_size < 44 or hdr_size > PAGE:
        sys.exit(f"ERROR: suspicious header_size {hdr_size}")
    ramdisk_off = PAGE + align(k_size)
    ramdisk = data[ramdisk_off:ramdisk_off + r_size]
    if len(ramdisk) != r_size:
        sys.exit("ERROR: ramdisk truncated in stock image")
    hdr = bytearray(data[:hdr_size])
    struct.pack_into("<I", hdr, 8, len(k))  # only kernel_size changes
    img = bytes(hdr).ljust(PAGE, b"\0")
    img += k.ljust(align(len(k)), b"\0")
    img += ramdisk
    img = img.ljust(align(len(img)), b"\0")
    if len(img) > BOOT_PARTITION_SIZE:
        sys.exit(f"ERROR: {len(img)} exceeds 128MiB boot partition")
    # re-parse output as sanity check
    nk, nr, nos, nhdr = struct.unpack_from("<IIII", img, 8)
    assert (nk, nr, nos) == (len(k), r_size, os_ver), "repack verification failed"
    open(out, "wb").write(img)
    print(out, len(img), "sha256", hashlib.sha256(img).hexdigest(), "NOT TESTED")
    print("Test first: fastboot boot", out, "| Rollback: fastboot flash boot", stock)


if __name__ == "__main__":
    main()
