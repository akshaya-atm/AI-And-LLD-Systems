# 🤖 AI & 🏗️ LLD Systems Repository

Two Java projects explore multi-agent AI and low-level design. MindClash coordinates live debates. Hyperloop models passenger booking, routing and pod dispatch.

---

## 📂 Repository Index

| Project Name | Architecture Category | Primary Tech Stack | Key Engineering Highlights |
| :--- | :--- | :--- | :--- |
| [**🤖 MindClash Debater**](./MindClash-Debater/README.md) | Multi-Agent AI Simulation | `Java 25`, `Spring Boot 4`, `OpenAI Java SDK`, `SSE Streaming` | Round-based debate orchestration, automated judge scoring matrix, SSE event streaming |
| [**🚅 Hyperloop Booking System**](./HyperloopBookingSystem) | Transit simulation | `Java 11+`, `PriorityQueue`, `Threads` | Dijkstra’s algorithm, age-priority boarding, destination grouping and asynchronous pod release |

---

## 1. 🤖 [MindClash Debater](./MindClash-Debater/README.md)

MindClash runs debates between human and AI speakers. A moderator introduces the topic and three AI judges score the transcript across six criteria. Server-Sent Events deliver completed arguments, human turn prompts and the verdict to the browser.

[Explore the architecture, debate workflow and setup](./MindClash-Debater/README.md)

---

## 2. 🚅 [Hyperloop Booking System](./HyperloopBookingSystem)

A Java-based Hyperloop booking simulator combining Dijkstra’s shortest-path routing, priority-based passenger boarding, destination-based grouping and asynchronous pod fleet management.

At booking, the system finds the shortest route and calculates the fare. At dispatch, the oldest waiting passenger determines the pod’s destination. Other passengers going there board in age order until the pod fills. A background thread returns the pod to the fleet after the trip.

[Explore the design, command flows and demo](./HyperloopBookingSystem/README.md)

---

## 🛠️ Build & Setup Instructions

### Prerequisites
- **JDK 25** for MindClash
- **Maven 3.9**

### Building Subprojects

```bash
# Clone repository
git clone https://github.com/akshaya-atm/AI-And-LLD-Systems.git
cd AI-And-LLD-Systems

# Build MindClash Debater
cd MindClash-Debater
mvn clean package

# Build and run Hyperloop Booking System
cd ../HyperloopBookingSystem
javac -d bin -sourcepath src src/App.java
java -cp bin App
```
