Java Microservices demo (auto-instrumentation ready)

This repository contains 4 simple Spring Boot microservices wired to call each other so that automatic OpenTelemetry Java agent will capture distributed traces across services. Everything is zero-code for telemetry (the agent auto-instruments HTTP server and HTTP client calls). Use the OpenTelemetry Operator approach from earlier: annotate Deployments in dev namespace with instrumentation.opentelemetry.io/inject-java: "java-instrumentation" and make sure the java-instrumentation Instrumentation CR points to the Collector.


Project layout
java-microservices-opentelemetry/
├── auth-service/
│ ├── pom.xml
│ ├── src/main/java/com/example/auth/AuthApplication.java
│ ├── src/main/java/com/example/auth/controller/AuthController.java
│ ├── src/main/resources/application.yml
│ └── Dockerfile
├── webui-service/
│ ├── pom.xml
│ ├── src/main/java/com/example/webui/WebUiApplication.java
│ ├── src/main/java/com/example/webui/controller/WebUiController.java
│ ├── src/main/resources/application.yml
│ └── Dockerfile
├── data-service/
│ ├── pom.xml
│ ├── src/main/java/com/example/data/DataApplication.java
│ ├── src/main/java/com/example/data/controller/DataController.java
│ ├── src/main/resources/application.yml
│ └── Dockerfile
├── logout-service/
│ ├── pom.xml
│ ├── src/main/java/com/example/logout/LogoutApplication.java
│ ├── src/main/java/com/example/logout/controller/LogoutController.java
│ ├── src/main/resources/application.yml
│ └── Dockerfile
├── k8s/
│ ├── dev-namespace.yaml
│ ├── deployments/
│ │ ├── auth-deployment.yaml
│ │ ├── webui-deployment.yaml
│ │ ├── data-deployment.yaml
│ │ └── logout-deployment.yaml
│ └── services/
│ ├── auth-service.yaml
│ ├── webui-service.yaml
│ ├── data-service.yaml
│ └── logout-service.yaml
└── test-scripts/
└── load-test.sh





NOTE: This is purposely minimal. The Java code demonstrates distributed calls: webui-service calls auth-service (login) and data-service (insert). auth-service exposes /login and /logout and calls logout-service for logout flow. All outgoing RestTemplate or HttpClient calls will be auto-instrumented by the OpenTelemetry Java agent.


Overview:
Install OpenTelemetry Operator → 2. Install Tempo → 3. Create dev namespace and build/push microservice images → 4. Apply k8s services/deployments annotated for injection → 5. Create Instrumentation CR (name java-instrumentation) in dev → 6. Create OpenTelemetryCollector CR in observability → 7. Generate traffic and validate traces in Grafana.




Quick variables (edit before running)

REGISTRY=your-registry                 # e.g. docker.io/myorg or ghcr.io/myorg
PROJECT=/mnt/data/java-microservices-opentelemetry
OBS_NS=observability
APP_NS=dev
INSTR_NAME=java-instrumentation
COLLECTOR_NAME=otel-collector
TEMPO_RELEASE=tempo



1 — Install OpenTelemetry Operator (Helm)

The Operator provides the automatic injection of the Java auto-instrumentation (it adds an initContainer and sets JAVA_TOOL_OPTIONS for you). Install it into observability (or opentelemetry) namespace:

kubectl create ns $OBS_NS

helm repo add open-telemetry https://open-telemetry.github.io/opentelemetry-helm-charts
helm repo update

helm install opentelemetry-operator open-telemetry/opentelemetry-operator \
  -n $OBS_NS \
  --create-namespace \
  --set admissionWebhooks.certManager.enabled=false \
  --set admissionWebhooks.autoGenerateCert.enabled=true


Notes:

If your cluster has cert-manager prefer enabling it; the flags above let Helm create self-signed certs for the webhook. See Operator docs for details. 
OpenTelemetry

Wait until operator is ready:

