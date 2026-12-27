# Infrastructure Design Questions: U1 Walking Skeleton

These questions decide where the first unit runs. The Helm chart in `deploy/helm/travel-assistant/` already exists. Pick one letter per question, or write your own answer under X.

## Q1. Which Kubernetes cluster should the chart target first?

A. A local cluster for development and test (kind or minikube), then a managed cluster for staging (Recommended; matches "deploy to staging on merge")
B. A managed cluster from the start
X. Other (please specify)

[Answer]:

## Q2. Which ingress controller should route traffic?

A. ingress-nginx (Recommended; the chart's ingress settings already assume it)
B. Another controller (please specify)
X. Other (please specify)

[Answer]:

## Q3. Where should the container image be stored?

A. GitHub Container Registry (Recommended; the repository is on GitHub)
B. Another registry (please specify)
X. Other (please specify)

[Answer]:

## Q4. How should Kubernetes Secrets be created?

A. Created by the deployment pipeline from the CI secret store, never written to the repository (Recommended; matches NFR15)
B. Created by hand with kubectl
X. Other (please specify)

[Answer]:

## Q5. Which namespace should the application use?

A. A dedicated namespace named `travel-assistant` for each environment (Recommended)
B. The default namespace
X. Other (please specify)

[Answer]:
