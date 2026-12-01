package com.sonymobile.cta.util;

import android.app.ActivityManager;
import android.app.ActivityManager.RunningAppProcessInfo;
import android.app.Service;
import android.app.usage.UsageStats;
import android.app.usage.UsageStatsManager;
import android.content.Context;
import android.content.Intent;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.os.Debug.MemoryInfo;
import android.os.IBinder;
import android.os.Process;
import android.os.UserHandle;

import java.lang.reflect.Method;
import java.util.ArrayList;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Set;

/**
 * Minimal CTA agent shim for Sony Power Optimizer (com.sonymobile.smartoptimizer).
 *
 * PowerOptimizer binds explicitly to ComponentName("com.sonymobile.cta",
 * "com.sonymobile.cta.util.PowerOptimizerService") and expects agent version >= 5.
 * This service implements the client AIDL interface and maps it onto public /
 * privileged Android APIs (AppOps, PackageManager, ActivityManager, UsageStats).
 */
public class PowerOptimizerService extends Service {

    private static final String PREFS = "cta_shim";
    private static final String PREF_BG = "bg_";
    private static final String PREF_AUTO = "auto_";

    private static final String OP_RUN_IN_BACKGROUND = "android:run_in_background";
    private static final String OP_RUN_ANY_IN_BACKGROUND = "android:run_any_in_background";

    private static final String GROUP_CAMERA = "android.permission-group.CAMERA";
    private static final String GROUP_LOCATION = "android.permission-group.LOCATION";
    private static final String GROUP_NETWORK =
            "com.sonymobile.cta.model.Manifest.permission_group.NETWORK";

    private static final int STANDBY_BUCKET_DEFAULT = 0;
    private static final int STANDBY_BUCKET_RESTRICTED = 45;

    private PackageManager mPm;
    private android.app.AppOpsManager mAppOps;
    private ActivityManager mAm;
    private UsageStatsManager mUsm;
    private SharedPreferences mPrefs;

    @Override
    public void onCreate() {
        super.onCreate();
        mPm = getPackageManager();
        mAppOps = (android.app.AppOpsManager) getSystemService(Context.APP_OPS_SERVICE);
        mAm = (ActivityManager) getSystemService(Context.ACTIVITY_SERVICE);
        mUsm = (UsageStatsManager) getSystemService(Context.USAGE_STATS_SERVICE);
        mPrefs = getSharedPreferences(PREFS, Context.MODE_PRIVATE);
    }

    @Override
    public IBinder onBind(Intent intent) {
        return new Agent();
    }

    private final class Agent extends IPowerOptimizerInterface.Stub {

        @Override
        public List<PackageInfo> getInstalledPackages(int flags) {
            try {
                List<PackageInfo> list = mPm.getInstalledPackages(flags);
                return list == null ? new ArrayList<PackageInfo>() : list;
            } catch (Throwable t) {
                return new ArrayList<>();
            }
        }

        @Override
        public int getBackgroundActivityStatus(String packageName, int userId) {
            if (packageName == null) {
                return 0;
            }
            int uid = uidFor(packageName, userId);
            if (uid >= 0) {
                try {
                    int inBg = mAppOps.unsafeCheckOpNoThrow(
                            OP_RUN_IN_BACKGROUND, uid, packageName);
                    int anyBg = mAppOps.unsafeCheckOpNoThrow(
                            OP_RUN_ANY_IN_BACKGROUND, uid, packageName);
                    if (isRestricted(inBg) || isRestricted(anyBg)) {
                        return 1;
                    }
                    if (inBg == android.app.AppOpsManager.MODE_ALLOWED
                            || anyBg == android.app.AppOpsManager.MODE_ALLOWED) {
                        return 0;
                    }
                } catch (Throwable ignored) {
                    // Fall through to the persisted shim state.
                }
            }
            return mPrefs.getInt(PREF_BG + packageName, 0) != 0 ? 1 : 0;
        }

