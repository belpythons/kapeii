# Platform Distribution Guide

How to share the `platform` module across multiple application repositories without copy-pasting source.

## Context

This skeleton has three Maven modules:

- `platform/` — reusable platform layer (auth, menus, roles, scheduler, mail queue, error log, parameters, catalog). No business logic.
- `boot/` — Spring Boot launcher (jar) with the H2 dev profile.
- `war/` — pure-Spring deployment artifact.

When building real applications, the chosen approach is **one git repository per application**, each consuming `platform` as a dependency. This document describes how to publish `platform` once and consume it from many app repos, plus how to keep it overridable without forking.

## Why publish, not duplicate

Duplicating the `platform` source into every app repo works for week one. By month three you have N divergent copies, and a single bug fix in the platform means N pull requests, N reviews, N deployments — and the copies will silently drift. Publishing `platform` as a versioned Maven artifact makes the boundary physical: each app pins a version, upgrades on its own schedule, and never edits platform source from inside the app repo.

A second hidden benefit: when `platform` is a real artifact, no one is tempted to drop app-specific code into it. The directory boundary becomes a contract.

## Recommended structure

```
badaklng/
├── platform/          ← own repo, publishes a Maven artifact
├── hr-app/                   ← own repo, depends on platform
├── procurement-app/          ← own repo, depends on platform
└── …
```

Each app repo contains roughly:
- `boot/` (or just a flat `pom.xml` + `src/`) — launcher
- domain code under `com.badaklng.<appname>.*`
- its own DDL / seed scripts for its tables
- its own templates under `templates/<appname>/`
- a single `<dependency>` on `platform`

## Override mechanisms (no forking required)

Apps can re-skin and replace platform behaviour without touching `platform`:

