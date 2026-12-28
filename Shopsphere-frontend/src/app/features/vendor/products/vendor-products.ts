import { Component, effect, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { DemoVendorService } from '../../../core/services/demo-vendor.service';
import { ProductService } from '../../products/product';
import { Product } from '../../products/product.model';
import { CategoryService } from '../../categories/category';
import { Category } from '../../categories/category.model';
import { optimizeCloudinaryUrl } from '../../../shared/utils/cloudinary-url';
import { formatInr, statusBadgeClass } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-vendor-products',
  standalone: true,
  imports: [CommonModule, FormsModule],
  template: `
    <div class="ss-page-head">
      <div>
        <h1>My Products</h1>
        <p>Products listed under <strong>{{ demoVendor.selectedVendor()?.businessName }}</strong></p>
      </div>
    </div>

    @if (message) {
      <div class="ss-alert" [class.ss-alert-success]="!isError" [class.ss-alert-error]="isError">{{ message }}</div>
    }

    <!-- Add / Edit Form -->
    <section class="ss-card form-card">
      <h3>{{ editingId ? 'Edit Product' : 'Add New Product' }}</h3>
      <div class="form-grid">
        <div class="field"><label>Product Name</label><input class="ss-input" [(ngModel)]="form.name" placeholder="Product name" /></div>
        <div class="field"><label>SKU</label><input class="ss-input" [(ngModel)]="form.sku" placeholder="SS-XXX-001" /></div>
        <div class="field">
          <label>Category</label>
          <select class="ss-select" [(ngModel)]="form.categoryId">
            <option [ngValue]="0">Select Category</option>
            @for (c of categories; track c.id) {
              <option [ngValue]="c.id">{{ c.name }}</option>
            }
          </select>
        </div>
        <div class="field"><label>Price (₹)</label><input type="number" class="ss-input" [(ngModel)]="form.price" min="0.01" step="0.01" /></div>
        <div class="field full"><label>Description</label><textarea class="ss-input" [(ngModel)]="form.description" rows="2" placeholder="Describe your product"></textarea></div>
      </div>
      <div class="form-actions">
        <button type="button" class="ss-btn ss-btn-primary ss-btn-sm" [disabled]="saving" (click)="saveProduct()">
          {{ saving ? 'Saving...' : (editingId ? 'Update Product' : 'Create Product') }}
        </button>
        @if (editingId) {
          <button type="button" class="ss-btn ss-btn-secondary ss-btn-sm" (click)="resetForm()">Cancel</button>
        }
      </div>
    </section>

    <div class="ss-card">
      @if (loading) {
        <div class="ss-skeleton" style="height: 220px; margin: 16px;"></div>
      } @else if (products.length === 0) {
        <div class="ss-empty">No products listed for this vendor yet.</div>
      } @else {
        <div class="ss-table-wrap">
          <table class="ss-table">
            <thead>
              <tr>
                <th>Image</th>
                <th>Product</th>
                <th>SKU</th>
                <th>Category</th>
                <th>Price</th>
                <th>Status</th>
                <th>Actions</th>
              </tr>
            </thead>
            <tbody>
              @for (p of products; track p.id) {
                <tr>
                  <td>
                    @if (thumbs[p.id]) {
                      <img [src]="optImg(thumbs[p.id])" [alt]="p.name" width="52" height="52" loading="lazy" class="vp-thumb" />
                    } @else {
                      <div class="vp-thumb vp-empty">No Img</div>
                    }
                  </td>
                  <td><strong>{{ p.name }}</strong></td>
                  <td><code>{{ p.sku }}</code></td>
                  <td>{{ p.categoryName }}</td>
                  <td><strong>{{ formatInr(p.price) }}</strong></td>
                  <td><span [class]="badge(p.status)">{{ p.status }}</span></td>
                  <td>
                    <div class="vp-actions">
                      <button type="button" class="ss-btn ss-btn-secondary ss-btn-sm" (click)="edit(p)">Edit</button>
                      <label class="ss-btn ss-btn-secondary ss-btn-sm" style="cursor:pointer;">
                        Upload Img
                        <input type="file" accept="image/jpeg,image/png,image/webp" hidden (change)="uploadImage(p, $event)" />
                      </label>
                      <button type="button" class="ss-btn ss-btn-danger ss-btn-sm" (click)="remove(p)">Delete</button>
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
    .form-card { padding: 20px; margin-bottom: 20px; }
    .form-card h3 { font-size: 16px; margin-bottom: 14px; }
    .form-grid { display: grid; grid-template-columns: repeat(2, 1fr); gap: 12px; }
    .field { display: flex; flex-direction: column; gap: 5px; }
    .field label { font-size: 12px; font-weight: 600; color: var(--ss-text-muted); }
    .field.full { grid-column: 1 / -1; }
    .form-actions { display: flex; gap: 8px; margin-top: 14px; }
    .vp-thumb { width: 52px; height: 52px; object-fit: contain; border-radius: 8px; border: 1px solid var(--ss-border); background: #fff; padding: 2px; }
    .vp-empty { display: inline-flex; align-items: center; justify-content: center; font-size: 10px; color: var(--ss-text-muted); }
    .vp-actions { display: flex; gap: 6px; flex-wrap: nowrap; }
    @media (max-width: 700px) { .form-grid { grid-template-columns: 1fr; } }
  `]
})
export class VendorProductsComponent {
  readonly demoVendor = inject(DemoVendorService);
  private readonly productService = inject(ProductService);
  private readonly categoryService = inject(CategoryService);
  private readonly cdr = inject(ChangeDetectorRef);

