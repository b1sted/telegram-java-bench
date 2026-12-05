package tgbench.prod.common;

import java.io.IOException;
import java.io.InputStream;
import java.util.zip.CRC32;

/** Shared file helpers for the w4 download/upload paths. */
public final class FileSupport {
    private FileSupport() {}

    /** Consumes a stream into the supplied reusable buffer and returns length plus CRC32. */
    public static FileDownloadResult consume(InputStream input, byte[] buffer) throws IOException {
        CRC32 crc = new CRC32();
        long total = 0L;
        int read;

        while ((read = input.read(buffer)) >= 0) {
            if (read == 0) {
                continue;
            }

            crc.update(buffer, 0, read);
            total += read;
        }

        return new FileDownloadResult(total, crc.getValue());
    }

    /** Computes the CRC32 of an already materialised payload. */
    public static FileDownloadResult digest(byte[] bytes) {
        CRC32 crc = new CRC32();
        crc.update(bytes, 0, bytes.length);
        return new FileDownloadResult(bytes.length, crc.getValue());
    }

    /**
     * Validates the observed size against the configured size. A mismatch is a hard failure: the
     * scenario is meant to prove that the full file crossed the socket, not just the headers.
     */
    public static void requireSize(FileDownloadResult result, long expectedBytes) throws IOException {
        if (expectedBytes > 0 && result.bytes() != expectedBytes) {
            throw new IOException(
                    "downloaded "
                            + result.bytes()
                            + " bytes, expected "
                            + expectedBytes
                            + " (crc32="
                            + Long.toHexString(result.crc32())
                            + ")");
        }
    }

    /** Creates the reusable payload buffer for uploads. */
    public static byte[] buffer(long sizeBytes) {
        if (sizeBytes < 0 || sizeBytes > Integer.MAX_VALUE) {
            throw new IllegalArgumentException("FILE_SIZE_BYTES is out of range: " + sizeBytes);
        }

        return new byte[(int) sizeBytes];
    }
}
