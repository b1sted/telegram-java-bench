package tgbench.prod.common;

/**
 * Library-neutral contract for the w4 file scenarios.
 *
 * <p>Implementations may use their library's byte-array API or stream the payload through their own
 * HTTP client; the benchmark only observes the byte counts, the CRC32 and the recorded metrics.
 */
public interface FileTransfer {
    FileDownloadResult download() throws Exception;

    void upload(long chatId, long sizeBytes) throws Exception;
}
