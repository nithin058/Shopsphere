import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { CustomerSummary, DashboardApiService } from '../../../core/services/dashboard-api.service';
import { OrderService } from '../../orders/order';
import { Order } from '../../orders/order.model';
import { formatInr, statusBadgeClass } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-admin-customers',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>Customer Management</h1>
        <p>{{ customers.length }} users registered in ShopSphere</p>
      </div>
      <div class="search-bar">
        <input type="search" class="ss-input" [(ngModel)]="search" (keyup.enter)="load()" placeholder="Search name or email..." />
        <button type="button" class="ss-btn ss-btn-primary ss-btn-sm" (click)="load()">Search</button>
      </div>
    </div>

    <div class="ss-card table-card">
      @if (loading) {
        <div class="ss-skeleton" style="height: 220px; margin: 16px;"></div>
      } @else if (customers.length === 0) {
        <div class="ss-empty">No customers found.</div>
      } @else {
        <div class="ss-table-wrap">
          <table class="ss-table">
            <thead>
              <tr>
                <th>ID</th>
                <th>Name</th>
                <th>Email</th>
                <th>Role</th>
                <th>Orders</th>
                <th>Total Spent</th>
                <th>Status</th>
                <th>Joined</th>
                <th>History</th>
              </tr>
            </thead>
            <tbody>
              @for (c of customers; track c.id) {
                <tr>
                  <td>#{{ c.id }}</td>
                  <td><strong>{{ c.fullName }}</strong></td>
                  <td>{{ c.email }}</td>
                  <td><span class="ss-badge" [class.ss-badge-purple]="c.role === 'ADMIN'" [class.ss-badge-neutral]="c.role === 'CUSTOMER'">{{ c.role }}</span></td>
                  <td>{{ c.orderCount }}</td>
                  <td><strong>{{ formatInr(c.totalSpent) }}</strong></td>
                  <td><span class="ss-badge" [class.ss-badge-success]="c.active" [class.ss-badge-danger]="!c.active">{{ c.active ? 'Active' : 'Inactive' }}</span></td>
                  <td>{{ c.createdAt | date:'mediumDate' }}</td>
                  <td>
                    <button type="button" class="ss-btn ss-btn-secondary ss-btn-sm" (click)="viewOrders(c)">
                      {{ selectedCustomer?.id === c.id ? 'Hide' : 'Orders' }}
                    </button>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>

    @if (selectedCustomer) {
      <section class="ss-card history-card">
        <h3>Order History — {{ selectedCustomer.fullName }}</h3>
        @if (ordersLoading) {
          <div class="ss-skeleton" style="height: 100px; margin-top: 12px;"></div>
        } @else if (customerOrders.length === 0) {
          <div class="ss-empty">No orders placed by this customer yet.</div>
        } @else {
          <div class="ss-table-wrap" style="margin-top: 12px;">
            <table class="ss-table">
              <thead>
                <tr>
                  <th>Order #</th>
                  <th>Total</th>
                  <th>Order Status</th>
                  <th>Payment</th>
                  <th>Date</th>
                </tr>
              </thead>
              <tbody>
                @for (o of customerOrders; track o.orderId) {
                  <tr>
                    <td><strong>{{ o.orderNumber }}</strong></td>
                    <td>{{ formatInr(o.totalAmount) }}</td>
                    <td><span [class]="badge(o.orderStatus)">{{ o.orderStatus }}</span></td>
                    <td><span [class]="badge(o.paymentStatus)">{{ o.paymentStatus }}</span></td>
                    <td>{{ o.createdAt | date:'medium' }}</td>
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
    .search-bar { display: flex; gap: 8px; }
    .table-card { overflow: hidden; }
    .history-card { padding: 20px; margin-top: 20px; }
  `]
})
export class AdminCustomersComponent implements OnInit {
  private readonly api = inject(DashboardApiService);
  private readonly orderService = inject(OrderService);
  private readonly cdr = inject(ChangeDetectorRef);

  customers: CustomerSummary[] = [];
  selectedCustomer: CustomerSummary | null = null;
  customerOrders: Order[] = [];
  search = '';
  loading = true;
  ordersLoading = false;

  readonly formatInr = formatInr;
  readonly badge = statusBadgeClass;

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.api.getCustomers(this.search).subscribe({
      next: (list) => {
        this.customers = list;
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.cdr.markForCheck();
      }
    });
  }

  viewOrders(c: CustomerSummary): void {
    if (this.selectedCustomer?.id === c.id) {
      this.selectedCustomer = null;
      this.customerOrders = [];
      return;
    }
    this.selectedCustomer = c;
    this.ordersLoading = true;
    this.orderService.getOrderHistory(c.id, 0, 20).subscribe({
      next: (page) => {
        this.customerOrders = page.content;
        this.ordersLoading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.ordersLoading = false;
        this.cdr.markForCheck();
      }
    });
  }
}
