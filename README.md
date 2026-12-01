# device-sony-griffin-android_packages_apps_PowerOptimizerShim

Clean-room Java implementation of Sony's `com.sonymobile.cta` AIDL service (`IPowerOptimizerInterface` / `PowerOptimizerService`) and `POProvider` (`OptimizerProvider`) for `device-sony-griffin` Android 14 port.

## Structure

- `src/` & `AndroidManifest.xml` & `build.sh` — `CTAShim` (`com.sonymobile.cta`) implementing all 19 `IPowerOptimizerInterface` binder transactions
- `poprov/` — `POProvider` content provider shim
- `integration/` & `integrate_product_*.sh` — ROM integration scripts
- `POWEROPT_SHIM_REPORT.md` — Full reverse-engineering & AIDL verification report
