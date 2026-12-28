import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { forkJoin } from 'rxjs';
import { CategoryService } from '../../categories/category';
import { Category } from '../../categories/category.model';
import { ProductService } from '../../products/product';
import { Product } from '../../products/product.model';
import { BestSellerProduct, DashboardApiService } from '../../../core/services/dashboard-api.service';
import { CartStateService } from '../../../core/services/cart-state.service';
import { optimizeCloudinaryUrl } from '../../../shared/utils/cloudinary-url';
import { formatInr } from '../../../shared/utils/status-badge';

@Component({
  selector: 'app-storefront-home',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <section class="hero">
      <div class="sf-container hero-inner">
        <div class="hero-copy">
          <span class="hero-eyebrow">MULTI-VENDOR MARKETPLACE</span>
          <h1>Discover quality products across every category.</h1>
          <p>Shop electronics, fashion, footwear, watches, home appliances, and fitness gear from verified ShopSphere vendors — all in one place.</p>
          <div class="hero-cta">
            <a routerLink="/shop" class="ss-btn ss-btn-primary hero-btn">Shop Now →</a>
            <a routerLink="/categories" class="ss-btn hero-btn-outline">Browse Categories</a>
          </div>
          <div class="hero-stats">
            <div><strong>{{ totalProducts }}</strong><span>Active Products</span></div>
            <div><strong>{{ categories.length }}</strong><span>Categories</span></div>
            <div><strong>INR (₹)</strong><span>Transparent Pricing</span></div>
          </div>
        </div>
        <div class="hero-visual">
          @for (item of heroShowcase; track item.id) {
            <a [routerLink]="['/products', item.id]" class="hero-tile">
              @if (item.imageUrl) {
                <img [src]="optImg(item.imageUrl, 320)" [alt]="item.name" width="160" height="160" decoding="async" />
              }
              <span>{{ item.name }}</span>
            </a>
          }
        </div>
      </div>
    </section>

    <div class="sf-container">
      @if (toastMessage) {
        <div class="ss-alert ss-alert-success toast-banner">{{ toastMessage }}</div>
      }

      <!-- Categories -->
      <section class="home-section">
        <div class="section-head">
          <div>
            <h2>Shop by Category</h2>
            <p>Explore curated collections tailored to your needs</p>
          </div>
          <a routerLink="/categories" class="section-link">View All →</a>
        </div>

        <div class="cat-grid">
          @for (cat of categories.slice(0, 8); track cat.id) {
            <a [routerLink]="['/shop']" [queryParams]="{ categoryId: cat.id }" class="cat-card ss-card">
              <div class="cat-icon">{{ cat.name.charAt(0) }}</div>
              <strong>{{ cat.name }}</strong>
              <small>{{ cat.description || 'Explore products' }}</small>
            </a>
          }
        </div>
      </section>

      <!-- Best Sellers (real order data) -->
      @if (bestSellers.length > 0) {
        <section class="home-section">
          <div class="section-head">
            <div>
              <h2>Best-Selling Products</h2>
              <p>Ranked directly from real ShopSphere orders</p>
            </div>
            <a routerLink="/shop" class="section-link">Shop All →</a>
          </div>

          <div class="prod-grid">
            @for (item of bestSellers; track item.id) {
              <article class="prod-card ss-card">
                <a [routerLink]="['/products', item.id]" class="prod-img-wrap">
                  @if (item.imageUrl) {
                    <img [src]="optImg(item.imageUrl, 360)" [alt]="item.name" width="240" height="200" loading="lazy" decoding="async" />
                  } @else {
                    <div class="img-fallback">No Image</div>
                  }
                  <span class="sold-pill">{{ item.totalSold }} sold</span>
                </a>
                <div class="prod-body">
                  <span class="prod-cat">{{ item.categoryName }}</span>
                  <a [routerLink]="['/products', item.id]" class="prod-title">{{ item.name }}</a>
                  <span class="prod-vendor">by {{ item.vendorName }}</span>
                  <div class="prod-foot">
                    <strong class="prod-price">{{ formatInr(item.price) }}</strong>
                    <button
                      type="button"
                      class="ss-btn ss-btn-primary ss-btn-sm"
                      [disabled]="addingId === item.id"
                      (click)="addToCart(item.id, item.name)"
                    >
                      {{ addingId === item.id ? 'Adding...' : 'Add' }}
                    </button>
                  </div>
                </div>
              </article>
            }
          </div>
        </section>
      }

      <!-- New Arrivals -->
      <section class="home-section">
        <div class="section-head">
          <div>
            <h2>New Arrivals</h2>
            <p>Latest additions to the ShopSphere catalog</p>
          </div>
          <a routerLink="/shop" [queryParams]="{ sortBy: 'createdAt', direction: 'desc' }" class="section-link">See More →</a>
        </div>

        @if (loading) {
          <div class="prod-grid">
            @for (i of [1,2,3,4]; track i) {
              <div class="ss-skeleton" style="height: 310px;"></div>
            }
          </div>
        } @else {
          <div class="prod-grid">
            @for (p of newArrivals; track p.id) {
              <article class="prod-card ss-card">
                <a [routerLink]="['/products', p.id]" class="prod-img-wrap">
                  @if (thumbnails[p.id]) {
                    <img [src]="optImg(thumbnails[p.id], 360)" [alt]="p.name" width="240" height="200" loading="lazy" decoding="async" />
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
                    <button
                      type="button"
                      class="ss-btn ss-btn-primary ss-btn-sm"
                      [disabled]="addingId === p.id"
                      (click)="addToCart(p.id, p.name)"
                    >
                      {{ addingId === p.id ? 'Adding...' : 'Add' }}
                    </button>
                  </div>
                </div>
              </article>
            }
          </div>
        }
      </section>
    </div>
  `,
  styles: [`
    .sf-container{max-width:1280px;margin:0 auto;padding:0 20px}
    .hero{background:#0f172a;color:#fff;padding:52px 0}
    .hero-inner{display:grid;grid-template-columns:1.15fr 1fr;gap:38px;align-items:center}
    .hero-eyebrow{display:inline-block;font-size:12px;font-weight:700;letter-spacing:.08em;color:#60a5fa;margin-bottom:12px}
    .hero h1{color:#fff;font-size:clamp(28px,4vw,42px);font-weight:800;letter-spacing:-.025em;margin-bottom:14px;line-height:1.12}
    .hero p{color:#cbd5e1;font-size:16px;max-width:520px;margin:0 0 24px}
    .hero-cta{display:flex;gap:12px;flex-wrap:wrap;margin-bottom:28px}
    .hero-btn,.hero-btn-outline{padding:11px 22px;font-size:15px}
    .hero-btn-outline{background:none;color:#fff;border:1px solid #475569}
    .hero-btn-outline:hover{background:rgba(255,255,255,.08)}
    .hero-stats{display:flex;gap:28px;flex-wrap:wrap}
    .hero-stats strong{display:block;font-size:20px;color:#fff}
    .hero-stats span{font-size:12px;color:#94a3b8}
    .hero-visual{display:grid;grid-template-columns:repeat(2,1fr);gap:14px}
    .hero-tile{background:#fff;border-radius:14px;padding:12px;text-decoration:none;display:flex;flex-direction:column;align-items:center;gap:8px}
    .hero-tile img{width:100%;height:130px;object-fit:contain}
    .hero-tile span{font-size:12px;font-weight:600;color:#0f172a;text-align:center;white-space:nowrap;overflow:hidden;text-overflow:ellipsis;max-width:100%}
    .home-section{margin-top:46px}
    .section-head{display:flex;align-items:flex-end;justify-content:space-between;gap:12px;margin-bottom:18px;flex-wrap:wrap}
    .section-head h2{font-size:24px;font-weight:700}
    .section-head p{margin:4px 0 0;font-size:14px;color:var(--ss-text-muted)}
    .section-link{color:var(--ss-primary);font-weight:600;font-size:14px;text-decoration:none}
    .toast-banner{margin-top:20px}
    .cat-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(220px,1fr));gap:14px}
    .cat-card{padding:18px;text-decoration:none;display:flex;flex-direction:column;gap:8px;transition:transform .15s,box-shadow .15s}
    .cat-card:hover,.prod-card:hover{transform:translateY(-2px);box-shadow:var(--ss-shadow)}
    .cat-icon{width:40px;height:40px;border-radius:10px;background:var(--ss-primary-soft);color:var(--ss-primary);display:inline-flex;align-items:center;justify-content:center;font-weight:800;font-size:18px}
    .cat-card strong{font-size:15px;color:var(--ss-text)}
    .cat-card small{font-size:12px;color:var(--ss-text-muted);display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden}
    .prod-grid{display:grid;grid-template-columns:repeat(auto-fill,minmax(240px,1fr));gap:18px}
    .prod-card{overflow:hidden;display:flex;flex-direction:column;transition:transform .15s,box-shadow .15s}
    .prod-img-wrap{position:relative;background:#fff;padding:16px;display:flex;align-items:center;justify-content:center;height:210px;border-bottom:1px solid #f1f5f9}
    .prod-img-wrap img{max-height:180px;width:auto;object-fit:contain}
    .img-fallback{color:var(--ss-text-muted);font-size:13px}
    .sold-pill{position:absolute;top:10px;left:10px;background:#0f172a;color:#fff;font-size:11px;font-weight:700;padding:3px 8px;border-radius:999px}
    .prod-body{padding:14px;display:flex;flex-direction:column;flex:1;gap:6px}
    .prod-cat{font-size:11px;font-weight:700;text-transform:uppercase;letter-spacing:.04em;color:var(--ss-primary)}
    .prod-title{font-size:15px;font-weight:600;color:var(--ss-text);text-decoration:none;display:-webkit-box;-webkit-line-clamp:2;-webkit-box-orient:vertical;overflow:hidden;min-height:44px}
    .prod-vendor{font-size:12px;color:var(--ss-text-muted)}
    .prod-foot{display:flex;align-items:center;justify-content:space-between;margin-top:auto;padding-top:10px;gap:8px}
    .prod-price{font-size:17px;font-weight:700;color:var(--ss-text)}
    @media(max-width:900px){.hero-inner{grid-template-columns:1fr}.hero{padding:36px 0}}
    @media(max-width:560px){.sf-container{padding:0 14px}.prod-grid{grid-template-columns:repeat(2,1fr);gap:12px}.prod-img-wrap{height:150px;padding:10px}.prod-img-wrap img{max-height:130px}}
  `]
})
export class StorefrontHomeComponent implements OnInit {
  private readonly categoryService = inject(CategoryService);
  private readonly productService = inject(ProductService);
  private readonly dashboardApi = inject(DashboardApiService);
  private readonly cartState = inject(CartStateService);
  private readonly cdr = inject(ChangeDetectorRef);

  categories: Category[] = [];
  bestSellers: BestSellerProduct[] = [];
  newArrivals: Product[] = [];
  thumbnails: Record<number, string> = {};
  heroShowcase: BestSellerProduct[] = [];
  totalProducts = 0;
  loading = true;
  addingId: number | null = null;
  toastMessage = '';

  readonly formatInr = formatInr;

  ngOnInit(): void {
    forkJoin({
      categories: this.categoryService.getAll(),
      bestSellers: this.dashboardApi.getBestSellers(8),
      latest: this.productService.getAll(0, 8, 'createdAt', 'desc', '', undefined, undefined, 'ACTIVE')
    }).subscribe({
      next: ({ categories, bestSellers, latest }) => {
        this.categories = categories.filter(c => c.active);
        this.bestSellers = bestSellers;
        this.heroShowcase = bestSellers.slice(0, 4);
        this.newArrivals = latest.content;
        this.totalProducts = latest.page.totalElements;
        this.loading = false;

        const ids = this.newArrivals.map(p => p.id);
        if (ids.length > 0) {
          this.productService.getProductThumbnails(ids).subscribe({
            next: (list) => {
              const map: Record<number, string> = {};
              list.forEach(t => map[t.productId] = t.imageUrl);
              this.thumbnails = map;
              this.cdr.markForCheck();
            }
          });
        }
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.cdr.markForCheck();
      }
    });
  }

  optImg(url: string | null | undefined, size: number): string {
    return optimizeCloudinaryUrl(url, size, size);
  }

  addToCart(productId: number, productName: string): void {
    this.addingId = productId;
    this.toastMessage = '';
    this.cartState.addItem(productId, 1).subscribe({
      next: () => {
        this.addingId = null;
        this.toastMessage = `Added "${productName}" to your cart.`;
        this.cdr.markForCheck();
        setTimeout(() => { this.toastMessage = ''; this.cdr.markForCheck(); }, 3000);
      },
      error: (err) => {
        this.addingId = null;
        this.toastMessage = err.error?.detail || err.error?.message || 'Unable to add item (check stock availability).';
        this.cdr.markForCheck();
      }
    });
  }
}
