import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { Assistant } from '../../../core/models';
import { Modal } from '../../../shared/ui/modal';

/**
 * Read-only profile of one assistant, opened from her card on the landing page.
 *
 * The native modal owns focus trapping, Esc and the close button; this component
 * only renders the photo (or initials), the name, her own position and the description,
 * because an assistant has no specialty and no academic titles.
 */
@Component({
  selector: 'app-assistant-detail-dialog',
  imports: [Modal],
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <app-modal [open]="true" [title]="assistant().name" size="sm" (closed)="closed.emit()">
      <div class="flex flex-col gap-5">
        <div class="flex items-center gap-4">
          @if (assistant().photoUrl) {
            <img
              [src]="assistant().photoUrl"
              alt=""
              class="size-16 shrink-0 rounded-full object-cover"
            />
          } @else {
            <span
              class="flex size-16 shrink-0 items-center justify-center rounded-full bg-primary text-base font-semibold text-primary-foreground"
              aria-hidden="true"
            >
              {{ assistant().initials }}
            </span>
          }
          <p class="text-sm text-muted-foreground">{{ assistant().position }}</p>
        </div>

        @if (assistant().description && assistant().description !== assistant().position) {
          <p class="text-sm leading-relaxed text-muted-foreground text-pretty">
            {{ assistant().description }}
          </p>
        }
      </div>
    </app-modal>
  `,
})
export class AssistantDetailDialog {
  readonly assistant = input.required<Assistant>();
  readonly closed = output<void>();
}
