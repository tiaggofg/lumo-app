import { DOCUMENT } from '@angular/common';
import { Injectable, OnDestroy, inject, signal } from '@angular/core';

export type ThemePreference = 'system' | 'light' | 'dark';

const STORAGE_KEY = 'lumo-theme';
const DARK_MEDIA_QUERY = '(prefers-color-scheme: dark)';

function isValidThemePreference(value: string | null): value is ThemePreference {
  return value === 'system' || value === 'light' || value === 'dark';
}

@Injectable({ providedIn: 'root' })
export class ThemeService implements OnDestroy {
  private readonly document = inject(DOCUMENT);
  readonly preference = signal<ThemePreference>('system');
  readonly isDark = signal<boolean>(false);

  private mediaQueryList: MediaQueryList | null = null;
  private readonly handleMediaChange = (event: MediaQueryListEvent): void => {
    if (this.preference() === 'system') {
      this.applyResolvedTheme(event.matches);
    }
  };

  private readonly handleStorageChange = (event: StorageEvent): void => {
    if (event.key !== STORAGE_KEY) return;
    const next: ThemePreference = isValidThemePreference(event.newValue) ? event.newValue : 'system';
    this.preference.set(next);
    this.applyResolvedTheme(this.resolveIsDark(next));
  };

  constructor() {
    this.initMediaQueryListener();
    this.initStorageListener();
    this.restorePreference();
  }

  ngOnDestroy(): void {
    if (this.mediaQueryList) {
      if (typeof this.mediaQueryList.removeEventListener === 'function') {
        this.mediaQueryList.removeEventListener('change', this.handleMediaChange);
      } else if (typeof this.mediaQueryList.removeListener === 'function') {
        this.mediaQueryList.removeListener(this.handleMediaChange);
      }
      this.mediaQueryList = null;
    }
    if (typeof window !== 'undefined') {
      window.removeEventListener('storage', this.handleStorageChange);
    }
  }

  toggle(): void {
    this.setDark(!this.isDark());
  }

  setDark(dark: boolean): void {
    this.setPreference(dark ? 'dark' : 'light');
  }

  setPreference(mode: ThemePreference): void {
    this.preference.set(mode);
    this.applyResolvedTheme(this.resolveIsDark(mode));
    this.persistPreference(mode);
  }

  private restorePreference(): void {
    const saved = this.readStoredPreference();
    const initial: ThemePreference = isValidThemePreference(saved) ? saved : 'system';
    this.preference.set(initial);
    this.applyResolvedTheme(this.resolveIsDark(initial));
  }

  private resolveIsDark(mode: ThemePreference): boolean {
    if (mode === 'dark') return true;
    if (mode === 'light') return false;
    return this.getSystemPrefersDark();
  }

  private applyResolvedTheme(dark: boolean): void {
    this.isDark.set(dark);
    const root = this.document.documentElement;
    if (dark) {
      root.classList.add('dark');
    } else {
      root.classList.remove('dark');
    }
  }

  private getSystemPrefersDark(): boolean {
    if (this.mediaQueryList) {
      return Boolean(this.mediaQueryList.matches);
    }
    try {
      if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
        return Boolean(window.matchMedia(DARK_MEDIA_QUERY).matches);
      }
    } catch {
      // Fall back to light mode when matchMedia is unavailable or throws
    }
    return false;
  }

  private initMediaQueryListener(): void {
    try {
      if (typeof window !== 'undefined' && typeof window.matchMedia === 'function') {
        const mql = window.matchMedia(DARK_MEDIA_QUERY);
        this.mediaQueryList = mql;
        if (typeof mql.addEventListener === 'function') {
          mql.addEventListener('change', this.handleMediaChange);
        } else if (typeof mql.addListener === 'function') {
          mql.addListener(this.handleMediaChange);
        }
      }
    } catch {
      this.mediaQueryList = null;
    }
  }

  private initStorageListener(): void {
    if (typeof window !== 'undefined') {
      window.addEventListener('storage', this.handleStorageChange);
    }
  }

  private readStoredPreference(): string | null {
    try {
      return globalThis.localStorage?.getItem(STORAGE_KEY) ?? null;
    } catch {
      return null;
    }
  }

  private persistPreference(mode: ThemePreference): void {
    try {
      globalThis.localStorage?.setItem(STORAGE_KEY, mode);
    } catch {
      // Ignore storage errors in restricted contexts
    }
  }
}
