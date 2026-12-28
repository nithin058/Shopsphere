import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, RouterLink } from '@angular/router';
import { ProductService } from '../../products/product';
import { Product } from '../../products/product.model';
import { CategoryService } from '../../categories/category';
import { Category } from '../../categories/category.model';
import { CartStateService } from '../../../core/services/cart-state.service';
import { optimizeCloudinaryUrl } from '../../../shared/utils/cloudinary-url';
import { formatInr } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-product-list',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterLink],
  template: `
    <div class="sf-container shop-wrap">
      <div class="ss-page-head">
        <div>
          <h1>Shop All Products</h1>
          <p>{{ totalElements }} products found</p>
        </div>
        <div class="shop-sort">
          <label for="sortSelect">Sort:</label>
          <select id="sortSelect" class="ss-select" [(ngModel)]="sortOption" (ngModelChange)="applyFilters()">
            <option value="createdAt:desc">Newest First</option>
            <option value="price:asc">Price: Low to High</option>
            <option value="price:desc">Price: High to Low</option>
            <option value="name:asc">Name: A to Z</option>
          </select>
        </div>
      </div>

      @if (message) {
        <div class="ss-alert" [class.ss-alert-success]="!isError" [class.ss-alert-error]="isError">{{ message }}</div>
      }

      <div class="shop-layout">
        <aside class="shop-filters ss-card">
          <div class="filter-head">
            <h3>Filters</h3>
            <button type="button" class="ss-btn ss-btn-ghost ss-btn-sm" (click)="clearFilters()">Clear</button>
          </div>

          <div class="filter-group">
            <label>Search</label>
            <input type="search" class="ss-input" [(ngModel)]="search" (keyup.enter)="applyFilters()" placeholder="Keyword or SKU" />
          </div>

          <div class="filter-group">
            <label>Category</label>
            <select class="ss-select" [(ngModel)]="categoryId" (ngModelChange)="applyFilters()">
              <option [ngValue]="null">All Categories</option>
              @for (cat of categories; track cat.id) {
                <option [ngValue]="cat.id">{{ cat.name }}</option>
              }
            </select>
          </div>

          <div class="filter-group">
            <label>Price Range (₹)</label>
            <div class="price-row">
              <input type="number" class="ss-input" [(ngModel)]="minPrice" min="0" placeholder="Min" />
              <span>–</span>
              <input type="number" class="ss-input" [(ngModel)]="maxPrice" min="0" placeholder="Max" />
            </div>
          </div>

          <button type="button" class="ss-btn ss-btn-primary" style="width: 100%;" (click)="applyFilters()">
            Apply Filters
          </button>
        </aside>

        <section class="shop-results">
          @if (loading) {
            <div class="prod-grid">
              @for (i of [1,2,3,4,5,6]; track i) {
                <div class="ss-skeleton" style="height: 310px;"></div>
              }
            </div>
          } @else if (products.length === 0) {
            <div class="ss-card ss-empty">
              <p>No products match your current filters.</p>
              <button type="button" class="ss-btn ss-btn-secondary ss-btn-sm" (click)="clearFilters()">Reset Filters</button>
            </div>
          } @else {
            <div class="prod-grid">
              @for (p of products; track p.id) {
                <article class="prod-card ss-card">
                  <a [routerLink]="['/products', p.id]" class="prod-img-wrap">
                    @if (thumbnails[p.id]) {
                      <img [src]="optImg(thumbnails[p.id], 360)" [alt]="p.name" width="220" height="190" loading="lazy" decoding="async" />
                    } @else {
                      <div class="img-fallback">No Image</div>
                    }
                  </a>
                  <div class="prod-body">
                    <span class="prod-cat">{{ p.categoryName }}</span>
                    <a [routerLink]="['/products', p.id]" class="prod-title">{{ p.name }}</a>
                    <span class="prod-vendor">by {{ p.vendorName }}</span>
                    <div class="prod-foot">
                      <strong class="prod-price">{{ formatInr(p.price) }}</strong>
                      <div class="prod-btns">
                        <a [routerLink]="['/products', p.id]" class="ss-btn ss-btn-secondary ss-btn-sm">View</a>
                        <button
                          type="button"
                          class="ss-btn ss-btn-primary ss-btn-sm"
                          [disabled]="addingId === p.id"
                          (click)="addToCart(p)"
                        >
                          {{ addingId === p.id ? '...' : 'Add' }}
                        </button>
                      </div>
                    </div>
                  </div>
                </article>
              }
            </div>

            @if (totalPages > 1) {
              <div class="shop-pagination">
                <button type="button" class="ss-btn ss-btn-secondary ss-btn-sm" [disabled]="currentPage === 0" (click)="goToPage(currentPage - 1)">← Previous</button>
                <span>Page {{ currentPage + 1 }} of {{ totalPages }}</span>
                <button type="button" class="ss-btn ss-btn-secondary ss-btn-sm" [disabled]="currentPage >= totalPages - 1" (click)="goToPage(currentPage + 1)">Next →</button>
              </div>
            }
          }
        </section>
      </div>
    </div>
  `,
  styles: [`
    .sf-container { max-width: 1280px; margin: 0 auto; padding: 28px 20px; }
    .shop-sort { display: flex; align-items: center; gap: 8px; font-size: 14px; font-weight: 600; color: var(--ss-text-muted); }
    .shop-layout { display: grid; grid-template-columns: 260px 1fr; gap: 24px; align-items: start; }

    .shop-filters { padding: 18px; position: sticky; top: 88px; }
    .filter-head { display: flex; align-items: center; justify-content: space-between; margin-bottom: 14px; }
    .filter-head h3 { font-size: 16px; }
    .filter-group { display: flex; flex-direction: column; gap: 6px; margin-bottom: 16px; }
    .filter-group label { font-size: 13px; font-weight: 600; color: var(--ss-text-body); }
    .filter-group input, .filter-group select { width: 100%; }
    .price-row { display: grid; grid-template-columns: 1fr auto 1fr; align-items: center; gap: 6px; }

    .prod-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(230px, 1fr)); gap: 18px; }
    .prod-card { overflow: hidden; display: flex; flex-direction: column; transition: transform 0.15s, box-shadow 0.15s; }
    .prod-card:hover { transform: translateY(-2px); box-shadow: var(--ss-shadow); }
    .prod-img-wrap { background: #fff; padding: 14px; display: flex; align-items: center; justify-content: center; height: 200px; border-bottom: 1px solid #f1f5f9; }
    .prod-img-wrap img { max-height: 175px; width: auto; object-fit: contain; }
    .img-fallback { color: var(--ss-text-muted); font-size: 13px; }
    .prod-body { padding: 14px; display: flex; flex-direction: column; flex: 1; gap: 5px; }
    .prod-cat { font-size: 11px; font-weight: 700; text-transform: uppercase; letter-spacing: 0.04em; color: var(--ss-primary); }
    .prod-title { font-size: 15px; font-weight: 600; color: var(--ss-text); text-decoration: none; display: -webkit-box; -webkit-line-clamp: 2; -webkit-box-orient: vertical; overflow: hidden; min-height: 44px; }
    .prod-title:hover { color: var(--ss-primary); }
    .prod-vendor { font-size: 12px; color: var(--ss-text-muted); }
    .prod-foot { display: flex; align-items: center; justify-content: space-between; margin-top: auto; padding-top: 10px; gap: 8px; flex-wrap: wrap; }
    .prod-price { font-size: 16px; font-weight: 700; color: var(--ss-text); }
    .prod-btns { display: flex; gap: 6px; }

    .shop-pagination { display: flex; align-items: center; justify-content: center; gap: 14px; margin-top: 28px; font-size: 14px; color: var(--ss-text-muted); }

    @media (max-width: 860px) {
      .shop-layout { grid-template-columns: 1fr; }
      .shop-filters { position: static; }
    }
    @media (max-width: 560px) {
      .sf-container { padding: 18px 14px; }
      .prod-grid { grid-template-columns: repeat(2, 1fr); gap: 12px; }
      .prod-img-wrap { height: 150px; }
      .prod-img-wrap img { max-height: 125px; }
    }
  `]
})
export class ProductListComponent implements OnInit {
  private readonly productService = inject(ProductService);
  private readonly categoryService = inject(CategoryService);
  private readonly cartState = inject(CartStateService);
  private readonly route = inject(ActivatedRoute);
  private readonly cdr = inject(ChangeDetectorRef);

