package com.sonymobile.cta.util;

import android.os.Parcel;
import android.os.Parcelable;
import android.text.TextUtils;

/** Wire format copied from PowerOptimizer's com.sonymobile.cta.util.AppPermissionGroupPO. */
public class AppPermissionGroupPO implements Parcelable {

    public String mName;
    public String mDeclaringPackage;
    public CharSequence mLabel;
    public CharSequence mDescription;
    public CharSequence mDescriptionDetail;
    public int mIconResId;
    public boolean mGranted;

    public AppPermissionGroupPO(String name, String declaringPackage, CharSequence label,
            CharSequence description, CharSequence descriptionDetail, int iconResId,
            boolean granted) {
        this.mName = name;
        this.mDeclaringPackage = declaringPackage;
        this.mLabel = label;
        this.mDescription = description;
        this.mDescriptionDetail = descriptionDetail;
        this.mIconResId = iconResId;
        this.mGranted = granted;
    }

    protected AppPermissionGroupPO(Parcel in) {
        this.mName = in.readString();
        this.mDeclaringPackage = in.readString();
        this.mLabel = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
        this.mDescription = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
        this.mDescriptionDetail = TextUtils.CHAR_SEQUENCE_CREATOR.createFromParcel(in);
        this.mIconResId = in.readInt();
        this.mGranted = in.readByte() != 0;
    }

    @Override
    public int describeContents() {
        return 0;
    }

    @Override
    public void writeToParcel(Parcel dest, int flags) {
        dest.writeString(mName);
        dest.writeString(mDeclaringPackage);
        TextUtils.writeToParcel(mLabel, dest, 0);
        TextUtils.writeToParcel(mDescription, dest, 0);
        TextUtils.writeToParcel(mDescriptionDetail, dest, 0);
        dest.writeInt(mIconResId);
        dest.writeByte((byte) (mGranted ? 1 : 0));
    }

    public static final Creator<AppPermissionGroupPO> CREATOR =
            new Creator<AppPermissionGroupPO>() {
                @Override
                public AppPermissionGroupPO createFromParcel(Parcel in) {
                    return new AppPermissionGroupPO(in);
                }

                @Override
                public AppPermissionGroupPO[] newArray(int size) {
                    return new AppPermissionGroupPO[size];
                }
            };
}