        @Override
        public int setBackgroundActivityStatus(String packageName, int uid, int status,
                boolean flag) {
            if (packageName == null) {
                return -1;
            }
            // status is the POLevel ordinal: 0 = no optimizer, 1 = intelligent,
            // 2 = enhance (forced). Both 1 and 2 restrict background activity.
            boolean wasRestricted = mPrefs.getInt(PREF_BG + packageName, 0) != 0;
            mPrefs.edit().putInt(PREF_BG + packageName, status).apply();
            int realUid = uid > 0 ? uid : uidFor(packageName, -1);
            if (realUid < 0) {
                return 0;
            }
            int mode = status != 0
                    ? android.app.AppOpsManager.MODE_IGNORED
                    : android.app.AppOpsManager.MODE_ALLOWED;
            boolean ok = false;
            ok |= setOp(OP_RUN_IN_BACKGROUND, realUid, packageName, mode);
            ok |= setOp(OP_RUN_ANY_IN_BACKGROUND, realUid, packageName, mode);
            // AppOps cannot be written with a testkey signature (the permission
            // is signature|installer|verifier|role), so also drive the app
            // standby bucket, which is grantable to a priv-app.
            boolean bucket = false;
            if (status != 0) {
                bucket = setStandbyBucket(packageName, STANDBY_BUCKET_RESTRICTED);
                if (status == 2) {
                    forceStop(packageName);
                } else {
                    try {
                        mAm.killBackgroundProcesses(packageName);
                    } catch (Throwable ignored) {
                    }
                }
            } else if (wasRestricted) {
                bucket = setStandbyBucket(packageName, STANDBY_BUCKET_DEFAULT);
            }
            android.util.Log.d("CTAShim", "setBackgroundActivityStatus " + packageName
                    + " uid=" + realUid + " status=" + status + " appops=" + ok
                    + " bucket=" + bucket);
            return 0; // persisted state is authoritative for the UI
        }

        @Override
        public List<RunningAppProcessInfo> getRuntimeAppProcesses() {
            ArrayList<RunningAppProcessInfo> out = new ArrayList<>();
            try {
                List<RunningAppProcessInfo> running = mAm.getRunningAppProcesses();
                if (running != null && running.size() > 1) {
                    for (RunningAppProcessInfo info : running) {
                        // PowerOptimizer reads pkgList[0] without a null check.
                        if (info != null && info.pkgList != null && info.pkgList.length > 0) {
                            out.add(info);
                        }
                    }
                    if (!out.isEmpty()) {
                        return out;
                    }
                }
            } catch (Throwable ignored) {
            }
            // A non-privileged caller only sees its own process. Synthesize a
            // best-effort list from UsageStats so the Running tab is not empty.
            try {
                long now = System.currentTimeMillis();
                List<UsageStats> stats = mUsm.queryUsageStats(
                        UsageStatsManager.INTERVAL_DAILY, now - 24L * 3600L * 1000L, now);
                if (stats == null) {
                    return out;
                }
                Set<String> seen = new LinkedHashSet<>();
                for (UsageStats s : stats) {
                    if (s == null || s.getPackageName() == null) {
                        continue;
                    }
                    if (s.getLastTimeUsed() < now - 24L * 3600L * 1000L) {
                        continue;
                    }
                    if (!seen.add(s.getPackageName())) {
                        continue;
                    }
                    RunningAppProcessInfo info = new RunningAppProcessInfo(
                            s.getPackageName(), 0, new String[]{s.getPackageName()});
                    info.importance = RunningAppProcessInfo.IMPORTANCE_FOREGROUND;
                    int uid = uidFor(s.getPackageName(), -1);
                    if (uid >= 0) {
                        info.uid = uid;
                    }
                    out.add(info);
                    if (out.size() >= 100) {
                        break;
                    }
                }
            } catch (Throwable ignored) {
            }
            return out;
        }

        @Override
        public int killSelectedRuntimeApps(String[] packageNames) {
            if (packageNames == null) {
                return 0;
            }
            int count = 0;
            for (String pkg : packageNames) {
                if (pkg == null) {
                    continue;
                }
                try {
                    mAm.killBackgroundProcesses(pkg);
                    count++;
                } catch (Throwable ignored) {
                }
            }
            return count;
        }

        @Override
        public List<BatteryParcelable> getUsageList() {
            // BatteryStats power breakdown is not accessible without a
            // platform-signed agent; return an empty (never null) list.
            return new ArrayList<>();
        }

