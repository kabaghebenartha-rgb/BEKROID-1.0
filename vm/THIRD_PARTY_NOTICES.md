# Bekroid VM engine — third-party notices

The optional Android 11+ VM edition integrates the QubeVM Android library.

- Project: https://github.com/rhn-1k/QubeVM
- Pinned source revision: `7723b0feaab3b24a62b0c2da6959ce02adbd8f86`
- Upstream release: `7.1.6`
- QEMU release used by that package: `11.1.3`
- License: GNU General Public License v3.0 (GPL-3.0)
- License text: https://github.com/rhn-1k/QubeVM/blob/7723b0feaab3b24a62b0c2da6959ce02adbd8f86/COPYING

The VM build workflow downloads the upstream source at the pinned revision and the
ARM64-host release APK. It verifies the release APK SHA-256 before extracting the
ARM64 native libraries and QEMU version asset. The Android library source is compiled
into the optional Bekroid VM edition; the standalone QubeVM app is not installed or
launched as a second app.

The build workflow applies Bekroid-specific integration adjustments to the cloned
library before compiling it:
- the library compile/target SDK is aligned to Bekroid's build SDK;
- the library's redundant NDK declaration is removed because the verified native
  libraries are supplied from the upstream release package;
- broad all-files storage access is removed from the merged app manifest;
- Bekroid's own VM activity is used to launch the QubeVM manager.

The QubeVM source remains available at the pinned upstream revision. The exact
integration workflow and adjustments are maintained in this repository. Before
redistributing a VM edition, review GPL-3.0 obligations and provide the corresponding
source and license notices with that release.

The VM edition is experimental. It does not promise that every guest OS or graphics
mode will boot on every Android device. On stock Android without accessible KVM,
QEMU uses software translation, which can be slow.
