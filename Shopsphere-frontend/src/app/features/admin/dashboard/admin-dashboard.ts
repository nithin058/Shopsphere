import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { AdminDashboard, DashboardApiService } from '../../../core/services/dashboard-api.service';
import { formatInr, statusBadgeClass } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-admin-dashboard',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>Admin Dashboard</h1>
        <p>Live platform overview powered by ShopSphere MySQL data</p>
      </div>
      <div class="head-actions">
        <a routerLink="/admin/products" class="ss-btn ss-btn-primary ss-btn-sm">+ Manage Products</a>
        <a routerLink="/admin/analytics" class="ss-btn ss-btn-secondary ss-btn-sm">Full Analytics</a>
      </div>
    </div>

    @if (loading) {
      <div class="ss-kpi-grid">
        @for (i of [1,2,3,4,5,6,7,8]; track i) {
          <div class="ss-skeleton" style="height: 102px;"></div>
        }
      </div>
    } @else if (error) {
      <div class="ss-alert ss-alert-error">{{ error }}</div>
    } @else if (data) {
      <div class="ss-kpi-grid">
        <div class="ss-card kpi"><span>Total Products</span><strong>{{ data.totalProducts }}</strong><small>{{ data.activeProducts }} active</small></div>
        <div class="ss-card kpi"><span>Categories</span><strong>{{ data.totalCategories }}</strong><small>Catalog groups</small></div>
        <div class="ss-card kpi"><span>Vendors</span><strong>{{ data.totalVendors }}</strong><small>{{ data.activeVendors }} active</small></div>
        <div class="ss-card kpi"><span>Customers</span><strong>{{ data.totalCustomers }}</strong><small>Registered buyers</small></div>
        <div class="ss-card kpi"><span>Total Orders</span><strong>{{ data.totalOrders }}</strong><small>All-time orders</small></div>
        <div class="ss-card kpi kpi-accent"><span>Total Revenue</span><strong>{{ formatInr(data.totalRevenue) }}</strong><small>Excludes cancelled</small></div>
        <div class="ss-card kpi kpi-warn"><span>Pending Orders</span><strong>{{ data.pendingOrders }}</strong><small>Needs fulfillment</small></div>
        <div class="ss-card kpi kpi-danger"><span>Low / Out of Stock</span><strong>{{ data.lowStockProducts + data.outOfStockProducts }}</strong><small>{{ data.outOfStockProducts }} out of stock</small></div>
      </div>

      <div class="charts-grid">
        <!-- Category-wise Product Distribution -->
        <section class="ss-card chart-card">
          <div class="card-head">
            <h3>Category-wise Products</h3>
            <a routerLink="/admin/categories">Manage</a>
          </div>
          @if (data.productsByCategory.length === 0) {
            <div class="ss-empty">No categories yet.</div>
          } @else {
            <div class="bar-list">
              @for (c of data.productsByCategory; track c.categoryId) {
                <div class="bar-row">
                  <span class="bar-label">{{ c.categoryName }}</span>
                  <div class="bar-track">
                    <div class="bar-fill" [style.width.%]="barWidth(c.productCount, maxCategoryCount)"></div>
                  </div>
                  <strong class="bar-val">{{ c.productCount }}</strong>
                </div>
              }
            </div>
          }
        </section>

        <!-- Order Status Distribution -->
        <section class="ss-card chart-card">
          <div class="card-head">
            <h3>Order Status Distribution</h3>
            <a routerLink="/admin/orders">View Orders</a>
          </div>
          @if (data.ordersByStatus.length === 0) {
            <div class="ss-empty">No orders placed yet.</div>
          } @else {
            <div class="status-visual">
              <svg viewBox="0 0 120 120" class="donut-svg">
                <circle cx="60" cy="60" r="46" fill="none" stroke="#e2e8f0" stroke-width="18"></circle>
                @for (seg of donutSegments; track seg.status) {
                  <circle
                    cx="60" cy="60" r="46" fill="none"
                    [attr.stroke]="seg.color"
                    stroke-width="18"
                    [attr.stroke-dasharray]="seg.dashArray"
                    [attr.stroke-dashoffset]="seg.dashOffset"
                    transform="rotate(-90 60 60)"
                  ></circle>
                }
                <text x="60" y="57" text-anchor="middle" font-size="20" font-weight="800" fill="#0f172a">{{ data.totalOrders }}</text>
                <text x="60" y="72" text-anchor="middle" font-size="10" fill="#64748b">Orders</text>
              </svg>
              <div class="status-legend">
                @for (seg of donutSegments; track seg.status) {
                  <div class="legend-row">
                    <span class="legend-dot" [style.background]="seg.color"></span>
                    <span>{{ seg.status }}</span>
                    <strong>{{ seg.count }}</strong>
                  </div>
                }
              </div>
            </div>
          }
        </section>

        <!-- Top-Selling Products -->
        <section class="ss-card chart-card">
          <div class="card-head">
            <h3>Top-Selling Products</h3>
            <a routerLink="/admin/products">Products</a>
          </div>
          @if (data.topSellingProducts.length === 0) {
            <div class="ss-empty">No order sales data yet.</div>
          } @else {
            <div class="bar-list">
              @for (p of data.topSellingProducts; track p.productId) {
                <div class="bar-row">
                  <span class="bar-label" [title]="p.productName">{{ p.productName }}</span>
                  <div class="bar-track">
                    <div class="bar-fill bar-green" [style.width.%]="barWidth(p.totalQuantity, maxSoldCount)"></div>
                  </div>
                  <strong class="bar-val">{{ p.totalQuantity }} sold</strong>
                </div>
              }
            </div>
          }
        </section>

        <!-- Monthly Orders & Revenue -->
        <section class="ss-card chart-card">
          <div class="card-head">
            <h3>Monthly Orders & Revenue</h3>
            <a routerLink="/admin/analytics">Details</a>
          </div>
          @if (data.monthlyOrders.length === 0) {
            <div class="ss-empty">No monthly data yet.</div>
          } @else {
            <div class="month-bars">
              @for (m of data.monthlyOrders; track m.month) {
                <div class="month-col">
                  <span class="month-val">{{ formatInr(m.revenue) }}</span>
                  <div class="month-bar-wrap">
                    <div class="month-bar" [style.height.%]="barWidth(m.revenue, maxMonthRevenue)"></div>
                  </div>
                  <strong class="month-label">{{ m.month }}</strong>
                  <small>{{ m.orderCount }} orders</small>
                </div>
              }
            </div>
          }
        </section>
      </div>

      <!-- Recent Orders -->
      <section class="ss-card recent-card">
        <div class="card-head">
          <h3>Recent Orders</h3>
          <a routerLink="/admin/orders">View All Orders →</a>
        </div>
        @if (data.recentOrders.length === 0) {
          <div class="ss-empty">No orders found.</div>
        } @else {
          <div class="ss-table-wrap">
            <table class="ss-table">
              <thead>
                <tr>
                  <th>Order #</th>
                  <th>Customer</th>
                  <th>City</th>
                  <th>Vendors</th>
                  <th>Total</th>
                  <th>Status</th>
                  <th>Date</th>
                </tr>
              </thead>
              <tbody>
                @for (o of data.recentOrders; track o.orderId) {
                  <tr>
                    <td><strong>{{ o.orderNumber }}</strong></td>
                    <td>{{ o.customerName }}<br><small style="color:var(--ss-text-muted)">{{ o.customerEmail }}</small></td>
                    <td>{{ o.shippingCity }}</td>
                    <td>{{ o.vendorOrderCount }}</td>
                    <td><strong>{{ formatInr(o.totalAmount) }}</strong></td>
                    <td><span [class]="badge(o.orderStatus)">{{ o.orderStatus }}</span></td>
                    <td>{{ o.createdAt | date:'mediumDate' }}</td>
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
    .kpi-accent strong { color: var(--ss-primary); }
    .kpi-warn strong { color: var(--ss-warning); }
    .kpi-danger strong { color: var(--ss-danger); }

    .charts-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 18px; margin-top: 20px; }
    .chart-card { padding: 20px; }
    .card-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 16px; }
    .card-head h3 { font-size: 16px; font-weight: 700; }
    .card-head a { font-size: 13px; font-weight: 600; color: var(--ss-primary); text-decoration: none; }

    .bar-list { display: flex; flex-direction: column; gap: 10px; }
    .bar-row { display: grid; grid-template-columns: 145px 1fr auto; gap: 10px; align-items: center; font-size: 13px; }
    .bar-label { white-space: nowrap; overflow: hidden; text-overflow: ellipsis; color: var(--ss-text-body); }
    .bar-track { height: 10px; background: #f1f5f9; border-radius: 999px; overflow: hidden; }
    .bar-fill { height: 100%; background: var(--ss-primary); border-radius: 999px; min-width: 4px; }
    .bar-green { background: var(--ss-success); }
    .bar-val { font-size: 12px; color: var(--ss-text); min-width: 44px; text-align: right; }

    .status-visual { display: flex; align-items: center; gap: 24px; flex-wrap: wrap; justify-content: center; }
    .donut-svg { width: 150px; height: 150px; flex-shrink: 0; }
    .status-legend { display: flex; flex-direction: column; gap: 8px; min-width: 150px; }
    .legend-row { display: flex; align-items: center; gap: 8px; font-size: 13px; }
    .legend-dot { width: 10px; height: 10px; border-radius: 50%; flex-shrink: 0; }
    .legend-row strong { margin-left: auto; }

    .month-bars { display: flex; gap: 16px; align-items: flex-end; justify-content: center; min-height: 180px; }
    .month-col { display: flex; flex-direction: column; align-items: center; gap: 4px; flex: 1; max-width: 120px; }
    .month-val { font-size: 11px; font-weight: 600; color: var(--ss-text); }
    .month-bar-wrap { width: 100%; max-width: 56px; height: 120px; background: #f1f5f9; border-radius: 8px; display: flex; align-items: flex-end; overflow: hidden; }
    .month-bar { width: 100%; background: var(--ss-primary); border-radius: 8px 8px 0 0; min-height: 8px; }
    .month-label { font-size: 12px; }
    .month-col small { font-size: 11px; color: var(--ss-text-muted); }

    .recent-card { padding: 20px; margin-top: 20px; }

    @media (max-width: 960px) {
      .charts-grid { grid-template-columns: 1fr; }
    }
    @media (max-width: 520px) {
      .bar-row { grid-template-columns: 105px 1fr auto; }
    }
  `]
})
export class AdminDashboardComponent implements OnInit {
  private readonly api = inject(DashboardApiService);
  private readonly cdr = inject(ChangeDetectorRef);

  data: AdminDashboard | null = null;
  loading = true;
  error = '';
  maxCategoryCount = 1;
  maxSoldCount = 1;
  maxMonthRevenue = 1;
  donutSegments: Array<{ status: string; count: number; color: string; dashArray: string; dashOffset: number }> = [];

  readonly formatInr = formatInr;
  readonly badge = statusBadgeClass;

  private readonly palette: Record<string, string> = {
    DELIVERED: '#059669',
    SHIPPED: '#0284c7',
    PROCESSING: '#7c3aed',
    CONFIRMED: '#2563eb',
    PENDING: '#d97706',
    CANCELLED: '#dc2626'
  };

  ngOnInit(): void {
    this.api.getAdminDashboard().subscribe({
      next: (res) => {
        this.data = res;
        this.maxCategoryCount = Math.max(1, ...res.productsByCategory.map(c => c.productCount));
        this.maxSoldCount = Math.max(1, ...res.topSellingProducts.map(p => p.totalQuantity));
        this.maxMonthRevenue = Math.max(1, ...res.monthlyOrders.map(m => Number(m.revenue)));
        this.buildDonut(res);
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.error = 'Unable to load admin dashboard metrics. Make sure the backend is running.';
        this.loading = false;
        this.cdr.markForCheck();
      }
    });
  }

  barWidth(value: number, max: number): number {
    return max > 0 ? Math.max(4, Math.round((Number(value) / max) * 100)) : 0;
  }

  private buildDonut(res: AdminDashboard): void {
    const circ = 2 * Math.PI * 46;
    const total = res.totalOrders || 1;
    let offset = 0;
    this.donutSegments = res.ordersByStatus.map(s => {
      const segLen = (s.count / total) * circ;
      const item = {
        status: s.status,
        count: s.count,
        color: this.palette[s.status] || '#64748b',
        dashArray: `${segLen} ${circ - segLen}`,
        dashOffset: -offset
      };
      offset += segLen;
      return item;
    });
  }
}
