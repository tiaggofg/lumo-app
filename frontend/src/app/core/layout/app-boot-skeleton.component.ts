import { Component, DestroyRef, OnInit, inject, input, signal } from '@angular/core';
import { ZSkeletonComponent } from '../../shared/ui/skeleton/z-skeleton.component';
import { SIDEBAR_COLLAPSED_STORAGE_KEY } from './app-shell.component';

@Component({
  selector: 'app-boot-skeleton',
  standalone: true,
  imports: [ZSkeletonComponent],
  template: `
    @if (mode() === 'login') {
      <div
        data-testid="boot-login-skeleton"
        aria-busy="true"
        class="fixed inset-0 z-50 min-h-dvh w-full flex flex-col items-center justify-center p-5 sm:p-8 bg-slate-100 dark:bg-slate-950 text-slate-900 dark:text-slate-100"
      >
        <div
          class="w-full max-w-md bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 rounded-2xl shadow-xl shadow-slate-900/5 dark:shadow-black/30 p-7 sm:p-9 space-y-6"
        >
          <div class="flex flex-col items-center space-y-3">
            <z-skeleton styleClass="h-12 w-36 rounded-xl" />
            <z-skeleton styleClass="h-4 w-56" />
            <z-skeleton styleClass="h-4 w-44" />
          </div>
          <div class="space-y-3 pt-1">
            <z-skeleton styleClass="h-12 w-full rounded-xl" />
            <z-skeleton styleClass="h-11 w-full rounded-xl" />
          </div>
          @if (showSlowConnectionNotice()) {
            <div
              data-testid="boot-slow-notice"
              role="status"
              aria-live="polite"
              class="flex items-center justify-center gap-2 pt-2 text-xs font-medium text-slate-500 dark:text-slate-400"
            >
              <i class="pi pi-spin pi-spinner text-indigo-600 dark:text-indigo-400" aria-hidden="true"></i>
              <span>Conectando ao servidor...</span>
            </div>
          }
        </div>
      </div>
    } @else {
      <div
        data-testid="boot-shell-skeleton"
        aria-busy="true"
        class="fixed inset-0 z-50 min-h-screen flex flex-col lg:flex-row bg-slate-100 dark:bg-slate-950 text-slate-900 dark:text-slate-100 overflow-hidden"
      >
        <!-- Desktop Dark Sidebar Skeleton -->
        <aside
          data-testid="boot-shell-sidebar"
          [attr.data-collapsed]="sidebarCollapsed()"
          [class]="
            'hidden lg:flex lg:flex-col h-dvh shrink-0 bg-slate-900 border-r border-slate-800 ' +
            (sidebarCollapsed() ? 'lg:w-20' : 'lg:w-68')
          "
        >
          <div
            [class]="
              sidebarCollapsed()
                ? 'flex flex-col items-center gap-2 py-3 px-2 border-b border-slate-800/90'
                : 'h-18 px-5 flex items-center justify-between border-b border-slate-800/90'
            "
          >
            <z-skeleton
              tone="dark-surface"
              [styleClass]="sidebarCollapsed() ? 'h-9 w-9 rounded-xl' : 'h-8 w-32 rounded-xl'"
            />
            @if (!sidebarCollapsed()) {
              <z-skeleton tone="dark-surface" styleClass="h-8 w-8 rounded-xl" />
            }
          </div>

          <div class="flex-1 p-3 flex flex-col gap-2">
            @for (item of [1, 2, 3, 4]; track item) {
              <div
                [class]="
                  sidebarCollapsed()
                    ? 'flex justify-center py-2'
                    : 'flex items-center gap-3 px-3 py-2.5'
                "
              >
                <z-skeleton tone="dark-surface" styleClass="h-5 w-5 rounded-md shrink-0" />
                @if (!sidebarCollapsed()) {
                  <z-skeleton tone="dark-surface" styleClass="h-4 flex-1 rounded-md" />
                }
              </div>
            }
          </div>

          <div class="p-3.5 border-t border-slate-800/90 shrink-0">
            <div
              [class]="
                sidebarCollapsed()
                  ? 'flex flex-col items-center gap-2.5'
                  : 'flex items-center justify-between gap-2'
              "
            >
              <z-skeleton tone="dark-surface" shape="circle" styleClass="h-10 w-10" />
              <z-skeleton tone="dark-surface" styleClass="h-9 w-9 rounded-xl" />
            </div>
          </div>
        </aside>

        <!-- Mobile Dark Topbar Skeleton -->
        <header class="lg:hidden shrink-0 h-15 px-3.5 sm:px-4 flex items-center justify-between border-b border-slate-800 bg-slate-900">
          <div class="flex items-center gap-3">
            <z-skeleton tone="dark-surface" styleClass="h-9 w-9 rounded-lg" />
            <z-skeleton tone="dark-surface" styleClass="h-7 w-28 rounded-lg" />
          </div>
          <div class="flex items-center gap-2">
            <z-skeleton tone="dark-surface" styleClass="h-9 w-9 rounded-xl" />
            <z-skeleton tone="dark-surface" shape="circle" styleClass="h-9 w-9" />
          </div>
        </header>

        <!-- Main Content Skeleton -->
        <div class="flex-1 min-w-0 flex flex-col">
          <main class="flex-1 min-w-0 w-full p-3.5 sm:p-6 lg:px-10 lg:py-8 space-y-6">
            @if (showSlowConnectionNotice()) {
              <div
                data-testid="boot-slow-notice"
                role="status"
                aria-live="polite"
                class="inline-flex items-center gap-2 px-3.5 py-2 rounded-xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 shadow-xs text-xs sm:text-sm font-medium text-slate-600 dark:text-slate-300"
              >
                <i class="pi pi-spin pi-spinner text-indigo-600 dark:text-indigo-400" aria-hidden="true"></i>
                <span>Conectando ao servidor...</span>
              </div>
            }

            <div class="flex flex-col sm:flex-row sm:items-center sm:justify-between gap-4">
              <div class="space-y-2">
                <z-skeleton styleClass="h-3.5 w-36" />
                <z-skeleton styleClass="h-8 w-52" />
              </div>
              <div class="flex items-center gap-2.5">
                <z-skeleton styleClass="h-10 w-36 rounded-xl" />
                <z-skeleton styleClass="h-10 w-28 rounded-xl" />
              </div>
            </div>

            <div class="grid grid-cols-1 sm:grid-cols-2 xl:grid-cols-4 gap-5">
              @for (kpi of [1, 2, 3, 4]; track kpi) {
                <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-6 space-y-4 shadow-sm">
                  <div class="flex items-center justify-between">
                    <z-skeleton styleClass="h-3.5 w-24" />
                    <z-skeleton styleClass="h-8 w-8 rounded-lg" />
                  </div>
                  <z-skeleton styleClass="h-8 w-36" />
                  <div class="pt-2 border-t border-slate-100 dark:border-slate-800 flex items-center justify-between">
                    <z-skeleton styleClass="h-3.5 w-16" />
                    <z-skeleton styleClass="h-3.5 w-20" />
                  </div>
                </div>
              }
            </div>

            <div class="grid grid-cols-1 xl:grid-cols-2 gap-6">
              @for (panel of [1, 2]; track panel) {
                <div class="rounded-2xl bg-white dark:bg-slate-900 border border-slate-200/90 dark:border-slate-800 p-6 space-y-4 shadow-sm">
                  <div class="flex items-center justify-between gap-3">
                    <div class="space-y-2">
                      <z-skeleton styleClass="h-5 w-40" />
                      <z-skeleton styleClass="h-3.5 w-56" />
                    </div>
                    <z-skeleton shape="pill" styleClass="h-6 w-20" />
                  </div>
                  <z-skeleton styleClass="h-56 w-full rounded-xl" />
                </div>
              }
            </div>
          </main>
        </div>
      </div>
    }
  `,
})
export class AppBootSkeletonComponent implements OnInit {
  private readonly destroyRef = inject(DestroyRef);

  readonly mode = input<'shell' | 'login'>('shell');
  readonly slowThresholdMs = input<number>(2000);

  readonly showSlowConnectionNotice = signal(false);
  readonly sidebarCollapsed = signal(this.readInitialCollapsedState());

  ngOnInit(): void {
    const timer = setTimeout(() => {
      this.showSlowConnectionNotice.set(true);
    }, this.slowThresholdMs());

    this.destroyRef.onDestroy(() => {
      clearTimeout(timer);
    });
  }

  private readInitialCollapsedState(): boolean {
    try {
      return localStorage.getItem(SIDEBAR_COLLAPSED_STORAGE_KEY) === 'true';
    } catch {
      return false;
    }
  }
}
