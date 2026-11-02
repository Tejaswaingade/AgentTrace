# Project Rules & Architecture Standards: AgentTrace

## 1. Project Overview & Mission
AgentTrace is an enterprise-grade AI Pull-Request Blast Radius & Integrity Auditor. It acts as an automated security and structural gate for GitHub pull requests by:
- Ingesting GitHub PR webhooks via HMAC-SHA256 signature verification.
- Analyzing Java source deltas using JavaParser AST to compute structural modifications, stripped security annotations (`@Transactional`, `@PreAuthorize`, `@Secured`), and dropped null-checks.
- Validating stated PR intent against actual code modifications using semantic AI auditing to catch unrequested scope creep, phantom dependencies, and architectural violations.
- Posting high-signal markdown audit summaries back to GitHub pull requests and presenting telemetry via a modern React + Vite dashboard.

---

## 2. GSD (Get Shit Done) Context-Engineering Protocols
- **Spec-Driven Velocity**: All code implementations follow strict, testable functional specifications.
- **Zero Context-Rot**: Architectural decisions are documented in `.gsd/` specifications and maintained across all phases.
- **Deterministic Verification**: Every backend feature requires 100% test pass rate with JUnit 5 / Mockito; frontend features require strict TypeScript type-checking (`tsc -b && vite build`).

---

## 3. Technology Stack & Directory Layout
- **Root Directory**:
  - `backend/`: Java 21, Spring Boot 3.3.5, Spring Data JPA, H2 Database (local/demo) & PostgreSQL (production), JavaParser 3.26.2, Lombok.
  - `frontend/`: React 18, Vite 5, Tailwind CSS, Lucide Icons, Monaco Editor, XYFlow (React Flow), Canvas Confetti.
  - `.gsd/`: GSD Mission Control configuration, state tracking, and sprint milestones.
  - `.vscode/`: IDE settings and recommended extensions.

---

## 4. Design & Frontend UI Guidelines
- **Palette**: Lightweight, fresh Nordic pearl surfaces (`#FAFBFD`, `#FFFFFF`), clean slate typography, with Mint/Emerald (`#10B981`) for passing gates, Warm Amber (`#F59E0B`) for scope warnings, Coral/Rose (`#F43F5E`) for critical risks, and Arctic Cyan (`#06B6D4`) for telemetry.
- **Micro-Interactions**: 3D isometric perspective cards (`perspective: 1000px`, dynamic cursor glare), real-time animated gauges, interactive blast-radius node graph, and confetti celebrations.
- **Theme Support**: Seamless dual theme (Luminous Light & Obsidian Dark) with instant transition and persistence.

