# Domain Design Questions

These questions decide the building blocks (components) of the travel assistant. Pick one letter per question, or write your own answer under X.

## Q1. How should the components be split?

A. Modular monolith: one Spring Boot application with separate modules (Recommended for the first release)
B. Separate services: one deployable service per component
X. Other (please specify)

[Answer]:

## Q2. Where should the planning logic (the LLM orchestration with Spring AI) sit?

A. A single Planning component that owns the chat, the tools, and plan creation (Recommended)
B. Chat and planning as separate components
X. Other (please specify)

[Answer]:

## Q3. Which component owns the knowledge base (documents, embeddings, retrieval)?

A. One Knowledge component that owns loading, embedding, storage in Qdrant, and retrieval (Recommended)
B. Two components: one for loading and one for retrieval
X. Other (please specify)

[Answer]:

## Q4. Where do the online tools (weather, hotels, attractions) sit?

A. One External Information component with one adapter per source, so each source can fail on its own (Recommended, supports US5.4)
B. Each source is its own component
X. Other (please specify)

[Answer]:

## Q5. Where do accounts and sign-in sit?

A. One Identity component that owns users, passwords, tokens, and roles (Recommended)
B. Identity inside the Planning component
X. Other (please specify)

[Answer]:

## Q6. Which component owns the 30-day retention job?

A. Each owning component removes its own expired data through a shared scheduled job (Recommended)
B. A separate Retention component that deletes across components
X. Other (please specify)

[Answer]:
