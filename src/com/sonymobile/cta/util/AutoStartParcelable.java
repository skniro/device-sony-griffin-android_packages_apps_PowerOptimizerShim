package com.sonymobile.cta.util;

import android.os.Parcel;
import android.os.Parcelable;

/** Wire format copied from PowerOptimizer's com.sonymobile.cta.util.AutoStartParcelable. */
public class AutoStartParcelable implements Parcelable {

    public String mPackageName;
    public int mStatus;

    public AutoStartParcelable(String packageName, int status) {
        this.mPackageName = packageName;
        this.mStatus = status;
    }

    protected AutoStartParcelable(Parcel in) {
        this.mPackageName = in.readString();
        this.mStatus = in.readInt();
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(mPackageName);
        dest.writeInt(mStatus);
    }

    public static final Creator<AutoStartParcelable> CREATOR =
            new Creator<AutoStartParcelable>() {
                @Override
                public AutoStartParcelable createFromParcel(Parcel in) {
                    return new AutoStartParcelable(in);
                }

                @Override
                public AutoStartParcelable[] newArray(int size) {
                    return new AutoStartParcelable[size];
                }
            };
}
