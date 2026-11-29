import { TestBed } from '@angular/core/testing';
import { ThemeService } from '../services/theme.service';
import { ThemeSelectorComponent } from './theme-selector.component';

describe('ThemeSelectorComponent', () => {
  beforeEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove('dark');
  });

  it('should render trigger button with accessible menu attributes and active theme icon', () => {
    const fixture = TestBed.createComponent(ThemeSelectorComponent);
    fixture.componentRef.setInput('buttonTestId', 'theme-toggle-desktop');
    fixture.detectChanges();

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="theme-toggle-desktop"]'
    ) as HTMLButtonElement;
    expect(trigger).toBeTruthy();
    expect(trigger.getAttribute('aria-haspopup')).toBe('menu');
    expect(trigger.getAttribute('aria-expanded')).toBe('false');
    expect(trigger.querySelector('.pi-desktop')).toBeTruthy();
  });

  it('should open theme selector popover with Sistema, Claro and Escuro options and persist selection', () => {
    const fixture = TestBed.createComponent(ThemeSelectorComponent);
    const themeService = TestBed.inject(ThemeService);
    fixture.componentRef.setInput('buttonTestId', 'theme-toggle-desktop');
    fixture.detectChanges();

    const trigger = fixture.nativeElement.querySelector(
      '[data-testid="theme-toggle-desktop"]'
    ) as HTMLButtonElement;
    trigger.click();
    fixture.detectChanges();

    const menu = fixture.nativeElement.querySelector('[data-testid="theme-selector-menu"]');
    expect(menu).toBeTruthy();
    expect(trigger.getAttribute('aria-expanded')).toBe('true');

    const systemOption = fixture.nativeElement.querySelector(
      '[data-testid="theme-option-system"]'
    ) as HTMLButtonElement;
    const lightOption = fixture.nativeElement.querySelector(
      '[data-testid="theme-option-light"]'
    ) as HTMLButtonElement;
    const darkOption = fixture.nativeElement.querySelector(
      '[data-testid="theme-option-dark"]'
    ) as HTMLButtonElement;

    expect(systemOption.textContent).toContain('Sistema');
    expect(lightOption.textContent).toContain('Claro');
    expect(darkOption.textContent).toContain('Escuro');
    expect(systemOption.getAttribute('aria-checked')).toBe('true');
    expect(fixture.nativeElement.querySelector('[data-testid="theme-option-check-system"]')).toBeTruthy();

    // Select dark mode
    darkOption.click();
    fixture.detectChanges();

    expect(themeService.preference()).toBe('dark');
    expect(localStorage.getItem('lumo-theme')).toBe('dark');
    expect(fixture.nativeElement.querySelector('[data-testid="theme-selector-menu"]')).toBeNull();
    expect(trigger.querySelector('.pi-moon')).toBeTruthy();
  });

  it('should emit opened event when opening the popover and support programmatic closeMenu', () => {
    const fixture = TestBed.createComponent(ThemeSelectorComponent);
    const openedSpy = vi.fn();
    fixture.componentInstance.opened.subscribe(openedSpy);
    fixture.detectChanges();

    fixture.componentInstance.toggleMenu();
    fixture.detectChanges();
    expect(openedSpy).toHaveBeenCalledTimes(1);
    expect(fixture.componentInstance.menuOpen()).toBe(true);

    fixture.componentInstance.closeMenu();
    fixture.detectChanges();
    expect(fixture.componentInstance.menuOpen()).toBe(false);
  });

  it('should close popover when pressing Escape without changing active preference', () => {
    const fixture = TestBed.createComponent(ThemeSelectorComponent);
    const themeService = TestBed.inject(ThemeService);
    themeService.setPreference('light');
    fixture.detectChanges();

    fixture.componentInstance.toggleMenu();
    fixture.detectChanges();
    expect(fixture.componentInstance.menuOpen()).toBe(true);

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();

    expect(fixture.componentInstance.menuOpen()).toBe(false);
    expect(themeService.preference()).toBe('light');
  });

  it('should close popover when clicking outside without changing active preference', () => {
    const fixture = TestBed.createComponent(ThemeSelectorComponent);
    const themeService = TestBed.inject(ThemeService);
    themeService.setPreference('dark');
    fixture.detectChanges();

    fixture.componentInstance.toggleMenu();
    fixture.detectChanges();
    expect(fixture.componentInstance.menuOpen()).toBe(true);

    document.body.dispatchEvent(new MouseEvent('click', { bubbles: true }));
    fixture.detectChanges();

    expect(fixture.componentInstance.menuOpen()).toBe(false);
    expect(themeService.preference()).toBe('dark');
  });

  it('should apply right and below-right positioning classes when configured', () => {
    const fixture = TestBed.createComponent(ThemeSelectorComponent);
    fixture.componentRef.setInput('position', 'right');
    fixture.componentRef.setInput('tone', 'adaptive');
    fixture.detectChanges();

    fixture.componentInstance.toggleMenu();
    fixture.detectChanges();

    const menu = fixture.nativeElement.querySelector(
      '[data-testid="theme-selector-menu"]'
    ) as HTMLElement;
    expect(menu.className).toContain('left-full');

    fixture.componentRef.setInput('position', 'below-right');
    fixture.detectChanges();
    expect(menu.className).toContain('top-full');
    expect(menu.className).toContain('right-0');
  });
});
