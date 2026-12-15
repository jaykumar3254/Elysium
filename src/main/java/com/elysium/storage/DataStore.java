
package com.elysium.storage;

import java.util.List;
import java.util.Map;

public interface DataStore {

    void set(String key, String value);

    String get(String key);

    void delete(String key);

    boolean exists(String key);

    long increment(String key);

    long decrement(String key);

    long lpush(String key, List<String> values);

    long rpush(String key, List<String> values);

    String lpop(String key);

    String rpop(String key);

    List<String> lrange(String key, int start, int stop);

    long llen(String key);

    long sadd(String key, List<String> members);

    long srem(String key, List<String> members);

    boolean sismember(String key, String member);

    List<String> smembers(String key);

    long hset(String key, String field, String value);

    String hget(String key, String field);

    long hdel(String key, String field);

    Map<String, String> hgetall(String key);

    long expire(String key, long seconds);

    long ttl(String key);
}
