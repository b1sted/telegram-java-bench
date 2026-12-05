package tgbench.prod.common;

/**
 * Integrity evidence for one downloaded file: the byte count and the CRC32 of the consumed bytes.
 *
 * <p>Keeping the checksum makes the read observable, so the JIT cannot eliminate the download loop
 * as dead code.
 */
public record FileDownloadResult(long bytes, long crc32) {
    public FileDownloadResult {
        if (bytes < 0) {
            throw new IllegalArgumentException("bytes must be >= 0");
        }

        crc32 &= 0xffff_ffffL;
    }
}
