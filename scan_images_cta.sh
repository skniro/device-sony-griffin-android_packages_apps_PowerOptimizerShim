#!/bin/bash
# Read-only scan of extracted partition images for package/class com.sonymobile.cta
set +e
M=/tmp/ctascan_mnt
IMAGES="
/mnt/e/j9110/work/de72/lp/system_a.img
/mnt/e/j9110/work/de72/lp/system_ext_a.img
/mnt/e/j9110/work/de72/lp/product_a.img
/mnt/e/j9110/work/de72/lp/odm_a.img
/mnt/e/j9110/work/de72/lp/vendor_a.img
/mnt/e/j9110/work/cn_ct72/lp/system_a.img
/mnt/e/j9110/work/cn_ct72/lp/system_ext_a.img
/mnt/e/j9110/work/cn_ct72/lp/product_a.img
/mnt/e/j9110/work/cn_ct72/lp/odm_a.img
/mnt/e/j9110/work/cn_ct72/lp/vendor_a.img
/mnt/e/j9110/work/ct72/super_parts/system_a.img
/mnt/e/j9110/work/ct72/super_parts/system_ext_a.img
/mnt/e/j9110/work/ct72/super_parts/product_a.img
/mnt/e/j9110/work/ct72/super_parts/odm_a.img
/mnt/e/j9110/work/ct72/super_parts/vendor_a.img
/mnt/e/j9110/work/cq72/super_parts/system_a.img
/mnt/e/j9110/work/cq72/super_parts/system_ext_a.img
/mnt/e/j9110/work/cq72/super_parts/product_a.img
/mnt/e/j9110/work/cq72/super_parts/odm_a.img
/mnt/e/j9110/work/cq72/super_parts/vendor_a.img
/mnt/e/j9110/work/a15/super_parts/system_a.img
/mnt/e/j9110/work/a15/super_parts/system_ext_a.img
/mnt/e/j9110/work/a15/super_parts/product_a.img
/mnt/e/j9110/work/a15/super_parts/odm_a.img
/mnt/e/j9110/work/a15/super_parts/vendor_a.img
/mnt/e/j9110/work/tw_a11/system_X-FLASH-ALL-A2CD.img
/mnt/e/j9110/work/tw_a11/vendor_X-FLASH-ALL-A2CD.img
/mnt/e/j9110/work/tw_a11/oem_X-FLASH-CUST-A2CD.img
/mnt/e/j9110/work/cn_a11/system_X-FLASH-ALL-A2CD.img
/mnt/e/j9110/work/cn_a11/oem_X-FLASH-CUST-A2CD.img
/mnt/e/j9110/work/a11/vendor_X-FLASH-ALL-A2CD.img
/mnt/e/j9110/work/cn154/vendor_X-FLASH-ALL-A2CD.img
/mnt/e/j9110/work/cn154/oem_X-FLASH-CUST-A2CD.img
/mnt/e/j9110/work/los22/system.img
/mnt/e/j9110/work/los22/vendor.img
/mnt/e/j9110/work/[KUMANO]XperiaUI_64.1.A.0.857_MK1_V20230228_ 4FFA4F1D60/image_not_used
"
for img in $IMAGES; do
  [ -f "$img" ] || { echo "MISSING $img"; continue; }
  umount "$M" 2>/dev/null
  mkdir -p "$M"
  if mount -o loop,ro,noload "$img" "$M" 2>/dev/null; then
    echo "===== $img"
    # exact package name references anywhere in regular files
    grep -rIl --exclude-dir=lost+found -e 'com.sonymobile.cta' "$M" 2>/dev/null | head -40
    # APK/JAR files whose names hint at CTA
    find "$M" -type f \( -iname '*cta*' -o -iname '*agent*' \) 2>/dev/null | grep -viE '/(lib|oat|bin)/' | head -20
    umount "$M"
  else
    echo "MOUNTFAIL $img"
  fi
done
