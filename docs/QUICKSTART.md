# AgentTrace Quickstart (CLI & GitHub Action)

Run AgentTrace Tier-1 AST integrity rules **with no server, no database, and no LLM API key**.

---

## 1. GitHub Action (5-Line Workflow)

Copy this into `.github/workflows/agenttrace.yml` in your repository:

```yaml
on: [pull_request]
permissions: { contents: read, pull-requests: write, security-events: write }
jobs:
  agenttrace:
    runs-on: ubuntu-latest
    steps: [ { uses: actions/checkout@v4, with: { fetch-depth: 0 } }, { uses: Tejaswaingade/AgentTrace@main } ]
```

That runs the AgentTrace composite action (`action.yml`) on every pull request, posts or updates a single PR comment (`<!-- agenttrace-pr-audit -->`) using the built-in `GITHUB_TOKEN`, generates `agenttrace.sarif` (SARIF 2.1.0), and fails the check if any finding meets `--fail-on warning`.

### Optional: Upload SARIF to GitHub Code Scanning

```yaml
      - uses: github/codeql-action/upload-sarif@v3
        if: always()
        with:
          sarif_file: agenttrace.sarif
```

---

## 2. Local CLI Mode (Clean Clone to Result in < 2 Minutes)

Prerequisites: **Java 21**, **Maven 3.9+**, and **Git** (no database, no Docker, and no API key required).

```bash
# 1. Build the standalone CLI JAR
mvn -pl cli -am package -DskipTests

# 2. Run Tier-1 AST rules against any local git diff range
./cli/bin/agenttrace check main..HEAD
```

### Supported Flags & Output Formats

```bash
# Human-readable terminal output (default), exit 1 on warning or critical
java -jar cli/target/agenttrace-cli.jar check main..HEAD

# Structured JSON
java -jar cli/target/agenttrace-cli.jar check main..HEAD --format json

# SARIF 2.1.0 written to file
java -jar cli/target/agenttrace-cli.jar check main..HEAD --format sarif --out agenttrace.sarif

# Markdown summary suitable for PR comments
java -jar cli/target/agenttrace-cli.jar check main..HEAD --format markdown

# Check a different repository directory & fail only on CRITICAL findings
java -jar cli/target/agenttrace-cli.jar check main..feature --repo /path/to/repo --fail-on critical
```

### Tier-1 Rules Evaluated
| Rule ID | Severity | Description |
| :--- | :--- | :--- |
| `AT001` | `CRITICAL` / `WARNING` | Removed `@PreAuthorize`, `@Secured`, `@RolesAllowed`, `@Transactional`, `@Valid`, or `@NotNull` |
| `AT002` | `WARNING` | Removed `Objects.requireNonNull` / `if (x == null)` guard or added empty `catch {}` block (suppressed when migrated to Bean Validation annotations) |
| `AT003` | `CRITICAL` | New controller endpoint added without authorization where sibling endpoints have `@PreAuthorize` / `@Secured` / `@RolesAllowed` |
| `AT004` | `CRITICAL` | `SecurityConfig` disables CSRF or opens all endpoints via `anyRequest().permitAll()` |
| `AT005` | `CRITICAL` / `WARNING` | Sensitive configuration changes in `application.yml` (e.g. Hikari pool size or `security.auth.enabled: false`) |