  categories: Category[] = [];
  products: Product[] = [];
  thumbnails: Record<number, string> = {};

  search = '';
  categoryId: number | null = null;
  minPrice: number | null = null;
  maxPrice: number | null = null;
  sortOption = 'createdAt:desc';

  currentPage = 0;
  pageSize = 12;
  totalPages = 0;
  totalElements = 0;
  loading = true;
  addingId: number | null = null;
  message = '';
  isError = false;

  readonly formatInr = formatInr;

  ngOnInit(): void {
    this.categoryService.getAll().subscribe({
      next: (list) => {
        this.categories = list.filter(c => c.active);
        this.cdr.markForCheck();
      }
    });

    this.route.queryParams.subscribe(params => {
      this.search = params['search'] || '';
      this.categoryId = params['categoryId'] ? Number(params['categoryId']) : null;
      if (params['sortBy'] && params['direction']) {
        this.sortOption = `${params['sortBy']}:${params['direction']}`;
      }
      this.currentPage = 0;
      this.loadProducts();
    });
  }

  applyFilters(): void {
    this.currentPage = 0;
    this.loadProducts();
  }

  clearFilters(): void {
    this.search = '';
    this.categoryId = null;
    this.minPrice = null;
    this.maxPrice = null;
    this.sortOption = 'createdAt:desc';
    this.currentPage = 0;
    this.loadProducts();
  }

