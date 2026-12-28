import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { DemoVendorService } from '../../core/services/demo-vendor.service';
import { AuthService } from '../../core/auth/auth.service';
import { CartStateService } from '../../core/services/cart-state.service';

@Component({
  selector: 'app-vendor-layout',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="vnd-shell">
      <aside class="vnd-sidebar" [class.open]="sidebarOpen()">
        <div class="vnd-brand">
          <a routerLink="/vendor/dashboard" class="vnd-brand-link" (click)="sidebarOpen.set(false)">
            <span class="vnd-logo">V</span>
            <div>
              <strong>ShopSphere</strong>
              <small>Vendor Portal</small>
            </div>
          </a>
        </div>

        <nav class="vnd-nav">
          <a routerLink="/vendor/dashboard" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/></svg>
            Dashboard
          </a>
          <a routerLink="/vendor/products" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 16V8a2 2 0 00-1-1.73l-7-4a2 2 0 00-2 0l-7 4A2 2 0 003 8v8a2 2 0 001 1.73l7 4a2 2 0 002 0l7-4A2 2 0 0021 16z"/></svg>
            My Products
          </a>
          <a routerLink="/vendor/inventory" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><line x1="8" y1="6" x2="21" y2="6"/><line x1="8" y1="12" x2="21" y2="12"/><line x1="8" y1="18" x2="21" y2="18"/><line x1="3" y1="6" x2="3.01" y2="6"/><line x1="3" y1="12" x2="3.01" y2="12"/><line x1="3" y1="18" x2="3.01" y2="18"/></svg>
            Inventory
          </a>
          <a routerLink="/vendor/orders" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 00-2 2v16a2 2 0 002 2h12a2 2 0 002-2V8z"/><polyline points="14 2 14 8 20 8"/></svg>
            My Orders
          </a>
          <a routerLink="/vendor/sales" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><polyline points="23 6 13.5 15.5 8.5 10.5 1 18"/><polyline points="17 6 23 6 23 12"/></svg>
            Sales Overview
          </a>
          <a routerLink="/vendor/profile" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M20 21v-2a4 4 0 00-4-4H8a4 4 0 00-4 4v2"/><circle cx="12" cy="7" r="4"/></svg>
            Store Profile
          </a>
        </nav>

        <div class="vnd-sidebar-foot">
          <a routerLink="/" class="vnd-switch-link">← Customer Storefront</a>
          <a routerLink="/admin/dashboard" class="vnd-switch-link">→ Admin Panel</a>
        </div>
      </aside>

      @if (sidebarOpen()) {
        <div class="vnd-backdrop" (click)="sidebarOpen.set(false)"></div>
      }

      <div class="vnd-main-wrap">
        <header class="vnd-topbar">
          <button type="button" class="vnd-menu-btn" (click)="sidebarOpen.set(!sidebarOpen())" aria-label="Toggle sidebar">
            <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 6h16M4 12h16M4 18h16"/></svg>
          </button>

          @if (auth.isAdmin()) {
            <div class="vnd-selector">
              <label for="demoVendorSelect">Active Store:</label>
              <select
                id="demoVendorSelect"
                class="ss-select"
                [ngModel]="demoVendor.selectedVendorId()"
                (ngModelChange)="onVendorChange($event)"
              >
                @for (v of demoVendor.vendors(); track v.id) {
                  <option [ngValue]="v.id">{{ v.businessName }}</option>
                }
              </select>
            </div>
          } @else {
            <span class="ss-demo-pill vnd-pill">{{ demoVendor.selectedVendor()?.businessName ?? 'My Store' }}</span>
          }

          <div class="vnd-topbar-right">
            <a routerLink="/" class="ss-btn ss-btn-secondary ss-btn-sm">View Store</a>
            <button type="button" class="ss-btn ss-btn-secondary ss-btn-sm" (click)="logout()">Sign Out</button>
          </div>
        </header>

        <main class="vnd-content">
          <router-outlet />
        </main>
      </div>
    </div>
  `,
  styles: [`
    .vnd-shell { display: flex; min-height: 100vh; background: var(--ss-bg); }
    .vnd-sidebar {
      width: 248px; flex-shrink: 0; background: #1e293b; color: #e2e8f0;
      display: flex; flex-direction: column; position: sticky; top: 0; height: 100vh; z-index: 40;
    }
    .vnd-brand { padding: 20px 18px; border-bottom: 1px solid #334155; }
    .vnd-brand-link { display: flex; align-items: center; gap: 12px; text-decoration: none; color: #fff; }
    .vnd-logo { width: 36px; height: 36px; border-radius: 10px; background: #059669; color: #fff; display: inline-flex; align-items: center; justify-content: center; font-weight: 800; font-size: 18px; }
    .vnd-brand strong { display: block; font-size: 16px; line-height: 1.2; }
    .vnd-brand small { display: block; font-size: 11px; color: #94a3b8; }

    .vnd-nav { flex: 1; padding: 14px 12px; display: flex; flex-direction: column; gap: 4px; overflow-y: auto; }
    .vnd-nav a {
      display: flex; align-items: center; gap: 10px; padding: 10px 12px; border-radius: 8px;
      text-decoration: none; font-size: 14px; font-weight: 500; color: #cbd5e1;
      transition: background 0.15s, color 0.15s;
    }
    .vnd-nav a:hover { background: #334155; color: #fff; }
    .vnd-nav a.active { background: #059669; color: #fff; font-weight: 600; }

    .vnd-sidebar-foot { padding: 14px 12px; border-top: 1px solid #334155; display: flex; flex-direction: column; gap: 6px; }
    .vnd-switch-link { padding: 8px 12px; border-radius: 8px; text-decoration: none; font-size: 13px; color: #cbd5e1; background: rgba(255,255,255,0.06); }
    .vnd-switch-link:hover { color: #fff; background: rgba(255,255,255,0.12); }

    .vnd-main-wrap { flex: 1; min-width: 0; display: flex; flex-direction: column; }
    .vnd-topbar {
      min-height: 62px; background: #fff; border-bottom: 1px solid var(--ss-border);
      padding: 8px 24px; display: flex; align-items: center; gap: 12px; flex-wrap: wrap;
      position: sticky; top: 0; z-index: 30;
    }
    .vnd-menu-btn { display: none; background: transparent; border: none; padding: 6px; cursor: pointer; color: var(--ss-text); }
    .vnd-selector { display: flex; align-items: center; gap: 8px; font-size: 13px; font-weight: 600; color: var(--ss-text-muted); }
    .vnd-selector select { padding: 6px 10px; font-size: 13px; font-weight: 600; min-width: 190px; }
    .vnd-topbar-right { margin-left: auto; display: flex; align-items: center; gap: 10px; }

    .vnd-content { padding: 24px; flex: 1; max-width: 1440px; width: 100%; margin: 0 auto; }
    .vnd-backdrop { display: none; position: fixed; inset: 0; background: rgba(15,23,42,0.45); z-index: 35; }

    @media (max-width: 900px) {
      .vnd-sidebar { position: fixed; left: 0; top: 0; transform: translateX(-100%); transition: transform 0.2s ease; }
      .vnd-sidebar.open { transform: translateX(0); }
      .vnd-backdrop { display: block; }
      .vnd-menu-btn { display: inline-flex; }
      .vnd-pill, .vnd-selector label { display: none; }
      .vnd-content { padding: 16px; }
      .vnd-topbar { padding: 8px 14px; }
    }
  `]
})
export class VendorLayoutComponent implements OnInit {
  readonly demoVendor = inject(DemoVendorService);
  readonly auth = inject(AuthService);
  private readonly cartState = inject(CartStateService);
  readonly sidebarOpen = signal(false);

  ngOnInit(): void {
    this.demoVendor.init();
  }

  onVendorChange(id: number): void {
    this.demoVendor.selectVendor(Number(id));
  }

  logout(): void {
    this.cartState.reset();
    this.auth.logout();
  }
}
