package tgbench.prod.common;

/** Optional per-update side effect (file download/upload) used by the file scenarios. */
@FunctionalInterface
public interface UpdateSideEffect {
    void accept(UpdateView update) throws Exception;
}
