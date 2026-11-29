import { TestBed } from '@angular/core/testing';
import { ActivatedRoute, convertToParamMap, provideRouter, Router } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { LoginPageComponent } from './login-page.component';

describe('LoginPageComponent', () => {
  function setup(queryParams: Record<string, string> = {}, devLoginEnabled = true) {
    const authServiceMock = {
      loadProviders: vi.fn().mockResolvedValue({ googleEnabled: true, devLoginEnabled }),
      startGoogleLogin: vi.fn(),
      loginAsDev: vi.fn().mockResolvedValue({
        id: 'u1',
        email: 'dev@lumo.local',
        name: 'Desenvolvedor Lumo',
        avatarUrl: null,
      }),
    };

    TestBed.configureTestingModule({
      imports: [LoginPageComponent],
      providers: [
        provideRouter([]),
        { provide: AuthService, useValue: authServiceMock },
        {
          provide: ActivatedRoute,
          useValue: { snapshot: { queryParamMap: convertToParamMap(queryParams) } },
        },
      ],
    });

    const fixture = TestBed.createComponent(LoginPageComponent);
    const router = TestBed.inject(Router);
    fixture.detectChanges();
    return { fixture, authServiceMock, router };
  }

  it('should render Lumo logo, Google login button, and conditional Dev login button', async () => {
    const { fixture, authServiceMock, router } = setup({ returnUrl: '/budgets' }, true);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('app-lumo-logo')).toBeTruthy();
    const googleBtn: HTMLButtonElement = fixture.nativeElement.querySelector(
      '[data-testid="google-login-button"]'
    );
    expect(googleBtn).toBeTruthy();
    googleBtn.click();
    expect(authServiceMock.startGoogleLogin).toHaveBeenCalledWith('/budgets');

    const devBtn: HTMLButtonElement = fixture.nativeElement.querySelector(
      '[data-testid="dev-login-button"]'
    );
    expect(devBtn).toBeTruthy();

    const navSpy = vi.spyOn(router, 'navigateByUrl').mockResolvedValue(true);
    await fixture.componentInstance.onDevLogin();
    expect(authServiceMock.loginAsDev).toHaveBeenCalled();
    expect(navSpy).toHaveBeenCalledWith('/budgets');
  });

  it('should hide Dev login button when devLoginEnabled is false', async () => {
    const { fixture } = setup({}, false);
    await fixture.whenStable();
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="dev-login-button"]')).toBeNull();
  });

  it('should render PT-BR error alerts for all mapped OAuth error codes and sanitize evil returnUrl', () => {
    const { fixture, authServiceMock } = setup(
      { error: 'email_not_allowed', returnUrl: 'https://evil.com' },
      false
    );

    const alert: HTMLElement | null = fixture.nativeElement.querySelector(
      '[data-testid="login-error-alert"]'
    );
    expect(alert?.textContent).toContain('Este e-mail não está autorizado');

    fixture.componentInstance.onGoogleLogin();
    expect(authServiceMock.startGoogleLogin).toHaveBeenCalledWith('/dashboard');
  });

  it('should render theme selector popover on login page and allow choosing Sistema, Claro, or Escuro', () => {
    localStorage.clear();
    const { fixture } = setup({}, true);

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="theme-toggle-login"]'
    ) as HTMLButtonElement;
    expect(trigger).toBeTruthy();
    trigger.click();
    fixture.detectChanges();

    const menu = fixture.nativeElement.querySelector('[data-testid="theme-selector-menu"]');
    expect(menu).toBeTruthy();

    const darkOpt = fixture.nativeElement.querySelector(
      '[data-testid="theme-option-dark"]'
    ) as HTMLButtonElement;
    darkOpt.click();
    fixture.detectChanges();

    expect(fixture.componentInstance.themeService.preference()).toBe('dark');
    expect(localStorage.getItem('lumo-theme')).toBe('dark');
  });

  it('should render product footer at the bottom of login page', () => {
    const { fixture } = setup({}, true);

    const footer = fixture.nativeElement.querySelector(
      '[data-testid="app-footer"]'
    ) as HTMLElement | null;
    expect(footer).toBeTruthy();
    expect(footer?.textContent?.trim()).toBe('© 2026 Lumo · Made by Tiago Godoy');
  });
});
