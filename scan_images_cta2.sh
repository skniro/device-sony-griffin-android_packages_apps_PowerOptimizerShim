#!/bin/bash
set +e
M=/tmp/ctascan_mnt2
while IFS= read -r img; do
  [ -n "$img" ] || continue
  [ -f "$img" ] || { echo "MISSING $img"; continue; }
  umount "$M" 2>/dev/null
  mkdir -p "$M"
  if mount -o loop,ro,noload "$img" "$M" 2>/dev/null; then
    echo "===== $img"
    grep -rIl --exclude-dir=lost+found -e 'com.sonymobile.cta' "$M" 2>/dev/null | head -40
    umount "$M"
  else
    echo "MOUNTFAIL $img"
  fi
done <<'EOF'
/mnt/e/j9110/port/A14_v2/system.img
/mnt/e/j9110/port/A14_v2/product.img
/mnt/e/j9110/port/system.img
/mnt/e/j9110/port/product.img
/mnt/e/j9110/port/system_ext.img
/mnt/e/j9110/work/ct72_oem/oem_X-FLASH-ALL-6348.img
/mnt/e/j9110/work/de72/oem_X-FLASH-ALL-25B1.img
/mnt/e/j9110/work/a15/oem_X-FLASH-ALL-25B1.img
/mnt/e/j9110/work/tw_a11/oem_X-FLASH-CUST-A2CD.img
/mnt/e/j9110/[KUMANO]XperiaUI_64.1.A.0.857_MK1_V20230228_ 4FFA4F1D60/[KUMANO]XperiaUI_64.1.A.0.857_MK1_V20230228/image/system.img
/mnt/e/j9110/[KUMANO]XperiaUI_64.1.A.0.857_MK1_V20230228_ 4FFA4F1D60/[KUMANO]XperiaUI_64.1.A.0.857_MK1_V20230228/image/oem.img
/mnt/e/j9110/[KUMANO]XperiaUI_64.1.A.0.857_MK1_V20230228_ 4FFA4F1D60/[KUMANO]XperiaUI_64.1.A.0.857_MK1_V20230228/image/griffin/vendor.img
EOF
