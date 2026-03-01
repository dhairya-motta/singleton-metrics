package com.example.metrics;

import org.junit.jupiter.api.Test;

import java.io.*;
import java.lang.reflect.Constructor;
import java.util.concurrent.*;

import static org.junit.jupiter.api.Assertions.*;

public class MetricsRegistryTest {

    @Test
    public void singletonInstanceIsUnique() {
        MetricsRegistry a = MetricsRegistry.getInstance();
        MetricsRegistry b = MetricsRegistry.getInstance();
        assertSame(a, b, "getInstance should always return the same object");
    }

    @Test
    public void reflectionAttackShouldFail() throws Exception {
        MetricsRegistry singleton = MetricsRegistry.getInstance();
        Constructor<MetricsRegistry> ctor = MetricsRegistry.class.getDeclaredConstructor();
        ctor.setAccessible(true);
        assertThrows(IllegalStateException.class, ctor::newInstance,
                "Reflection should be blocked by constructor check");
    }

    @Test
    public void serializationShouldReturnSameInstance() throws Exception {
        MetricsRegistry r = MetricsRegistry.getInstance();
        r.setCount("TEST", 5);
        byte[] bytes;
        try (ByteArrayOutputStream baos = new ByteArrayOutputStream();
             ObjectOutputStream oos = new ObjectOutputStream(baos)) {
            oos.writeObject(r);
            bytes = baos.toByteArray();
        }

        MetricsRegistry deserialized;
        try (ObjectInputStream ois = new ObjectInputStream(new ByteArrayInputStream(bytes))) {
            deserialized = (MetricsRegistry) ois.readObject();
        }

        assertSame(r, deserialized, "Deserialized object should refer to the singleton instance");
        assertEquals(5, deserialized.getCount("TEST"));
    }

    @Test
    public void concurrentGetInstanceProducesOne() throws InterruptedException {
        int threads = 100;
        ExecutorService pool = Executors.newFixedThreadPool(threads);
        CountDownLatch ready = new CountDownLatch(threads);
        CountDownLatch start = new CountDownLatch(1);
        CountDownLatch done = new CountDownLatch(threads);
        ConcurrentSkipListSet<Integer> ids = new ConcurrentSkipListSet<>();

        for (int i = 0; i < threads; i++) {
            pool.submit(() -> {
                ready.countDown();
                try {
                    start.await();
                    ids.add(System.identityHashCode(MetricsRegistry.getInstance()));
                } catch (InterruptedException ignored) {
                } finally {
                    done.countDown();
                }
            });
        }
        ready.await();
        start.countDown();
        done.await();
        pool.shutdownNow();

        assertEquals(1, ids.size(), "Only one unique instance should be created");
    }
}