  products: Product[] = [];
  categories: Category[] = [];
  thumbs: Record<number, string> = {};
  loading = false;
  saving = false;
  editingId: number | null = null;
  message = '';
  isError = false;

  form = { name: '', sku: '', categoryId: 0, price: 0, description: '' };
  readonly formatInr = formatInr;
  readonly badge = statusBadgeClass;

  constructor() {
    this.categoryService.getAll().subscribe({
      next: (list) => { this.categories = list.filter(c => c.active); this.cdr.markForCheck(); }
    });

    effect(() => {
      const vid = this.demoVendor.selectedVendorId();
      if (vid != null) {
        this.resetForm();
        this.load(vid);
      }
    });
  }

  private load(vendorId: number): void {
    this.loading = true;
    this.cdr.markForCheck();
    this.productService.getAll(0, 50, 'createdAt', 'desc', '', vendorId).subscribe({
      next: (page) => {
        this.products = page.content;
        this.loading = false;
        const ids = this.products.map(p => p.id);
        if (ids.length > 0) {
          this.productService.getProductThumbnails(ids).subscribe({
            next: (list) => {
              const m: Record<number, string> = {};
              list.forEach(t => m[t.productId] = t.imageUrl);
              this.thumbs = m;
              this.cdr.markForCheck();
            }
          });
        }
        this.cdr.markForCheck();
      },
      error: () => { this.loading = false; this.cdr.markForCheck(); }
    });
  }

  saveProduct(): void {
    const vid = this.demoVendor.selectedVendorId();
    if (!vid || !this.form.name.trim() || !this.form.sku.trim() || !this.form.categoryId || this.form.price <= 0) {
      this.isError = true;
      this.message = 'Fill name, SKU, category, and a positive price.';
      return;
    }

    this.saving = true;
    const payload = { ...this.form, vendorId: vid };
    const req = this.editingId
      ? this.productService.update(this.editingId, payload)
      : this.productService.create(payload);

    req.subscribe({
      next: () => {
        this.saving = false;
        this.isError = false;
        this.message = this.editingId ? 'Product updated.' : 'Product created.';
        this.resetForm();
        this.load(vid);
      },
      error: (err) => {
        this.saving = false;
        this.isError = true;
        this.message = err.error?.detail || 'Unable to save product.';
        this.cdr.markForCheck();
      }
    });
  }

  edit(p: Product): void {
    this.editingId = p.id;
    this.form = { name: p.name, sku: p.sku, categoryId: p.categoryId, price: p.price, description: p.description ?? '' };
  }

  remove(p: Product): void {
    const vid = this.demoVendor.selectedVendorId();
    if (!vid || !confirm(`Delete "${p.name}"?`)) return;
    this.productService.delete(p.id).subscribe({
      next: () => { this.isError = false; this.message = 'Product deleted.'; this.load(vid); },
      error: (err) => { this.isError = true; this.message = err.error?.detail || 'Unable to delete product.'; this.cdr.markForCheck(); }
    });
  }

  uploadImage(p: Product, event: Event): void {
    const input = event.target as HTMLInputElement;
    const file = input.files?.[0];
    if (!file) return;
    this.productService.uploadProductImage(p.id, file).subscribe({
      next: (img) => {
        this.isError = false;
        this.message = `Uploaded image for "${p.name}".`;
        this.thumbs = { ...this.thumbs, [p.id]: img.imageUrl };
        input.value = '';
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.isError = true;
        this.message = err.error?.detail || 'Image upload failed.';
        input.value = '';
        this.cdr.markForCheck();
      }
    });
  }

  resetForm(): void {
    this.editingId = null;
    this.form = { name: '', sku: '', categoryId: 0, price: 0, description: '' };
  }

  optImg(url: string): string {
    return optimizeCloudinaryUrl(url, 110, 110);
  }
}
