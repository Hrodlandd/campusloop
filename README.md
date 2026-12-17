# CampusLoop

CampusLoop is a student marketplace with a Spring Boot API and a React frontend.

## Repository layout

```text
backend/   Spring Boot application, Maven wrapper, IntelliJ project files
frontend/  React application and Vite configuration
```

## Run locally

Start the backend from the repository root:

```powershell
.\backend\mvnw.cmd -f backend\pom.xml spring-boot:run
```

In another terminal, start the frontend:

```powershell
Set-Location .\frontend
npm.cmd install
npm.cmd run dev
```

The backend requires Java 21 and PostgreSQL. Configuration, environment variables, API routes, and feature details are documented in [backend/README.md](backend/README.md).

The root `pom.xml` is a Maven aggregator for `backend/`. In IntelliJ IDEA, open the repository root, reload all Maven projects, and run the `CampusloopApplication` configuration using the `campusloop` module.