        @Override
        public double getTotalPower() {
            return 0.0d;
        }

        @Override
        public double removeHiddenBatterySippers(List<BatteryParcelable> list) {
            return 0.0d;
        }

        @Override
        public List<AppPermissionGroupPO> getPermissionList(String packageName) {
            ArrayList<AppPermissionGroupPO> out = new ArrayList<>();
            if (packageName == null) {
                return out;
            }
            try {
                PackageInfo pi = mPm.getPackageInfo(packageName,
                        PackageManager.GET_PERMISSIONS);
                Set<String> requested = new LinkedHashSet<>();
                if (pi.requestedPermissions != null) {
                    for (String p : pi.requestedPermissions) {
                        requested.add(p);
                    }
                }
                if (requested.contains("android.permission.CAMERA")) {
                    out.add(new AppPermissionGroupPO(GROUP_CAMERA, "android",
                            "Camera", "Take pictures and record video",
                            "Camera access", 0,
                            mPm.checkPermission("android.permission.CAMERA", packageName)
                                    == PackageManager.PERMISSION_GRANTED));
                }
                if (requested.contains("android.permission.ACCESS_FINE_LOCATION")
                        || requested.contains("android.permission.ACCESS_COARSE_LOCATION")) {
                    boolean granted =
                            mPm.checkPermission("android.permission.ACCESS_FINE_LOCATION",
                                    packageName) == PackageManager.PERMISSION_GRANTED
                            || mPm.checkPermission("android.permission.ACCESS_COARSE_LOCATION",
                                    packageName) == PackageManager.PERMISSION_GRANTED;
                    out.add(new AppPermissionGroupPO(GROUP_LOCATION, "android",
                            "Location", "Use the device location",
                            "Location access", 0, granted));
                }
                // NETWORK is reported by the original CTA for background data;
                // expose it only if the package is background-restricted.
                if (getBackgroundActivityStatus(packageName, -1) == 1) {
                    out.add(new AppPermissionGroupPO(GROUP_NETWORK, "com.sonymobile.cta",
                            "Network", "Background network access",
                            "Background network", 0, true));
                }
            } catch (Throwable ignored) {
            }
            return out;
        }

        @Override
        public int setPermission(String packageName, String permissionName, boolean granted) {
            if (packageName == null || permissionName == null) {
                return -1;
            }
            String[] perms;
            if (GROUP_CAMERA.equals(permissionName)) {
                perms = new String[]{"android.permission.CAMERA"};
            } else if (GROUP_LOCATION.equals(permissionName)) {
                perms = new String[]{
                        "android.permission.ACCESS_FINE_LOCATION",
                        "android.permission.ACCESS_COARSE_LOCATION"};
            } else if (GROUP_NETWORK.equals(permissionName)) {
                return setBackgroundActivityStatus(packageName,
                        uidFor(packageName, -1), granted ? 1 : 0, false);
            } else {
                return -1;
            }
            UserHandle handle = Process.myUserHandle();
            boolean ok = false;
            for (String perm : perms) {
                try {
                    Method m = PackageManager.class.getDeclaredMethod(
                            granted ? "grantRuntimePermission" : "revokeRuntimePermission",
                            String.class, String.class, UserHandle.class);
                    m.setAccessible(true);
                    m.invoke(mPm, packageName, perm, handle);
                    ok = true;
                } catch (Throwable ignored) {
                }
            }
            return ok ? 0 : -1;
        }

        @Override
        public int getDischargeAmount() {
            return 0;
        }

        @Override
        public long[] getProcessPss(int[] pids) {
            if (pids == null) {
                return new long[0];
            }
            long[] out = new long[pids.length];
            try {
                MemoryInfo[] infos = mAm.getProcessMemoryInfo(pids);
                if (infos != null) {
                    int n = Math.min(infos.length, out.length);
                    for (int i = 0; i < n; i++) {
                        out[i] = infos[i] == null ? 0 : infos[i].getTotalPss();
                    }
                }
            } catch (Throwable ignored) {
            }
            return out;
        }

        @Override
        public int getAgentVersion() {
            // 5 == CTA_AGENT_VERSION_AUTO_START_SUPPORT: enables the AutoStart tab.
            return 5;
        }

