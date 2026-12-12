package com.ethk3.novaonepro;

import java.io.*;
import java.util.*;
import java.util.zip.*;

/** Verify the central directory too. ZipInputStream alone accepts a truncated directory. */
final class ReportZipR24 {
    interface Running { boolean active(); }
    static void verify(File file,File manifest,Running control) throws IOException {
        try (ZipFile zip=new ZipFile(file)) {
            Set<String> names=new HashSet<>();
            byte[] block=new byte[32768];
            Enumeration<? extends ZipEntry> entries=zip.entries();
            while (entries.hasMoreElements()) {
                ZipEntry e=entries.nextElement();
                String name=e.getName();
                if (!names.add(name)||e.isDirectory()||name.startsWith("/")||name.contains("../"))
                    throw new IOException("R24_BAD_MEMBER");
                boolean index="ARCHIVE_MANIFEST.jsonl".equals(name);
                CRC32 crc=new CRC32();
                long size=0;
                try (InputStream in=zip.getInputStream(e);
                     InputStream ref=index?new BufferedInputStream(new FileInputStream(manifest)):null) {
                    for(int n;(n=in.read(block))!=-1;) {
                        if(!control.active())throw new InterruptedIOException("R24_EXPORT_CANCELLED");
                        size+=n;
                        if(size>e.getSize())throw new IOException("R24_BAD_LENGTH");
                        crc.update(block,0,n);
                        if(index)for(int i=0;i<n;i++)if(ref.read()!=(block[i]&255))throw new IOException("R24_MANIFEST_CHANGED");
                    }
                    if(index&&ref.read()!=-1)throw new IOException("R24_SHORT_MANIFEST");
                }
                if(size!=e.getSize()||e.getCrc()!=crc.getValue())throw new IOException("R24_CRC");
            }
            if(names.size()<2||!names.contains("ARCHIVE_MANIFEST.jsonl"))throw new IOException("R24_EMPTY_EXPORT");
        }
    }
}
