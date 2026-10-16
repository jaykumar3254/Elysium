# JVM Memory Architecture & In-Memory Storage Analysis

## 1. Overview

Elysium is an in-memory key-value database built in Java. Unlike disk-based databases, all dataset keys, values, and index structures reside entirely within the Java Virtual Machine (JVM) Heap memory. 

Understanding JVM memory management—including the stack, heap, object overhead, references, and Garbage Collection (GC)—is essential for optimizing throughput, preventing Out-Of-Memory (OOM) failures, and designing eviction strategies.

---

## 2. JVM Memory Areas: Heap vs. Stack

The JVM partitions memory into distinct operational areas. For an in-memory database, the two primary areas of interest are the **Stack** and the **Heap**.

```text
               JVM RUNTIME DATA AREAS
  +-------------------------------------------------------+
  |                       JVM HEAP                        |
  |  (Shared across all threads, managed by the GC)       |
  |                                                       |
  |   [ HashMap Instance ]                                |
  |       |                                               |
  |       v                                               |
  |   [ Node ] -------------> [ Node ]                    |
  |     |   \                   |   \                     |
  |     v    v                  v    v                    |
  |  "key:1" "val:1"         "key:2" "val:2"              |
  +-------------------------------------------------------+
                              ^
                              | (Object Reference Pointer)
  +---------------------------|---------------------------+
  |                   THREAD CALL STACK                   |
  |  (Private per thread, LIFO execution, fast)           |
  |                                                       |
  |   executeCommand() Frame:                             |
  |     - primitive local variables (int, long)           |
  |     - method arguments                                |
  |     - reference pointers: DataStore store ------------+
  +-------------------------------------------------------+
```

### Comparison Matrix

| Property | JVM Stack | JVM Heap |
| :--- | :--- | :--- |
| **Primary Role** | Method invocation, execution flow, local variables | Storage of all instantiated objects and arrays |
| **Database Role** | Houses temporary variables during request handling | **Holds the entire Elysium database dataset** |
| **Scope** | Thread-isolated (one stack per thread) | Globally shared across all threads |
| **Allocation Speed** | Instantaneous (stack pointer shift) | Requires heap navigation and allocation |
| **Lifecycle** | Automatic push/pop; discarded when method exits | Governed asynchronously by the Garbage Collector |
| **Failure Mode** | `java.lang.StackOverflowError` | `java.lang.OutOfMemoryError: Java heap space` |

---

## 3. Object Layout & Memory Overhead in Java

In C (the implementation language of Redis), memory allocation is exact: storing 20 bytes of text consumes roughly 20 bytes of heap memory via `malloc`.

In Java, every object carries mandatory JVM metadata and alignment overhead. On modern 64-bit JVMs with Compressed OOPs:

### 3.1 Standard Object Layout
1. **Object Header (12 to 16 bytes)**:
   - **Mark Word (8 bytes)**: Stores identity hashcode, locking states, and GC aging tags.
   - **Klass Word (4 bytes with Compressed OOPs)**: Pointer to class metadata in Metaspace.
2. **Instance Fields**: Primitive fields (ints, longs) and 4-byte references to other objects.
3. **Padding (0 to 7 bytes)**: Objects are padded to 8-byte boundaries to align with 64-bit memory architecture.

### 3.2 Anatomy of a Stored Key-Value Pair

```text
1. java.util.HashMap$Node Object (~32 bytes)
   ├── Object Header: 12 bytes
   ├── int hash: 4 bytes
   ├── Key reference pointer: 4 bytes
   ├── Value reference pointer: 4 bytes
   ├── Next Node pointer: 4 bytes
   └── Alignment Padding: 4 bytes

2. Key String Object (~24 bytes)
   ├── String Object Header: 12 bytes
   ├── int hash + byte coder: 5 bytes
   ├── Reference to byte[]: 4 bytes
   └── Padding: 3 bytes

3. Key byte[] array (~24 bytes)
   ├── Array Header (includes length): 16 bytes
   ├── 5 ASCII bytes ("key:1"): 5 bytes
   └── Padding: 3 bytes

4. Value String Object (~24 bytes)
   └── String Header + fields + padding: 24 bytes

5. Value byte[] array (~32 bytes)
   ├── Array Header: 16 bytes
   ├── 7 ASCII bytes ("value:1"): 7 bytes
   └── Padding: 9 bytes

6. HashMap Table Bucket Overhead:
   └── Slot in internal Node[] table: ~8 bytes amortized
```

