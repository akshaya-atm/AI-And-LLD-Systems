# 🤖 AI & 🏗️ LLD Systems Repository

Welcome to the **AI & LLD Systems Repository** — a curated monorepo featuring production-grade **Autonomous AI Multi-Agent Systems** and **High-Concurrency Low-Level Design (LLD)** backend engines.

---

## 📂 Repository Index

| Project Name | Architecture Category | Primary Tech Stack | Key Engineering Highlights |
| :--- | :--- | :--- | :--- |
| [**🤖 MindClash Debater**](./MindClash-Debater) | Multi-Agent AI Simulation | `Java 25`, `Spring Boot 4`, `OpenAI Java SDK`, `SSE Streaming` | Round-based debate orchestration, automated judge scoring matrix, SSE event streaming |
| [**🚅 Hyperloop Booking System**](./HyperloopBookingSystem) | High-Concurrency LLD Engine | `Java 11+`, `Multithreading`, `SCAN Algorithm`, `OOP Patterns` | Dynamic route scheduling, thread-safe seat locking, SCAN algorithm allocation |

---

## 1. 🤖 [MindClash Debater](./MindClash-Debater)

An autonomous multi-agent AI debate simulation engine built in **Spring Boot 4** and **Java 25**. `MindClash` simulates structured, multi-turn debates between AI personas with real-time streaming feedback and automated judge evaluation.

### Core Features:
- **Round-Based Debate Orchestrator**: Manages turn-taking, argument rebuttal cycles, and context history across multiple AI debaters.
- **Automated Judge & Scoring Engine**: Evaluates argument logic, coherence, and rebuttal strength using configured scoring prompts.
- **Server-Sent Events (SSE) Streaming**: Streams live AI thought processes and argument output to the client in real-time.
- **Provider Abstraction**: Modular integration with `openai-java` SDK (v4.41.0) and extensible provider interfaces.

---

## 2. 🚅 [Hyperloop Booking System](./HyperloopBookingSystem)

A high-concurrency ticket reservation and seat allocation engine designed using **Low-Level Design (LLD)** principles and object-oriented patterns in **Java 11+**.

### Core Features:
- **Concurrent Seat Matrix Locking**: Thread-safe seat allocation preventing double-booking race conditions during high-volume booking requests.
- **SCAN Route Scheduling**: Efficient station-to-station route calculation using modified SCAN elevator scheduling algorithms.
- **Extensible OOP Design**: Modular separation of `SeatMapManager`, `RouteCalculator`, `BookingService`, and `PassengerNotifier`.

---

## 🛠️ Build & Setup Instructions

### Prerequisites
- **Java 17+** (Java 25 recommended for MindClash)
- **Maven 3.8+**

### Building Subprojects

```bash
# Clone repository
git clone https://github.com/akshaya-atm/AI-And-LLD-Systems.git
cd AI-And-LLD-Systems

# Build MindClash Debater
cd MindClash-Debater
./mvnw clean install

# Build Hyperloop Booking System
cd ../HyperloopBookingSystem
javac src/**/*.java
```

---

## 📄 License
Distributed under the MIT License. See `LICENSE` for more information.
