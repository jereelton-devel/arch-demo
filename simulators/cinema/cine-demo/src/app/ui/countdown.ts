import { Component, DestroyRef, OnInit, computed, inject, input, output, signal } from '@angular/core';
import { formatCountdown, secondsLeft } from '../domain/format';
import { TPipe } from '../i18n/i18n';

/** Time left to pay (mm:ss), refreshed every second; emits `expired` once when it reaches zero. */
@Component({
  selector: 'app-countdown',
  imports: [TPipe],
  template: `<span class="badge" [class.EXPIRED]="left() === 0" [class.PENDING]="left() > 0" role="timer">
    {{ 'checkout.timeLeft' | t: { time: text() } }}</span>`,
})
export class Countdown implements OnInit {
  readonly deadline = input.required<string>();
  readonly expired = output<void>();
  protected readonly left = signal(0);
  protected readonly text = computed(() => formatCountdown(this.left()));
  private readonly destroyRef = inject(DestroyRef);

  ngOnInit(): void {
    this.tick();
    const timer = setInterval(() => this.tick(), 1000);
    this.destroyRef.onDestroy(() => clearInterval(timer));
  }

  private tick(): void {
    const before = this.left();
    this.left.set(secondsLeft(this.deadline()));
    if (before > 0 && this.left() === 0) {
      this.expired.emit();
    }
  }
}
