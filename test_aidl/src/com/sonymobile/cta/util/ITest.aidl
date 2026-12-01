package com.sonymobile.cta.util;
import android.content.pm.PackageInfo;
import com.sonymobile.cta.util.AutoStartParcelable;
import java.util.List;
interface ITest {
  List<PackageInfo> getInstalledPackages(int flags);
  List<AutoStartParcelable> getAutoStartApps();
  int getAgentVersion();
}
