package com.antsim.util;

import java.util.Random;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Thread-safe random number generator with splittable streams for parallel simulation.
 * Implements best practices for RNG in concurrent simulations as described in research.
 */
public class RandomGenerator {
    private final AtomicLong seed;
    private final ThreadLocal<Random> threadLocalRandom;

    public RandomGenerator(long seedValue) {
        this.seed = new AtomicLong(seedValue);
        this.threadLocalRandom = ThreadLocal.withInitial(() ->
            new Random(seed.get() + Thread.currentThread().getId() * 1000)
        );
    }

    /**
     * Get a thread-local random instance
     */
    public Random get() {
        return threadLocalRandom.get();
    }

    /**
     * Create a new independent random generator (for parallel streams)
     */
    public Random split() {
        long newSeed = seed.getAndAdd(1);
        return new Random(newSeed);
    }

    /**
     * Get the base seed
     */
    public long getSeed() {
        return seed.get();
    }

    /**
     * Reset to a specific seed (for reproducibility)
     */
    public void reset(long newSeed) {
        seed.set(newSeed);
        threadLocalRandom.remove(); // Force recreation
    }
}