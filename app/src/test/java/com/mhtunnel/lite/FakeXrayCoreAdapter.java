
package com.mhtunnel.lite;

public final class FakeXrayCoreAdapter
        implements XrayCoreAdapter {

    public enum Mode {
        READY,
        ERROR,
        NOT_READY,
        THROW_ERROR
    }

    private final Mode mode;
    private volatile boolean stopped = false;

    public FakeXrayCoreAdapter(Mode mode) {
        this.mode = mode;
    }

    @Override
    public Session start(
            XrayProfile profile,
            Callback callback
    ) throws Exception {

        if (mode == Mode.THROW_ERROR) {
            throw new IllegalStateException(
                    "Test start failure"
            );
        }

        if (mode == Mode.ERROR) {
            callback.onError(
                    "Test callback failure",
                    null
            );
        }

        if (mode == Mode.READY) {
            callback.onReady();
        }

        return new Session() {

            @Override
            public boolean isReady() {
                return mode == Mode.READY && !stopped;
            }

            @Override
            public void stop() {
                stopped = true;
            }

            @Override
            public long getUploadBytes() {
                return 100L;
            }

            @Override
            public long getDownloadBytes() {
                return 200L;
            }
        };
    }

    public boolean wasStopped() {
        return stopped;
    }
}

