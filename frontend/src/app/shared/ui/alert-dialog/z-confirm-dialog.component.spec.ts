import { TestBed } from '@angular/core/testing';
import { ZConfirmDialogComponent } from './z-confirm-dialog.component';
import { ZConfirmService } from './z-confirm.service';

describe('ZConfirmDialogComponent', () => {
  it('should render mobile bottom-sheet alignment and 2-column side-by-side actions', () => {
    const fixture = TestBed.createComponent(ZConfirmDialogComponent);
    const confirmService = TestBed.inject(ZConfirmService);

    confirmService.confirm({
      header: 'Excluir Lançamento',
      message: 'Deseja realmente excluir?',
      accept: () => undefined,
    });
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const overlay = host.querySelector('[data-testid="z-confirm-dialog"]') as HTMLElement;
    const panel = host.querySelector('[data-testid="z-confirm-panel"]') as HTMLElement;
    const actions = host.querySelector('[data-testid="z-confirm-actions"]') as HTMLElement;

    expect(overlay.className).toContain('items-end');
    expect(overlay.className).toContain('p-0');
    expect(overlay.className).toContain('sm:items-center');
    expect(overlay.className).toContain('sm:p-4');

    expect(panel.className).toContain('rounded-t-2xl');
    expect(panel.className).toContain('sm:rounded-2xl');

    expect(actions.className).toContain('grid-cols-2');
    expect(actions.className).toContain('sm:flex');
    expect(actions.className).toContain('sm:justify-end');

    const rejectBtn = host.querySelector('[data-testid="z-confirm-reject"] button') as HTMLElement;
    const acceptBtn = host.querySelector('[data-testid="z-confirm-accept"] button') as HTMLElement;
    expect(rejectBtn.className).toContain('w-full');
    expect(rejectBtn.className).toContain('sm:w-auto');
    expect(acceptBtn.className).toContain('w-full');
    expect(acceptBtn.className).toContain('sm:w-auto');
  });

  it('should render centered floating card without handle when mobileLayout is center', () => {
    const fixture = TestBed.createComponent(ZConfirmDialogComponent);
    const confirmService = TestBed.inject(ZConfirmService);

    confirmService.confirm({
      header: 'Excluir lista',
      message: 'Deseja excluir esta lista?',
      mobileLayout: 'center',
      accept: () => undefined,
    });
    fixture.detectChanges();

    const host: HTMLElement = fixture.nativeElement;
    const overlay = host.querySelector('[data-testid="z-confirm-dialog"]') as HTMLElement;
    const panel = host.querySelector('[data-testid="z-confirm-panel"]') as HTMLElement;

    expect(overlay.className).toContain('items-center');
    expect(overlay.className).toContain('p-4');
    expect(overlay.className).not.toContain('items-end');

    expect(panel.className).toContain('rounded-2xl');
    expect(panel.className).toContain('border');
    expect(panel.className).not.toContain('rounded-t-2xl');
    expect(panel.querySelector('.w-10.h-1.rounded-full')).toBeNull();
  });

  it('should execute accept callback and clear active confirmation', () => {
    const fixture = TestBed.createComponent(ZConfirmDialogComponent);
    const confirmService = TestBed.inject(ZConfirmService);
    const acceptSpy = vi.fn();

    confirmService.confirm({
      header: 'Confirmar ação',
      message: 'Prosseguir?',
      acceptLabel: 'Sim',
      variant: 'default',
      accept: acceptSpy,
    });
    fixture.detectChanges();

    const acceptBtn = fixture.nativeElement.querySelector(
      '[data-testid="z-confirm-accept"] button'
    ) as HTMLButtonElement;
    acceptBtn.click();
    fixture.detectChanges();

    expect(acceptSpy).toHaveBeenCalledTimes(1);
    expect(confirmService.activeConfirmation()).toBeNull();
  });

  it('should execute reject callback when clicking cancel or backdrop', () => {
    const fixture = TestBed.createComponent(ZConfirmDialogComponent);
    const confirmService = TestBed.inject(ZConfirmService);
    const rejectSpy = vi.fn();

    confirmService.confirm({
      header: 'Excluir',
      message: 'Deseja excluir?',
      accept: () => undefined,
      reject: rejectSpy,
    });
    fixture.detectChanges();

    const backdrop = fixture.nativeElement.querySelector(
      '[data-testid="z-confirm-backdrop"]'
    ) as HTMLElement;
    backdrop.click();
    fixture.detectChanges();

    expect(rejectSpy).toHaveBeenCalledTimes(1);
    expect(confirmService.activeConfirmation()).toBeNull();
  });

  it('should close confirmation dialog when pressing Escape', () => {
    const fixture = TestBed.createComponent(ZConfirmDialogComponent);
    const confirmService = TestBed.inject(ZConfirmService);
    const rejectSpy = vi.fn();

    confirmService.confirm({
      header: 'Excluir',
      message: 'Deseja excluir?',
      accept: () => undefined,
      reject: rejectSpy,
    });
    fixture.detectChanges();

    document.dispatchEvent(new KeyboardEvent('keydown', { key: 'Escape' }));
    fixture.detectChanges();

    expect(rejectSpy).toHaveBeenCalledTimes(1);
    expect(confirmService.activeConfirmation()).toBeNull();
    expect(fixture.nativeElement.querySelector('[data-testid="z-confirm-dialog"]')).toBeNull();
  });
});
