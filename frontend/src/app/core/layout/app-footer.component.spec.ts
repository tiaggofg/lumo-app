import { TestBed } from '@angular/core/testing';
import { AppFooterComponent } from './app-footer.component';

describe('AppFooterComponent', () => {
  it('should render product footer with author credit', () => {
    const fixture = TestBed.createComponent(AppFooterComponent);
    fixture.detectChanges();

    const footer = fixture.nativeElement.querySelector(
      'footer[data-testid="app-footer"]'
    ) as HTMLElement | null;
    expect(footer).toBeTruthy();
    expect(footer?.textContent?.trim()).toBe('© 2026 Lumo · Made by Tiago Godoy');
  });

  it('should adapt desktop height between default and tall modes without a top border', () => {
    const fixture = TestBed.createComponent(AppFooterComponent);
    fixture.detectChanges();

    const footer = fixture.nativeElement.querySelector(
      '[data-testid="app-footer"]'
    ) as HTMLElement;
    expect(footer.className).toContain('lg:h-[69px]');
    expect(footer.className).not.toContain('border-t');

    fixture.componentRef.setInput('size', 'tall');
    fixture.detectChanges();
    expect(footer.className).toContain('lg:h-[119px]');
  });
});
