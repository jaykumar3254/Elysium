
package com.elysium.metrics;

import java.util.concurrent.atomic.AtomicLong;
import java.util.concurrent.atomic.LongAdder;

public final class MemoryMetrics {

    // Memory statistics
    // private final AtomicLong totalKeys = new AtomicLong(0);
    // private final AtomicLong usedMemoryBytes = new AtomicLong(0);

    // Command counters
    private final LongAdder getCount = new LongAdder();
    private final LongAdder setCount = new LongAdder();
    private final LongAdder delCount = new LongAdder();

    private final LongAdder incrCount = new LongAdder();
    private final LongAdder decrCount = new LongAdder();
    private final LongAdder expireCount = new LongAdder();

    // Connection statistics
    private final AtomicLong activeConnections = new AtomicLong(0);

        // GET counter
    public void incrementGetCount() {
        getCount.increment();
    }

    public long getGetCount() {
        return getCount.sum();
    }

    // SET counter
    public void incrementSetCount() {
        setCount.increment();
    }

    public long getSetCount() {
        return setCount.sum();
    }

    // DEL counter
    public void incrementDelCount() {
        delCount.increment();
    }

    public long getDelCount() {
        return delCount.sum();
    }
    // INCR counter
public void incrementIncrCount() {
    incrCount.increment();
}

public long getIncrCount() {
    return incrCount.sum();
}

// DECR counter
public void incrementDecrCount() {
    decrCount.increment();
}

public long getDecrCount() {
    return decrCount.sum();
}

// EXPIRE counter
public void incrementExpireCount() {
    expireCount.increment();
}

public long getExpireCount() {
    return expireCount.sum();
}

// Active connection tracking
public void incrementActiveConnections() {
    activeConnections.incrementAndGet();
}

public void decrementActiveConnections() {
    activeConnections.updateAndGet(
            current -> Math.max(0, current - 1)
    );
}

public long getActiveConnections() {
    return activeConnections.get();
}
}
