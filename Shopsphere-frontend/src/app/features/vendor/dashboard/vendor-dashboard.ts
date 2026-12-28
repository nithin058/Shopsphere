import { Component, effect, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { DashboardApiService, VendorDashboard } from '../../../core/services/dashboard-api.service';
import { DemoVendorService } from '../../../core/services/demo-vendor.service';
import { formatInr, statusBadgeClass } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-vendor-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>{{ data?.businessName || 'Vendor Dashboard' }}</h1>
        <p>Focused seller overview · scoped to your selected demo store</p>
      </div>
      <div class="head-actions">
        <a routerLink="/vendor/products" class="ss-btn ss-btn-primary ss-btn-sm">+ Manage Products</a>
        <a routerLink="/vendor/orders" class="ss-btn ss-btn-secondary ss-btn-sm">View Orders</a>
      </div>
    </div>

    @if (!demoVendor.selectedVendorId()) {
      <div class="ss-card ss-empty">Select a vendor from the top bar to view store metrics.</div>
    } @else if (loading) {
      <div class="ss-kpi-grid">
        @for (i of [1,2,3,4,5,6]; track i) {
          <div class="ss-skeleton" style="height: 98px;"></div>
        }
      </div>
    } @else if (data) {
      <div class="ss-kpi-grid">
        <div class="ss-card kpi"><span>My Products</span><strong>{{ data.totalProducts }}</strong><small>{{ data.activeProducts }} active</small></div>
        <div class="ss-card kpi kpi-warn"><span>Low Stock</span><strong>{{ data.lowStockProducts }}</strong><small>At or below threshold</small></div>
        <div class="ss-card kpi kpi-danger"><span>Out of Stock</span><strong>{{ data.outOfStockProducts }}</strong><small>Needs restock</small></div>
        <div class="ss-card kpi"><span>Total Orders</span><strong>{{ data.totalOrders }}</strong><small>Vendor order splits</small></div>
        <div class="ss-card kpi kpi-warn"><span>Pending Orders</span><strong>{{ data.pendingOrders }}</strong><small>Awaiting action</small></div>
        <div class="ss-card kpi kpi-accent"><span>Total Sales</span><strong>{{ formatInr(data.totalSales) }}</strong><small>Excludes cancelled</small></div>
      </div>

      <div class="vnd-grid">
        <section class="ss-card panel">
          <h3>Top-Selling Products</h3>
          @if (data.topSellingProducts.length === 0) {
            <div class="ss-empty">No completed sales yet for this vendor.</div>
          } @else {
            <div class="bar-list">
              @for (p of data.topSellingProducts; track p.productId) {
                <div class="bar-row">
                  <span class="bar-lbl">{{ p.productName }}</span>
                  <div class="bar-track"><div class="bar-fill" [style.width.%]="barWidth(p.totalQuantity, maxSold)"></div></div>
                  <strong>{{ p.totalQuantity }} sold</strong>
                </div>
              }
            </div>
          }
        </section>

        <section class="ss-card panel">
          <h3>Order Status Breakdown</h3>
          @if (data.ordersByStatus.length === 0) {
            <div class="ss-empty">No orders received yet.</div>
          } @else {
            <div class="status-list">
              @for (s of data.ordersByStatus; track s.status) {
                <div class="status-row">
                  <span [class]="badge(s.status)">{{ s.status }}</span>
                  <strong>{{ s.count }}</strong>
                </div>
              }
            </div>
          }
        </section>
      </div>

      <section class="ss-card panel" style="margin-top: 20px;">
        <div class="panel-head">
          <h3>Recent Vendor Orders</h3>
          <a routerLink="/vendor/orders">Manage Orders →</a>
        </div>
        @if (data.recentOrders.length === 0) {
          <div class="ss-empty">No orders yet for this store.</div>
        } @else {
          <div class="ss-table-wrap">
            <table class="ss-table">
              <thead>
                <tr>
                  <th>Order #</th>
                  <th>Customer</th>
                  <th>Items</th>
                  <th>Subtotal</th>
                  <th>Status</th>
                  <th>Date</th>
                </tr>
              </thead>
              <tbody>
                @for (vo of data.recentOrders; track vo.vendorOrderId) {
                  <tr>
                    <td><strong>{{ vo.orderNumber }}</strong></td>
                    <td>{{ vo.customerName }}</td>
                    <td>{{ vo.items.length }} item(s)</td>
                    <td><strong>{{ formatInr(vo.subtotal) }}</strong></td>
                    <td><span [class]="badge(vo.status)">{{ vo.status }}</span></td>
                    <td>{{ vo.createdAt | date:'mediumDate' }}</td>
                  </tr>
                }
              </tbody>
            </table>
          </div>
        }
      </section>
    }
  `,
  styles: [`
    .head-actions { display: flex; gap: 8px; flex-wrap: wrap; }
    .kpi { padding: 18px; display: flex; flex-direction: column; gap: 4px; }
    .kpi span { font-size: 12px; font-weight: 600; text-transform: uppercase; letter-spacing: 0.04em; color: var(--ss-text-muted); }
    .kpi strong { font-size: 26px; font-weight: 800; color: var(--ss-text); }
    .kpi small { font-size: 12px; color: var(--ss-text-muted); }
    .kpi-accent strong { color: var(--ss-success); }
    .kpi-warn strong { color: var(--ss-warning); }
    .kpi-danger strong { color: var(--ss-danger); }

    .vnd-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 18px; margin-top: 20px; }
    .panel { padding: 20px; }
    .panel h3 { font-size: 16px; margin-bottom: 14px; }
    .panel-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
    .panel-head h3 { margin: 0; }
    .panel-head a { color: var(--ss-success); font-size: 13px; font-weight: 600; text-decoration: none; }

    .bar-list { display: flex; flex-direction: column; gap: 10px; }
    .bar-row { display: grid; grid-template-columns: 150px 1fr auto; gap: 10px; align-items: center; font-size: 13px; }
    .bar-lbl { overflow: hidden; text-overflow: ellipsis; white-space: nowrap; }
    .bar-track { height: 10px; background: #f1f5f9; border-radius: 999px; overflow: hidden; }
    .bar-fill { height: 100%; background: var(--ss-success); border-radius: 999px; min-width: 6px; }

    .status-list { display: flex; flex-direction: column; gap: 10px; }
    .status-row { display: flex; align-items: center; justify-content: space-between; padding: 8px 12px; background: #f8fafc; border-radius: 8px; }

    @media (max-width: 860px) {
      .vnd-grid { grid-template-columns: 1fr; }
    }
  `]
})
export class VendorDashboardComponent {
  readonly demoVendor = inject(DemoVendorService);
  private readonly api = inject(DashboardApiService);
  private readonly cdr = inject(ChangeDetectorRef);

  data: VendorDashboard | null = null;
  loading = false;
  maxSold = 1;
  readonly formatInr = formatInr;
  readonly badge = statusBadgeClass;

  constructor() {
    effect(() => {
      const id = this.demoVendor.selectedVendorId();
      if (id != null) {
        this.load(id);
      }
    });
  }

  private load(vendorId: number): void {
    this.loading = true;
    this.cdr.markForCheck();
    this.api.getVendorDashboard(vendorId).subscribe({
      next: (res) => {
        this.data = res;
        this.maxSold = Math.max(1, ...res.topSellingProducts.map(p => p.totalQuantity));
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.cdr.markForCheck();
      }
    });
  }

  barWidth(v: number, max: number): number {
    return max > 0 ? Math.max(5, Math.round((v / max) * 100)) : 0;
  }
}
