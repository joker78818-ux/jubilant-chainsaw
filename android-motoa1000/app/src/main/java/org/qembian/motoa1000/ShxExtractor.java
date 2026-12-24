package org.qembian.motoa1000;

import java.io.BufferedOutputStream;
import java.io.BufferedReader;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.io.RandomAccessFile;
import java.nio.charset.StandardCharsets;
import java.util.Arrays;

/**
 * Extracts a Motorola A1000 .shx super file (Motorola S-record format) into:
 *   - flash.img (64 MB: CS0 32 MB at 0x00000000, CS1 32 MB at 0x04000000)
 *   - args.txt  (QEMU arguments for -M motoa1000)
 */
final class ShxExtractor {

    interface ProgressListener {
        void onProgress(String message);
    }

    private static final long CS0_SIZE = 32L * 1024L * 1024L;
    private static final long CS1_BASE = 0x04000000L;
    private static final long CS1_SIZE = 32L * 1024L * 1024L;
    private static final long FLASH_SIZE = CS0_SIZE + CS1_SIZE;

    static final class Result {
        final long records;
        final long bytesWritten;
        final File flashImg;
        final File argsTxt;

        Result(long records, long bytesWritten, File flashImg, File argsTxt) {
            this.records = records;
            this.bytesWritten = bytesWritten;
            this.flashImg = flashImg;
            this.argsTxt = argsTxt;
        }
    }

    static Result extract(InputStream in, File deviceDir, ProgressListener listener) throws IOException {
        if (!deviceDir.exists() && !deviceDir.mkdirs()) {
            throw new IOException("Cannot create directory: " + deviceDir.getAbsolutePath());
        }

        File flashImg = new File(deviceDir, "flash.img");
        if (listener != null) {
            listener.onProgress("Allocating 64 MB flash.img...");
        }

        // Pre-fill flash.img with 0xFF (erased NOR flash)
        byte[] ffChunk = new byte[64 * 1024];
        Arrays.fill(ffChunk, (byte) 0xFF);
        try (BufferedOutputStream out = new BufferedOutputStream(new FileOutputStream(flashImg))) {
            long remaining = FLASH_SIZE;
            while (remaining > 0) {
                int toWrite = (int) Math.min(ffChunk.length, remaining);
                out.write(ffChunk, 0, toWrite);
                remaining -= toWrite;
            }
        }

        long records = 0;
        long bytesWritten = 0;

        try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.US_ASCII));
             RandomAccessFile raf = new RandomAccessFile(flashImg, "rw")) {

            String line;
            while ((line = reader.readLine()) != null) {
                line = line.trim();
                if (line.length() < 4 || line.charAt(0) != 'S') {
                    continue;
                }
                char type = line.charAt(1);
                if (type != '1' && type != '2' && type != '3') {
                    continue;
                }
                int addrLen = (type == '1') ? 2 : (type == '2') ? 3 : 4;
                int byteCount = parseHexByte(line, 2);
                int dataLen = byteCount - addrLen - 1;
                if (dataLen <= 0 || line.length() < 4 + (addrLen + dataLen + 1) * 2) {
                    continue;
                }

                long addr = 0;
                for (int i = 0; i < addrLen; i++) {
                    addr = (addr << 8) | parseHexByte(line, 4 + i * 2);
                }

                long offset = mapToFlashOffset(addr);
                if (offset < 0 || offset + dataLen > FLASH_SIZE) {
                    continue;
                }

                byte[] data = new byte[dataLen];
                int dataStart = 4 + addrLen * 2;
                for (int i = 0; i < dataLen; i++) {
                    data[i] = (byte) parseHexByte(line, dataStart + i * 2);
                }

                raf.seek(offset);
                raf.write(data);
                records++;
                bytesWritten += dataLen;

                if (listener != null && (records % 4096 == 0)) {
                    listener.onProgress(String.format(
                            "Writing firmware... %.1f MB (%d records)",
                            bytesWritten / (1024.0 * 1024.0), records));
                }
            }
        }

        File argsTxt = new File(deviceDir, "args.txt");
        String argsContent = "# QEMU arguments for Motorola A1000 (OMAP1510, UIQ 2.1, Symbian 7.0 EKA1)\n"
                + "-M\n"
                + "motoa1000\n"
                + "-m\n"
                + "32M\n"
                + "-drive\n"
                + "if=pflash,format=raw,file=" + flashImg.getAbsolutePath() + "\n"
                + "-display\n"
                + "none\n";
        try (FileOutputStream fos = new FileOutputStream(argsTxt)) {
            fos.write(argsContent.getBytes(StandardCharsets.UTF_8));
        }

        if (listener != null) {
            listener.onProgress(String.format(
                    "Firmware ready: %.1f MB written (%d S-records)",
                    bytesWritten / (1024.0 * 1024.0), records));
        }
        return new Result(records, bytesWritten, flashImg, argsTxt);
    }

    private static long mapToFlashOffset(long physAddr) {
        if (physAddr >= 0 && physAddr < CS0_SIZE) {
            return physAddr;
        }
        if (physAddr >= CS1_BASE && physAddr < CS1_BASE + CS1_SIZE) {
            return CS0_SIZE + (physAddr - CS1_BASE);
        }
        return -1;
    }

    private static int parseHexByte(String s, int index) {
        int hi = Character.digit(s.charAt(index), 16);
        int lo = Character.digit(s.charAt(index + 1), 16);
        if (hi < 0 || lo < 0) {
            return 0;
        }
        return (hi << 4) | lo;
    }

    private ShxExtractor() {}
}
