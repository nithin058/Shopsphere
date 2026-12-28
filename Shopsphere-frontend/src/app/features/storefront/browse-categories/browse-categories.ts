import { Component, OnInit, inject, ChangeDetectorRef } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink } from '@angular/router';
import { DashboardApiService, CategoryProductCount } from '../../../core/services/dashboard-api.service';
import { CategoryService } from '../../categories/category';
import { Category } from '../../categories/category.model';
import { forkJoin } from 'rxjs';

@Component({
  selector: 'app-browse-categories',
  standalone: true,
  imports: [CommonModule, RouterLink],
  template: `
    <div class="sf-container">
      <div class="ss-page-head">
        <div>
          <h1>Browse Categories</h1>
          <p>Select any category to explore matching products</p>
        </div>
        <a routerLink="/shop" class="ss-btn ss-btn-secondary ss-btn-sm">View All Products</a>
      </div>

      @if (loading) {
        <div class="cat-grid">
          @for (i of [1,2,3,4,5,6]; track i) {
            <div class="ss-skeleton" style="height: 150px;"></div>
          }
        </div>
      } @else {
        <div class="cat-grid">
          @for (cat of categories; track cat.id) {
            <a [routerLink]="['/shop']" [queryParams]="{ categoryId: cat.id }" class="cat-card ss-card">
              <div class="cat-top">
                <div class="cat-icon">{{ cat.name.charAt(0) }}</div>
                <span class="ss-badge ss-badge-info">{{ counts[cat.id] ?? 0 }} products</span>
              </div>
              <h3>{{ cat.name }}</h3>
              <p>{{ cat.description || 'Explore curated products in this category.' }}</p>
              <span class="cat-cta">Shop {{ cat.name }} →</span>
            </a>
          }
        </div>
      }
    </div>
  `,
  styles: [`
    .sf-container { max-width: 1280px; margin: 0 auto; padding: 28px 20px; }
    .cat-grid { display: grid; grid-template-columns: repeat(auto-fill, minmax(260px, 1fr)); gap: 18px; }
    .cat-card {
      padding: 22px; text-decoration: none; display: flex; flex-direction: column; gap: 10px;
      transition: transform 0.15s ease, box-shadow 0.15s ease, border-color 0.15s ease;
    }
    .cat-card:hover { transform: translateY(-3px); box-shadow: var(--ss-shadow); border-color: #93c5fd; }
    .cat-top { display: flex; align-items: center; justify-content: space-between; }
    .cat-icon {
      width: 46px; height: 46px; border-radius: 12px; background: var(--ss-primary-soft); color: var(--ss-primary);
      display: inline-flex; align-items: center; justify-content: center; font-weight: 800; font-size: 20px;
    }
    .cat-card h3 { font-size: 18px; font-weight: 700; }
    .cat-card p { font-size: 13px; color: var(--ss-text-muted); margin: 0; flex: 1; }
    .cat-cta { font-size: 13px; font-weight: 600; color: var(--ss-primary); margin-top: 6px; }
  `]
})
export class BrowseCategoriesComponent implements OnInit {
  private readonly categoryService = inject(CategoryService);
  private readonly dashboardApi = inject(DashboardApiService);
  private readonly cdr = inject(ChangeDetectorRef);

  categories: Category[] = [];
  counts: Record<number, number> = {};
  loading = true;

  ngOnInit(): void {
    forkJoin({
      categories: this.categoryService.getAll(),
      dashboard: this.dashboardApi.getAdminDashboard()
    }).subscribe({
      next: ({ categories, dashboard }) => {
        this.categories = categories.filter(c => c.active);
        const m: Record<number, number> = {};
        dashboard.productsByCategory.forEach((c: CategoryProductCount) => m[c.categoryId] = c.productCount);
        this.counts = m;
        this.loading = false;
        this.cdr.markForCheck();
      },
      error: () => {
        this.loading = false;
        this.cdr.markForCheck();
      }
    });
  }
}