kubectl -n $OBS_NS rollout status deploy/opentelemetry-operator
kubectl -n $OBS_NS get pods

2 — Install Grafana Tempo (Helm)

Use the Grafana Helm chart (deploys tempo-distributed by default). Install into the same observability namespace:

helm repo add grafana https://grafana.github.io/helm-charts
helm repo update

helm install $TEMPO_RELEASE grafana/tempo -n $OBS_NS --create-namespace


Confirm tempo services/pods:

kubectl -n $OBS_NS get pods,svc
# note the Tempo service name (often tempo or tempo-distributor) and the port (OTLP gRPC commonly on 4317)


Docs: Grafana Tempo Helm installation. 
Grafana Labs

3 — Build and push microservice images

From the project root ($PROJECT) build and push each service. Example for webui-service (repeat for auth-service, data-service, logout-service):

cd $PROJECT/webui-service
mvn -DskipTests package

docker build -t $REGISTRY/webui-service:0.0.1 .
docker push $REGISTRY/webui-service:0.0.1

# Repeat for other services:
# $PROJECT/auth-service  -> $REGISTRY/auth-service:0.0.1
# $PROJECT/data-service  -> $REGISTRY/data-service:0.0.1
# $PROJECT/logout-service-> $REGISTRY/logout-service:0.0.1


Edit the generated k8s manifests (in $PROJECT/k8s/deployments) to replace your-registry/... with $REGISTRY/... (or use sed to patch them).

4 — Create dev namespace and apply k8s manifests
kubectl apply -f $PROJECT/k8s/dev-namespace.yaml

# apply services first
kubectl apply -f $PROJECT/k8s/services -n $APP_NS

# then deployments (they are annotated for injection)
kubectl apply -f $PROJECT/k8s/deployments -n $APP_NS


Verify pods are starting:

kubectl -n $APP_NS get pods -w

5 — Create Instrumentation CR (zero-code injection) in dev

Create file instrumentation-java.yaml (use the content below) and apply to namespace dev. This tells the Operator to auto-attach the Java agent and to export OTLP to the collector endpoint (we will create the Collector CR next).

instrumentation-java.yaml:

apiVersion: opentelemetry.io/v1alpha1
kind: Instrumentation
metadata:
  name: java-instrumentation
  namespace: dev
spec:
  exporter:
    otlp:
      endpoint: "otel-collector.observability.svc.cluster.local:4317"
      protocol: grpc
  env:
    - name: OTEL_RESOURCE_ATTRIBUTES
      value: "deployment.environment=dev,team=platform"
    - name: OTEL_PROPAGATORS
      value: "tracecontext,baggage"
    - name: OTEL_TRACES_SAMPLER
      value: "parentbased_traceidratio"
    - name: OTEL_TRACES_SAMPLER_ARG
      value: "1"   # sample all for testing
  java:
    autoAttach: true
    image: "ghcr.io/open-telemetry/opentelemetry-operator/autoinstrumentation-java:latest"


Apply:

kubectl apply -f instrumentation-java.yaml


Notes:

Operator uses this CR to decide what to inject into annotated pods. See Operator auto-instrumentation docs. 
OpenTelemetry
+1

6 — Create OpenTelemetryCollector CR (Operator-managed collector)

Create otel-collector-cr.yaml in observability (this creates the Collector Deployment + Service that agents will talk to):

otel-collector-cr.yaml (example):

apiVersion: opentelemetry.io/v1beta1
kind: OpenTelemetryCollector
metadata:
  name: otel-collector
  namespace: observability
spec:
  mode: deployment
  image: "otel/opentelemetry-collector-contrib:0.106.0"  # pin as needed
  config: |
    receivers:
      otlp:
        protocols:
          grpc:
            endpoint: 0.0.0.0:4317
          http:
            endpoint: 0.0.0.0:4318
    processors:
      batch: {}
      resource:
        attributes:
          - key: service.namespace
            action: upsert
            value: "dev"
    exporters:
      otlp/tempo:
        endpoint: "tempo.observability.svc.cluster.local:4317"
        tls:
          insecure: true
    service:
      pipelines:
        traces:
          receivers: [otlp]
          processors: [resource, batch]
          exporters: [otlp/tempo]


