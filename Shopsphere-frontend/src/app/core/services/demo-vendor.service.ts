import { Injectable, inject, signal } from '@angular/core';
import { VendorService } from '../../features/vendors/vendor';
import { Vendor } from '../../features/vendors/vendor.model';
import { AuthService } from '../auth/auth.service';

const STORAGE_KEY = 'shopsphere_admin_vendor_id';

/**
 * Vendor portal context backed by authenticated JWT identity.
 *  - VENDOR users are always bound to their own vendorId from /auth/login or /auth/me.
 *  - ADMIN users can switch between vendors for oversight.
 */
@Injectable({ providedIn: 'root' })
export class DemoVendorService {
  private readonly vendorService = inject(VendorService);
  private readonly auth = inject(AuthService);

  readonly vendors = signal<Vendor[]>([]);
  readonly selectedVendorId = signal<number | null>(null);
  readonly selectedVendor = signal<Vendor | null>(null);
  readonly loaded = signal(false);

  init(): void {
    this.vendorService.getAll().subscribe({
      next: (list) => {
        this.vendors.set(list);
        const ownVendorId = this.auth.isVendor() ? this.auth.vendorId() : null;
        if (ownVendorId !== null) {
          this.selectVendor(ownVendorId);
          this.loaded.set(true);
          return;
        }
        const savedRaw = typeof localStorage !== 'undefined' ? localStorage.getItem(STORAGE_KEY) : null;
        const savedId = savedRaw ? Number(savedRaw) : null;
        const match = list.find(v => v.id === savedId) ?? list[0] ?? null;
        if (match) {
          this.selectVendor(match.id);
        }
        this.loaded.set(true);
      },
      error: () => {
        this.loaded.set(true);
      }
    });
  }

  selectVendor(vendorId: number): void {
    if (this.auth.isVendor() && this.auth.vendorId() !== null && vendorId !== this.auth.vendorId()) {
      vendorId = this.auth.vendorId()!;
    }
    const found = this.vendors().find(v => v.id === vendorId) ?? null;
    this.selectedVendorId.set(vendorId);
    this.selectedVendor.set(found);
    if (this.auth.isAdmin() && typeof localStorage !== 'undefined') {
      localStorage.setItem(STORAGE_KEY, String(vendorId));
    }
  }

  updateVendorInList(updated: Vendor): void {
    this.vendors.set(this.vendors().map(v => v.id === updated.id ? updated : v));
    if (this.selectedVendorId() === updated.id) {
      this.selectedVendor.set(updated);
    }
  }
}
