# MythKeeper

A modern campaign management platform built for tabletop roleplaying games.

MythKeeper helps Game Masters organize campaigns, manage NPCs, track quests, record session notes, and build immersive worlds through an intuitive web application.

Designed as a full-stack portfolio project, MythKeeper demonstrates enterprise software architecture using Java, Spring Boot, React, and PostgreSQL.

---

## Features

### Campaign Management

- Create and manage multiple campaigns
- Invite players
- Campaign dashboard
- Session timeline

### NPC Management

- Character profiles
- Portrait uploads
- Relationships
- Current location
- Status tracking

### Session Notes

- Rich Markdown editor
- Session history
- Search
- Attach notes to campaigns

### Quest Tracking

- Active, Completed, Failed, Hidden
- Rewards
- Linked NPCs
- Linked Locations

### World Building

- Locations
- Regions
- Maps
- Connected lore

### Encounters

- Monsters
- Initiative tracker (planned)
- Combat notes

---

## Technology Stack

### Backend

- Java 21
- Spring Boot 3
- Spring Security
- Spring Data JPA
- PostgreSQL
- Flyway
- JWT Authentication
- Maven

### Frontend

- React
- TypeScript
- Vite
- React Router
- TanStack Query
- Material UI

### DevOps

- Docker
- Docker Compose
- GitHub Actions

---

## Screenshots

Coming Soon

---

## Project Goals

This project exists to demonstrate modern enterprise software development practices including:

- Layered architecture
- RESTful API design
- Authentication & Authorization
- Database migrations
- Dockerized development
- CI/CD
- Responsive UI
- Automated testing

---

## Planned Features

- Interactive campaign maps
- Timeline visualization
- Initiative tracker
- Dice roller
- AI-powered NPC generation
- Relationship graph
- PDF exports
- Search
- Notifications

---

## Running Locally

### Prerequisites

- Java 21+
- Node 22+
- PostgreSQL 16+
- Maven
- Docker (optional)

### Backend

```bash
cd backend

./mvnw spring-boot:run
```

### Frontend

```bash
cd frontend

npm install

npm run dev
```

---

## Project Structure

```
mythkeeper/

backend/
frontend/
docs/
docker/
.github/

README.md
```

---

## API Documentation

Swagger UI

```
http://localhost:8080/swagger-ui.html
```

---

## License

MIT