Apply it:

kubectl apply -f otel-collector-cr.yaml
kubectl -n $OBS_NS get pods,svc


Notes:

The CR creates a collector deployment and a service (name will be based on CR; check kubectl get svc -n observability if you need exact DNS). The Collector forwards traces to Tempo using OTLP. See Collector config docs. 
OpenTelemetry

7 — Confirm injection happened on your app pods

When the Operator injects the java agent it adds an initContainer (named opentelemetry-auto-instrumentation) and sets JAVA_TOOL_OPTIONS.

Check one of the app pods:

POD=$(kubectl -n $APP_NS get pods -l app=webui -o jsonpath='{.items[0].metadata.name}')
kubectl -n $APP_NS describe pod $POD | sed -n '1,200p'


Look for:

an initContainer opentelemetry-auto-instrumentation (or similar).

JAVA_TOOL_OPTIONS in the container env.

App container logs should show the javaagent startup banner when JVM starts.

If injection didn't occur:

confirm the annotation instrumentation.opentelemetry.io/inject-java: "java-instrumentation" exists on the Deployment template metadata, and the Instrumentation resource exists in the same namespace. See Operator auto-inject troubleshooting. 
OpenTelemetry

8 — Generate traffic (use the provided load-test)

Port-forward the webui service to localhost and run the load test script:

# forward webui svc port 80 -> local 8080
kubectl -n $APP_NS port-forward svc/webui-service 8080:80 &

# from another shell
$PROJECT/test-scripts/load-test.sh http://localhost:8080/webui/login 200
# or run several rounds to produce many traces


This creates distributed traces: webui → auth → data and logout flows. The Java agent auto-instruments incoming server spans and outgoing HTTP client spans.

9 — Inspect Collector and Tempo logs

Collector should log receiving traces:

kubectl -n $OBS_NS logs deploy/otel-collector -c otel-collector -f


Tempo logs:

kubectl -n $OBS_NS get pods -l app.kubernetes.io/name=tempo -o name
kubectl -n $OBS_NS logs <tempo-distributor-pod> -f


Look for messages indicating OTLP traces were received and forwarded.

10 — Add Tempo as a Grafana datasource & view traces

If you have Grafana installed in-cluster or locally, add a Tempo datasource:

Grafana UI → Configuration (gear) → Data sources → Add data source → choose Tempo.

URL: http://tempo.observability.svc.cluster.local:3100 (verify service/port with kubectl get svc -n $OBS_NS).

Save & Test.

Open Explore → choose Tempo datasouce → search by service to find webui-service, auth-service, data-service, etc. Select a trace and expand — you’ll see parent/child spans with timing and attributes.

(Tempo + Grafana helm docs referenced). 
Grafana Labs

11 — Useful kubectl checks & debug commands

See pods/services:

kubectl -n $APP_NS get pods,svc
kubectl -n $OBS_NS get pods,svc


Describe a pod (see initContainers/env):

kubectl -n $APP_NS describe pod <pod-name>


View app logs (look for agent banner):

kubectl -n $APP_NS logs <pod-name> -c <app-container-name>


Check Collector config/status:

kubectl -n $OBS_NS get opentelemetrycollectors
kubectl -n $OBS_NS get opentelemetrycollectors $COLLECTOR_NAME -o yaml

12 — Recommended testing checklist

Pod shows initContainer opentelemetry-auto-instrumentation.

JAVA_TOOL_OPTIONS present in app container env.

App logs include agent bootstrap banner.

Collector logs show OTLP traces received.

Tempo logs show ingestion or no errors.

Grafana Explore shows traces & spans for webui-service etc.


