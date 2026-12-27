# NFR Requirements Questions: U1 Walking Skeleton

These questions set the technology choices and quality targets for the first unit. Pick one letter per question, or write your own answer under X.

## Q1. Which technology stack should the skeleton use?

A. Java 21, Spring Boot 4.1.x, Spring Security, Spring AI, PostgreSQL 15, and Flyway for schema changes (Recommended; matches the requirements' technical constraints)
B. Another stack (please specify)
X. Other (please specify)

[Answer]: A

## Q2. Which library should create and check the signed tokens?

A. Spring Security's built-in JWT support (Nimbus) (Recommended; no extra library)
B. The jjwt library
X. Other (please specify)

[Answer]: A

## Q3. How should logs and traces be produced?

A. JSON logs, with OpenTelemetry traces and the metrics named in NFR14 (Recommended; NFR12 and NFR14)
B. Plain text logs only, with no traces in this release
X. Other (please specify)

[Answer]: A

## Q4. What availability target applies to the skeleton?

A. No separate target for the skeleton; NFR4 (99.5% for online tools) applies to U5 only (Recommended)
B. 99.9% for the whole application, from the first unit
X. Other (please specify)

[Answer]: A

## Q5. Where is HTTPS ended?

A. At the Kubernetes ingress with cert-manager and Let's Encrypt (Recommended; matches the Helm chart); the application listens on HTTP inside the cluster
B. Inside the application
X. Other (please specify)

[Answer]: A
