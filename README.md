# CTH Sunstone KernelSU Build — NOT TESTED ⚠️

Redmi Note 12 5G (`sunstone`) · HyperOS OS2.0.6.0.UMQTWXM (TW) · Android 14 · stock kernel 5.4.289-qgki
লক্ষ্য: KernelSU-compatible kernel + Root support, GitHub Actions build.
**এই কার্নেল বুট হবে কিনা যাচাই হয়নি (NOT TESTED)। ফ্ল্যাশ করার আগে `fastboot boot` দিয়ে টেস্ট, stock boot.img rollback হাতে রাখো।**

## যাচাই করা সোর্স
| সোর্স | ব্রাঞ্চ | অবস্থা |
|---|---|---|
| MiCode/Xiaomi_Kernel_OpenSource | `sunstone-u-oss` (d68289b) | Makefile ঠিক 5.4.289, কিন্তু vendor defconfig/dts নেই — সরাসরি বিল্ডযোগ্য না |
| MiCode/Xiaomi_Kernel_OpenSource | `moonstone-s-oss` (8822527) | Android 12 যুগের, পুরনো |
| crdroidandroid/android_kernel_xiaomi_sm6375 | `14.0` (42e99ef) | ✅ বিল্ড বেস: `moonstone_defconfig`, LOCALVERSION="-qgki", ARCH_HOLI, KPROBES=y, OVERLAY_FS=y, vendor dts আছে |
| bittencourtjulival/eclipse_kernel_xiaomi_stone | `seventeen` | stone_defconfig, 5.4.300+, KPROBES off, FAKE_UNAME — HyperOS stock-এর জন্য বেশি দূরের, বিকল্প মাত্র |

## KernelSU
- Non-GKI: শেষ সাপোর্টেড **v0.9.5** (v1.0+ non-GKI বাদ)। 5.4-এ kprobe পদ্ধতি প্রথম চেষ্টা; bootloop হলে manual hooks (fs/exec.c, open.c, read_write.c, stat.c, drivers/input/input.c)।
- Module umount চাইলে `path_umount` backport (5.9-এর আগের কার্নেল) লাগবে, নাহলে ওই ফিচার কাজ করবে না।
- Toolchain: build.config.common অনুযায়ী clang-r416183b, LLVM=1।

## Boot image / repack
- Stock boot: 134,217,728 bytes (128MiB), SHA-256 `2d249bbb…e2d12`, init_boot নেই, header v3 ধরে repack স্ক্রিপ্ট।
- `scripts/repack-boot.py STOCK_BOOT NEW_KERNEL OUTPUT` — ramdisk অপরিবর্তিত, শুধু kernel বদল, সাইজ ক্যাপ যাচাই। dtbo/vendor_boot stock-ই থাকবে (ছোঁয়া হয়নি)।
- লোকালে আসল stock boot.img ফাইল নেই (শুধু hash/সাইজ জানা) — repack তোমার ফোনের stock boot দিয়েই করতে হবে।
- AnyKernel zip-এর বদলে artifact-এ Image.gz + repack স্ক্রিপ্ট; চাইলে পরে AnyKernel3 যোগ করা যাবে।

## ঝুঁকি (HyperOS)
- crDroid কার্নেল AOSP vendor-এর জন্য; HyperOS-এ WiFi/BT/RIL/camera, fingerprint, charging, display (120Hz) ভাঙতে পারে।
- KernelSU v0.9.5 পুরনো; নতুন manager/module সামঞ্জস্য সীমিত। Magisk patched boot-এর সাথে একসাথে নয় — একটা root পদ্ধতি বেছে নাও।
- vbmeta/AVB: custom kernel-এ verified boot সমস্যা হতে পারে; vbmeta ফ্ল্যাশ কোরো না।
- Rollback: stock boot.img `fastboot flash boot` (বা আগে `fastboot boot` টেস্টে ব্যর্থ হলে শুধু reboot)।

## ব্যবহার
1. এই ফোল্ডার নতুন repo-তে push করো (workflow ফাইলসহ — নিজে পেস্ট করতে হতে পারে)।
2. Actions → workflow_dispatch চালাও, artifact নামবে `sunstone-kernelsu-NOT-TESTED`।
3. নিজের stock boot দিয়ে repack, hash/সাইজ যাচাই, তারপর সিদ্ধান্ত।

## Build fix (2026-12-18 review)
- Clang: full prebuilts clone বাদ, শুধু clang-r416183b tarball (আগের clone বিশাল/টাইমআউট ঝুঁকি)।
- `make | tee` ব্যর্থতা লুকাত (pipefail ছিল না) — এখন `set -o pipefail`, ব্যর্থ বিল্ড লাল হবে।
- moonstone_defconfig uncompressed: target শুধু `Image` (Image.gz নয়, এই tree-তে `dtbo.img` target নেই — stock dtbo/vendor_boot-ই রাখো, flash কোরো না); dtbs ঐচ্ছিক non-fatal।
- KSU/KPROBES/KPROBE_EVENTS/OVERLAY_FS `scripts/config` দিয়ে force + `.config`-এ যাচাই, না থাকলে বিল্ড থামবে।
- KernelSU setup.sh v0.9.5 tag থেকে pinned; modules ঐচ্ছিক input (default off); artifact-এ SHA256SUMS + kernel.config; build.log সবসময় upload।
- repack: output=stock নিষেধ, ramdisk/os_version যাচাই, re-parse sanity check।

## CTH KernelSU Manager App
- Companion app `app/` ফোল্ডারে: root/KernelSU চেক, গাইড, module তালিকা, আপডেট চেক। অ্যাপ নিজে কিছু flash করে না।
- APK বিল্ড: `.github/workflows/build-app.yml`-এ `app/docs/github-actions-build.yml`-এর লেখা পেস্ট করে Actions চালাও (working directory `app/android`)।
- Kernel artifact-এ APK থাকে না; APK আসবে app workflow-এর Release থেকে।
