import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DashboardApiService, InventorySummary } from '../../../core/services/dashboard-api.service';
import { InventoryService } from '../../inventory/inventory';

@Component({
  selector: 'app-admin-inventory',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>Inventory Management</h1>
        <p>Monitor stock levels across all products and adjust quantities safely</p>
      </div>
      <div class="filters-row">
        <input type="search" class="ss-input" [(ngModel)]="search" placeholder="Filter by name, SKU, vendor..." />
        <select class="ss-select" [(ngModel)]="stockFilter" (ngModelChange)="load()">
          <option value="ALL">All Products</option>
          <option value="LOW">Low Stock Only</option>
          <option value="OUT">Out of Stock Only</option>
          <option value="ALERT">All Alerts (Low + Out)</option>
        </select>
      </div>
    </div>

    @if (message) {
      <div class="ss-alert" [class.ss-alert-success]="!isError" [class.ss-alert-error]="isError">{{ message }}</div>
    }

    <div class="ss-card">
      @if (loading) {
        <div class="ss-skeleton" style="height: 260px; margin: 16px;"></div>
      } @else if (filteredItems.length === 0) {
        <div class="ss-empty">No inventory items match your filter.</div>
      } @else {
        <div class="ss-table-wrap">
          <table class="ss-table">
            <thead>
              <tr>
                <th>Product</th>
                <th>SKU</th>
                <th>Vendor</th>
                <th>Category</th>
                <th>Available</th>
                <th>Threshold</th>
                <th>Status</th>
                <th>Quick Update</th>
              </tr>
            </thead>
            <tbody>
              @for (item of filteredItems; track item.id) {
                <tr>
                  <td><strong>{{ item.productName }}</strong></td>
                  <td><code>{{ item.sku }}</code></td>
                  <td>{{ item.vendorName }}</td>
                  <td>{{ item.categoryName }}</td>
                  <td><strong>{{ item.availableQuantity }}</strong></td>
                  <td>{{ item.lowStockThreshold }}</td>
                  <td>
                    @if (item.outOfStock) {
                      <span class="ss-badge ss-badge-danger">Out of Stock</span>
                    } @else if (item.lowStock) {
                      <span class="ss-badge ss-badge-warning">Low Stock</span>
                    } @else {
                      <span class="ss-badge ss-badge-success">In Stock</span>
                    }
                  </td>
                  <td>
                    <div class="adj-row">
                      <input type="number" class="ss-input qty-in" [(ngModel)]="editQty[item.productId]" min="0" />
                      <button type="button" class="ss-btn ss-btn-primary ss-btn-sm" (click)="saveStock(item)">Save</button>
                    </div>
                  </td>
                </tr>
              }
            </tbody>
          </table>
        </div>
      }
    </div>
  `,
  styles: [`
    .filters-row { display: flex; gap: 8px; flex-wrap: wrap; }
    .adj-row { display: flex; gap: 6px; align-items: center; }
    .qty-in { width: 76px; padding: 5px 8px; }
  `]
})
export class AdminInventoryComponent implements OnInit {
  private readonly api = inject(DashboardApiService);
  private readonly inventoryService = inject(InventoryService);
  private readonly cdr = inject(ChangeDetectorRef);

  items: InventorySummary[] = [];
  editQty: Record<number, number> = {};
  stockFilter = 'ALL';
  search = '';
  loading = true;
  message = '';
  isError = false;

  get filteredItems(): InventorySummary[] {
    const q = this.search.trim().toLowerCase();
    if (!q) return this.items;
    return this.items.filter(i =>
      i.productName.toLowerCase().includes(q) ||
      i.sku.toLowerCase().includes(q) ||
      i.vendorName.toLowerCase().includes(q) ||
      i.categoryName.toLowerCase().includes(q)
    );
  }

  ngOnInit(): void {
    this.load();
  }

  load(): void {
    this.loading = true;
    this.api.getInventoryList(undefined, this.stockFilter).subscribe({
      next: (list) => {
        this.items = list;
        const m: Record<number, number> = {};
        list.forEach(i => m[i.productId] = i.availableQuantity);
        this.editQty = m;
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.isError = true;
        this.message = 'Unable to load inventory overview.';
        this.cdr.markForCheck();
      }
    });
  }

  saveStock(item: InventorySummary): void {
    const qty = Number(this.editQty[item.productId]);
    if (!Number.isInteger(qty) || qty < 0) {
      this.isError = true;
      this.message = 'Stock quantity must be a non-negative whole number.';
      return;
    }

    this.inventoryService.updateInventory(item.productId, {
      availableQuantity: qty,
      lowStockThreshold: item.lowStockThreshold
    }).subscribe({
      next: (res) => {
        this.isError = false;
        this.message = `Updated stock for "${item.productName}" to ${res.availableQuantity}.`;
        this.load();
      },
      error: (err) => {
        this.isError = true;
        this.message = err.error?.detail || 'Unable to update stock.';
        this.cdr.markForCheck();
      }
    });
  }
}
