import { Component, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { AuthService } from '../../core/auth/auth.service';
import { CartStateService } from '../../core/services/cart-state.service';

@Component({
  selector: 'app-admin-layout',
  standalone: true,
  imports: [CommonModule, RouterOutlet, RouterLink, RouterLinkActive],
  template: `
    <div class="adm-shell">
      <aside class="adm-sidebar" [class.open]="sidebarOpen()">
        <div class="adm-brand">
          <a routerLink="/admin/dashboard" class="adm-brand-link" (click)="sidebarOpen.set(false)">
            <span class="adm-logo">S</span>
            <div>
              <strong>ShopSphere</strong>
              <small>Admin Console</small>
            </div>
          </a>
        </div>

        <nav class="adm-nav">
          <a routerLink="/admin/dashboard" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><rect x="3" y="3" width="7" height="7" rx="1"/><rect x="14" y="3" width="7" height="7" rx="1"/><rect x="14" y="14" width="7" height="7" rx="1"/><rect x="3" y="14" width="7" height="7" rx="1"/></svg>
            Dashboard
          </a>
          <a routerLink="/admin/products" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M21 16V8a2 2 0 00-1-1.73l-7-4a2 2 0 00-2 0l-7 4A2 2 0 003 8v8a2 2 0 001 1.73l7 4a2 2 0 002 0l7-4A2 2 0 0021 16z"/><polyline points="3.27 6.96 12 12.01 20.73 6.96"/><line x1="12" y1="22.08" x2="12" y2="12"/></svg>
            Products
          </a>
          <a routerLink="/admin/categories" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M20.59 13.41l-7.17 7.17a2 2 0 01-2.83 0L2 12V2h10l8.59 8.59a2 2 0 010 2.82z"/><line x1="7" y1="7" x2="7.01" y2="7"/></svg>
            Categories
          </a>
          <a routerLink="/admin/vendors" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M3 9l9-7 9 7v11a2 2 0 01-2 2H5a2 2 0 01-2-2z"/><polyline points="9 22 9 12 15 12 15 22"/></svg>
            Vendors
          </a>
          <a routerLink="/admin/customers" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M17 21v-2a4 4 0 00-4-4H5a4 4 0 00-4 4v2"/><circle cx="9" cy="7" r="4"/><path d="M23 21v-2a4 4 0 00-3-3.87"/><path d="M16 3.13a4 4 0 010 7.75"/></svg>
            Customers
          </a>
          <a routerLink="/admin/orders" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><path d="M14 2H6a2 2 0 00-2 2v16a2 2 0 002 2h12a2 2 0 002-2V8z"/><polyline points="14 2 14 8 20 8"/><line x1="16" y1="13" x2="8" y2="13"/><line x1="16" y1="17" x2="8" y2="17"/></svg>
            Orders
          </a>
          <a routerLink="/admin/inventory" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><line x1="8" y1="6" x2="21" y2="6"/><line x1="8" y1="12" x2="21" y2="12"/><line x1="8" y1="18" x2="21" y2="18"/><line x1="3" y1="6" x2="3.01" y2="6"/><line x1="3" y1="12" x2="3.01" y2="12"/><line x1="3" y1="18" x2="3.01" y2="18"/></svg>
            Inventory
          </a>
          <a routerLink="/admin/analytics" routerLinkActive="active" (click)="sidebarOpen.set(false)">
            <svg viewBox="0 0 24 24" width="18" height="18" fill="none" stroke="currentColor" stroke-width="2"><line x1="18" y1="20" x2="18" y2="10"/><line x1="12" y1="20" x2="12" y2="4"/><line x1="6" y1="20" x2="6" y2="14"/></svg>
            Analytics
          </a>
        </nav>

        <div class="adm-sidebar-foot">
          <a routerLink="/" class="adm-switch-link">← Customer Storefront</a>
          <a routerLink="/vendor/dashboard" class="adm-switch-link">→ Vendor Portal</a>
        </div>
      </aside>

      @if (sidebarOpen()) {
        <div class="adm-backdrop" (click)="sidebarOpen.set(false)"></div>
      }

      <div class="adm-main-wrap">
        <header class="adm-topbar">
          <button type="button" class="adm-menu-btn" (click)="sidebarOpen.set(!sidebarOpen())" aria-label="Toggle sidebar">
            <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2"><path d="M4 6h16M4 12h16M4 18h16"/></svg>
          </button>
          <span class="ss-demo-pill">Admin Console · {{ auth.user()?.fullName }}</span>
          <div class="adm-topbar-right">
            <a routerLink="/" class="ss-btn ss-btn-secondary ss-btn-sm">View Store</a>
            <button type="button" class="ss-btn ss-btn-secondary ss-btn-sm" (click)="logout()">Sign Out</button>
            <div class="adm-avatar" [title]="auth.user()?.email ?? 'Admin'">{{ (auth.user()?.fullName ?? 'A')[0] }}</div>
          </div>
        </header>

        <main class="adm-content">
          <router-outlet />
        </main>
      </div>
    </div>
  `,
  styles: [`
    .adm-shell { display: flex; min-height: 100vh; background: var(--ss-bg); }
    .adm-sidebar {
      width: 248px; flex-shrink: 0; background: #0f172a; color: #cbd5e1;
      display: flex; flex-direction: column; position: sticky; top: 0; height: 100vh; z-index: 40;
    }
    .adm-brand { padding: 20px 18px; border-bottom: 1px solid #1e293b; }
    .adm-brand-link { display: flex; align-items: center; gap: 12px; text-decoration: none; color: #fff; }
    .adm-logo { width: 36px; height: 36px; border-radius: 10px; background: #2563eb; color: #fff; display: inline-flex; align-items: center; justify-content: center; font-weight: 800; font-size: 18px; }
    .adm-brand strong { display: block; font-size: 16px; line-height: 1.2; }
    .adm-brand small { display: block; font-size: 11px; color: #94a3b8; }

    .adm-nav { flex: 1; padding: 14px 12px; display: flex; flex-direction: column; gap: 4px; overflow-y: auto; }
    .adm-nav a {
      display: flex; align-items: center; gap: 10px; padding: 10px 12px; border-radius: 8px;
      text-decoration: none; font-size: 14px; font-weight: 500; color: #cbd5e1;
      transition: background 0.15s, color 0.15s;
    }
    .adm-nav a:hover { background: #1e293b; color: #fff; }
    .adm-nav a.active { background: #2563eb; color: #fff; font-weight: 600; }

    .adm-sidebar-foot { padding: 14px 12px; border-top: 1px solid #1e293b; display: flex; flex-direction: column; gap: 6px; }
    .adm-switch-link { padding: 8px 12px; border-radius: 8px; text-decoration: none; font-size: 13px; color: #94a3b8; background: rgba(255,255,255,0.04); }
    .adm-switch-link:hover { color: #fff; background: rgba(255,255,255,0.09); }

    .adm-main-wrap { flex: 1; min-width: 0; display: flex; flex-direction: column; }
    .adm-topbar {
      height: 62px; background: #fff; border-bottom: 1px solid var(--ss-border);
      padding: 0 24px; display: flex; align-items: center; gap: 14px; position: sticky; top: 0; z-index: 30;
    }
    .adm-menu-btn { display: none; background: transparent; border: none; padding: 6px; cursor: pointer; color: var(--ss-text); }
    .adm-topbar-right { margin-left: auto; display: flex; align-items: center; gap: 12px; }
    .adm-avatar { width: 34px; height: 34px; border-radius: 50%; background: var(--ss-primary); color: #fff; font-weight: 700; display: inline-flex; align-items: center; justify-content: center; font-size: 14px; }

    .adm-content { padding: 24px; flex: 1; max-width: 1440px; width: 100%; margin: 0 auto; }
    .adm-backdrop { display: none; position: fixed; inset: 0; background: rgba(15,23,42,0.45); z-index: 35; }

    @media (max-width: 900px) {
      .adm-sidebar { position: fixed; left: 0; top: 0; transform: translateX(-100%); transition: transform 0.2s ease; }
      .adm-sidebar.open { transform: translateX(0); }
      .adm-backdrop { display: block; }
      .adm-menu-btn { display: inline-flex; }
      .adm-content { padding: 16px; }
      .adm-topbar { padding: 0 16px; }
    }
  `]
})
export class AdminLayoutComponent {
  readonly auth = inject(AuthService);
  private readonly cartState = inject(CartStateService);
  readonly sidebarOpen = signal(false);

  logout(): void {
    this.cartState.reset();
    this.auth.logout();
  }
}
