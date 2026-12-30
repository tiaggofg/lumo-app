# 14-shopping-lists proofs

**HEAD**: 7b98d90
**Tree**: clean
**Shell**: /bin/sh
**Result**: 26 pass, 0 fail

| Check | Proof | Result |
| --- | --- | --- |
| C1 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.` | pass |
| C2 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.` | pass |
| C3 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.` | pass |
| C4 | `run backend-unit / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.domain.shopping.ShoppingLi` | pass |
| C5 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.` | pass |
| C6 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.` | pass |
| C7 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.` | pass |
| C8 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.` | pass |
| C9 | `run backend-unit / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.domain.shopping.ShoppingLi` | pass |
| C10 | `run backend-unit / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.architecture.CleanArchitec` | pass |
| C11 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.auth.AuthProt` | pass |
| C12 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.persistence.L` | pass |
| C13 | `run frontend-unit / ✓ app-shell.component.spec.ts > AppShellComponent > should render navigation links` | pass |
| C14 | `run frontend-unit / ✓ shopping-lists-page.component.spec.ts > ShoppingListsPageComponent > should switch tabs ` | pass |
| C15 | `run frontend-unit / ✓ shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should q` | pass |
| C16 | `run frontend-unit / ✓ shopping-list.utils.spec.ts > shopping-list.utils > should render flat list when unsecti` | pass |
| C17 | `run frontend-unit / ✓ shopping-lists-store.service.spec.ts > ShoppingListsStoreService > should toggle purchas` | pass |
| C18 | `run frontend-unit / ✓ shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should c` | pass |
| C19 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.` | pass |
| C20 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.` | pass |
| C21 | `run backend-it / Failures: 0, Errors: 0, Skipped: 0 -- in io.github.tiaggofg.lumo.infrastructure.web.shopping.` | pass |
| C22 | `run frontend-unit / ✓ shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should o` | pass |
| C23 | `walk - Playwright e2e/shopping-lists.spec.ts passing on desktop (1280x800) and mobile (390x844) with zero cons` | pass (Walked) |
| Build | `(cd backend && ./mvnw test-compile)` | pass |
| Build | `(cd frontend && npm run lint)` | pass |
| Build | `(cd frontend && npx ng build)` | pass |

## Output

`Run backend-it` - exit 0

```
[INFO] ------------------------------------------------------------------------
[INFO] BUILD SUCCESS
[INFO] ------------------------------------------------------------------------
[INFO] Total time:  47.233 s
[INFO] Finished at: 2026-12-30T13:50:15-03:00
[INFO] ------------------------------------------------------------------------
WARNING: A restricted method in java.lang.System has been called
WARNING: java.lang.System::load has been called by org.fusesource.jansi.internal.JansiLoader in an unnamed module (file:/home/tiago.godoy@db1.com.br/.m2/wrapper/dists/apache-maven-3.9.9/3477a4f1/lib/jansi-2.4.1.jar)
WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning for callers in this module
WARNING: Restricted methods will be blocked in a future release unless native access is enabled

WARNING: A terminally deprecated method in sun.misc.Unsafe has been called
WARNING: sun.misc.Unsafe::objectFieldOffset has been called by com.google.common.util.concurrent.AbstractFuture$UnsafeAtomicHelper (file:/home/tiago.godoy@db1.com.br/.m2/wrapper/dists/apache-maven-3.9.9/3477a4f1/lib/guava-33.2.1-jre.jar)
WARNING: Please consider reporting this to the maintainers of class com.google.common.util.concurrent.AbstractFuture$UnsafeAtomicHelper
WARNING: sun.misc.Unsafe::objectFieldOffset will be removed in a future release
```

`Run backend-unit` - exit 0

```
WARNING: A restricted method in java.lang.System has been called
WARNING: java.lang.System::load has been called by org.fusesource.jansi.internal.JansiLoader in an unnamed module (file:/home/tiago.godoy@db1.com.br/.m2/wrapper/dists/apache-maven-3.9.9/3477a4f1/lib/jansi-2.4.1.jar)
WARNING: Use --enable-native-access=ALL-UNNAMED to avoid a warning for callers in this module
WARNING: Restricted methods will be blocked in a future release unless native access is enabled

WARNING: A terminally deprecated method in sun.misc.Unsafe has been called
WARNING: sun.misc.Unsafe::objectFieldOffset has been called by com.google.common.util.concurrent.AbstractFuture$UnsafeAtomicHelper (file:/home/tiago.godoy@db1.com.br/.m2/wrapper/dists/apache-maven-3.9.9/3477a4f1/lib/guava-33.2.1-jre.jar)
WARNING: Please consider reporting this to the maintainers of class com.google.common.util.concurrent.AbstractFuture$UnsafeAtomicHelper
WARNING: sun.misc.Unsafe::objectFieldOffset will be removed in a future release
Mockito is currently self-attaching to enable the inline-mock-maker. This will no longer work in future releases of the JDK. Please add Mockito as an agent to your build as described in Mockito's documentation: https://javadoc.io/doc/org.mockito/mockito-core/latest/org.mockito/org/mockito/Mockito.html#0.3
WARNING: A Java agent has been loaded dynamically (/home/tiago.godoy@db1.com.br/.m2/repository/net/bytebuddy/byte-buddy-agent/1.17.8/byte-buddy-agent-1.17.8.jar)
WARNING: If a serviceability tool is in use, please run with -XX:+EnableDynamicAgentLoading to hide this warning
WARNING: If a serviceability tool is not in use, please run with -Djdk.instrument.traceUsage for more information
WARNING: Dynamic loading of agents will be disallowed by default in a future release
OpenJDK 64-Bit Server VM warning: Sharing is only supported for boot loader classes because bootstrap classpath has been appended
```

`Run frontend-unit` - exit 0

```
 ✓ |frontend| src/app/core/layout/app-shell.component.spec.ts > AppShellComponent > should close theme popover when toggling sidebar collapse 20ms
 ✓ |frontend| src/app/core/layout/app-shell.component.spec.ts > AppShellComponent > should fall back gracefully when localStorage throws an error 12ms
 ✓ |frontend| src/app/features/shopping/shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should quick-add sequentially on Enter and open item edit dialog with live subtotal 389ms
 ✓ |frontend| src/app/features/shopping/shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should confirm pending items on complete and render read-only mode when completed 57ms
 ✓ |frontend| src/app/features/shopping/shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should open duplicate modal with keepPrices checked and confirm clear-purchased and uncheck-all 43ms
 ✓ |frontend| src/app/features/shopping/shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should render flat list when unsectioned and grouped sections when sectioned 35ms
 ✓ |frontend| src/app/features/shopping/shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should filter displayed items by search without changing summary totals 37ms
 ✓ |frontend| src/app/features/shopping/shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should toggle collapsible purchased section and use >=44px checkbox targets 28ms
 ✓ |frontend| src/app/features/shopping/shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should display 404 not-found state with link back to shopping lists 6ms
 ✓ |frontend| src/app/features/shopping/shopping-list-detail-page.component.spec.ts > ShoppingListDetailPageComponent > should confirm empty list completion without pending-items warning count and contain no green classes 23ms

 Test Files  8 passed (8)
      Tests  58 passed (58)
   Start at  13:50:40
   Duration  2.98s (environment 44%, setup 23%, tests 13%, import 10%, transform 10%, worker 1%)
```
