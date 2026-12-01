package com.sonymobile.cta.util;

import android.app.ActivityManager.RunningAppProcessInfo;
import android.content.pm.PackageInfo;
import android.os.Binder;
import android.os.IBinder;
import android.os.IInterface;
import android.os.Parcel;
import android.os.RemoteException;

import java.util.List;

/**
 * Hand-written equivalent of the AIDL interface embedded in Sony PowerOptimizer.
 * Descriptor and transaction codes are copied from PowerOptimizer 14.0.A.0.8
 * (com.sonymobile.smartoptimizer) classes.dex:
 *   com/sonymobile/cta/util/IPowerOptimizerInterface$Stub
 *
 * Do not reorder the methods: onTransact transaction numbers must stay identical
 * to the client's IPowerOptimizerInterface$Stub$Proxy.
 */
public interface IPowerOptimizerInterface extends IInterface {

    List<PackageInfo> getInstalledPackages(int flags) throws RemoteException;

    int getBackgroundActivityStatus(String packageName, int userId) throws RemoteException;

    int setBackgroundActivityStatus(String packageName, int uid, int status, boolean flag)
            throws RemoteException;

    List<RunningAppProcessInfo> getRuntimeAppProcesses() throws RemoteException;

    int killSelectedRuntimeApps(String[] packageNames) throws RemoteException;

    List<BatteryParcelable> getUsageList() throws RemoteException;

    double getTotalPower() throws RemoteException;

    double removeHiddenBatterySippers(List<BatteryParcelable> list) throws RemoteException;

    List<AppPermissionGroupPO> getPermissionList(String packageName) throws RemoteException;

    int setPermission(String packageName, String permissionName, boolean granted)
            throws RemoteException;

    int getDischargeAmount() throws RemoteException;

    long[] getProcessPss(int[] pids) throws RemoteException;

    int getAgentVersion() throws RemoteException;

    boolean isApp64Bit(String packageName) throws RemoteException;

    int getPOPackageListPermission() throws RemoteException;

    boolean isAutoStartSupported() throws RemoteException;

    List<AutoStartParcelable> getAutoStartApps() throws RemoteException;

    void setAutoStartStatus(String packageName, int status) throws RemoteException;

    int getAutoStartStatus(String packageName) throws RemoteException;

    abstract class Stub extends Binder implements IPowerOptimizerInterface {
        public static final String DESCRIPTOR =
                "com.sonymobile.cta.util.IPowerOptimizerInterface";

        static final int TRANSACTION_getInstalledPackages = 1;
        static final int TRANSACTION_getBackgroundActivityStatus = 2;
        static final int TRANSACTION_setBackgroundActivityStatus = 3;
        static final int TRANSACTION_getRuntimeAppProcesses = 4;
        static final int TRANSACTION_killSelectedRuntimeApps = 5;
        static final int TRANSACTION_getUsageList = 6;
        static final int TRANSACTION_getTotalPower = 7;
        static final int TRANSACTION_removeHiddenBatterySippers = 8;
        static final int TRANSACTION_getPermissionList = 9;
        static final int TRANSACTION_setPermission = 10;
        static final int TRANSACTION_getDischargeAmount = 11;
        static final int TRANSACTION_getProcessPss = 12;
        static final int TRANSACTION_getAgentVersion = 13;
        static final int TRANSACTION_isApp64Bit = 14;
        static final int TRANSACTION_getPOPackageListPermission = 15;
        static final int TRANSACTION_isAutoStartSupported = 16;
        static final int TRANSACTION_getAutoStartApps = 17;
        static final int TRANSACTION_setAutoStartStatus = 18;
        static final int TRANSACTION_getAutoStartStatus = 19;

        private static final int TRANSACTION_GET_INTERFACE = 0x5f4e5446;

        public Stub() {
            attachInterface(this, DESCRIPTOR);
        }

        /**
         * Local binders are returned as-is. Remote proxies are intentionally not
         * implemented in this shim: the client (PowerOptimizer) always creates
         * its own IPowerOptimizerInterface$Stub$Proxy for a remote binder.
         */
        public static IPowerOptimizerInterface asInterface(IBinder obj) {
            if (obj == null) {
                return null;
            }
            IInterface iin = obj.queryLocalInterface(DESCRIPTOR);
            if (iin instanceof IPowerOptimizerInterface) {
                return (IPowerOptimizerInterface) iin;
            }
            return null;
        }

        @Override
        public IBinder asBinder() {
            return this;
        }

