import { Component, computed, input } from '@angular/core';

export type ZSkeletonShape = 'rect' | 'circle' | 'pill';
export type ZSkeletonTone = 'default' | 'dark-surface';

@Component({
  selector: 'z-skeleton',
  standalone: true,
  host: {
    class: 'block',
    'aria-hidden': 'true',
  },
  template: `<div [class]="skeletonClasses()" aria-hidden="true"></div>`,
})
export class ZSkeletonComponent {
  readonly shape = input<ZSkeletonShape>('rect');
  readonly tone = input<ZSkeletonTone>('default');
  readonly styleClass = input<string>('');

  readonly skeletonClasses = computed(() => {
    const custom = this.styleClass().trim();
    const surface =
      this.tone() === 'dark-surface' ? 'bg-slate-800/90' : 'bg-slate-200/80 dark:bg-slate-800/80';
    const base = 'block animate-pulse motion-reduce:animate-none';

    let radiusClass = '';
    if (this.shape() === 'circle' || this.shape() === 'pill') {
      radiusClass = 'rounded-full';
    } else if (!/\brounded(?:-|$)/.test(custom)) {
      radiusClass = 'rounded-lg';
    }

    return `${base} ${surface} ${radiusClass} ${custom}`.replace(/\s+/g, ' ').trim();
  });
}
