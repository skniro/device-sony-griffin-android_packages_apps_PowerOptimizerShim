package jp.co.sony.mc.poprovider.smartoptimizer;

import android.app.ActivityManager;
import android.app.AppOpsManager;
import android.app.usage.UsageStatsManager;
import android.content.ContentProvider;
import android.content.ContentUris;
import android.content.ContentValues;
import android.content.Context;
import android.content.SharedPreferences;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.database.Cursor;
import android.database.sqlite.SQLiteDatabase;
import android.database.sqlite.SQLiteOpenHelper;
import android.net.Uri;

import java.lang.reflect.Method;
import java.util.Arrays;
import java.util.HashSet;
import java.util.List;
import java.util.Set;

/**
 * Replacement for Sony's PoProvider (jp.co.sony.mc.poprovider).
 *
 * PowerOptimizer only shows an app in the "节能优化" list when the provider
 * returns a row for it (SmartOptSettingDB.readWBItem returns 0xf = "skip" when
 * the query has no row). The stock provider's DB is seeded by Sony's CTA agent,
 * which does not exist on this port. This provider therefore synthesises a
 * default row (status 0 = PO_LEVEL_NO_OPTIMIZER) for every installed
 * non-system app on query, and persists status updates written by
 * PowerOptimizer.
 *
 * Tables/columns match the stock provider:
 *   AppLists(_id, name, status)      status: 0 none, 1 intelligent, 2 enhance
 *   SwitchStatus(_id, name, status)  name="auto_optimizer"
 */
public class OptimizerProvider extends ContentProvider {

    private static final String AUTHORITY = "jp.co.sony.mc.poprovider.OptimizerProvider";
    static final String TABLE_APPS = "AppLists";
    static final String TABLE_SWITCH = "SwitchStatus";

    private static final String COL_ID = "_id";
    private static final String COL_NAME = "name";
    private static final String COL_STATUS = "status";

    private static final String OP_RUN_IN_BACKGROUND = "android:run_in_background";
    private static final String OP_RUN_ANY_IN_BACKGROUND = "android:run_any_in_background";

    private static final String PREFS = "poprov_shim";
    private static final String PREF_APPLIED = "applied_";

    private static final int STANDBY_BUCKET_DEFAULT = 0;
    private static final int STANDBY_BUCKET_RESTRICTED = 45;

    private static final Set<String> SELF_PACKAGES = new HashSet<>(Arrays.asList(
            "com.sonymobile.cta",
            "jp.co.sony.mc.poprovider",
            "com.sonymobile.smartoptimizer"));

    private DB mDb;
    private SharedPreferences mPrefs;

    private static final class DB extends SQLiteOpenHelper {
        private static final int VERSION = 1;

        DB(Context context) {
            super(context, "optimizer.db", null, VERSION);
        }