        @Override
        public boolean onTransact(int code, Parcel data, Parcel reply, int flags)
                throws RemoteException {
            switch (code) {
                case TRANSACTION_GET_INTERFACE:
                    reply.writeString(DESCRIPTOR);
                    return true;
                case TRANSACTION_getInstalledPackages: {
                    data.enforceInterface(DESCRIPTOR);
                    int _arg0 = data.readInt();
                    List<PackageInfo> _result = getInstalledPackages(_arg0);
                    reply.writeNoException();
                    reply.writeTypedList(_result);
                    return true;
                }
                case TRANSACTION_getBackgroundActivityStatus: {
                    data.enforceInterface(DESCRIPTOR);
                    String _arg0 = data.readString();
                    int _arg1 = data.readInt();
                    int _result = getBackgroundActivityStatus(_arg0, _arg1);
                    reply.writeNoException();
                    reply.writeInt(_result);
                    return true;
                }
                case TRANSACTION_setBackgroundActivityStatus: {
                    data.enforceInterface(DESCRIPTOR);
                    String _arg0 = data.readString();
                    int _arg1 = data.readInt();
                    int _arg2 = data.readInt();
                    boolean _arg3 = data.readInt() != 0;
                    int _result = setBackgroundActivityStatus(_arg0, _arg1, _arg2, _arg3);
                    reply.writeNoException();
                    reply.writeInt(_result);
                    return true;
                }
                case TRANSACTION_getRuntimeAppProcesses: {
                    data.enforceInterface(DESCRIPTOR);
                    List<RunningAppProcessInfo> _result = getRuntimeAppProcesses();
                    reply.writeNoException();
                    reply.writeTypedList(_result);
                    return true;
                }
                case TRANSACTION_killSelectedRuntimeApps: {
                    data.enforceInterface(DESCRIPTOR);
                    String[] _arg0 = data.createStringArray();
                    int _result = killSelectedRuntimeApps(_arg0);
                    reply.writeNoException();
                    reply.writeInt(_result);
                    return true;
                }
                case TRANSACTION_getUsageList: {
                    data.enforceInterface(DESCRIPTOR);
                    List<BatteryParcelable> _result = getUsageList();
                    reply.writeNoException();
                    reply.writeTypedList(_result);
                    return true;
                }
                case TRANSACTION_getTotalPower: {
                    data.enforceInterface(DESCRIPTOR);
                    double _result = getTotalPower();
                    reply.writeNoException();
                    reply.writeDouble(_result);
                    return true;
                }
                case TRANSACTION_removeHiddenBatterySippers: {
                    data.enforceInterface(DESCRIPTOR);
                    List<BatteryParcelable> _arg0 =
                            data.createTypedArrayList(BatteryParcelable.CREATOR);
                    double _result = removeHiddenBatterySippers(_arg0);
                    reply.writeNoException();
                    reply.writeDouble(_result);
                    return true;
                }
                case TRANSACTION_getPermissionList: {
                    data.enforceInterface(DESCRIPTOR);
                    String _arg0 = data.readString();
                    List<AppPermissionGroupPO> _result = getPermissionList(_arg0);
                    reply.writeNoException();
                    reply.writeTypedList(_result);
                    return true;
                }
                case TRANSACTION_setPermission: {
                    data.enforceInterface(DESCRIPTOR);
                    String _arg0 = data.readString();
                    String _arg1 = data.readString();
                    boolean _arg2 = data.readInt() != 0;
                    int _result = setPermission(_arg0, _arg1, _arg2);
                    reply.writeNoException();
                    reply.writeInt(_result);
                    return true;
                }
                case TRANSACTION_getDischargeAmount: {
                    data.enforceInterface(DESCRIPTOR);
                    int _result = getDischargeAmount();
                    reply.writeNoException();
                    reply.writeInt(_result);
                    return true;
                }
                case TRANSACTION_getProcessPss: {
                    data.enforceInterface(DESCRIPTOR);
                    int[] _arg0 = data.createIntArray();
                    long[] _result = getProcessPss(_arg0);
                    reply.writeNoException();
                    reply.writeLongArray(_result);
                    return true;
                }
                case TRANSACTION_getAgentVersion: {
                    data.enforceInterface(DESCRIPTOR);
                    int _result = getAgentVersion();
                    reply.writeNoException();
                    reply.writeInt(_result);
                    return true;
                }
                case TRANSACTION_isApp64Bit: {
                    data.enforceInterface(DESCRIPTOR);
                    String _arg0 = data.readString();
                    boolean _result = isApp64Bit(_arg0);
                    reply.writeNoException();
                    reply.writeInt(_result ? 1 : 0);
                    return true;
                }
                case TRANSACTION_getPOPackageListPermission: {
                    data.enforceInterface(DESCRIPTOR);
                    int _result = getPOPackageListPermission();
                    reply.writeNoException();
                    reply.writeInt(_result);
                    return true;
                }
                case TRANSACTION_isAutoStartSupported: {
                    data.enforceInterface(DESCRIPTOR);
                    boolean _result = isAutoStartSupported();
                    reply.writeNoException();
                    reply.writeInt(_result ? 1 : 0);
                    return true;
                }
                case TRANSACTION_getAutoStartApps: {
                    data.enforceInterface(DESCRIPTOR);
                    List<AutoStartParcelable> _result = getAutoStartApps();
                    reply.writeNoException();
                    reply.writeTypedList(_result);
                    return true;
                }
                case TRANSACTION_setAutoStartStatus: {
                    data.enforceInterface(DESCRIPTOR);
                    String _arg0 = data.readString();
                    int _arg1 = data.readInt();
                    setAutoStartStatus(_arg0, _arg1);
                    reply.writeNoException();
                    return true;
                }
                case TRANSACTION_getAutoStartStatus: {
                    data.enforceInterface(DESCRIPTOR);
                    String _arg0 = data.readString();
                    int _result = getAutoStartStatus(_arg0);
                    reply.writeNoException();
                    reply.writeInt(_result);
                    return true;
                }
                default:
                    return super.onTransact(code, data, reply, flags);
            }
        }
    }
}
