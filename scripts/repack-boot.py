#!/usr/bin/env python3
"""Replace kernel in a boot header v3/v4 image, preserving ramdisk.
Usage: repack-boot.py STOCK_BOOT NEW_KERNEL OUTPUT
Does NOT flash anything. Verifies ANDROID! magic + partition size cap."""
import struct,sys,hashlib,os
stock,kernel,out=sys.argv[1:4]
data=open(stock,'rb').read(); k=open(kernel,'rb').read()
assert data[:8]==b'ANDROID!', 'not a boot image'
k_size,r_size,os_ver,hdr_size=struct.unpack_from('<IIII',data,8)
ver,=struct.unpack_from('<I',data,40)
print(f'header v{ver} kernel={k_size} ramdisk={r_size} header_size={hdr_size}')
assert ver in (3,4), f'unsupported header v{ver}'
page=4096
ramdisk=data[page+((k_size+page-1)//page)*page:][:r_size]
assert len(ramdisk)==r_size
hdr=bytearray(data[:hdr_size]); struct.pack_into('<I',hdr,8,len(k))
img=bytes(hdr).ljust(page,b'\0')+k.ljust(((len(k)+page-1)//page)*page,b'\0')+ramdisk
img=img.ljust(((len(img)+page-1)//page)*page,b'\0')
assert len(img)<=134217728, 'exceeds 128MiB boot partition'
open(out,'wb').write(img)
print(out,len(img),'sha256',hashlib.sha256(img).hexdigest(),'NOT TESTED')
