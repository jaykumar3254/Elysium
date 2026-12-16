
package com.elysium.monitor;

public record KeyInfo(
        String key,
        String type,
        Object value,
        long ttl
) {
}
