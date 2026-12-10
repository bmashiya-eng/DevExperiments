Platform engineering field guide · December 2026

# Backstage, Argo CD, Crossplane and Kyverno: one platform, four jobs

The portal is where developers ask. Git is where the request is written down. Argo CD makes the cluster match Git, Crossplane turns requests into real Azure infrastructure, and Kyverno checks every request on the way in. This is the map to explain it from.

The conceptual map. Read it top to bottom as one request: a developer asks in the portal, the answer is written to Git, Argo CD delivers it, Kyverno checks it, Crossplane builds the cloud parts. The platform team owns the templates, policies and compositions; product teams consume them.

### The 60-second version to say out loud

“Today a new engineer waits weeks for access, a repo, a pipeline and somewhere to test. We're building an Internal Developer Platform so that's a ten-minute self-service flow. **Backstage** is the front door: a catalog of everything we own and templates that encode our golden paths. Everything it creates lands in **Git**, so every change is reviewed and auditable. **Argo CD** continuously makes our clusters match Git. **Crossplane** lets us offer infrastructure such as a database or a sandbox as a simple API, built the approved way. **Kyverno** enforces our rules, like region and labelling, on every single request. Developers get speed; risk and compliance get guarantees by construction.”

[How they fit](#how-they-fit) [Backstage](#backstage) [Argo CD](#argo-cd) [Crossplane](#crossplane) [Kyverno](#kyverno) [End-to-end flow](#end-to-end) [Tough questions](#faq) [Learn more](#resources)

## How the four fit together

Each tool answers one question. If your audience remembers nothing else, give them this table. All four are open-source CNCF projects and all four are “Kubernetes-native”: they store their configuration as Kubernetes-style YAML and work by reconciliation, continually comparing what was asked for with what exists.

| Tool | Question it answers | Plain-English analogy | Main thing it manages |
| --- | --- | --- | --- |
| **Backstage** | What do we have, who owns it, and how do I create a new one the right way? | The shop front and menu | Catalog entities, templates, docs, plugin views |
| **Argo CD** | Does what's running match what's in Git? If not, fix it. | A thermostat for deployments | Applications: Git path → cluster and namespace |
| **Crossplane** | How do I offer cloud infrastructure as a simple, safe, self-service API? | A vending machine for infrastructure | Composite resources (your APIs) and managed cloud resources |
| **Kyverno** | Is this request allowed, and should anything be added or created alongside it? | Building inspector at the door | Policies that validate, mutate, generate, clean up and verify images |

**The key idea to land:** only Backstage is something developers “use”. The other three are machinery behind a Git commit. That's what makes the platform auditable: the portal never changes production directly; it opens a pull request.

## Backstage: the developer portal

An open framework, created at Spotify, for building your own developer portal. It is not a finished product: you assemble a TypeScript app from plugins, host it, and upgrade it. That's its power and its cost.

Backstage is a two-tier app. The backend, highlighted, does the real work: each feature is a backend plugin, and everything persists in PostgreSQL. Integrations are how one screen can show a service's code, pods, Argo CD sync state, Sonar quality gate and Nexus artefacts side by side.

### Every component, and what to say about it

| Component | What it does | Say this to a technical audience |
| --- | --- | --- |
| **Software Catalog** | Central registry of entities (services, APIs, resources, teams), ingested from `catalog-info.yaml` files in Git and from providers such as Entra ID or GitHub orgs. | “Ownership lives next to the code, so the catalog stays true without a spreadsheet.” |
| **Entity providers & processors** | Providers pull entities in (from Git locations, Entra ID, Azure DevOps, Kubernetes); processors validate, enrich and emit relationships. | “The catalog is a pipeline; we can plug our own sources into it.” |
| **Software Templates (Scaffolder)** | Form-driven workflows that run actions: fetch a skeleton, render it, publish a repo, open a PR, register in the catalog. Custom actions are TypeScript. | “Golden paths as code. The approved way is the easiest way.” |
| **TechDocs** | Docs-as-code: Markdown in the repo, built with MkDocs, published to storage such as Azure Blob, rendered on the entity page. | “Docs are versioned and reviewed with the code they describe.” |
| **Search** | Indexes catalog, docs and other collators. Engine is pluggable: Postgres or OpenSearch/Elasticsearch. | “One search box across services, APIs and docs.” |
| **Auth & identity** | Signs users in through an OIDC provider and resolves them to catalog `User`/`Group` entities. | “SSO with Entra ID; your groups become owners.” |
| **Permission framework** | Policy hooks deciding who may see entities, run templates or trigger actions. | “Fine-grained authorisation, written as code.” |
| **Kubernetes plugin** | Shows pods, deployments and errors for an entity across clusters, matched by annotation. | “Developers see runtime state without kubectl access.” |
| **Proxy** | Lets frontend plugins call third-party APIs through the backend, keeping tokens server-side. | “Secrets never reach the browser.” |
| **Plugins** | Hundreds of community and vendor plugins (Argo CD, SonarQube, Nexus, GitHub Actions, Azure Pipelines…), plus your own. | “We integrate the tools we already pay for, not replace them.” |

### The catalog's data model

Entity kinds and their relationships. The yellow Component is what most teams register first; ownership (Group → Component) is the relationship that pays off soonest, because it answers “who do I call?”.

### Workflow: what happens when someone clicks “Create”

Each step is a scaffolder action (built-in names shown underneath). Step 4 is the hand-off point: from here on, nothing happens that isn't in Git.

### A component's descriptor

```
apiVersion: backstage.io/v1alpha1
kind: Component
metadata:
  name: orders-service
  annotations:
    github.com/project-slug: platform/orders-service
    backstage.io/kubernetes-id: orders-service
    argocd/app-name: orders-service
    sonarqube.org/project-key: orders-service
spec:
  type: service
  lifecycle: production
  owner: group:team-orders
  system: card-payments
  providesApis: [orders-api]
  dependsOn: ['resource:orders-db']
```

The annotations are how plugins find the same service in other tools: one file wires the Kubernetes, Argo CD and SonarQube tabs.

### A golden-path template (trimmed)

```
apiVersion: scaffolder.backstage.io/v1beta3
kind: Template
metadata:
  name: service-with-db
  title: Service + sandbox database
spec:
  owner: group:platform-team
  type: service
  parameters:
    - title: Service details
      required: [name, owner]
      properties:
        name: { type: string }
        owner:
          type: string
          ui:field: OwnerPicker
        dbSize: { type: string, enum: [small, medium], default: small }
  steps:
    - id: fetch
      action: fetch:template
      input:
        url: ./skeleton
        values: { name: '${{ parameters.name }}' }
    - id: publish
      action: publish:github
      input:
        repoUrl: 'github.example.com?owner=platform&repo=${{ parameters.name }}'
    - id: register
      action: catalog:register
      input:
        repoContentsUrl: '${{ steps.publish.output.repoContentsUrl }}'
        catalogInfoPath: /catalog-info.yaml
```

Examples use illustrative names (orders-service, github.example.com).

### Where Backstage is in late 2026

- **New Backend System** is the only backend model now; plugins are installed with a line of code and configured in `app-config.yaml`.
- **New Frontend System** became the default for new apps in v1.49 and reached its 1.0 milestone in v1.57; plugins are wired declaratively as “extensions”. If you start fresh, start on it.
- **Actions Registry + MCP server**: Backstage can expose catalog and scaffolder actions to AI agents. The catalog becomes the context layer for assistants.
- **Backstage UI**, a new design system, is replacing Material UI components in core plugins.

**Gotchas worth admitting:** you need a small team who can write TypeScript and keep up with monthly releases; catalog quality decays without ownership rules; and templates are only “golden” if the platform team maintains them like products.

## Argo CD: GitOps continuous delivery

A Kubernetes controller that keeps clusters in the state described in Git. CI builds and tests; Argo CD deploys by *pulling*. Nothing outside the cluster needs admin credentials to it.

The application controller, highlighted, is the heart: it holds a live cache of every cluster, compares it with what the repo server rendered from Git, and syncs the difference. One Argo CD can manage many clusters (hub-and-spoke), or you can run one per cluster.

### Every component

| Component | What it does | Say this |
| --- | --- | --- |
| **API server** | gRPC/REST API behind the web UI and `argocd` CLI; handles RBAC, SSO, webhooks from Git. | “The only door humans use, and it's behind SSO.” |
| **Repo server** | Clones Git (or pulls OCI/Helm), runs Helm/Kustomize/plugins to produce plain manifests. Stateless. | “Rendering is isolated from the component that holds cluster credentials.” |
| **Application controller** | Watches clusters, computes diffs, runs syncs, assesses health. Can be sharded across clusters. | “A reconciliation loop, not a one-shot pipeline step.” |
| **ApplicationSet controller** | Templates many Applications from generators: list, cluster, Git directories/files, pull requests, SCM provider, matrix/merge. | “One definition onboards a hundred services or a preview per PR.” |
| **Redis** | Cache for rendered manifests and cluster state. Disposable. | “Performance only; no source of truth lives here.” |
| **Dex** (optional) | OIDC broker for SSO; can be skipped if connecting straight to Entra ID. | “Groups from Entra ID map to Argo CD roles.” |
| **Notifications controller** | Sends sync/health events to Teams, Slack, email, webhooks. | “Teams hear about failed deploys where they already work.” |
| **Source hydrator / commit server** (newer) | Renders manifests and commits the hydrated output back to Git, so what's deployed is reviewable as plain YAML. | “The exact YAML that hit prod is in Git, not just the template.” |

### Key concepts

- **Application**: “this Git path → this cluster and namespace”.
- **AppProject**: the tenancy boundary. Limits which repos, clusters, namespaces and resource kinds a team's Applications may use.
- **Sync status**: *Synced* or *OutOfSync* (does live match Git?).
- **Health status**: *Healthy, Progressing, Degraded, Suspended, Missing* (is it actually working?). Custom health checks in Lua cover CRDs like Crossplane XRs.

- **Auto-sync, self-heal, prune**: apply on change, revert manual edits, delete what was removed from Git.
- **Sync waves & hooks**: order resources (`argocd.argoproj.io/sync-wave`) and run PreSync/PostSync jobs such as migrations.
- **App-of-apps**: an Application that deploys other Applications, used to bootstrap a cluster.
- **Reconciliation**: Git is polled every few minutes by default (about 120s plus jitter), or instantly via webhook.

The loop never ends. If someone edits production with kubectl, step 3 sees drift and step 4 (with self-heal on) puts Git's version back. That is the property auditors like.

### An Application

```
apiVersion: argoproj.io/v1alpha1
kind: Application
metadata:
  name: orders-service
  namespace: argocd
spec:
  project: team-orders
  source:
    repoURL: https://github.example.com/platform/deployments.git
    targetRevision: main
    path: apps/orders-service/dev
  destination:
    server: https://kubernetes.default.svc
    namespace: team-orders
  syncPolicy:
    automated: { prune: true, selfHeal: true }
    syncOptions: [CreateNamespace=true]
```

### A preview environment per pull request

```
apiVersion: argoproj.io/v1alpha1
kind: ApplicationSet
metadata:
  name: orders-previews
  namespace: argocd
spec:
  goTemplate: true
  generators:
    - pullRequest:
        github:
          owner: platform
          repo: orders-service
          api: https://github.example.com/api/v3/
        requeueAfterSeconds: 300
  template:
    metadata:
      name: 'orders-pr-{{.number}}'
    spec:
      project: sandboxes
      source:
        repoURL: https://github.example.com/platform/orders-service.git
        targetRevision: '{{.head_sha}}'
        path: deploy
      destination:
        server: https://kubernetes.default.svc
        namespace: 'orders-pr-{{.number}}'
      syncPolicy:
        automated: { prune: true }
        syncOptions: [CreateNamespace=true]
```

Open a PR and an environment appears; merge or close it and the Application, and everything in it, is deleted. This is the cheapest route to the ephemeral environments your developers are missing.

**Version note:** Argo CD is on its 3.x line (3.0 shipped in 2025 with safer defaults); 2.x is out of support. Recent releases focused on ApplicationSet scale, progressive sync, the source hydrator and OIDC token refresh.

## Crossplane: infrastructure as Kubernetes APIs

Crossplane turns your cluster into a control plane for cloud resources. The platform team designs simple APIs, for example `AppDatabase` with a size and region; developers request one; Crossplane builds and keeps reconciling the approved set of real Azure resources behind it.

The request on the left is tiny; the right side is the full, approved implementation. Developers see the XR's schema; the platform team owns everything else and can change it without changing the API.

### Every component

| Piece | What it is | Say this |
| --- | --- | --- |
| **Managed resource (MR)** | One cloud resource as a Kubernetes object, e.g. an Azure `FlexibleServer`. Continuously reconciled: drift is corrected. | “Like Terraform resources, but always running and self-healing.” |
| **Provider** | A controller package that knows a cloud's API. Azure providers are split into service families (network, storage, Postgres…) so you install only what you need. | “Install the Postgres provider; get Postgres CRDs.” |
| **ProviderConfig** | Which identity and subscription a provider uses. Prefer workload identity over stored secrets. | “Credentials live with the platform, never with app teams.” |
| **CompositeResourceDefinition (XRD)** | Defines your own API: group, kind, OpenAPI schema with enums and defaults. | “We publish a contract; the schema is the first guardrail.” |
| **Composite resource (XR)** | An instance of your API: the developer's request. | “One small YAML file per database.” |
| **Composition** | The implementation: a pipeline of functions that turns an XR into the resources to create. Several can exist per XRD (e.g. sandbox vs production). | “Same API, different implementations per environment.” |
| **Composition functions** | Pluggable steps: patch-and-transform, Go templating, KCL, Python, auto-ready, or your own in Go/Python. | “Real code where YAML patching runs out of road.” |
| **Configuration package** | XRDs + Compositions bundled as an OCI image with dependencies. | “Our platform APIs are versioned and shipped like software.” |
| **Operations** (v2) | `Operation`, `CronOperation`, `WatchOperation`: run function pipelines for day-2 tasks such as rotations or checks. | “Not just create: also run the routine maintenance.” |

### What changed in Crossplane v2 (important if you read older tutorials)

- XRs and managed resources are **namespaced by default**, so a team's database lives in the team's namespace and normal Kubernetes RBAC applies.
- **Claims are gone** for new APIs: developers create the namespaced XR directly. Older v1-style cluster-scoped XRs with claims still work for backwards compatibility.
- Compositions can include **any Kubernetes resource** (a Deployment, a Secret, an Argo CD Application), so one XR can stand up a whole app, not only cloud infrastructure.
- Compositions run in **Pipeline mode** with functions. Namespaced provider API groups carry an `.m.` (e.g. `…azure.m.upbound.io`).

### The API you publish (XRD)

```
apiVersion: apiextensions.crossplane.io/v2
kind: CompositeResourceDefinition
metadata:
  name: appdatabases.platform.example.io
spec:
  group: platform.example.io
  names: { kind: AppDatabase, plural: appdatabases }
  scope: Namespaced
  versions:
    - name: v1alpha1
      served: true
      referenceable: true
      schema:
        openAPIV3Schema:
          type: object
          properties:
            spec:
              type: object
              required: [size, region]
              properties:
                size: { type: string, enum: [small, medium] }
                region: { type: string }
```

### What a developer writes (XR)

```
apiVersion: platform.example.io/v1alpha1
kind: AppDatabase
metadata:
  name: orders-db
  namespace: team-orders
spec:
  size: small
  region: southafricanorth
```

### How it's built (Composition, trimmed)

```
apiVersion: apiextensions.crossplane.io/v1
kind: Composition
metadata:
  name: appdatabase-azure
spec:
  compositeTypeRef:
    apiVersion: platform.example.io/v1alpha1
    kind: AppDatabase
  mode: Pipeline
  pipeline:
    - step: render
      functionRef: { name: function-patch-and-transform }
      input:
        apiVersion: pt.fn.crossplane.io/v1beta1
        kind: Resources
        resources:
          - name: server
            base:
              apiVersion: dbforpostgresql.azure.m.upbound.io/v1beta1
              kind: FlexibleServer
              spec:
                forProvider:
                  version: "16"
                  skuName: B_Standard_B1ms
            patches:
              - fromFieldPath: spec.region
                toFieldPath: spec.forProvider.location
    - step: ready
      functionRef: { name: function-auto-ready }
```

Teaching example: a real FlexibleServer also needs a resource group, admin login and network settings.

**Crossplane vs Azure Dev Box:** they solve different problems. Dev Box gives a developer a cloud workstation; Crossplane gives teams self-service infrastructure (databases, namespaces, sandboxes) that their apps run on. Also check which Azure provider distribution you adopt (Upbound's or the community `crossplane-contrib` one) and its image-access and versioning terms before standardising.

## Kyverno: policy as code for Kubernetes

A policy engine that sits in the Kubernetes API server's admission path. Every create or update, whether from a human, Argo CD or Crossplane, is checked against your rules before it's stored. Policies are Kubernetes resources, written in YAML with CEL expressions: no new language to learn.

Kyverno hooks the two highlighted admission phases. Because Argo CD and Crossplane write through the same API server, one set of policies governs humans, pipelines and platform controllers alike.

### What a policy can do

| Capability | Policy type (CEL, v1) | Example in a bank |
| --- | --- | --- |
| **Validate** | `ValidatingPolicy` | Deny resources outside South Africa or EU regions; require `owner` and `cost-centre` labels; block privileged pods. |
| **Mutate** | `MutatingPolicy` | Inject default resource limits, tolerations, or the approved image registry prefix. |
| **Generate** | `GeneratingPolicy` | When a team namespace appears, create its NetworkPolicy, quota and RoleBindings. |
| **Verify images** | `ImageValidatingPolicy` | Only run images signed by your CI (Cosign / Notary) and pulled from Nexus. |
| **Clean up** | `DeletingPolicy` | Delete sandbox namespaces older than 7 days. |
| **Exceptions** | `PolicyException` | Time-boxed, reviewed waivers instead of disabling a rule. |

- **Two generations of policy.** The original `ClusterPolicy`/`Policy` (YAML patterns) still works. The CEL-based types above were introduced from 1.14, became the recommended model in 1.16 and reached v1 in 1.17, with *Namespaced…* variants so teams can own policies in their namespace. Start new work on the CEL types.
- **Audit before Enforce.** Roll a policy out with `validationActions: [Audit]`, read the PolicyReports, then switch to `[Deny]`.
- **Shift left.** The Kyverno CLI runs the same policies in CI against rendered manifests, so a PR fails before Argo CD ever sees it.
- **Native compatibility.** A ValidatingPolicy can be compiled into a Kubernetes `ValidatingAdmissionPolicy` so the API server evaluates it in-process.

### Data residency as a policy

```
apiVersion: policies.kyverno.io/v1
kind: ValidatingPolicy
metadata:
  name: restrict-database-regions
spec:
  validationActions: [Deny]
  matchConstraints:
    resourceRules:
      - apiGroups: [platform.example.io]
        apiVersions: ['*']
        operations: [CREATE, UPDATE]
        resources: [appdatabases]
  validations:
    - expression: >-
        object.spec.region in
        ['southafricanorth', 'southafricawest', 'westeurope', 'northeurope']
      message: Databases must be created in South Africa or EU regions.
```

This is the slide that sells the platform to risk: the residency rule is enforced on the Crossplane API itself, so no template, script or human can create a database in the wrong region.

## End-to-end: “I need a new service with a sandbox database”

The sequence to walk through live. Twelve steps, one human action.

Solid arrows are requests; dashed arrows are results flowing back. Note the yellow lanes: Backstage starts it, Kyverno is the gate everything passes through. If step 7 fails, the PR's Argo CD app shows the denial message and nothing is created.

### Who owns what

- **Platform team:** templates, XRDs and Compositions, Kyverno policies, AppProjects, cluster bootstrap (app-of-apps).
- **Product teams:** their repos, `catalog-info.yaml`, XR instances, their Argo CD Applications inside their AppProject.
- **Security & risk:** review policy changes by PR; read PolicyReports.

### Defence in depth, in one breath

- Git branch protection and CODEOWNERS on config repos.
- XRD schema rejects nonsense (only *small* or *medium*).
- AppProject limits where a team can deploy.
- Kyverno enforces rules nobody can bypass, including the platform's own controllers.
- Argo CD self-heal undoes manual drift.

## Tough questions you'll get, and fair answers

Why Argo CD and not Flux?

Both are mature, CNCF-graduated GitOps engines built on the same reconcile-from-Git idea. Argo CD's case: a strong web UI developers actually open, hub-and-spoke multi-cluster management, ApplicationSets and a large plugin ecosystem (including Backstage). Flux's case: lighter, fully controller- and CLI-driven, composes cleanly with other Kubernetes tooling. Teams that want a central UI and multi-tenancy controls usually pick Argo CD.

Why Crossplane and not Terraform?

Crossplane's case: it reconciles continuously (drift is fixed, not just detected), uses Kubernetes RBAC, GitOps and Kyverno for infrastructure exactly as for apps, and lets you publish small, opinionated APIs instead of exposing raw modules. Terraform/OpenTofu's case: a far larger provider and module ecosystem, a familiar plan/apply review step, and skills most engineers already have. Many platforms use both: Terraform for foundations (landing zones, networks, clusters) and Crossplane for self-service resources teams request daily.

Why Kyverno and not OPA Gatekeeper, or just built-in Kubernetes policies?

Kyverno's case: policies are Kubernetes resources with CEL, it can mutate, generate, verify images and clean up, not just validate, and it reports results as PolicyReports. Gatekeeper's case: Rego and OPA are reusable well beyond Kubernetes (APIs, Terraform plans). Built-in ValidatingAdmissionPolicy covers simple validation with no extra component; Kyverno can even generate those for you.

Isn't Backstage expensive to own?

Yes, it's a framework, not a product: plan for a few engineers who can write TypeScript, monthly upgrades and plugin maintenance. The alternatives are managed Backstage offerings and commercial portals, which trade build effort for licence cost, vendor lock-in and, for a bank, a hosting and data residency review. That's exactly the build-vs-buy checkpoint to make explicit in the roadmap.

What about secrets?

None of the four is a secrets manager. The usual pattern on Azure is Key Vault plus workload identity, with the External Secrets Operator or the Key Vault CSI driver syncing values into namespaces. Crossplane can write connection details into a Secret; Kyverno can enforce that pods only reference approved secret stores.

Can Argo CD and Crossplane fight each other?

They cooperate if you draw the line clearly: Argo CD owns the XR manifest (what the team asked for); Crossplane owns the composed cloud resources (how it's built). Add an Argo CD health check for your XR kinds so the app only shows Healthy when the database is actually ready.

What does “done” look like? How do we measure it?

Pick a few numbers before launch: time to first commit for a new joiner, lead time from idea to a running sandbox, share of services in the catalog with an owner, deployment frequency and change failure rate (DORA), and policy violations caught in Audit vs Enforce. The CNCF platform engineering maturity model is a good frame for the conversation.

## Learn more: a two-week path

### Hands-on first

1. Click through the public [Backstage demo](https://demo.backstage.io) for catalog, templates and TechDocs.
2. Run [CNOE's idpbuilder](https://cnoe.io): it spins up Backstage, Argo CD and friends locally in kind, wired together.
3. Write a policy in the [Kyverno Playground](https://playground.kyverno.io), then browse the [policy library](https://kyverno.io/policies/).
4. Follow Crossplane's [What's Crossplane](https://docs.crossplane.io/latest/whats-crossplane/) and get-started guides, then build the `AppDatabase` above against a sandbox subscription.

### Reference

- [Backstage docs](https://backstage.io/docs/overview/what-is-backstage) · [catalog descriptor format](https://backstage.io/docs/features/software-catalog/descriptor-format) · [Software Templates](https://backstage.io/docs/features/software-templates/)
- [Argo CD docs](https://argo-cd.readthedocs.io/en/stable/) · [architecture](https://argo-cd.readthedocs.io/en/stable/operator-manual/architecture/) · [ApplicationSets](https://argo-cd.readthedocs.io/en/stable/operator-manual/applicationset/)
- [Crossplane v2: what's new](https://docs.crossplane.io/latest/whats-new/) · [provider and function marketplace](https://marketplace.upbound.io)
- [Kyverno docs](https://kyverno.io/docs/) · [Kubernetes admission controllers](https://kubernetes.io/docs/reference/access-authn-authz/admission-controllers/)

### The “why” behind platforms

- [CNCF Platforms white paper](https://tag-app-delivery.cncf.io/whitepapers/platforms/) and [Platform Engineering Maturity Model](https://tag-app-delivery.cncf.io/whitepapers/platform-eng-maturity-model/)
- [Team Topologies](https://teamtopologies.com/book): the platform-team model in one book
- [internaldeveloperplatform.org](https://internaldeveloperplatform.org): vendor-neutral IDP reference

Version details reflect the projects' public releases as of December 2026: Backstage 1.5x with the New Frontend System 1.0, Argo CD 3.x, Crossplane 2.x, Kyverno 1.17+ CEL policies. Check release notes before you present specific version numbers.