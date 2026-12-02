# Syllect

An evidence-oriented web intelligence and prospecting engine with bounded AI assistance.

## Prerequisites
- **Java:** JDK 21+ (Maven targets Java 21 bytecode)
- **Maven:** 3.9+
- **Node.js:** 20+ (with npm)
- **Docker & Docker Compose:** For local PostgreSQL

## Quick Start (Local Development)

### 1. Environment Configuration
Copy the example environment file:
```bash
cp .env.example .env
```

### 2. Start PostgreSQL
```bash
docker compose up -d postgres
```
Verify PostgreSQL is healthy:
```bash
docker compose ps
```

### 3. Run the Backend
```bash
cd backend
mvn spring-boot:run -Dspring-boot.run.profiles=local
```
Health endpoints:
- `GET http://localhost:8080/api/health`
- `GET http://localhost:8080/actuator/health`

### 4. Run the Frontend
```bash
cd frontend
npm install
npm run dev
```
Open `http://localhost:5173`.

## Build & Test Commands
- **Backend tests & build:** `cd backend && mvn -B verify`
- **Frontend lint & build:** `cd frontend && npm run lint && npm run build`

## Documentation
- [Architecture & Package Conventions](docs/architecture.md)
- [ADR-0001: Initial Architecture and Stack](docs/adr/0001-initial-architecture-and-stack.md)
