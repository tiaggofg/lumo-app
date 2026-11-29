import { TestBed } from '@angular/core/testing';
import { ThemeService } from './theme.service';

interface MockMediaQueryList {
  matches: boolean;
  media: string;
  addEventListener: ReturnType<typeof vi.fn>;
  removeEventListener: ReturnType<typeof vi.fn>;
  dispatchChange: (nextMatches: boolean) => void;
}

function createMockMatchMedia(initialMatches: boolean): MockMediaQueryList {
  let listener: ((event: MediaQueryListEvent) => void) | null = null;
  const mql: MockMediaQueryList = {
    matches: initialMatches,
    media: '(prefers-color-scheme: dark)',
    addEventListener: vi.fn((event: string, cb: (e: MediaQueryListEvent) => void) => {
      if (event === 'change') {
        listener = cb;
      }
    }),
    removeEventListener: vi.fn((event: string, cb: (e: MediaQueryListEvent) => void) => {
      if (event === 'change' && listener === cb) {
        listener = null;
      }
    }),
    dispatchChange(nextMatches: boolean) {
      mql.matches = nextMatches;
      listener?.({ matches: nextMatches, media: mql.media } as MediaQueryListEvent);
    },
  };
  return mql;
}

describe('ThemeService', () => {
  const originalMatchMedia = window.matchMedia;

  beforeEach(() => {
    localStorage.clear();
    document.documentElement.classList.remove('dark');
  });

  afterEach(() => {
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: originalMatchMedia,
    });
    vi.restoreAllMocks();
  });

  it('should default to system theme, react to matchMedia changes, and persist chosen mode in localStorage', () => {
    const mql = createMockMatchMedia(true);
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: vi.fn().mockReturnValue(mql),
    });

    TestBed.configureTestingModule({});
    const service = TestBed.inject(ThemeService);

    expect(service.preference()).toBe('system');
    expect(service.isDark()).toBe(true);
    expect(document.documentElement.classList.contains('dark')).toBe(true);

    // OS switches to light while preference is system
    mql.dispatchChange(false);
    expect(service.isDark()).toBe(false);
    expect(document.documentElement.classList.contains('dark')).toBe(false);

    // User explicitly selects dark
    service.setPreference('dark');
    expect(service.preference()).toBe('dark');
    expect(service.isDark()).toBe(true);
    expect(localStorage.getItem('lumo-theme')).toBe('dark');

    // User selects system again
    service.setPreference('system');
    expect(service.preference()).toBe('system');
    expect(service.isDark()).toBe(false);
    expect(localStorage.getItem('lumo-theme')).toBe('system');
  });

  it('should default to system preference and resolve light when OS prefers light', () => {
    const mql = createMockMatchMedia(false);
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: vi.fn().mockReturnValue(mql),
    });

    TestBed.configureTestingModule({});
    const service = TestBed.inject(ThemeService);

    expect(service.preference()).toBe('system');
    expect(service.isDark()).toBe(false);
    expect(document.documentElement.classList.contains('dark')).toBe(false);
  });

  it('should ignore OS matchMedia changes when preference is explicitly light or dark', () => {
    const mql = createMockMatchMedia(false);
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: vi.fn().mockReturnValue(mql),
    });

    TestBed.configureTestingModule({});
    const service = TestBed.inject(ThemeService);

    service.setPreference('light');
    mql.dispatchChange(true);
    expect(service.preference()).toBe('light');
    expect(service.isDark()).toBe(false);
    expect(document.documentElement.classList.contains('dark')).toBe(false);

    service.setPreference('dark');
    mql.dispatchChange(false);
    expect(service.preference()).toBe('dark');
    expect(service.isDark()).toBe(true);
    expect(document.documentElement.classList.contains('dark')).toBe(true);
  });

  it('should toggle dark mode and persist explicit light/dark preference to localStorage', () => {
    const mql = createMockMatchMedia(false);
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: vi.fn().mockReturnValue(mql),
    });

    TestBed.configureTestingModule({});
    const service = TestBed.inject(ThemeService);

    service.toggle();
    expect(service.preference()).toBe('dark');
    expect(service.isDark()).toBe(true);
    expect(document.documentElement.classList.contains('dark')).toBe(true);
    expect(localStorage.getItem('lumo-theme')).toBe('dark');

    service.toggle();
    expect(service.preference()).toBe('light');
    expect(service.isDark()).toBe(false);
    expect(document.documentElement.classList.contains('dark')).toBe(false);
    expect(localStorage.getItem('lumo-theme')).toBe('light');
  });

  it('should restore saved dark, light, or system preference from localStorage on bootstrap', () => {
    const mql = createMockMatchMedia(true);
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: vi.fn().mockReturnValue(mql),
    });

    localStorage.setItem('lumo-theme', 'light');
    TestBed.configureTestingModule({});
    const serviceLight = TestBed.inject(ThemeService);
    expect(serviceLight.preference()).toBe('light');
    expect(serviceLight.isDark()).toBe(false);

    TestBed.resetTestingModule();
    localStorage.setItem('lumo-theme', 'dark');
    TestBed.configureTestingModule({});
    const serviceDark = TestBed.inject(ThemeService);
    expect(serviceDark.preference()).toBe('dark');
    expect(serviceDark.isDark()).toBe(true);

    TestBed.resetTestingModule();
    localStorage.setItem('lumo-theme', 'system');
    TestBed.configureTestingModule({});
    const serviceSystem = TestBed.inject(ThemeService);
    expect(serviceSystem.preference()).toBe('system');
    expect(serviceSystem.isDark()).toBe(true);
  });

  it('should fall back to system when localStorage contains an unrecognized value', () => {
    const mql = createMockMatchMedia(true);
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: vi.fn().mockReturnValue(mql),
    });

    localStorage.setItem('lumo-theme', 'invalid-mode');
    TestBed.configureTestingModule({});
    const service = TestBed.inject(ThemeService);

    expect(service.preference()).toBe('system');
    expect(service.isDark()).toBe(true);
  });

  it('should synchronize preference across browser tabs via storage event', () => {
    const mql = createMockMatchMedia(false);
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: vi.fn().mockReturnValue(mql),
    });

    TestBed.configureTestingModule({});
    const service = TestBed.inject(ThemeService);
    expect(service.isDark()).toBe(false);

    window.dispatchEvent(new StorageEvent('storage', { key: 'lumo-theme', newValue: 'dark' }));
    expect(service.preference()).toBe('dark');
    expect(service.isDark()).toBe(true);
    expect(document.documentElement.classList.contains('dark')).toBe(true);

    window.dispatchEvent(new StorageEvent('storage', { key: 'other-key', newValue: 'light' }));
    expect(service.preference()).toBe('dark');

    window.dispatchEvent(new StorageEvent('storage', { key: 'lumo-theme', newValue: 'system' }));
    expect(service.preference()).toBe('system');
    expect(service.isDark()).toBe(false);
  });

  it('should safely fall back to light mode when matchMedia or localStorage throws', () => {
    Object.defineProperty(window, 'matchMedia', {
      configurable: true,
      writable: true,
      value: vi.fn(() => {
        throw new Error('matchMedia unavailable');
      }),
    });
    vi.spyOn(Storage.prototype, 'getItem').mockImplementation(() => {
      throw new DOMException('Blocked', 'SecurityError');
    });
    vi.spyOn(Storage.prototype, 'setItem').mockImplementation(() => {
      throw new DOMException('Blocked', 'SecurityError');
    });

    TestBed.configureTestingModule({});
    const service = TestBed.inject(ThemeService);

    expect(service.preference()).toBe('system');
    expect(service.isDark()).toBe(false);
    expect(() => service.setPreference('dark')).not.toThrow();
    expect(service.isDark()).toBe(true);
    expect(document.documentElement.classList.contains('dark')).toBe(true);
  });
});
