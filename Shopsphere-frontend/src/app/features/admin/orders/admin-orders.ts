import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { AdminOrderSummary, DashboardApiService } from '../../../core/services/dashboard-api.service';
import { OrderStatus } from '../../orders/order.model';
import { formatInr, statusBadgeClass } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-admin-orders',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>Order Management</h1>
        <p>{{ totalElements }} total orders across all vendors</p>
      </div>
      <div class="filters-row">
        <input type="search" class="ss-input" [(ngModel)]="search" (keyup.enter)="load()" placeholder="Order #, customer, city..." />
        <select class="ss-select" [(ngModel)]="statusFilter" (ngModelChange)="load()">
          <option value="">All Statuses</option>
          @for (s of statuses; track s) {
            <option [value]="s">{{ s }}</option>
          }
        </select>
        <button type="button" class="ss-btn ss-btn-primary ss-btn-sm" (click)="load()">Apply</button>
      </div>
    </div>

    @if (message) {
      <div class="ss-alert" [class.ss-alert-success]="!isError" [class.ss-alert-error]="isError">{{ message }}</div>
    }

    <div class="ss-card">
      @if (loading) {
        <div class="ss-skeleton" style="height: 260px; margin: 16px;"></div>
      } @else if (orders.length === 0) {
        <div class="ss-empty">No orders match the current filter.</div>
      } @else {
        <div class="ss-table-wrap">
          <table class="ss-table">
            <thead>
              <tr>
                <th>Order #</th>
                <th>Customer</th>
                <th>City</th>
                <th>Total</th>
                <th>Payment</th>
                <th>Status</th>
                <th>Date</th>
                <th>Details</th>
              </tr>
            </thead>
            <tbody>
              @for (o of orders; track o.orderId) {
                <tr>
                  <td><strong>{{ o.orderNumber }}</strong></td>
                  <td>{{ o.customerName }}<br><small style="color:var(--ss-text-muted)">{{ o.customerEmail }}</small></td>
                  <td>{{ o.shippingCity }}</td>
                  <td><strong>{{ formatInr(o.totalAmount) }}</strong></td>
                  <td><span [class]="badge(o.paymentStatus)">{{ o.paymentStatus }}</span></td>
                  <td>
                    <select class="ss-select status-sel" [ngModel]="o.orderStatus" (ngModelChange)="changeStatus(o, $event)">
                      @for (s of statuses; track s) {
                        <option [value]="s">{{ s }}</option>
                      }
                    </select>
                  </td>
                  <td>{{ o.createdAt | date:'mediumDate' }}</td>
                  <td>
                    <button type="button" class="ss-btn ss-btn-secondary ss-btn-sm" (click)="toggle(o.orderId)">
                      {{ expandedId === o.orderId ? 'Hide' : 'View' }}
                    </button>
                  </td>
                </tr>
                @if (expandedId === o.orderId) {
                  <tr class="expand-row">
                    <td colspan="8">
                      <div class="vo-wrap">
                        @for (vo of o.vendorOrders; track vo.vendorOrderId) {
                          <div class="vo-card">
                            <div class="vo-head">
                              <strong>{{ vo.vendorName }}</strong>
                              <span [class]="badge(vo.status)">{{ vo.status }}</span>
                              <span class="vo-sub">{{ formatInr(vo.subtotal) }}</span>
                            </div>
                            <ul class="vo-items">
                              @for (it of vo.items; track it.orderItemId) {
                                <li>
                                  <span>{{ it.productName }} (<code>{{ it.sku }}</code>)</span>
                                  <span>{{ it.quantity }} × {{ formatInr(it.unitPrice) }} = <strong>{{ formatInr(it.lineTotal) }}</strong></span>
                                </li>
                              }
                            </ul>
                          </div>
                        }
                      </div>
                    </td>
                  </tr>
                }
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `,
  styles: [`
    .filters-row { display: flex; gap: 8px; flex-wrap: wrap; }
    .status-sel { padding: 5px 8px; font-size: 12px; font-weight: 600; }
    .expand-row td { background: #f8fafc; padding: 14px 20px; }
    .vo-wrap { display: flex; flex-direction: column; gap: 10px; }
    .vo-card { background: #fff; border: 1px solid var(--ss-border); border-radius: 10px; padding: 12px 16px; }
    .vo-head { display: flex; align-items: center; gap: 10px; margin-bottom: 8px; }
    .vo-sub { margin-left: auto; font-weight: 700; }
    .vo-items { list-style: none; padding: 0; margin: 0; display: flex; flex-direction: column; gap: 6px; font-size: 13px; }
    .vo-items li { display: flex; justify-content: space-between; gap: 12px; flex-wrap: wrap; }
  `]
})
export class AdminOrdersComponent implements OnInit {
  private readonly api = inject(DashboardApiService);
  private readonly cdr = inject(ChangeDetectorRef);

  readonly statuses: OrderStatus[] = ['PENDING', 'CONFIRMED', 'PROCESSING', 'SHIPPED', 'DELIVERED', 'CANCELLED'];
  orders: AdminOrderSummary[] = [];
  totalElements = 0;
  statusFilter = '';
  search = '';
  expandedId: number | null = null;
  loading = true;
  message = '';
  isError = false;

  readonly formatInr = formatInr;
  readonly badge = statusBadgeClass;

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.api.getAdminOrders(0, 50, this.statusFilter, this.search).subscribe({
      next: (page) => {
        this.orders = page.content;
        this.totalElements = page.page.totalElements;
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.isError = true;
        this.message = 'Unable to load orders.';
        this.cdr.markForCheck();
      }
    });
  }

  toggle(orderId: number): void {
    this.expandedId = this.expandedId === orderId ? null : orderId;
  }

  changeStatus(order: AdminOrderSummary, next: OrderStatus): void {
    if (order.orderStatus === next) return;
    this.api.updateOrderStatus(order.orderId, next).subscribe({
      next: (updated) => {
        this.orders = this.orders.map(o => o.orderId === updated.orderId ? updated : o);
        this.isError = false;
        this.message = `Order ${updated.orderNumber} status updated to ${updated.orderStatus}.`;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isError = true;
        this.message = err.error?.detail || 'Unable to update order status.';
        this.cdr.markForCheck();
      }
    });
  }
}
