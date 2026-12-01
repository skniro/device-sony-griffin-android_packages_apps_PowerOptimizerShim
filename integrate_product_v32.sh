#!/bin/bash
# Build product_v32.img from product_v30.img:
#   - remove the SFR jeux preload (user request)
#   - add Power Optimizer 15.0.A.0.5 (DE72, Sony app key, unmodified)
#   - add PoProviderShim (testkey) and CTAShim (testkey) as priv-apps
#   - add privapp-permissions and hidden-API whitelists
# Run inside WSL: bash /mnt/e/j9110/work/poweropt_shim/integrate_product_v31.sh
set -e

P=/mnt/e/j9110/port/A14_v2
SRC=$P/product_v30.img
DST=$P/product_v32.img
W=/mnt/e/j9110/work
SHIM=$W/poweropt_shim
CMDS=/tmp/poprov_v31_cmds.txt

[ -f "$SRC" ] || { echo "missing $SRC"; exit 1; }
[ -f "$SHIM/de72/PowerOptimizer.apk" ] || true
PO=$W/de72/extract/PowerOptimizer.apk
[ -f "$PO" ] || { echo "missing $PO"; exit 1; }

echo "== copy $SRC -> $DST"
cp --reflink=auto "$SRC" "$DST"

cat > "$CMDS" <<EOF
rm /priv-app/com.sfr.android.sfrjeux/com.sfr.android.sfrjeux.apk
rmdir /priv-app/com.sfr.android.sfrjeux
rm /etc/permissions/permissions_com.sfr.android.sfrjeux.xml
rm /etc/sysconfig/hiddenapi_com.sfr.android.sfrjeux.xml
mkdir /app/SmartOptimizer
mkdir /priv-app/PoProviderShim
mkdir /priv-app/CTAShim
write $PO /app/SmartOptimizer/SmartOptimizer.apk
write $SHIM/poprov/build/PoProviderShim.apk /priv-app/PoProviderShim/PoProviderShim.apk
write $SHIM/build/CTAShim.apk /priv-app/CTAShim/CTAShim.apk
write $SHIM/integration/privapp-permissions-poprov.xml /etc/permissions/privapp-permissions-poprov.xml
write $SHIM/integration/privapp-permissions-ctashim.xml /etc/permissions/privapp-permissions-ctashim.xml
write $SHIM/integration/cta-hiddenapi-whitelist.xml /etc/sysconfig/cta-hiddenapi-whitelist.xml
write $W/rro/loops_rro/LoopsDisplayOverlay.apk /overlay/LoopsDisplayOverlay.apk
write $W/rro/noripple/ChargingRippleDisableOverlay.apk /overlay/ChargingRippleDisableOverlay.apk
sif /app/SmartOptimizer mode 040755
sif /app/SmartOptimizer/SmartOptimizer.apk mode 0100644
sif /app/SmartOptimizer/SmartOptimizer.apk uid 0
sif /app/SmartOptimizer/SmartOptimizer.apk gid 0
sif /priv-app/PoProviderShim mode 040755
sif /priv-app/PoProviderShim/PoProviderShim.apk mode 0100644
sif /priv-app/PoProviderShim/PoProviderShim.apk uid 0
sif /priv-app/PoProviderShim/PoProviderShim.apk gid 0
sif /priv-app/CTAShim mode 040755
sif /priv-app/CTAShim/CTAShim.apk mode 0100644
sif /priv-app/CTAShim/CTAShim.apk uid 0
sif /priv-app/CTAShim/CTAShim.apk gid 0
sif /etc/permissions/privapp-permissions-poprov.xml mode 0100644
sif /etc/permissions/privapp-permissions-poprov.xml uid 0
sif /etc/permissions/privapp-permissions-poprov.xml gid 0
sif /etc/permissions/privapp-permissions-ctashim.xml mode 0100644
sif /etc/permissions/privapp-permissions-ctashim.xml uid 0
sif /etc/permissions/privapp-permissions-ctashim.xml gid 0
sif /etc/sysconfig/cta-hiddenapi-whitelist.xml mode 0100644
sif /etc/sysconfig/cta-hiddenapi-whitelist.xml uid 0
sif /etc/sysconfig/cta-hiddenapi-whitelist.xml gid 0
sif /overlay/LoopsDisplayOverlay.apk mode 0100644
sif /overlay/LoopsDisplayOverlay.apk uid 0
sif /overlay/LoopsDisplayOverlay.apk gid 0
sif /overlay/ChargingRippleDisableOverlay.apk mode 0100644
sif /overlay/ChargingRippleDisableOverlay.apk uid 0
sif /overlay/ChargingRippleDisableOverlay.apk gid 0
ea_set /app/SmartOptimizer security.selinux u:object_r:system_file:s0
ea_set /app/SmartOptimizer/SmartOptimizer.apk security.selinux u:object_r:system_file:s0
ea_set /priv-app/PoProviderShim security.selinux u:object_r:system_file:s0
ea_set /priv-app/PoProviderShim/PoProviderShim.apk security.selinux u:object_r:system_file:s0
ea_set /priv-app/CTAShim security.selinux u:object_r:system_file:s0
ea_set /priv-app/CTAShim/CTAShim.apk security.selinux u:object_r:system_file:s0
ea_set /etc/permissions/privapp-permissions-poprov.xml security.selinux u:object_r:system_file:s0
ea_set /etc/permissions/privapp-permissions-ctashim.xml security.selinux u:object_r:system_file:s0
ea_set /etc/sysconfig/cta-hiddenapi-whitelist.xml security.selinux u:object_r:system_file:s0
ea_set /overlay/LoopsDisplayOverlay.apk security.selinux u:object_r:system_file:s0
ea_set /overlay/ChargingRippleDisableOverlay.apk security.selinux u:object_r:system_file:s0
EOF

echo "== debugfs"
debugfs -w -f "$CMDS" "$DST"

echo "== verify"
for f in /app/SmartOptimizer/SmartOptimizer.apk \
         /priv-app/PoProviderShim/PoProviderShim.apk \
         /priv-app/CTAShim/CTAShim.apk \
         /etc/permissions/privapp-permissions-poprov.xml \
         /etc/permissions/privapp-permissions-ctashim.xml \
         /etc/sysconfig/cta-hiddenapi-whitelist.xml; do
  debugfs -R "stat $f" "$DST" 2>/dev/null | egrep "Inode|Size" | head -2
  debugfs -R "ea_list $f" "$DST" 2>/dev/null | grep security.selinux || true
done
echo "-- SFR leftovers:"
debugfs -R "ls /priv-app" "$DST" 2>/dev/null | grep -i sfr || echo "  none"
debugfs -R "ls /etc/permissions" "$DST" 2>/dev/null | grep -i sfr || echo "  none"
debugfs -R "ls /etc/sysconfig" "$DST" 2>/dev/null | grep -i sfr || echo "  none"

echo "== e2fsck"
e2fsck -fn "$DST" > /tmp/e2check_v31.log 2>&1 && rc=0 || rc=$?
echo "e2fsck rc=$rc"
tail -5 /tmp/e2check_v31.log
ls -l "$DST"
sha256sum "$DST"
