# Job Application Tracker — API

![CI](https://github.com/lance-zou-k/job-tracker/actions/workflows/ci.yml/badge.svg)

A full-stack web app for tracking job applications from first submission to final outcome. Users sign up, log in, and manage their own applications from a dashboard.

This repository is the **Spring Boot REST API**. The React frontend lives in [job-tracker-frontend](https://github.com/lance-zou-k/job-tracker-frontend).

**Built:** Jul 2026 – Sep 2026

## Demo

[![Watch the 2-minute demo on YouTube](docs/demo-thumbnail.png)](https://youtu.be/zinsAG0lcwE)

A 2-minute walkthrough: sign up, log in, add applications, see the dashboard update, delete, and log out.

![Login](docs/login.png)
![Dashboard](docs/mainpage_with_examples.png)

## Features

- Registration and login with BCrypt-hashed passwords and stateless JWT authentication
- Per-user data isolation: every query is scoped to the logged-in user, so nobody can read, edit or delete another user's applications by guessing an id
- Create, read, update and delete job applications across five stages: `APPLIED`, `PHONE_SCREEN`, `INTERVIEW`, `OFFER`, `REJECTED`
- Dashboard (in the frontend) with counts per stage, total applications and response rate
- Integration tests covering authentication, CRUD and cross-user access, run in CI on every push
- Docker image and Docker Compose setup with PostgreSQL

## Tech Stack

| Layer | Technology |
|---|---|
| Frontend | React 19, Vite, Tailwind CSS |
| Backend | Java 21, Spring Boot 4.1, Spring Web MVC |
| Security | Spring Security, JWT (jjwt) with a custom request filter, BCrypt |
| Database | PostgreSQL via Spring Data JPA / Hibernate |
| Testing | JUnit 5, MockMvc, H2 (in-memory) |
| DevOps | Docker, Docker Compose, GitHub Actions |

## Architecture

```
React (Vite)  --HTTP/JSON + JWT-->  Spring Boot REST API  --JPA-->  PostgreSQL
```

The backend uses a layered structure:

- **Controller**: handles HTTP requests (`AuthController`, `ApplicationController`, `HealthController`)
- **Service**: business logic and ownership checks (`ApplicationService`)
- **Repository**: database access with Spring Data JPA (`ApplicationRepository`, `UserRepository`)
- **Security**: `JwtFilter` reads the `Authorization: Bearer <token>` header on each request, `JwtUtil` signs and verifies tokens, and `SecurityConfig` sets up the stateless filter chain and CORS

## Getting Started

### Option A: Docker Compose (easiest)

Requires Docker. This starts PostgreSQL and the API on `http://localhost:8080`:

```bash
JWT_SECRET=$(openssl rand -base64 48) docker compose up --build
```

### Option B: Run locally

Requires Java 21 and PostgreSQL.

1. Create the database:

   ```sql
   CREATE DATABASE jobtracker;
   ```

2. Set the environment variables (the defaults are shown in `src/main/resources/application.properties`):

   | Variable | Required | Default |
   |---|---|---|
   | `JWT_SECRET` | yes | none; use a random string of 32+ characters |
   | `DB_URL` | no | `jdbc:postgresql://localhost:5432/jobtracker` |
   | `DB_USERNAME` / `DB_PASSWORD` | no | `postgres` / `postgres` |
   | `CORS_ALLOWED_ORIGINS` | no | `http://localhost:5173` (comma-separated) |
   | `PORT` | no | `8080` |

3. Start the API:

   ```bash
   export JWT_SECRET=$(openssl rand -base64 48)
   ./mvnw spring-boot:run
   ```

Then start the [frontend](https://github.com/lance-zou-k/job-tracker-frontend), which runs on `http://localhost:5173`.

### Running the tests

```bash
./mvnw verify
```

The tests use an in-memory H2 database, so they don't need PostgreSQL.

## Deploying for Free

The app runs on free tiers. Check each provider's current limits.

| Part | Host |
|---|---|
| Database | [Neon](https://neon.tech) free PostgreSQL |
| API | [Render](https://render.com) free web service, using `render.yaml` and the Dockerfile |
| Frontend | [Vercel](https://vercel.com) |

1. **Database:** create a Neon project. Its connection string looks like `postgresql://USER:PASSWORD@HOST/DB?sslmode=require`. For Spring, split it into:
   - `DB_URL=jdbc:postgresql://HOST/DB?sslmode=require`
   - `DB_USERNAME=USER`
   - `DB_PASSWORD=PASSWORD`
2. **API:** in Render, choose New → Blueprint and select this repo. Enter the three DB values and set `CORS_ALLOWED_ORIGINS` to your Vercel URL. Render generates `JWT_SECRET` for you.
3. **Frontend:** in Vercel, set `VITE_API_URL` to the Render URL (e.g. `https://jobtracker-api.onrender.com`) and redeploy.

Free Render services sleep after a period of inactivity, so the first request can take up to a minute while the API wakes up.

## API Overview

| Method | Endpoint | Description | Auth |
|---|---|---|---|
| POST | `/auth/register` | Create an account (`201`, `400` invalid input, `409` email taken) | No |
| POST | `/auth/login` | Log in and receive a JWT (`200`, `401`) | No |
| GET | `/health` | Health check | No |
| GET | `/applications` | List your applications | Yes |
| GET | `/applications/{id}` | Get one of your applications | Yes |
| POST | `/applications` | Add an application (`201`) | Yes |
| PUT | `/applications/{id}` | Update one of your applications | Yes |
| DELETE | `/applications/{id}` | Delete one of your applications (`204`) | Yes |

Authenticated requests send the token as `Authorization: Bearer <token>`. Requests without a valid token get `401`. An id that doesn't exist or belongs to another user gets `404`.

Example application body:

```json
{
  "companyName": "Shopify",
  "role": "Software Developer",
  "status": "APPLIED",
  "dateApplied": "2026-11-20",
  "notes": "Referral from a friend",
  "contactName": "Sam"
}
```

## What I Learned

- Designing a stateless authentication flow with Spring Security and a custom JWT filter
- Preventing insecure direct object references (IDOR) by scoping every query to the authenticated user, and keeping password hashes out of API responses
- Modeling relational data with Spring Data JPA and PostgreSQL
- Writing integration tests with MockMvc that exercise the real security filter chain
- Containerizing the app with Docker and running tests in CI with GitHub Actions
- Connecting a React frontend to a REST API and handling CORS

## Future Improvements

- Search and filtering by company, status or date
- Deadlines and reminders for follow-ups
- Database migrations with Flyway instead of `ddl-auto=update`
