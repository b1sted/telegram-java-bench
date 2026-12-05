package tgbench.prod.mock;

/** A long-poll getUpdates request parked on an event-loop timer. */
public interface PendingPoll {

    /** Try to serve the request again; respond immediately if data is available. */
    void flush();

    /** Cancel the timer and answer with an empty result. */
    void cancelEmpty();
}
