import { Component, effect, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DashboardApiService, VendorOrderDetail } from '../../../core/services/dashboard-api.service';
import { DemoVendorService } from '../../../core/services/demo-vendor.service';
import { VendorOrderStatus } from '../../orders/order.model';
import { formatInr, statusBadgeClass } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-vendor-orders',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>My Vendor Orders</h1>
        <p>Fulfillment queue for <strong>{{ demoVendor.selectedVendor()?.businessName }}</strong></p>
      </div>
      <select class="ss-select" [(ngModel)]="statusFilter" (ngModelChange)="reload()">
        <option value="">All Statuses</option>
        @for (s of statuses; track s) { <option [value]="s">{{ s }}</option> }
      </select>
    </div>

    @if (message) {
      <div class="ss-alert" [class.ss-alert-success]="!isError" [class.ss-alert-error]="isError">{{ message }}</div>
    }

    @if (loading) {
      <div class="ss-skeleton" style="height: 220px;"></div>
    } @else if (orders.length === 0) {
      <div class="ss-card ss-empty">No orders found for this vendor.</div>
    } @else {
      <div class="vo-list">
        @for (vo of orders; track vo.vendorOrderId) {
          <article class="ss-card vo-card">
            <div class="vo-head">
              <div>
                <strong>{{ vo.orderNumber }}</strong>
                <small> · Customer: {{ vo.customerName }} · {{ vo.createdAt | date:'medium' }}</small>
              </div>
              <div class="vo-right">
                <strong class="vo-amt">{{ formatInr(vo.subtotal) }}</strong>
                <select class="ss-select status-sel" [ngModel]="vo.status" (ngModelChange)="updateStatus(vo, $event)">
                  @for (s of statuses; track s) { <option [value]="s">{{ s }}</option> }
                </select>
              </div>
            </div>
            <div class="ss-table-wrap">
              <table class="ss-table">
                <thead><tr><th>Product</th><th>SKU</th><th>Qty</th><th>Unit Price</th><th>Line Total</th></tr></thead>
                <tbody>
                  @for (it of vo.items; track it.orderItemId) {
                    <tr>
                      <td>{{ it.productName }}</td>
                      <td><code>{{ it.sku }}</code></td>
                      <td>{{ it.quantity }}</td>
                      <td>{{ formatInr(it.unitPrice) }}</td>
                      <td><strong>{{ formatInr(it.lineTotal) }}</strong></td>
                    </tr>
                  }
                </tbody>
              </table>
            </div>
          </article>
        }
      </div>
    }
  `,
  styles: [`
    .vo-list { display: flex; flex-direction: column; gap: 16px; }
    .vo-card { overflow: hidden; }
    .vo-head { display: flex; align-items: center; justify-content: space-between; flex-wrap: wrap; gap: 12px; padding: 14px 18px; background: #f8fafc; border-bottom: 1px solid var(--ss-border); }
    .vo-head small { color: var(--ss-text-muted); font-size: 12px; }
    .vo-right { display: flex; align-items: center; gap: 12px; }
    .vo-amt { font-size: 16px; color: var(--ss-text); }
    .status-sel { padding: 5px 8px; font-size: 12px; font-weight: 600; }
  `]
})
export class VendorOrdersComponent {
  readonly demoVendor = inject(DemoVendorService);
  private readonly api = inject(DashboardApiService);
  private readonly cdr = inject(ChangeDetectorRef);

  readonly statuses: VendorOrderStatus[] = ['PENDING', 'ACCEPTED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED'];
  orders: VendorOrderDetail[] = [];
  statusFilter = '';
  loading = false;
  message = '';
  isError = false;
  readonly formatInr = formatInr;
  readonly badge = statusBadgeClass;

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
    this.api.getVendorOrders(vendorId, this.statusFilter).subscribe({
      next: (list) => { this.orders = list; this.loading = false; this.cdr.markForCheck(); },
      error: () => { this.loading = false; this.cdr.markForCheck(); }
    });
  }

  updateStatus(vo: VendorOrderDetail, next: VendorOrderStatus): void {
    const vid = this.demoVendor.selectedVendorId();
    if (!vid || vo.status === next) return;
    this.api.updateVendorOrderStatus(vid, vo.vendorOrderId, next).subscribe({
      next: (updated) => {
        this.orders = this.orders.map(o => o.vendorOrderId === updated.vendorOrderId ? updated : o);
        this.isError = false;
        this.message = `Order ${vo.orderNumber} updated to ${updated.status}.`;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isError = true;
        this.message = err.error?.detail || 'Unable to update status.';
        this.cdr.markForCheck();
      }
    });
  }
}
