import { Component, OnInit, inject, signal } from '@angular/core';
import { CommonModule } from '@angular/common';
import { FormsModule } from '@angular/forms';
import { Router, RouterLink, RouterLinkActive, RouterOutlet } from '@angular/router';
import { CartStateService } from '../../core/services/cart-state.service';
import { AuthService } from '../../core/auth/auth.service';
import { ChatbotWidgetComponent } from '../../features/storefront/chatbot-widget/chatbot-widget';

@Component({
  selector: 'app-storefront-layout',
  standalone: true,
  imports: [CommonModule, FormsModule, RouterOutlet, RouterLink, RouterLinkActive, ChatbotWidgetComponent],
  template: `
    <div class="sf-shell">
      <div class="sf-topbar">
        <div class="sf-container sf-topbar-inner">
          <span class="sf-topbar-note">ShopSphere Multi-Vendor Marketplace · Secured with JWT</span>
          <div class="sf-mode-switch">
            <a routerLink="/" class="active">Storefront</a>
            @if (auth.isVendor() || auth.isAdmin()) {
              <a routerLink="/vendor/dashboard">Vendor Portal</a>
            }
            @if (auth.isAdmin()) {
              <a routerLink="/admin/dashboard">Admin Panel</a>
            }
          </div>
        </div>
      </div>

      <header class="sf-header">
        <div class="sf-container sf-header-inner">
          <button type="button" class="sf-menu-btn" (click)="mobileOpen.set(!mobileOpen())" aria-label="Toggle menu">
            <svg viewBox="0 0 24 24" width="22" height="22" fill="none" stroke="currentColor" stroke-width="2">
              <path d="M4 6h16M4 12h16M4 18h16"/>
            </svg>
          </button>

          <a routerLink="/" class="sf-brand">
            <span class="sf-logo">
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2.2">
                <path d="M6 2L3 6v14a2 2 0 002 2h14a2 2 0 002-2V6l-3-4z"/>
                <line x1="3" y1="6" x2="21" y2="6"/>
                <path d="M16 10a4 4 0 01-8 0"/>
              </svg>
            </span>
            <span>ShopSphere</span>
          </a>

          <nav class="sf-nav">
            <a routerLink="/" routerLinkActive="active" [routerLinkActiveOptions]="{ exact: true }">Home</a>
            <a routerLink="/shop" routerLinkActive="active">Shop</a>
            <a routerLink="/categories" routerLinkActive="active">Categories</a>
            <a routerLink="/orders" routerLinkActive="active">Orders</a>
          </nav>

          <form class="sf-search" (ngSubmit)="submitSearch()">
            <svg viewBox="0 0 24 24" width="16" height="16" fill="none" stroke="currentColor" stroke-width="2">
              <circle cx="11" cy="11" r="8"/><path d="M21 21l-4.35-4.35"/>
            </svg>
            <input
              type="search"
              name="q"
              [(ngModel)]="searchQuery"
              placeholder="Search products, brands, categories..."
            />
          </form>

          <div class="sf-actions">
            @if (auth.isAuthenticated()) {
              <a [routerLink]="auth.isAdmin() ? '/admin/dashboard' : (auth.isVendor() ? '/vendor/dashboard' : '/orders')" class="sf-icon-link" [title]="auth.user()?.email ?? ''">
                <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2">
                  <path d="M20 21v-2a4 4 0 00-4-4H8a4 4 0 00-4 4v2"/><circle cx="12" cy="7" r="4"/>
                </svg>
                <span class="sf-action-label">{{ auth.user()?.fullName }}</span>
              </a>
              <button type="button" class="sf-icon-link" (click)="logout()">Sign Out</button>
            } @else {
              <a routerLink="/login" class="sf-icon-link">Sign In</a>
              <a routerLink="/register" class="ss-btn ss-btn-primary ss-btn-sm sf-action-label">Register</a>
            }

            <a routerLink="/cart" class="sf-icon-link sf-cart-link" title="Shopping Cart">
              <svg viewBox="0 0 24 24" width="20" height="20" fill="none" stroke="currentColor" stroke-width="2">
                <circle cx="9" cy="21" r="1"/><circle cx="20" cy="21" r="1"/>
                <path d="M1 1h4l2.68 13.39a2 2 0 002 1.61h9.72a2 2 0 002-1.61L23 6H6"/>
              </svg>
              <span class="sf-action-label">Cart</span>
              @if (cartState.itemCount() > 0) {
                <span class="sf-cart-badge">{{ cartState.itemCount() }}</span>
              }
            </a>
          </div>
        </div>

        @if (mobileOpen()) {
          <div class="sf-mobile-drawer">
            <form class="sf-mobile-search" (ngSubmit)="submitSearch()">
              <input type="search" name="mq" [(ngModel)]="searchQuery" class="ss-input" placeholder="Search products..." />
              <button type="submit" class="ss-btn ss-btn-primary ss-btn-sm">Go</button>
            </form>
            <a routerLink="/" (click)="mobileOpen.set(false)">Home</a>
            <a routerLink="/shop" (click)="mobileOpen.set(false)">Shop All Products</a>
            <a routerLink="/categories" (click)="mobileOpen.set(false)">Categories</a>
            <a routerLink="/cart" (click)="mobileOpen.set(false)">Cart ({{ cartState.itemCount() }})</a>
            <a routerLink="/orders" (click)="mobileOpen.set(false)">My Orders</a>
            <div class="sf-mobile-modes">
              <a routerLink="/vendor/dashboard" (click)="mobileOpen.set(false)">Vendor Portal</a>
              <a routerLink="/admin/dashboard" (click)="mobileOpen.set(false)">Admin Panel</a>
            </div>
          </div>
        }
      </header>

      <main class="sf-main">
        @if (auth.notice()) {
          <div class="sf-container" style="padding-top:12px">
            <div style="background:#eff6ff;color:#1d4ed8;border:1px solid #bfdbfe;border-radius:8px;padding:10px 14px;font-size:13px;display:flex;justify-content:space-between;align-items:center">
              <span>{{ auth.notice() }}</span>
              <button type="button" (click)="auth.clearNotice()" style="border:0;background:none;color:inherit;cursor:pointer;font-weight:700">×</button>
            </div>
          </div>
        }
        <router-outlet />
      </main>

      <footer class="sf-footer">
        <div class="sf-container sf-footer-grid">
          <div>
            <div class="sf-footer-brand">ShopSphere</div>
            <p>A modern multi-vendor e-commerce platform built with Spring Boot, MySQL, Cloudinary, and Angular.</p>
          </div>
          <div>
            <h4>Shop</h4>
            <a routerLink="/shop">All Products</a>
            <a routerLink="/categories">Browse Categories</a>
            <a routerLink="/cart">Shopping Cart</a>
            <a routerLink="/orders">Order History</a>
          </div>
          <div>
            <h4>Portals</h4>
            <a routerLink="/vendor/dashboard">Vendor Portal</a>
            <a routerLink="/admin/dashboard">Admin Dashboard</a>
            <a routerLink="/admin/analytics">Analytics & Reports</a>
          </div>
          <div>
            <h4>Customer Support</h4>
            <span>support&#64;shopsphere.demo</span>
            <span>Mon – Sat · 9:00 AM – 7:00 PM IST</span>
            <span>Prices displayed in INR (₹)</span>
          </div>
        </div>
        <div class="sf-footer-bottom">
          <div class="sf-container">
            <span>© 2026 ShopSphere. Multi-vendor e-commerce platform.</span>
          </div>
        </div>
      </footer>

      <app-chatbot-widget />
    </div>
  `,
  styles: [`
    .sf-shell{min-height:100vh;display:flex;flex-direction:column}
    .sf-container{max-width:1280px;margin:0 auto;padding:0 20px;width:100%}
    .sf-topbar{background:#0f172a;color:#cbd5e1;font-size:12px}
    .sf-topbar-inner{display:flex;align-items:center;justify-content:space-between;min-height:34px;gap:12px;flex-wrap:wrap;padding:4px 20px}
    .sf-mode-switch{display:flex;gap:4px}
    .sf-mode-switch a{padding:3px 10px;border-radius:6px;text-decoration:none;color:#cbd5e1;font-weight:500}
    .sf-mode-switch a:hover,.sf-footer a:hover{color:#fff}
    .sf-mode-switch a:hover{background:rgba(255,255,255,.1)}
    .sf-mode-switch a.active{background:#2563eb;color:#fff}
    .sf-header{position:sticky;top:0;z-index:50;background:rgba(255,255,255,.96);backdrop-filter:blur(8px);border-bottom:1px solid var(--ss-border)}
    .sf-header-inner{display:flex;align-items:center;gap:18px;height:68px}
    .sf-menu-btn,.sf-mobile-drawer{display:none}
    .sf-menu-btn{background:none;border:0;padding:6px;cursor:pointer;color:var(--ss-text)}
    .sf-brand{display:flex;align-items:center;gap:10px;text-decoration:none;font-size:20px;font-weight:800;color:var(--ss-text);letter-spacing:-.02em;white-space:nowrap}
    .sf-logo{width:34px;height:34px;border-radius:9px;background:var(--ss-primary);color:#fff;display:inline-flex;align-items:center;justify-content:center}
    .sf-nav,.sf-actions{display:flex;align-items:center;gap:4px}
    .sf-actions{margin-left:auto;gap:6px}
    .sf-nav a,.sf-icon-link{padding:7px 11px;border-radius:8px;text-decoration:none;font-size:14px;font-weight:600;color:var(--ss-text-body);white-space:nowrap}
    .sf-nav a:hover,.sf-icon-link:hover:not(:disabled){background:#f1f5f9;color:var(--ss-text)}
    .sf-nav a.active{background:var(--ss-primary-soft);color:var(--ss-primary)}
    .sf-search{flex:1;max-width:420px;display:flex;align-items:center;gap:8px;background:#f1f5f9;border:1px solid transparent;border-radius:999px;padding:0 14px;height:40px;color:var(--ss-text-muted)}
    .sf-search:focus-within{background:#fff;border-color:var(--ss-primary);box-shadow:0 0 0 3px rgba(37,99,235,.1)}
    .sf-search input{border:0;background:none;outline:none;width:100%;font-size:14px;color:var(--ss-text)}
    .sf-icon-link{position:relative;display:inline-flex;align-items:center;gap:6px;border:0;background:none;cursor:pointer}
    .sf-wishlist-btn:disabled{opacity:.45;cursor:not-allowed}
    .sf-cart-badge{position:absolute;top:2px;right:2px;min-width:18px;height:18px;padding:0 5px;border-radius:999px;background:var(--ss-primary);color:#fff;font-size:11px;font-weight:700;display:inline-flex;align-items:center;justify-content:center}
    .sf-mobile-drawer{flex-direction:column;gap:6px;padding:14px 20px 18px;border-top:1px solid var(--ss-border);background:#fff}
    .sf-mobile-search{display:flex;gap:8px;margin-bottom:6px}
    .sf-mobile-search input,.sf-main{flex:1}
    .sf-mobile-drawer a{padding:9px 10px;text-decoration:none;border-radius:8px;font-weight:600;font-size:14px;color:var(--ss-text-body)}
    .sf-mobile-modes{display:flex;gap:8px;padding-top:8px;margin-top:6px;border-top:1px solid var(--ss-border)}
    .sf-mobile-modes a{flex:1;text-align:center;background:var(--ss-primary-soft);color:var(--ss-primary)}
    .sf-footer{background:#0f172a;color:#94a3b8;margin-top:56px;font-size:14px}
    .sf-footer-grid{display:grid;grid-template-columns:1.5fr 1fr 1fr 1.2fr;gap:28px;padding:40px 20px}
    .sf-footer-brand{font-size:20px;font-weight:800;color:#fff;margin-bottom:10px}
    .sf-footer h4{color:#fff;font-size:14px;margin-bottom:12px}
    .sf-footer a,.sf-footer span{display:block;color:#94a3b8;text-decoration:none;margin-bottom:8px;font-size:13px}
    .sf-footer-bottom{border-top:1px solid #1e293b;padding:14px 20px;font-size:12px;color:#64748b}
    @media(max-width:960px){.sf-nav,.sf-search,.sf-action-label,.sf-topbar-note{display:none}.sf-menu-btn{display:inline-flex}.sf-mobile-drawer{display:flex}.sf-footer-grid{grid-template-columns:repeat(2,1fr)}}
    @media(max-width:560px){.sf-footer-grid{grid-template-columns:1fr}.sf-container{padding:0 14px}}
  `]
})
export class StorefrontLayoutComponent implements OnInit {
  readonly cartState = inject(CartStateService);
  readonly auth = inject(AuthService);
  private readonly router = inject(Router);

  searchQuery = '';
  readonly mobileOpen = signal(false);

  ngOnInit(): void {
    this.cartState.refresh();
  }

  submitSearch(): void {
    const q = this.searchQuery.trim();
    this.mobileOpen.set(false);
    this.router.navigate(['/shop'], { queryParams: q ? { search: q } : {} });
  }

  logout(): void {
    this.cartState.reset();
    this.auth.logout();
  }
}
