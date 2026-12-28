import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { ProductService } from '../../products/product';
import { Product, ProductImage } from '../../products/product.model';
import { InventoryService } from '../../inventory/inventory';
import { Inventory } from '../../inventory/inventory.model';
import { CartStateService } from '../../../core/services/cart-state.service';
import { optimizeCloudinaryUrl } from '../../../shared/utils/cloudinary-url';
import { formatInr } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-product-details',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="sf-container pd-wrap">
      <div class="pd-breadcrumb">
        <a routerLink="/">Home</a> / <a routerLink="/shop">Shop</a>
        @if (product) { / <a [routerLink]="['/shop']" [queryParams]="{ categoryId: product.categoryId }">{{ product.categoryName }}</a> / <span>{{ product.name }}</span> }
      </div>

      @if (loading) {
        <div class="pd-grid">
          <div class="ss-skeleton" style="height: 400px;"></div>
          <div class="ss-skeleton" style="height: 400px;"></div>
        </div>
      } @else if (!product) {
        <div class="ss-card ss-empty">
          <p>Product not found.</p>
          <a routerLink="/shop" class="ss-btn ss-btn-primary ss-btn-sm">Back to Shop</a>
        </div>
      } @else {
        <div class="pd-grid ss-card">
          <div class="pd-gallery">
            <div class="pd-main-img">
              @if (activeImage) {
                <img [src]="optImg(activeImage, 700)" [alt]="product.name" width="460" height="400" decoding="async" />
              } @else {
                <div class="img-fallback">No Product Image</div>
              }
            </div>
            @if (images.length > 1) {
              <div class="pd-thumbs">
                @for (img of images; track img.id) {
                  <button type="button" [class.active]="activeImage === img.imageUrl" (click)="activeImage = img.imageUrl">
                    <img [src]="optImg(img.imageUrl, 120)" [alt]="product.name" width="64" height="64" loading="lazy" />
                  </button>
                }
              </div>
            }
          </div>

          <div class="pd-info">
            <span class="pd-cat">{{ product.categoryName }}</span>
            <h1>{{ product.name }}</h1>
            <p class="pd-vendor">Sold by <strong>{{ product.vendorName }}</strong> · SKU: <code>{{ product.sku }}</code></p>

            <div class="pd-price">{{ formatInr(product.price) }}</div>

            <div class="pd-stock">
              @if (!inventory) {
                <span class="ss-badge ss-badge-neutral">Stock status unavailable</span>
              } @else if (inventory.availableQuantity === 0) {
                <span class="ss-badge ss-badge-danger">Out of Stock</span>
              } @else if (inventory.lowStock) {
                <span class="ss-badge ss-badge-warning">Low Stock — Only {{ inventory.availableQuantity }} left</span>
              } @else {
                <span class="ss-badge ss-badge-success">In Stock ({{ inventory.availableQuantity }} available)</span>
              }
            </div>

            <p class="pd-desc">{{ product.description || 'No description provided for this product.' }}</p>

            @if (message) {
              <div class="ss-alert" [class.ss-alert-success]="!isError" [class.ss-alert-error]="isError">{{ message }}</div>
            }

            <div class="pd-buy-row">
              <div class="pd-qty">
                <button type="button" (click)="changeQty(-1)" [disabled]="quantity <= 1">−</button>
                <input type="number" [(ngModel)]="quantity" min="1" [max]="inventory?.availableQuantity || 99" />
                <button type="button" (click)="changeQty(1)">+</button>
              </div>
              <button
                type="button"
                class="ss-btn ss-btn-primary pd-add-btn"
                [disabled]="adding || inventory?.availableQuantity === 0"
                (click)="addToCart()"
              >
                {{ adding ? 'Adding...' : (inventory?.availableQuantity === 0 ? 'Out of Stock' : 'Add to Cart') }}
              </button>
              <a routerLink="/cart" class="ss-btn ss-btn-secondary">Go to Cart</a>
            </div>
          </div>
        </div>

        @if (related.length > 0) {
          <section class="pd-related">
            <h2>Related Products</h2>
            <div class="rel-grid">
              @for (item of related; track item.id) {
                <a [routerLink]="['/products', item.id]" class="rel-card ss-card">
                  <div class="rel-img">
                    @if (relatedThumbs[item.id]) {
                      <img [src]="optImg(relatedThumbs[item.id], 260)" [alt]="item.name" width="160" height="140" loading="lazy" />
                    }
                  </div>
                  <strong>{{ item.name }}</strong>
                  <span>{{ formatInr(item.price) }}</span>
                </a>
              }
            </div>
          </section>
        }
      }
    </div>
  `,
  styles: [`
    .sf-container { max-width: 1280px; margin: 0 auto; padding: 24px 20px; }
    .pd-breadcrumb { font-size: 13px; color: var(--ss-text-muted); margin-bottom: 18px; }
    .pd-breadcrumb a { text-decoration: none; color: var(--ss-primary); }
    .pd-grid { display: grid; grid-template-columns: 1fr 1.1fr; gap: 36px; padding: 28px; }

    .pd-gallery { display: flex; flex-direction: column; gap: 12px; }
    .pd-main-img { background: #fff; border: 1px solid var(--ss-border); border-radius: 12px; height: 390px; display: flex; align-items: center; justify-content: center; padding: 20px; }
    .pd-main-img img { max-height: 350px; width: auto; object-fit: contain; }
    .pd-thumbs { display: flex; gap: 10px; flex-wrap: wrap; }
    .pd-thumbs button { border: 2px solid var(--ss-border); background: #fff; border-radius: 8px; padding: 4px; cursor: pointer; }
    .pd-thumbs button.active { border-color: var(--ss-primary); }

    .pd-info { display: flex; flex-direction: column; gap: 14px; }
    .pd-cat { font-size: 12px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.06em; color: var(--ss-primary); }
    .pd-info h1 { font-size: 28px; font-weight: 800; }
    .pd-vendor { font-size: 14px; color: var(--ss-text-muted); margin: 0; }
    .pd-price { font-size: 30px; font-weight: 800; color: var(--ss-text); }
    .pd-desc { font-size: 15px; line-height: 1.65; color: var(--ss-text-body); margin: 4px 0; }

    .pd-buy-row { display: flex; align-items: center; gap: 12px; flex-wrap: wrap; margin-top: 8px; }
    .pd-qty { display: inline-flex; border: 1px solid var(--ss-border-strong); border-radius: 8px; overflow: hidden; }
    .pd-qty button { width: 38px; height: 42px; border: none; background: #f8fafc; font-size: 18px; cursor: pointer; }
    .pd-qty input { width: 54px; text-align: center; border: none; font-size: 15px; font-weight: 600; outline: none; }
    .pd-add-btn { height: 42px; padding: 0 24px; }

    .pd-related { margin-top: 44px; }
    .pd-related h2 { font-size: 22px; margin-bottom: 18px; }
    .rel-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(210px, 1fr)); gap: 16px; }
    .rel-card { padding: 14px; text-decoration: none; display: flex; flex-direction: column; gap: 8px; }
    .rel-img { height: 150px; display: flex; align-items: center; justify-content: center; background: #fff; }
    .rel-img img { max-height: 140px; width: auto; object-fit: contain; }
    .rel-card strong { font-size: 14px; color: var(--ss-text); }
    .rel-card span { font-size: 15px; font-weight: 700; color: var(--ss-primary); }

    @media (max-width: 820px) {
      .pd-grid { grid-template-columns: 1fr; padding: 18px; gap: 22px; }
      .pd-main-img { height: 280px; }
    }
  `]
})
export class ProductDetailsComponent implements OnInit {
  private readonly route = inject(ActivatedRoute);
  private readonly productService = inject(ProductService);
  private readonly inventoryService = inject(InventoryService);
  private readonly cartState = inject(CartStateService);
  private readonly cdr = inject(ChangeDetectorRef);

  product: Product | null = null;
  images: ProductImage[] = [];
  activeImage: string | null = null;
  inventory: Inventory | null = null;
  related: Product[] = [];
  relatedThumbs: Record<number, string> = {};

  quantity = 1;
  loading = true;
  adding = false;
  message = '';
  isError = false;
  readonly formatInr = formatInr;

  ngOnInit(): void {
    this.route.params.subscribe(params => {
      const id = Number(params['id']);
      if (id) this.loadProduct(id);
    });
  }

  private loadProduct(id: number): void {
    this.loading = true;
    this.product = null;
    this.images = [];
    this.activeImage = null;
    this.inventory = null;
    this.related = [];
    this.quantity = 1;
    this.message = '';
    this.cdr.markForCheck();

    forkJoin({
      product: this.productService.getById(id),
      images: this.productService.getProductImages(id)
    }).subscribe({
      next: ({ product, images }) => {
        this.product = product;
        this.images = images;
        this.activeImage = images[0]?.imageUrl ?? null;
        this.loading = false;
        this.cdr.markForCheck();

        this.inventoryService.getInventory(id).subscribe({
          next: (inv) => { this.inventory = inv; this.cdr.markForCheck(); },
          error: () => { this.inventory = null; this.cdr.markForCheck(); }
        });

        this.productService.getAll(0, 5, 'createdAt', 'desc', '', undefined, product.categoryId, 'ACTIVE').subscribe({
          next: (page) => {
            this.related = page.content.filter(p => p.id !== id).slice(0, 4);
            const relIds = this.related.map(p => p.id);
            if (relIds.length > 0) {
              this.productService.getProductThumbnails(relIds).subscribe({
                next: (thumbs) => {
                  const m: Record<number, string> = {};
                  thumbs.forEach(t => m[t.productId] = t.imageUrl);
                  this.relatedThumbs = m;
                  this.cdr.markForCheck();
                }
              });
            }
            this.cdr.markForCheck();
          }
        });
      },
      error: () => {
        this.loading = false;
        this.cdr.markForCheck();
      }
    });
  }

  changeQty(delta: number): void {
    const next = this.quantity + delta;
    if (next < 1) return;
    if (this.inventory && next > this.inventory.availableQuantity) return;
    this.quantity = next;
  }

  optImg(url: string, size: number): string {
    return optimizeCloudinaryUrl(url, size, size);
  }

  addToCart(): void {
    if (!this.product) return;
    this.adding = true;
    this.message = '';
    this.isError = false;
    this.cartState.addItem(this.product.id, this.quantity).subscribe({
      next: () => {
        this.adding = false;
        this.message = `Added ${this.quantity} × "${this.product!.name}" to your cart.`;
        this.cdr.markForCheck();
      },
      error: (err) => {
        this.adding = false;
        this.isError = true;
        this.message = err.error?.detail || err.error?.message || 'Unable to add item to cart.';
        this.cdr.markForCheck();
      }
    });
  }
}
