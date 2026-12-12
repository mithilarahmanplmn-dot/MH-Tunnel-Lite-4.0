
package com.mhtunnel.lite;

import org.junit.Test;

import java.util.concurrent.CountDownLatch;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.atomic.AtomicReference;

import static org.junit.Assert.*;

public class XrayEngineUnitTest {

    private XrayProfile createProfile() {
        return new XrayProfile.Builder()
                .name("Engine Test")
                .protocol(XrayProfile.Protocol.VLESS)
                .server("example.com")
                .port(443)
                .userId("123e4567-e89b-12d3-a456-426614174000")
                .build();
    }

    @Test
    public void engineStartsAndStops() throws Exception {

        FakeXrayCoreAdapter adapter =
                new FakeXrayCoreAdapter(
                        FakeXrayCoreAdapter.Mode.READY
                );

        XrayEngine engine = new XrayEngine(adapter);

        CountDownLatch ready = new CountDownLatch(1);

        engine.setListener(new XrayEngine.Listener() {

            @Override
            public void onStateChanged(
                    XrayEngine.State state,
                    String detail
            ) {
                if (state == XrayEngine.State.RUNNING) {
                    ready.countDown();
                }
            }

            @Override
            public void onTraffic(long upload, long download) {
            }
        });

        try {
            engine.start(createProfile());

            assertTrue(
                    "Engine did not become ready",
                    ready.await(3, TimeUnit.SECONDS)
            );

            assertTrue(engine.isRunning());

            engine.stop();

            assertEquals(
                    XrayEngine.State.STOPPED,
                    engine.getState()
            );

            assertFalse(engine.isRunning());

            assertTrue(adapter.wasStopped());

        } finally {
            engine.close();
        }
    }

    @Test
    public void engineReportsCallbackError() throws Exception {

        FakeXrayCoreAdapter adapter =
                new FakeXrayCoreAdapter(
                        FakeXrayCoreAdapter.Mode.ERROR
                );

        XrayEngine engine = new XrayEngine(adapter);

        CountDownLatch errorLatch = new CountDownLatch(1);

        AtomicReference<XrayEngine.State> result =
                new AtomicReference<>();

        engine.setListener(new XrayEngine.Listener() {

            @Override
            public void onStateChanged(
                    XrayEngine.State state,
                    String detail
            ) {
                if (state == XrayEngine.State.ERROR) {
                    result.set(state);
                    errorLatch.countDown();
                }
            }

            @Override
            public void onTraffic(long upload, long download) {
            }
        });

        try {
            engine.start(createProfile());

            assertTrue(
                    "Error callback was not received",
                    errorLatch.await(3, TimeUnit.SECONDS)
            );

            assertEquals(
                    XrayEngine.State.ERROR,
                    result.get()
            );

        } finally {
            engine.close();
        }
    }

    @Test
    public void engineRejectsNullProfile() {

        XrayEngine engine = new XrayEngine(
                new FakeXrayCoreAdapter(
                        FakeXrayCoreAdapter.Mode.READY
                )
        );

        try {
            engine.start(null);
            fail("Null profile should be rejected");

        } catch (IllegalArgumentException expected) {
            assertEquals(
                    "Xray profile is required",
                    expected.getMessage()
            );

        } finally {
            engine.close();
        }
    }
}