        @Override
        public boolean isApp64Bit(String packageName) {
            try {
                ApplicationInfo ai = mPm.getApplicationInfo(packageName, 0);
                // Public SDK has no primaryCpuAbi; nativeLibraryDir is sufficient
                // for apps that ship native code.
                String dir = ai.nativeLibraryDir;
                return dir != null && (dir.endsWith("/lib64") || dir.contains("/lib64/"));
            } catch (Throwable t) {
                return false;
            }
        }

        @Override
        public int getPOPackageListPermission() {
            // Must be 1 or PowerOptimizer refuses to build its app list.
            return 1;
        }

        @Override
        public boolean isAutoStartSupported() {
            return true;
        }

        @Override
        public List<AutoStartParcelable> getAutoStartApps() {
            ArrayList<AutoStartParcelable> out = new ArrayList<>();
            Set<String> packages = new LinkedHashSet<>();
            try {
                Intent launcher = new Intent(Intent.ACTION_MAIN);
                launcher.addCategory(Intent.CATEGORY_LAUNCHER);
                List<android.content.pm.ResolveInfo> ris =
                        mPm.queryIntentActivities(launcher, 0);
                if (ris != null) {
                    for (android.content.pm.ResolveInfo ri : ris) {
                        if (ri.activityInfo != null && ri.activityInfo.packageName != null) {
                            packages.add(ri.activityInfo.packageName);
                        }
                    }
                }
            } catch (Throwable ignored) {
            }
            for (String pkg : packages) {
                out.add(new AutoStartParcelable(pkg, getAutoStartStatus(pkg)));
            }
            return out;
        }

        @Override
        public void setAutoStartStatus(String packageName, int status) {
            if (packageName == null) {
                return;
            }
            mPrefs.edit().putInt(PREF_AUTO + packageName, status == 0 ? 0 : 1).apply();
        }

        @Override
        public int getAutoStartStatus(String packageName) {
            if (packageName == null) {
                return 1;
            }
            return mPrefs.getInt(PREF_AUTO + packageName, 1);
        }
    }

    private boolean setOp(String op, int uid, String pkg, int mode) {
        try {
            // AppOpsManager.setMode(String,int,String,int) is @SystemApi and not
            // present in the public SDK. It is reachable via reflection only if
            // hidden-API enforcement allows it (userdebug/permissive or
            // hidden_api_policy=1). Failures are non-fatal.
            Method m = android.app.AppOpsManager.class.getDeclaredMethod(
                    "setMode", String.class, int.class, String.class, int.class);
            m.setAccessible(true);
            m.invoke(mAppOps, op, uid, pkg, mode);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean setStandbyBucket(String pkg, int bucket) {
        try {
            // UsageStatsManager.setAppStandbyBucket(String,int) is @SystemApi;
            // requires CHANGE_APP_IDLE_STATE (signature|privileged), granted
            // through the privapp allowlist.
            Method m = UsageStatsManager.class.getDeclaredMethod(
                    "setAppStandbyBucket", String.class, int.class);
            m.setAccessible(true);
            m.invoke(mUsm, pkg, bucket);
            return true;
        } catch (Throwable t) {
            android.util.Log.d("CTAShim", "setStandbyBucket " + pkg + "=" + bucket
                    + " failed: " + t);
            return false;
        }
    }

    private boolean forceStop(String pkg) {
        try {
            Method m = ActivityManager.class.getDeclaredMethod(
                    "forceStopPackage", String.class);
            m.setAccessible(true);
            m.invoke(mAm, pkg);
            return true;
        } catch (Throwable t) {
            android.util.Log.d("CTAShim", "forceStop " + pkg + " failed: " + t);
            return false;
        }
    }

    private static boolean isRestricted(int mode) {
        return mode == android.app.AppOpsManager.MODE_IGNORED
                || mode == android.app.AppOpsManager.MODE_ERRORED;
    }

    private int uidFor(String pkg, int userId) {
        try {
            ApplicationInfo ai = mPm.getApplicationInfo(pkg, 0);
            if (userId >= 0 && userId != ai.uid / 100000) {
                return userId * 100000 + (ai.uid % 100000);
            }
            return ai.uid;
        } catch (Throwable t) {
            return -1;
        }
    }
}
