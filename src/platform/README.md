# Platform — Reusable Web Application Library

Shared Spring/JPA library used by Badak LNG internal web applications.
Contains: authentication (LOCAL + LDAP), users / roles / pages / menus,
catalog (`AppCat`), parameters (`AppParameter`), activity log (`AppLog`),
error log (`AppError`), scheduled jobs (`AppJob` + Quartz), mail queue
(`AppMail` + `MailJob`), Thymeleaf base layout, Bootstrap 5 + DataTables
+ Flatpickr UI assets.

> Apps depend on this jar. They do not fork it.

---

## Coordinates

```xml
<dependency>
    <groupId>com.badaklng</groupId>
    <artifactId>platform</artifactId>
    <version>1.1.0</version>
</dependency>
```

Hosted on the company Gitea Maven registry — see [docs/PLATFORM_DISTRIBUTION.md](docs/PLATFORM_DISTRIBUTION.md) for full publish/consume instructions.

```xml
<repositories>
    <repository>
        <id>gitea</id>
        <url>https://gitea.badaklng.com/api/packages/PTB_IT/maven</url>
    </repository>
</repositories>
```

---

## Project layout

```
platform/
├── pom.xml                 ← standalone (groupId / version / distributionManagement)
├── src/main/java/com/badaklng/platform/
│   ├── audit/              ← @MappedSuperclass + AuditEntityListener
│   ├── auth/               ← LOCAL + LDAP authentication
│   ├── controller/         ← system/admin controllers, GlobalExceptionHandler
│   ├── dto/                ← DataTableResponse, MenuRow, SchedulerStatusRow
│   ├── entity/system/      ← AppUser, AppRole, AppPage, AppMenu, AppLog,
│   │                          AppError, AppJob, AppMail, AppCat, AppParameter
│   ├── model/              ← form objects (BaseForm + AppXxxForm)
│   ├── repository/system/  ← Spring Data JPA repos (with Specification)
│   ├── scheduler/          ← AppSchedulerService, AppJobRunner, MailJob,
│   │                          AppNativeJobRegistration
│   ├── security/           ← PageAccessGuard, SecurityUtils
│   ├── service/system/     ← business services
│   └── util/               ← IconUtils etc.
├── src/main/resources/
│   ├── static/             ← bootstrap, datatables, fontawesome, flatpickr, app.js, app.css
│   ├── templates/          ← layout + admin/* Thymeleaf templates
│   └── application.properties
├── docs/                   ← architecture & distribution guides
└── sql/                    ← Oracle DDL + seed data
```

---

## Building locally

```bash
mvn clean install
```

This installs the jar into your local Maven repo (`~/.m2/repository/com/badaklng/platform/`)
so sibling app projects can resolve it before any Gitea publish.

For source navigation in apps' IDEs, also publish a sources jar:

```bash
mvn clean install -Dmaven.javadoc.skip=true
```

(The `maven-source-plugin` is already wired into `pom.xml` to attach a sources jar.)

---

## Releasing

1. Bump `<version>` in `pom.xml` per **SemVer** (patch / minor / major).
2. Update `CHANGELOG.md`.
3. `mvn clean deploy` — publishes to Gitea Packages.
4. `git tag v1.x.y && git push origin v1.x.y`.

Apps upgrade by bumping the dependency version in their own `pom.xml`. Never use
`*-SNAPSHOT` versions in production.

---

## Override mechanisms (for app authors)

Apps extend / replace platform behaviour without forking:

- **Beans:** declare your own `@Bean` of the same type; mark platform beans with `@ConditionalOnMissingBean`.
- **Templates:** create the same path under your app's `src/main/resources/templates/...` — your file wins via classpath ordering.
- **Static assets:** same rule for `static/css/...`, `static/js/...`.
- **Component scan:** in your `BootApplication`:
  ```java
  @SpringBootApplication(scanBasePackages = {"com.badaklng.platform", "com.badaklng.<appname>"})
  @EntityScan(basePackages = {"com.badaklng.platform.entity", "com.badaklng.<appname>.entity"})
  @EnableJpaRepositories(basePackages = {"com.badaklng.platform.repository", "com.badaklng.<appname>.repository"})
  ```

---

## Local hot-reload across two repos

When working on both `platform` and an app simultaneously, use a local
"dev aggregator" pom that lists both as sibling Maven modules. See
[docs/PLATFORM_DISTRIBUTION.md](docs/PLATFORM_DISTRIBUTION.md#local-hot-reload-across-two-repos)
for the exact setup. DevTools picks up changes in `platform/src/main/resources`
without a rebuild and reloads the running launcher.
