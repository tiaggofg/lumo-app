import { provideHttpClient } from '@angular/common/http';
import { provideHttpClientTesting } from '@angular/common/http/testing';
import { TestBed } from '@angular/core/testing';
import { provideRouter } from '@angular/router';
import { App } from './app';
import { AuthService } from './core/auth/auth.service';

describe('App', () => {
  afterEach(() => {
    window.history.pushState({}, '', '/');
  });

  function setup(pathname: string) {
    window.history.pushState({}, '', pathname);
    TestBed.configureTestingModule({
      imports: [App],
      providers: [provideRouter([]), provideHttpClient(), provideHttpClientTesting()],
    });
    const fixture = TestBed.createComponent(App);
    const authService = TestBed.inject(AuthService);
    return { fixture, authService };
  }

  it('should render shell boot skeleton while auth status is loading on private routes and remove it when authenticated', () => {
    const { fixture, authService } = setup('/dashboard');
    authService.status.set('loading');
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="boot-shell-skeleton"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="boot-login-skeleton"]')).toBeNull();

    authService.status.set('authenticated');
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="boot-shell-skeleton"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="boot-login-skeleton"]')).toBeNull();
  });

  it('should render login boot skeleton while auth status is loading on /login and remove it when unauthenticated', () => {
    const { fixture, authService } = setup('/login');
    authService.status.set('loading');
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="boot-login-skeleton"]')).toBeTruthy();
    expect(fixture.nativeElement.querySelector('[data-testid="boot-shell-skeleton"]')).toBeNull();

    authService.status.set('unauthenticated');
    fixture.detectChanges();

    expect(fixture.nativeElement.querySelector('[data-testid="boot-login-skeleton"]')).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="boot-shell-skeleton"]')).toBeNull();
  });
});
