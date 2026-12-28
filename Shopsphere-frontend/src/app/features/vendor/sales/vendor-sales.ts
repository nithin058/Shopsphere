import { Component, effect, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { DashboardApiService, VendorDashboard } from '../../../core/services/dashboard-api.service';
import { DemoVendorService } from '../../../core/services/demo-vendor.service';
import { formatInr, statusBadgeClass } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-vendor-sales',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>Sales Overview</h1>
        <p>Live revenue and best-sellers for <strong>{{ demoVendor.selectedVendor()?.businessName }}</strong></p>
      </div>
    </div>

    @if (loading) {
      <div class="ss-skeleton" style="height: 240px;"></div>
    } @else if (data) {
      <div class="ss-kpi-grid">
        <div class="ss-card kpi"><span>Total Sales</span><strong>{{ formatInr(data.totalSales) }}</strong></div>
        <div class="ss-card kpi"><span>Total Orders</span><strong>{{ data.totalOrders }}</strong></div>
        <div class="ss-card kpi"><span>Pending Orders</span><strong>{{ data.pendingOrders }}</strong></div>
      </div>

      <section class="ss-card panel">
        <h3>Monthly Sales</h3>
        @if (data.monthlySales.length === 0) {
          <div class="ss-empty">No monthly sales recorded yet.</div>
        } @else {
          <div class="month-bars">
            @for (m of data.monthlySales; track m.month) {
              <div class="month-col">
                <span class="m-val">{{ formatInr(m.revenue) }}</span>
                <div class="m-wrap"><div class="m-bar" [style.height.%]="barHeight(m.revenue)"></div></div>
                <strong>{{ m.month }}</strong>
                <small>{{ m.orderCount }} orders</small>
              </div>
            }
          </div>
        }
      </section>

      <section class="ss-card panel">
        <h3>Best-Selling Products</h3>
        @if (data.topSellingProducts.length === 0) {
          <div class="ss-empty">No sold products yet.</div>
        } @else {
          <div class="ss-table-wrap">
            <table class="ss-table">
              <thead><tr><th>Product</th><th>SKU</th><th>Units Sold</th><th>Revenue</th></tr></thead>
              <tbody>
                @for (p of data.topSellingProducts; track p.productId) {
                  <tr>
                    <td><strong>{{ p.productName }}</strong></td>
                    <td><code>{{ p.sku }}</code></td>
                    <td>{{ p.totalQuantity }}</td>
                    <td><strong>{{ formatInr(p.totalRevenue) }}</strong></td>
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
    .kpi { padding: 18px; display: flex; flex-direction: column; gap: 4px; }
    .kpi span { font-size: 12px; font-weight: 600; text-transform: uppercase; letter-spacing: 0.04em; color: var(--ss-text-muted); }
    .kpi strong { font-size: 26px; font-weight: 800; color: var(--ss-text); }
    .panel { padding: 20px; margin-top: 20px; }
    .panel h3 { font-size: 16px; margin-bottom: 14px; }
    .month-bars { display: flex; gap: 18px; align-items: flex-end; min-height: 170px; justify-content: center; }
    .month-col { display: flex; flex-direction: column; align-items: center; gap: 4px; max-width: 120px; flex: 1; }
    .m-val { font-size: 12px; font-weight: 700; }
    .m-wrap { width: 52px; height: 110px; background: #f1f5f9; border-radius: 8px; display: flex; align-items: flex-end; overflow: hidden; }
    .m-bar { width: 100%; background: var(--ss-success); border-radius: 8px 8px 0 0; min-height: 8px; }
  `]
})
export class VendorSalesComponent {
  readonly demoVendor = inject(DemoVendorService);
  private readonly api = inject(DashboardApiService);
  private readonly cdr = inject(ChangeDetectorRef);

  data: VendorDashboard | null = null;
  maxRevenue = 1;
  loading = false;
  readonly formatInr = formatInr;
  readonly badge = statusBadgeClass;

  constructor() {
    effect(() => {
      const vid = this.demoVendor.selectedVendorId();
      if (vid != null) {
        this.loading = true;
        this.api.getVendorDashboard(vid).subscribe({
          next: (res) => {
            this.data = res;
            this.maxRevenue = Math.max(1, ...res.monthlySales.map(m => Number(m.revenue)));
            this.loading = false;
            this.cdr.markForCheck();
          },
          error: () => { this.loading = false; this.cdr.markForCheck(); }
        });
      }
    });
  }

  barHeight(val: number): number {
    return this.maxRevenue > 0 ? Math.max(6, Math.round((Number(val) / this.maxRevenue) * 100)) : 0;
  }
}
