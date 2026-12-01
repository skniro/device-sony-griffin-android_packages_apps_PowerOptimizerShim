#!/bin/bash
set +e
m=/tmp/portsys
umount $m 2>/dev/null
mkdir -p $m
mount -o loop,ro,noload /mnt/e/j9110/port/A14_v2/system.img $m || exit 1
echo "== top"; ls $m | head
for f in system/build.prop system/etc/prop.default; do
  echo "== $f"; grep -E 'ro.build.type|ro.build.tags|ro.debuggable|ro.secure|ro.build.version.release|ro.product.name' $m/$f 2>/dev/null
done
echo "== apps"; find $m -maxdepth 4 \( -name Settings.apk -o -name framework-res.apk \) 2>/dev/null
mkdir -p /mnt/e/j9110/work/poweropt_shim/work/portapps
cp $(find $m -maxdepth 4 -name Settings.apk | head -1) /mnt/e/j9110/work/poweropt_shim/work/portapps/Settings.apk 2>/dev/null
cp $(find $m -maxdepth 4 -name framework-res.apk | head -1) /mnt/e/j9110/work/poweropt_shim/work/portapps/framework-res.apk 2>/dev/null
echo "== selinux cfg"; ls $m/system/etc/selinux 2>/dev/null; grep -m2 -E 'SELINUX|selinux' $m/system/build.prop $m/system/etc/prop.default 2>/dev/null
umount $m
