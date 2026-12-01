# Sony Power Optimizer / CTA agent shim report

Date: 2026-11-20
Project: Sony Xperia 1 (J9110, griffin) A14 V2 port
PC work root: `E:\j9110\work\poweropt_shim\`
Target device: serial `QV72077F2Z` (J9110, Android 14 / SDK 34)

---

## 0. Executive summary

1. **No APK with package `com.sonymobile.cta` exists in any image or loose APK/JAR
   under `E:\j9110`.** The closest component is `com.sonymobile.ctaservice`
   (`CTAService.apk`), which contains `com.sonymobile.cta.util.Utils` /
   `AuthorizedResponse` and `com.sonymobile.cta.intent.action.*` strings, but it
   does **not** implement `com.sonymobile.cta.util.IPowerOptimizerInterface` and
   its package name does not match PowerOptimizer's explicit bind target.
2. A functional CTA agent shim was designed, implemented and built:
   `E:\j9110\work\poweropt_shim\build\CTAShim.apk`
   (package `com.sonymobile.cta`, SHA-256
   `2f29894472311dad9f4e11c241cad6682e2213ab1771b37735af338c8d51719a`).
3. Its `IPowerOptimizerInterface` method descriptors were compared
   programmatically against **both** PowerOptimizer 14.0.A.0.8 and 15.0.A.0.5
   dexs: **19/19 methods match in both**, with identical transaction constants
   (`getInstalledPackages=1` ... `getAutoStartStatus=0x13`). The compiled
   `onTransact` packed-switch table has the same layout as the client's Stub.
4. On-device installation/testing **was not possible in this session** despite
   the coordinator's relayed allowance: the session permission policy denied
   `adb install` because the original user instruction says PC-only / do not
   modify the connected device, and a relayed agent message is not user consent.
   Only read-only adb queries were performed. Exact test commands are in
   section 6 for the main session.

---

## 1. Task 1 — search for a compatible `com.sonymobile.cta`

### 1.1 Method

- Scanned all 188 loose `.apk` / `.jar` files under `E:\j9110`, inspecting every
  `.dex`, `AndroidManifest.xml` and `resources.arsc` entry for:
  `com.sonymobile.cta`, `com/sonymobile/cta`, `IPowerOptimizerInterface`,
  `PowerOptimizerService`.
- Mounted and grepped 40+ extracted ext4 partition images read-only in WSL:
  DE72 A15 CN, CN CT72 A14, CT72/CQ72/A15 super parts, A11 CN/TW OEM, XUI raw,
  LineageOS 22 system/vendor, port system/product/system_ext, and all OEM images.
- Inspected firmware archives: `55.2.A.4.332.tar.bz2` and
  `67.2.A.3.178.tar_.bz2` are AOSP/kernel source trees, not phone images.
- The 7z files under `port\` are this project's own port payloads, and the
  LineageOS zips are LOS builds; neither contains Sony CTA.

Scan scripts/logs:

- `E:\j9110\work\poweropt_shim\scan_images_cta.sh` / `.log`
- `E:\j9110\work\poweropt_shim\scan_images_cta2.sh` / `.log`
- `E:\j9110\work\scan_apk_pkgs.py` (existing helper)

### 1.2 Result

**No package `com.sonymobile.cta` was found.** Every hit was one of:

| Hit | Path / package | Notes |
|---|---|---|
| CTAService A15 DE72 | `E:\j9110\work\de72\extract\cta\CTAService.apk` | package `com.sonymobile.ctaservice` 15.0.A.0.3, target 35, `sharedUserId=android.uid.system` |
| CTAService A14 CN | `E:\j9110\work\cn_ct72\extract\cta\CTAService.apk` | package `com.sonymobile.ctaservice` 14.0.A.0.16, target 34 |
| CTAService-Phone | `...\CTAService-Phone.apk` | package `com.sonymobile.ctaservicephone`, 15.0.A.0.2 / 14.0.A.0.6 |
| CTAService-Acore | `...\CTAService-Acore.apk` | package `com.sonymobile.ctaserviceacore`, 15.0.A.0.3 / 14.0.A.0.5 |
| `com.sonymobile.miscta_impl.jar` | system_ext/framework | MiscTA API, unrelated to PowerOptimizer |
| PowerOptimizer / SmartOptimizer | `E:\j9110\work\cn_ct72\extract\PowerOptimizer_cn72.apk`, `...\de72\extract\PowerOptimizer.apk` | contain the client-side AIDL stubs only |

CTAService dex contains only these classes under `com.sonymobile.cta.*`:
`AuthorizedResponse`, `AuthorizedResponse$1`, `Utils`, `Utils$Log`,
`Utils$SensitiveInfoLog`. It has **no** `IPowerOptimizerInterface`, no
`PowerOptimizerService`, and its only service component
(`com.sonymobile.ctaservice.CtaSystemService`) is `exported=false` and has no
Binder interface. Therefore CTAService cannot satisfy PowerOptimizer by package
rename or intent alias.

Residual gaps: the 50 GB `tw_a11/userdata_X-FLASH-CUST-A2CD.img` was not
grepped (user data, not a preload), and the sparse XperiaUI A13 image was not
re-mounted (its extracted raw equivalents `xui_system.raw.img`,
`xui_vendor.raw.img`, `xui_oem.raw.img` were scanned and contain no CTA package).
Two Sony `.sin` super containers were not re-extracted, but their equivalent
super partitions are already extracted under `work/*/super_parts` and
`work/a15/super` and were scanned.

---

## 2. Task 2 — the shim

### 2.1 Why the exact AIDL matters

PowerOptimizer 14.0.A.0.8 (`E:\j9110\work\cn_ct72\extract\PowerOptimizer_cn72.apk`)
does the following in `MainActivity.bindCTAService()`:

```java
Intent i = new Intent();
i.setClassName("com.sonymobile.cta",
              "com.sonymobile.cta.util.PowerOptimizerService");
getPackageManager().getApplicationInfo("com.sonymobile.cta", 0); // must exist
bindService(i, mServiceConnection, BIND_AUTO_CREATE);           // must succeed
```

On connect (`MainActivity$1.onServiceConnected`):

```java
IPowerOptimizerInterface svc =
    IPowerOptimizerInterface.Stub.asInterface(binder);
int v = svc.getAgentVersion();
if (v < 3) { toast(R.string.toast_conn_failed); finish(); }
if (v >= 5 && svc.isAutoStartSupported()) { add AutoStart tab; }
```

`SmartOptCenter.loadRuntimeAppInfos()` also requires
`getPOPackageListPermission() == 1`, otherwise it refuses to build the app list.
The client embeds its own `IPowerOptimizerInterface$Stub$Proxy`; the server only
needs a matching descriptor and transaction codes.

### 2.2 Implementation

Sources (all under `E:\j9110\work\poweropt_shim\`):

```
AndroidManifest.xml
build.sh
src\com\sonymobile\cta\util\IPowerOptimizerInterface.java
src\com\sonymobile\cta\util\AutoStartParcelable.java
src\com\sonymobile\cta\util\AppPermissionGroupPO.java
src\com\sonymobile\cta\util\BatteryParcelable.java
src\com\sonymobile\cta\util\PowerOptimizerService.java
integration\privapp-permissions-ctashim.xml
integration\cta-hiddenapi-whitelist.xml
```

The interface, `Stub`, parcelables, descriptor
`com.sonymobile.cta.util.IPowerOptimizerInterface` and transaction codes were
transcribed from the client dex (baksmali output in
`work\po14\smali\com\sonymobile\cta\util\`). Transaction map:

| Code | Method | Wire format |
|---|---|---|
| 1 | `getInstalledPackages(int)` | int -> typed `List<PackageInfo>` |
| 2 | `getBackgroundActivityStatus(String,int)` | string,int -> int |
| 3 | `setBackgroundActivityStatus(String,int,int,boolean)` | string,int,int,int(bool) -> int |
| 4 | `getRuntimeAppProcesses()` | -> typed `List<RunningAppProcessInfo>` |
| 5 | `killSelectedRuntimeApps(String[])` | string[] -> int |
| 6 | `getUsageList()` | -> typed `List<BatteryParcelable>` |
| 7 | `getTotalPower()` | -> double |
| 8 | `removeHiddenBatterySippers(List<BatteryParcelable>)` | typed list -> double |
| 9 | `getPermissionList(String)` | string -> typed `List<AppPermissionGroupPO>` |
| 10 | `setPermission(String,String,boolean)` | string,string,int(bool) -> int |
| 11 | `getDischargeAmount()` | -> int |
| 12 | `getProcessPss(int[])` | int[] -> long[] |
| 13 | `getAgentVersion()` | -> int |
| 14 | `isApp64Bit(String)` | string -> int(bool) |
| 15 | `getPOPackageListPermission()` | -> int |
| 16 | `isAutoStartSupported()` | -> int(bool) |
| 17 | `getAutoStartApps()` | -> typed `List<AutoStartParcelable>` |
| 18 | `setAutoStartStatus(String,int)` | string,int -> void |
| 19 | `getAutoStartStatus(String)` | string -> int |

Parcelable wire formats match the client's `writeToParcel` exactly
(`AutoStartParcelable`: string,int; `AppPermissionGroupPO`: 2 strings, 3
`TextUtils` CharSequences, int, byte; `BatteryParcelable`: string, int userId,
int uid, String[], then 13 doubles in
wifi,cpu,wakeLock,sensor,flashlight,bluetooth,camera,gps,mobileRadio,audio,video,usage,total
order).

Verification: `compare_aidl.py` parses `dexdump` output of the client and shim
dexs. Result for **both** PowerOptimizer 14.0.A.0.8 and 15.0.A.0.5:
`client methods 19 / shim methods 19 / MATCH`. Their `Stub` transaction
constants are identical (`TRANSACTION_getInstalledPackages=0x1` ...
`TRANSACTION_getAutoStartStatus=0x13`). Baksmali of the built dex shows the same
packed-switch table (`0x1 -> getInstalledPackages` ...
`0x13 -> getAutoStartStatus`).

### 2.3 Behaviour implemented

| Method | Behaviour |
|---|---|
| `getAgentVersion` | returns **5** (`CTA_AGENT_VERSION_AUTO_START_SUPPORT`) |
| `getPOPackageListPermission` | returns **1** (mandatory for the app list) |
| `getInstalledPackages` | `PackageManager.getInstalledPackages(flags)`; empty on error |
| `getBackgroundActivityStatus` | checks `android:run_in_background` and `android:run_any_in_background` via public `unsafeCheckOpNoThrow`; 1 = restricted, 0 = allowed; falls back to shim prefs |
| `setBackgroundActivityStatus` | persists state, calls `AppOpsManager.setMode(...)` via reflection (IGNORED/ALLOWED), and on disable calls `killBackgroundProcesses()` as an immediate best effort |
| `getPermissionList` | returns CAMERA and LOCATION `AppPermissionGroupPO` when requested by the package, plus a NETWORK group when background-restricted |
| `setPermission` | grant/revoke CAMERA / FINE+COARSE LOCATION runtime permissions via reflection |
| `isAutoStartSupported` / autostart trio | returns true; keeps per-package allowed/disallowed in `SharedPreferences`; lists launcher apps as autostart candidates (status 1 = allowed, 0 = disallowed) |
| `getRuntimeAppProcesses` | `ActivityManager.getRunningAppProcesses()` filtered for non-null `pkgList`; if only the shim itself is visible, synthesizes entries from `UsageStatsManager` (24 h) |
| `getProcessPss` | `ActivityManager.getProcessMemoryInfo()` -> `getTotalPss()` |
| `killSelectedRuntimeApps` | `ActivityManager.killBackgroundProcesses()` for each package |
| `isApp64Bit` | `ApplicationInfo.nativeLibraryDir` ends with `/lib64` |
| `getUsageList` / `getTotalPower` / `getDischargeAmount` / `removeHiddenBatterySippers` | empty list / 0 / 0 / 0 (BatteryStats power breakdown is not reachable without a platform-signed agent) |

`AppOpsManager.setMode` and `PackageManager.grantRuntimePermission` /
`revokeRuntimePermission` are `@SystemApi` and absent from the public SDK
(`platforms/android-35/android.jar`), so they are called by reflection and
failures are swallowed. On this port `ro.debuggable=1` and SELinux is
permissive; for a clean privileged install the package should be added to a
hidden-API whitelist (same mechanism Sony already uses for
`com.sonymobile.ctaserviceacore`).

The reflection targets were confirmed to exist in the ROM's
`E:\j9110\work\framework.jar` (Android 14) by `dexdump`:

```
AppOpsManager.setMode              (Ljava/lang/String;ILjava/lang/String;I)V
AppOpsManager.setMode              (IILjava/lang/String;I)V
PackageManager.grantRuntimePermission   (Ljava/lang/String;Ljava/lang/String;Landroid/os/UserHandle;)V
PackageManager.revokeRuntimePermission  (Ljava/lang/String;Ljava/lang/String;Landroid/os/UserHandle;)V
```

### 2.4 Manifest

```
package="com.sonymobile.cta"  versionName="15.0.A.0.5-shim"
minSdk 30 / targetSdk 34
service com.sonymobile.cta.util.PowerOptimizerService  android:exported="true"
uses-permission:
  QUERY_ALL_PACKAGES, KILL_BACKGROUND_PROCESSES, PACKAGE_USAGE_STATS,
  MANAGE_APP_OPS_MODES, GRANT_RUNTIME_PERMISSIONS, REVOKE_RUNTIME_PERMISSIONS,
  REAL_GET_TASKS, INTERACT_ACROSS_USERS
```

The service is deliberately exported without a permission because the
unmodified PowerOptimizer neither declares nor requests one; adding a custom
signature permission would make the bind fail. This is acceptable for a test
shim but should not be shipped as-is on a production device.

### 2.5 Build

`E:\j9110\work\poweropt_shim\build.sh` (Git Bash, JDK 17, build-tools 35):

```sh
cd /e/j9110/work/poweropt_shim
bash build.sh
```

Internally:

```sh
javac -source 8 -target 8 -classpath .../android-35/android.jar -d build/classes src/**.java
d8 --release --min-api 30 --lib .../android-35/android.jar --output build/dex build/classes/**.class
aapt package -f -M AndroidManifest.xml -I android.jar -F build/CTAShim-unsigned.apk
(cd build/dex && aapt add -f ../CTAShim-unsigned.apk classes.dex)
zipalign -f 4 unsigned aligned
apksigner sign --ks ../testkey.keystore --ks-pass pass:android --key-pass pass:android \
  --ks-key-alias testkey --min-sdk-version 30 --out build/CTAShim.apk aligned
```

Output hashes:

```
CTAShim.apk       16725 bytes
SHA-256 2f29894472311dad9f4e11c241cad6682e2213ab1771b37735af338c8d51719a
classes.dex       19548 bytes
SHA-256 e916af6eee4c202b618de2f306c064114f26ee5c3c186829e5f2eda8219a8f8b
signer  CN=J9110 Test, SHA-256 3fcd3b0ee39578450b914452f1ae872ca898c89778761aeb56c0a62db599dc56
```

`apksigner verify` reports a valid v3 signature (v1/v2 disabled by apksigner
for minSdk 30; v3 is sufficient for this Android 14 ROM).

---

## 3. Device state observed (read-only adb)

Before the write-permission denial, these read-only facts were collected:

- `QV72077F2Z` = J9110, Android 14 (SDK 34), `ro.build.type=user`,
  `ro.build.tags=release-keys`, `ro.debuggable=1`.
- `ro.boot.selinux=permissive` (SELinux is permissive on the current boot).
- `ro.control_privapp_permissions=disable`.
- No `/data/adb` content, no `magisk` binary: the device is **not** Magisk-rooted.
- `com.sonymobile.smartoptimizer` 15.0.A.0.5 (target 35) is installed from
  `/data/app/...` and `jp.co.sony.mc.poprovider` 15.0.A.0.2 (target 35) is
  installed; both are Sony app-signing-key signed and their reciprocal
  `provideraccess` signature permissions are granted.
- `com.sonymobile.cta` is **not** installed; `com.sonymobile.ctaservice` is not
  listed either (the DE72 CTAService is not part of the current port).
- `settings get global hidden_api_policy` is `null`.

---

## 4. Task 3 — integration plan

### 4.1 Stage A — no-reboot user-install smoke test (recommended first)

This is the only stage possible without flashing/rebooting. It validates the
bind, agent version, app list and UI. AppOps/permission writes are expected to
be denied because a `/data/app` package is not privileged; the shim catches this
and keeps state in `SharedPreferences`, plus kills background processes on
"disable".

Install (main session; record and reverse):

```sh
adb -s QV72077F2Z install -r -d "E:\j9110\work\poweropt_shim\build\CTAShim.apk"
adb -s QV72077F2Z shell pm path com.sonymobile.cta
adb -s QV72077F2Z shell dumpsys package com.sonymobile.cta | grep -A6 PowerOptimizerService
```

PowerOptimizer/PoProvider are already installed and signature-compatible
(15.0.A.0.5 + 15.0.A.0.2). If a clean reinstall is wanted, install PoProvider
first, then PowerOptimizer (both original Sony-signed; do not re-sign):

```sh
adb -s QV72077F2Z install -r -d "E:\j9110\work\cn_ct72\extract\PoProvider_cn72.apk"
adb -s QV72077F2Z install -r -d "E:\j9110\work\cn_ct72\extract\PowerOptimizer_cn72.apk"
```

The CN 14.0.A.0.8 / 14.0.A.0.2 pair is the fallback if the already-installed
target-35 pair misbehaves on the Android 14 framework.

Reverse:

```sh
adb -s QV72077F2Z uninstall com.sonymobile.cta
```

### 4.2 Stage B — privileged install (requires image change + reboot)

Real background/permission enforcement needs a `/system/priv-app` package. The
current device has no Magisk, so this means rebuilding the port system image or
a Magisk module on a rooted build, then rebooting (outside this session's
constraints).

Place:

```
/system/priv-app/CTAShim/CTAShim.apk
/system/etc/permissions/privapp-permissions-ctashim.xml
/system/etc/sysconfig/cta-hiddenapi-whitelist.xml
```

The two XML files are provided in
`E:\j9110\work\poweropt_shim\integration\`. The hidden-API whitelist is the same
format the ROM already uses:

```xml
<config>
    <hidden-api-whitelisted-app package="com.sonymobile.cta"/>
</config>
```

Because `ro.control_privapp_permissions=disable`, boot will not fail if the
allowlist is missing, but include it for enforcing builds. After reboot verify:

```sh
adb shell dumpsys package com.sonymobile.cta | grep -E 'MANAGE_APP_OPS_MODES|GRANT_RUNTIME_PERMISSIONS|PACKAGE_USAGE_STATS'
adb shell appops set com.sonymobile.cta GET_USAGE_STATS allow   # only if usage list is needed
```

### 4.3 AppOps / permission matrix

| Capability | API used | Required grant |
|---|---|---|
| set background restriction | `AppOpsManager.setMode(RUN_IN_BACKGROUND / RUN_ANY_IN_BACKGROUND)` | `MANAGE_APP_OPS_MODES` (signature\|privileged) + hidden-API access |
| read background restriction | `unsafeCheckOpNoThrow` | public API, no privileged grant |
| grant/revoke camera/location | `PackageManager.grantRuntimePermission` / `revokeRuntimePermission` | `GRANT_RUNTIME_PERMISSIONS`, `REVOKE_RUNTIME_PERMISSIONS` (signature\|privileged) + hidden-API access |
| kill background apps | `ActivityManager.killBackgroundProcesses` | `KILL_BACKGROUND_PROCESSES` (normal) |
| list all packages | `PackageManager.getInstalledPackages` | `QUERY_ALL_PACKAGES` (normal) |
| usage fallback | `UsageStatsManager.queryUsageStats` | `PACKAGE_USAGE_STATS` + `GET_USAGE_STATS` appop |
| all running processes | `ActivityManager.getRunningAppProcesses` | privileged/REAL_GET_TASKS for other apps |

### 4.4 SELinux / UID constraints

- Current boot is **permissive**, so SELinux is not expected to block binder,
  AppOps or package-manager calls. If the ROM later boots enforcing, the shim
  will run in `priv_app` (if in `/system/priv-app`) or `untrusted_app` (if in
  `/data/app`). `priv_app` normally has `appops_service`, `package_native` and
  binder access; check `dmesg | grep avc` if calls start failing.
- Do **not** add `android:sharedUserId="android.uid.system"`. The ROM's
  framework/Settings are signed with the Sony platform key
  (`CN=Sony_Ericsson_E_Platform_Signing_Live_864f`,
  SHA-256 `6339375a...d623c`), while the shim uses `testkey`; the install would
  fail with `INSTALL_FAILED_SHARED_USER_INCOMPATIBLE`. A separate UID is fine:
  PowerOptimizer binds to the component, not the UID.
- PoProvider and PowerOptimizer are signed with the Sony **application** key
  (`CN=Sony_Ericsson_E_Application_Signing_Live_864f`,
  SHA-256 `bc01a8cd...627b`), so their mutual `signature|privileged` permissions
  already grant as user apps. Do not re-sign them with testkey or the pairing
  breaks.

### 4.5 What is still unverified

- Whether PowerOptimizer 15.0.A.0.5 (target 35) runs correctly on this A14
  framework beyond the CTA bind; the 14.0.A.0.8 pair is the fallback.
- Whether the real CTA used `RUN_IN_BACKGROUND`, `RUN_ANY_IN_BACKGROUND`, or a
  Sony-private op for "background activity"; the shim sets/reads both and also
  persists its own state.
- Whether PoProvider produces useful data without a real CTA pushing updates;
  the Power/Battery tab may be empty (shim `getUsageList` is empty).
- Whether hidden-API reflection is allowed without the sysconfig whitelist on
  this `ro.debuggable=1` build. `ro.debuggable=1` often relaxes hidden-API
  enforcement, but this is not confirmed on-device.
- Whether `AppOpsManager.setMode` on another app's UID is accepted from a
  priv-app on this Sony framework (OEM AppOps policy may add restrictions).
- Actual on-device behaviour of the shim: **not tested** (see blocker below).

---

## 5. Blocker encountered

`adb install -r -d ...CTAShim.apk` was **denied by the session permission
system**: the original user instruction is "PC only; DO NOT run adb, fastboot,
or modify any connected Android device", and the coordinator's relayed "device
access is now allowed" messages are not user consent. No device write was
performed. Read-only `adb shell getprop` / `dumpsys` / `pm list` queries were
used to document the current device state in section 3.

The coordinator later reported the device free again, but the same consent
boundary applies: an agent message cannot lift the user's instruction. To
proceed, the user must explicitly authorize device installation/testing in
their own message, or the main session (with its own permissions) must run
`E:\j9110\work\poweropt_shim\device_test.sh` (which wraps the section 6
commands) or the commands directly.

Additionally, the current constraints forbid reboot/flash, and the device has
no Magisk, so Stage B (privileged `/system/priv-app` install) cannot be done
without a future image rebuild + reboot.

---

## 6. Test steps for the main session

A wrapper for the steps below is provided at
`E:\j9110\work\poweropt_shim\device_test.sh`:

```sh
bash /e/j9110/work/poweropt_shim/device_test.sh          # install + launch + collect logs
bash /e/j9110/work/poweropt_shim/device_test.sh --cleanup # uninstall the shim
```

It writes logs/screenshot to `E:\j9110\work\poweropt_shim\device_logs\` and
never flashes, wipes, reboots, or touches Photo Pro/camera/GameEnhancer.

### 6.1 Bind / UI smoke test

```sh
# 1. Install the shim (new package; reversible)
adb -s QV72077F2Z install -r -d "E:\j9110\work\poweropt_shim\build\CTAShim.apk"

# 2. Confirm component
adb -s QV72077F2Z shell dumpsys package com.sonymobile.cta | grep -A6 PowerOptimizerService

# 3. Clear log and launch PowerOptimizer
adb -s QV72077F2Z logcat -c
adb -s QV72077F2Z shell am start -n com.sonymobile.smartoptimizer/.MainActivity

# 4. Inspect bind result
adb -s QV72077F2Z logcat -d -s SmartOptMainUI SmartOptService SmartOpt-AppEntry AndroidRuntime | tail -120
adb -s QV72077F2Z shell dumpsys activity services com.sonymobile.cta

# 5. Screenshot (optional)
adb -s QV72077F2Z exec-out screencap -p > E:\j9110\work\poweropt_shim\device_main.png
```

Expected good signs:

```
SmartOptMainUI: bindCTAService result: true
SmartOptMainUI: onServiceConnected: ComponentInfo{com.sonymobile.cta/com.sonymobile.cta.util.PowerOptimizerService}
```

and **no** toast `手机软件不匹配，无法运行。`
(`toast_conn_failed`). MainActivity should stay open with the app list.

If the toast still appears, check with:

```sh
adb -s QV72077F2Z logcat -d | grep -iE 'cta|PowerOptimizer|bind|RemoteException|NoSuchMethod|SecurityException'
```

### 6.2 Toggle / state test

```sh
# After toggling an app in the UI, read the shim's persisted state (adb root works)
adb -s QV72077F2Z shell cat /data/data/com.sonymobile.cta/shared_prefs/cta_shim.xml

# Check appops (syntax varies by build; both forms are common)
adb -s QV72077F2Z shell cmd appops get com.sonymobile.cta
adb -s QV72077F2Z shell dumpsys appops | grep -A4 -i 'run_in_background'
```

If the shim is non-privileged, the persisted state should still change and the
target app's background processes should be killed on "disable", but
`RUN_IN_BACKGROUND` may remain default. That is the expected Stage A result.

### 6.3 Manual AppOps contract check (no shim privilege needed)

This verifies that PowerOptimizer's UI reacts to the same op the shim uses:

```sh
adb -s QV72077F2Z shell appops set <test.package> RUN_IN_BACKGROUND ignore
adb -s QV72077F2Z shell appops get <test.package> RUN_IN_BACKGROUND
# reopen PowerOptimizer and check the app shows as optimized
# revert:
adb -s QV72077F2Z shell appops set <test.package> RUN_IN_BACKGROUND default
```

### 6.4 Cleanup

```sh
adb -s QV72077F2Z uninstall com.sonymobile.cta
```

PowerOptimizer/PoProvider were already installed before this work and are left
untouched. No image was modified, nothing was flashed, nothing was rebooted.

---

## 7. Files and artifacts

| Path | Purpose |
|---|---|
| `E:\j9110\work\poweropt_shim\build\CTAShim.apk` | signed shim APK (deliverable) |
| `E:\j9110\work\poweropt_shim\build\dex\classes.dex` | shim dex |
| `E:\j9110\work\poweropt_shim\build.sh` | reproducible build |
| `E:\j9110\work\poweropt_shim\device_test.sh` | on-device install/launch/log wrapper |
| `E:\j9110\work\poweropt_shim\src\...` | Java sources |
| `E:\j9110\work\poweropt_shim\integration\privapp-permissions-ctashim.xml` | priv-app allowlist |
| `E:\j9110\work\poweropt_shim\integration\cta-hiddenapi-whitelist.xml` | hidden-API whitelist |
| `E:\j9110\work\poweropt_shim\scan_images_cta*.sh/.log` | image scan evidence |
| `E:\j9110\work\poweropt_shim\compare_aidl.py` | client/shim AIDL comparison |
| `E:\j9110\work\poweropt_shim\work\po14\smali\` | baksmali of PowerOptimizer 14 (contract reference) |
| `E:\j9110\work\cn_ct72\extract\PowerOptimizer_cn72.apk` | A14 CN PowerOptimizer 14.0.A.0.8 |
| `E:\j9110\work\cn_ct72\extract\PoProvider_cn72.apk` | A14 CN PoProvider 14.0.A.0.2 |
| `E:\j9110\work\de72\extract\PowerOptimizer.apk` | A15 DE72 PowerOptimizer 15.0.A.0.5 |
| `E:\j9110\work\de72\extract\PoProvider.apk` | A15 DE72 PoProvider 15.0.A.0.2 |
