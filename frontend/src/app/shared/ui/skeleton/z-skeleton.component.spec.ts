import { TestBed } from '@angular/core/testing';
import { ZSkeletonComponent } from './z-skeleton.component';

describe('ZSkeletonComponent', () => {
  it('should render default rect skeleton with light/dark classes, pulse, reduced motion and aria-hidden', () => {
    const fixture = TestBed.createComponent(ZSkeletonComponent);
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const inner = host.querySelector('div') as HTMLDivElement;

    expect(host.getAttribute('aria-hidden')).toBe('true');
    expect(inner.getAttribute('aria-hidden')).toBe('true');
    expect(inner.className).toContain('bg-slate-200/80');
    expect(inner.className).toContain('dark:bg-slate-800/80');
    expect(inner.className).toContain('animate-pulse');
    expect(inner.className).toContain('motion-reduce:animate-none');
    expect(inner.className).toContain('rounded-lg');
    expect(inner.className).not.toContain('emerald-');
  });

  it('should support circle and pill shapes', () => {
    const fixture = TestBed.createComponent(ZSkeletonComponent);
    fixture.componentRef.setInput('shape', 'circle');
    fixture.detectChanges();

    const inner = fixture.nativeElement.querySelector('div') as HTMLDivElement;
    expect(inner.className).toContain('rounded-full');
    expect(inner.className).not.toContain('rounded-lg');

    fixture.componentRef.setInput('shape', 'pill');
    fixture.detectChanges();
    expect(inner.className).toContain('rounded-full');
  });

  it('should support dark-surface tone and custom styleClass including radius override', () => {
    const fixture = TestBed.createComponent(ZSkeletonComponent);
    fixture.componentRef.setInput('tone', 'dark-surface');
    fixture.componentRef.setInput('styleClass', 'h-12 w-full rounded-2xl');
    fixture.detectChanges();

    const inner = fixture.nativeElement.querySelector('div') as HTMLDivElement;
    expect(inner.className).toContain('bg-slate-800/90');
    expect(inner.className).toContain('h-12');
    expect(inner.className).toContain('w-full');
    expect(inner.className).toContain('rounded-2xl');
    expect(inner.className).not.toContain('rounded-lg');
    expect(inner.className).not.toContain('bg-slate-200/80');
  });
});
