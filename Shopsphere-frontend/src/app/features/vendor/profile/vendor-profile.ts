import { Component, effect, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DemoVendorService } from '../../../core/services/demo-vendor.service';
import { VendorService } from '../../vendors/vendor';
import { statusBadgeClass } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-vendor-profile',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>Store Profile</h1>
        <p>Manage public store information for your active demo vendor</p>
      </div>
      @if (demoVendor.selectedVendor(); as v) {
        <span [class]="badge(v.status)">{{ v.status }}</span>
      }
    </div>

    @if (message) {
      <div class="ss-alert" [class.ss-alert-success]="!isError" [class.ss-alert-error]="isError">{{ message }}</div>
    }

    @if (demoVendor.selectedVendor()) {
      <section class="ss-card profile-card">
        <div class="field"><label>Business Name</label><input class="ss-input" [(ngModel)]="form.businessName" /></div>
        <div class="field"><label>Email</label><input type="email" class="ss-input" [(ngModel)]="form.email" /></div>
        <div class="field"><label>Phone</label><input class="ss-input" [(ngModel)]="form.phone" /></div>
        <div class="field"><label>Description</label><textarea class="ss-input" [(ngModel)]="form.description" rows="3"></textarea></div>
        <button type="button" class="ss-btn ss-btn-primary" [disabled]="saving" (click)="save()">
          {{ saving ? 'Saving...' : 'Save Store Profile' }}
        </button>
      </section>
    } @else {
      <div class="ss-card ss-empty">Select a vendor from the top bar.</div>
    }
  `,
  styles: [`
    .profile-card { padding: 24px; max-width: 640px; display: flex; flex-direction: column; gap: 16px; }
    .field { display: flex; flex-direction: column; gap: 6px; }
    .field label { font-size: 13px; font-weight: 600; color: var(--ss-text-muted); }
  `]
})
export class VendorProfileComponent {
  readonly demoVendor = inject(DemoVendorService);
  private readonly vendorService = inject(VendorService);
  private readonly cdr = inject(ChangeDetectorRef);

  form = { businessName: '', email: '', phone: '', description: '' };
  saving = false;
  message = '';
  isError = false;
  readonly badge = statusBadgeClass;

  constructor() {
    effect(() => {
      const v = this.demoVendor.selectedVendor();
      if (v) {
        this.form = {
          businessName: v.businessName,
          email: v.email,
          phone: v.phone,
          description: v.description ?? ''
        };
        this.message = '';
        this.cdr.markForCheck();
      }
    });
  }

  save(): void {
    const vid = this.demoVendor.selectedVendorId();
    if (!vid) return;
    this.saving = true;
    this.vendorService.update(vid, this.form).subscribe({
      next: (updated) => {
        this.demoVendor.updateVendorInList(updated);
        this.saving = false;
        this.isError = false;
        this.message = 'Store profile updated successfully.';
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.saving = false;
        this.isError = true;
        this.message = err.error?.detail || 'Unable to update store profile.';
        this.cdr.markForCheck();
      }
    });
  }
}