  goToPage(page: number): void {
    this.currentPage = page;
    this.loadProducts();
    window.scrollTo({ top: 0, behavior: 'smooth' });
  }

  loadProducts(): void {
    this.loading = true;
    this.cdr.markForCheck();
    const [sortBy, direction] = this.sortOption.split(':');

    this.productService.getAll(
      this.currentPage,
      this.pageSize,
      sortBy,
      direction,
      this.search,
      undefined,
      this.categoryId ?? undefined,
      'ACTIVE',
      this.minPrice ?? undefined,
      this.maxPrice ?? undefined
    ).subscribe({
      next: (res) => {
        this.products = res.content;
        this.totalElements = res.page.totalElements;
        this.totalPages = res.page.totalPages;
        this.currentPage = res.page.number;
        this.loading = false;
        this.cdr.markForCheck();

        const ids = this.products.map(p => p.id);
        if (ids.length > 0) {
          this.productService.getProductThumbnails(ids).subscribe({
            next: (list) => {
              const map: Record<number, string> = {};
              list.forEach(t => map[t.productId] = t.imageUrl);
              this.thumbnails = map;
              this.cdr.markForCheck();
            }
          });
        } else {
          this.thumbnails = {};
        }
      },
      error: () => {
        this.loading = false;
        this.isError = true;
        this.message = 'Unable to load products.';
        this.cdr.markForCheck();
      }
    });
  }

  optImg(url: string, size: number): string {
    return optimizeCloudinaryUrl(url, size, size);
  }

  addToCart(p: Product): void {
    this.addingId = p.id;
    this.message = '';
    this.isError = false;
    this.cartState.addItem(p.id, 1).subscribe({
      next: () => {
        this.addingId = null;
        this.message = `Added "${p.name}" to your cart.`;
        this.cdr.markForCheck();
        setTimeout(() => { this.message = ''; this.cdr.markForCheck(); }, 3000);
      },
      error: (err) => {
        this.addingId = null;
        this.isError = true;
        this.message = err.error?.detail || err.error?.message || 'Unable to add item (check stock availability).';
        this.cdr.markForCheck();
      }
    });
  }
}