> **Result:** A key-value pair of 12 characters (~12 bytes of raw text) requires **~140 to 165 bytes of real heap memory**, demonstrating an expansion factor of over 10x due to object wrapping and array allocation.

---

## 4. References & Memory Leaks

The JVM Garbage Collector relies on **reachability analysis** starting from GC Roots (thread stacks, static variables, system classes).

- **Strong References**: By default, adding an entry to a `HashMap` creates strong reference chains:
  $$\text{Root} \rightarrow \text{HashMap} \rightarrow \text{Node} \rightarrow \text{Key / Value Objects}$$
- **Memory Leak Hazard**: In Java databases, objects cannot be garbage collected while strongly referenced. If a key is conceptually deleted or expired from a user perspective but remains referenced internally, it causes a memory leak that leads to premature `OutOfMemoryError`.

---

## 5. Garbage Collection & Database Latency

Java uses **Generational Garbage Collection** based on the hypothesis that most objects die young:

1. **Young Generation (Eden + Survivor Spaces S0/S1)**:
   - Ephemeral objects (such as incoming TCP buffers and temporary parsed command tokens) are allocated in Eden.
   - Collected via frequent, lightweight **Minor GCs**.
2. **Old Generation (Tenured Space)**:
   - Long-lived database entries that survive multiple minor GC sweeps are promoted to the Old Generation.
3. **The Stop-The-World (STW) Dilemma**:
   - When the Old Generation fills up, the JVM initiates a **Full GC**.
   - Full GCs pause all application threads to safely compact and reclaim memory.
   - In databases with millions of entries, Full GC pauses can introduce latency spikes ranging from **50 ms to over 1,000 ms**, directly violating P99 response time Service Level Objectives (SLOs).

---

## 6. Experimental Benchmark Observations (Tasks 7 & 8)

Through empirical testing conducted in `MemoryExperiment.java`, memory was measured across four scale tiers using `Runtime.getRuntime()`.

### Benchmark Results Screenshot
![Elysium Memory Benchmark Results](images/benchmark_results.png)

### Benchmark Data Summary

| Number of Entries | Total Heap Used | Total Size (MB) | Average Memory / Entry | Insertion Time |
| :---: | :---: | :---: | :---: | :---: |
| **1,000 (1K)** | -271,496 B *(warmup GC)* | -0.26 MB | -271.50 B | 6 ms |
| **10,000 (10K)** | 1,426,320 B | 1.36 MB | 142.63 B | 7 ms |
| **100,000 (100K)** | 16,488,688 B | 15.72 MB | 164.89 B | 30 ms |
| **1,000,000 (1M)** | 154,586,168 B | 147.42 MB | 154.59 B | 190 ms |

### Key Experimental Insights:
1. **Strictly Linear Scaling ($O(N)$)**: From 10K to 1M entries, memory consumption scaled with near-perfect linearity, consistently hovering between **~142 and 165 bytes per entry**.
2. **Warmup & Garbage Collection Dynamics**: The negative reading on the initial 1,000 entries (-271 KB) illustrates a classic JVM warmup artifact: `System.gc()` in the second reading collected unrelated class-loading garbage created during JVM startup.
3. **Real-World Footprint**: Storing **1,000,000 key-value pairs** consumed **147.42 MB of JVM heap** and took merely **190 milliseconds** to populate, showcasing impressive raw insertion throughput in Java.

---

## 7. Architectural Implications for Elysium

The findings from this memory analysis establish direct requirements for future phases of Elysium:

1. **Pre-Sizing Hash Tables**: Configuring initial capacity prevents repeated expensive array copying and rehashing.
2. **Memory Quotas (`maxmemory`)**: Elysium must enforce a hard upper bound on heap consumption to prevent host system thrashing.
3. **Eviction Policies (LRU/LFU - Phase 9)**: Once the memory ceiling is reached, automated Least Recently Used (LRU) eviction is necessary to prune obsolete keys.
4. **TTL Expiration (Phase 7)**: Active and passive TTL eviction mechanisms must ensure that temporary keys are dereferenced promptly to allow garbage reclamation.
5. **Garbage-Conscious Protocol Design**: Minimizing object creation in the networking and protocol parsing layers avoids triggering frequent Young Generation GC cycles.
