import { Component, effect, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DashboardApiService, InventorySummary } from '../../../core/services/dashboard-api.service';
import { DemoVendorService } from '../../../core/services/demo-vendor.service';
import { InventoryService } from '../../inventory/inventory';

@Component({
  selector: 'app-vendor-inventory',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>Store Inventory</h1>
        <p>Stock levels for <strong>{{ demoVendor.selectedVendor()?.businessName }}</strong></p>
      </div>
      <select class="ss-select" [(ngModel)]="filter" (ngModelChange)="reload()">
        <option value="ALL">All Items</option>
        <option value="LOW">Low Stock</option>
        <option value="OUT">Out of Stock</option>
        <option value="ALERT">All Alerts</option>
      </select>
    </div>

    @if (message) {
      <div class="ss-alert" [class.ss-alert-success]="!isError" [class.ss-alert-error]="isError">{{ message }}</div>
    }

    <div class="ss-card">
      @if (loading) {
        <div class="ss-skeleton" style="height: 220px; margin: 16px;"></div>
      } @else if (items.length === 0) {
        <div class="ss-empty">No inventory items match the selected filter.</div>
      } @else {
        <div class="ss-table-wrap">
          <table class="ss-table">
            <thead>
              <tr>
                <th>Product</th>
                <th>SKU</th>
                <th>Available</th>
                <th>Threshold</th>
                <th>Status</th>
                <th>Set Stock</th>
              </tr>
            </thead>
            <tbody>
              @for (item of items; track item.id) {
                <tr>
                  <td><strong>{{ item.productName }}</strong></td>
                  <td><code>{{ item.sku }}</code></td>
                  <td><strong>{{ item.availableQuantity }}</strong></td>
                  <td>{{ item.lowStockThreshold }}</td>
                  <td>
                    @if (item.outOfStock) { <span class="ss-badge ss-badge-danger">Out of Stock</span> }
                    @else if (item.lowStock) { <span class="ss-badge ss-badge-warning">Low Stock</span> }
                    @else { <span class="ss-badge ss-badge-success">In Stock</span> }
                  </td>
                  <td>
                    <div style="display:flex;gap:6px;">
                      <input type="number" class="ss-input" style="width:80px;padding:5px 8px;" [(ngModel)]="editQty[item.productId]" min="0" />
                      <button type="button" class="ss-btn ss-btn-primary ss-btn-sm" (click)="save(item)">Update</button>
                    </div>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `
})
export class VendorInventoryComponent {
  readonly demoVendor = inject(DemoVendorService);
  private readonly api = inject(DashboardApiService);
  private readonly inventoryService = inject(InventoryService);
  private readonly cdr = inject(ChangeDetectorRef);

  items: InventorySummary[] = [];
  editQty: Record<number, number> = {};
  filter = 'ALL';
  loading = false;
  message = '';
  isError = false;

  constructor() {
    effect(() => {
      const vid = this.demoVendor.selectedVendorId();
      if (vid != null) this.load(vid);
    });
  }

  reload(): void {
    const vid = this.demoVendor.selectedVendorId();
    if (vid != null) this.load(vid);
  }

  private load(vendorId: number): void {
    this.loading = true;
    this.api.getInventoryList(vendorId, this.filter).subscribe({
      next: (list) => {
        this.items = list;
        const m: Record<number, number> = {};
        list.forEach(i => m[i.productId] = i.availableQuantity);
        this.editQty = m;
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => { this.loading = false; this.cdr.markForCheck(); }
    });
  }

  save(item: InventorySummary): void {
    const qty = Number(this.editQty[item.productId]);
    if (!Number.isInteger(qty) || qty < 0) return;
    this.inventoryService.updateInventory(item.productId, {
      availableQuantity: qty,
      lowStockThreshold: item.lowStockThreshold
    }).subscribe({
      next: () => {
        this.isError = false;
        this.message = `Updated "${item.productName}" stock to ${qty}.`;
        this.reload();
      },
      error: (err) => {
        this.isError = true;
        this.message = err.error?.detail || 'Unable to update stock.';
        this.cdr.markForCheck();
      }
    });
  }
}
