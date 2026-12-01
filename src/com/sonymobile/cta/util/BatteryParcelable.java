package com.sonymobile.cta.util;

import android.os.Parcel;
import android.os.Parcelable;

/** Wire format copied from PowerOptimizer's com.sonymobile.cta.util.BatteryParcelable. */
public class BatteryParcelable implements Parcelable {

    public String type;
    public int userId;
    public int uid;
    public String[] mPackages;
    public double wifiPowerMah;
    public double cpuPowerMah;
    public double wakeLockPowerMah;
    public double sensorPowerMah;
    public double flashlightPowerMah;
    public double bluetoothPowerMah;
    public double cameraPowerMah;
    public double gpsPowerMah;
    public double mobileRadioPowerMah;
    public double audioPowerMah;
    public double videoPowerMah;
    public double usagePowerMah;
    public double totalPowerMah;

    public BatteryParcelable(String type, int userId, int uid, String[] packages,
            double wifiPowerMah, double cpuPowerMah, double wakeLockPowerMah,
            double sensorPowerMah, double flashlightPowerMah, double bluetoothPowerMah,
            double cameraPowerMah, double gpsPowerMah, double mobileRadioPowerMah,
            double audioPowerMah, double videoPowerMah, double usagePowerMah,
            double totalPowerMah) {
        this.type = type;
        this.userId = userId;
        this.uid = uid;
        this.mPackages = packages;
        this.wifiPowerMah = wifiPowerMah;
        this.cpuPowerMah = cpuPowerMah;
        this.wakeLockPowerMah = wakeLockPowerMah;
        this.sensorPowerMah = sensorPowerMah;
        this.flashlightPowerMah = flashlightPowerMah;
        this.bluetoothPowerMah = bluetoothPowerMah;
        this.cameraPowerMah = cameraPowerMah;
        this.gpsPowerMah = gpsPowerMah;
        this.mobileRadioPowerMah = mobileRadioPowerMah;
        this.audioPowerMah = audioPowerMah;
        this.videoPowerMah = videoPowerMah;
        this.usagePowerMah = usagePowerMah;
        this.totalPowerMah = totalPowerMah;
    }

    protected BatteryParcelable(Parcel in) {
        this.type = in.readString();
        this.userId = in.readInt();
        this.uid = in.readInt();
        this.mPackages = in.createStringArray();
        this.wifiPowerMah = in.readDouble();
        this.cpuPowerMah = in.readDouble();
        this.wakeLockPowerMah = in.readDouble();
        this.sensorPowerMah = in.readDouble();
        this.flashlightPowerMah = in.readDouble();
        this.bluetoothPowerMah = in.readDouble();
        this.cameraPowerMah = in.readDouble();
        this.gpsPowerMah = in.readDouble();
        this.mobileRadioPowerMah = in.readDouble();
        this.audioPowerMah = in.readDouble();
        this.videoPowerMah = in.readDouble();
        this.usagePowerMah = in.readDouble();
        this.totalPowerMah = in.readDouble();
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(type);
        dest.writeInt(userId);
        dest.writeInt(uid);
        dest.writeStringArray(mPackages);
        dest.writeDouble(wifiPowerMah);
        dest.writeDouble(cpuPowerMah);
        dest.writeDouble(wakeLockPowerMah);
        dest.writeDouble(sensorPowerMah);
        dest.writeDouble(flashlightPowerMah);
        dest.writeDouble(bluetoothPowerMah);
        dest.writeDouble(cameraPowerMah);
        dest.writeDouble(gpsPowerMah);
        dest.writeDouble(mobileRadioPowerMah);
        dest.writeDouble(audioPowerMah);
        dest.writeDouble(videoPowerMah);
        dest.writeDouble(usagePowerMah);
        dest.writeDouble(totalPowerMah);
    }

    public static final Creator<BatteryParcelable> CREATOR =
            new Creator<BatteryParcelable>() {
                @Override
                public BatteryParcelable createFromParcel(Parcel in) {
                    return new BatteryParcelable(in);
                }

                @Override
                public BatteryParcelable[] newArray(int size) {
                    return new BatteryParcelable[size];
                }
            };
}