        @Override
        public void onCreate(SQLiteDatabase db) {
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_APPS
                    + "(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "name VARCHAR NOT NULL,"
                    + "status INTEGER NOT NULL DEFAULT 0);");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_apps_name ON "
                    + TABLE_APPS + "(name);");
            db.execSQL("CREATE TABLE IF NOT EXISTS " + TABLE_SWITCH
                    + "(_id INTEGER PRIMARY KEY AUTOINCREMENT,"
                    + "name VARCHAR NOT NULL,"
                    + "status INTEGER NOT NULL DEFAULT 0);");
            db.execSQL("CREATE UNIQUE INDEX IF NOT EXISTS idx_switch_name ON "
                    + TABLE_SWITCH + "(name);");
        }

        @Override
        public void onUpgrade(SQLiteDatabase db, int oldVersion, int newVersion) {
            db.execSQL("DROP TABLE IF EXISTS " + TABLE_APPS + ";");
            db.execSQL("DROP TABLE IF EXISTS " + TABLE_SWITCH + ";");
            onCreate(db);
        }
    }

    @Override
    public boolean onCreate() {
        mDb = new DB(getContext());
        mPrefs = getContext().getSharedPreferences(PREFS, Context.MODE_PRIVATE);
        return true;
    }

    private static String tableFor(Uri uri) {
        List<String> segments = uri.getPathSegments();
        if (segments.isEmpty()) {
            return null;
        }
        String last = segments.get(segments.size() - 1);
        if (TABLE_APPS.equals(last)) {
            return TABLE_APPS;
        }
        if (TABLE_SWITCH.equals(last)) {
            return TABLE_SWITCH;
        }
        return null;
    }

    /** Insert a default row for every installed non-system app. */
    private void syncInstalledApps(SQLiteDatabase db) {
        PackageManager pm = getContext().getPackageManager();
        List<ApplicationInfo> apps =
                pm.getInstalledApplications(PackageManager.MATCH_DISABLED_COMPONENTS);
        if (apps == null || apps.isEmpty()) {
            return;
        }
        db.beginTransaction();
        try {
            for (ApplicationInfo ai : apps) {
                if (ai == null) {
                    continue;
                }
                // Same filter PowerOptimizer applies in reLoadAppEntriesNew():
                // skip FLAG_SYSTEM (1) and FLAG_UPDATED_SYSTEM_APP (0x80).
                if ((ai.flags & ApplicationInfo.FLAG_SYSTEM) != 0) {
                    continue;
                }
                if ((ai.flags & ApplicationInfo.FLAG_UPDATED_SYSTEM_APP) != 0) {
                    continue;
                }
                ContentValues cv = new ContentValues(2);
                cv.put(COL_NAME, ai.packageName);
                cv.put(COL_STATUS, 0);
                db.insertWithOnConflict(TABLE_APPS, null, cv,
                        SQLiteDatabase.CONFLICT_IGNORE);
            }
            db.setTransactionSuccessful();
        } finally {
            db.endTransaction();
        }
    }

    @Override
    public Cursor query(Uri uri, String[] projection, String selection,
            String[] selectionArgs, String sortOrder) {
        String table = tableFor(uri);
        if (table == null) {
            return null;
        }
        SQLiteDatabase db = mDb.getWritableDatabase();
        if (TABLE_APPS.equals(table)) {
            syncInstalledApps(db);
        }
        Cursor cursor = db.query(table, projection, selection, selectionArgs,
                null, null, sortOrder);
        Context context = getContext();
        if (cursor != null && context != null) {
            cursor.setNotificationUri(context.getContentResolver(), uri);
        }
        return cursor;
    }

    @Override
    public Uri insert(Uri uri, ContentValues values) {
        String table = tableFor(uri);
        if (table == null) {
            return null;
        }
        if (values == null) {
            values = new ContentValues();
        }
        if (!values.containsKey(COL_STATUS)) {
            values.put(COL_STATUS, 0);
        }
        SQLiteDatabase db = mDb.getWritableDatabase();
        long id = db.insertWithOnConflict(table, null, values,
                SQLiteDatabase.CONFLICT_IGNORE);
        if (id < 0) {
            return null;
        }
        Uri item = ContentUris.withAppendedId(uri, id);
        if (TABLE_APPS.equals(table)) {
            enforce(values.getAsString(COL_NAME), values.getAsInteger(COL_STATUS));
        }
        notifyChange(uri);
        return item;
    }

    @Override
    public int update(Uri uri, ContentValues values, String selection,
            String[] selectionArgs) {
        String table = tableFor(uri);
        if (table == null) {
            return 0;
        }
        SQLiteDatabase db = mDb.getWritableDatabase();
        int count = db.update(table, values, selection, selectionArgs);
        if (count == 0 && selectionArgs != null && selectionArgs.length == 1
                && isNameSelection(selection)) {
            // Upstream SmartOptSettingDB.writeWBItem() queries first and then
            // calls update() when a row exists. Rows may not exist yet for a
            // freshly seen package, so upsert by name here.
            ContentValues cv = new ContentValues(values);
            cv.put(COL_NAME, selectionArgs[0]);
            if (!cv.containsKey(COL_STATUS)) {
                cv.put(COL_STATUS, 0);
            }
            db.insertWithOnConflict(table, null, cv,
                    SQLiteDatabase.CONFLICT_REPLACE);
            count = 1;
        }
        if (count > 0 && TABLE_APPS.equals(table)) {
            if (isNameSelection(selection) && selectionArgs != null
                    && selectionArgs.length == 1) {
                Integer status = values == null ? null : values.getAsInteger(COL_STATUS);
                enforce(selectionArgs[0],
                        status != null ? status : readStatus(selectionArgs[0]));
            } else {
                enforceAll();
            }
        }
        if (count > 0) {
            notifyChange(uri);
        }
        return count;
    }

    private int readStatus(String pkg) {
        try (Cursor c = mDb.getReadableDatabase().query(TABLE_APPS,
                new String[]{COL_STATUS}, "name=?", new String[]{pkg},
                null, null, null)) {
            return c.moveToFirst() ? c.getInt(0) : 0;
        }
    }

    private static boolean isNameSelection(String selection) {
        if (selection == null) {
            return false;
        }
        String s = selection.replace(" ", "").toLowerCase();
        return "name=?".equals(s);
    }

    @Override
    public int delete(Uri uri, String selection, String[] selectionArgs) {
        String table = tableFor(uri);
        if (table == null) {
            return 0;
        }
        int count = mDb.getWritableDatabase()
                .delete(table, selection, selectionArgs);
        if (count > 0 && TABLE_APPS.equals(table)
                && isNameSelection(selection) && selectionArgs != null
                && selectionArgs.length == 1) {
            // Removing an app from the list restores the default background policy.
            enforce(selectionArgs[0], 0);
        }
        if (count > 0) {
            notifyChange(uri);
        }
        return count;
    }

    /** Apply AppOps for every stored AppLists row (used after bulk updates). */
    private void enforceAll() {
        try (Cursor c = mDb.getReadableDatabase().query(TABLE_APPS,
                new String[]{COL_NAME, COL_STATUS}, null, null, null, null, null)) {
            while (c.moveToNext()) {
                enforce(c.getString(0), c.getInt(1));
            }
        } catch (Throwable t) {
            android.util.Log.w("PoProvShim", "enforceAll failed", t);
        }
    }

    /**
     * Map a PO level onto AppOps. 1 (intelligent): restrict background;
     * 2 (enhance/forced): also restrict any-in-background; 0: restore default.
     */
    private void enforce(String pkg, Integer statusObj) {
        if (pkg == null || SELF_PACKAGES.contains(pkg)) {
            return;
        }
        int status = statusObj == null ? 0 : statusObj;
        SharedPreferences prefs = mPrefs;
        boolean wasRestricted = prefs != null && prefs.getBoolean(PREF_APPLIED + pkg, false);
        try {
            int uid = getContext().getPackageManager()
                    .getApplicationInfo(pkg, 0).uid;
            int inBg = status != 0 ? AppOpsManager.MODE_IGNORED : AppOpsManager.MODE_DEFAULT;
            int anyBg = status == 2 ? AppOpsManager.MODE_IGNORED : AppOpsManager.MODE_DEFAULT;
            if (status != 0) {
                setOp(OP_RUN_IN_BACKGROUND, uid, pkg, inBg);
                setOp(OP_RUN_ANY_IN_BACKGROUND, uid, pkg, anyBg);
                // AppOps needs MANAGE_APP_OPS_MODES (not grantable to a testkey
                // priv-app), so use the app standby bucket, which only needs
                // CHANGE_APP_IDLE_STATE (signature|privileged).
                boolean bucket = setStandbyBucket(pkg, STANDBY_BUCKET_RESTRICTED);
                if (prefs != null) {
                    prefs.edit().putBoolean(PREF_APPLIED + pkg, true).apply();
                }
                if (!wasRestricted) {
                    if (status == 2) {
                        forceStop(pkg);
                    } else {
                        ActivityManager am = (ActivityManager) getContext()
                                .getSystemService(Context.ACTIVITY_SERVICE);
                        am.killBackgroundProcesses(pkg);
                    }
                }
                android.util.Log.d("PoProvShim", "enforce " + pkg + " status=" + status
                        + " bucket=" + bucket);
            } else if (wasRestricted) {
                setOp(OP_RUN_IN_BACKGROUND, uid, pkg, AppOpsManager.MODE_DEFAULT);
                setOp(OP_RUN_ANY_IN_BACKGROUND, uid, pkg, AppOpsManager.MODE_DEFAULT);
                setStandbyBucket(pkg, STANDBY_BUCKET_DEFAULT);
                if (prefs != null) {
                    prefs.edit().remove(PREF_APPLIED + pkg).apply();
                }
                android.util.Log.d("PoProvShim", "restore " + pkg);
            }
        } catch (Throwable t) {
            android.util.Log.d("PoProvShim", "enforce " + pkg + " status=" + status
                    + " failed: " + t);
        }
    }

    private boolean setStandbyBucket(String pkg, int bucket) {
        try {
            Method m = UsageStatsManager.class.getDeclaredMethod(
                    "setAppStandbyBucket", String.class, int.class);
            m.setAccessible(true);
            UsageStatsManager usm = (UsageStatsManager) getContext()
                    .getSystemService(Context.USAGE_STATS_SERVICE);
            m.invoke(usm, pkg, bucket);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean forceStop(String pkg) {
        try {
            Method m = ActivityManager.class.getDeclaredMethod(
                    "forceStopPackage", String.class);
            m.setAccessible(true);
            ActivityManager am = (ActivityManager) getContext()
                    .getSystemService(Context.ACTIVITY_SERVICE);
            m.invoke(am, pkg);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    private boolean setOp(String op, int uid, String pkg, int mode) {
        try {
            // AppOpsManager.setMode(String,int,String,int) is @SystemApi. This
            // package must be a priv-app with MANAGE_APP_OPS_MODES and listed
            // in the hidden-API whitelist for the reflection to be allowed.
            Method m = AppOpsManager.class.getDeclaredMethod(
                    "setMode", String.class, int.class, String.class, int.class);
            m.setAccessible(true);
            AppOpsManager aom = (AppOpsManager) getContext()
                    .getSystemService(Context.APP_OPS_SERVICE);
            m.invoke(aom, op, uid, pkg, mode);
            return true;
        } catch (Throwable t) {
            return false;
        }
    }

    @Override
    public String getType(Uri uri) {
        String table = tableFor(uri);
        if (TABLE_APPS.equals(table)) {
            return "vnd.android.cursor.dir/vnd.smartOptimizer.profile";
        }
        if (TABLE_SWITCH.equals(table)) {
            return "vnd.android.cursor.dir/vnd.smartOptimizer.switch";
        }
        return null;
    }

    private void notifyChange(Uri uri) {
        Context context = getContext();
        if (context != null) {
            context.getContentResolver().notifyChange(uri, null);
        }
    }
}
