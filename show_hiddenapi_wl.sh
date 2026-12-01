#!/bin/bash
set +e
m=/tmp/wlmnt
umount $m 2>/dev/null; mkdir -p $m
mount -o loop,ro,noload /mnt/e/j9110/work/cn_a11/system_X-FLASH-ALL-A2CD.img $m || exit 1
f=$(find $m -name 'somc-hiddenapi-package-whitelist.xml' | head -1)
echo "FILE=$f"
cat "$f"
umount $m
