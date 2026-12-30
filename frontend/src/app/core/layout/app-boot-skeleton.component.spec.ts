import { TestBed } from '@angular/core/testing';
import { SIDEBAR_COLLAPSED_STORAGE_KEY } from './app-shell.component';
import { AppBootSkeletonComponent } from './app-boot-skeleton.component';

describe('AppBootSkeletonComponent', () => {
  beforeEach(() => {
    vi.useFakeTimers();
    localStorage.clear();
  });

  afterEach(() => {
    vi.useRealTimers();
    vi.restoreAllMocks();
    localStorage.clear();
  });

  it('should render shell skeleton respecting expanded and collapsed sidebar state', () => {
    localStorage.setItem(SIDEBAR_COLLAPSED_STORAGE_KEY, 'false');
    const fixture = TestBed.createComponent(AppBootSkeletonComponent);
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const shell = host.querySelector('[data-testid="boot-shell-skeleton"]');
    const sidebar = host.querySelector('[data-testid="boot-shell-sidebar"]');
    expect(shell).toBeTruthy();
    expect(shell?.getAttribute('aria-busy')).toBe('true');
    expect(sidebar?.getAttribute('data-collapsed')).toBe('false');
    expect(sidebar?.className).toContain('lg:w-68');
    expect(host.querySelector('[data-testid="boot-login-skeleton"]')).toBeNull();
    expect(host.innerHTML).not.toContain('emerald-');

    localStorage.setItem(SIDEBAR_COLLAPSED_STORAGE_KEY, 'true');
    const collapsedFixture = TestBed.createComponent(AppBootSkeletonComponent);
    collapsedFixture.detectChanges();
    const collapsedSidebar = collapsedFixture.nativeElement.querySelector(
      '[data-testid="boot-shell-sidebar"]'
    );
    expect(collapsedSidebar?.getAttribute('data-collapsed')).toBe('true');
    expect(collapsedSidebar?.className).toContain('lg:w-20');
  });

  it('should gracefully handle localStorage errors when reading sidebar collapsed state', () => {
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new Error('storage disabled');
    });

    const fixture = TestBed.createComponent(AppBootSkeletonComponent);
    fixture.detectChanges();

    const sidebar = fixture.nativeElement.querySelector('[data-testid="boot-shell-sidebar"]');
    expect(sidebar?.getAttribute('data-collapsed')).toBe('false');
  });

  it('should render login card skeleton without sidebar when mode is login', () => {
    const fixture = TestBed.createComponent(AppBootSkeletonComponent);
    fixture.componentRef.setInput('mode', 'login');
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const loginSkeleton = host.querySelector('[data-testid="boot-login-skeleton"]');
    expect(loginSkeleton).toBeTruthy();
    expect(loginSkeleton?.getAttribute('aria-busy')).toBe('true');
    expect(host.querySelector('[data-testid="boot-shell-skeleton"]')).toBeNull();
    expect(host.querySelector('aside')).toBeNull();
  });

  it('should display slow connection notice after 2000ms and cancel timer on destroy', () => {
    const fixture = TestBed.createComponent(AppBootSkeletonComponent);
    fixture.detectChanges();

    vi.advanceTimersByTime(1999);
    fixture.detectChanges();
    expect(fixture.nativeElement.querySelector('[data-testid="boot-slow-notice"]')).toBeNull();

    vi.advanceTimersByTime(1);
    fixture.detectChanges();
    const notice = fixture.nativeElement.querySelector('[data-testid="boot-slow-notice"]');
    expect(notice).toBeTruthy();
    expect(notice?.getAttribute('role')).toBe('status');
    expect(notice?.getAttribute('aria-live')).toBe('polite');
    expect(notice?.textContent).toContain('Conectando ao servidor...');

    // Timer cancellation before threshold
    const clearSpy = vi.spyOn(globalThis, 'clearTimeout');
    const secondFixture = TestBed.createComponent(AppBootSkeletonComponent);
    secondFixture.componentRef.setInput('slowThresholdMs', 2000);
    secondFixture.detectChanges();
    vi.advanceTimersByTime(500);
    secondFixture.destroy();
    expect(clearSpy).toHaveBeenCalled();

    vi.advanceTimersByTime(3000);
    expect(secondFixture.componentInstance.showSlowConnectionNotice()).toBe(false);
  });
});
