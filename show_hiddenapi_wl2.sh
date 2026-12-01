#!/bin/bash
set +e
m=/tmp/wlmnt2
for img in /mnt/e/j9110/work/de72/lp/system_ext_a.img /mnt/e/j9110/work/cn_ct72/lp/system_ext_a.img; do
  umount $m 2>/dev/null; mkdir -p $m
  mount -o loop,ro,noload $img $m || continue
  echo "===== $img"
  f=$(find $m -name '*hiddenapi*whitelist*' | head -1)
  echo "FILE=$f"
  cat "$f" 2>/dev/null
  umount $m
done
