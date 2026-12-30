import { DOCUMENT } from '@angular/common';
import { Component, computed, inject } from '@angular/core';
import { RouterOutlet } from '@angular/router';
import { AuthService } from './core/auth/auth.service';
import { AppBootSkeletonComponent } from './core/layout/app-boot-skeleton.component';
import { ZConfirmDialogComponent, ZToastViewportComponent } from './shared/ui';

@Component({
  selector: 'app-root',
  standalone: true,
  imports: [RouterOutlet, ZToastViewportComponent, ZConfirmDialogComponent, AppBootSkeletonComponent],
  template: `
    <z-toast-viewport />
    <z-confirm-dialog />
    @if (authService.status() === 'loading') {
      <app-boot-skeleton [mode]="isLoginBoot() ? 'login' : 'shell'" />
    }
    <router-outlet />
  `,
})
export class App {
  readonly authService = inject(AuthService);
  private readonly document = inject(DOCUMENT);

  readonly isLoginBoot = computed(() => {
    const pathname = this.document.location?.pathname ?? '';
    return pathname === '/login' || pathname.startsWith('/login/');
  });
}
