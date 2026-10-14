# Elysium

**A Redis-Inspired In-Memory Key-Value Database Built in Java**

Elysium is an educational database project that aims to implement the core concepts behind an in-memory key-value store. The project is developed from scratch using Java, with a focus on data structures, networking, concurrency, memory management, persistence, and performance.

## Project Objective

The primary objective of Elysium is to understand how an in-memory database works internally by building a simplified Redis-inspired system. The project aims to provide a lightweight database that accepts commands from clients, stores data in memory, and eventually supports persistence, monitoring, and concurrent connections.

## Why Elysium?

- Learn the internal architecture of an in-memory database.
- Understand Java collections, JVM memory management, and concurrency.
- Implement client-server communication using TCP sockets.
- Explore data persistence, memory limits, and eviction strategies.
- Measure performance through repeatable benchmarks.
- Practice software engineering workflows, automated testing, and containerization.

## Planned Features

- **Key-Value Operations:** SET, GET, DEL, and EXISTS.
- **Numeric Operations:** INCR and DECR.
- **Multiple Data Types:** Strings, Lists, Sets, and Hashes.
- **TCP Networking:** Client-server communication over TCP sockets.
- **Concurrency:** Support multiple simultaneous client connections.
- **TTL and Expiration:** Automatically expire keys after a configured duration.
- **Memory Management:** Track memory usage and implement configurable limits with LRU eviction.
- **Persistence:** Save and recover state using snapshots and a Write-Ahead Log (WAL).
- **Monitoring:** Expose runtime statistics through a monitoring API and dashboard.
- **Benchmarking:** Measure throughput, latency, CPU usage, and memory consumption.
- **Deployment:** Package the application with Docker and establish CI/CD workflows.

These features represent the project roadmap; they are not all implemented yet.

## Technology Stack

| Technology | Purpose |
|---|---|
| Java | Core application and database implementation |
| Maven | Dependency management and build automation |
| JUnit 5 | Unit and integration testing |
| Git and GitHub | Version control and collaboration |
| GitHub Actions | Automated build and test workflows |
| Docker | Planned containerization |
| TCP Sockets | Planned client-server communication |
| Web technologies | Planned monitoring dashboard |

## Project Structure

```text
Elysium/
├── .github/workflows/
├── benchmarks/
├── dashboard/
├── docker/
├── docs/
├── src/
│   ├── main/
│   │   ├── java/com/elysium/
│   │   └── resources/
│   └── test/
│       ├── java/com/elysium/
│       └── resources/
├── pom.xml
├── README.md
└── .gitignore
```

## Development Approach

Elysium is developed incrementally. Each task builds on the previous foundation, with compilation and tests used to verify changes. The development process follows feature branches, code reviews, and pull requests.

## Project Scope

Elysium is a learning-oriented, Redis-inspired implementation, not a full replacement for Redis. The initial scope focuses on core database operations and gradually expands into networking, data structures, concurrency, persistence, monitoring, and deployment.

## Current Status

The project has a Maven-based Java foundation, a basic test structure, and the initial Java package skeleton. Core database functionality is planned for subsequent development tasks.

## License

See the `LICENSE` file in this repository.