- **Beans.** Mark replaceable beans in `platform` with `@ConditionalOnMissingBean`. An app declares its own `@Bean` of the same type to override. Example: a custom `MailJob` that uses your real corporate SMTP integration instead of the default `JavaMailSenderImpl` parser.
- **Thymeleaf templates.** A file at `myapp/src/main/resources/templates/layout/base.html` shadows the same path inside `platform.jar` (classpath ordering puts the app's resources first). Apps re-skin the layout with no platform change.
- **Static assets.** Same rule for `static/css/app.css`, `static/js/app.js`, etc.
- **Component scan.** Apps register their own `@Controller`, `@Service`, etc. under their own package; `platform`'s scan covers `com.badaklng.platform.*` and the app's `BootApplication` covers its own subtree (use `@SpringBootApplication(scanBasePackages = {"com.badaklng.platform", "com.badaklng.<appname>"})` plus matching `@EntityScan` and `@EnableJpaRepositories`).

---

# Choosing a Maven registry

The `pom.xml` shape and `mvn deploy` workflow are identical regardless of which registry hosts the artifacts. Only the URL, the credentials, and the operational footprint differ.

## Decision matrix

| You want… | Gitea Packages | Nexus OSS | GitHub Packages | JitPack | Maven Central |
|---|---|---|---|---|---|
| Publish internal jars | ✅ | ✅ | ✅ | ✅ (public) | ✅ (public) |
| Single auth with git server | ✅ | ⚠️ LDAP wiring | ✅ | n/a | n/a |
| Proxy/cache for Maven Central | ❌ | ✅ | ❌ | ❌ | ❌ |
| Multi-format (npm/docker/etc) | partial | ✅ | ✅ | ❌ | ❌ |
| Cleanup / retention policies | minimal | ✅ | minimal | n/a | n/a |
| Zero new servers to operate | ✅ | ❌ | ✅ | ✅ | ✅ |
| Standalone, vendor-neutral | ❌ | ✅ | ❌ | ❌ | ✅ |
| Works for private artifacts | ✅ | ✅ | ✅ | paid | ❌ |

## Recommendation for this project

**Phase 1 — now: use Gitea's built-in Maven registry.** The company already runs Gitea, so:

- **Zero new infrastructure** — no second service to deploy, monitor, back up, or upgrade.
- **Same auth as code repos** — developers reuse their existing Gitea username + token. No second account to provision per developer or per CI runner.
- **Same backup boundary** — backing up Gitea's data directory captures artifacts automatically.
- **Same network reachability** — whatever firewall rules let dev/CI machines hit Gitea also let them publish/consume artifacts.

For the use case described — publish `platform` once, consume from N internal app repos — Gitea is sufficient.

**Phase 2 — later: stand up Nexus when you hit one of these triggers:**

- CI builds are slow because of Maven Central downloads, or Maven Central outages have bitten you.
- You're about to publish a second artifact format (npm, Docker images).
- You need formal release/staging promotion or compliance-grade audit logs.
- Disk usage of old snapshots is becoming a problem.

The strongest reason to run Nexus is the **proxy/cache for Maven Central**, often more valuable than the publishing feature itself. When you migrate, the apps' `pom.xml` change is a one-line URL swap; both registries can run in parallel during the transition.

---

# Primary walkthrough — Gitea Maven publishing

## Prerequisite — extract `platform` to its own Gitea repo

Create a new Gitea repo (e.g. `PTB_IT/platform`), copy the `platform/` directory contents to its root, and **remove the `<parent>` reference** from its `pom.xml` (it's standalone now, not a Maven module).

The remaining steps assume you're inside that new `platform` repo.

## Step 1 — Verify Gitea version

Browse to `https://<your-gitea>/api/v1/version` (or `curl` it). You need **Gitea 1.17 or newer** for stable Maven support; **1.20+ recommended**. Upgrade first if older.

## Step 2 — Make `pom.xml` self-contained

The current `platform/pom.xml` inherits `groupId` and `version` from the parent. Standalone, it must declare them itself, and import the Spring Boot BOM directly so dependency versions remain managed.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>

    <groupId>com.badaklng</groupId>
    <artifactId>platform</artifactId>
    <version>1.1.0</version>
    <packaging>jar</packaging>
    <name>Badak LNG Skeleton :: Common</name>
    <description>Reusable platform layer (auth, menus, scheduler, mail queue, error log)</description>

    <properties>
        <maven.compiler.source>1.8</maven.compiler.source>
        <maven.compiler.target>1.8</maven.compiler.target>
        <project.build.sourceEncoding>UTF-8</project.build.sourceEncoding>
        <spring-boot.version>2.7.18</spring-boot.version>
    </properties>

    <dependencyManagement>
        <dependencies>
            <dependency>
                <groupId>org.springframework.boot</groupId>
                <artifactId>spring-boot-dependencies</artifactId>
                <version>${spring-boot.version}</version>
                <type>pom</type>
                <scope>import</scope>
            </dependency>
        </dependencies>
    </dependencyManagement>

    <dependencies>
        <!-- ...all the existing platform dependencies... -->
    </dependencies>

    <distributionManagement>
        <repository>
            <id>gitea</id>
            <name>Gitea Maven Registry</name>
            <url>https://gitea.badaklng.com/api/packages/PTB_IT/maven</url>
        </repository>
    </distributionManagement>
</project>
```

The URL pattern is:
```
https://<gitea-host>/api/packages/<owner>/maven
```
where `<owner>` is either a Gitea **user** or **organization** that owns the package namespace. Pick an org (e.g. `badaklng`) so it's not bound to one person's account.

The `<id>gitea</id>` is the lookup key for credentials in `settings.xml` (Step 4).

## Step 3 — Create a Gitea access token

1. Log into Gitea → **Settings** → **Applications** → **Generate New Token**.
2. Name it (e.g. `maven-publish`).
3. Tick scope **`write:package`** (this also implies `read:package`).
4. Copy the token. You won't see it again.

For CI later, repeat as a separate token (or use an org-level token).

## Step 4 — Configure Maven authentication

Edit (or create) `~/.m2/settings.xml`. On Windows: `C:\Users\<you>\.m2\settings.xml`.

```xml
<?xml version="1.0" encoding="UTF-8"?>
<settings xmlns="http://maven.apache.org/SETTINGS/1.0.0">
    <servers>
        <server>
            <id>gitea</id>                 <!-- must match distributionManagement -->
            <username>your-gitea-username</username>
            <password>your-gitea-token</password>
        </server>
    </servers>
</settings>
```

Lock the file down (Windows):
```powershell
icacls "C:\Users\<you>\.m2\settings.xml" /inheritance:r /grant:r "%USERNAME%:R"
```

Never commit it to git.

## Step 5 — Publish the first version

From the `platform` repo root:

```powershell
mvn clean deploy
```

To also publish sources and Javadoc (recommended — apps' IDEs can navigate into platform code), add:

```xml
<build>
    <plugins>
        <plugin>
            <groupId>org.apache.maven.plugins</groupId>
            <artifactId>maven-source-plugin</artifactId>
            <executions>
                <execution>
                    <id>attach-sources</id>
                    <goals><goal>jar</goal></goals>
                </execution>
            </executions>
        </plugin>
    </plugins>
</build>
```

Tag the release in git so it's recoverable:

```powershell
git tag v1.0.0
git push origin v1.0.0
```

## Step 6 — Verify

In Gitea, navigate to your org page → **Packages** tab. You should see `com.badaklng:platform:1.1.0` listed with a `<dependency>` snippet to copy.

## Step 7 — Consume from an app project

In each app's `pom.xml`:

```xml
<repositories>
    <repository>
        <id>gitea</id>
        <url>https://gitea.badaklng.com/api/packages/PTB_IT/maven</url>
    </repository>
</repositories>

<dependencies>
    <dependency>
        <groupId>com.badaklng</groupId>
        <artifactId>platform</artifactId>
        <version>1.1.0</version>
    </dependency>
</dependencies>
```

Each developer / CI runner that needs to consume this artifact also needs a Gitea token in `~/.m2/settings.xml` (with at least `read:package` scope) so Maven can authenticate when downloading.

## Step 8 — Iterate (release flow)

For every change to `platform`:

1. Bump `<version>` in `pom.xml` per **SemVer**:
   - patch (`1.0.x`) — bug fixes only
   - minor (`1.x.0`) — new features, backwards-compatible
   - major (`x.0.0`) — breaking changes (renamed beans, removed APIs, schema changes that need migration)
2. `mvn clean deploy`
3. `git tag v1.0.1 && git push origin v1.0.1`
4. Update `CHANGELOG.md` in the platform repo
5. Apps upgrade by changing one number in their `pom.xml` when ready

**Avoid `*-SNAPSHOT` versions in production.** Apps depending on a SNAPSHOT silently get whatever was last pushed, defeating the point of pinning.

Keep one or two minor versions back-compatible so apps can upgrade in a window, not on the day of release.

## Step 9 — Automate via Gitea Actions (optional)

If you've enabled Gitea Actions, the same tag-push-publish workflow works:

```yaml
name: Publish to Gitea Packages
on:
  push:
    tags: ['v*']
jobs:
  publish:
    runs-on: ubuntu-latest
    steps:
      - uses: actions/checkout@v4
      - uses: actions/setup-java@v4
        with:
          java-version: '8'
          distribution: 'temurin'
      - name: Configure Maven settings
        run: |
          mkdir -p ~/.m2
          cat > ~/.m2/settings.xml <<EOF
          <settings>
            <servers>
              <server>
                <id>gitea</id>
                <username>${{ gitea.actor }}</username>
                <password>${{ secrets.PACKAGE_PUBLISH_TOKEN }}</password>
              </server>
            </servers>
          </settings>
          EOF
      - run: mvn -B clean deploy
```

Create `PACKAGE_PUBLISH_TOKEN` as a repo or org secret — a Gitea token with `write:package` scope.

---

# Alternative — Nexus Repository OSS

Nexus OSS install is one Docker container or one tarball. Plan for ~4 GB RAM and 50 GB+ disk for artifact storage; set up daily backups of the `nexus-data` directory.

## Minimum viable Nexus setup

1. **Run Nexus.** Quickest:
   ```
   docker run -d -p 8081:8081 --name nexus \
       -v nexus-data:/nexus-data \
       sonatype/nexus3
   ```
   Default admin password is in `/nexus-data/admin.password` inside the container; copy it out, log in at `http://<host>:8081`, change the password.

2. **Configure two repositories** under **Server administration → Repository**:
   - `maven-releases` — hosted, release-only (your own jars).
   - `maven-central` — proxy of `https://repo.maven.apache.org/maven2/` (cache).

3. **Group them** into `maven-public` (a group repository combining the two). Apps reference only this group URL — they get your jars *and* a cached Central in one address.

4. **Create a deployment role and user** with `nx-repository-view-maven2-maven-releases-add` and `-edit` privileges. This is the account Maven uses to publish.

5. **`pom.xml`** — only the `<distributionManagement>` URL changes vs the Gitea walkthrough:
   ```xml
   <distributionManagement>
       <repository>
           <id>nexus</id>
           <name>Nexus Releases</name>
           <url>https://nexus.badaklng.com/repository/maven-releases/</url>
       </repository>
   </distributionManagement>
   ```

6. **`~/.m2/settings.xml`** — same shape as before, with the deployment user's credentials and `<id>nexus</id>`.

7. **Apps consume via the group URL:**
   ```xml
   <repositories>
       <repository>
           <id>nexus-public</id>
           <url>https://nexus.badaklng.com/repository/maven-public/</url>
       </repository>
   </repositories>
   ```
   Now apps don't need a separate `<repository>` for Maven Central — the group serves both.

8. **Optional but recommended:** wire Nexus auth to your existing LDAP / Active Directory under **Security → Realms** so users don't need a second account. If using Gitea's built-in OAuth, Nexus 3 has an OAuth realm available via plugin.

---

# Alternative — GitHub Packages

Same workflow as Gitea — only the registry URL and auth details differ. Useful if you already mirror or migrate code to GitHub for any reason, or for open-source projects.

```xml
<distributionManagement>
    <repository>
        <id>github</id>
        <url>https://maven.pkg.github.com/PTB_IT/platform</url>
    </repository>
</distributionManagement>
```

Auth uses a GitHub PAT with `write:packages` scope, in `~/.m2/settings.xml`. CI uses the auto-injected `GITHUB_TOKEN`. Otherwise identical.

---

# Schema migrations across apps

Don't put platform DDL inside each app — ship them as classpath resources from `platform`:

```
platform/src/main/resources/db/migrations/
├── V1_0_0__init_app_user_role_page.sql
├── V1_1_0__add_app_log.sql
├── V1_2_0__add_app_error.sql
├── V1_3_0__add_app_job.sql
└── V1_4_0__add_app_mail.sql
```

Apps run them with **Flyway** (or Liquibase) — Spring Boot's autoconfig discovers them on the classpath automatically. The current skeleton uses `data-init.sql` for H2 dev seeding; for production, switch to Flyway in `platform` so versioned upgrades are mechanical and idempotent.

---

# Other alternatives

**JitPack.** Zero setup. Push the repo to GitHub with a tag (`v1.0.0`); apps add `<repository><url>https://jitpack.io</url></repository>` and depend on `<groupId>com.github.badaklng</groupId><artifactId>platform</artifactId><version>v1.0.0</version></dependency>`. Free tier is public-only; private requires a paid plan. Doesn't work with Gitea.

**Maven Central.** The public registry. Heavyweight (Sonatype account, GPG signing of every artifact, namespace verification). Only worth it if `platform` is open-source and you want it discoverable globally.

**Git submodule.** Each app repo includes the platform repo as a submodule pinned to a commit. Functional but painful — every clone/checkout/branch operation has submodule footguns; CI configs need extra setup; IDE support is uneven. Stopgap only, until you stand up a Maven repository.

---

# Summary checklist (Gitea path)

- [ ] Verify Gitea ≥ 1.17 (1.20+ recommended)
- [ ] Create org-level Gitea repo `PTB_IT/platform`
- [ ] Extract `platform/` into that repo
- [ ] Make `pom.xml` self-contained (groupId, version, BOM import, `distributionManagement` → Gitea URL)
- [ ] Create Gitea token with `write:package`
- [ ] Add credentials to `~/.m2/settings.xml`
- [ ] `mvn clean deploy` to publish `1.0.0`
- [ ] Tag `v1.0.0` in git
- [ ] (Optional) Add `attach-sources` plugin so apps get source jars
- [ ] (Optional) Add Gitea Actions workflow so tag-push auto-publishes
- [ ] Each app `pom.xml` adds the Gitea Packages repo + a pinned `<dependency>` on `platform`
- [ ] Adopt SemVer + maintain `CHANGELOG.md`
- [ ] Move DDL to `db/migrations/` and use Flyway in production

# Local hot-reload across two repos

When working on `platform` and an app simultaneously, you want template / CSS / class
changes inside `platform` to show up in the running launcher without `mvn install` and
without a server restart. The trick is to make Maven see both repos as **sibling
modules of one local reactor** so `platform` resolves to a `target/classes/` directory
(which DevTools watches) instead of a downloaded jar (which it doesn't).

## Layout

Clone both repos side-by-side, plus an aggregator dir that's not part of either repo:

```
Workspaces/Java/
├── platform/              ← cloned from gitea.badaklng.com/PTB_IT/platform
├── skeleton/              ← (or myapp/) — your launcher project
└── dev-aggregator/
    └── pom.xml            ← lists ../platform and ../skeleton as <module>s
```

`dev-aggregator/pom.xml`:

```xml
<project xmlns="http://maven.apache.org/POM/4.0.0">
    <modelVersion>4.0.0</modelVersion>
    <groupId>com.badaklng.dev</groupId>
    <artifactId>dev-aggregator</artifactId>
    <version>0.0.1-SNAPSHOT</version>
    <packaging>pom</packaging>
    <modules>
        <module>../platform</module>
        <module>../skeleton</module>
    </modules>
</project>
```

## Workflow

```bash
cd dev-aggregator
mvn install -Pdev-h2 -am                            # one-time / after dependency changes
mvn spring-boot:run -pl ../skeleton/boot -Pdev-h2   # run launcher
```

Edit a `.java` file under `platform/src/main/java/...` — the IDE recompiles to
`platform/target/classes/`, DevTools picks it up, the launcher restarts.
Edit a `.html` / `.css` / `.js` under `platform/src/main/resources/` — DevTools
LiveReloads the browser without restarting (driven by `additional-paths` in the
launcher's `application-dev.properties`).

For DevTools to find the platform's resources, point `additional-paths` at the
sibling directory:

```properties
# in skeleton/boot/src/main/resources/application-dev.properties
spring.devtools.restart.additional-paths=../../platform/src/main/resources
```

## What DOESN'T need to change

- `skeleton/boot/pom.xml` still declares `<dependency><groupId>com.badaklng</groupId><artifactId>platform</artifactId>...</dependency>` — Maven resolves it from the sibling reactor module instead of `~/.m2`.
- Production / CI builds are unaffected. They never see `dev-aggregator`; Maven downloads `platform` from Gitea Packages as usual.

## IDE-specific notes

- **IntelliJ:** open `dev-aggregator/pom.xml` as the project root. IDEA picks up both as modules of one project, cross-repo navigation works, refactors detect cross-repo usages.
- **Eclipse:** "Resolve workspace artifacts" must be enabled (default in m2e) so the workspace project shadows the installed jar.
- **VS Code (Java extension):** add both repos to the same workspace; Maven resolves siblings automatically.

## Tag the dev-aggregator dir as not-for-git

Don't commit `dev-aggregator/` to either `platform` or `skeleton` — it's a local-only
helper. Easiest is to put it in a sibling directory (as shown above) so neither repo
sees it.

---

# Migration to Nexus (when needed)

- [ ] Stand up Nexus OSS (Docker, 4 GB RAM, 50 GB disk)
- [ ] Configure `maven-releases` + `maven-central` proxy + `maven-public` group
- [ ] Wire Nexus auth to LDAP/AD (single sign-on with Gitea)
- [ ] Re-publish current `platform` versions to Nexus (or run both in parallel)
- [ ] Update each app's `pom.xml` with the new repository URL
- [ ] Decommission Gitea Maven registry once all apps have switched
