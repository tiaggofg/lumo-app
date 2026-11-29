import { Component, input } from '@angular/core';

export type AppFooterSize = 'default' | 'tall';

@Component({
  selector: 'app-footer',
  standalone: true,
  host: {
    class: 'block w-full shrink-0',
  },
  template: `
    <footer
      data-testid="app-footer"
      [class]="
        'w-full px-4 sm:px-6 lg:px-8 flex items-center justify-center text-center text-xs font-medium text-slate-500 dark:text-slate-400 transition-[height] duration-200 ease-in-out ' +
        (size() === 'tall' ? 'h-16 lg:h-[119px]' : 'h-16 lg:h-[69px]')
      "
    >
      <p class="truncate">© 2026 Lumo · Made by Tiago Godoy</p>
    </footer>
  `,
})
export class AppFooterComponent {
  readonly size = input<AppFooterSize>('default');
}
