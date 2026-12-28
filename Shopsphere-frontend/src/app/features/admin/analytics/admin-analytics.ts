import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { AdminDashboard, DashboardApiService } from '../../../core/services/dashboard-api.service';
import { formatInr } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-admin-analytics',
  standalone: true,
  imports: [CommonModule],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>Reports & Analytics</h1>
        <p>Vendor performance, revenue trends, and top-selling product insights</p>
      </div>
    </div>

    @if (loading) {
      <div class="ss-skeleton" style="height: 300px;"></div>
    } @else if (data) {
      <div class="ss-kpi-grid">
        <div class="ss-card kpi"><span>Total Revenue</span><strong>{{ formatInr(data.totalRevenue) }}</strong></div>
        <div class="ss-card kpi"><span>Avg Order Value</span><strong>{{ formatInr(avgOrderValue) }}</strong></div>
        <div class="ss-card kpi"><span>Catalog Health</span><strong>{{ data.activeProducts }} / {{ data.totalProducts }}</strong><small>Active products</small></div>
        <div class="ss-card kpi"><span>Stock Alerts</span><strong>{{ data.lowStockProducts + data.outOfStockProducts }}</strong><small>{{ data.lowStockProducts }} low · {{ data.outOfStockProducts }} out</small></div>
      </div>

      <section class="ss-card panel">
        <h3>Vendor Performance Breakdown</h3>
        <div class="ss-table-wrap" style="margin-top: 12px;">
          <table class="ss-table">
            <thead>
              <tr>
                <th>Vendor</th>
                <th>Products Listed</th>
                <th>Vendor Orders</th>
                <th>Total Sales</th>
              </tr>
            </thead>
            <tbody>
              @for (v of data.vendorPerformance; track v.vendorId) {
                <tr>
                  <td><strong>{{ v.businessName }}</strong></td>
                  <td>{{ v.productCount }}</td>
                  <td>{{ v.orderCount }}</td>
                  <td><strong>{{ formatInr(v.totalSales) }}</strong></td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      </section>

      <section class="ss-card panel">
        <h3>Top-Selling Products by Revenue & Units</h3>
        @if (data.topSellingProducts.length === 0) {
          <div class="ss-empty">No sales data available yet.</div>
        } @else {
          <div class="ss-table-wrap" style="margin-top: 12px;">
            <table class="ss-table">
              <thead>
                <tr>
                  <th>Product</th>
                  <th>SKU</th>
                  <th>Units Sold</th>
                  <th>Gross Revenue</th>
                </tr>
              </thead>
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
    .kpi strong { font-size: 24px; font-weight: 800; color: var(--ss-text); }
    .kpi small { font-size: 12px; color: var(--ss-text-muted); }
    .panel { padding: 20px; margin-top: 20px; }
  `]
})
export class AdminAnalyticsComponent implements OnInit {
  private readonly api = inject(DashboardApiService);
  private readonly cdr = inject(ChangeDetectorRef);

  data: AdminDashboard | null = null;
  loading = true;
  readonly formatInr = formatInr;

  get avgOrderValue(): number {
    if (!this.data || this.data.totalOrders === 0) return 0;
    return Number(this.data.totalRevenue) / this.data.totalOrders;
  }

  ngOnInit(): void {
    this.api.getAdminDashboard().subscribe({
      next: (res) => { this.data = res; this.loading = false; this.cdr.markForCheck(); },
      error: () => { this.loading = false; this.cdr.markForCheck(); }
    });
  }
}
